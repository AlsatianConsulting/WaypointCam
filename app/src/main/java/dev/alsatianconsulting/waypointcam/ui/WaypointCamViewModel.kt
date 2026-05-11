package dev.alsatianconsulting.waypointcam.ui

import android.app.Application
import android.location.Location
import android.net.Uri
import android.provider.OpenableColumns
import androidx.camera.core.CameraSelector
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.alsatianconsulting.waypointcam.camera.CameraStorage
import dev.alsatianconsulting.waypointcam.data.AppSettings
import dev.alsatianconsulting.waypointcam.data.AppTimeZoneMode
import dev.alsatianconsulting.waypointcam.data.CaptureMode
import dev.alsatianconsulting.waypointcam.data.CoordinateFormat
import dev.alsatianconsulting.waypointcam.data.MediaPointType
import dev.alsatianconsulting.waypointcam.data.MeasurementSystem
import dev.alsatianconsulting.waypointcam.data.OrientationData
import dev.alsatianconsulting.waypointcam.data.PhotoFormat
import dev.alsatianconsulting.waypointcam.data.PhotoPoint
import dev.alsatianconsulting.waypointcam.data.SettingsRepository
import dev.alsatianconsulting.waypointcam.data.VideoCodec
import dev.alsatianconsulting.waypointcam.data.VideoQualitySetting
import dev.alsatianconsulting.waypointcam.data.Waypoint
import dev.alsatianconsulting.waypointcam.data.WaypointRepository
import dev.alsatianconsulting.waypointcam.location.LocationTracker
import dev.alsatianconsulting.waypointcam.sensor.OrientationTracker
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

class WaypointCamViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsRepository = SettingsRepository(application)
    private val waypointRepository = WaypointRepository(application)
    private val orientationTracker = OrientationTracker(application)
    private val locationTracker = LocationTracker(application)

    val settings: StateFlow<AppSettings> = settingsRepository.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppSettings()
    )

    val waypoints: StateFlow<List<Waypoint>> = waypointRepository.waypointFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    val mediaPoints: StateFlow<List<PhotoPoint>> = waypointRepository.photoPointsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )
    val photoPoints: StateFlow<List<PhotoPoint>> = mediaPoints

    private val _captureMode = MutableStateFlow(CaptureMode.PHOTO)
    val captureMode = _captureMode.asStateFlow()

    private val _orientation = MutableStateFlow(OrientationData())
    val orientation = _orientation.asStateFlow()

    private val _location = MutableStateFlow<Location?>(null)
    val location = _location.asStateFlow()

    private val _showSettings = MutableStateFlow(false)
    val showSettings = _showSettings.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages = _messages.asSharedFlow()

    private val _hardwareActions = MutableSharedFlow<HardwareAction>(extraBufferCapacity = 8)
    val hardwareActions = _hardwareActions.asSharedFlow()

    private var locationJob: Job? = null

    init {
        viewModelScope.launch {
            orientationTracker.orientationFlow().collect { _orientation.value = it }
        }
        startLocationUpdates()
    }

    fun onPermissionsUpdated(locationGranted: Boolean) {
        if (locationGranted) startLocationUpdates()
    }

    fun setCaptureMode(mode: CaptureMode) {
        _captureMode.value = mode
    }

    fun toggleLens() {
        viewModelScope.launch {
            val newFacing = if (settings.value.lensFacing == CameraSelector.LENS_FACING_BACK) {
                CameraSelector.LENS_FACING_FRONT
            } else {
                CameraSelector.LENS_FACING_BACK
            }
            settingsRepository.updateLensFacing(newFacing)
        }
    }

    fun setShowSettings(show: Boolean) {
        _showSettings.value = show
    }

    fun addManualWaypoint(label: String, lat: Double, lon: Double) {
        viewModelScope.launch {
            waypointRepository.addWaypoint(
                Waypoint(
                    id = UUID.randomUUID().toString(),
                    label = label,
                    lat = lat,
                    lon = lon,
                    source = "manual"
                )
            )
            emitMessage("Waypoint added: $label")
        }
    }

    fun appendImportedWaypoints(imported: List<Waypoint>, announce: Boolean = true) {
        viewModelScope.launch {
            waypointRepository.addWaypoints(imported)
            if (announce) {
                emitMessage("Imported ${imported.size} waypoint(s)")
            }
        }
    }

    fun replaceImportedWaypoints(imported: List<Waypoint>, announce: Boolean = true) {
        viewModelScope.launch {
            waypointRepository.replaceWaypoints(imported)
            if (announce) {
                emitMessage("Replaced waypoints with ${imported.size} imported item(s)")
            }
        }
    }

    fun renameWaypoint(waypointId: String, newLabel: String) {
        viewModelScope.launch {
            val trimmed = newLabel.trim()
            if (trimmed.isBlank()) {
                emitMessage("Waypoint name cannot be blank")
                return@launch
            }
            waypointRepository.renameWaypoint(waypointId, trimmed)
            emitMessage("Waypoint renamed: $trimmed")
        }
    }

    fun updateWaypoint(waypointId: String, newLabel: String, lat: Double, lon: Double) {
        viewModelScope.launch {
            val trimmed = newLabel.trim()
            if (trimmed.isBlank()) {
                emitMessage("Waypoint name cannot be blank")
                return@launch
            }
            if (!lat.isFinite() || !lon.isFinite()) {
                emitMessage("Waypoint location is invalid")
                return@launch
            }
            waypointRepository.updateWaypoint(waypointId, trimmed, lat, lon)
            emitMessage("Waypoint updated: $trimmed")
        }
    }

    fun deleteWaypoint(waypointId: String) {
        viewModelScope.launch {
            val label = waypoints.value.firstOrNull { it.id == waypointId }?.label ?: "Waypoint"
            waypointRepository.deleteWaypoint(waypointId)
            emitMessage("Waypoint removed: $label")
        }
    }

    fun clearWaypoints() {
        viewModelScope.launch {
            val count = waypoints.value.size
            waypointRepository.clearWaypoints()
            emitMessage("Cleared $count waypoint(s)")
        }
    }

    fun addPhotoPoint(uri: String, lat: Double, lon: Double, headingDeg: Double) {
        addMediaPoint(
            uri = uri,
            lat = lat,
            lon = lon,
            headingDeg = headingDeg,
            mediaType = MediaPointType.PHOTO
        )
    }

    fun addVideoPoint(uri: String, lat: Double, lon: Double, headingDeg: Double) {
        addMediaPoint(
            uri = uri,
            lat = lat,
            lon = lon,
            headingDeg = headingDeg,
            mediaType = MediaPointType.VIDEO
        )
    }

    private fun addMediaPoint(
        uri: String,
        lat: Double,
        lon: Double,
        headingDeg: Double,
        mediaType: MediaPointType
    ) {
        viewModelScope.launch {
            val countForType = mediaPoints.value.count { it.mediaType == mediaType } + 1
            val label = when (mediaType) {
                MediaPointType.PHOTO -> "Photo $countForType"
                MediaPointType.VIDEO -> "Video $countForType"
            }
            waypointRepository.addPhotoPoint(
                PhotoPoint(
                    id = UUID.randomUUID().toString(),
                    uri = uri,
                    label = label,
                    lat = lat,
                    lon = lon,
                    headingDeg = headingDeg,
                    mediaType = mediaType
                )
            )
        }
    }

    fun deleteMediaPoint(photoPointId: String) {
        viewModelScope.launch {
            val photoPoint = mediaPoints.value.firstOrNull { it.id == photoPointId } ?: return@launch
            val photoUri = runCatching { Uri.parse(photoPoint.uri) }.getOrNull()
            val application = getApplication<Application>()
            val displayName = photoUri?.let(::displayNameForUri) ?: photoPoint.label
            val deletedMedia = photoUri?.let { CameraStorage.deleteMedia(application, it) } == true
            val mediaStillExists = photoUri?.let { mediaExists(application, it) } == true
            val mediaLabel = when (photoPoint.mediaType) {
                MediaPointType.PHOTO -> "photo"
                MediaPointType.VIDEO -> "video"
            }

            if (photoUri != null && mediaStillExists && !deletedMedia) {
                emitMessage("Unable to delete $mediaLabel from device: $displayName")
                return@launch
            }

            waypointRepository.deletePhotoPoint(photoPointId)
            emitMessage(
                if (deletedMedia) {
                    "${mediaLabel.replaceFirstChar { it.uppercase() }} removed: $displayName"
                } else {
                    "${mediaLabel.replaceFirstChar { it.uppercase() }} entry removed: $displayName"
                }
            )
        }
    }

    fun clearMediaPoints() {
        viewModelScope.launch {
            val currentMediaPoints = mediaPoints.value
            if (currentMediaPoints.isEmpty()) {
                emitMessage("No media to clear")
                return@launch
            }

            val application = getApplication<Application>()
            val survivors = mutableListOf<PhotoPoint>()
            var clearedCount = 0
            var failedCount = 0

            currentMediaPoints.forEach { mediaPoint ->
                val mediaUri = runCatching { Uri.parse(mediaPoint.uri) }.getOrNull()
                val existedBeforeDelete = mediaUri?.let { mediaExists(application, it) } == true
                val deletedMedia = mediaUri?.let { CameraStorage.deleteMedia(application, it) } == true
                val mediaStillExists = mediaUri?.let { mediaExists(application, it) } == true

                if (mediaUri != null && existedBeforeDelete && mediaStillExists && !deletedMedia) {
                    survivors += mediaPoint
                    failedCount += 1
                } else {
                    clearedCount += 1
                }
            }

            waypointRepository.replacePhotoPoints(survivors)

            val summary = when {
                clearedCount > 0 && failedCount > 0 ->
                    "Cleared $clearedCount media item(s), $failedCount could not be deleted"
                clearedCount > 0 ->
                    "Cleared $clearedCount media item(s)"
                else ->
                    "Unable to delete $failedCount media item(s) from device"
            }
            emitMessage(summary)
        }
    }

    fun deletePhotoPoint(photoPointId: String) {
        deleteMediaPoint(photoPointId)
    }

    fun updateCoordinateFormat(format: CoordinateFormat) {
        viewModelScope.launch { settingsRepository.updateCoordinateFormat(format) }
    }

    fun updatePhotoFormat(format: PhotoFormat) {
        viewModelScope.launch {
            settingsRepository.updatePhotoFormat(PhotoFormat.JPEG)
            if (format != PhotoFormat.JPEG) {
                emitMessage("Photo format is fixed to JPEG.")
            }
        }
    }

    fun updateVideoCodec(codec: VideoCodec) {
        viewModelScope.launch {
            settingsRepository.updateVideoCodec(codec)
            if (codec != VideoCodec.AUTO) {
                emitMessage("Codec preference saved. Recorder may fallback based on device support.")
            }
        }
    }

    fun updateVideoQuality(quality: VideoQualitySetting) {
        viewModelScope.launch { settingsRepository.updateVideoQuality(quality) }
    }

    fun updateVideoFrameRate(frameRate: Int) {
        viewModelScope.launch { settingsRepository.updateVideoFrameRate(frameRate) }
    }

    fun updateSaveRelativePath(path: String) {
        viewModelScope.launch { settingsRepository.updateSaveRelativePath(path) }
    }

    fun updateShowReticle(show: Boolean) {
        viewModelScope.launch { settingsRepository.updateShowReticle(show) }
    }

    fun updateTimeZoneMode(mode: AppTimeZoneMode) {
        viewModelScope.launch { settingsRepository.updateTimeZoneMode(mode) }
    }

    fun updateMeasurementSystem(system: MeasurementSystem) {
        viewModelScope.launch { settingsRepository.updateMeasurementSystem(system) }
    }

    fun onVolumeUpPressed() {
        _hardwareActions.tryEmit(HardwareAction.TakePhoto)
    }

    private fun startLocationUpdates() {
        locationJob?.cancel()
        locationJob = viewModelScope.launch {
            locationTracker.locationFlow().collect { _location.value = it }
        }
    }

    private suspend fun emitMessage(message: String) {
        _messages.emit(message)
    }

    private fun displayNameForUri(uri: Uri): String {
        val application = getApplication<Application>()
        val displayName = runCatching {
            application.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                val columnIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (columnIndex >= 0 && cursor.moveToFirst()) cursor.getString(columnIndex) else null
            }
        }.getOrNull()

        return displayName
            ?.takeIf { it.isNotBlank() }
            ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
            ?: "Photo"
    }

    private fun mediaExists(application: Application, uri: Uri): Boolean {
        return runCatching {
            when (uri.scheme) {
                "content" -> application.contentResolver.openFileDescriptor(uri, "r")?.use { true } == true
                "file" -> uri.path?.let { java.io.File(it).exists() } == true
                else -> false
            }
        }.getOrDefault(false)
    }

    sealed interface HardwareAction {
        data object TakePhoto : HardwareAction
    }
}
