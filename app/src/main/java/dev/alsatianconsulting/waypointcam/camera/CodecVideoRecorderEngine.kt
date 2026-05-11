package dev.alsatianconsulting.waypointcam.camera

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.media.CamcorderProfile
import android.media.MediaCodecList
import android.media.MediaFormat
import android.media.MediaRecorder
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.ParcelFileDescriptor
import android.util.Size
import androidx.camera.core.CameraSelector
import androidx.core.content.ContextCompat
import dev.alsatianconsulting.waypointcam.data.VideoCodec
import dev.alsatianconsulting.waypointcam.data.VideoQualitySetting
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

class CodecVideoRecorderEngine(private val context: Context) {

    data class StartResult(
        val uriString: String,
        val displayName: String,
        val codec: VideoCodec,
        val width: Int,
        val height: Int
    )

    data class StopResult(
        val uriString: String,
        val displayName: String,
        val codec: VideoCodec,
        val success: Boolean,
        val errorMessage: String? = null
    )

    private val appContext = context.applicationContext
    private val cameraManager = appContext.getSystemService(Context.CAMERA_SERVICE) as CameraManager

    @Volatile
    private var active: ActiveRecording? = null

    suspend fun startRecording(
        lensFacing: Int,
        codec: VideoCodec,
        quality: VideoQualitySetting,
        relativePath: String,
        withAudio: Boolean
    ): StartResult? {
        if (codec == VideoCodec.AUTO) return null
        if (active != null) return null
        if (!hasCameraPermission()) return null

        val mimeType = codecMime(codec) ?: return null
        if (!isEncoderSupported(mimeType)) return null

        return withContext(Dispatchers.IO) {
            val cameraSpec = selectCamera(lensFacing) ?: return@withContext null
            val profile = resolveProfile(
                cameraId = cameraSpec.cameraId,
                characteristics = cameraSpec.characteristics,
                quality = quality,
                codec = codec,
                withAudio = withAudio
            ) ?: return@withContext null

            val pending = CameraStorage.createPendingVideoEntry(
                context = appContext,
                relativePath = relativePath
            ) ?: return@withContext null

            val pfd = appContext.contentResolver.openFileDescriptor(pending.uri, "rw")
            if (pfd == null) {
                CameraStorage.deleteMedia(appContext, pending.uri)
                return@withContext null
            }

            val handlerThread = HandlerThread("CodecVideoRecord").apply { start() }
            val handler = Handler(handlerThread.looper)

            var cameraDevice: CameraDevice? = null
            var session: CameraCaptureSession? = null
            var recorder: MediaRecorder? = null

            try {
                cameraDevice = openCamera(cameraSpec.cameraId, handler) ?: return@withContext null
                recorder = createRecorder(profile, pfd, withAudio)
                val recorderSurface = recorder.surface

                session = createSession(cameraDevice, listOf(recorderSurface), handler)
                    ?: return@withContext null

                val request = cameraDevice.createCaptureRequest(CameraDevice.TEMPLATE_RECORD).apply {
                    addTarget(recorderSurface)
                    set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_VIDEO)
                    set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
                }.build()

                session.setRepeatingRequest(request, null, handler)
                recorder.start()

                active = ActiveRecording(
                    pending = pending,
                    codec = codec,
                    pfd = pfd,
                    handlerThread = handlerThread,
                    cameraDevice = cameraDevice,
                    session = session,
                    recorder = recorder
                )

                StartResult(
                    uriString = pending.uri.toString(),
                    displayName = pending.displayName,
                    codec = codec,
                    width = profile.width,
                    height = profile.height
                )
            } catch (t: Throwable) {
                runCatching { recorder?.reset() }
                runCatching { recorder?.release() }
                runCatching { session?.close() }
                runCatching { cameraDevice?.close() }
                runCatching { pfd.close() }
                runCatching { handlerThread.quitSafely() }
                runCatching { handlerThread.join(500L) }
                CameraStorage.deleteMedia(appContext, pending.uri)
                null
            }
        }
    }

    suspend fun stopRecording(): StopResult? {
        val recording = active ?: return null
        active = null

        return withContext(Dispatchers.IO) {
            var success = true
            var errorMessage: String? = null

            runCatching {
                recording.recorder.stop()
            }.onFailure {
                success = false
                errorMessage = it.message ?: "Recorder stop failed"
            }

            runCatching { recording.recorder.reset() }
            runCatching { recording.recorder.release() }
            runCatching { recording.session.stopRepeating() }
            runCatching { recording.session.abortCaptures() }
            runCatching { recording.session.close() }
            runCatching { recording.cameraDevice.close() }
            runCatching { recording.pfd.close() }
            runCatching { recording.handlerThread.quitSafely() }
            runCatching { recording.handlerThread.join(500L) }

            if (success) {
                if (!CameraStorage.finalizePendingMedia(appContext, recording.pending.uri)) {
                    success = false
                    errorMessage = "Failed to finalize video in MediaStore"
                }
            }

            if (!success) {
                CameraStorage.deleteMedia(appContext, recording.pending.uri)
            }

            StopResult(
                uriString = recording.pending.uri.toString(),
                displayName = recording.pending.displayName,
                codec = recording.codec,
                success = success,
                errorMessage = errorMessage
            )
        }
    }

    fun shutdown() {
        val recording = active ?: return
        active = null

        var success = true
        runCatching { recording.recorder.stop() }.onFailure { success = false }
        runCatching { recording.recorder.reset() }
        runCatching { recording.recorder.release() }
        runCatching { recording.session.stopRepeating() }
        runCatching { recording.session.abortCaptures() }
        runCatching { recording.session.close() }
        runCatching { recording.cameraDevice.close() }
        runCatching { recording.pfd.close() }
        runCatching { recording.handlerThread.quitSafely() }
        runCatching { recording.handlerThread.join(500L) }

        if (success) {
            if (!CameraStorage.finalizePendingMedia(appContext, recording.pending.uri)) {
                CameraStorage.deleteMedia(appContext, recording.pending.uri)
            }
        } else {
            CameraStorage.deleteMedia(appContext, recording.pending.uri)
        }
    }

    fun isRecording(): Boolean = active != null

    private fun createRecorder(
        profile: RecordingProfile,
        pfd: ParcelFileDescriptor,
        withAudio: Boolean
    ): MediaRecorder {
        val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(appContext)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }

        recorder.setVideoSource(MediaRecorder.VideoSource.SURFACE)
        if (withAudio) {
            recorder.setAudioSource(MediaRecorder.AudioSource.MIC)
        }

        recorder.setOutputFormat(profile.outputFormat)
        recorder.setVideoEncoder(profile.videoEncoder)
        recorder.setVideoEncodingBitRate(profile.videoBitRate)
        recorder.setVideoFrameRate(profile.frameRate)
        recorder.setVideoSize(profile.width, profile.height)

        if (withAudio && profile.audioEncoder != null) {
            recorder.setAudioEncoder(profile.audioEncoder)
            recorder.setAudioEncodingBitRate(profile.audioBitRate)
            recorder.setAudioSamplingRate(profile.audioSampleRate)
            recorder.setAudioChannels(profile.audioChannels)
        }

        recorder.setOutputFile(pfd.fileDescriptor)
        recorder.prepare()
        return recorder
    }

    private fun resolveProfile(
        cameraId: String,
        characteristics: CameraCharacteristics,
        quality: VideoQualitySetting,
        codec: VideoCodec,
        withAudio: Boolean
    ): RecordingProfile? {
        val codecValue = when (codec) {
            VideoCodec.H264 -> MediaRecorder.VideoEncoder.H264
            VideoCodec.H265 -> MediaRecorder.VideoEncoder.HEVC
            VideoCodec.AUTO -> return null
        }

        qualityCandidates(quality).forEach { qualityConst ->
            val profiles = runCatching { CamcorderProfile.getAll(cameraId, qualityConst) }
                .getOrNull()
                ?: return@forEach

            val video = profiles.videoProfiles.firstOrNull { it.codec == codecValue }
                ?: return@forEach

            val audioProfile = if (withAudio) {
                profiles.audioProfiles.firstOrNull()
            } else {
                null
            }

            return RecordingProfile(
                width = video.width,
                height = video.height,
                frameRate = video.frameRate.coerceIn(15, 60),
                videoBitRate = video.bitrate,
                outputFormat = MediaRecorder.OutputFormat.MPEG_4,
                videoEncoder = codecValue,
                audioEncoder = audioProfile?.codec,
                audioBitRate = audioProfile?.bitrate ?: 128_000,
                audioSampleRate = audioProfile?.sampleRate ?: 48_000,
                audioChannels = audioProfile?.channels ?: 1
            )
        }

        val map = characteristics.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
            ?: return null
        val fallbackSize = pickFallbackVideoSize(map.getOutputSizes(MediaRecorder::class.java), quality)
            ?: return null

        return RecordingProfile(
            width = fallbackSize.width,
            height = fallbackSize.height,
            frameRate = 30,
            videoBitRate = ((fallbackSize.width * fallbackSize.height * 30) / 2).coerceAtLeast(2_000_000),
            outputFormat = MediaRecorder.OutputFormat.MPEG_4,
            videoEncoder = codecValue,
            audioEncoder = if (withAudio) MediaRecorder.AudioEncoder.AAC else null,
            audioBitRate = 128_000,
            audioSampleRate = 48_000,
            audioChannels = 1
        )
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

    private fun selectCamera(lensFacing: Int): CameraSelection? {
        val targetFacing = if (lensFacing == CameraSelector.LENS_FACING_FRONT) {
            CameraCharacteristics.LENS_FACING_FRONT
        } else {
            CameraCharacteristics.LENS_FACING_BACK
        }

        for (cameraId in cameraManager.cameraIdList) {
            val chars = cameraManager.getCameraCharacteristics(cameraId)
            if (chars.get(CameraCharacteristics.LENS_FACING) == targetFacing) {
                return CameraSelection(cameraId, chars)
            }
        }
        return null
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
        surfaces: List<android.view.Surface>,
        handler: Handler
    ): CameraCaptureSession? {
        return suspendCancellableCoroutine { cont ->
            runCatching {
                cameraDevice.createCaptureSession(
                    surfaces,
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

    private fun codecMime(codec: VideoCodec): String? {
        return when (codec) {
            VideoCodec.H264 -> MediaFormat.MIMETYPE_VIDEO_AVC
            VideoCodec.H265 -> MediaFormat.MIMETYPE_VIDEO_HEVC
            VideoCodec.AUTO -> null
        }
    }

    private fun isEncoderSupported(mimeType: String): Boolean {
        val list = MediaCodecList(MediaCodecList.REGULAR_CODECS)
        return list.codecInfos.any { info ->
            info.isEncoder && info.supportedTypes.any { it.equals(mimeType, ignoreCase = true) }
        }
    }

    private fun hasCameraPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
    }

    private data class CameraSelection(
        val cameraId: String,
        val characteristics: CameraCharacteristics
    )

    private data class RecordingProfile(
        val width: Int,
        val height: Int,
        val frameRate: Int,
        val videoBitRate: Int,
        val outputFormat: Int,
        val videoEncoder: Int,
        val audioEncoder: Int?,
        val audioBitRate: Int,
        val audioSampleRate: Int,
        val audioChannels: Int
    )

    private data class ActiveRecording(
        val pending: CameraStorage.PendingMedia,
        val codec: VideoCodec,
        val pfd: ParcelFileDescriptor,
        val handlerThread: HandlerThread,
        val cameraDevice: CameraDevice,
        val session: CameraCaptureSession,
        val recorder: MediaRecorder
    )
}
