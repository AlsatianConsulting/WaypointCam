package dev.alsatianconsulting.waypointcam.data

import androidx.camera.core.CameraSelector

enum class CaptureMode {
    PHOTO,
    VIDEO,
    MAP
}

enum class CoordinateFormat {
    LAT_LON,
    UTM,
    MGRS
}

enum class PhotoFormat {
    JPEG,
    HEIC,
    RAW_DNG
}

enum class VideoCodec {
    AUTO,
    H264,
    H265
}

enum class VideoQualitySetting {
    SMALLEST,
    SD,
    HD,
    FHD,
    UHD
}

enum class WhiteBalancePreset {
    AUTO,
    DAYLIGHT,
    CLOUDY,
    INCANDESCENT,
    FLUORESCENT
}

data class VideoQualityOption(
    val quality: VideoQualitySetting,
    val width: Int,
    val height: Int,
    val supportedFrameRates: List<Int>
)

data class ManualPhotoControlSupport(
    val supportsManualExposure: Boolean = false,
    val isoRange: IntRange? = null,
    val shutterRangeMs: IntRange? = null,
    val supportsManualFocus: Boolean = false,
    val minFocusDistanceMeters: Float? = null,
    val supportedWhiteBalancePresets: Set<WhiteBalancePreset> = setOf(WhiteBalancePreset.AUTO),
    val hasHardwareFlash: Boolean = false
)

data class ManualPhotoCaptureSettings(
    val manualExposureEnabled: Boolean = false,
    val iso: Int = 200,
    val shutterMs: Int = 16,
    val manualFocusEnabled: Boolean = false,
    val focusDistanceMeters: Float = 2f,
    val whiteBalancePreset: WhiteBalancePreset = WhiteBalancePreset.AUTO
)

enum class AppTimeZoneMode {
    DEVICE,
    ZULU
}

enum class MeasurementSystem {
    METRIC,
    IMPERIAL
}

enum class MediaPointType {
    PHOTO,
    VIDEO
}

data class AppSettings(
    val coordinateFormat: CoordinateFormat = CoordinateFormat.LAT_LON,
    val photoFormat: PhotoFormat = PhotoFormat.JPEG,
    val videoCodec: VideoCodec = VideoCodec.H264,
    val videoQuality: VideoQualitySetting = VideoQualitySetting.SMALLEST,
    val videoFrameRate: Int = 30,
    val lensFacing: Int = CameraSelector.LENS_FACING_BACK,
    val saveRelativePath: String = "DCIM/WaypointCam",
    val showReticle: Boolean = true,
    val timeZoneMode: AppTimeZoneMode = AppTimeZoneMode.DEVICE,
    val measurementSystem: MeasurementSystem = MeasurementSystem.METRIC
)

data class Waypoint(
    val id: String,
    val label: String,
    val lat: Double,
    val lon: Double,
    val source: String = "manual",
    val createdAt: Long = System.currentTimeMillis()
)

data class PhotoPoint(
    val id: String,
    val uri: String,
    val label: String,
    val lat: Double,
    val lon: Double,
    val headingDeg: Double,
    val createdAt: Long = System.currentTimeMillis(),
    val mediaType: MediaPointType = MediaPointType.PHOTO
)

data class OrientationData(
    val azimuthDeg: Float = 0f,
    val pitchDeg: Float = 0f,
    val rollDeg: Float = 0f
)
