package dev.alsatianconsulting.waypointcam.util

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.location.Location
import android.text.TextPaint
import dev.alsatianconsulting.waypointcam.data.MeasurementSystem
import dev.alsatianconsulting.waypointcam.data.OrientationData
import dev.alsatianconsulting.waypointcam.data.Waypoint
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.tan

data class ArMarkerOverlayState(
    val waypoints: List<Waypoint>,
    val observerLatitude: Double,
    val observerLongitude: Double,
    val orientation: OrientationData,
    val zoomRatio: Float,
    val measurementSystem: MeasurementSystem
)

data class ProjectedArMarker(
    val waypointId: String,
    val label: String,
    val horizontalDistanceMeters: Float,
    val measurementSystem: MeasurementSystem,
    val xPx: Float,
    val yPx: Float
)

data class ArMarkerProjectionResult(
    val visibleMarkers: List<ProjectedArMarker>,
    val hasLeftMarkers: Boolean,
    val hasRightMarkers: Boolean
)

fun projectArMarkers(
    state: ArMarkerOverlayState?,
    frameWidthPx: Int,
    frameHeightPx: Int
): ArMarkerProjectionResult {
    if (state == null || state.waypoints.isEmpty()) {
        return ArMarkerProjectionResult(
            visibleMarkers = emptyList(),
            hasLeftMarkers = false,
            hasRightMarkers = false
        )
    }

    val width = max(frameWidthPx, 1)
    val height = max(frameHeightPx, 1)
    val hFov = (68f / state.zoomRatio.coerceAtLeast(1f)).coerceIn(12f, 80f)
    val halfHFovRad = Math.toRadians((hFov / 2f).toDouble())
    val eyeLevelBandYPx = height * 0.4f
    val laneOffsetPx = (height * 0.055f).coerceAtLeast(28f)
    val minLaneSpacingPx = (width * 0.22f).coerceAtLeast(170f)
    val laneCount = 3
    var hasLeftMarkers = false
    var hasRightMarkers = false

    val candidateMarkers = state.waypoints.mapNotNull { waypoint ->
        val distanceResult = FloatArray(3)
        Location.distanceBetween(
            state.observerLatitude,
            state.observerLongitude,
            waypoint.lat,
            waypoint.lon,
            distanceResult
        )

        val bearing = normalizeDegrees(distanceResult[1])
        val horizontalDelta = smallestAngleDeltaDegrees(state.orientation.azimuthDeg, bearing)
        if (abs(horizontalDelta) > hFov / 2f) {
            if (horizontalDelta < 0f) {
                hasLeftMarkers = true
            } else {
                hasRightMarkers = true
            }
            return@mapNotNull null
        }

        val xNorm = (
            tan(Math.toRadians(horizontalDelta.toDouble())) /
                tan(halfHFovRad)
            ).toFloat()

        if (!xNorm.isFinite()) {
            return@mapNotNull null
        }

        if (abs(xNorm) > 1f) {
            if (xNorm < 0f) {
                hasLeftMarkers = true
            } else {
                hasRightMarkers = true
            }
            return@mapNotNull null
        }

        ProjectedArMarker(
            waypointId = waypoint.id,
            label = waypoint.label,
            horizontalDistanceMeters = distanceResult[0],
            measurementSystem = state.measurementSystem,
            xPx = ((xNorm + 1f) * 0.5f * width).toFloat(),
            yPx = eyeLevelBandYPx
        )
    }

    val laneMarkers = Array(laneCount) { mutableListOf<ProjectedArMarker>() }
    val visibleMarkers = candidateMarkers
        .sortedBy { it.horizontalDistanceMeters }
        .mapNotNull { candidate ->
            val laneIndex = (0 until laneCount).firstOrNull { lane ->
                laneMarkers[lane].none { placed ->
                    abs(placed.xPx - candidate.xPx) < minLaneSpacingPx
                }
            } ?: return@mapNotNull null

            candidate.copy(
                yPx = eyeLevelBandYPx - (laneIndex * laneOffsetPx)
            ).also { placed ->
                laneMarkers[laneIndex].add(placed)
            }
        }
        .sortedByDescending { it.horizontalDistanceMeters }

    return ArMarkerProjectionResult(
        visibleMarkers = visibleMarkers,
        hasLeftMarkers = hasLeftMarkers,
        hasRightMarkers = hasRightMarkers
    )
}

fun findTappedArMarker(
    projectionResult: ArMarkerProjectionResult,
    frameWidthPx: Int,
    frameHeightPx: Int,
    density: Float,
    tapXPx: Float,
    tapYPx: Float,
    textScaleMultiplier: Float = 1f,
    horizontalMarginPx: Float = density * 12f,
    topMarginPx: Float = density * 12f,
    bottomMarginPx: Float = density * 12f
): ProjectedArMarker? {
    if (projectionResult.visibleMarkers.isEmpty()) return null
    val frameWidth = max(frameWidthPx, 1)
    val style = createMarkerOverlayStyle(
        frameWidth = frameWidth,
        density = density,
        textScaleMultiplier = textScaleMultiplier
    )
    val layouts = layoutProjectedArMarkers(
        projectedMarkers = projectionResult.visibleMarkers,
        frameWidth = frameWidth,
        frameHeight = max(frameHeightPx, 1),
        style = style,
        horizontalMarginPx = horizontalMarginPx,
        topMarginPx = topMarginPx,
        bottomMarginPx = bottomMarginPx
    )
    return layouts.lastOrNull { it.rect.contains(tapXPx, tapYPx) }?.marker
}

fun drawProjectedArMarkers(
    canvas: Canvas,
    projectionResult: ArMarkerProjectionResult,
    frameWidthPx: Int,
    frameHeightPx: Int,
    density: Float,
    textScaleMultiplier: Float = 1f,
    horizontalMarginPx: Float = density * 12f,
    topMarginPx: Float = density * 12f,
    bottomMarginPx: Float = density * 12f
) {
    val frameWidth = max(frameWidthPx, 1)
    val frameHeight = max(frameHeightPx, 1)
    val projectedMarkers = projectionResult.visibleMarkers
    if (
        projectedMarkers.isEmpty() &&
        !projectionResult.hasLeftMarkers &&
        !projectionResult.hasRightMarkers
    ) return

    val style = createMarkerOverlayStyle(
        frameWidth = frameWidth,
        density = density,
        textScaleMultiplier = textScaleMultiplier
    )
    val layouts = layoutProjectedArMarkers(
        projectedMarkers = projectedMarkers,
        frameWidth = frameWidth,
        frameHeight = frameHeight,
        style = style,
        horizontalMarginPx = horizontalMarginPx,
        topMarginPx = topMarginPx,
        bottomMarginPx = bottomMarginPx
    )

    layouts.forEach { markerLayout ->
        canvas.drawRoundRect(
            markerLayout.rect,
            style.cornerRadius,
            style.cornerRadius,
            style.backgroundPaint
        )
        canvas.drawText(
            markerLayout.titleText,
            markerLayout.textLeft,
            markerLayout.titleBaseline,
            style.textPaint
        )
        canvas.drawText(
            markerLayout.subtitleText,
            markerLayout.textLeft,
            markerLayout.subtitleBaseline,
            style.subTextPaint
        )
    }

    val indicatorTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#E87722")
        textSize = (style.textPaint.textSize * 1.05f).coerceAtLeast(16f * density)
        textAlign = Paint.Align.CENTER
    }
    val indicatorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.argb(214, 0, 0, 0)
        this.style = Paint.Style.FILL
    }
    val indicatorWidth = 28f * density
    val indicatorHeight = 34f * density
    val indicatorCenterY = (frameHeight * 0.42f).coerceIn(
        topMarginPx + indicatorHeight / 2f,
        frameHeight - bottomMarginPx - indicatorHeight / 2f
    )
    val indicatorRadius = 12f * density

    if (projectionResult.hasLeftMarkers) {
        val leftRect = RectF(
            horizontalMarginPx,
            indicatorCenterY - indicatorHeight / 2f,
            horizontalMarginPx + indicatorWidth,
            indicatorCenterY + indicatorHeight / 2f
        )
        canvas.drawRoundRect(leftRect, indicatorRadius, indicatorRadius, indicatorPaint)
        val baseline = indicatorCenterY - ((indicatorTextPaint.descent() + indicatorTextPaint.ascent()) / 2f)
        canvas.drawText("<", leftRect.centerX(), baseline, indicatorTextPaint)
    }

    if (projectionResult.hasRightMarkers) {
        val rightRect = RectF(
            frameWidth - horizontalMarginPx - indicatorWidth,
            indicatorCenterY - indicatorHeight / 2f,
            frameWidth - horizontalMarginPx,
            indicatorCenterY + indicatorHeight / 2f
        )
        canvas.drawRoundRect(rightRect, indicatorRadius, indicatorRadius, indicatorPaint)
        val baseline = indicatorCenterY - ((indicatorTextPaint.descent() + indicatorTextPaint.ascent()) / 2f)
        canvas.drawText(">", rightRect.centerX(), baseline, indicatorTextPaint)
    }
}

private data class MarkerOverlayStyle(
    val textPaint: TextPaint,
    val subTextPaint: TextPaint,
    val backgroundPaint: Paint,
    val horizontalPadding: Float,
    val verticalPadding: Float,
    val lineGap: Float,
    val extraWidth: Float,
    val overflowSafetyPadding: Float,
    val cornerRadius: Float,
    val titleFontMetrics: Paint.FontMetrics,
    val subtitleFontMetrics: Paint.FontMetrics,
    val titleHeight: Float,
    val subtitleHeight: Float
)

private data class LaidOutProjectedMarker(
    val marker: ProjectedArMarker,
    val rect: RectF,
    val titleText: String,
    val subtitleText: String,
    val textLeft: Float,
    val titleBaseline: Float,
    val subtitleBaseline: Float
)

private fun createMarkerOverlayStyle(
    frameWidth: Int,
    density: Float,
    textScaleMultiplier: Float
): MarkerOverlayStyle {
    val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#E87722")
        textSize = (frameWidth * 0.0195f * textScaleMultiplier).coerceIn(
            13f * density,
            28f * density
        )
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val subTextPaint = TextPaint(textPaint).apply {
        textSize = (textPaint.textSize * 0.9f).coerceAtLeast(12f * density)
    }
    val backgroundPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.argb(214, 0, 0, 0)
        this.style = Paint.Style.FILL
    }
    val horizontalPadding = (textPaint.textSize * 0.92f).coerceAtLeast(12f * density)
    val verticalPadding = (textPaint.textSize * 0.52f).coerceAtLeast(7f * density)
    val lineGap = 0f
    val extraWidth = (textPaint.textSize * 1.2f).coerceAtLeast(16f * density)
    val overflowSafetyPadding = 1f * density
    val cornerRadius = (textPaint.textSize * 0.8f).coerceIn(11f * density, 20f * density)
    val titleFontMetrics = textPaint.fontMetrics
    val subtitleFontMetrics = subTextPaint.fontMetrics
    val titleHeight = titleFontMetrics.descent - titleFontMetrics.ascent
    val subtitleHeight = subtitleFontMetrics.descent - subtitleFontMetrics.ascent
    return MarkerOverlayStyle(
        textPaint = textPaint,
        subTextPaint = subTextPaint,
        backgroundPaint = backgroundPaint,
        horizontalPadding = horizontalPadding,
        verticalPadding = verticalPadding,
        lineGap = lineGap,
        extraWidth = extraWidth,
        overflowSafetyPadding = overflowSafetyPadding,
        cornerRadius = cornerRadius,
        titleFontMetrics = titleFontMetrics,
        subtitleFontMetrics = subtitleFontMetrics,
        titleHeight = titleHeight,
        subtitleHeight = subtitleHeight
    )
}

private fun layoutProjectedArMarkers(
    projectedMarkers: List<ProjectedArMarker>,
    frameWidth: Int,
    frameHeight: Int,
    style: MarkerOverlayStyle,
    horizontalMarginPx: Float,
    topMarginPx: Float,
    bottomMarginPx: Float
): List<LaidOutProjectedMarker> {
    return projectedMarkers.map { marker ->
        val titleText = buildMarkerTitle(marker)
        val subtitleText = buildMarkerSubtitle(marker)
        val textWidth = max(
            style.textPaint.measureText(titleText),
            style.subTextPaint.measureText(subtitleText)
        )
        val rectWidth = textWidth + style.horizontalPadding * 2f + style.extraWidth
        val rectHeight = style.titleHeight +
            style.subtitleHeight +
            style.lineGap +
            style.verticalPadding * 2f +
            style.overflowSafetyPadding
        val maxLeft = (frameWidth - rectWidth - horizontalMarginPx).coerceAtLeast(horizontalMarginPx)
        val maxTop = (frameHeight - rectHeight - bottomMarginPx).coerceAtLeast(topMarginPx)
        val left = (marker.xPx - rectWidth / 2f).coerceIn(horizontalMarginPx, maxLeft)
        val top = (marker.yPx - rectHeight / 2f).coerceIn(topMarginPx, maxTop)
        val rect = RectF(left, top, left + rectWidth, top + rectHeight)
        val titleBaseline = top + style.verticalPadding - style.titleFontMetrics.ascent
        val firstLineBottom = titleBaseline + style.titleFontMetrics.descent
        val subtitleBaseline = firstLineBottom + style.lineGap - style.subtitleFontMetrics.ascent
        LaidOutProjectedMarker(
            marker = marker,
            rect = rect,
            titleText = titleText,
            subtitleText = subtitleText,
            textLeft = left + style.horizontalPadding,
            titleBaseline = titleBaseline,
            subtitleBaseline = subtitleBaseline
        )
    }
}

private fun buildMarkerTitle(marker: ProjectedArMarker): String {
    val trimmedLabel = marker.label.trim().ifBlank { "Waypoint" }
    return if (trimmedLabel.length <= 22) {
        trimmedLabel
    } else {
        "${trimmedLabel.take(21).trimEnd()}…"
    }
}

private fun buildMarkerSubtitle(marker: ProjectedArMarker): String {
    return "Dist: ${formatDistanceLabel(marker.horizontalDistanceMeters, marker.measurementSystem)}"
}

private fun formatDistanceLabel(distanceMeters: Float, measurementSystem: MeasurementSystem): String {
    return when (measurementSystem) {
        MeasurementSystem.METRIC -> "${String.format(Locale.US, "%.0f", distanceMeters)}m"
        MeasurementSystem.IMPERIAL -> "${String.format(Locale.US, "%.0f", distanceMeters * 3.28084f)}ft"
    }
}

private fun normalizeDegrees(value: Float): Float {
    return ((value % 360f) + 360f) % 360f
}

private fun smallestAngleDeltaDegrees(fromDeg: Float, toDeg: Float): Float {
    return ((toDeg - fromDeg + 540f) % 360f) - 180f
}
