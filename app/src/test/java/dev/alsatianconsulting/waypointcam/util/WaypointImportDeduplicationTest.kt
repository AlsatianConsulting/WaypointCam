package dev.alsatianconsulting.waypointcam.util

import dev.alsatianconsulting.waypointcam.data.Waypoint
import org.junit.Assert.assertEquals
import org.junit.Test

class WaypointImportDeduplicationTest {

    @Test
    fun filterDuplicateImportedWaypoints_skipsExistingAndRepeatedItems() {
        val existing = listOf(
            waypoint(label = "Waypoint 1", lat = 38.889017549184104, lon = -77.0350253484072)
        )
        val imported = listOf(
            waypoint(label = "Waypoint 1", lat = 38.889017549184104, lon = -77.0350253484072),
            waypoint(label = "Waypoint 2", lat = 38.889248, lon = -77.0347897),
            waypoint(label = "Waypoint 2", lat = 38.889248, lon = -77.0347897)
        )

        val result = filterDuplicateImportedWaypoints(imported, existing)

        assertEquals(1, result.accepted.size)
        assertEquals("Waypoint 2", result.accepted.single().label)
        assertEquals(2, result.duplicateCount)
    }

    @Test
    fun filterDuplicateImportedWaypoints_normalizesLabelWhitespaceAndCoordinatePrecision() {
        val existing = listOf(
            waypoint(label = "Waypoint 1", lat = 38.88901754, lon = -77.03502534)
        )
        val imported = listOf(
            waypoint(label = "  waypoint   1  ", lat = 38.889017549184104, lon = -77.0350253484072)
        )

        val result = filterDuplicateImportedWaypoints(imported, existing)

        assertEquals(0, result.accepted.size)
        assertEquals(1, result.duplicateCount)
    }

    private fun waypoint(label: String, lat: Double, lon: Double): Waypoint {
        return Waypoint(
            id = "$label-$lat-$lon",
            label = label,
            lat = lat,
            lon = lon
        )
    }
}
