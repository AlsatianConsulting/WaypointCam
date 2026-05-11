package dev.alsatianconsulting.waypointcam.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.content.res.Configuration as AndroidConfiguration
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.graphics.Path
import android.location.Geocoder
import android.location.Location
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.Surface
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FlashAuto
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.alsatianconsulting.waypointcam.R
import dev.alsatianconsulting.waypointcam.camera.AdvancedStillCaptureEngine
import dev.alsatianconsulting.waypointcam.camera.CameraEngine
import dev.alsatianconsulting.waypointcam.camera.CameraStorage
import dev.alsatianconsulting.waypointcam.data.AppSettings
import dev.alsatianconsulting.waypointcam.data.AppTimeZoneMode
import dev.alsatianconsulting.waypointcam.data.CaptureMode
import dev.alsatianconsulting.waypointcam.data.CoordinateFormat
import dev.alsatianconsulting.waypointcam.data.ManualPhotoCaptureSettings
import dev.alsatianconsulting.waypointcam.data.MediaPointType
import dev.alsatianconsulting.waypointcam.data.MeasurementSystem
import dev.alsatianconsulting.waypointcam.data.OrientationData
import dev.alsatianconsulting.waypointcam.data.PhotoFormat
import dev.alsatianconsulting.waypointcam.data.PhotoPoint
import dev.alsatianconsulting.waypointcam.data.VideoCodec
import dev.alsatianconsulting.waypointcam.data.VideoQualityOption
import dev.alsatianconsulting.waypointcam.data.VideoQualitySetting
import dev.alsatianconsulting.waypointcam.data.Waypoint
import dev.alsatianconsulting.waypointcam.data.WhiteBalancePreset
import dev.alsatianconsulting.waypointcam.util.ArMarkerOverlayState
import dev.alsatianconsulting.waypointcam.util.findTappedArMarker
import dev.alsatianconsulting.waypointcam.util.drawProjectedArMarkers
import dev.alsatianconsulting.waypointcam.util.projectArMarkers
import dev.alsatianconsulting.waypointcam.util.CoordinateFormatter
import dev.alsatianconsulting.waypointcam.util.WaypointFileIo
import dev.alsatianconsulting.waypointcam.util.filterDuplicateImportedWaypoints
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon
import org.osmdroid.views.overlay.infowindow.InfoWindow
import org.osmdroid.views.overlay.infowindow.MarkerInfoWindow
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.suspendCancellableCoroutine

private data class RecentCapturePreview(
    val uri: Uri,
    val mimeType: String?
)

private enum class WaypointImportMode(val label: String) {
    MERGE("Merge"),
    REPLACE_EXISTING("Replace Existing")
}

private data class LastWaypointImport(
    val summary: String,
    val fileName: String,
    val importedAt: String,
    val mode: WaypointImportMode
)

private data class MapOverlayRenderState(
    val waypointSignature: String,
    val mediaSignature: String,
    val format: CoordinateFormat
)

@Composable
private fun mapFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    disabledTextColor = WaypointMutedText.copy(alpha = 0.75f),
    focusedLabelColor = WaypointOrange,
    unfocusedLabelColor = WaypointMutedText,
    disabledLabelColor = WaypointMutedText.copy(alpha = 0.55f),
    cursorColor = WaypointOrange,
    focusedBorderColor = WaypointOrange,
    unfocusedBorderColor = WaypointOrangeDeep,
    disabledBorderColor = WaypointOrangeDeep.copy(alpha = 0.45f),
    focusedContainerColor = WaypointPanelRaised,
    unfocusedContainerColor = WaypointPanel,
    disabledContainerColor = WaypointPanel.copy(alpha = 0.85f)
)

@Composable
private fun WaypointButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    destructive: Boolean = false,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit
) {
    val containerColor = if (destructive) WaypointDestructive else WaypointOrange
    val contentColor = if (destructive) Color.White else WaypointBlack
    val disabledContainerColor = if (destructive) {
        WaypointDestructiveDeep.copy(alpha = 0.75f)
    } else {
        WaypointOrangeDeep.copy(alpha = 0.75f)
    }
    Button(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        contentPadding = contentPadding,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.2.dp, WaypointBlack),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = disabledContainerColor,
            disabledContentColor = contentColor.copy(alpha = 0.5f)
        ),
        content = content
    )
}

@Composable
private fun WaypointFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val containerColor = when {
        !enabled && selected -> WaypointOrangeDeep.copy(alpha = 0.6f)
        !enabled -> WaypointPanel.copy(alpha = 0.8f)
        selected -> WaypointOrange
        else -> WaypointPanel
    }
    val contentColor = when {
        !enabled && selected -> WaypointBlack.copy(alpha = 0.55f)
        !enabled -> WaypointOrangeHighlight.copy(alpha = 0.55f)
        selected -> WaypointBlack
        else -> WaypointOrangeHighlight
    }
    val borderColor = if (selected) WaypointBlack else WaypointOrangeDeep.copy(alpha = if (enabled) 1f else 0.45f)

    Surface(
        modifier = modifier
            .clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            CompositionLocalProvider(LocalContentColor provides contentColor) {
                label()
            }
        }
    }
}

@Composable
private fun WaypointIconSurfaceButton(
    onClick: () -> Unit,
    imageVector: ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier,
    size: androidx.compose.ui.unit.Dp = 38.dp,
    containerColor: Color = WaypointOrangeWarm,
    tint: Color = WaypointBlack,
    borderColor: Color = WaypointBlack
) {
    Surface(
        modifier = modifier.size(size),
        shape = CircleShape,
        color = containerColor,
        border = BorderStroke(1.2.dp, borderColor)
    ) {
        IconButton(
            onClick = onClick,
            modifier = Modifier.fillMaxSize()
        ) {
            Icon(
                imageVector = imageVector,
                contentDescription = contentDescription,
                tint = tint
            )
        }
    }
}

@Composable
private fun waypointSwitchColors() = SwitchDefaults.colors(
    checkedThumbColor = WaypointBlack,
    checkedTrackColor = WaypointOrange,
    checkedBorderColor = WaypointBlack,
    uncheckedThumbColor = WaypointOrangeHighlight,
    uncheckedTrackColor = WaypointPanelActive,
    uncheckedBorderColor = WaypointOrangeDeep
)

private enum class MarkerLocationInputMode(
    val chipLabel: String,
    val coordinateFormat: CoordinateFormat?
) {
    LAT_LON("LAT/LON", CoordinateFormat.LAT_LON),
    UTM("UTM", CoordinateFormat.UTM),
    MGRS("MGRS", CoordinateFormat.MGRS),
    ADDRESS("Address", null)
}

private enum class PointExportFormat(val label: String) {
    CSV("CSV"),
    KML("KML"),
    KMZ("KMZ")
}

private fun markerLocationFieldLabel(mode: MarkerLocationInputMode): String {
    return when (mode) {
        MarkerLocationInputMode.LAT_LON -> "Lat, Lon"
        MarkerLocationInputMode.UTM -> "UTM (e.g. 11N 377299 3762155)"
        MarkerLocationInputMode.MGRS -> "MGRS (e.g. 11SMT 77299 62155)"
        MarkerLocationInputMode.ADDRESS -> "Address"
    }
}

private fun markerLocationInputModeForFormat(format: CoordinateFormat): MarkerLocationInputMode {
    return when (format) {
        CoordinateFormat.LAT_LON -> MarkerLocationInputMode.LAT_LON
        CoordinateFormat.UTM -> MarkerLocationInputMode.UTM
        CoordinateFormat.MGRS -> MarkerLocationInputMode.MGRS
    }
}

private fun formatForMarkerInput(
    mode: MarkerLocationInputMode,
    lat: Double,
    lon: Double
): String {
    val coordinateFormat = mode.coordinateFormat ?: CoordinateFormat.LAT_LON
    return CoordinateFormatter.format(coordinateFormat, lat, lon)
}

private suspend fun geocodeAddressOrNull(
    context: Context,
    query: String
): Pair<Double, Double>? = suspendCancellableCoroutine { continuation ->
    if (!Geocoder.isPresent()) {
        continuation.resume(null)
        return@suspendCancellableCoroutine
    }

    val geocoder = Geocoder(context, Locale.getDefault())
    runCatching {
        geocoder.getFromLocationName(
            query,
            1,
            object : Geocoder.GeocodeListener {
                override fun onGeocode(addresses: MutableList<android.location.Address>) {
                    if (!continuation.isActive) return
                    val first = addresses.firstOrNull()
                    continuation.resume(first?.latitude?.let { lat ->
                        first.longitude.let { lon -> lat to lon }
                    })
                }

                override fun onError(errorMessage: String?) {
                    if (continuation.isActive) {
                        continuation.resume(null)
                    }
                }
            }
        )
    }.onFailure {
        if (continuation.isActive) {
            continuation.resume(null)
        }
    }
}

private fun nextPhotoFlashMode(mode: CameraEngine.PhotoFlashMode): CameraEngine.PhotoFlashMode {
    return when (mode) {
        CameraEngine.PhotoFlashMode.OFF -> CameraEngine.PhotoFlashMode.AUTO
        CameraEngine.PhotoFlashMode.AUTO -> CameraEngine.PhotoFlashMode.ON
        CameraEngine.PhotoFlashMode.ON -> CameraEngine.PhotoFlashMode.OFF
    }
}

private fun photoFlashIcon(mode: CameraEngine.PhotoFlashMode): ImageVector {
    return when (mode) {
        CameraEngine.PhotoFlashMode.OFF -> Icons.Filled.FlashOff
        CameraEngine.PhotoFlashMode.AUTO -> Icons.Filled.FlashAuto
        CameraEngine.PhotoFlashMode.ON -> Icons.Filled.FlashOn
    }
}

private fun photoFlashLabel(mode: CameraEngine.PhotoFlashMode): String {
    return when (mode) {
        CameraEngine.PhotoFlashMode.OFF -> "Flash Off"
        CameraEngine.PhotoFlashMode.AUTO -> "Flash Auto"
        CameraEngine.PhotoFlashMode.ON -> "Flash On"
    }
}

private fun photoFlashModeShortLabel(mode: CameraEngine.PhotoFlashMode): String {
    return when (mode) {
        CameraEngine.PhotoFlashMode.OFF -> "Off"
        CameraEngine.PhotoFlashMode.AUTO -> "Auto"
        CameraEngine.PhotoFlashMode.ON -> "On"
    }
}

private data class PhotoCaptureAuditDetails(
    val captureModeLabel: String,
    val flashMode: CameraEngine.PhotoFlashMode,
    val whiteBalancePreset: WhiteBalancePreset,
    val iso: Int? = null,
    val shutterMs: Int? = null,
    val focusDistanceMeters: Float? = null,
    val captureNote: String? = null
)

private fun PhotoCaptureAuditDetails.toHudLines(
    measurementSystem: MeasurementSystem
): List<String> {
    val lines = mutableListOf(
        "Capture: $captureModeLabel",
        "Flash: ${photoFlashModeShortLabel(flashMode)}",
        "WB: ${whiteBalanceLabel(whiteBalancePreset)}"
    )
    iso?.let { lines.add("ISO: $it") }
    shutterMs?.let { lines.add("Shutter: ${it}ms") }
    focusDistanceMeters?.let {
        lines.add("Focus: ${formatFocusDistanceLabel(it, measurementSystem)}")
    }
    if (!captureNote.isNullOrBlank()) {
        lines.add("Note: $captureNote")
    }
    return lines
}

private fun PhotoCaptureAuditDetails.toExifComment(
    measurementSystem: MeasurementSystem
): String {
    val fields = mutableListOf(
        "Capture=$captureModeLabel",
        "Flash=${photoFlashModeShortLabel(flashMode)}",
        "WB=${whiteBalanceLabel(whiteBalancePreset)}"
    )
    iso?.let { fields.add("ISO=$it") }
    shutterMs?.let { fields.add("ShutterMs=$it") }
    focusDistanceMeters?.let {
        fields.add("Focus=${formatFocusDistanceLabel(it, measurementSystem)}")
    }
    if (!captureNote.isNullOrBlank()) {
        fields.add("Note=$captureNote")
    }
    return "WaypointCam ${fields.joinToString("; ")}"
}

private fun hasActiveManualPhotoOverrides(
    manualExposureEnabled: Boolean,
    manualFocusEnabled: Boolean,
    whiteBalancePreset: WhiteBalancePreset
): Boolean {
    return manualExposureEnabled ||
        manualFocusEnabled ||
        whiteBalancePreset != WhiteBalancePreset.AUTO
}

internal fun resolveAutoFlashEnabled(
    mode: CameraEngine.PhotoFlashMode,
    averageLuminance: Float?,
    autoThreshold: Float = 0.42f
): Boolean {
    return when (mode) {
        CameraEngine.PhotoFlashMode.OFF -> false
        CameraEngine.PhotoFlashMode.ON -> true
        CameraEngine.PhotoFlashMode.AUTO -> averageLuminance?.let { it < autoThreshold } ?: false
    }
}

private fun capturePreviewAverageLuminance(previewView: PreviewView?): Float? {
    val previewBitmap = previewView?.bitmap ?: return null
    val sampleBitmap = if (previewBitmap.width > 16 || previewBitmap.height > 16) {
        Bitmap.createScaledBitmap(previewBitmap, 16, 16, true)
    } else {
        previewBitmap
    }
    return try {
        val pixels = IntArray(sampleBitmap.width * sampleBitmap.height)
        sampleBitmap.getPixels(
            pixels,
            0,
            sampleBitmap.width,
            0,
            0,
            sampleBitmap.width,
            sampleBitmap.height
        )
        if (pixels.isEmpty()) {
            null
        } else {
            pixels.sumOf { pixel ->
                val red = AndroidColor.red(pixel) / 255.0
                val green = AndroidColor.green(pixel) / 255.0
                val blue = AndroidColor.blue(pixel) / 255.0
                (0.2126 * red) + (0.7152 * green) + (0.0722 * blue)
            }.toFloat() / pixels.size.toFloat()
        }
    } finally {
        if (sampleBitmap !== previewBitmap) {
            sampleBitmap.recycle()
        }
        previewBitmap.recycle()
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun WaypointCamRoot(viewModel: WaypointCamViewModel) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current.density
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val isLandscape = configuration.orientation == AndroidConfiguration.ORIENTATION_LANDSCAPE

    val settings by viewModel.settings.collectAsState()
    val captureMode by viewModel.captureMode.collectAsState()
    val orientation by viewModel.orientation.collectAsState()
    val location by viewModel.location.collectAsState()
    val waypoints by viewModel.waypoints.collectAsState()
    val mediaPoints by viewModel.mediaPoints.collectAsState()
    val showSettings by viewModel.showSettings.collectAsState()

    val cameraEngine = remember { CameraEngine(context) }
    val advancedStillCaptureEngine = remember { AdvancedStillCaptureEngine(context) }
    val supportedVideoQualities = remember(settings.lensFacing) {
        cameraEngine.supportedVideoQualityOptions(settings.lensFacing)
    }
    val manualPhotoControlSupport = remember(settings.lensFacing) {
        advancedStillCaptureEngine.manualControlSupport(settings.lensFacing)
    }
    val savePathValidation = remember(settings.saveRelativePath) {
        CameraStorage.validateSavePath(settings.saveRelativePath)
    }
    val selectedVideoQualityOption = supportedVideoQualities.firstOrNull {
        it.quality == settings.videoQuality
    } ?: supportedVideoQualities.firstOrNull()
    val videoStabilizationSupported = cameraEngine.supportsVideoStabilization(settings.lensFacing)
    var previewView by remember { mutableStateOf<PreviewView?>(null) }
    var zoomRatio by remember { mutableFloatStateOf(1f) }
    var isRecording by remember { mutableStateOf(false) }
    var showAdvancedCameraSheet by remember { mutableStateOf(false) }
    var showGrid by remember { mutableStateOf(false) }
    var showWaypointsOverlay by remember { mutableStateOf(true) }
    var photoTimerSeconds by remember { mutableStateOf(0) }
    var videoAudioEnabled by remember { mutableStateOf(true) }
    var exposureCompensation by remember { mutableStateOf(0) }
    var manualExposureEnabled by remember { mutableStateOf(false) }
    var manualIso by remember { mutableStateOf(200) }
    var shutterMs by remember { mutableStateOf(16) }
    var manualFocusEnabled by remember { mutableStateOf(false) }
    var manualFocusDistanceM by remember { mutableStateOf(2f) }
    var manualWhiteBalance by remember { mutableStateOf(WhiteBalancePreset.AUTO) }
    var videoStabilizationEnabled by remember { mutableStateOf(true) }
    var photoCaptureFeedbackTick by remember { mutableIntStateOf(0) }
    var frontScreenFlashTick by remember { mutableIntStateOf(0) }
    var photoFlashMode by remember { mutableStateOf(CameraEngine.PhotoFlashMode.AUTO) }
    var videoFlashMode by remember { mutableStateOf(CameraEngine.PhotoFlashMode.OFF) }
    var activeVideoFlashEnabled by remember { mutableStateOf(false) }
    var recentCapture by remember { mutableStateOf<RecentCapturePreview?>(null) }
    var recentCaptureThumbnail by remember { mutableStateOf<ImageBitmap?>(null) }
    var activeVideoOutputTarget by remember { mutableStateOf<CameraStorage.VideoOutputTarget?>(null) }
    var isPhotoCaptureInProgress by remember { mutableStateOf(false) }
    var mapOverlayRenderState by remember { mutableStateOf<MapOverlayRenderState?>(null) }
    var selectedCameraWaypoint by remember { mutableStateOf<Waypoint?>(null) }
    var editingCameraWaypointId by remember { mutableStateOf<String?>(null) }
    var editingCameraWaypointName by remember { mutableStateOf("") }
    var editingCameraWaypointLocationText by remember { mutableStateOf("") }
    var pendingDeleteCameraWaypoint by remember { mutableStateOf<Waypoint?>(null) }
    val sharedMapView = remember(context) {
        Configuration.getInstance().userAgentValue = context.packageName
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            controller.setZoom(16.0)
        }
    }

    var hudClockTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000)
            hudClockTick++
        }
    }

    LaunchedEffect(
        captureMode,
        orientation,
        zoomRatio,
        location,
        waypoints,
        showWaypointsOverlay,
        settings.lensFacing,
        settings.coordinateFormat,
        settings.measurementSystem,
        settings.timeZoneMode,
        hudClockTick
    ) {
        val videoLocation = location
        val overlayText = if (captureMode == CaptureMode.VIDEO) {
            buildHudOverlayText(
                orientation = orientation,
                zoomRatio = zoomRatio,
                location = videoLocation,
                coordinateFormat = settings.coordinateFormat,
                timeZoneMode = settings.timeZoneMode
            )
        } else {
            ""
        }
        cameraEngine.setVideoHudText(overlayText)
        cameraEngine.setVideoArOverlayState(
            if (
                captureMode == CaptureMode.VIDEO &&
                settings.lensFacing == CameraSelector.LENS_FACING_BACK &&
                videoLocation != null &&
                showWaypointsOverlay &&
                waypoints.isNotEmpty()
            ) {
                ArMarkerOverlayState(
                    waypoints = waypoints.toList(),
                    observerLatitude = videoLocation.latitude,
                    observerLongitude = videoLocation.longitude,
                    orientation = orientation,
                    zoomRatio = zoomRatio,
                    measurementSystem = settings.measurementSystem
                )
            } else {
                null
            }
        )
    }

    LaunchedEffect(photoFlashMode, settings.lensFacing, captureMode) {
        if (captureMode != CaptureMode.MAP) {
            cameraEngine.setPhotoFlashMode(photoFlashMode, settings.lensFacing)
        }
    }

    LaunchedEffect(manualPhotoControlSupport) {
        if (!manualPhotoControlSupport.supportsManualExposure) {
            manualExposureEnabled = false
        }
        manualPhotoControlSupport.isoRange?.let { range ->
            manualIso = manualIso.coerceIn(range.first, range.last)
        }
        manualPhotoControlSupport.shutterRangeMs?.let { range ->
            shutterMs = shutterMs.coerceIn(range.first, range.last)
        }
        if (!manualPhotoControlSupport.supportsManualFocus) {
            manualFocusEnabled = false
        }
        manualPhotoControlSupport.minFocusDistanceMeters?.let { minDistance ->
            manualFocusDistanceM = manualFocusDistanceM.coerceAtLeast(minDistance)
        }
        if (manualWhiteBalance !in manualPhotoControlSupport.supportedWhiteBalancePresets) {
            manualWhiteBalance = WhiteBalancePreset.AUTO
        }
    }

    LaunchedEffect(supportedVideoQualities, settings.videoQuality, settings.videoFrameRate) {
        if (supportedVideoQualities.isEmpty()) return@LaunchedEffect

        val selectedQuality = supportedVideoQualities.firstOrNull {
            it.quality == settings.videoQuality
        } ?: supportedVideoQualities.first()
        if (selectedQuality.quality != settings.videoQuality) {
            viewModel.updateVideoQuality(selectedQuality.quality)
            return@LaunchedEffect
        }

        val resolvedFrameRate = when {
            selectedQuality.supportedFrameRates.contains(settings.videoFrameRate) -> {
                settings.videoFrameRate
            }

            selectedQuality.supportedFrameRates.contains(30) -> 30
            else -> selectedQuality.supportedFrameRates.firstOrNull() ?: settings.videoFrameRate
        }

        if (resolvedFrameRate != settings.videoFrameRate) {
            viewModel.updateVideoFrameRate(resolvedFrameRate)
        }
    }

    LaunchedEffect(captureMode, videoFlashMode, isRecording, settings.lensFacing, activeVideoFlashEnabled) {
        val shouldEnableRearTorch = captureMode == CaptureMode.VIDEO &&
            isRecording &&
            settings.lensFacing == CameraSelector.LENS_FACING_BACK &&
            activeVideoFlashEnabled
        cameraEngine.setVideoTorchEnabled(shouldEnableRearTorch)
    }

    LaunchedEffect(captureMode, isRecording) {
        if (captureMode != CaptureMode.VIDEO || !isRecording) {
            activeVideoFlashEnabled = false
        }
    }

    LaunchedEffect(
        captureMode,
        settings.lensFacing,
        settings.videoFrameRate,
        videoStabilizationEnabled,
        previewView
    ) {
        if (captureMode != CaptureMode.MAP && previewView != null) {
            cameraEngine.applyPreferredVideoFrameRate(
                lensFacing = settings.lensFacing,
                captureMode = captureMode,
                frameRate = settings.videoFrameRate
            )
            cameraEngine.setVideoStabilizationEnabled(
                lensFacing = settings.lensFacing,
                captureMode = captureMode,
                enabled = videoStabilizationEnabled
            )
        }
    }

    LaunchedEffect(recentCapture?.uri, recentCapture?.mimeType) {
        val capture = recentCapture
        if (capture == null) {
            recentCaptureThumbnail = null
            return@LaunchedEffect
        }

        recentCaptureThumbnail = null
        repeat(4) { attempt ->
            val bitmap = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.loadThumbnail(
                        capture.uri,
                        android.util.Size(256, 256),
                        null
                    )
                }.getOrNull()
            }
            if (bitmap != null) {
                recentCaptureThumbnail = bitmap.asImageBitmap()
                return@LaunchedEffect
            }
            if (attempt < 3) delay(150)
        }
    }

    var pendingImportMode by remember { mutableStateOf(WaypointImportMode.MERGE) }
    var lastImportDetails by remember { mutableStateOf<LastWaypointImport?>(null) }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val fileName = displayNameForUri(context, uri)
            val imported = withContext(Dispatchers.IO) {
                WaypointFileIo.importWaypoints(context, uri)
            }
            val deduplicated = filterDuplicateImportedWaypoints(
                imported = imported.waypoints,
                existing = if (pendingImportMode == WaypointImportMode.MERGE) {
                    waypoints
                } else {
                    emptyList()
                }
            )
            val importedAt = formatWaypointImportTimestamp(settings.timeZoneMode)
            when {
                imported.errorMessage != null -> {
                    lastImportDetails = LastWaypointImport(
                        summary = imported.errorMessage,
                        fileName = fileName,
                        importedAt = importedAt,
                        mode = pendingImportMode
                    )
                    snackbarHostState.showSnackbar(imported.errorMessage)
                }

                deduplicated.accepted.isEmpty() -> {
                    val summary = formatWaypointImportSummary(
                        importMode = pendingImportMode,
                        fileName = fileName,
                        formatLabel = imported.formatLabel,
                        importedCount = 0,
                        ignoredCount = imported.ignoredCount,
                        duplicateCount = deduplicated.duplicateCount
                    )
                    lastImportDetails = LastWaypointImport(
                        summary = summary,
                        fileName = fileName,
                        importedAt = importedAt,
                        mode = pendingImportMode
                    )
                    snackbarHostState.showSnackbar(summary)
                }

                else -> {
                    if (pendingImportMode == WaypointImportMode.REPLACE_EXISTING) {
                        viewModel.replaceImportedWaypoints(deduplicated.accepted, announce = false)
                    } else {
                        viewModel.appendImportedWaypoints(deduplicated.accepted, announce = false)
                    }
                    val summary = formatWaypointImportSummary(
                        importMode = pendingImportMode,
                        fileName = fileName,
                        formatLabel = imported.formatLabel,
                        importedCount = deduplicated.accepted.size,
                        ignoredCount = imported.ignoredCount,
                        duplicateCount = deduplicated.duplicateCount
                    )
                    lastImportDetails = LastWaypointImport(
                        summary = summary,
                        fileName = fileName,
                        importedAt = importedAt,
                        mode = pendingImportMode
                    )
                    snackbarHostState.showSnackbar(summary)
                }
            }
        }
    }

    var pendingKmzAttachPhotos by remember { mutableStateOf(false) }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        WaypointFileIo.exportCsv(context, uri, waypoints, mediaPoints)
        scope.launch { snackbarHostState.showSnackbar("Exported CSV") }
    }

    val exportKmlLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.google-earth.kml+xml")
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        WaypointFileIo.exportKml(context, uri, waypoints, mediaPoints)
        scope.launch { snackbarHostState.showSnackbar("Exported KML") }
    }

    val exportKmzLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.google-earth.kmz")
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        WaypointFileIo.exportKmz(
            context = context,
            uri = uri,
            waypoints = waypoints,
            photoPoints = mediaPoints,
            attachPhotos = pendingKmzAttachPhotos
        )
        val message = if (pendingKmzAttachPhotos) {
            "Exported KMZ with photos"
        } else {
            "Exported KMZ"
        }
        scope.launch { snackbarHostState.showSnackbar(message) }
    }

    suspend fun finalizeSavedPhoto(
        imageUri: Uri,
        displayName: String,
        location: Location,
        headingDeg: Double,
        hudOverlayText: String,
        markerOverlayState: ArMarkerOverlayState?,
        photoCaptureAudit: PhotoCaptureAuditDetails? = null,
        captureNote: String? = null
    ) {
        val overlayResult = withContext(Dispatchers.IO) {
            CameraStorage.applyHudOverlay(
                context = context,
                imageUri = imageUri,
                overlayText = hudOverlayText,
                photoFormat = PhotoFormat.JPEG,
                markerOverlayState = markerOverlayState
            )
        }
        val wrote = withContext(Dispatchers.IO) {
            CameraStorage.writeExifLocationAndHeading(
                context = context,
                imageUri = imageUri,
                location = location,
                headingDeg = headingDeg,
                auditComment = photoCaptureAudit?.toExifComment(settings.measurementSystem),
                preservedOrientationTag = overlayResult.preservedOrientationTag
            )
        }
        if (!wrote) {
            withContext(Dispatchers.IO) {
                CameraStorage.deleteMedia(context, imageUri)
            }
            snackbarHostState.showSnackbar("Photo discarded: mandatory geotag write failed")
            return
        }

        viewModel.addPhotoPoint(
            uri = imageUri.toString(),
            lat = location.latitude,
            lon = location.longitude,
            headingDeg = headingDeg
        )
        recentCapture = RecentCapturePreview(
            uri = imageUri,
            mimeType = "image/jpeg"
        )

        val message = buildString {
            append("Saved ")
            append(displayName)
            if (!overlayResult.applied) {
                append(" (HUD overlay unavailable)")
            }
            if (!captureNote.isNullOrBlank()) {
                append(" (")
                append(captureNote)
                append(')')
            }
        }
        snackbarHostState.showSnackbar(message)
    }

    suspend fun restoreCameraPreviewAfterManualPhotoCapture(
        preview: PreviewView?,
        preservedZoomRatio: Float
    ) {
        val pv = preview ?: return
        val rebound = cameraEngine.bind(
            lifecycleOwner = lifecycleOwner,
            previewView = pv,
            lensFacing = settings.lensFacing,
            quality = settings.videoQuality,
            mode = captureMode,
            enableVideoOverlay = false
        )
        if (!rebound) {
            snackbarHostState.showSnackbar("Failed to restore camera preview")
            return
        }

        val range = cameraEngine.currentExposureCompensationRange()
        exposureCompensation = exposureCompensation.coerceIn(range.first, range.last)
        cameraEngine.setExposureCompensation(exposureCompensation)
        cameraEngine.setTargetRotation(pv.display?.rotation ?: Surface.ROTATION_0)
        cameraEngine.setPhotoFlashMode(photoFlashMode, settings.lensFacing)
        cameraEngine.applyPreferredVideoFrameRate(
            lensFacing = settings.lensFacing,
            captureMode = captureMode,
            frameRate = settings.videoFrameRate
        )
        cameraEngine.setVideoStabilizationEnabled(
            lensFacing = settings.lensFacing,
            captureMode = captureMode,
            enabled = videoStabilizationEnabled
        )
        val clampedZoom = preservedZoomRatio.coerceIn(
            cameraEngine.currentMinZoom(),
            cameraEngine.currentMaxZoom()
        )
        cameraEngine.setZoomRatio(clampedZoom)
        zoomRatio = clampedZoom
    }

    val takePhotoAction = rememberUpdatedState<() -> Unit>(newValue = {
        if (isPhotoCaptureInProgress) {
            return@rememberUpdatedState
        }

        val loc = location
        if (loc == null) {
            scope.launch {
                snackbarHostState.showSnackbar("GPS fix required for mandatory geotagging")
            }
            return@rememberUpdatedState
        }

        scope.launch {
            if (isPhotoCaptureInProgress) {
                return@launch
            }
            if (captureMode != CaptureMode.PHOTO) {
                snackbarHostState.showSnackbar("Switch to Photo mode to capture stills")
                return@launch
            }
            if (isRecording) {
                snackbarHostState.showSnackbar("Stop video recording before taking photos")
                return@launch
            }
            if (savePathValidation.support == CameraStorage.SavePathSupport.VIDEO_ONLY) {
                snackbarHostState.showSnackbar("Photos are not supported in ${settings.saveRelativePath}")
                return@launch
            }

            val hadOpenOverlay = showSettings || showAdvancedCameraSheet
            if (showSettings) {
                viewModel.setShowSettings(false)
            }
            if (showAdvancedCameraSheet) {
                showAdvancedCameraSheet = false
            }
            if (hadOpenOverlay) {
                delay(220)
            }

            val requestedLensFacing = settings.lensFacing
            if (!cameraEngine.canTakePicture()) {
                snackbarHostState.showSnackbar("Camera not ready")
                return@launch
            }

            isPhotoCaptureInProgress = true
            try {
                if (photoTimerSeconds > 0) {
                    snackbarHostState.showSnackbar("Photo timer: ${photoTimerSeconds}s")
                    delay(photoTimerSeconds * 1000L)
                }

                if (captureMode != CaptureMode.PHOTO || settings.lensFacing != requestedLensFacing) {
                    snackbarHostState.showSnackbar("Photo canceled: camera state changed")
                    return@launch
                }

                if (!cameraEngine.canTakePicture()) {
                    snackbarHostState.showSnackbar("Camera not ready")
                    return@launch
                }

                val shouldUseFrontScreenFlash = settings.lensFacing == CameraSelector.LENS_FACING_FRONT &&
                    !cameraEngine.hasFlashUnit() &&
                    resolveAutoFlashEnabled(
                        mode = photoFlashMode,
                        averageLuminance = capturePreviewAverageLuminance(previewView)
                    )

                if (shouldUseFrontScreenFlash) {
                    frontScreenFlashTick += 1
                    delay(90)
                }

                cameraEngine.setTargetRotation(previewView?.display?.rotation ?: Surface.ROTATION_0)
                photoCaptureFeedbackTick += 1
                val headingDeg = orientation.azimuthDeg.toDouble()
                val hasManualPhotoOverrides = hasActiveManualPhotoOverrides(
                    manualExposureEnabled = manualExposureEnabled,
                    manualFocusEnabled = manualFocusEnabled,
                    whiteBalancePreset = manualWhiteBalance
                )
                val manualPhotoCaptureSettings = if (hasManualPhotoOverrides) {
                    ManualPhotoCaptureSettings(
                        manualExposureEnabled = manualExposureEnabled,
                        iso = manualIso,
                        shutterMs = shutterMs,
                        manualFocusEnabled = manualFocusEnabled,
                        focusDistanceMeters = manualFocusDistanceM,
                        whiteBalancePreset = manualWhiteBalance
                    )
                } else {
                    null
                }
                val photoCaptureAuditBase = PhotoCaptureAuditDetails(
                    captureModeLabel = if (hasManualPhotoOverrides) "Manual" else "Auto",
                    flashMode = photoFlashMode,
                    whiteBalancePreset = if (hasManualPhotoOverrides) {
                        manualWhiteBalance
                    } else {
                        WhiteBalancePreset.AUTO
                    },
                    iso = if (hasManualPhotoOverrides && manualExposureEnabled) manualIso else null,
                    shutterMs = if (hasManualPhotoOverrides && manualExposureEnabled) shutterMs else null,
                    focusDistanceMeters = if (hasManualPhotoOverrides && manualFocusEnabled) {
                        manualFocusDistanceM
                    } else {
                        null
                    }
                )
                val markerOverlayState = if (
                    settings.lensFacing == CameraSelector.LENS_FACING_BACK &&
                    showWaypointsOverlay &&
                    waypoints.isNotEmpty()
                ) {
                    ArMarkerOverlayState(
                        waypoints = waypoints.toList(),
                        observerLatitude = loc.latitude,
                        observerLongitude = loc.longitude,
                        orientation = orientation,
                        zoomRatio = zoomRatio,
                        measurementSystem = settings.measurementSystem
                    )
                } else {
                    null
                }

                if (manualPhotoCaptureSettings != null) {
                    val pv = previewView
                    val preservedZoomRatio = zoomRatio
                    val targetRotation = pv?.display?.rotation ?: Surface.ROTATION_0
                    cameraEngine.unbind()
                    val captureResult = try {
                        advancedStillCaptureEngine.captureStill(
                            lensFacing = settings.lensFacing,
                            requestedFormat = PhotoFormat.JPEG,
                            relativePath = settings.saveRelativePath,
                            location = loc,
                            headingDeg = headingDeg,
                            targetRotation = targetRotation,
                            flashMode = photoFlashMode,
                            manualSettings = manualPhotoCaptureSettings
                        )
                    } finally {
                        restoreCameraPreviewAfterManualPhotoCapture(
                            preview = pv,
                            preservedZoomRatio = preservedZoomRatio
                        )
                    }

                    if (captureResult == null) {
                        snackbarHostState.showSnackbar("Photo failed: manual capture unavailable")
                        return@launch
                    }
                    val photoCaptureAudit = photoCaptureAuditBase.copy(
                        captureNote = captureResult.captureNote
                    )
                    val hudOverlayText = buildHudOverlayText(
                        orientation = orientation,
                        zoomRatio = zoomRatio,
                        location = loc,
                        coordinateFormat = settings.coordinateFormat,
                        timeZoneMode = settings.timeZoneMode,
                        captureAuditLines = photoCaptureAudit.toHudLines(settings.measurementSystem)
                    )

                    finalizeSavedPhoto(
                        imageUri = Uri.parse(captureResult.uriString),
                        displayName = captureResult.displayName,
                        location = loc,
                        headingDeg = headingDeg,
                        hudOverlayText = hudOverlayText,
                        markerOverlayState = markerOverlayState,
                        photoCaptureAudit = photoCaptureAudit,
                        captureNote = captureResult.captureNote
                    )
                    return@launch
                }
                val hudOverlayText = buildHudOverlayText(
                    orientation = orientation,
                    zoomRatio = zoomRatio,
                    location = loc,
                    coordinateFormat = settings.coordinateFormat,
                    timeZoneMode = settings.timeZoneMode,
                    captureAuditLines = photoCaptureAuditBase.toHudLines(settings.measurementSystem)
                )

                val (output, name) = CameraStorage.createPhotoOutput(
                    context = context,
                    photoFormat = PhotoFormat.JPEG,
                    relativePath = settings.saveRelativePath
                )
                val captureCompleted = CompletableDeferred<Unit>()
                val captureStarted = cameraEngine.takePicture(
                    options = output,
                    onSaved = { uri ->
                        scope.launch {
                            finalizeSavedPhoto(
                                imageUri = uri,
                                displayName = name,
                                location = loc,
                                headingDeg = headingDeg,
                                hudOverlayText = hudOverlayText,
                                markerOverlayState = markerOverlayState,
                                photoCaptureAudit = photoCaptureAuditBase
                            )
                            if (!captureCompleted.isCompleted) {
                                captureCompleted.complete(Unit)
                            }
                        }
                    },
                    onError = {
                        scope.launch {
                            snackbarHostState.showSnackbar("Photo failed: ${it.message}")
                            if (!captureCompleted.isCompleted) {
                                captureCompleted.complete(Unit)
                            }
                        }
                    }
                )
                if (!captureStarted) {
                    snackbarHostState.showSnackbar("Photo failed: camera not ready")
                    return@launch
                }
                captureCompleted.await()
            } finally {
                isPhotoCaptureInProgress = false
            }
        }
        Unit
    })

    val takePhotoNow by takePhotoAction

    val toggleVideoAction = rememberUpdatedState<() -> Unit>(newValue = {
        if (!isRecording) {
            val videoLocation = location
            if (videoLocation == null) {
                scope.launch {
                    snackbarHostState.showSnackbar("GPS fix required for mandatory geotagging")
                }
                return@rememberUpdatedState
            }
            if (savePathValidation.support == CameraStorage.SavePathSupport.IMAGE_ONLY) {
                scope.launch {
                    snackbarHostState.showSnackbar("Videos are not supported in ${settings.saveRelativePath}")
                }
                return@rememberUpdatedState
            }
            val videoHeadingDeg = orientation.azimuthDeg.toDouble()
            val requestedVideoMode = formatRequestedVideoMode(
                qualityOption = selectedVideoQualityOption,
                quality = settings.videoQuality,
                frameRate = settings.videoFrameRate,
                codec = settings.videoCodec
            )
            val pv = previewView
            if (pv == null) {
                scope.launch {
                    snackbarHostState.showSnackbar("Camera preview is not ready")
                }
                return@rememberUpdatedState
            }
            activeVideoFlashEnabled = resolveAutoFlashEnabled(
                mode = videoFlashMode,
                averageLuminance = capturePreviewAverageLuminance(pv)
            )
            cameraEngine.setTargetRotation(pv.display?.rotation ?: Surface.ROTATION_0)
            val outputTarget = CameraStorage.createVideoOutput(
                context = context,
                relativePath = settings.saveRelativePath,
                location = videoLocation
            ) ?: run {
                scope.launch {
                    snackbarHostState.showSnackbar("Unable to prepare video output")
                }
                return@rememberUpdatedState
            }
            val outputName = outputTarget.displayName
            activeVideoOutputTarget = outputTarget
            scope.launch {
                val rebound = cameraEngine.bind(
                    lifecycleOwner = lifecycleOwner,
                    previewView = pv,
                    lensFacing = settings.lensFacing,
                    quality = settings.videoQuality,
                    mode = CaptureMode.VIDEO,
                    enableVideoOverlay = true
                )
                if (!rebound) {
                    CameraStorage.cleanupFailedVideoOutput(context, outputTarget)
                    activeVideoOutputTarget = null
                    activeVideoFlashEnabled = false
                    snackbarHostState.showSnackbar("Unable to prepare video recording")
                    return@launch
                }
                cameraEngine.setTargetRotation(pv.display?.rotation ?: Surface.ROTATION_0)
                cameraEngine.applyPreferredVideoFrameRate(
                    lensFacing = settings.lensFacing,
                    captureMode = CaptureMode.VIDEO,
                    frameRate = settings.videoFrameRate
                )
                cameraEngine.setVideoStabilizationEnabled(
                    lensFacing = settings.lensFacing,
                    captureMode = CaptureMode.VIDEO,
                    enabled = videoStabilizationEnabled
                )
                val started = cameraEngine.startRecording(
                    outputOptions = outputTarget.outputOptions,
                    withAudio = videoAudioEnabled
                ) { event ->
                    when (event) {
                        is VideoRecordEvent.Start -> {
                            isRecording = true
                        }

                        is VideoRecordEvent.Finalize -> {
                            isRecording = false
                            activeVideoFlashEnabled = false
                            val finalizedOutputTarget = activeVideoOutputTarget
                            activeVideoOutputTarget = null
                            scope.launch {
                                previewView?.let { latestPreviewView ->
                                    val reboundToPreview = cameraEngine.bind(
                                        lifecycleOwner = lifecycleOwner,
                                        previewView = latestPreviewView,
                                        lensFacing = settings.lensFacing,
                                        quality = settings.videoQuality,
                                        mode = CaptureMode.VIDEO,
                                        enableVideoOverlay = false
                                    )
                                    if (reboundToPreview) {
                                        cameraEngine.setTargetRotation(
                                            latestPreviewView.display?.rotation ?: Surface.ROTATION_0
                                        )
                                        cameraEngine.applyPreferredVideoFrameRate(
                                            lensFacing = settings.lensFacing,
                                            captureMode = CaptureMode.VIDEO,
                                            frameRate = settings.videoFrameRate
                                        )
                                        cameraEngine.setVideoStabilizationEnabled(
                                            lensFacing = settings.lensFacing,
                                            captureMode = CaptureMode.VIDEO,
                                            enabled = videoStabilizationEnabled
                                        )
                                    }
                                }
                            }
                            if (event.hasError()) {
                                CameraStorage.cleanupFailedVideoOutput(context, finalizedOutputTarget)
                                scope.launch {
                                    snackbarHostState.showSnackbar("Video failed: ${event.error}")
                                }
                            } else {
                                CameraStorage.closeVideoOutputTarget(finalizedOutputTarget)
                                val outputUri = event.outputResults.outputUri
                                    .takeIf { it != Uri.EMPTY }
                                    ?: finalizedOutputTarget?.outputUri
                                    ?: Uri.EMPTY
                                if (outputUri != Uri.EMPTY) {
                                    val wroteLocation = CameraStorage.writeVideoLocation(
                                        context = context,
                                        videoUri = outputUri,
                                        location = videoLocation,
                                        finalizePending = finalizedOutputTarget?.finalizePending == true
                                    )
                                    if (!wroteLocation && finalizedOutputTarget?.finalizePending == true) {
                                        CameraStorage.finalizePendingMedia(context, outputUri)
                                    }
                                    viewModel.addVideoPoint(
                                        uri = outputUri.toString(),
                                        lat = videoLocation.latitude,
                                        lon = videoLocation.longitude,
                                        headingDeg = videoHeadingDeg
                                    )
                                    recentCapture = RecentCapturePreview(
                                        uri = outputUri,
                                        mimeType = "video/mp4"
                                    )
                                }
                                scope.launch {
                                    val actualVideoMetadata = if (outputUri != Uri.EMPTY) {
                                        withContext(Dispatchers.IO) {
                                            CameraStorage.readSavedVideoMetadata(context, outputUri)
                                        }
                                    } else {
                                        null
                                    }
                                    val mismatchMessage = if (
                                        actualVideoMetadata != null &&
                                        !savedVideoMatchesRequestedMode(
                                            metadata = actualVideoMetadata,
                                            qualityOption = selectedVideoQualityOption,
                                            requestedFrameRate = settings.videoFrameRate,
                                            requestedCodec = settings.videoCodec
                                        )
                                    ) {
                                        "Saved $outputName (requested $requestedVideoMode, recorded ${actualVideoMetadata.formatDescription()})"
                                    } else {
                                        "Saved $outputName"
                                    }
                                    snackbarHostState.showSnackbar(mismatchMessage)
                                }
                            }
                        }
                    }
                }
                if (!started) {
                    CameraStorage.cleanupFailedVideoOutput(context, outputTarget)
                    activeVideoOutputTarget = null
                    activeVideoFlashEnabled = false
                    cameraEngine.bind(
                        lifecycleOwner = lifecycleOwner,
                        previewView = pv,
                        lensFacing = settings.lensFacing,
                        quality = settings.videoQuality,
                        mode = CaptureMode.VIDEO,
                        enableVideoOverlay = false
                    )
                    snackbarHostState.showSnackbar("Unable to start video recording")
                }
            }
        } else {
            cameraEngine.stopRecording()
        }
        Unit
    })

    val toggleVideoNow by toggleVideoAction

    val cyclePhotoFlashAction = rememberUpdatedState<() -> Unit>(newValue = {
        photoFlashMode = nextPhotoFlashMode(photoFlashMode)
        Unit
    })

    val cyclePhotoFlashNow by cyclePhotoFlashAction

    val cycleVideoFlashAction = rememberUpdatedState<() -> Unit>(newValue = {
        videoFlashMode = nextPhotoFlashMode(videoFlashMode)
        Unit
    })

    val cycleVideoFlashNow by cycleVideoFlashAction

    val switchCameraAction = rememberUpdatedState<() -> Unit>(newValue = {
        if (isPhotoCaptureInProgress) {
            scope.launch { snackbarHostState.showSnackbar("Wait for photo capture to finish") }
            return@rememberUpdatedState
        }
        showAdvancedCameraSheet = false
        viewModel.setShowSettings(false)
        viewModel.toggleLens()
        Unit
    })
    val switchCameraNow by switchCameraAction

    val openAdvancedAction = rememberUpdatedState<() -> Unit>(newValue = {
        viewModel.setShowSettings(false)
        showAdvancedCameraSheet = true
        Unit
    })
    val openAdvancedNow by openAdvancedAction

    val openSettingsAction = rememberUpdatedState<() -> Unit>(newValue = {
        showAdvancedCameraSheet = false
        viewModel.setShowSettings(true)
        Unit
    })
    val openSettingsNow by openSettingsAction

    val openRecentCaptureAction = rememberUpdatedState<() -> Unit>(newValue = {
        val capture = recentCapture ?: return@rememberUpdatedState
        val mimeType = capture.mimeType
            ?: context.contentResolver.getType(capture.uri)
            ?: "*/*"
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(capture.uri, mimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            context.startActivity(intent)
        }.onFailure {
            scope.launch { snackbarHostState.showSnackbar("Unable to open captured media") }
        }
        Unit
    })

    val openRecentCaptureNow by openRecentCaptureAction
    val chooseSaveFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult

        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        }

        val relativePath = treeUriToMediaRelativePath(uri)
        if (relativePath == null) {
            scope.launch {
                snackbarHostState.showSnackbar("Choose a folder on internal storage")
            }
            return@rememberLauncherForActivityResult
        }

        viewModel.updateSaveRelativePath(relativePath)
    }

    val currentCaptureMode by rememberUpdatedState(captureMode)
    val clearCameraWaypointEdit = {
        editingCameraWaypointId = null
        editingCameraWaypointName = ""
        editingCameraWaypointLocationText = ""
    }

    LaunchedEffect(captureMode) {
        showAdvancedCameraSheet = false
        viewModel.setShowSettings(false)
        selectedCameraWaypoint = null
        pendingDeleteCameraWaypoint = null
        clearCameraWaypointEdit()
    }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.hardwareActions.collect { action ->
            when (action) {
                WaypointCamViewModel.HardwareAction.TakePhoto -> {
                    if (currentCaptureMode == CaptureMode.PHOTO) {
                        takePhotoNow()
                    } else {
                        snackbarHostState.showSnackbar(
                            "Volume Up takes photos only in Photo mode"
                        )
                    }
                }
            }
        }
    }

    LaunchedEffect(previewView, settings.lensFacing, settings.videoQuality, captureMode, isLandscape) {
        val pv = previewView ?: return@LaunchedEffect
        if (captureMode != CaptureMode.MAP) {
            val bound = cameraEngine.bind(
                lifecycleOwner = lifecycleOwner,
                previewView = pv,
                lensFacing = settings.lensFacing,
                quality = settings.videoQuality,
                mode = captureMode,
                enableVideoOverlay = false
            )
            if (!bound) {
                snackbarHostState.showSnackbar("Failed to bind camera")
            } else {
                val range = cameraEngine.currentExposureCompensationRange()
                exposureCompensation = exposureCompensation.coerceIn(range.first, range.last)
                cameraEngine.setExposureCompensation(exposureCompensation)
                cameraEngine.setTargetRotation(pv.display?.rotation ?: Surface.ROTATION_0)
                cameraEngine.setPhotoFlashMode(photoFlashMode, settings.lensFacing)
                cameraEngine.applyPreferredVideoFrameRate(
                    lensFacing = settings.lensFacing,
                    captureMode = captureMode,
                    frameRate = settings.videoFrameRate
                )
                cameraEngine.setVideoStabilizationEnabled(
                    lensFacing = settings.lensFacing,
                    captureMode = captureMode,
                    enabled = videoStabilizationEnabled
                )
                zoomRatio = cameraEngine.currentZoomRatio()
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            cameraEngine.setVideoTorchEnabled(false)
            cameraEngine.shutdown()
        }
    }

    DisposableEffect(sharedMapView) {
        onDispose {
            (sharedMapView.parent as? ViewGroup)?.removeView(sharedMapView)
            sharedMapView.onDetach()
        }
    }

    if (showSettings) {
        ModalBottomSheet(
            onDismissRequest = { viewModel.setShowSettings(false) },
            containerColor = WaypointPanelBlack,
            contentColor = Color.White
        ) {
            SettingsSheet(
                settings = settings,
                onClose = { viewModel.setShowSettings(false) },
                onCoordinateFormat = viewModel::updateCoordinateFormat,
                onMeasurementSystem = viewModel::updateMeasurementSystem,
                onVideoCodec = viewModel::updateVideoCodec,
                onVideoQuality = viewModel::updateVideoQuality,
                supportedVideoQualities = supportedVideoQualities,
                onVideoFrameRate = viewModel::updateVideoFrameRate,
                onShowReticle = viewModel::updateShowReticle,
                onChooseSaveFolder = { chooseSaveFolderLauncher.launch(null) },
                onResetSaveRelativePath = { viewModel.updateSaveRelativePath("DCIM/WaypointCam") },
                onTimeZoneMode = viewModel::updateTimeZoneMode,
                savePathValidation = savePathValidation
            )
        }
    }

    selectedCameraWaypoint?.let { waypoint ->
        AlertDialog(
            onDismissRequest = { selectedCameraWaypoint = null },
            containerColor = WaypointPanelRaised,
            titleContentColor = Color.White,
            textContentColor = WaypointMutedText,
            title = {
                Text(text = waypoint.label.ifBlank { "Waypoint" })
            },
            text = {
                Text(
                    text = CoordinateFormatter.format(
                        settings.coordinateFormat,
                        waypoint.lat,
                        waypoint.lon
                    )
                )
            },
            confirmButton = {
                WaypointButton(
                    onClick = {
                        editingCameraWaypointId = waypoint.id
                        editingCameraWaypointName = waypoint.label
                        editingCameraWaypointLocationText = CoordinateFormatter.format(
                            settings.coordinateFormat,
                            waypoint.lat,
                            waypoint.lon
                        )
                        selectedCameraWaypoint = null
                    }
                ) {
                    Text("Edit")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WaypointButton(
                        destructive = true,
                        onClick = {
                            pendingDeleteCameraWaypoint = waypoint
                            selectedCameraWaypoint = null
                        }
                    ) {
                        Text("Delete")
                    }
                    WaypointButton(onClick = { selectedCameraWaypoint = null }) {
                        Text("Cancel")
                    }
                }
            }
        )
    }

    if (editingCameraWaypointId != null) {
        val activeCoordinateMode = markerLocationInputModeForFormat(settings.coordinateFormat)
        AlertDialog(
            onDismissRequest = { clearCameraWaypointEdit() },
            containerColor = WaypointPanelRaised,
            titleContentColor = Color.White,
            textContentColor = WaypointMutedText,
            title = { Text("Edit Waypoint") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = editingCameraWaypointName,
                        onValueChange = { editingCameraWaypointName = it },
                        label = { Text("Waypoint name") },
                        colors = mapFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editingCameraWaypointLocationText,
                        onValueChange = { editingCameraWaypointLocationText = it },
                        label = { Text(markerLocationFieldLabel(activeCoordinateMode)) },
                        colors = mapFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                WaypointButton(
                    onClick = {
                        val waypointId = editingCameraWaypointId
                        val trimmedName = editingCameraWaypointName.trim()
                        if (waypointId == null) return@WaypointButton
                        if (trimmedName.isBlank()) {
                            scope.launch { snackbarHostState.showSnackbar("Waypoint name cannot be blank") }
                            return@WaypointButton
                        }
                        val parsed = CoordinateFormatter.parse(
                            settings.coordinateFormat,
                            editingCameraWaypointLocationText
                        )
                        if (parsed == null) {
                            scope.launch {
                                snackbarHostState.showSnackbar(
                                    "Invalid ${activeCoordinateMode.chipLabel} input"
                                )
                            }
                            return@WaypointButton
                        }
                        viewModel.updateWaypoint(
                            waypointId,
                            trimmedName,
                            parsed.first,
                            parsed.second
                        )
                        clearCameraWaypointEdit()
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                WaypointButton(onClick = { clearCameraWaypointEdit() }) {
                    Text("Cancel")
                }
            }
        )
    }

    pendingDeleteCameraWaypoint?.let { waypoint ->
        AlertDialog(
            onDismissRequest = { pendingDeleteCameraWaypoint = null },
            containerColor = WaypointPanelRaised,
            titleContentColor = Color.White,
            textContentColor = WaypointMutedText,
            title = { Text("Remove Waypoint") },
            text = { Text("Remove ${waypoint.label.ifBlank { "Waypoint" }}?") },
            confirmButton = {
                WaypointButton(
                    destructive = true,
                    onClick = {
                        viewModel.deleteWaypoint(waypoint.id)
                        if (editingCameraWaypointId == waypoint.id) {
                            clearCameraWaypointEdit()
                        }
                        pendingDeleteCameraWaypoint = null
                    }
                ) {
                    Text("Remove")
                }
            },
            dismissButton = {
                WaypointButton(onClick = { pendingDeleteCameraWaypoint = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    Scaffold(
        containerColor = WaypointPanelBlack,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            if (!isLandscape) {
                BottomModeSelector(
                    selectedMode = captureMode,
                    onSelect = { mode ->
                        if (mode != captureMode) {
                            viewModel.setCaptureMode(mode)
                        }
                    }
                )
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding())
        ) {
            MapPane(
                sharedMapView = sharedMapView,
                isVisible = captureMode == CaptureMode.MAP,
                overlayRenderState = mapOverlayRenderState,
                onOverlayRenderState = { mapOverlayRenderState = it },
                location = location,
                waypoints = waypoints,
                mediaPoints = mediaPoints,
                format = settings.coordinateFormat,
                lastImportDetails = lastImportDetails,
                onAddWaypoint = viewModel::addManualWaypoint,
                onUpdateWaypoint = viewModel::updateWaypoint,
                onDeleteWaypoint = viewModel::deleteWaypoint,
                onClearWaypoints = viewModel::clearWaypoints,
                onClearMediaPoints = viewModel::clearMediaPoints,
                onDeleteMediaPoint = viewModel::deleteMediaPoint,
                onImport = { importMode ->
                    pendingImportMode = importMode
                    importLauncher.launch(
                        arrayOf(
                            "text/csv",
                            "text/comma-separated-values",
                            "application/vnd.google-earth.kml+xml",
                            "application/vnd.google-earth.kmz",
                            "application/gpx+xml",
                            "text/xml",
                            "application/xml"
                        )
                    )
                },
                onOutputPoints = { exportFormat, attachPhotos ->
                    when (exportFormat) {
                        PointExportFormat.CSV -> exportCsvLauncher.launch("points.csv")
                        PointExportFormat.KML -> exportKmlLauncher.launch("points.kml")
                        PointExportFormat.KMZ -> {
                            pendingKmzAttachPhotos = attachPhotos
                            exportKmzLauncher.launch("points.kmz")
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(if (captureMode == CaptureMode.MAP) 1f else 0f)
            )

            if (captureMode == CaptureMode.PHOTO || captureMode == CaptureMode.VIDEO) {
                CameraPane(
                    mode = captureMode,
                    settings = settings,
                    orientation = orientation,
                    location = location,
                    waypoints = waypoints,
                    zoomRatio = zoomRatio,
                    showWaypointsOverlay = showWaypointsOverlay,
                    captureFeedbackTick = photoCaptureFeedbackTick,
                    frontScreenFlashTick = frontScreenFlashTick,
                    isLandscape = isLandscape,
                    onPreviewReady = { pv -> previewView = pv },
                    onSwitchCamera = {
                        switchCameraNow()
                    },
                    photoFlashMode = photoFlashMode,
                    onCyclePhotoFlash = cyclePhotoFlashNow,
                    videoFlashMode = videoFlashMode,
                    onCycleVideoFlash = cycleVideoFlashNow,
                    onOpenAdvanced = openAdvancedNow,
                    onOpenSettings = openSettingsNow,
                    onToggleWaypointsOverlay = { showWaypointsOverlay = !showWaypointsOverlay },
                    onPinchZoom = { scaleFactor ->
                        val next = (zoomRatio * scaleFactor)
                            .coerceIn(cameraEngine.currentMinZoom(), cameraEngine.currentMaxZoom())
                        cameraEngine.setZoomRatio(next)
                        zoomRatio = next
                    },
                    onShutter = if (captureMode == CaptureMode.PHOTO) takePhotoNow else toggleVideoNow,
                    onTapFocus = { x, y, frameWidth, frameHeight ->
                        val currentLocation = location
                        val tappedWaypoint = if (
                            settings.lensFacing == CameraSelector.LENS_FACING_BACK &&
                            showWaypointsOverlay &&
                            frameWidth > 0 &&
                            frameHeight > 0 &&
                            currentLocation != null &&
                            waypoints.isNotEmpty()
                        ) {
                            findTappedArMarker(
                                projectionResult = projectArMarkers(
                                    state = ArMarkerOverlayState(
                                        waypoints = waypoints,
                                        observerLatitude = currentLocation.latitude,
                                        observerLongitude = currentLocation.longitude,
                                        orientation = orientation,
                                        zoomRatio = zoomRatio,
                                        measurementSystem = settings.measurementSystem
                                    ),
                                    frameWidthPx = frameWidth,
                                    frameHeightPx = frameHeight
                                ),
                                frameWidthPx = frameWidth,
                                frameHeightPx = frameHeight,
                                density = density,
                                tapXPx = x,
                                tapYPx = y
                            )?.waypointId?.let { waypointId ->
                                waypoints.firstOrNull { waypoint -> waypoint.id == waypointId }
                            }
                        } else {
                            null
                        }
                        if (tappedWaypoint != null) {
                            selectedCameraWaypoint = tappedWaypoint
                        } else {
                            previewView?.let { pv -> cameraEngine.tapToFocus(pv, x, y) }
                        }
                    },
                    onToggleAudio = { videoAudioEnabled = !videoAudioEnabled },
                    isRecording = isRecording,
                    shutterEnabled = if (captureMode == CaptureMode.PHOTO) {
                        !isPhotoCaptureInProgress
                    } else {
                        true
                    },
                    lensFacing = settings.lensFacing,
                    showGrid = showGrid,
                    videoAudioEnabled = videoAudioEnabled,
                    recentCaptureThumbnail = recentCaptureThumbnail,
                    showRecentCapturePreview = recentCapture != null,
                    recentCaptureKey = recentCapture?.uri?.toString(),
                    recentCaptureIsVideo = recentCapture?.mimeType?.startsWith("video/") == true,
                    videoFlashActive = activeVideoFlashEnabled,
                    onOpenRecentCapture = openRecentCaptureNow
                )
            }

            if (isLandscape) {
                SideModeSelector(
                    selectedMode = captureMode,
                    onSelect = { mode ->
                        if (mode != captureMode) {
                            viewModel.setCaptureMode(mode)
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 72.dp, end = 16.dp)
                )
            }

            if (showAdvancedCameraSheet) {
                InlineBottomSheetOverlay(onDismissRequest = { showAdvancedCameraSheet = false }) {
                    AdvancedCameraSheet(
                        showGrid = showGrid,
                        onToggleGrid = { showGrid = it },
                        timerSeconds = photoTimerSeconds,
                        onTimerSeconds = { photoTimerSeconds = it },
                        exposureCompensation = exposureCompensation,
                        exposureRange = cameraEngine.currentExposureCompensationRange(),
                        onExposureCompensation = {
                            exposureCompensation = it
                            cameraEngine.setExposureCompensation(it)
                        },
                        manualExposureEnabled = manualExposureEnabled,
                        manualExposureSupported = manualPhotoControlSupport.supportsManualExposure,
                        onManualExposureEnabled = { manualExposureEnabled = it },
                        manualIso = manualIso,
                        onManualIso = { manualIso = it },
                        manualIsoRange = manualPhotoControlSupport.isoRange ?: (100..3200),
                        shutterMs = shutterMs,
                        onShutterMs = { shutterMs = it },
                        shutterRangeMs = manualPhotoControlSupport.shutterRangeMs ?: (1..125),
                        manualFocusEnabled = manualFocusEnabled,
                        manualFocusSupported = manualPhotoControlSupport.supportsManualFocus,
                        onManualFocusEnabled = { manualFocusEnabled = it },
                        manualFocusDistanceM = manualFocusDistanceM,
                        minFocusDistanceM = manualPhotoControlSupport.minFocusDistanceMeters ?: 0.2f,
                        measurementSystem = settings.measurementSystem,
                        onManualFocusDistanceM = { manualFocusDistanceM = it },
                        manualWhiteBalance = manualWhiteBalance,
                        supportedWhiteBalancePresets = manualPhotoControlSupport.supportedWhiteBalancePresets,
                        onManualWhiteBalance = { manualWhiteBalance = it },
                        videoStabilizationEnabled = videoStabilizationEnabled,
                        videoStabilizationSupported = videoStabilizationSupported,
                        onVideoStabilizationEnabled = { videoStabilizationEnabled = it },
                        lensFacing = settings.lensFacing
                    )
                }
            }

        }
    }
}

@Composable
private fun CameraPane(
    mode: CaptureMode,
    settings: AppSettings,
    orientation: OrientationData,
    location: Location?,
    waypoints: List<Waypoint>,
    zoomRatio: Float,
    showWaypointsOverlay: Boolean,
    captureFeedbackTick: Int,
    frontScreenFlashTick: Int,
    isLandscape: Boolean,
    onPreviewReady: (PreviewView) -> Unit,
    onSwitchCamera: () -> Unit,
    photoFlashMode: CameraEngine.PhotoFlashMode,
    onCyclePhotoFlash: () -> Unit,
    videoFlashMode: CameraEngine.PhotoFlashMode,
    onCycleVideoFlash: () -> Unit,
    onOpenAdvanced: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleWaypointsOverlay: () -> Unit,
    onPinchZoom: (Float) -> Unit,
    onShutter: () -> Unit,
    onTapFocus: (Float, Float, Int, Int) -> Unit,
    onToggleAudio: () -> Unit,
    isRecording: Boolean,
    shutterEnabled: Boolean,
    lensFacing: Int,
    showGrid: Boolean,
    videoAudioEnabled: Boolean,
    recentCaptureThumbnail: ImageBitmap?,
    showRecentCapturePreview: Boolean,
    recentCaptureKey: String?,
    recentCaptureIsVideo: Boolean,
    videoFlashActive: Boolean,
    onOpenRecentCapture: () -> Unit
) {
    val previewScale = remember { Animatable(1f) }
    val flashAlpha = remember { Animatable(0f) }
    val frontScreenFlashAlpha = remember { Animatable(0f) }
    val frontVideoLightEnabled = mode == CaptureMode.VIDEO &&
        isRecording &&
        lensFacing == CameraSelector.LENS_FACING_FRONT &&
        videoFlashActive

    LaunchedEffect(captureFeedbackTick, mode) {
        if (mode != CaptureMode.PHOTO || captureFeedbackTick == 0) return@LaunchedEffect

        launch {
            previewScale.snapTo(1f)
            previewScale.animateTo(0.95f, animationSpec = tween(durationMillis = 90))
            previewScale.animateTo(1f, animationSpec = tween(durationMillis = 130))
        }
        flashAlpha.snapTo(0.5f)
        flashAlpha.animateTo(0f, animationSpec = tween(durationMillis = 190))
    }

    LaunchedEffect(frontScreenFlashTick, mode) {
        if (mode != CaptureMode.PHOTO || frontScreenFlashTick == 0) return@LaunchedEffect
        frontScreenFlashAlpha.snapTo(0f)
        frontScreenFlashAlpha.animateTo(0.95f, animationSpec = tween(durationMillis = 55))
        delay(80)
        frontScreenFlashAlpha.animateTo(0f, animationSpec = tween(durationMillis = 180))
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(
                    scaleX = previewScale.value,
                    scaleY = previewScale.value
                )
        ) {
            AndroidView(
                factory = { ctx ->
                    PreviewView(ctx).apply {
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                        implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                        val scaleDetector = ScaleGestureDetector(
                            ctx,
                            object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
                                override fun onScale(detector: ScaleGestureDetector): Boolean {
                                    onPinchZoom(detector.scaleFactor)
                                    return true
                                }
                            }
                        )
                        var multiTouchInProgress = false
                        setOnTouchListener { _, event ->
                            if (event.pointerCount > 1) {
                                multiTouchInProgress = true
                            }

                            scaleDetector.onTouchEvent(event)

                            when (event.actionMasked) {
                                MotionEvent.ACTION_UP -> {
                                    performClick()
                                    if (!multiTouchInProgress) {
                                        onTapFocus(event.x, event.y, width, height)
                                    }
                                    multiTouchInProgress = false
                                    true
                                }

                                MotionEvent.ACTION_CANCEL -> {
                                    multiTouchInProgress = false
                                    true
                                }

                                else -> true
                            }
                        }
                        onPreviewReady(this)
                    }
                },
                update = {
                    onPreviewReady(it)
                },
                modifier = Modifier.fillMaxSize()
            )

            if (showGrid) {
                GridOverlay(modifier = Modifier.fillMaxSize())
            }

            if (settings.showReticle) {
                ViewfinderReticle(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(72.dp)
                )
            }

            if (lensFacing == CameraSelector.LENS_FACING_BACK && showWaypointsOverlay) {
                ArOverlay(
                    waypoints = waypoints,
                    location = location,
                    orientation = orientation,
                    zoomRatio = zoomRatio,
                    measurementSystem = settings.measurementSystem,
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(1f)
                )
            }

            if (isLandscape) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp)
                ) {
                    OutlinedTopControlButton(
                        onClick = onSwitchCamera,
                        imageVector = Icons.Filled.Cameraswitch,
                        contentDescription = "Switch camera"
                    )
                }

                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    if (mode == CaptureMode.PHOTO) {
                        OutlinedTopControlButton(
                            onClick = onCyclePhotoFlash,
                            imageVector = photoFlashIcon(photoFlashMode),
                            contentDescription = photoFlashLabel(photoFlashMode)
                        )
                    }
                    if (lensFacing == CameraSelector.LENS_FACING_BACK) {
                        OutlinedTopControlButton(
                            onClick = onToggleWaypointsOverlay,
                            imageVector = Icons.Filled.Place,
                            contentDescription = if (showWaypointsOverlay) {
                                "Hide waypoint overlay"
                            } else {
                                "Show waypoint overlay"
                            },
                            selected = showWaypointsOverlay
                        )
                    }
                    if (mode == CaptureMode.VIDEO) {
                        OutlinedTopControlButton(
                            onClick = onCycleVideoFlash,
                            imageVector = photoFlashIcon(videoFlashMode),
                            contentDescription = photoFlashLabel(videoFlashMode)
                        )
                    }
                    if (mode == CaptureMode.VIDEO) {
                        OutlinedTopControlButton(
                            onClick = onToggleAudio,
                            imageVector = if (videoAudioEnabled) {
                                Icons.Filled.Mic
                            } else {
                                Icons.Filled.MicOff
                            },
                            contentDescription = "Toggle audio"
                        )
                    }
                    OutlinedTopControlButton(
                        onClick = onOpenAdvanced,
                        imageVector = Icons.Filled.Tune,
                        contentDescription = "Advanced controls"
                    )
                    OutlinedTopControlButton(
                        onClick = onOpenSettings,
                        imageVector = Icons.Filled.Settings,
                        contentDescription = "Settings"
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    OutlinedTopControlButton(
                        onClick = onSwitchCamera,
                        imageVector = Icons.Filled.Cameraswitch,
                        contentDescription = "Switch camera"
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (mode == CaptureMode.PHOTO) {
                            OutlinedTopControlButton(
                                onClick = onCyclePhotoFlash,
                                imageVector = photoFlashIcon(photoFlashMode),
                                contentDescription = photoFlashLabel(photoFlashMode)
                            )
                        }
                        if (lensFacing == CameraSelector.LENS_FACING_BACK) {
                            OutlinedTopControlButton(
                                onClick = onToggleWaypointsOverlay,
                                imageVector = Icons.Filled.Place,
                                contentDescription = if (showWaypointsOverlay) {
                                    "Hide waypoint overlay"
                                } else {
                                    "Show waypoint overlay"
                                },
                                selected = showWaypointsOverlay
                            )
                        }
                        if (mode == CaptureMode.VIDEO) {
                            OutlinedTopControlButton(
                                onClick = onCycleVideoFlash,
                                imageVector = photoFlashIcon(videoFlashMode),
                                contentDescription = photoFlashLabel(videoFlashMode)
                            )
                        }
                        if (mode == CaptureMode.VIDEO) {
                            OutlinedTopControlButton(
                                onClick = onToggleAudio,
                                imageVector = if (videoAudioEnabled) {
                                    Icons.Filled.Mic
                                } else {
                                    Icons.Filled.MicOff
                                },
                                contentDescription = "Toggle audio"
                            )
                        }
                        OutlinedTopControlButton(
                            onClick = onOpenAdvanced,
                            imageVector = Icons.Filled.Tune,
                            contentDescription = "Advanced controls"
                        )
                        OutlinedTopControlButton(
                            onClick = onOpenSettings,
                            imageVector = Icons.Filled.Settings,
                            contentDescription = "Settings"
                        )
                    }
                }
            }

            HudCard(
                orientation = orientation,
                zoomRatio = zoomRatio,
                location = location,
                coordinateFormat = settings.coordinateFormat,
                timeZoneMode = settings.timeZoneMode,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 16.dp, bottom = if (isLandscape) 18.dp else 8.dp)
            )

            ShutterButton(
                mode = mode,
                isRecording = isRecording,
                enabled = shutterEnabled,
                onTrigger = onShutter,
                modifier = if (isLandscape) {
                    Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 124.dp)
                } else {
                    Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 116.dp)
                }
            )

            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(horizontal = 16.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (lensFacing != CameraSelector.LENS_FACING_BACK) {
                    Text(
                        text = "Rear only",
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
                if (showRecentCapturePreview) {
                    RecentCaptureThumbnailCard(
                        thumbnail = recentCaptureThumbnail,
                        animationKey = recentCaptureKey,
                        isVideo = recentCaptureIsVideo,
                        onClick = onOpenRecentCapture
                    )
                }
            }
        }

        if (flashAlpha.value > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White.copy(alpha = flashAlpha.value))
            )
        }

        if (frontScreenFlashAlpha.value > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White.copy(alpha = frontScreenFlashAlpha.value))
            )
        }

        if (frontVideoLightEnabled) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White.copy(alpha = 0.35f))
            )
        }
    }
}

@Composable
private fun RecentCaptureThumbnailCard(
    thumbnail: ImageBitmap?,
    animationKey: String?,
    isVideo: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val scale = remember { Animatable(1f) }
    val alpha = remember { Animatable(1f) }
    val offsetY = remember { Animatable(0f) }

    LaunchedEffect(animationKey) {
        if (animationKey.isNullOrBlank()) return@LaunchedEffect

        alpha.snapTo(0f)
        scale.snapTo(1.22f)
        offsetY.snapTo(with(density) { 18.dp.toPx() })

        launch {
            alpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 160)
            )
        }
        launch {
            offsetY.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 210)
            )
        }
        scale.animateTo(
            targetValue = 0.94f,
            animationSpec = tween(durationMillis = 110)
        )
        scale.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 120)
        )
    }

    Surface(
        modifier = modifier
            .size(68.dp)
            .graphicsLayer(
                alpha = alpha.value,
                scaleX = scale.value,
                scaleY = scale.value,
                translationY = offsetY.value
            )
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = Color.Black.copy(alpha = 0.65f),
        border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.9f))
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (thumbnail != null) {
                Image(
                    bitmap = thumbnail,
                    contentDescription = "Open last captured media",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.65f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isVideo) Icons.Filled.Videocam else Icons.Filled.Map,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.8f)
                    )
                }
            }

            if (isVideo) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.Black.copy(alpha = 0.75f))
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "VID",
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }
    }
}

@Composable
private fun ViewfinderReticle(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val arm = size.minDimension * 0.22f
        val strokeWidth = size.minDimension * 0.045f

        drawLine(
            color = WaypointOrange,
            start = Offset(cx - arm, cy),
            end = Offset(cx + arm, cy),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round
        )
        drawLine(
            color = WaypointOrange,
            start = Offset(cx, cy - arm),
            end = Offset(cx, cy + arm),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round
        )
    }
}

@Composable
private fun OutlinedTopControlButton(
    onClick: () -> Unit,
    imageVector: ImageVector,
    contentDescription: String,
    selected: Boolean = true
) {
    Surface(
        modifier = Modifier.size(42.dp),
        shape = CircleShape,
        color = Color.Transparent,
        border = BorderStroke(1.5.dp, WaypointBlack)
    ) {
        IconButton(
            onClick = onClick,
            modifier = Modifier.fillMaxSize()
        ) {
            Icon(
                imageVector = imageVector,
                contentDescription = contentDescription,
                tint = if (selected) {
                    WaypointOrange
                } else {
                    WaypointOrange.copy(alpha = 0.68f)
                }
            )
        }
    }
}

@Composable
private fun ShutterButton(
    mode: CaptureMode,
    isRecording: Boolean,
    enabled: Boolean,
    onTrigger: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressedState = rememberUpdatedState(pressed)

    LaunchedEffect(mode, pressed, enabled) {
        if (mode == CaptureMode.PHOTO && enabled && pressed) {
            delay(300)
            while (enabled && pressedState.value) {
                onTrigger()
                delay(200)
            }
        }
    }

    val innerColor = when {
        !enabled -> Color.White.copy(alpha = 0.7f)
        mode == CaptureMode.VIDEO && isRecording -> Color.Red
        else -> Color.White
    }

    Surface(
        modifier = modifier
            .size(88.dp)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                onClick = onTrigger
            ),
        shape = CircleShape,
        color = Color.Transparent,
        border = BorderStroke(
            3.dp,
            if (enabled) Color.White else Color.White.copy(alpha = 0.72f)
        )
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier.size(66.dp),
                shape = CircleShape,
                color = innerColor
            ) {}
        }
    }
}

@Composable
private fun GridOverlay(modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier = modifier) {
        val width = constraints.maxWidth.toFloat()
        val height = constraints.maxHeight.toFloat()
        val lineColor = Color.White.copy(alpha = 0.35f)

        repeat(2) { idx ->
            val x = width * (idx + 1) / 3f
            Box(
                modifier = Modifier
                    .offset { IntOffset(x.toInt(), 0) }
                    .fillMaxHeight()
                    .width(1.dp)
                    .background(lineColor)
            )
        }

        repeat(2) { idx ->
            val y = height * (idx + 1) / 3f
            Box(
                modifier = Modifier
                    .offset { IntOffset(0, y.toInt()) }
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(lineColor)
            )
        }
    }
}

@Composable
private fun HudCard(
    orientation: OrientationData,
    zoomRatio: Float,
    location: Location?,
    coordinateFormat: CoordinateFormat,
    timeZoneMode: AppTimeZoneMode,
    modifier: Modifier = Modifier
) {
    val statStyle = MaterialTheme.typography.labelSmall
    val hudLines = buildHudOverlayText(
        orientation = orientation,
        zoomRatio = zoomRatio,
        location = location,
        coordinateFormat = coordinateFormat,
        timeZoneMode = timeZoneMode
    ).split("\n")

    Card(
        modifier = modifier.widthIn(max = 210.dp),
        colors = androidx.compose.material3.CardDefaults.cardColors(
            containerColor = Color.Black.copy(alpha = 0.88f),
            contentColor = Color.White
        )
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            hudLines.forEach { line ->
                Text(
                    text = line,
                    style = statStyle,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ArOverlay(
    waypoints: List<Waypoint>,
    location: Location?,
    orientation: OrientationData,
    zoomRatio: Float,
    measurementSystem: MeasurementSystem,
    modifier: Modifier = Modifier
) {
    if (location == null || waypoints.isEmpty()) return

    BoxWithConstraints(modifier = modifier) {
        val density = LocalDensity.current
        val projectionResult = projectArMarkers(
            state = ArMarkerOverlayState(
                waypoints = waypoints,
                observerLatitude = location.latitude,
                observerLongitude = location.longitude,
                orientation = orientation,
                zoomRatio = zoomRatio,
                measurementSystem = measurementSystem
            ),
            frameWidthPx = constraints.maxWidth,
            frameHeightPx = constraints.maxHeight
        )
        if (
            projectionResult.visibleMarkers.isEmpty() &&
            !projectionResult.hasLeftMarkers &&
            !projectionResult.hasRightMarkers
        ) return@BoxWithConstraints

        Canvas(modifier = Modifier.fillMaxSize()) {
            drawIntoCanvas { drawScopeCanvas ->
                drawProjectedArMarkers(
                    canvas = drawScopeCanvas.nativeCanvas,
                    projectionResult = projectionResult,
                    frameWidthPx = constraints.maxWidth,
                    frameHeightPx = constraints.maxHeight,
                    density = density.density,
                    textScaleMultiplier = 1f,
                    horizontalMarginPx = density.density * 12f,
                    topMarginPx = density.density * 12f,
                    bottomMarginPx = density.density * 12f
                )
            }
        }
    }
}

private fun headingCardinal(azimuthDeg: Float): String {
    val directions = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
    val normalized = ((azimuthDeg % 360f) + 360f) % 360f
    val index = (((normalized + 22.5f) % 360f) / 45f).toInt()
    return directions[index]
}

private class WaypointMarkerInfoWindow(
    mapView: MapView,
    private val onRenameRequested: (Waypoint) -> Unit,
    private val onDeleteRequested: (Waypoint) -> Unit
) : MarkerInfoWindow(R.layout.waypoint_marker_info_window, mapView) {

    override fun onOpen(item: Any?) {
        super.onOpen(item)
        val marker = item as? Marker ?: return
        val waypoint = marker.relatedObject as? Waypoint ?: return
        val editButton = mView.findViewById<ImageButton>(R.id.waypoint_edit_button)
        val deleteButton = mView.findViewById<ImageButton>(R.id.waypoint_delete_button)
        editButton?.visibility = View.VISIBLE
        editButton?.setOnClickListener {
            onRenameRequested(waypoint)
            close()
        }
        deleteButton?.visibility = View.VISIBLE
        deleteButton?.setOnClickListener {
            onDeleteRequested(waypoint)
            close()
        }
    }
}

private class MediaMarkerInfoWindow(
    mapView: MapView,
    private val context: Context,
    private val coordinateFormat: CoordinateFormat,
    private val onOpenRequested: (PhotoPoint) -> Unit
) : MarkerInfoWindow(R.layout.photo_marker_info_window, mapView) {

    override fun onOpen(item: Any?) {
        super.onOpen(item)
        val marker = item as? Marker ?: return
        val mediaPoint = marker.relatedObject as? PhotoPoint ?: return
        val imageUri = runCatching { Uri.parse(mediaPoint.uri) }.getOrNull() ?: return

        mView.findViewById<TextView>(R.id.bubble_type_badge)?.apply {
            text = mediaTypeDisplayLabel(mediaPoint.mediaType).uppercase(Locale.US)
            backgroundTintList = ColorStateList.valueOf(
                mediaBadgeColor(mediaPoint.mediaType).toArgb()
            )
        }
        mView.findViewById<TextView>(R.id.bubble_title)?.text = displayNameForUri(context, imageUri)
        mView.findViewById<TextView>(R.id.bubble_description)?.text =
            "${mediaTypeDisplayLabel(mediaPoint.mediaType)} facing ${mediaPoint.headingDeg.toInt()}° ${headingCardinal(mediaPoint.headingDeg.toFloat())}"

        mView.findViewById<TextView>(R.id.bubble_subdescription)?.apply {
            text = CoordinateFormatter.format(coordinateFormat, mediaPoint.lat, mediaPoint.lon)
            visibility = View.VISIBLE
        }

        mView.setOnClickListener(null)
        mView.findViewById<android.widget.Button>(R.id.bubble_open_button)?.apply {
            text = mediaActionButtonLabel(mediaPoint.mediaType)
            backgroundTintList = ColorStateList.valueOf(
                mediaBadgeColor(mediaPoint.mediaType).toArgb()
            )
            setOnClickListener {
                onOpenRequested(mediaPoint)
            }
        }

        val previewView = mView.findViewById<ImageView>(R.id.bubble_image)
        val previewBitmap = loadMediaPreview(context, imageUri)
        if (previewBitmap != null) {
            previewView?.setImageBitmap(previewBitmap)
            previewView?.visibility = View.VISIBLE
            previewView?.setOnClickListener(null)
        } else {
            previewView?.setImageDrawable(null)
            previewView?.visibility = View.GONE
            previewView?.setOnClickListener(null)
        }
    }

    override fun onClose() {
        mView.findViewById<ImageView>(R.id.bubble_image)?.setImageDrawable(null)
        mView.findViewById<android.widget.Button>(R.id.bubble_open_button)?.setOnClickListener(null)
        super.onClose()
    }
}

private fun displayNameForUri(context: Context, uri: Uri): String {
    val displayName = runCatching {
        context.contentResolver.query(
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
        ?: "Media"
}

private fun openMediaUri(
    context: Context,
    uri: Uri,
    mediaType: MediaPointType? = null
): Boolean {
    val mimeType = context.contentResolver.getType(uri)
        ?: when (mediaType) {
            MediaPointType.PHOTO -> "image/*"
            MediaPointType.VIDEO -> "video/*"
            null -> "*/*"
        }

    val baseIntent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, mimeType)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    val packageManager = context.packageManager
    val preferredPackages = listOf(
        "com.google.android.apps.photos",
        "com.google.android.gallery3d"
    )

    val preferredIntent = preferredPackages.firstNotNullOfOrNull { packageName ->
        baseIntent.cloneFilter().apply {
            setDataAndType(uri, mimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            setPackage(packageName)
        }.takeIf { candidate ->
            candidate.resolveActivity(packageManager) != null
        }
    }

    return runCatching {
        context.startActivity(preferredIntent ?: baseIntent)
        true
    }.getOrDefault(false)
}

private fun mediaTypeDisplayLabel(type: MediaPointType): String {
    return when (type) {
        MediaPointType.PHOTO -> "Photo"
        MediaPointType.VIDEO -> "Video"
    }
}

private fun mediaActionButtonLabel(type: MediaPointType): String {
    return when (type) {
        MediaPointType.PHOTO -> "Open Photo"
        MediaPointType.VIDEO -> "Play Video"
    }
}

private fun mediaTypeIcon(type: MediaPointType): ImageVector {
    return when (type) {
        MediaPointType.PHOTO -> Icons.Filled.PhotoCamera
        MediaPointType.VIDEO -> Icons.Filled.Videocam
    }
}

private fun mediaBadgeColor(type: MediaPointType): Color {
    return when (type) {
        MediaPointType.PHOTO -> WaypointOrange
        MediaPointType.VIDEO -> WaypointOrangeDeep
    }
}

@Composable
private fun MediaTypeBadge(
    type: MediaPointType,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = mediaBadgeColor(type),
        border = BorderStroke(1.dp, WaypointBlack)
    ) {
        Text(
            text = mediaTypeDisplayLabel(type).uppercase(Locale.US),
            color = WaypointBlack,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

private fun loadMediaPreview(context: Context, uri: Uri): Bitmap? {
    return runCatching {
        context.contentResolver.loadThumbnail(
            uri,
            android.util.Size(440, 248),
            null
        )
    }.getOrNull()
}

private fun createMediaMarkerIconBitmap(context: Context, mediaType: MediaPointType): Bitmap {
    val density = context.resources.displayMetrics.density
    val widthPx = (40f * density).toInt()
    val heightPx = (54f * density).toInt()
    val circleRadius = 15f * density
    val circleCenterX = widthPx / 2f
    val circleCenterY = circleRadius + 3f * density

    val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bitmap)

    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.argb(240, 18, 20, 24)
        style = Paint.Style.FILL
    }
    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.BLACK
        style = Paint.Style.STROKE
        strokeWidth = 2f * density
    }
    val pointerPath = Path().apply {
        moveTo(circleCenterX, heightPx - 1f)
        lineTo(circleCenterX - 8f * density, circleCenterY + circleRadius - 2f * density)
        lineTo(circleCenterX + 8f * density, circleCenterY + circleRadius - 2f * density)
        close()
    }

    canvas.drawCircle(circleCenterX, circleCenterY, circleRadius, fillPaint)
    canvas.drawPath(pointerPath, fillPaint)
    canvas.drawCircle(circleCenterX, circleCenterY, circleRadius, strokePaint)
    canvas.drawPath(pointerPath, strokePaint)

    val drawableRes = when (mediaType) {
        MediaPointType.PHOTO -> android.R.drawable.ic_menu_camera
        MediaPointType.VIDEO -> android.R.drawable.ic_media_play
    }

    ContextCompat.getDrawable(context, drawableRes)?.mutate()?.let { drawable ->
        drawable.setTint(android.graphics.Color.parseColor("#E87722"))
        val iconInset = (8f * density).toInt()
        val iconBottom = (circleCenterY + circleRadius - 6f * density).toInt()
        drawable.setBounds(
            iconInset,
            iconInset,
            widthPx - iconInset,
            iconBottom
        )
        drawable.draw(canvas)
    }

    return bitmap
}

private fun createWaypointMarkerIconBitmap(context: Context): Bitmap {
    val density = context.resources.displayMetrics.density
    val widthPx = (42f * density).toInt()
    val heightPx = (54f * density).toInt()
    val poleX = widthPx * 0.38f
    val poleTopY = 6f * density
    val poleBottomY = heightPx - 3f * density
    val flagTopY = 5f * density
    val flagHeight = 17f * density
    val flagRightX = widthPx - 5f * density
    val flagPointInset = 6f * density

    val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bitmap)

    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#E87722")
        style = Paint.Style.FILL
    }
    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.BLACK
        style = Paint.Style.STROKE
        strokeWidth = 2.2f * density
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }
    val polePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.BLACK
        style = Paint.Style.STROKE
        strokeWidth = 2.4f * density
        strokeCap = Paint.Cap.ROUND
    }
    val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.BLACK
        style = Paint.Style.FILL
    }

    val flagPath = Path().apply {
        moveTo(poleX, flagTopY)
        lineTo(flagRightX - flagPointInset, flagTopY)
        lineTo(flagRightX, flagTopY + flagHeight / 2f)
        lineTo(flagRightX - flagPointInset, flagTopY + flagHeight)
        lineTo(poleX, flagTopY + flagHeight)
        close()
    }

    canvas.drawLine(poleX, poleTopY, poleX, poleBottomY, polePaint)
    canvas.drawPath(flagPath, fillPaint)
    canvas.drawPath(flagPath, strokePaint)
    canvas.drawCircle(
        poleX + (flagRightX - flagPointInset - poleX) * 0.48f,
        flagTopY + flagHeight / 2f,
        3.2f * density,
        dotPaint
    )

    return bitmap
}

private fun createCurrentLocationDotBitmap(context: Context): Bitmap {
    val density = context.resources.displayMetrics.density
    val sizePx = (28f * density).toInt()
    val haloRadius = 12f * density
    val dotRadius = 7f * density
    val innerDotRadius = 5f * density
    val center = sizePx / 2f

    return Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).also { bitmap ->
        val canvas = AndroidCanvas(bitmap)
        val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(90, 66, 133, 244)
            style = Paint.Style.FILL
        }
        val outerDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            style = Paint.Style.FILL
        }
        val innerDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.rgb(66, 133, 244)
            style = Paint.Style.FILL
        }

        canvas.drawCircle(center, center, haloRadius, haloPaint)
        canvas.drawCircle(center, center, dotRadius, outerDotPaint)
        canvas.drawCircle(center, center, innerDotRadius, innerDotPaint)
    }
}

private fun photoViewFanPoints(
    photoPoint: PhotoPoint,
    radiusMeters: Double = 45.0,
    fieldOfViewDegrees: Double = 52.0,
    segments: Int = 6
): List<GeoPoint> {
    val center = GeoPoint(photoPoint.lat, photoPoint.lon)
    val startBearing = photoPoint.headingDeg - (fieldOfViewDegrees / 2.0)
    val bearingStep = fieldOfViewDegrees / segments

    return buildList {
        add(center)
        for (index in 0..segments) {
            add(offsetGeoPoint(photoPoint.lat, photoPoint.lon, startBearing + (bearingStep * index), radiusMeters))
        }
        add(center)
    }
}

private fun offsetGeoPoint(
    latitude: Double,
    longitude: Double,
    bearingDegrees: Double,
    distanceMeters: Double
): GeoPoint {
    val bearingRadians = Math.toRadians(bearingDegrees)
    val northMeters = cos(bearingRadians) * distanceMeters
    val eastMeters = sin(bearingRadians) * distanceMeters
    val latDelta = northMeters / 111_320.0
    val lonDelta = eastMeters /
        (111_320.0 * cos(Math.toRadians(latitude)).coerceAtLeast(0.0001))

    return GeoPoint(latitude + latDelta, longitude + lonDelta)
}

private fun buildHudOverlayText(
    orientation: OrientationData,
    zoomRatio: Float,
    location: Location?,
    coordinateFormat: CoordinateFormat,
    timeZoneMode: AppTimeZoneMode,
    captureAuditLines: List<String> = emptyList()
): String {
    val zoneId = when (timeZoneMode) {
        AppTimeZoneMode.DEVICE -> ZoneId.systemDefault()
        AppTimeZoneMode.ZULU -> ZoneOffset.UTC
    }
    val now = ZonedDateTime.now(zoneId)
    val tzLetter = militaryTimeZoneLetter(now.offset)
    val dateText = now.format(DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.US))
    val timeText = now.format(DateTimeFormatter.ofPattern("HH:mm:ss", Locale.US))

    val coordinateText = location?.let {
        CoordinateFormatter.format(coordinateFormat, it.latitude, it.longitude)
    } ?: "Locating..."

    val lines = mutableListOf(
        "Heading: ${orientation.azimuthDeg.toInt()}° ${headingCardinal(orientation.azimuthDeg)}",
        "Pitch: ${orientation.pitchDeg.toInt()}°",
        "Yaw: ${orientation.azimuthDeg.toInt()}°",
        "Roll: ${orientation.rollDeg.toInt()}°",
        "Zoom: ${String.format(Locale.US, "%.2f", zoomRatio)}x"
    )
    if (captureAuditLines.isNotEmpty()) {
        lines.addAll(captureAuditLines)
    }
    lines.add("$dateText $timeText ($tzLetter)")
    lines.add(coordinateText)

    return lines.joinToString("\n")
}

private fun militaryTimeZoneLetter(offset: ZoneOffset): String {
    val totalSeconds = offset.totalSeconds
    if (totalSeconds % 3600 != 0) return "Z"

    return when (totalSeconds / 3600) {
        0 -> "Z"
        1 -> "A"
        2 -> "B"
        3 -> "C"
        4 -> "D"
        5 -> "E"
        6 -> "F"
        7 -> "G"
        8 -> "H"
        9 -> "I"
        10 -> "K"
        11 -> "L"
        12 -> "M"
        -1 -> "N"
        -2 -> "O"
        -3 -> "P"
        -4 -> "Q"
        -5 -> "R"
        -6 -> "S"
        -7 -> "T"
        -8 -> "U"
        -9 -> "V"
        -10 -> "W"
        -11 -> "X"
        -12 -> "Y"
        else -> "Z"
    }
}

@Composable
private fun BottomModeSelector(
    selectedMode: CaptureMode,
    onSelect: (CaptureMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    var dragAccumulator by remember { mutableFloatStateOf(0f) }
    val dragThresholdPx = with(density) { 36.dp.toPx() }
    val modeCount = CaptureMode.entries.size

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .then(modifier)
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .height(52.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(WaypointBlack)
            .border(BorderStroke(1.2.dp, WaypointOrange), RoundedCornerShape(26.dp))
            .pointerInput(selectedMode) {
                var dragModeIndex = selectedMode.ordinal
                detectHorizontalDragGestures(
                    onDragStart = {
                        dragAccumulator = 0f
                        dragModeIndex = selectedMode.ordinal
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        dragAccumulator += dragAmount

                        while (dragAccumulator > dragThresholdPx && dragModeIndex < modeCount - 1) {
                            dragModeIndex += 1
                            dragAccumulator -= dragThresholdPx
                            onSelect(CaptureMode.entries[dragModeIndex])
                        }

                        while (dragAccumulator < -dragThresholdPx && dragModeIndex > 0) {
                            dragModeIndex -= 1
                            dragAccumulator += dragThresholdPx
                            onSelect(CaptureMode.entries[dragModeIndex])
                        }
                    },
                    onDragCancel = { dragAccumulator = 0f },
                    onDragEnd = {
                        dragAccumulator = 0f
                    }
                )
            }
    ) {
        val segmentWidth = maxWidth / CaptureMode.entries.size
        val indicatorOffset by animateDpAsState(
            targetValue = segmentWidth * selectedMode.ordinal,
            label = "modeSliderOffset"
        )

        Box(
            modifier = Modifier
                .offset(x = indicatorOffset)
                .width(segmentWidth)
                .fillMaxHeight()
                .padding(4.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(WaypointOrange)
        )

        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CaptureMode.entries.forEach { mode ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable { onSelect(mode) },
                    contentAlignment = Alignment.Center
                ) {
                    val selected = mode == selectedMode
                    val textColor = if (selected) Color.Black else WaypointOrange
                    if (mode == CaptureMode.MAP) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Map,
                                contentDescription = null,
                                tint = textColor
                            )
                            Text("Map", color = textColor, fontWeight = FontWeight.SemiBold)
                        }
                    } else {
                        Text(
                            text = mode.name.lowercase().replaceFirstChar { it.uppercase() },
                            color = textColor,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SideModeSelector(
    selectedMode: CaptureMode,
    onSelect: (CaptureMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    var dragAccumulator by remember { mutableFloatStateOf(0f) }
    val dragThresholdPx = with(density) { 36.dp.toPx() }
    val modeCount = CaptureMode.entries.size

    BoxWithConstraints(
        modifier = modifier
            .width(76.dp)
            .height(144.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(WaypointBlack)
            .border(BorderStroke(1.2.dp, WaypointOrange), RoundedCornerShape(28.dp))
            .pointerInput(selectedMode) {
                var dragModeIndex = selectedMode.ordinal
                detectVerticalDragGestures(
                    onDragStart = {
                        dragAccumulator = 0f
                        dragModeIndex = selectedMode.ordinal
                    },
                    onVerticalDrag = { change, dragAmount ->
                        change.consume()
                        dragAccumulator += dragAmount

                        while (dragAccumulator > dragThresholdPx && dragModeIndex < modeCount - 1) {
                            dragModeIndex += 1
                            dragAccumulator -= dragThresholdPx
                            onSelect(CaptureMode.entries[dragModeIndex])
                        }

                        while (dragAccumulator < -dragThresholdPx && dragModeIndex > 0) {
                            dragModeIndex -= 1
                            dragAccumulator += dragThresholdPx
                            onSelect(CaptureMode.entries[dragModeIndex])
                        }
                    },
                    onDragCancel = { dragAccumulator = 0f },
                    onDragEnd = {
                        dragAccumulator = 0f
                    }
                )
            }
    ) {
        val segmentHeight = maxHeight / CaptureMode.entries.size
        val indicatorOffset by animateDpAsState(
            targetValue = segmentHeight * selectedMode.ordinal,
            label = "sideModeSliderOffset"
        )

        Box(
            modifier = Modifier
                .offset(y = indicatorOffset)
                .height(segmentHeight)
                .fillMaxWidth()
                .padding(4.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(WaypointOrange)
        )

        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CaptureMode.entries.forEach { mode ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clickable { onSelect(mode) },
                    contentAlignment = Alignment.Center
                ) {
                    val selected = mode == selectedMode
                    val textColor = if (selected) Color.Black else WaypointOrange
                    when (mode) {
                        CaptureMode.MAP -> {
                            Icon(
                                imageVector = Icons.Filled.Map,
                                contentDescription = "Map mode",
                                tint = textColor
                            )
                        }

                        else -> {
                            Text(
                                text = mode.name.lowercase().replaceFirstChar { it.uppercase() },
                                color = textColor,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MapPane(
    sharedMapView: MapView,
    isVisible: Boolean,
    overlayRenderState: MapOverlayRenderState?,
    onOverlayRenderState: (MapOverlayRenderState) -> Unit,
    location: Location?,
    waypoints: List<Waypoint>,
    mediaPoints: List<PhotoPoint>,
    format: CoordinateFormat,
    lastImportDetails: LastWaypointImport?,
    onAddWaypoint: (String, Double, Double) -> Unit,
    onUpdateWaypoint: (String, String, Double, Double) -> Unit,
    onDeleteWaypoint: (String) -> Unit,
    onClearWaypoints: () -> Unit,
    onClearMediaPoints: () -> Unit,
    onDeleteMediaPoint: (String) -> Unit,
    onImport: (WaypointImportMode) -> Unit,
    onOutputPoints: (PointExportFormat, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val panelScrollState = rememberScrollState()
    val photoMarkerIconBitmap = remember(context) { createMediaMarkerIconBitmap(context, MediaPointType.PHOTO) }
    val videoMarkerIconBitmap = remember(context) { createMediaMarkerIconBitmap(context, MediaPointType.VIDEO) }
    val waypointMarkerIconBitmap = remember(context) { createWaypointMarkerIconBitmap(context) }
    val currentLocationDotBitmap = remember(context) { createCurrentLocationDotBitmap(context) }
    var dataConnectionEnabled by remember { mutableStateOf<Boolean?>(null) }
    var mediaDisplayNameCache by remember { mutableStateOf<Map<String, String>>(emptyMap()) }

    LaunchedEffect(mediaPoints) {
        val snapshot = mediaPoints.toList()
        mediaDisplayNameCache = withContext(Dispatchers.IO) {
            snapshot.associate { point ->
                val resolvedLabel = runCatching { Uri.parse(point.uri) }.getOrNull()
                    ?.let { uri -> displayNameForUri(context, uri) }
                    ?.takeIf { it.isNotBlank() }
                    ?: point.label
                point.id to resolvedLabel
            }
        }
    }

    val waypointSignature = remember(waypoints) {
        waypoints.joinToString(separator = "|") { waypoint ->
            "${waypoint.id}:${waypoint.label}:${waypoint.lat}:${waypoint.lon}"
        }
    }
    val mediaSignature = remember(mediaPoints, mediaDisplayNameCache) {
        mediaPoints.joinToString(separator = "|") { point ->
            val displayName = mediaDisplayNameCache[point.id] ?: point.label
            "${point.id}:${point.mediaType}:${point.lat}:${point.lon}:${point.headingDeg}:${point.uri}:$displayName"
        }
    }
    val nextOverlayRenderState = remember(waypointSignature, mediaSignature, format) {
        MapOverlayRenderState(
            waypointSignature = waypointSignature,
            mediaSignature = mediaSignature,
            format = format
        )
    }

    var label by remember { mutableStateOf("Waypoint ${waypoints.size + 1}") }
    var entryInputMode by remember { mutableStateOf(MarkerLocationInputMode.LAT_LON) }
    var coordinateInputText by remember {
        mutableStateOf(
            location?.let {
                CoordinateFormatter.format(CoordinateFormat.LAT_LON, it.latitude, it.longitude)
            }.orEmpty()
        )
    }
    var addressInputText by remember { mutableStateOf("") }
    var waypointInputStatus by remember { mutableStateOf("") }
    var mapViewRef by remember { mutableStateOf<MapView?>(null) }
    var hasCenteredOnUser by remember { mutableStateOf(false) }
    var editingWaypointId by remember { mutableStateOf<String?>(null) }
    var editingWaypointLabel by remember { mutableStateOf("") }
    var editingInputMode by remember { mutableStateOf(MarkerLocationInputMode.LAT_LON) }
    var editingWaypointCoordinateText by remember { mutableStateOf("") }
    var editingWaypointAddressText by remember { mutableStateOf("") }
    var editingWaypointLatLon by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var pendingDeleteWaypoint by remember { mutableStateOf<Waypoint?>(null) }
    var pendingClearWaypoints by remember { mutableStateOf(false) }
    var pendingClearMediaPoints by remember { mutableStateOf(false) }
    var pendingDeleteMediaPoint by remember { mutableStateOf<PhotoPoint?>(null) }
    var focusedPointKey by remember { mutableStateOf<String?>(null) }
    var focusRequestCounter by remember { mutableIntStateOf(0) }
    var selectedPointExportFormat by remember { mutableStateOf(PointExportFormat.CSV) }
    var attachPhotosToKmz by remember { mutableStateOf(false) }
    var selectedImportMode by remember { mutableStateOf(WaypointImportMode.MERGE) }
    var showImportPointsDialog by remember { mutableStateOf(false) }
    var showOutputPointsDialog by remember { mutableStateOf(false) }
    val currentLocationMarkerKey = remember { "__current_location_marker__" }
    val isEditingWaypoint = editingWaypointId != null
    val markerPointKey: (String) -> String = { waypointId -> "marker:$waypointId" }
    val mediaPointKey: (String) -> String = { photoId -> "media:$photoId" }
    val displayNameForMediaPoint: (PhotoPoint) -> String = { point ->
        mediaDisplayNameCache[point.id] ?: point.label
    }
    val openMediaPoint: (PhotoPoint) -> Unit = { point ->
        val uri = runCatching { Uri.parse(point.uri) }.getOrNull()
        val label = displayNameForMediaPoint(point)
        if (uri == null || !openMediaUri(context, uri, point.mediaType)) {
            waypointInputStatus = "Unable to open ${mediaTypeDisplayLabel(point.mediaType).lowercase(Locale.US)}: $label"
        }
    }

    val clearEditingWaypoint = {
        editingWaypointId = null
        editingWaypointLabel = ""
        editingInputMode = MarkerLocationInputMode.LAT_LON
        editingWaypointCoordinateText = ""
        editingWaypointAddressText = ""
        editingWaypointLatLon = null
    }
    val beginEditingWaypoint: (Waypoint) -> Unit = { waypoint ->
        editingWaypointId = waypoint.id
        editingWaypointLabel = waypoint.label
        editingInputMode = MarkerLocationInputMode.LAT_LON
        editingWaypointCoordinateText = CoordinateFormatter.format(
            CoordinateFormat.LAT_LON,
            waypoint.lat,
            waypoint.lon
        )
        editingWaypointAddressText = ""
        editingWaypointLatLon = waypoint.lat to waypoint.lon
        waypointInputStatus = "Editing waypoint: ${waypoint.label}"
        scope.launch { panelScrollState.animateScrollTo(0) }
    }
    val deleteWaypointFromBubble: (Waypoint) -> Unit = { waypoint ->
        pendingDeleteWaypoint = waypoint
    }

    LaunchedEffect(isVisible) {
        if (!isVisible) {
            pendingDeleteWaypoint = null
            pendingDeleteMediaPoint = null
            pendingClearWaypoints = false
            pendingClearMediaPoints = false
            showImportPointsDialog = false
            showOutputPointsDialog = false
            focusedPointKey = null
            clearEditingWaypoint()
            mapViewRef?.let { map -> runCatching { InfoWindow.closeAllInfoWindowsOn(map) } }
        }
    }

    if (isVisible) {
        pendingDeleteWaypoint?.let { waypoint ->
            AlertDialog(
                onDismissRequest = { pendingDeleteWaypoint = null },
                containerColor = WaypointPanelRaised,
                titleContentColor = Color.White,
                textContentColor = WaypointMutedText,
                title = { Text("Remove Waypoint") },
                text = { Text("Remove ${waypoint.label}?") },
                confirmButton = {
                    WaypointButton(
                        onClick = {
                            onDeleteWaypoint(waypoint.id)
                            if (editingWaypointId == waypoint.id) {
                                clearEditingWaypoint()
                            }
                            if (focusedPointKey == markerPointKey(waypoint.id)) {
                                focusedPointKey = null
                            }
                            mapViewRef?.let { InfoWindow.closeAllInfoWindowsOn(it) }
                            waypointInputStatus = "Removed waypoint: ${waypoint.label}"
                            pendingDeleteWaypoint = null
                        }
                    ) {
                        Text("Remove")
                    }
                },
                dismissButton = {
                    WaypointButton(onClick = { pendingDeleteWaypoint = null }) {
                        Text("Cancel")
                    }
                }
            )
        }
    }

    if (isVisible) {
        pendingDeleteMediaPoint?.let { mediaPoint ->
            val mediaDisplayName = displayNameForMediaPoint(mediaPoint)
            val mediaLabel = mediaTypeDisplayLabel(mediaPoint.mediaType)
            AlertDialog(
                onDismissRequest = { pendingDeleteMediaPoint = null },
                containerColor = WaypointPanelRaised,
                titleContentColor = Color.White,
                textContentColor = WaypointMutedText,
                title = { Text("Delete $mediaLabel") },
                text = { Text("Delete $mediaDisplayName?") },
                confirmButton = {
                    WaypointButton(
                        onClick = {
                            onDeleteMediaPoint(mediaPoint.id)
                            if (focusedPointKey == mediaPointKey(mediaPoint.id)) {
                                focusedPointKey = null
                            }
                            mapViewRef?.let { InfoWindow.closeAllInfoWindowsOn(it) }
                            waypointInputStatus = "Deleted ${mediaLabel.lowercase(Locale.US)}: $mediaDisplayName"
                            pendingDeleteMediaPoint = null
                        }
                    ) {
                        Text("Delete")
                    }
                },
                dismissButton = {
                    WaypointButton(onClick = { pendingDeleteMediaPoint = null }) {
                        Text("Cancel")
                    }
                }
            )
        }
    }

    if (isVisible && pendingClearWaypoints) {
        AlertDialog(
            onDismissRequest = { pendingClearWaypoints = false },
            containerColor = WaypointPanelRaised,
            titleContentColor = Color.White,
            textContentColor = WaypointMutedText,
            title = { Text("Clear Waypoints") },
            text = { Text("Remove all user and imported waypoints from the map?") },
            confirmButton = {
                WaypointButton(
                    destructive = true,
                    onClick = {
                        onClearWaypoints()
                        clearEditingWaypoint()
                        focusedPointKey = null
                        mapViewRef?.let { InfoWindow.closeAllInfoWindowsOn(it) }
                        waypointInputStatus = "Cleared all waypoints"
                        pendingClearWaypoints = false
                    }
                ) {
                    Text("Clear")
                }
            },
            dismissButton = {
                WaypointButton(onClick = { pendingClearWaypoints = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (isVisible && pendingClearMediaPoints) {
        AlertDialog(
            onDismissRequest = { pendingClearMediaPoints = false },
            containerColor = WaypointPanelRaised,
            titleContentColor = Color.White,
            textContentColor = WaypointMutedText,
            title = { Text("Clear Media") },
            text = { Text("Delete all photo and video map entries and remove their files from the device when possible?") },
            confirmButton = {
                WaypointButton(
                    destructive = true,
                    onClick = {
                        onClearMediaPoints()
                        focusedPointKey = null
                        mapViewRef?.let { InfoWindow.closeAllInfoWindowsOn(it) }
                        pendingClearMediaPoints = false
                    }
                ) {
                    Text("Clear")
                }
            },
            dismissButton = {
                WaypointButton(onClick = { pendingClearMediaPoints = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (isVisible && showImportPointsDialog) {
        AlertDialog(
            onDismissRequest = { showImportPointsDialog = false },
            containerColor = WaypointPanelRaised,
            titleContentColor = Color.White,
            textContentColor = WaypointMutedText,
            title = { Text("Import Points") },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Supported waypoint file types",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("CSV", "KML", "KMZ", "GPX").forEach { formatLabel ->
                            WaypointFilterChip(
                                selected = false,
                                onClick = {},
                                label = { Text(formatLabel) }
                            )
                        }
                    }
                    Text(
                        text = "Import mode",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WaypointImportMode.entries.forEach { importMode ->
                            WaypointFilterChip(
                                selected = selectedImportMode == importMode,
                                onClick = { selectedImportMode = importMode },
                                label = { Text(importMode.label) }
                            )
                        }
                    }
                    if (selectedImportMode == WaypointImportMode.REPLACE_EXISTING) {
                        Card(
                            colors = androidx.compose.material3.CardDefaults.cardColors(
                                containerColor = WaypointDestructiveDeep.copy(alpha = 0.9f),
                                contentColor = Color.White
                            ),
                            border = BorderStroke(1.dp, WaypointBlack)
                        ) {
                            Text(
                                text = "Replace Existing will overwrite all current waypoints after a successful import. Photos and videos are not affected.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }
                    }
                    Text(
                        text = "Imports waypoint records only. Exported photo and video points are ignored.",
                        style = MaterialTheme.typography.bodySmall,
                        color = WaypointMutedText
                    )
                }
            },
            confirmButton = {
                WaypointButton(
                    onClick = {
                        showImportPointsDialog = false
                        onImport(selectedImportMode)
                    }
                ) {
                    Text("Choose File")
                }
            },
            dismissButton = {
                WaypointButton(onClick = { showImportPointsDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (isVisible && showOutputPointsDialog) {
        AlertDialog(
            onDismissRequest = { showOutputPointsDialog = false },
            containerColor = WaypointPanelRaised,
            titleContentColor = Color.White,
            textContentColor = WaypointMutedText,
            title = { Text("Output Points") },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Export format",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PointExportFormat.entries.forEach { exportFormat ->
                            WaypointFilterChip(
                                selected = selectedPointExportFormat == exportFormat,
                                onClick = { selectedPointExportFormat = exportFormat },
                                label = { Text(exportFormat.label) }
                            )
                        }
                    }

                    if (
                        selectedPointExportFormat == PointExportFormat.KMZ &&
                        mediaPoints.any { it.mediaType == MediaPointType.PHOTO }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Attach Photos",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White
                            )
                            Switch(
                                checked = attachPhotosToKmz,
                                onCheckedChange = { attachPhotosToKmz = it },
                                colors = waypointSwitchColors()
                            )
                        }
                    }
                }
            },
            confirmButton = {
                WaypointButton(
                    onClick = {
                        showOutputPointsDialog = false
                        onOutputPoints(
                            selectedPointExportFormat,
                            attachPhotosToKmz && selectedPointExportFormat == PointExportFormat.KMZ
                        )
                    }
                ) {
                    Text("Export")
                }
            },
            dismissButton = {
                WaypointButton(onClick = { showOutputPointsDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    LaunchedEffect(focusRequestCounter, focusedPointKey, mapViewRef, isVisible) {
        if (!isVisible) return@LaunchedEffect
        if (focusRequestCounter == 0) return@LaunchedEffect
        val targetKey = focusedPointKey ?: return@LaunchedEffect
        val mapView = mapViewRef ?: return@LaunchedEffect
        val marker = mapView.overlays
            .filterIsInstance<Marker>()
            .firstOrNull { overlay ->
                when (val relatedObject = overlay.relatedObject) {
                    is Waypoint -> markerPointKey(relatedObject.id) == targetKey
                    is PhotoPoint -> mediaPointKey(relatedObject.id) == targetKey
                    else -> false
                }
            }
            ?: return@LaunchedEffect

        InfoWindow.closeAllInfoWindowsOn(mapView)
        mapView.controller.animateTo(marker.position)
        marker.showInfoWindow()
        mapView.invalidate()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { alpha = if (isVisible) 1f else 0f }
    ) {
        AndroidView(
            factory = {
                (sharedMapView.parent as? ViewGroup)?.removeView(sharedMapView)
                mapViewRef = sharedMapView
                sharedMapView
            },
            update = { mapView ->
                mapViewRef = mapView
                if (!isVisible) return@AndroidView
                runCatching {
                    val activeMapView = mapViewRef ?: return@runCatching
                    val networkAvailable = isNetworkAvailable(context)
                    if (dataConnectionEnabled != networkAvailable) {
                        activeMapView.setUseDataConnection(networkAvailable)
                        dataConnectionEnabled = networkAvailable
                    }
                    var mapChanged = false

                    val shouldRebuildOverlays = activeMapView.overlays.isEmpty() ||
                        overlayRenderState != nextOverlayRenderState

                    if (shouldRebuildOverlays) {
                        activeMapView.overlays.clear()
                        activeMapView.overlays.add(
                            MapEventsOverlay(
                                object : MapEventsReceiver {
                                    override fun singleTapConfirmedHelper(p: GeoPoint): Boolean {
                                        mapViewRef?.let { map ->
                                            runCatching { InfoWindow.closeAllInfoWindowsOn(map) }
                                        }
                                        focusedPointKey = null
                                        return true
                                    }

                                    override fun longPressHelper(p: GeoPoint): Boolean {
                                        mapViewRef?.let { map ->
                                            runCatching { InfoWindow.closeAllInfoWindowsOn(map) }
                                        }
                                        focusedPointKey = null
                                        val waypointLabel = label.ifBlank { "Waypoint ${waypoints.size + 1}" }
                                        onAddWaypoint(waypointLabel, p.latitude, p.longitude)
                                        coordinateInputText = CoordinateFormatter.format(
                                            entryInputMode.coordinateFormat ?: CoordinateFormat.LAT_LON,
                                            p.latitude,
                                            p.longitude
                                        )
                                        waypointInputStatus = "Placed waypoint: $waypointLabel"
                                        label = "Waypoint ${waypoints.size + 2}"
                                        return true
                                    }
                                }
                            )
                        )

                        mediaPoints.forEach { point ->
                            val fanPolygon = runCatching {
                                Polygon(activeMapView).apply {
                                    points = photoViewFanPoints(point)
                                    setFillColor(android.graphics.Color.argb(36, 232, 119, 34))
                                    setStrokeColor(android.graphics.Color.argb(150, 232, 119, 34))
                                    setStrokeWidth(2f)
                                }
                            }.getOrNull()
                            if (fanPolygon != null) {
                                activeMapView.overlays.add(fanPolygon)
                            }
                        }

                        waypoints.forEach { wp ->
                            val marker = Marker(activeMapView).apply {
                                position = GeoPoint(wp.lat, wp.lon)
                                setAnchor(0.38f, Marker.ANCHOR_BOTTOM)
                                setInfoWindowAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_TOP)
                                setIcon(android.graphics.drawable.BitmapDrawable(context.resources, waypointMarkerIconBitmap))
                                title = wp.label
                                snippet = CoordinateFormatter.format(format, wp.lat, wp.lon)
                                relatedObject = wp
                                infoWindow = WaypointMarkerInfoWindow(
                                    mapView = activeMapView,
                                    onRenameRequested = beginEditingWaypoint,
                                    onDeleteRequested = deleteWaypointFromBubble
                                )
                                setOnMarkerClickListener { markerRef, mapViewRef ->
                                    focusedPointKey = markerPointKey(wp.id)
                                    markerRef.showInfoWindow()
                                    mapViewRef?.controller?.animateTo(markerRef.position)
                                    true
                                }
                            }
                            activeMapView.overlays.add(marker)
                        }

                        mediaPoints.forEach { point ->
                            val marker = Marker(activeMapView).apply {
                                position = GeoPoint(point.lat, point.lon)
                                relatedObject = point
                                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                                setInfoWindowAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_TOP)
                                val iconBitmap = if (point.mediaType == MediaPointType.PHOTO) {
                                    photoMarkerIconBitmap
                                } else {
                                    videoMarkerIconBitmap
                                }
                                setIcon(android.graphics.drawable.BitmapDrawable(context.resources, iconBitmap))
                                title = mediaDisplayNameCache[point.id]
                                    ?: point.label.ifBlank {
                                        mediaTypeDisplayLabel(point.mediaType)
                                    }
                                snippet = "${mediaTypeDisplayLabel(point.mediaType)} facing ${point.headingDeg.toInt()}° ${headingCardinal(point.headingDeg.toFloat())}"
                                subDescription = CoordinateFormatter.format(format, point.lat, point.lon)
                                infoWindow = MediaMarkerInfoWindow(
                                    mapView = activeMapView,
                                    context = context,
                                    coordinateFormat = format,
                                    onOpenRequested = openMediaPoint
                                )
                                setOnMarkerClickListener { markerRef, mapViewRef ->
                                    focusedPointKey = mediaPointKey(point.id)
                                    markerRef.showInfoWindow()
                                    mapViewRef?.controller?.animateTo(markerRef.position)
                                    true
                                }
                            }
                            activeMapView.overlays.add(marker)
                        }

                        onOverlayRenderState(nextOverlayRenderState)
                        mapChanged = true
                    }

                    val existingCurrentMarker = activeMapView.overlays
                        .filterIsInstance<Marker>()
                        .firstOrNull { marker -> marker.relatedObject == currentLocationMarkerKey }

                    if (location != null) {
                        val current = existingCurrentMarker ?: Marker(activeMapView).apply {
                            relatedObject = currentLocationMarkerKey
                            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                            icon = android.graphics.drawable.BitmapDrawable(
                                context.resources,
                                currentLocationDotBitmap
                            )
                            setOnMarkerClickListener { _, _ -> true }
                            activeMapView.overlays.add(this)
                            mapChanged = true
                        }

                        val nextPosition = GeoPoint(location.latitude, location.longitude)
                        val existingPosition = current.position
                        if (
                            existingPosition == null ||
                            existingPosition.latitude != nextPosition.latitude ||
                            existingPosition.longitude != nextPosition.longitude
                        ) {
                            current.position = nextPosition
                            mapChanged = true
                        }

                        if (!hasCenteredOnUser) {
                            activeMapView.controller.setZoom(16.0)
                            activeMapView.controller.setCenter(current.position)
                            hasCenteredOnUser = true
                            mapChanged = true
                        }
                    } else if (existingCurrentMarker != null) {
                        activeMapView.overlays.remove(existingCurrentMarker)
                        mapChanged = true
                    }

                    if (mapChanged) {
                        activeMapView.invalidate()
                    }
                }.onFailure { error ->
                    Log.w("WaypointCam", "Map update skipped due to transient state", error)
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clipToBounds()
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 300.dp)
                .background(WaypointPanelBlack)
                .zIndex(1f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(panelScrollState)
                    .padding(start = 10.dp, top = 10.dp, end = 10.dp, bottom = 6.dp)
            ) {
                Text(
                    if (isEditingWaypoint) "Rename Waypoint" else "Waypoints",
                    style = MaterialTheme.typography.titleMedium
                )

                if (isEditingWaypoint) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        colors = androidx.compose.material3.CardDefaults.cardColors(
                            containerColor = WaypointPanelRaised,
                            contentColor = Color.White
                        )
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "Rename Waypoint",
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White
                        )
                        OutlinedTextField(
                            value = editingWaypointLabel,
                            onValueChange = { editingWaypointLabel = it },
                            label = { Text("Waypoint name") },
                            colors = mapFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp)
                        )
                        Text(
                            text = "Edit Location",
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            modifier = Modifier.padding(top = 10.dp)
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MarkerLocationInputMode.entries.forEach { inputMode ->
                                WaypointFilterChip(
                                    selected = editingInputMode == inputMode,
                                    onClick = {
                                        if (inputMode != editingInputMode) {
                                            val currentCoordinateFormat = editingInputMode.coordinateFormat
                                            val nextCoordinateFormat = inputMode.coordinateFormat
                                            when {
                                                currentCoordinateFormat != null &&
                                                    nextCoordinateFormat != null -> {
                                                    CoordinateFormatter.parse(
                                                        currentCoordinateFormat,
                                                        editingWaypointCoordinateText
                                                    )?.let { (lat, lon) ->
                                                        editingWaypointCoordinateText = CoordinateFormatter.format(
                                                            nextCoordinateFormat,
                                                            lat,
                                                            lon
                                                        )
                                                    }
                                                }

                                                nextCoordinateFormat != null -> {
                                                    editingWaypointLatLon?.let { (lat, lon) ->
                                                        editingWaypointCoordinateText = formatForMarkerInput(
                                                            inputMode,
                                                            lat,
                                                            lon
                                                        )
                                                    }
                                                }
                                            }

                                            editingInputMode = inputMode
                                        }
                                    },
                                    label = { Text(inputMode.chipLabel) }
                                )
                            }
                        }
                        OutlinedTextField(
                            value = if (editingInputMode == MarkerLocationInputMode.ADDRESS) {
                                editingWaypointAddressText
                            } else {
                                editingWaypointCoordinateText
                            },
                            onValueChange = {
                                if (editingInputMode == MarkerLocationInputMode.ADDRESS) {
                                    editingWaypointAddressText = it
                                } else {
                                    editingWaypointCoordinateText = it
                                }
                            },
                            label = { Text(markerLocationFieldLabel(editingInputMode)) },
                            colors = mapFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp)
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            WaypointButton(
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                onClick = {
                                    scope.launch {
                                        val waypointId = editingWaypointId
                                        val trimmed = editingWaypointLabel.trim()
                                        if (waypointId == null) return@launch

                                        if (trimmed.isBlank()) {
                                            waypointInputStatus = "Waypoint name cannot be blank"
                                            return@launch
                                        }

                                        val parsed = if (editingInputMode == MarkerLocationInputMode.ADDRESS) {
                                            val query = editingWaypointAddressText.trim()
                                            if (query.isBlank()) {
                                                waypointInputStatus = "Address cannot be blank"
                                                return@launch
                                            }
                                            if (!Geocoder.isPresent()) {
                                                waypointInputStatus = "Address lookup unavailable on this device"
                                                return@launch
                                            }
                                            waypointInputStatus = "Searching address..."
                                            geocodeAddressOrNull(context, query)
                                        } else {
                                            CoordinateFormatter.parse(
                                                editingInputMode.coordinateFormat
                                                    ?: CoordinateFormat.LAT_LON,
                                                editingWaypointCoordinateText
                                            )
                                        }

                                        if (parsed != null) {
                                            val (lat, lon) = parsed
                                            onUpdateWaypoint(waypointId, trimmed, lat, lon)
                                            waypointInputStatus = "Updated waypoint: $trimmed"
                                            clearEditingWaypoint()
                                        } else {
                                            waypointInputStatus = if (editingInputMode == MarkerLocationInputMode.ADDRESS) {
                                                "Address not found"
                                            } else {
                                                "Invalid ${editingInputMode.chipLabel} input"
                                            }
                                        }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = null
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Save", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            WaypointButton(
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                onClick = {
                                    clearEditingWaypoint()
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = null
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Cancel", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            WaypointButton(
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                onClick = {
                                    val waypointId = editingWaypointId
                                    val labelToRemove = editingWaypointLabel.trim().ifBlank { "Waypoint" }
                                    if (waypointId != null) {
                                        pendingDeleteWaypoint = Waypoint(
                                            id = waypointId,
                                            label = labelToRemove,
                                            lat = Double.NaN,
                                            lon = Double.NaN
                                        )
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Delete,
                                    contentDescription = null
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Remove", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            } else {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Waypoint name") },
                    colors = mapFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MarkerLocationInputMode.entries.forEach { inputMode ->
                        WaypointFilterChip(
                            selected = entryInputMode == inputMode,
                            onClick = {
                                if (inputMode != entryInputMode) {
                                    val currentCoordinateFormat = entryInputMode.coordinateFormat
                                    val nextCoordinateFormat = inputMode.coordinateFormat
                                    when {
                                        currentCoordinateFormat != null &&
                                            nextCoordinateFormat != null -> {
                                            CoordinateFormatter.parse(
                                                currentCoordinateFormat,
                                                coordinateInputText
                                            )?.let { (lat, lon) ->
                                                coordinateInputText = CoordinateFormatter.format(
                                                    nextCoordinateFormat,
                                                    lat,
                                                    lon
                                                )
                                            } ?: location?.let {
                                                coordinateInputText = CoordinateFormatter.format(
                                                    nextCoordinateFormat,
                                                    it.latitude,
                                                    it.longitude
                                                )
                                            }
                                        }

                                        nextCoordinateFormat != null -> {
                                            location?.let {
                                                coordinateInputText = CoordinateFormatter.format(
                                                    nextCoordinateFormat,
                                                    it.latitude,
                                                    it.longitude
                                                )
                                            }
                                        }
                                    }
                                    entryInputMode = inputMode
                                }
                            },
                            label = { Text(inputMode.chipLabel) }
                        )
                    }
                }

                OutlinedTextField(
                    value = if (entryInputMode == MarkerLocationInputMode.ADDRESS) {
                        addressInputText
                    } else {
                        coordinateInputText
                    },
                    onValueChange = {
                        if (entryInputMode == MarkerLocationInputMode.ADDRESS) {
                            addressInputText = it
                        } else {
                            coordinateInputText = it
                        }
                    },
                    label = { Text(markerLocationFieldLabel(entryInputMode)) },
                    colors = mapFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WaypointButton(onClick = {
                        scope.launch {
                            val parsed = if (entryInputMode == MarkerLocationInputMode.ADDRESS) {
                                val query = addressInputText.trim()
                                if (query.isBlank()) {
                                    waypointInputStatus = "Address cannot be blank"
                                    return@launch
                                }
                                if (!Geocoder.isPresent()) {
                                    waypointInputStatus = "Address lookup unavailable on this device"
                                    return@launch
                                }
                                waypointInputStatus = "Searching address..."
                                geocodeAddressOrNull(context, query)
                            } else {
                                CoordinateFormatter.parse(
                                    entryInputMode.coordinateFormat ?: CoordinateFormat.LAT_LON,
                                    coordinateInputText
                                )
                            }

                            if (parsed != null) {
                                val (lat, lon) = parsed
                                onAddWaypoint(label.ifBlank { "Waypoint" }, lat, lon)
                                waypointInputStatus = "Waypoint added"
                                coordinateInputText = CoordinateFormatter.format(
                                    CoordinateFormat.LAT_LON,
                                    lat,
                                    lon
                                )
                            } else {
                                waypointInputStatus = if (entryInputMode == MarkerLocationInputMode.ADDRESS) {
                                    "Address not found"
                                } else {
                                    "Invalid ${entryInputMode.chipLabel} input"
                                }
                            }
                        }
                    }) {
                        Text("Add")
                    }

                    WaypointButton(onClick = {
                        if (location != null) {
                            onAddWaypoint(label.ifBlank { "Current" }, location.latitude, location.longitude)
                            coordinateInputText = CoordinateFormatter.format(
                                entryInputMode.coordinateFormat ?: CoordinateFormat.LAT_LON,
                                location.latitude,
                                location.longitude
                            )
                            waypointInputStatus = "Added waypoint at current location"
                        } else {
                            waypointInputStatus = "Current location unavailable"
                        }
                    }) {
                        Text("Add Current")
                    }
                }
            }

                if (waypointInputStatus.isNotBlank()) {
                    Text(
                        text = waypointInputStatus,
                        style = MaterialTheme.typography.bodySmall,
                        color = WaypointMutedText,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                lastImportDetails?.let { importDetails ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        colors = androidx.compose.material3.CardDefaults.cardColors(
                            containerColor = WaypointPanelRaised,
                            contentColor = Color.White
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = "Last Import",
                                style = MaterialTheme.typography.labelLarge,
                                color = WaypointOrange
                            )
                            Text(
                                text = importDetails.summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                            Text(
                                text = "File: ${importDetails.fileName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = WaypointMutedText,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                            Text(
                                text = "Mode: ${importDetails.mode.label}",
                                style = MaterialTheme.typography.bodySmall,
                                color = WaypointMutedText
                            )
                            Text(
                                text = "Imported: ${importDetails.importedAt}",
                                style = MaterialTheme.typography.bodySmall,
                                color = WaypointMutedText
                            )
                        }
                    }
                }

                if (waypoints.isNotEmpty() || mediaPoints.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Existing Points", style = MaterialTheme.typography.titleSmall)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (waypoints.isNotEmpty()) {
                            Text(
                                text = "Waypoints",
                                style = MaterialTheme.typography.labelLarge,
                                color = WaypointMutedText
                            )
                            waypoints.forEach { waypoint ->
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            focusedPointKey = markerPointKey(waypoint.id)
                                            focusRequestCounter += 1
                                        },
                                    border = if (focusedPointKey == markerPointKey(waypoint.id)) {
                                        BorderStroke(1.dp, WaypointOrange)
                                    } else {
                                        null
                                    },
                                    colors = androidx.compose.material3.CardDefaults.cardColors(
                                        containerColor = if (focusedPointKey == markerPointKey(waypoint.id)) {
                                            WaypointPanelActive
                                        } else {
                                            WaypointPanelRaised
                                        },
                                        contentColor = Color.White
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = waypoint.label,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = Color.White
                                            )
                                            Text(
                                                text = CoordinateFormatter.format(
                                                    format,
                                                    waypoint.lat,
                                                    waypoint.lon
                                                ),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = WaypointMutedText
                                            )
                                        }
                                        WaypointIconSurfaceButton(
                                            onClick = { beginEditingWaypoint(waypoint) },
                                            imageVector = Icons.Filled.Edit,
                                            contentDescription = "Edit waypoint",
                                            size = 34.dp
                                        )
                                    }
                                }
                            }
                        }

                        if (mediaPoints.isNotEmpty()) {
                            if (waypoints.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(4.dp))
                            }
                            Text(
                                text = "Media",
                                style = MaterialTheme.typography.labelLarge,
                                color = WaypointMutedText
                            )
                            mediaPoints.forEach { photoPoint ->
                                val photoName = displayNameForMediaPoint(photoPoint)
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            openMediaPoint(photoPoint)
                                        },
                                    border = if (focusedPointKey == mediaPointKey(photoPoint.id)) {
                                        BorderStroke(1.dp, WaypointOrange)
                                    } else {
                                        null
                                    },
                                    colors = androidx.compose.material3.CardDefaults.cardColors(
                                        containerColor = if (focusedPointKey == mediaPointKey(photoPoint.id)) {
                                            WaypointPanelActive
                                        } else {
                                            WaypointPanelRaised
                                        },
                                        contentColor = Color.White
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = mediaTypeIcon(photoPoint.mediaType),
                                            contentDescription = null,
                                            tint = WaypointOrange,
                                            modifier = Modifier.padding(end = 10.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            MediaTypeBadge(
                                                type = photoPoint.mediaType,
                                                modifier = Modifier.padding(bottom = 6.dp)
                                            )
                                            Text(
                                                text = photoName,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${mediaTypeDisplayLabel(photoPoint.mediaType)} facing ${photoPoint.headingDeg.toInt()}° ${headingCardinal(photoPoint.headingDeg.toFloat())}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = WaypointMutedText
                                            )
                                            Text(
                                                text = CoordinateFormatter.format(
                                                    format,
                                                    photoPoint.lat,
                                                    photoPoint.lon
                                                ),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = WaypointMutedText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            WaypointIconSurfaceButton(
                                                onClick = { openMediaPoint(photoPoint) },
                                                imageVector = mediaTypeIcon(photoPoint.mediaType),
                                                contentDescription = mediaActionButtonLabel(photoPoint.mediaType),
                                                size = 34.dp,
                                                containerColor = mediaBadgeColor(photoPoint.mediaType)
                                            )
                                            WaypointIconSurfaceButton(
                                                onClick = {
                                                    focusedPointKey = mediaPointKey(photoPoint.id)
                                                    focusRequestCounter += 1
                                                },
                                                imageVector = Icons.Filled.Place,
                                                contentDescription = "Show ${mediaTypeDisplayLabel(photoPoint.mediaType).lowercase(Locale.US)} on map",
                                                size = 34.dp
                                            )
                                            WaypointIconSurfaceButton(
                                                onClick = { pendingDeleteMediaPoint = photoPoint },
                                                imageVector = Icons.Filled.Delete,
                                                contentDescription = "Delete ${mediaTypeDisplayLabel(photoPoint.mediaType).lowercase(Locale.US)}",
                                                size = 34.dp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(WaypointOrangeDeep.copy(alpha = 0.45f))
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(WaypointPanelBlack)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    WaypointButton(
                        onClick = { showImportPointsDialog = true },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Text("Import Points", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    WaypointButton(
                        onClick = { showOutputPointsDialog = true },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Text("Output Points", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    WaypointButton(
                        destructive = true,
                        enabled = waypoints.isNotEmpty(),
                        onClick = { pendingClearWaypoints = true },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Text("Clear Waypoints", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    WaypointButton(
                        destructive = true,
                        enabled = mediaPoints.isNotEmpty(),
                        onClick = { pendingClearMediaPoints = true },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Text("Clear Media", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

private fun formatWaypointImportSummary(
    importMode: WaypointImportMode,
    fileName: String,
    formatLabel: String,
    importedCount: Int,
    ignoredCount: Int,
    duplicateCount: Int = 0
): String {
    val detailParts = buildList {
        if (duplicateCount > 0) {
            add("$duplicateCount duplicate${if (duplicateCount == 1) "" else "s"}")
        }
        if (ignoredCount > 0) {
            add("$ignoredCount ignored")
        }
    }
    val detailSuffix = if (detailParts.isNotEmpty()) {
        " (${detailParts.joinToString(", ")})"
    } else {
        ""
    }
    val modePrefix = "${importMode.label}: "
    val fileSuffix = " ($fileName)"

    return if (importedCount > 0) {
        "${modePrefix}Imported $importedCount waypoint(s) from $formatLabel$fileSuffix$detailSuffix"
    } else if (duplicateCount > 0) {
        "${modePrefix}No new waypoints imported from $formatLabel$fileSuffix$detailSuffix"
    } else {
        "${modePrefix}No waypoints found in $formatLabel$fileSuffix$detailSuffix"
    }
}

private fun formatWaypointImportTimestamp(timeZoneMode: AppTimeZoneMode): String {
    val zoneId = when (timeZoneMode) {
        AppTimeZoneMode.DEVICE -> ZoneId.systemDefault()
        AppTimeZoneMode.ZULU -> ZoneOffset.UTC
    }
    return ZonedDateTime.now(zoneId).format(
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.US)
    )
}

@Composable
private fun InlineBottomSheetOverlay(
    onDismissRequest: () -> Unit,
    content: @Composable () -> Unit
) {
    val dismissInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(20f)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.34f))
                .clickable(
                    interactionSource = dismissInteraction,
                    indication = null,
                    onClick = onDismissRequest
                )
        )

        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .fillMaxHeight(0.62f)
                .navigationBarsPadding()
                .clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)),
            color = WaypointPanelBlack,
            contentColor = Color.White
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(44.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(WaypointMutedText.copy(alpha = 0.75f))
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 6.dp)
                ) {
                    content()
                }
            }
        }
    }
}

@Composable
private fun AdvancedCameraSheet(
    showGrid: Boolean,
    onToggleGrid: (Boolean) -> Unit,
    timerSeconds: Int,
    onTimerSeconds: (Int) -> Unit,
    exposureCompensation: Int,
    exposureRange: IntRange,
    onExposureCompensation: (Int) -> Unit,
    manualExposureEnabled: Boolean,
    manualExposureSupported: Boolean,
    onManualExposureEnabled: (Boolean) -> Unit,
    manualIso: Int,
    onManualIso: (Int) -> Unit,
    manualIsoRange: IntRange,
    shutterMs: Int,
    onShutterMs: (Int) -> Unit,
    shutterRangeMs: IntRange,
    manualFocusEnabled: Boolean,
    manualFocusSupported: Boolean,
    onManualFocusEnabled: (Boolean) -> Unit,
    manualFocusDistanceM: Float,
    minFocusDistanceM: Float,
    measurementSystem: MeasurementSystem,
    onManualFocusDistanceM: (Float) -> Unit,
    manualWhiteBalance: WhiteBalancePreset,
    supportedWhiteBalancePresets: Set<WhiteBalancePreset>,
    onManualWhiteBalance: (WhiteBalancePreset) -> Unit,
    videoStabilizationEnabled: Boolean,
    videoStabilizationSupported: Boolean,
    onVideoStabilizationEnabled: (Boolean) -> Unit,
    lensFacing: Int
) {
    val accentColor = WaypointOrange
    val cardColor = WaypointPanelRaised
    val surfaceColor = WaypointPanelActive
    val mutedTextColor = WaypointMutedText
    val timerOptions = listOf(0, 3, 10)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Text(
            "Camera Controls",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = "Grid, timer, exposure, stabilization, and still-photo manual overrides are applied immediately when supported.",
            style = MaterialTheme.typography.bodySmall,
            color = mutedTextColor
        )
        Spacer(modifier = Modifier.height(12.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = cardColor)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    "Quick Actions",
                    style = MaterialTheme.typography.titleSmall,
                    color = mutedTextColor
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickToggleChip(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Filled.GridOn,
                        label = "Grid",
                        selected = showGrid,
                        onClick = { onToggleGrid(!showGrid) },
                        accentColor = accentColor,
                        surfaceColor = surfaceColor
                    )
                    QuickToggleChip(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Filled.Videocam,
                        label = "Stabilization",
                        selected = videoStabilizationSupported && videoStabilizationEnabled,
                        enabled = videoStabilizationSupported,
                        onClick = { onVideoStabilizationEnabled(!videoStabilizationEnabled) },
                        accentColor = accentColor,
                        surfaceColor = surfaceColor
                    )
                }
                if (!videoStabilizationSupported) {
                    Text(
                        text = "Video stabilization is not reported by this camera.",
                        style = MaterialTheme.typography.bodySmall,
                        color = mutedTextColor,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    "Timer",
                    style = MaterialTheme.typography.titleSmall,
                    color = mutedTextColor
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    timerOptions.forEach { seconds ->
                        IPhoneSegmentChip(
                            modifier = Modifier.weight(1f),
                            label = if (seconds == 0) "Off" else "${seconds}s",
                            selected = timerSeconds == seconds,
                            onClick = { onTimerSeconds(seconds) },
                            accentColor = accentColor,
                            surfaceColor = surfaceColor
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        AdvancedSliderCard(
            title = "Exposure",
            icon = Icons.Filled.Tune,
            valueLabel = if (exposureRange.isEmpty()) {
                "Unavailable"
            } else {
                "${if (exposureCompensation > 0) "+" else ""}$exposureCompensation EV"
            },
            value = exposureCompensation.toFloat(),
            onValueChange = { onExposureCompensation(it.toInt()) },
            valueRange = exposureRange.first.toFloat()..exposureRange.last.toFloat(),
            steps = (exposureRange.last - exposureRange.first - 1).coerceAtLeast(0),
            enabled = !exposureRange.isEmpty(),
            accentColor = accentColor,
            cardColor = cardColor,
            mutedTextColor = mutedTextColor,
            supportingText = if (exposureRange.isEmpty()) {
                "Exposure compensation is not available on this camera."
            } else {
                null
            }
        )

        Spacer(modifier = Modifier.height(10.dp))
        Text(
            "Manual Overrides",
            style = MaterialTheme.typography.titleMedium,
            color = Color.White
        )
        Text(
            text = "Applies to still photos only.",
            style = MaterialTheme.typography.bodySmall,
            color = mutedTextColor
        )
        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            QuickToggleChip(
                modifier = Modifier.weight(1f),
                icon = Icons.Filled.Speed,
                label = "Manual Exposure",
                selected = manualExposureSupported && manualExposureEnabled,
                enabled = manualExposureSupported,
                onClick = { onManualExposureEnabled(!manualExposureEnabled) },
                accentColor = accentColor,
                surfaceColor = surfaceColor
            )
            QuickToggleChip(
                modifier = Modifier.weight(1f),
                icon = Icons.Filled.CenterFocusStrong,
                label = "Manual Focus",
                selected = manualFocusSupported && manualFocusEnabled,
                enabled = manualFocusSupported,
                onClick = { onManualFocusEnabled(!manualFocusEnabled) },
                accentColor = accentColor,
                surfaceColor = surfaceColor
            )
        }

        if (!manualExposureSupported || !manualFocusSupported) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = buildString {
                    if (!manualExposureSupported) {
                        append("Manual ISO/shutter is not available on this camera.")
                    }
                    if (!manualFocusSupported) {
                        if (isNotEmpty()) append(' ')
                        append("Manual focus distance is not available on this camera.")
                    }
                },
                style = MaterialTheme.typography.bodySmall,
                color = mutedTextColor
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        AdvancedSliderCard(
            title = "ISO",
            icon = Icons.Filled.Speed,
            valueLabel = manualIso.toString(),
            value = manualIso.toFloat(),
            onValueChange = { onManualIso(it.toInt()) },
            valueRange = manualIsoRange.first.toFloat()..manualIsoRange.last.toFloat(),
            steps = (manualIsoRange.last - manualIsoRange.first - 1).coerceAtLeast(0),
            enabled = manualExposureSupported && manualExposureEnabled,
            accentColor = accentColor,
            cardColor = cardColor,
            mutedTextColor = mutedTextColor,
            supportingText = if (manualExposureSupported) {
                "Range ${manualIsoRange.first}-${manualIsoRange.last}"
            } else {
                "Manual ISO is not available on this camera."
            }
        )

        Spacer(modifier = Modifier.height(8.dp))
        AdvancedSliderCard(
            title = "Shutter",
            icon = Icons.Filled.Timer,
            valueLabel = "${shutterMs}ms",
            value = shutterMs.toFloat(),
            onValueChange = { onShutterMs(it.toInt()) },
            valueRange = shutterRangeMs.first.toFloat()..shutterRangeMs.last.toFloat(),
            steps = (shutterRangeMs.last - shutterRangeMs.first - 1).coerceAtLeast(0),
            enabled = manualExposureSupported && manualExposureEnabled,
            accentColor = accentColor,
            cardColor = cardColor,
            mutedTextColor = mutedTextColor,
            supportingText = if (manualExposureSupported) {
                "Range ${shutterRangeMs.first}-${shutterRangeMs.last}ms"
            } else {
                "Manual shutter is not available on this camera."
            }
        )

        Spacer(modifier = Modifier.height(8.dp))
        AdvancedSliderCard(
            title = "Focus Distance",
            icon = Icons.Filled.CenterFocusStrong,
            valueLabel = formatFocusDistanceLabel(manualFocusDistanceM, measurementSystem),
            value = manualFocusDistanceM,
            onValueChange = onManualFocusDistanceM,
            valueRange = minFocusDistanceM..15f,
            enabled = manualFocusSupported && manualFocusEnabled,
            accentColor = accentColor,
            cardColor = cardColor,
            mutedTextColor = mutedTextColor,
            supportingText = if (manualFocusSupported) {
                "Closest supported focus is ${formatFocusDistanceLabel(minFocusDistanceM, measurementSystem)}"
            } else {
                "Manual focus is not available on this camera."
            }
        )

        Spacer(modifier = Modifier.height(8.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = cardColor)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.WbSunny, contentDescription = null, tint = accentColor)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        "White Balance",
                        style = MaterialTheme.typography.titleSmall,
                        color = mutedTextColor
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WhiteBalancePreset.entries.chunked(3).forEach { columnModes ->
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            columnModes.forEach { mode ->
                                IPhoneSegmentChip(
                                    modifier = Modifier.fillMaxWidth(),
                                    label = whiteBalanceLabel(mode),
                                    selected = mode == manualWhiteBalance,
                                    enabled = mode in supportedWhiteBalancePresets,
                                    onClick = { onManualWhiteBalance(mode) },
                                    accentColor = accentColor,
                                    surfaceColor = surfaceColor
                                )
                            }
                        }
                    }
                }
                Text(
                    text = if (supportedWhiteBalancePresets.any { it != WhiteBalancePreset.AUTO }) {
                        "White balance preset applies to still photos. Auto keeps device AWB."
                    } else {
                        "White balance override is not available on this camera."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = mutedTextColor,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = cardColor)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = if (lensFacing == CameraSelector.LENS_FACING_BACK) {
                        "Rear camera active: AR overlays are enabled."
                    } else {
                        "Front camera active: AR overlays are disabled."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = mutedTextColor
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (videoStabilizationSupported) {
                        "Video stabilization is applied through Camera2 interop while recording video."
                    } else {
                        "This camera does not report video stabilization support."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = mutedTextColor
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Manual ISO and shutter do not combine with rear hardware flash. If flash is enabled, exposure stays automatic for that shot.",
                    style = MaterialTheme.typography.bodySmall,
                    color = mutedTextColor
                )
            }
        }
    }
}

@Composable
private fun QuickToggleChip(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    label: String,
    selected: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
    accentColor: Color,
    surfaceColor: Color
) {
    Surface(
        modifier = modifier
            .height(58.dp)
            .clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = if (!enabled) {
            surfaceColor
        } else if (selected) {
            accentColor
        } else {
            surfaceColor
        },
        border = BorderStroke(
            1.2.dp,
            if (!enabled) WaypointOrangeDeep.copy(alpha = 0.55f) else if (selected) WaypointBlack else WaypointOrangeDeep
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (!enabled) {
                    mutedDisabledTextColor()
                } else if (selected) {
                    WaypointBlack
                } else {
                    WaypointOrangeHighlight
                }
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                color = if (!enabled) {
                    mutedDisabledTextColor()
                } else if (selected) {
                    WaypointBlack
                } else {
                    WaypointOrangeHighlight
                }
            )
        }
    }
}

@Composable
private fun IPhoneSegmentChip(
    modifier: Modifier = Modifier,
    label: String,
    selected: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
    accentColor: Color,
    surfaceColor: Color
) {
    Surface(
        modifier = modifier
            .height(36.dp)
            .clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (!enabled) {
            surfaceColor
        } else if (selected) {
            accentColor
        } else {
            surfaceColor
        },
        border = BorderStroke(
            1.dp,
            if (!enabled) WaypointOrangeDeep.copy(alpha = 0.55f) else if (selected) WaypointBlack else WaypointOrangeDeep
        )
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = if (!enabled) {
                    mutedDisabledTextColor()
                } else if (selected) {
                    WaypointBlack
                } else {
                    WaypointOrangeHighlight
                }
            )
        }
    }
}

@Composable
private fun AdvancedSliderCard(
    title: String,
    icon: ImageVector,
    valueLabel: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    accentColor: Color,
    cardColor: Color,
    mutedTextColor: Color,
    steps: Int = 0,
    enabled: Boolean = true,
    supportingText: String? = null
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = cardColor)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(icon, contentDescription = null, tint = accentColor)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        title,
                        style = MaterialTheme.typography.titleSmall,
                        color = mutedTextColor
                    )
                }
                Text(
                    text = valueLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (enabled) Color.White else mutedDisabledTextColor(),
                    fontWeight = FontWeight.SemiBold
                )
            }

            Slider(
                value = value,
                onValueChange = onValueChange,
                valueRange = valueRange,
                steps = steps,
                enabled = enabled,
                colors = SliderDefaults.colors(
                    thumbColor = accentColor,
                    activeTrackColor = accentColor,
                    inactiveTrackColor = WaypointOrangeBurnt
                )
            )

            if (!supportingText.isNullOrBlank()) {
                Text(
                    text = supportingText,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (enabled) mutedTextColor else mutedDisabledTextColor()
                )
            }
        }
    }
}

@Composable
private fun mutedDisabledTextColor(): Color = WaypointMutedText.copy(alpha = 0.72f)

private fun whiteBalanceLabel(mode: WhiteBalancePreset): String {
    return when (mode) {
        WhiteBalancePreset.AUTO -> "Auto"
        WhiteBalancePreset.DAYLIGHT -> "Daylight"
        WhiteBalancePreset.CLOUDY -> "Cloudy"
        WhiteBalancePreset.INCANDESCENT -> "Warm"
        WhiteBalancePreset.FLUORESCENT -> "Cool"
    }
}

private fun formatFocusDistanceLabel(
    distanceMeters: Float,
    measurementSystem: MeasurementSystem
): String {
    return when (measurementSystem) {
        MeasurementSystem.METRIC -> "${String.format(Locale.US, "%.1f", distanceMeters)}m"
        MeasurementSystem.IMPERIAL -> "${String.format(Locale.US, "%.1f", distanceMeters * 3.28084f)}ft"
    }
}

@Composable
private fun SettingsSheet(
    settings: AppSettings,
    onClose: () -> Unit,
    onCoordinateFormat: (CoordinateFormat) -> Unit,
    onMeasurementSystem: (MeasurementSystem) -> Unit,
    onVideoCodec: (VideoCodec) -> Unit,
    onVideoQuality: (VideoQualitySetting) -> Unit,
    supportedVideoQualities: List<VideoQualityOption>,
    onVideoFrameRate: (Int) -> Unit,
    onShowReticle: (Boolean) -> Unit,
    onChooseSaveFolder: () -> Unit,
    onResetSaveRelativePath: () -> Unit,
    onTimeZoneMode: (AppTimeZoneMode) -> Unit,
    savePathValidation: CameraStorage.SavePathValidation
) {
    val activeLensLabel = lensFacingLabel(settings.lensFacing)
    val selectedVideoQualityOption = supportedVideoQualities.firstOrNull {
        it.quality == settings.videoQuality
    }
    val selectedFrameRateSummary = selectedVideoQualityOption
        ?.supportedFrameRates
        ?.joinToString(", ") { "$it FPS" }
        .orEmpty()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            WaypointIconSurfaceButton(
                onClick = onClose,
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Close settings",
                size = 36.dp
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Settings", style = MaterialTheme.typography.titleLarge, color = Color.White)
        }
        Spacer(modifier = Modifier.height(12.dp))

        EnumChips(
            title = "Coordinate Display",
            values = CoordinateFormat.entries,
            selected = settings.coordinateFormat,
            onSelect = onCoordinateFormat
        )

        EnumChips(
            title = "System of Measurement",
            values = MeasurementSystem.entries,
            selected = settings.measurementSystem,
            onSelect = onMeasurementSystem
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Viewfinder Reticle", style = MaterialTheme.typography.titleSmall, color = Color.White)
                Text(
                    text = "Show/hide center reticle overlay",
                    style = MaterialTheme.typography.bodySmall,
                    color = WaypointMutedText
                )
            }
            Switch(
                checked = settings.showReticle,
                onCheckedChange = onShowReticle,
                colors = waypointSwitchColors()
            )
        }

        Text("Photo Format", style = MaterialTheme.typography.titleSmall, color = Color.White)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WaypointFilterChip(
                selected = true,
                onClick = {},
                label = { Text("JPEG") },
                enabled = false
            )
        }

        EnumChips(
            title = "Video Codec",
            values = VideoCodec.entries,
            selected = settings.videoCodec,
            onSelect = onVideoCodec
        )
        Text(
            text = "$activeLensLabel modes shown below. Codec remains a preference and may fall back based on encoder support.",
            style = MaterialTheme.typography.bodySmall,
            color = WaypointMutedText,
            modifier = Modifier.padding(bottom = 10.dp)
        )

        VideoResolutionChips(
            options = supportedVideoQualities,
            selected = settings.videoQuality,
            onSelect = onVideoQuality
        )
        if (selectedVideoQualityOption != null) {
            Text(
                text = "Selected: ${videoQualityLabel(selectedVideoQualityOption.quality)} ${selectedVideoQualityOption.width}x${selectedVideoQualityOption.height}",
                style = MaterialTheme.typography.bodySmall,
                color = WaypointMutedText,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }

        VideoFrameRateChips(
            frameRates = supportedVideoQualities
                .firstOrNull { it.quality == settings.videoQuality }
                ?.supportedFrameRates
                .orEmpty(),
            selected = settings.videoFrameRate,
            onSelect = onVideoFrameRate
        )
        if (selectedVideoQualityOption != null && selectedFrameRateSummary.isNotBlank()) {
            Text(
                text = "$activeLensLabel ${selectedVideoQualityOption.width}x${selectedVideoQualityOption.height}: $selectedFrameRateSummary",
                style = MaterialTheme.typography.bodySmall,
                color = WaypointMutedText,
                modifier = Modifier.padding(bottom = 4.dp)
            )
        }
        Text(
            text = "Saved videos are checked after recording. If the camera falls back, the saved clip message will show the actual recorded resolution, FPS, and codec.",
            style = MaterialTheme.typography.bodySmall,
            color = WaypointMutedText,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        Spacer(modifier = Modifier.height(8.dp))
        Text("Save Location", style = MaterialTheme.typography.titleSmall, color = Color.White)
        OutlinedTextField(
            value = settings.saveRelativePath,
            onValueChange = {},
            label = { Text("Folder path") },
            supportingText = { Text(savePathValidation.message) },
            colors = mapFieldColors(),
            readOnly = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WaypointButton(
                onClick = onChooseSaveFolder
            ) {
                Text("Choose Folder")
            }
            WaypointButton(
                onClick = onResetSaveRelativePath
            ) {
                Text("Default")
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Text("App Time Zone", style = MaterialTheme.typography.titleSmall, color = Color.White)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WaypointFilterChip(
                selected = settings.timeZoneMode == AppTimeZoneMode.DEVICE,
                onClick = { onTimeZoneMode(AppTimeZoneMode.DEVICE) },
                label = { Text("System") }
            )
            WaypointFilterChip(
                selected = settings.timeZoneMode == AppTimeZoneMode.ZULU,
                onClick = { onTimeZoneMode(AppTimeZoneMode.ZULU) },
                label = { Text("GMT/Zulu") }
            )
        }

        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = "Current media path: ${settings.saveRelativePath}",
            style = MaterialTheme.typography.bodyMedium,
            color = WaypointMutedText
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Tap-to-focus is enabled on the preview.",
            style = MaterialTheme.typography.bodySmall,
            color = WaypointMutedText
        )
        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun <T : Enum<T>> EnumChips(
    title: String,
    values: List<T>,
    selected: T,
    onSelect: (T) -> Unit
) {
    Column(modifier = Modifier.padding(bottom = 10.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = Color.White)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            values.forEach { value ->
                WaypointFilterChip(
                    selected = selected == value,
                    onClick = { onSelect(value) },
                    label = { Text(value.name.replace('_', ' ')) }
                )
            }
        }
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun VideoResolutionChips(
    options: List<VideoQualityOption>,
    selected: VideoQualitySetting,
    onSelect: (VideoQualitySetting) -> Unit
) {
    Column(modifier = Modifier.padding(bottom = 10.dp)) {
        Text("Video Resolution", style = MaterialTheme.typography.titleSmall, color = Color.White)
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            options.forEach { option ->
                WaypointFilterChip(
                    selected = selected == option.quality,
                    onClick = { onSelect(option.quality) },
                    label = {
                        Text(
                            "${videoQualityLabel(option.quality)} ${option.width}x${option.height}"
                        )
                    }
                )
            }
        }
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun VideoFrameRateChips(
    frameRates: List<Int>,
    selected: Int,
    onSelect: (Int) -> Unit
) {
    Column(modifier = Modifier.padding(bottom = 10.dp)) {
        Text("Video Frame Rate", style = MaterialTheme.typography.titleSmall, color = Color.White)
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            frameRates.forEach { frameRate ->
                WaypointFilterChip(
                    selected = selected == frameRate,
                    onClick = { onSelect(frameRate) },
                    label = { Text("$frameRate FPS") }
                )
            }
        }
    }
}

private fun videoQualityLabel(quality: VideoQualitySetting): String {
    return when (quality) {
        VideoQualitySetting.SMALLEST -> "Low"
        VideoQualitySetting.SD -> "SD"
        VideoQualitySetting.HD -> "HD"
        VideoQualitySetting.FHD -> "FHD"
        VideoQualitySetting.UHD -> "UHD"
    }
}

private fun lensFacingLabel(lensFacing: Int): String {
    return if (lensFacing == CameraSelector.LENS_FACING_FRONT) {
        "Front camera"
    } else {
        "Rear camera"
    }
}

internal fun formatRequestedVideoMode(
    qualityOption: VideoQualityOption?,
    quality: VideoQualitySetting,
    frameRate: Int,
    codec: VideoCodec
): String {
    val resolution = if (qualityOption != null) {
        "${qualityOption.width}x${qualityOption.height}"
    } else {
        videoQualityLabel(quality)
    }
    val codecSuffix = when (codec) {
        VideoCodec.AUTO -> ""
        VideoCodec.H264 -> " H.264"
        VideoCodec.H265 -> " H.265"
    }
    return "$resolution @ $frameRate FPS$codecSuffix"
}

internal fun savedVideoMatchesRequestedMode(
    metadata: CameraStorage.SavedVideoMetadata,
    qualityOption: VideoQualityOption?,
    requestedFrameRate: Int,
    requestedCodec: VideoCodec
): Boolean {
    val resolutionMatches = if (qualityOption != null) {
        val actualWidth = metadata.width ?: 0
        val actualHeight = metadata.height ?: 0
        val actualLongEdge = maxOf(actualWidth, actualHeight)
        val actualShortEdge = minOf(actualWidth, actualHeight)
        val expectedLongEdge = maxOf(qualityOption.width, qualityOption.height)
        val expectedShortEdge = minOf(qualityOption.width, qualityOption.height)
        actualLongEdge == expectedLongEdge && actualShortEdge == expectedShortEdge
    } else {
        true
    }
    val frameRateMatches = metadata.frameRate?.let { abs(it - requestedFrameRate) <= 1.5f } ?: true
    val codecMatches = when (requestedCodec) {
        VideoCodec.AUTO -> true
        else -> metadata.codec?.let { it == requestedCodec } ?: true
    }
    return resolutionMatches && frameRateMatches && codecMatches
}

private fun treeUriToMediaRelativePath(uri: Uri): String? {
    val documentId = runCatching { DocumentsContract.getTreeDocumentId(uri) }.getOrNull()
        ?: return null
    val parts = documentId.split(':', limit = 2)
    if (parts.size != 2) return null
    if (!parts[0].equals("primary", ignoreCase = true)) return null

    val rawPath = parts[1]
        .replace('\\', '/')
        .trim('/')
        .trim()
    if (rawPath.isBlank()) return null

    return rawPath
}

private fun isNetworkAvailable(context: android.content.Context): Boolean {
    val cm = context.getSystemService(ConnectivityManager::class.java) ?: return false
    val network = cm.activeNetwork ?: return false
    val capabilities = cm.getNetworkCapabilities(network) ?: return false
    return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}
