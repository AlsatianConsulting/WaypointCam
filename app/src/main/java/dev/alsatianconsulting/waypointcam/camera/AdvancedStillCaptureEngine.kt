package dev.alsatianconsulting.waypointcam.camera

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.ImageFormat
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.TotalCaptureResult
import android.hardware.camera2.params.StreamConfigurationMap
import android.location.Location
import android.media.Image
import android.media.ImageReader
import android.os.Handler
import android.os.HandlerThread
import android.util.Size
import android.view.Surface
import androidx.camera.core.CameraSelector
import androidx.core.content.ContextCompat
import dev.alsatianconsulting.waypointcam.data.ManualPhotoCaptureSettings
import dev.alsatianconsulting.waypointcam.data.ManualPhotoControlSupport
import dev.alsatianconsulting.waypointcam.data.PhotoFormat
import dev.alsatianconsulting.waypointcam.data.WhiteBalancePreset
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.roundToInt

class AdvancedStillCaptureEngine(private val context: Context) {

    data class CaptureResult(
        val uriString: String,
        val displayName: String,
        val requestedFormat: PhotoFormat,
        val actualFormat: PhotoFormat,
        val fallbackUsed: Boolean,
        val captureNote: String? = null
    )

    private val appContext = context.applicationContext
    private val cameraManager = appContext.getSystemService(Context.CAMERA_SERVICE) as CameraManager

    fun manualControlSupport(lensFacing: Int): ManualPhotoControlSupport {
        val cameraSpec = selectCameraSpec(lensFacing, PhotoFormat.JPEG) ?: return ManualPhotoControlSupport()
        return controlSupportForCharacteristics(cameraSpec.characteristics)
    }

    suspend fun captureStill(
        lensFacing: Int,
        requestedFormat: PhotoFormat,
        relativePath: String,
        location: Location,
        headingDeg: Double,
        targetRotation: Int,
        flashMode: CameraEngine.PhotoFlashMode,
        manualSettings: ManualPhotoCaptureSettings? = null
    ): CaptureResult? {
        if (!hasCameraPermission()) return null

        return withContext(Dispatchers.IO) {
            val cameraSpec = selectCameraSpec(lensFacing, requestedFormat) ?: return@withContext null
            val controlSupport = controlSupportForCharacteristics(cameraSpec.characteristics)

            val thread = HandlerThread("AdvancedStillCapture").apply { start() }
            val handler = Handler(thread.looper)

            var cameraDevice: CameraDevice? = null
            var session: CameraCaptureSession? = null
            var imageReader: ImageReader? = null

            try {
                imageReader = ImageReader.newInstance(
                    cameraSpec.size.width,
                    cameraSpec.size.height,
                    cameraSpec.imageFormat,
                    2
                )

                val imageDeferred = CompletableDeferred<Image?>()
                imageReader.setOnImageAvailableListener({ reader ->
                    if (imageDeferred.isCompleted) {
                        reader.acquireLatestImage()?.close()
                    } else {
                        imageDeferred.complete(reader.acquireLatestImage())
                    }
                }, handler)

                val captureDeferred = CompletableDeferred<TotalCaptureResult?>()

                cameraDevice = openCamera(cameraSpec.cameraId, handler) ?: return@withContext null
                session = createSession(cameraDevice, imageReader.surface, handler) ?: return@withContext null

                val requestConfig = buildRequestConfiguration(
                    characteristics = cameraSpec.characteristics,
                    controlSupport = controlSupport,
                    manualSettings = manualSettings,
                    lensFacing = lensFacing,
                    targetRotation = targetRotation,
                    flashMode = flashMode
                )
                val request = cameraDevice.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE).apply {
                    addTarget(imageReader.surface)
                    applyRequestConfiguration(requestConfig)
                }.build()

                session.capture(
                    request,
                    object : CameraCaptureSession.CaptureCallback() {
                        override fun onCaptureCompleted(
                            session: CameraCaptureSession,
                            request: CaptureRequest,
                            result: TotalCaptureResult
                        ) {
                            if (!captureDeferred.isCompleted) captureDeferred.complete(result)
                        }
                    },
                    handler
                )

                val image = withTimeoutOrNull(3_000L) { imageDeferred.await() } ?: return@withContext null
                val captureResult = withTimeoutOrNull(3_000L) { captureDeferred.await() }

                return@withContext when (cameraSpec.actualFormat) {
                    PhotoFormat.RAW_DNG -> {
                        saveRawDng(
                            image = image,
                            captureResult = captureResult,
                            characteristics = cameraSpec.characteristics,
                            requestedFormat = requestedFormat,
                            relativePath = relativePath,
                            location = location,
                            headingDeg = headingDeg
                        )
                    }

                    PhotoFormat.HEIC,
                    PhotoFormat.JPEG -> {
                        saveCompressedImage(
                            image = image,
                            actualFormat = cameraSpec.actualFormat,
                            requestedFormat = requestedFormat,
                            relativePath = relativePath,
                            location = location,
                            headingDeg = headingDeg,
                            fallbackUsed = cameraSpec.fallbackUsed,
                            captureNote = requestConfig.captureNote
                        )
                    }
                }
            } finally {
                runCatching { session?.stopRepeating() }
                runCatching { session?.abortCaptures() }
                runCatching { session?.close() }
                runCatching { cameraDevice?.close() }
                runCatching { imageReader?.close() }
                runCatching { thread.quitSafely() }
                runCatching { thread.join(500L) }
            }
        }
    }

    private fun saveCompressedImage(
        image: Image,
        actualFormat: PhotoFormat,
        requestedFormat: PhotoFormat,
        relativePath: String,
        location: Location,
        headingDeg: Double,
        fallbackUsed: Boolean,
        captureNote: String?
    ): CaptureResult? {
        return image.useAndReturn {
            val pending = CameraStorage.createPendingImageEntry(
                context = appContext,
                photoFormat = actualFormat,
                relativePath = relativePath
            ) ?: return@useAndReturn null

            val bytes = imageToByteArray(image)
            val wroteBytes = runCatching {
                appContext.contentResolver.openOutputStream(pending.uri, "w")?.use { out ->
                    out.write(bytes)
                    out.flush()
                }
                true
            }.getOrDefault(false)

            if (!wroteBytes) {
                CameraStorage.deleteMedia(appContext, pending.uri)
                return@useAndReturn null
            }

            val wroteExif = CameraStorage.writeExifLocationAndHeading(
                context = appContext,
                imageUri = pending.uri,
                location = location,
                headingDeg = headingDeg,
                finalizePending = true
            )
            if (!wroteExif) {
                CameraStorage.deleteMedia(appContext, pending.uri)
                return@useAndReturn null
            }

            CaptureResult(
                uriString = pending.uri.toString(),
                displayName = pending.displayName,
                requestedFormat = requestedFormat,
                actualFormat = actualFormat,
                fallbackUsed = fallbackUsed,
                captureNote = captureNote
            )
        }
    }

    private fun saveRawDng(
        image: Image,
        captureResult: TotalCaptureResult?,
        characteristics: CameraCharacteristics,
        requestedFormat: PhotoFormat,
        relativePath: String,
        location: Location,
        headingDeg: Double
    ): CaptureResult? {
        if (captureResult == null) {
            image.close()
            return null
        }

        return image.useAndReturn {
            val pending = CameraStorage.createPendingImageEntry(
                context = appContext,
                photoFormat = PhotoFormat.RAW_DNG,
                relativePath = relativePath
            ) ?: return@useAndReturn null

            val wrote = runCatching {
                val dngCreator = android.hardware.camera2.DngCreator(characteristics, captureResult)
                dngCreator.setLocation(location)
                appContext.contentResolver.openOutputStream(pending.uri, "w")?.use { out ->
                    dngCreator.writeImage(out, image)
                    out.flush()
                }
                true
            }.getOrDefault(false)

            if (!wrote) {
                CameraStorage.deleteMedia(appContext, pending.uri)
                return@useAndReturn null
            }

            val wroteExif = CameraStorage.writeExifLocationAndHeading(
                context = appContext,
                imageUri = pending.uri,
                location = location,
                headingDeg = headingDeg,
                finalizePending = true
            )
            if (!wroteExif) {
                CameraStorage.deleteMedia(appContext, pending.uri)
                return@useAndReturn null
            }

            CaptureResult(
                uriString = pending.uri.toString(),
                displayName = pending.displayName,
                requestedFormat = requestedFormat,
                actualFormat = PhotoFormat.RAW_DNG,
                fallbackUsed = false
            )
        }
    }

    private fun imageToByteArray(image: Image): ByteArray {
        val plane = image.planes.firstOrNull() ?: return ByteArray(0)
        val buffer = plane.buffer
        val bytes = ByteArray(buffer.remaining())
        buffer.get(bytes)
        return bytes
    }

    private fun selectCameraSpec(lensFacing: Int, requestedFormat: PhotoFormat): CameraSpec? {
        val targetFacing = if (lensFacing == CameraSelector.LENS_FACING_FRONT) {
            CameraCharacteristics.LENS_FACING_FRONT
        } else {
            CameraCharacteristics.LENS_FACING_BACK
        }

        for (cameraId in cameraManager.cameraIdList) {
            val characteristics = cameraManager.getCameraCharacteristics(cameraId)
            val facing = characteristics.get(CameraCharacteristics.LENS_FACING)
            if (facing != targetFacing) continue

            val map = characteristics.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP) ?: continue

            val spec = when (requestedFormat) {
                PhotoFormat.JPEG -> createSpec(
                    cameraId,
                    characteristics,
                    map,
                    requestedFormat,
                    imageFormat = ImageFormat.JPEG,
                    actualFormat = PhotoFormat.JPEG,
                    fallbackUsed = false
                )

                PhotoFormat.HEIC -> {
                    createSpec(
                        cameraId,
                        characteristics,
                        map,
                        requestedFormat,
                        imageFormat = ImageFormat.HEIC,
                        actualFormat = PhotoFormat.HEIC,
                        fallbackUsed = false
                    )
                }

                PhotoFormat.RAW_DNG -> {
                    val caps = characteristics.get(
                        CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES
                    ) ?: intArrayOf()
                    if (!caps.contains(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_RAW)) {
                        null
                    } else {
                        createSpec(
                            cameraId,
                            characteristics,
                            map,
                            requestedFormat,
                            imageFormat = ImageFormat.RAW_SENSOR,
                            actualFormat = PhotoFormat.RAW_DNG,
                            fallbackUsed = false
                        )
                    }
                }
            }

            if (spec != null) return spec
        }

        return null
    }

    private fun createSpec(
        cameraId: String,
        characteristics: CameraCharacteristics,
        map: StreamConfigurationMap,
        requestedFormat: PhotoFormat,
        imageFormat: Int,
        actualFormat: PhotoFormat,
        fallbackUsed: Boolean
    ): CameraSpec? {
        val sizes = map.getOutputSizes(imageFormat) ?: return null
        if (sizes.isEmpty()) return null
        val preferred = chooseStillSize(sizes)
        return CameraSpec(
            cameraId = cameraId,
            characteristics = characteristics,
            requestedFormat = requestedFormat,
            actualFormat = actualFormat,
            fallbackUsed = fallbackUsed,
            imageFormat = imageFormat,
            size = preferred
        )
    }

    private fun chooseStillSize(sizes: Array<Size>): Size {
        val targetArea = 12_000_000
        return sizes.minByOrNull { size ->
            kotlin.math.abs((size.width * size.height) - targetArea)
        } ?: sizes.first()
    }

    private fun buildRequestConfiguration(
        characteristics: CameraCharacteristics,
        controlSupport: ManualPhotoControlSupport,
        manualSettings: ManualPhotoCaptureSettings?,
        lensFacing: Int,
        targetRotation: Int,
        flashMode: CameraEngine.PhotoFlashMode
    ): RequestConfiguration {
        val sensorOrientation = characteristics.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 0
        val hasHardwareFlash = controlSupport.hasHardwareFlash

        val manualExposureRequested = manualSettings?.manualExposureEnabled == true &&
            controlSupport.supportsManualExposure
        val manualExposureAllowed = manualExposureRequested &&
            !(hasHardwareFlash && flashMode != CameraEngine.PhotoFlashMode.OFF)
        val manualFocusEnabled = manualSettings?.manualFocusEnabled == true &&
            controlSupport.supportsManualFocus
        val whiteBalancePreset = manualSettings?.whiteBalancePreset ?: WhiteBalancePreset.AUTO
        val effectiveWhiteBalancePreset = if (whiteBalancePreset in controlSupport.supportedWhiteBalancePresets) {
            whiteBalancePreset
        } else {
            WhiteBalancePreset.AUTO
        }

        val isoRange = controlSupport.isoRange
        val shutterRangeMs = controlSupport.shutterRangeMs
        val clampedIso = if (manualExposureAllowed && isoRange != null) {
            manualSettings?.iso?.coerceIn(isoRange.first, isoRange.last)
        } else {
            null
        }
        val clampedShutterMs = if (manualExposureAllowed && shutterRangeMs != null) {
            manualSettings?.shutterMs?.coerceIn(shutterRangeMs.first, shutterRangeMs.last)
        } else {
            null
        }

        val maxFocusDiopters = characteristics.get(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE)
            ?: 0f
        val focusDistanceMeters = if (manualFocusEnabled) {
            val minDistanceMeters = controlSupport.minFocusDistanceMeters ?: 0.2f
            manualSettings?.focusDistanceMeters?.coerceAtLeast(minDistanceMeters)
        } else {
            null
        }
        val focusDistanceDiopters = focusDistanceMeters
            ?.takeIf { it > 0f && maxFocusDiopters > 0f }
            ?.let { (1f / it).coerceIn(0f, maxFocusDiopters) }

        val deviceRotationDegrees = when (targetRotation) {
            Surface.ROTATION_90 -> 90
            Surface.ROTATION_180 -> 180
            Surface.ROTATION_270 -> 270
            else -> 0
        }
        val jpegOrientation = if (lensFacing == CameraSelector.LENS_FACING_FRONT) {
            (sensorOrientation + deviceRotationDegrees) % 360
        } else {
            (sensorOrientation - deviceRotationDegrees + 360) % 360
        }

        val awbMode = whiteBalanceModeFor(effectiveWhiteBalancePreset)
        val aeMode = when {
            manualExposureAllowed && clampedIso != null && clampedShutterMs != null -> {
                CaptureRequest.CONTROL_AE_MODE_OFF
            }
            hasHardwareFlash -> when (flashMode) {
                CameraEngine.PhotoFlashMode.ON -> CaptureRequest.CONTROL_AE_MODE_ON_ALWAYS_FLASH
                CameraEngine.PhotoFlashMode.AUTO -> CaptureRequest.CONTROL_AE_MODE_ON_AUTO_FLASH
                CameraEngine.PhotoFlashMode.OFF -> CaptureRequest.CONTROL_AE_MODE_ON
            }
            else -> CaptureRequest.CONTROL_AE_MODE_ON
        }

        val captureNote = when {
            manualExposureRequested && !manualExposureAllowed -> {
                "Manual exposure skipped because rear flash was enabled"
            }
            manualExposureRequested && (clampedIso == null || clampedShutterMs == null) -> {
                "Manual exposure unavailable on this camera"
            }
            else -> null
        }

        return RequestConfiguration(
            afMode = if (focusDistanceDiopters != null) {
                CaptureRequest.CONTROL_AF_MODE_OFF
            } else {
                CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE
            },
            aeMode = aeMode,
            awbMode = awbMode,
            sensorSensitivity = clampedIso,
            exposureTimeNs = clampedShutterMs?.times(1_000_000L),
            focusDistanceDiopters = focusDistanceDiopters,
            jpegOrientation = jpegOrientation,
            captureNote = captureNote
        )
    }

    private fun controlSupportForCharacteristics(
        characteristics: CameraCharacteristics
    ): ManualPhotoControlSupport {
        val capabilities = characteristics.get(
            CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES
        ) ?: intArrayOf()
        val supportsManualExposure = capabilities.contains(
            CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_SENSOR
        )
        val isoRange = characteristics.get(CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE)
            ?.let { it.lower..it.upper }
        val shutterRangeMs = characteristics.get(CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE)
            ?.let { range ->
                val lowerMs = (range.lower / 1_000_000.0).roundToInt().coerceAtLeast(1)
                val upperMs = (range.upper / 1_000_000.0).roundToInt().coerceAtLeast(lowerMs)
                lowerMs..upperMs
            }
        val maxFocusDiopters = characteristics.get(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE)
            ?: 0f
        val minFocusDistanceMeters = if (maxFocusDiopters > 0f) {
            (1f / maxFocusDiopters).coerceAtLeast(0.05f)
        } else {
            null
        }
        val availableAwbModes = characteristics.get(CameraCharacteristics.CONTROL_AWB_AVAILABLE_MODES)
            ?: intArrayOf(CaptureRequest.CONTROL_AWB_MODE_AUTO)
        val supportedWhiteBalancePresets = buildSet {
            add(WhiteBalancePreset.AUTO)
            if (availableAwbModes.contains(CaptureRequest.CONTROL_AWB_MODE_DAYLIGHT)) {
                add(WhiteBalancePreset.DAYLIGHT)
            }
            if (availableAwbModes.contains(CaptureRequest.CONTROL_AWB_MODE_CLOUDY_DAYLIGHT)) {
                add(WhiteBalancePreset.CLOUDY)
            }
            if (availableAwbModes.contains(CaptureRequest.CONTROL_AWB_MODE_INCANDESCENT)) {
                add(WhiteBalancePreset.INCANDESCENT)
            }
            if (availableAwbModes.contains(CaptureRequest.CONTROL_AWB_MODE_FLUORESCENT)) {
                add(WhiteBalancePreset.FLUORESCENT)
            }
        }

        return ManualPhotoControlSupport(
            supportsManualExposure = supportsManualExposure && isoRange != null && shutterRangeMs != null,
            isoRange = isoRange,
            shutterRangeMs = shutterRangeMs,
            supportsManualFocus = maxFocusDiopters > 0f,
            minFocusDistanceMeters = minFocusDistanceMeters,
            supportedWhiteBalancePresets = supportedWhiteBalancePresets,
            hasHardwareFlash = characteristics.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        )
    }

    private fun whiteBalanceModeFor(preset: WhiteBalancePreset): Int {
        return when (preset) {
            WhiteBalancePreset.AUTO -> CaptureRequest.CONTROL_AWB_MODE_AUTO
            WhiteBalancePreset.DAYLIGHT -> CaptureRequest.CONTROL_AWB_MODE_DAYLIGHT
            WhiteBalancePreset.CLOUDY -> CaptureRequest.CONTROL_AWB_MODE_CLOUDY_DAYLIGHT
            WhiteBalancePreset.INCANDESCENT -> CaptureRequest.CONTROL_AWB_MODE_INCANDESCENT
            WhiteBalancePreset.FLUORESCENT -> CaptureRequest.CONTROL_AWB_MODE_FLUORESCENT
        }
    }

    private fun CaptureRequest.Builder.applyRequestConfiguration(configuration: RequestConfiguration) {
        set(CaptureRequest.CONTROL_AF_MODE, configuration.afMode)
        set(CaptureRequest.CONTROL_AE_MODE, configuration.aeMode)
        set(CaptureRequest.CONTROL_AWB_MODE, configuration.awbMode)
        configuration.sensorSensitivity?.let {
            set(CaptureRequest.SENSOR_SENSITIVITY, it)
        }
        configuration.exposureTimeNs?.let {
            set(CaptureRequest.SENSOR_EXPOSURE_TIME, it)
        }
        configuration.focusDistanceDiopters?.let {
            set(CaptureRequest.LENS_FOCUS_DISTANCE, it)
        }
        set(CaptureRequest.JPEG_ORIENTATION, configuration.jpegOrientation)
    }

    @SuppressLint("MissingPermission")
    private suspend fun openCamera(cameraId: String, handler: Handler): CameraDevice? {
        return suspendCancellableCoroutine { cont ->
            runCatching {
                cameraManager.openCamera(
                    cameraId,
                    object : CameraDevice.StateCallback() {
                        override fun onOpened(camera: CameraDevice) {
                            if (cont.isActive) cont.resume(camera) else camera.close()
                        }

                        override fun onDisconnected(camera: CameraDevice) {
                            camera.close()
                            if (cont.isActive) cont.resume(null)
                        }

                        override fun onError(camera: CameraDevice, error: Int) {
                            camera.close()
                            if (cont.isActive) cont.resume(null)
                        }
                    },
                    handler
                )
            }.onFailure {
                if (cont.isActive) cont.resume(null)
            }
        }
    }

    private suspend fun createSession(
        cameraDevice: CameraDevice,
        surface: android.view.Surface,
        handler: Handler
    ): CameraCaptureSession? {
        return suspendCancellableCoroutine { cont ->
            runCatching {
                cameraDevice.createCaptureSession(
                    listOf(surface),
                    object : CameraCaptureSession.StateCallback() {
                        override fun onConfigured(session: CameraCaptureSession) {
                            if (cont.isActive) cont.resume(session) else session.close()
                        }

                        override fun onConfigureFailed(session: CameraCaptureSession) {
                            session.close()
                            if (cont.isActive) cont.resume(null)
                        }
                    },
                    handler
                )
            }.onFailure {
                if (cont.isActive) cont.resume(null)
            }
        }
    }

    private fun hasCameraPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
    }

    private data class CameraSpec(
        val cameraId: String,
        val characteristics: CameraCharacteristics,
        val requestedFormat: PhotoFormat,
        val actualFormat: PhotoFormat,
        val fallbackUsed: Boolean,
        val imageFormat: Int,
        val size: Size
    )

    private data class RequestConfiguration(
        val afMode: Int,
        val aeMode: Int,
        val awbMode: Int,
        val sensorSensitivity: Int?,
        val exposureTimeNs: Long?,
        val focusDistanceDiopters: Float?,
        val jpegOrientation: Int,
        val captureNote: String?
    )
}

private inline fun <T : AutoCloseable, R> T.useAndReturn(block: () -> R): R {
    return try {
        block()
    } finally {
        runCatching { close() }
    }
}
