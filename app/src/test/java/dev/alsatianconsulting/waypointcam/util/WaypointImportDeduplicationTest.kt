package dev.alsatianconsulting.waypointcam.util

import dev.alsatianconsulting.waypointcam.data.Waypoint
import org.junit.Assert.assertEquals
import org.junit.Test

class WaypointImportDeduplicationTest {

    @Test
    fun filterDuplicateImportedWaypoints_skipsExistingAndRepeatedItems() {
        val existing = listOf(
            waypoint(label = "Waypoint 1", lat = 35.145017549184104, lon = -79.4740253484072)
        )
        val imported = listOf(
            waypoint(label = "Waypoint 1", lat = 35.145017549184104, lon = -79.4740253484072),
            waypoint(label = "Waypoint 2", lat = 35.145248, lon = -79.4737897),
            waypoint(label = "Waypoint 2", lat = 35.145248, lon = -79.4737897)
        )

        val result = filterDuplicateImportedWaypoints(imported, existing)

        assertEquals(1, result.accepted.size)
        assertEquals("Waypoint 2", result.accepted.single().label)
        assertEquals(2, result.duplicateCount)
    }

    @Test
    fun filterDuplicateImportedWaypoints_normalizesLabelWhitespaceAndCoordinatePrecision() {
        val existing = listOf(
            waypoint(label = "Waypoint 1", lat = 35.14501754, lon = -79.47402534)
        )
        val imported = listOf(
            waypoint(label = "  waypoint   1  ", lat = 35.145017549184104, lon = -79.4740253484072)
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
