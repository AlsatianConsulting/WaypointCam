package dev.alsatianconsulting.waypointcam.util

import dev.alsatianconsulting.waypointcam.data.Waypoint
import java.util.Locale

data class WaypointImportDeduplicationResult(
    val accepted: List<Waypoint>,
    val duplicateCount: Int
)

fun filterDuplicateImportedWaypoints(
    imported: List<Waypoint>,
    existing: List<Waypoint>
): WaypointImportDeduplicationResult {
    if (imported.isEmpty()) {
        return WaypointImportDeduplicationResult(
            accepted = emptyList(),
            duplicateCount = 0
        )
    }

    val seenKeys = existing
        .mapTo(mutableSetOf(), ::waypointImportKey)
    val accepted = mutableListOf<Waypoint>()
    var duplicateCount = 0

    imported.forEach { waypoint ->
        val key = waypointImportKey(waypoint)
        if (seenKeys.add(key)) {
            accepted += waypoint
        } else {
            duplicateCount += 1
        }
    }

    return WaypointImportDeduplicationResult(
        accepted = accepted,
        duplicateCount = duplicateCount
    )
}

private fun waypointImportKey(waypoint: Waypoint): String {
    return buildString {
        append(normalizeWaypointLabel(waypoint.label))
        append('|')
        append(quantizeCoordinate(waypoint.lat))
        append('|')
        append(quantizeCoordinate(waypoint.lon))
    }
}

private fun normalizeWaypointLabel(label: String): String {
    return label
        .trim()
        .lowercase(Locale.US)
        .replace(Regex("\\s+"), " ")
}

private fun quantizeCoordinate(value: Double): String {
    return String.format(Locale.US, "%.6f", value)
}
