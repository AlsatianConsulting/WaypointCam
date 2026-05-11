package dev.alsatianconsulting.waypointcam.camera

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.media.CamcorderProfile
import android.media.MediaRecorder
import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import android.os.Handler
import android.os.HandlerThread
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Range
import android.util.Size
import android.view.Surface
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.core.Camera
import androidx.camera.core.CameraEffect
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceOrientedMeteringPointFactory
import androidx.camera.core.UseCaseGroup
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.effects.Frame
import androidx.camera.effects.OverlayEffect
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.FileDescriptorOutputOptions
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.OutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import dev.alsatianconsulting.waypointcam.data.CaptureMode
import dev.alsatianconsulting.waypointcam.data.VideoQualityOption
import dev.alsatianconsulting.waypointcam.data.VideoQualitySetting
import dev.alsatianconsulting.waypointcam.util.ArMarkerProjectionResult
import dev.alsatianconsulting.waypointcam.util.ArMarkerOverlayState
import dev.alsatianconsulting.waypointcam.util.drawProjectedArMarkers
import dev.alsatianconsulting.waypointcam.util.projectArMarkers
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.math.floor
import kotlin.math.max

class CameraEngine(private val context: Context) {
    private data class CameraSelection(
        val cameraId: String,
        val characteristics: CameraCharacteristics
    )

    enum class PhotoFlashMode {
        OFF,
        AUTO,
        ON
    }

    private val appContext = context.applicationContext
    private val cameraManager = appContext.getSystemService(Context.CAMERA_SERVICE) as CameraManager
    private val cameraExecutor: ExecutorService = Executors.newSingleThreadExecutor()

    private var cameraProvider: ProcessCameraProvider? = null
    private var camera: Camera? = null
    private var preview: Preview? = null
    private var imageCapture: ImageCapture? = null
    private var videoCapture: VideoCapture<Recorder>? = null
    private var recording: Recording? = null
    private var videoOverlayThread: HandlerThread? = null
    private var videoOverlayEffect: OverlayEffect? = null
    private var cachedVideoHudLayout: VideoHudLayoutCache? = null
    private var cachedVideoMarkerProjection: VideoMarkerProjectionCache? = null
    private val videoHudBackgroundPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.argb(220, 0, 0, 0)
    }

    @Volatile
    private var videoHudText: String = ""
    @Volatile
    private var videoArOverlayState: ArMarkerOverlayState? = null
    private var photoFlashMode: PhotoFlashMode = PhotoFlashMode.AUTO
    private var boundLensFacing: Int = CameraSelector.LENS_FACING_BACK
    private var preferredVideoFrameRate: Int? = null
    private var preferredVideoStabilizationEnabled: Boolean = true

    init {
        videoOverlayEffect = createVideoOverlayEffect()
    }

    suspend fun bind(
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        lensFacing: Int,
        quality: VideoQualitySetting,
        mode: CaptureMode,
        enableVideoOverlay: Boolean = false
    ): Boolean {
        return runCatching {
            val provider = cameraProvider ?: getProvider().also { cameraProvider = it }
            val cameraSelector = CameraSelector.Builder().requireLensFacing(lensFacing).build()
            val targetRotation = previewView.display?.rotation ?: Surface.ROTATION_0

            preview = Preview.Builder()
                .setTargetRotation(targetRotation)
                .build().also {
                it.surfaceProvider = previewView.surfaceProvider
            }

            imageCapture = if (mode == CaptureMode.PHOTO) {
                ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .setTargetRotation(targetRotation)
                    .build()
            } else {
                null
            }

            videoCapture = if (mode == CaptureMode.VIDEO) {
                val recorder = Recorder.Builder()
                    .setQualitySelector(qualitySelectorFor(quality))
                    .build()
                VideoCapture.withOutput(recorder).also {
                    it.targetRotation = targetRotation
                }
            } else {
                null
            }

            provider.unbindAll()

            fun buildGroup(withVideoOverlay: Boolean): UseCaseGroup {
                val group = UseCaseGroup.Builder()
                    .addUseCase(preview!!)
                imageCapture?.let { group.addUseCase(it) }
                videoCapture?.let { group.addUseCase(it) }
                if (withVideoOverlay) {
                    videoOverlayEffect?.let { group.addEffect(it) }
                }
                return group.build()
            }

            val wantsVideoOverlay = mode == CaptureMode.VIDEO &&
                enableVideoOverlay &&
                videoOverlayEffect != null
            camera = if (wantsVideoOverlay) {
                runCatching {
                    provider.bindToLifecycle(
                        lifecycleOwner,
                        cameraSelector,
                        buildGroup(withVideoOverlay = true)
                    )
                }.getOrElse {
                    provider.bindToLifecycle(
                        lifecycleOwner,
                        cameraSelector,
                        buildGroup(withVideoOverlay = false)
                    )
                }
            } else {
                provider.bindToLifecycle(
                    lifecycleOwner,
                    cameraSelector,
                    buildGroup(withVideoOverlay = false)
                )
            }
            boundLensFacing = lensFacing
            applyPhotoFlashModeToImageCapture()
            true
        }.getOrDefault(false)
    }

    fun supportedVideoQualityOptions(lensFacing: Int): List<VideoQualityOption> {
        val cameraSelection = selectCamera(lensFacing) ?: return defaultVideoQualityOptions()
        val qualityOrder = supportedRecorderQualitiesForLens(lensFacing)
            ?: supportedVideoQualityOrder()
        val seenResolutions = mutableSetOf<Pair<Int, Int>>()
        val options = buildList {
            qualityOrder.forEach { quality ->
                val size = resolveVideoSize(
                    cameraId = cameraSelection.cameraId,
                    characteristics = cameraSelection.characteristics,
                    quality = quality
                ) ?: return@forEach
                val resolutionKey = size.width to size.height
                if (!seenResolutions.add(resolutionKey)) return@forEach

                add(
                    VideoQualityOption(
                        quality = quality,
                        width = size.width,
                        height = size.height,
                        supportedFrameRates = supportedFrameRatesFor(
                            cameraId = cameraSelection.cameraId,
                            characteristics = cameraSelection.characteristics,
                            quality = quality,
                            size = size
                        )
                    )
                )
            }
        }

        return if (options.isNotEmpty()) options else defaultVideoQualityOptions()
    }

    private fun supportedRecorderQualitiesForLens(lensFacing: Int): List<VideoQualitySetting>? {
        val provider = cameraProvider ?: runCatching {
            ProcessCameraProvider.getInstance(appContext).get(1500, TimeUnit.MILLISECONDS)
        }.getOrNull()?.also { cameraProvider = it } ?: return null

        val cameraSelector = CameraSelector.Builder()
            .requireLensFacing(lensFacing)
            .build()
        val cameraInfo = runCatching {
            cameraSelector.filter(provider.availableCameraInfos).firstOrNull()
        }.getOrNull() ?: return null

        val mapped = runCatching {
            QualitySelector.getSupportedQualities(cameraInfo)
        }.getOrNull()
            .orEmpty()
            .mapNotNull { mapRecorderQualityToSetting(it) }
            .distinct()

        if (mapped.isEmpty()) return null
        return supportedVideoQualityOrder().filter { it in mapped }
    }

    private fun mapRecorderQualityToSetting(quality: Quality): VideoQualitySetting? {
        return when (quality) {
            Quality.SD -> VideoQualitySetting.SD
            Quality.HD -> VideoQualitySetting.HD
            Quality.FHD -> VideoQualitySetting.FHD
            Quality.UHD -> VideoQualitySetting.UHD
            else -> null
        }
    }

    fun applyPreferredVideoFrameRate(lensFacing: Int, captureMode: CaptureMode, frameRate: Int) {
        preferredVideoFrameRate = frameRate
        applyVideoCaptureRequestOptions(lensFacing, captureMode)
    }

    fun setVideoStabilizationEnabled(
        lensFacing: Int,
        captureMode: CaptureMode,
        enabled: Boolean
    ) {
        preferredVideoStabilizationEnabled = enabled
        applyVideoCaptureRequestOptions(lensFacing, captureMode)
    }

    fun supportsVideoStabilization(lensFacing: Int): Boolean {
        return supportsVideoStabilization(selectCamera(lensFacing)?.characteristics)
    }

    fun setVideoHudText(text: String) {
        videoHudText = text
    }

    fun setVideoArOverlayState(state: ArMarkerOverlayState?) {
        videoArOverlayState = state?.copy(waypoints = state.waypoints.toList())
        cachedVideoMarkerProjection = null
    }

    fun setPhotoFlashMode(mode: PhotoFlashMode, lensFacing: Int) {
        photoFlashMode = mode
        boundLensFacing = lensFacing
        applyPhotoFlashModeToImageCapture()
    }

    fun takePicture(
        options: ImageCapture.OutputFileOptions,
        onSaved: (Uri) -> Unit,
        onError: (ImageCaptureException) -> Unit
    ): Boolean {
        val imageCapture = imageCapture ?: return false

        // Trigger a center-weighted AF lock before each still, then capture.
        camera?.cameraControl?.startFocusAndMetering(
            FocusMeteringAction.Builder(
                SurfaceOrientedMeteringPointFactory(1f, 1f).createPoint(0.5f, 0.5f),
                FocusMeteringAction.FLAG_AF
            )
                .setAutoCancelDuration(1, TimeUnit.SECONDS)
                .build()
        )

        imageCapture.takePicture(
            options,
            cameraExecutor,
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    val uri = outputFileResults.savedUri
                    if (uri != null) {
                        onSaved(uri)
                    } else {
                        onError(
                            ImageCaptureException(
                                ImageCapture.ERROR_FILE_IO,
                                "No saved URI returned by camera output",
                                null
                            )
                        )
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    onError(exception)
                }
            }
        )
        return true
    }

    fun canTakePicture(): Boolean {
        return imageCapture != null && camera != null && recording == null
    }

    fun setTargetRotation(targetRotation: Int) {
        preview?.targetRotation = targetRotation
        imageCapture?.targetRotation = targetRotation
        videoCapture?.targetRotation = targetRotation
    }

    fun startRecording(
        outputOptions: OutputOptions,
        withAudio: Boolean,
        onEvent: (VideoRecordEvent) -> Unit
    ): Boolean {
        val video = videoCapture ?: return false
        if (recording != null) return false

        var pending = when (outputOptions) {
            is MediaStoreOutputOptions -> video.output.prepareRecording(appContext, outputOptions)
            is FileDescriptorOutputOptions -> video.output.prepareRecording(appContext, outputOptions)
            is FileOutputOptions -> video.output.prepareRecording(appContext, outputOptions)
            else -> return false
        }
        if (withAudio && ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            pending = pending.withAudioEnabled()
        }

        recording = pending.start(ContextCompat.getMainExecutor(appContext)) { event ->
            if (event is VideoRecordEvent.Finalize) {
                recording = null
            }
            onEvent(event)
        }
        return true
    }

    fun stopRecording() {
        recording?.stop()
    }

    fun isRecording(): Boolean = recording != null

    fun tapToFocus(previewView: PreviewView, x: Float, y: Float) {
        val cam = camera ?: return
        val point = previewView.meteringPointFactory.createPoint(x, y)
        val action = FocusMeteringAction.Builder(
            point,
            FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE
        )
            .setAutoCancelDuration(3, TimeUnit.SECONDS)
            .build()
        cam.cameraControl.startFocusAndMetering(action)
    }

    fun setZoomRatio(zoomRatio: Float) {
        camera?.cameraControl?.setZoomRatio(zoomRatio)
    }

    fun setExposureCompensation(index: Int): Boolean {
        val cam = camera ?: return false
        val range = cam.cameraInfo.exposureState.exposureCompensationRange
        val clamped = index.coerceIn(range.lower, range.upper)
        cam.cameraControl.setExposureCompensationIndex(clamped)
        return true
    }

    fun currentExposureCompensationRange(): IntRange {
        val range: Range<Int> = camera?.cameraInfo?.exposureState?.exposureCompensationRange
            ?: Range(0, 0)
        return range.lower..range.upper
    }

    fun currentZoomRatio(): Float {
        return camera?.cameraInfo?.zoomState?.value?.zoomRatio ?: 1f
    }

    fun currentMinZoom(): Float {
        return camera?.cameraInfo?.zoomState?.value?.minZoomRatio ?: 1f
    }

    fun currentMaxZoom(): Float {
        return camera?.cameraInfo?.zoomState?.value?.maxZoomRatio ?: 8f
    }

    fun setVideoTorchEnabled(enabled: Boolean): Boolean {
        val cam = camera ?: return false
        if (!cam.cameraInfo.hasFlashUnit()) {
            return false
        }
        cam.cameraControl.enableTorch(enabled)
        return true
    }

    fun hasFlashUnit(): Boolean {
        return camera?.cameraInfo?.hasFlashUnit() == true
    }

    fun shutdown() {
        stopRecording()
        cameraProvider?.unbindAll()
        releaseVideoOverlayEffect()
        cameraExecutor.shutdown()
    }

    fun unbind() {
        stopRecording()
        cameraProvider?.unbindAll()
        camera = null
        preview = null
        imageCapture = null
        videoCapture = null
    }

    private fun applyPhotoFlashModeToImageCapture() {
        val capture = imageCapture ?: return
        val hasHardwareFlash = camera?.cameraInfo?.hasFlashUnit() == true
        val flashMode = when {
            hasHardwareFlash -> when (photoFlashMode) {
                PhotoFlashMode.OFF -> ImageCapture.FLASH_MODE_OFF
                PhotoFlashMode.AUTO -> ImageCapture.FLASH_MODE_AUTO
                PhotoFlashMode.ON -> ImageCapture.FLASH_MODE_ON
            }

            else -> ImageCapture.FLASH_MODE_OFF
        }
        runCatching { capture.flashMode = flashMode }
    }

    private fun applyVideoCaptureRequestOptions(lensFacing: Int, captureMode: CaptureMode) {
        val cam = camera ?: return
        val camera2Control = Camera2CameraControl.from(cam.cameraControl)

        if (captureMode != CaptureMode.VIDEO) {
            runCatching { camera2Control.clearCaptureRequestOptions() }
            return
        }

        val characteristics = selectCamera(lensFacing)?.characteristics
        val availableRanges = characteristics
            ?.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES)
            .orEmpty()
        val preferredRange = preferredVideoFrameRate?.let {
            pickPreferredFrameRateRange(availableRanges, it)
        }
        val stabilizationSupported = supportsVideoStabilization(characteristics)

        val builder = CaptureRequestOptions.Builder()
        var hasOption = false

        if (preferredRange != null) {
            builder.setCaptureRequestOption(
                CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE,
                preferredRange
            )
            hasOption = true
        }

        if (stabilizationSupported) {
            builder.setCaptureRequestOption(
                CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE,
                if (preferredVideoStabilizationEnabled) {
                    CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE_ON
                } else {
                    CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE_OFF
                }
            )
            hasOption = true
        }

        if (hasOption) {
            runCatching { camera2Control.setCaptureRequestOptions(builder.build()) }
        } else {
            runCatching { camera2Control.clearCaptureRequestOptions() }
        }
    }

    private suspend fun getProvider(): ProcessCameraProvider {
        val providerFuture = ProcessCameraProvider.getInstance(appContext)
        return if (providerFuture.isDone) {
            providerFuture.get()
        } else {
            suspendCancellableCoroutine { cont ->
                providerFuture.addListener(
                    {
                        runCatching { providerFuture.get() }
                            .onSuccess { cont.resume(it) }
                            .onFailure { cont.cancel(it) }
                    },
                    ContextCompat.getMainExecutor(appContext)
                )
            }
        }
    }

    private fun selectCamera(lensFacing: Int): CameraSelection? {
        val targetFacing = if (lensFacing == CameraSelector.LENS_FACING_FRONT) {
            CameraCharacteristics.LENS_FACING_FRONT
        } else {
            CameraCharacteristics.LENS_FACING_BACK
        }

        for (cameraId in cameraManager.cameraIdList) {
            val characteristics = cameraManager.getCameraCharacteristics(cameraId)
            if (characteristics.get(CameraCharacteristics.LENS_FACING) == targetFacing) {
                return CameraSelection(cameraId, characteristics)
            }
        }
        return null
    }

    private fun supportsVideoStabilization(characteristics: CameraCharacteristics?): Boolean {
        val modes = characteristics
            ?.get(CameraCharacteristics.CONTROL_AVAILABLE_VIDEO_STABILIZATION_MODES)
            ?: intArrayOf()
        return modes.contains(CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE_ON)
    }

    private fun resolveVideoSize(
        cameraId: String,
        characteristics: CameraCharacteristics,
        quality: VideoQualitySetting
    ): Size? {
        qualityCandidates(quality).forEach { qualityConstant ->
            val profiles = runCatching { CamcorderProfile.getAll(cameraId, qualityConstant) }
                .getOrNull()
                ?: return@forEach
            val videoProfile = profiles.videoProfiles.maxByOrNull { it.width * it.height }
                ?: return@forEach
            return Size(videoProfile.width, videoProfile.height)
        }

        val map = characteristics.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
            ?: return null
        return pickFallbackVideoSize(map.getOutputSizes(MediaRecorder::class.java), quality)
    }

    private fun supportedFrameRatesFor(
        cameraId: String,
        characteristics: CameraCharacteristics,
        quality: VideoQualitySetting,
        size: Size
    ): List<Int> {
        val profileFrameRates = qualityCandidates(quality)
            .mapNotNull { qualityConstant ->
                runCatching { CamcorderProfile.getAll(cameraId, qualityConstant) }.getOrNull()
            }
            .flatMap { profiles ->
                profiles.videoProfiles.mapNotNull { profile ->
                    if (profile.width == size.width && profile.height == size.height) {
                        profile.frameRate
                    } else {
                        null
                    }
                }
            }
            .filter { it in 15..60 }
            .distinct()
            .sorted()

        val ranges = characteristics
            .get(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES)
            .orEmpty()
        val map = characteristics.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
        val minFrameDurationNs = runCatching {
            map?.getOutputMinFrameDuration(MediaRecorder::class.java, size)
        }.getOrNull() ?: 0L
        val maxStreamFps = if (minFrameDurationNs > 0L) {
            floor(1_000_000_000.0 / minFrameDurationNs.toDouble()).toInt().coerceAtLeast(1)
        } else {
            60
        }

        val rangeFrameRates = ranges
            .flatMap { range ->
                buildList {
                    add(range.upper)
                    add(range.lower)
                    listOf(24, 25, 30, 48, 50, 60).forEach { candidate ->
                        if (candidate in range.lower..range.upper) {
                            add(candidate)
                        }
                    }
                }
            }
            .distinct()
            .filter { it in 15..60 && it <= maxStreamFps }
            .sorted()

        val frameRates = (profileFrameRates + rangeFrameRates)
            .distinct()
            .filter { it in 15..60 && it <= maxStreamFps }
            .sorted()

        return when {
            frameRates.isNotEmpty() -> frameRates
            maxStreamFps >= 60 -> listOf(30, 60)
            else -> listOf(30)
        }
    }

    private fun pickPreferredFrameRateRange(
        ranges: Array<out Range<Int>>,
        requestedFrameRate: Int
    ): Range<Int>? {
        if (ranges.isEmpty()) return null

        val exact = ranges
            .filter { it.upper == requestedFrameRate }
            .minByOrNull { kotlin.math.abs(it.lower - requestedFrameRate) }
        if (exact != null) return exact

        return ranges
            .filter { requestedFrameRate in it.lower..it.upper }
            .minWithOrNull(
                compareBy<Range<Int>>(
                    { kotlin.math.abs(it.upper - requestedFrameRate) },
                    { kotlin.math.abs(it.lower - requestedFrameRate) }
                )
            )
            ?: ranges.minByOrNull { kotlin.math.abs(it.upper - requestedFrameRate) }
    }

    private fun qualitySelectorFor(quality: VideoQualitySetting): QualitySelector {
        return when (quality) {
            VideoQualitySetting.SMALLEST -> QualitySelector.fromOrderedList(
                listOf(Quality.SD, Quality.HD, Quality.FHD, Quality.UHD),
                FallbackStrategy.lowerQualityOrHigherThan(Quality.SD)
            )

            VideoQualitySetting.SD -> QualitySelector.fromOrderedList(
                listOf(Quality.SD, Quality.HD, Quality.FHD, Quality.UHD),
                FallbackStrategy.lowerQualityOrHigherThan(Quality.SD)
            )

            VideoQualitySetting.HD -> QualitySelector.fromOrderedList(
                listOf(Quality.HD, Quality.FHD, Quality.SD, Quality.UHD),
                FallbackStrategy.lowerQualityOrHigherThan(Quality.HD)
            )

            VideoQualitySetting.FHD -> QualitySelector.fromOrderedList(
                listOf(Quality.FHD, Quality.UHD, Quality.HD, Quality.SD),
                FallbackStrategy.lowerQualityOrHigherThan(Quality.FHD)
            )

            VideoQualitySetting.UHD -> QualitySelector.fromOrderedList(
                listOf(Quality.UHD, Quality.FHD, Quality.HD, Quality.SD),
                FallbackStrategy.lowerQualityOrHigherThan(Quality.UHD)
            )
        }
    }

    private fun pickFallbackVideoSize(sizes: Array<Size>?, quality: VideoQualitySetting): Size? {
        if (sizes.isNullOrEmpty()) return null

        val target = when (quality) {
            VideoQualitySetting.SMALLEST,
            VideoQualitySetting.SD -> 720 * 480

            VideoQualitySetting.HD -> 1280 * 720
            VideoQualitySetting.FHD -> 1920 * 1080
            VideoQualitySetting.UHD -> 3840 * 2160
        }

        return sizes.minByOrNull { kotlin.math.abs((it.width * it.height) - target) } ?: sizes.first()
    }

    private fun qualityCandidates(quality: VideoQualitySetting): List<Int> {
        return when (quality) {
            VideoQualitySetting.SMALLEST -> listOf(
                CamcorderProfile.QUALITY_LOW,
                CamcorderProfile.QUALITY_480P,
                CamcorderProfile.QUALITY_720P,
                CamcorderProfile.QUALITY_1080P,
                CamcorderProfile.QUALITY_2160P
            )

            VideoQualitySetting.SD -> listOf(
                CamcorderProfile.QUALITY_480P,
                CamcorderProfile.QUALITY_CIF,
                CamcorderProfile.QUALITY_QVGA,
                CamcorderProfile.QUALITY_LOW
            )

            VideoQualitySetting.HD -> listOf(
                CamcorderProfile.QUALITY_720P,
                CamcorderProfile.QUALITY_1080P,
                CamcorderProfile.QUALITY_480P
            )

            VideoQualitySetting.FHD -> listOf(
                CamcorderProfile.QUALITY_1080P,
                CamcorderProfile.QUALITY_720P,
                CamcorderProfile.QUALITY_480P
            )

            VideoQualitySetting.UHD -> listOf(
                CamcorderProfile.QUALITY_2160P,
                CamcorderProfile.QUALITY_1080P,
                CamcorderProfile.QUALITY_720P
            )
        }
    }

    private fun supportedVideoQualityOrder(): List<VideoQualitySetting> {
        return listOf(
            VideoQualitySetting.SMALLEST,
            VideoQualitySetting.SD,
            VideoQualitySetting.HD,
            VideoQualitySetting.FHD,
            VideoQualitySetting.UHD
        )
    }

    private fun defaultVideoQualityOptions(): List<VideoQualityOption> {
        return listOf(
            VideoQualityOption(
                quality = VideoQualitySetting.SD,
                width = 720,
                height = 480,
                supportedFrameRates = listOf(30)
            ),
            VideoQualityOption(
                quality = VideoQualitySetting.HD,
                width = 1280,
                height = 720,
                supportedFrameRates = listOf(30)
            ),
            VideoQualityOption(
                quality = VideoQualitySetting.FHD,
                width = 1920,
                height = 1080,
                supportedFrameRates = listOf(30)
            ),
            VideoQualityOption(
                quality = VideoQualitySetting.UHD,
                width = 3840,
                height = 2160,
                supportedFrameRates = listOf(30)
            )
        )
    }

    private fun createVideoOverlayEffect(): OverlayEffect? {
        return runCatching {
            val thread = HandlerThread("VideoHudOverlay").apply { start() }
            val handler = Handler(thread.looper)
            val effect = OverlayEffect(
                CameraEffect.VIDEO_CAPTURE,
                0,
                handler
            ) { /* Best effort: ignore overlay rendering errors and continue video capture. */ }
            effect.setOnDrawListener { frame -> drawVideoHudOverlay(frame) }
            videoOverlayThread = thread
            effect
        }.getOrNull()
    }

    private fun releaseVideoOverlayEffect() {
        runCatching { videoOverlayEffect?.clearOnDrawListener() }
        runCatching { videoOverlayEffect?.close() }
        videoOverlayEffect = null
        cachedVideoHudLayout = null
        cachedVideoMarkerProjection = null

        val thread = videoOverlayThread
        videoOverlayThread = null
        if (thread != null) {
            runCatching { thread.quitSafely() }
            runCatching { thread.join(500L) }
        }
    }

    private fun drawVideoHudOverlay(frame: Frame): Boolean {
        val canvas = frame.overlayCanvas
        canvas.drawColor(android.graphics.Color.TRANSPARENT, BlendMode.CLEAR)

        val text = videoHudText
        val bufferWidth = canvas.width.coerceAtLeast(1)
        val bufferHeight = canvas.height.coerceAtLeast(1)
        val rotation = normalizeRightAngle(frame.rotationDegrees)
        val (displayWidth, displayHeight) = when (rotation) {
            90, 270 -> bufferHeight to bufferWidth
            else -> bufferWidth to bufferHeight
        }
        val projectedMarkers = prepareVideoArMarkers(displayWidth, displayHeight)
        val layoutCache = if (text.isNotBlank()) {
            prepareVideoHudLayout(displayWidth, text)
        } else {
            null
        }
        if (
            projectedMarkers.visibleMarkers.isEmpty() &&
            !projectedMarkers.hasLeftMarkers &&
            !projectedMarkers.hasRightMarkers &&
            layoutCache == null
        ) {
            return true
        }

        canvas.save()
        applyDisplayToBufferTransform(
            canvas = canvas,
            rotationDegrees = rotation,
            bufferWidth = bufferWidth,
            bufferHeight = bufferHeight
        )
        if (
            projectedMarkers.visibleMarkers.isNotEmpty() ||
            projectedMarkers.hasLeftMarkers ||
            projectedMarkers.hasRightMarkers
        ) {
            drawProjectedArMarkers(
                canvas = canvas,
                projectionResult = projectedMarkers,
                frameWidthPx = displayWidth,
                frameHeightPx = displayHeight,
                density = appContext.resources.displayMetrics.density,
                textScaleMultiplier = 1f
            )
        }
        if (layoutCache != null) {
            val margin = layoutCache.margin
            val left = margin
            val top = (displayHeight - margin - layoutCache.rectHeight).coerceAtLeast(margin)
            val rect = RectF(left, top, left + layoutCache.rectWidth, top + layoutCache.rectHeight)
            canvas.drawRoundRect(rect, layoutCache.cornerRadius, layoutCache.cornerRadius, videoHudBackgroundPaint)
            canvas.translate(left + layoutCache.horizontalPadding, top + layoutCache.verticalPadding)
            layoutCache.layout.draw(canvas)
        }
        canvas.restore()
        return true
    }

    private fun prepareVideoArMarkers(displayWidthPx: Int, displayHeightPx: Int): ArMarkerProjectionResult {
        val state = videoArOverlayState ?: return ArMarkerProjectionResult(
            visibleMarkers = emptyList(),
            hasLeftMarkers = false,
            hasRightMarkers = false
        )
        val cached = cachedVideoMarkerProjection
        if (
            cached != null &&
            cached.frameWidth == displayWidthPx &&
            cached.frameHeight == displayHeightPx &&
            cached.state == state
        ) {
            return cached.projectionResult
        }

        return projectArMarkers(
            state = state,
            frameWidthPx = displayWidthPx,
            frameHeightPx = displayHeightPx
        ).also { projectionResult ->
            cachedVideoMarkerProjection = VideoMarkerProjectionCache(
                frameWidth = displayWidthPx,
                frameHeight = displayHeightPx,
                state = state,
                projectionResult = projectionResult
            )
        }
    }

    private fun prepareVideoHudLayout(displayWidthPx: Int, text: String): VideoHudLayoutCache {
        val width = max(displayWidthPx, 1)
        val cached = cachedVideoHudLayout
        if (cached != null && cached.frameWidth == width && cached.text == text) {
            return cached
        }

        val overlayScale = 0.8f
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            // Match the saved-photo overlay proportions on the final media, not the live preview.
            textSize = (width * 0.022f * overlayScale).coerceIn(16f, 58f)
        }
        val margin = (width * 0.03f * overlayScale).coerceAtLeast(22f)
        val horizontalPadding = (width * 0.016f * overlayScale).coerceAtLeast(11f)
        val verticalPadding = (textPaint.textSize * 0.5f * overlayScale).coerceAtLeast(11f)
        val maxTextWidth = (width - (margin * 2f) - (horizontalPadding * 2f))
            .coerceAtLeast(176f)

        val widestRawLine = text.lineSequence()
            .maxOfOrNull { line -> textPaint.measureText(line) }
            ?: 160f
        val layoutTextWidth = widestRawLine
            .coerceAtLeast(160f)
            .coerceAtMost(maxTextWidth)
            .toInt()

        val textLayout = StaticLayout.Builder
            .obtain(text, 0, text.length, textPaint, layoutTextWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setIncludePad(false)
            .build()

        val widestRenderedLine = (0 until textLayout.lineCount)
            .maxOfOrNull { idx -> textLayout.getLineWidth(idx) }
            ?: layoutTextWidth.toFloat()

        val rectWidth = (widestRenderedLine + horizontalPadding * 2f)
            .coerceAtMost(width - margin * 2f)
        val rectHeight = textLayout.height + verticalPadding * 2f
        val cornerRadius = 14f

        return VideoHudLayoutCache(
            frameWidth = width,
            text = text,
            layout = textLayout,
            margin = margin,
            horizontalPadding = horizontalPadding,
            verticalPadding = verticalPadding,
            rectWidth = rectWidth,
            rectHeight = rectHeight,
            cornerRadius = cornerRadius
        ).also { cachedVideoHudLayout = it }
    }

    private fun normalizeRightAngle(rotationDegrees: Int): Int {
        val normalized = ((rotationDegrees % 360) + 360) % 360
        return when {
            normalized < 45 -> 0
            normalized < 135 -> 90
            normalized < 225 -> 180
            normalized < 315 -> 270
            else -> 0
        }
    }

    private fun applyDisplayToBufferTransform(
        canvas: Canvas,
        rotationDegrees: Int,
        bufferWidth: Int,
        bufferHeight: Int
    ) {
        if (rotationDegrees == 0) return

        val matrix = Matrix()
        val values = when (rotationDegrees) {
            90 -> floatArrayOf(
                0f, 1f, 0f,
                -1f, 0f, bufferHeight.toFloat(),
                0f, 0f, 1f
            )

            180 -> floatArrayOf(
                -1f, 0f, bufferWidth.toFloat(),
                0f, -1f, bufferHeight.toFloat(),
                0f, 0f, 1f
            )

            270 -> floatArrayOf(
                0f, -1f, bufferWidth.toFloat(),
                1f, 0f, 0f,
                0f, 0f, 1f
            )

            else -> return
        }
        matrix.setValues(values)
        canvas.concat(matrix)
    }

    private data class VideoHudLayoutCache(
        val frameWidth: Int,
        val text: String,
        val layout: StaticLayout,
        val margin: Float,
        val horizontalPadding: Float,
        val verticalPadding: Float,
        val rectWidth: Float,
        val rectHeight: Float,
        val cornerRadius: Float
    )

    private data class VideoMarkerProjectionCache(
        val frameWidth: Int,
        val frameHeight: Int,
        val state: ArMarkerOverlayState,
        val projectionResult: ArMarkerProjectionResult
    )
}
