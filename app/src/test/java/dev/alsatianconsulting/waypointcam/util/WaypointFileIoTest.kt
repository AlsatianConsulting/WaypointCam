package dev.alsatianconsulting.waypointcam.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WaypointFileIoTest {

    @Test
    fun parseCsvText_importsWaypointRowsFromExportFormat() {
        val csv = """
            type,name,filename,lat,lon,heading_deg,source,created_at
            waypoint,Waypoint 1,,38.889017549184104,-77.0350253484072,,manual,1772387402356
            photo,Photo 1,WP_20260227_155421_789.jpg,38.889248,-77.0347897,226.34259033203125,photo,1772225663187
            video,Video 1,WP_20260301_124949_875.mp4,38.889206,-77.0347621,219.36572265625,video,1772387391418
        """.trimIndent()

        val result = WaypointFileIo.parseCsvText(csv)

        assertEquals("CSV", result.formatLabel)
        assertEquals(1, result.waypoints.size)
        assertEquals(2, result.ignoredCount)
        assertEquals("Waypoint 1", result.waypoints.single().label)
        assertEquals(38.889017549184104, result.waypoints.single().lat, 0.0)
        assertEquals(-77.0350253484072, result.waypoints.single().lon, 0.0)
    }

    @Test
    fun parseCsvText_supportsLegacyCoordinateLayouts() {
        val csv = """
            38.889017549184104,-77.0350253484072,Alpha
            Bravo,38.889248,-77.0347897
        """.trimIndent()

        val result = WaypointFileIo.parseCsvText(csv)

        assertEquals(2, result.waypoints.size)
        assertEquals(0, result.ignoredCount)
        assertEquals(listOf("Alpha", "Bravo"), result.waypoints.map { it.label })
    }

    @Test
    fun parseKmlText_importsOnlyWaypointsFromExportedFolders() {
        val kml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <kml xmlns="http://www.opengis.net/kml/2.2">
            <Document>
            <Folder>
            <name>Waypoints</name>
            <Placemark>
            <name>Waypoint 1</name>
            <styleUrl>#waypointStyle</styleUrl>
            <Point><coordinates>-77.0350253484072,38.889017549184104,0</coordinates></Point>
            </Placemark>
            </Folder>
            <Folder>
            <name>Photos</name>
            <Placemark>
            <name>WP_20260227_155421_789.jpg</name>
            <styleUrl>#photoStyle</styleUrl>
            <MultiGeometry>
            <Point><coordinates>-77.0347897,38.889248,0</coordinates></Point>
            <Polygon>
            <outerBoundaryIs>
            <LinearRing>
            <coordinates>-77.0347897,38.889248,0 -77.03496155747856,38.88886897210499,0 -77.0347897,38.889248,0</coordinates>
            </LinearRing>
            </outerBoundaryIs>
            </Polygon>
            </MultiGeometry>
            </Placemark>
            </Folder>
            <Folder>
            <name>Videos</name>
            <Placemark>
            <name>WP_20260301_124949_875.mp4</name>
            <styleUrl>#videoStyle</styleUrl>
            <Point><coordinates>-77.0347621,38.889206,0</coordinates></Point>
            </Placemark>
            </Folder>
            </Document>
            </kml>
        """.trimIndent()

        val result = WaypointFileIo.parseKmlText(kml)

        assertEquals("KML", result.formatLabel)
        assertEquals(1, result.waypoints.size)
        assertEquals(2, result.ignoredCount)
        assertEquals("Waypoint 1", result.waypoints.single().label)
        assertTrue(result.errorMessage == null)
    }

    @Test
    fun parseKmlText_rejectsDoctypePayload() {
        val kml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <!DOCTYPE kml [<!ENTITY xxe SYSTEM "file:///etc/passwd">]>
            <kml xmlns="http://www.opengis.net/kml/2.2">
            <Document>
            <Placemark>
            <name>&xxe;</name>
            <Point><coordinates>-77.0350253484072,38.889017549184104,0</coordinates></Point>
            </Placemark>
            </Document>
            </kml>
        """.trimIndent()

        val result = WaypointFileIo.parseKmlText(kml)

        assertEquals(0, result.waypoints.size)
        assertEquals("KML", result.formatLabel)
        assertEquals("Unable to parse KML", result.errorMessage)
    }

    @Test
    fun parseKmlText_parsesValidKmlWithoutDoctype() {
        val kml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <kml xmlns="http://www.opengis.net/kml/2.2">
            <Document>
            <Placemark>
            <name>Alpha</name>
            <Point><coordinates>-77.0350253484072,38.889017549184104,0</coordinates></Point>
            </Placemark>
            </Document>
            </kml>
        """.trimIndent()

        val result = WaypointFileIo.parseKmlText(kml)

        assertEquals(1, result.waypoints.size)
        assertEquals("Alpha", result.waypoints.single().label)
        assertNull(result.errorMessage)
    }
}
