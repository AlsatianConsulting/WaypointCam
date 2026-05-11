package dev.alsatianconsulting.waypointcam.data

import android.content.Context
import androidx.camera.core.CameraSelector
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "waypointcam_settings")
private const val DEFAULT_SAVE_PATH = "DCIM/WaypointCam"

class SettingsRepository(private val context: Context) {

    private object Keys {
        val COORD_FORMAT = stringPreferencesKey("coordinate_format")
        val PHOTO_FORMAT = stringPreferencesKey("photo_format")
        val VIDEO_CODEC = stringPreferencesKey("video_codec")
        val VIDEO_QUALITY = stringPreferencesKey("video_quality")
        val VIDEO_FRAME_RATE = intPreferencesKey("video_frame_rate")
        val LENS_FACING = intPreferencesKey("lens_facing")
        val SAVE_RELATIVE_PATH = stringPreferencesKey("save_relative_path")
        val SHOW_RETICLE = booleanPreferencesKey("show_reticle")
        val TIME_ZONE_MODE = stringPreferencesKey("time_zone_mode")
        val MEASUREMENT_SYSTEM = stringPreferencesKey("measurement_system")
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map(::toAppSettings)

    suspend fun updateCoordinateFormat(format: CoordinateFormat) {
        context.dataStore.edit { it[Keys.COORD_FORMAT] = format.name }
    }

    suspend fun updatePhotoFormat(format: PhotoFormat) {
        context.dataStore.edit { it[Keys.PHOTO_FORMAT] = PhotoFormat.JPEG.name }
    }

    suspend fun updateVideoCodec(codec: VideoCodec) {
        context.dataStore.edit { it[Keys.VIDEO_CODEC] = codec.name }
    }

    suspend fun updateVideoQuality(quality: VideoQualitySetting) {
        context.dataStore.edit { it[Keys.VIDEO_QUALITY] = quality.name }
    }

    suspend fun updateVideoFrameRate(frameRate: Int) {
        context.dataStore.edit { it[Keys.VIDEO_FRAME_RATE] = frameRate.coerceAtLeast(1) }
    }

    suspend fun updateLensFacing(lensFacing: Int) {
        context.dataStore.edit { it[Keys.LENS_FACING] = lensFacing }
    }

    suspend fun updateSaveRelativePath(path: String) {
        context.dataStore.edit { it[Keys.SAVE_RELATIVE_PATH] = sanitizeSavePath(path) }
    }

    suspend fun updateShowReticle(show: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_RETICLE] = show }
    }

    suspend fun updateTimeZoneMode(mode: AppTimeZoneMode) {
        context.dataStore.edit { it[Keys.TIME_ZONE_MODE] = mode.name }
    }

    suspend fun updateMeasurementSystem(system: MeasurementSystem) {
        context.dataStore.edit { it[Keys.MEASUREMENT_SYSTEM] = system.name }
    }

    private fun toAppSettings(prefs: Preferences): AppSettings {
        return AppSettings(
            coordinateFormat = enumOrDefault(
                prefs[Keys.COORD_FORMAT],
                CoordinateFormat.LAT_LON
            ),
            photoFormat = PhotoFormat.JPEG,
            videoCodec = enumOrDefault(prefs[Keys.VIDEO_CODEC], VideoCodec.H264),
            videoQuality = enumOrDefault(prefs[Keys.VIDEO_QUALITY], VideoQualitySetting.SMALLEST),
            videoFrameRate = (prefs[Keys.VIDEO_FRAME_RATE] ?: 30).coerceAtLeast(1),
            lensFacing = prefs[Keys.LENS_FACING] ?: CameraSelector.LENS_FACING_BACK,
            saveRelativePath = sanitizeSavePath(prefs[Keys.SAVE_RELATIVE_PATH]),
            showReticle = prefs[Keys.SHOW_RETICLE] ?: true,
            timeZoneMode = enumOrDefault(prefs[Keys.TIME_ZONE_MODE], AppTimeZoneMode.DEVICE),
            measurementSystem = enumOrDefault(
                prefs[Keys.MEASUREMENT_SYSTEM],
                MeasurementSystem.METRIC
            )
        )
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(name: String?, default: T): T {
        if (name.isNullOrBlank()) return default
        return runCatching { enumValueOf<T>(name) }.getOrDefault(default)
    }

    private fun sanitizeSavePath(path: String?): String {
        val raw = path.orEmpty().trim()
        if (raw.isBlank()) return DEFAULT_SAVE_PATH

        val normalized = raw.replace('\\', '/')
            .removePrefix("/")
            .removePrefix("storage/emulated/0/")
            .removePrefix("sdcard/")
            .removePrefix("0/")
            .split('/')
            .filter { it.isNotBlank() && it != "." && it != ".." }
            .joinToString("/")

        if (normalized.isBlank()) {
            return DEFAULT_SAVE_PATH
        }

        return normalized
    }
}
