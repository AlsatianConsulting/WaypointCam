package dev.alsatianconsulting.waypointcam.util

import dev.alsatianconsulting.waypointcam.data.CoordinateFormat
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

object CoordinateFormatter {

    fun format(format: CoordinateFormat, lat: Double, lon: Double): String {
        return when (format) {
            CoordinateFormat.LAT_LON -> "${"%.6f".format(lat)}, ${"%.6f".format(lon)}"
            CoordinateFormat.UTM -> {
                val utm = latLonToUtm(lat, lon)
                "${utm.zone}${utm.hemisphere} ${"%.1f".format(utm.easting)}E ${"%.1f".format(utm.northing)}N"
            }
            CoordinateFormat.MGRS -> latLonToMgrs(lat, lon)
        }
    }

    fun parse(
        format: CoordinateFormat,
        input: String
    ): Pair<Double, Double>? {
        return when (format) {
            CoordinateFormat.LAT_LON -> parseLatLon(input)
            CoordinateFormat.UTM -> parseUtm(input)
            CoordinateFormat.MGRS -> parseMgrs(input)
        }
    }

    data class UtmCoordinate(
        val zone: Int,
        val hemisphere: Char,
        val easting: Double,
        val northing: Double
    )

    fun latLonToUtm(lat: Double, lon: Double): UtmCoordinate {
        val a = 6378137.0
        val eccSquared = 0.00669438
        val k0 = 0.9996

        val zoneNumber = floor((lon + 180.0) / 6.0).toInt() + 1
        val longOrigin = (zoneNumber - 1) * 6 - 180 + 3

        val latRad = Math.toRadians(lat)
        val lonRad = Math.toRadians(lon)
        val longOriginRad = Math.toRadians(longOrigin.toDouble())

        val eccPrimeSquared = eccSquared / (1 - eccSquared)

        val n = a / sqrt(1 - eccSquared * sin(latRad) * sin(latRad))
        val t = tan(latRad) * tan(latRad)
        val c = eccPrimeSquared * cos(latRad) * cos(latRad)
        val aTerm = cos(latRad) * (lonRad - longOriginRad)

        val m = a * (
            (1
                - eccSquared / 4
                - 3 * eccSquared * eccSquared / 64
                - 5 * eccSquared * eccSquared * eccSquared / 256) * latRad
                - (3 * eccSquared / 8
                + 3 * eccSquared * eccSquared / 32
                + 45 * eccSquared * eccSquared * eccSquared / 1024) * sin(2 * latRad)
                + (15 * eccSquared * eccSquared / 256
                + 45 * eccSquared * eccSquared * eccSquared / 1024) * sin(4 * latRad)
                - (35 * eccSquared * eccSquared * eccSquared / 3072) * sin(6 * latRad)
            )

        val utmEasting = k0 * n * (
            aTerm
                + (1 - t + c) * aTerm * aTerm * aTerm / 6
                + (5 - 18 * t + t * t + 72 * c - 58 * eccPrimeSquared) *
                aTerm * aTerm * aTerm * aTerm * aTerm / 120
            ) + 500000.0

        var utmNorthing = k0 * (
            m + n * tan(latRad) * (
                aTerm * aTerm / 2
                    + (5 - t + 9 * c + 4 * c * c) * aTerm * aTerm * aTerm * aTerm / 24
                    + (61 - 58 * t + t * t + 600 * c - 330 * eccPrimeSquared) *
                    aTerm * aTerm * aTerm * aTerm * aTerm * aTerm / 720
                )
            )

        val hemisphere = if (lat >= 0) 'N' else 'S'
        if (lat < 0) {
            utmNorthing += 10000000.0
        }

        return UtmCoordinate(zoneNumber, hemisphere, utmEasting, utmNorthing)
    }

    fun latLonToMgrs(lat: Double, lon: Double): String {
        val utm = latLonToUtm(lat, lon)
        val latBand = latitudeBand(lat)

        val colSets = arrayOf("ABCDEFGH", "JKLMNPQR", "STUVWXYZ")
        val rowSet = "ABCDEFGHJKLMNPQRSTUV"

        val colSet = colSets[(utm.zone - 1) % 3]
        val colIndex = ((utm.easting / 100000.0).toInt() - 1).coerceIn(0, 7)
        val colLetter = colSet[colIndex]

        val rowOffset = if (utm.zone % 2 == 0) 5 else 0
        val rowIndex = ((utm.northing / 100000.0).toInt() + rowOffset) % 20
        val rowLetter = rowSet[rowIndex]

        val eastingRemainder = (utm.easting % 100000.0).toInt().coerceAtLeast(0)
        val northingRemainder = (utm.northing % 100000.0).toInt().coerceAtLeast(0)

        val easting = eastingRemainder.toString().padStart(5, '0')
        val northing = northingRemainder.toString().padStart(5, '0')

        return "${utm.zone}${latBand}${colLetter}${rowLetter} $easting $northing"
    }

    private fun parseLatLon(input: String): Pair<Double, Double>? {
        val cleaned = input.replace(";", ",")
        val parts = cleaned.split(',').map { it.trim() }.filter { it.isNotBlank() }
        if (parts.size >= 2) {
            val lat = parts[0].toDoubleOrNull() ?: return null
            val lon = parts[1].toDoubleOrNull() ?: return null
            if (lat in -90.0..90.0 && lon in -180.0..180.0) {
                return lat to lon
            }
            return null
        }

        val whitespaceTokens = input.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (whitespaceTokens.size >= 2) {
            val lat = whitespaceTokens[0].toDoubleOrNull() ?: return null
            val lon = whitespaceTokens[1].toDoubleOrNull() ?: return null
            if (lat in -90.0..90.0 && lon in -180.0..180.0) {
                return lat to lon
            }
        }
        return null
    }

    private fun parseUtm(input: String): Pair<Double, Double>? {
        val tokens = input.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (tokens.size < 3) return null

        val zoneAndBand = Regex("^(\\d{1,2})([A-Za-z])?$").matchEntire(tokens[0]) ?: return null
        val zone = zoneAndBand.groupValues[1].toIntOrNull() ?: return null
        if (zone !in 1..60) return null

        val parsed = if (zoneAndBand.groupValues[2].isNotBlank()) {
            if (tokens.size < 3) return null
            Triple(
                zoneAndBand.groupValues[2].first(),
                tokens[1].toDoubleOrNull(),
                tokens[2].toDoubleOrNull()
            )
        } else {
            if (tokens.size < 4) return null
            Triple(
                tokens[1].firstOrNull() ?: return null,
                tokens[2].toDoubleOrNull(),
                tokens[3].toDoubleOrNull()
            )
        }

        val hemisphere = utmHemisphere(parsed.first) ?: return null
        val easting = parsed.second ?: return null
        val northing = parsed.third ?: return null

        if (easting !in 100_000.0..900_000.0) return null
        if (northing !in 0.0..10_000_000.0) return null

        return utmToLatLon(zone, hemisphere, easting, northing)
    }

    private fun parseMgrs(input: String): Pair<Double, Double>? {
        val normalized = input.uppercase()
            .replace(Regex("\\s+"), "")
            .replace("-", "")
        val match = Regex("^([0-9]{1,2})([C-HJ-NP-X])([A-HJ-NP-Z])([A-HJ-NP-V])([0-9]{0,10})$")
            .matchEntire(normalized)
            ?: return null

        val zone = match.groupValues[1].toIntOrNull() ?: return null
        if (zone !in 1..60) return null

        val latBand = match.groupValues[2].first()
        val colLetter = match.groupValues[3].first()
        val rowLetter = match.groupValues[4].first()
        val digits = match.groupValues[5]
        if (digits.length % 2 != 0) return null

        val precision = digits.length / 2
        val eastingRemainder = if (precision == 0) 0.0 else {
            digits.substring(0, precision).toDouble() * 10.0.pow((5 - precision).toDouble())
        }
        val northingRemainder = if (precision == 0) 0.0 else {
            digits.substring(precision).toDouble() * 10.0.pow((5 - precision).toDouble())
        }

        val colSets = arrayOf("ABCDEFGH", "JKLMNPQR", "STUVWXYZ")
        val rowSet = "ABCDEFGHJKLMNPQRSTUV"

        val colSet = colSets[(zone - 1) % 3]
        val colIndex = colSet.indexOf(colLetter)
        if (colIndex < 0) return null

        val rowIndex = rowSet.indexOf(rowLetter)
        if (rowIndex < 0) return null

        val easting = (colIndex + 1) * 100_000.0 + eastingRemainder
        val rowOffset = if (zone % 2 == 0) 5 else 0
        val rowBase = ((rowIndex - rowOffset + 20) % 20) * 100_000.0
        val hemisphere = if (latBand >= 'N') 'N' else 'S'

        val bandMinLat = latitudeBandMin(latBand) ?: return null
        val zoneCentralLon = (zone - 1) * 6 - 180 + 3.0
        val minNorthing = latLonToUtm((bandMinLat + 0.0001).coerceIn(-79.9999, 83.9999), zoneCentralLon).northing

        var northing = rowBase + northingRemainder
        while (northing < minNorthing) {
            northing += 2_000_000.0
        }

        repeat(5) {
            val latLon = utmToLatLon(zone, hemisphere, easting, northing)
            if (latLon != null) {
                val (latMin, latMax) = latitudeBandBounds(latBand) ?: return@repeat
                if (latLon.first in latMin..latMax) {
                    return latLon
                }
            }
            northing += 2_000_000.0
        }

        return null
    }

    private fun utmToLatLon(
        zone: Int,
        hemisphere: Char,
        easting: Double,
        northing: Double
    ): Pair<Double, Double>? {
        if (zone !in 1..60) return null

        val a = 6378137.0
        val eccSquared = 0.00669438
        val k0 = 0.9996

        val x = easting - 500000.0
        val y = if (hemisphere == 'S') northing - 10000000.0 else northing

        val longOrigin = (zone - 1) * 6 - 180 + 3.0

        val eccPrimeSquared = eccSquared / (1 - eccSquared)
        val e1 = (1 - sqrt(1 - eccSquared)) / (1 + sqrt(1 - eccSquared))

        val m = y / k0
        val mu = m / (
            a * (1 - eccSquared / 4 - 3 * eccSquared * eccSquared / 64 - 5 * eccSquared * eccSquared * eccSquared / 256)
            )

        val phi1Rad = mu +
            (3 * e1 / 2 - 27 * e1 * e1 * e1 / 32) * sin(2 * mu) +
            (21 * e1 * e1 / 16 - 55 * e1.pow(4.0) / 32) * sin(4 * mu) +
            (151 * e1.pow(3.0) / 96) * sin(6 * mu) +
            (1097 * e1.pow(4.0) / 512) * sin(8 * mu)

        val n1 = a / sqrt(1 - eccSquared * sin(phi1Rad) * sin(phi1Rad))
        val t1 = tan(phi1Rad) * tan(phi1Rad)
        val c1 = eccPrimeSquared * cos(phi1Rad) * cos(phi1Rad)
        val r1 = a * (1 - eccSquared) / (1 - eccSquared * sin(phi1Rad) * sin(phi1Rad)).pow(1.5)
        val d = x / (n1 * k0)

        var lat = phi1Rad - (
            n1 * tan(phi1Rad) / r1
            ) * (
            d * d / 2 -
                (5 + 3 * t1 + 10 * c1 - 4 * c1 * c1 - 9 * eccPrimeSquared) * d.pow(4.0) / 24 +
                (61 + 90 * t1 + 298 * c1 + 45 * t1 * t1 - 252 * eccPrimeSquared - 3 * c1 * c1) * d.pow(6.0) / 720
            )
        lat = Math.toDegrees(lat)

        var lon = (
            d -
                (1 + 2 * t1 + c1) * d.pow(3.0) / 6 +
                (5 - 2 * c1 + 28 * t1 - 3 * c1 * c1 + 8 * eccPrimeSquared + 24 * t1 * t1) * d.pow(5.0) / 120
            ) / cos(phi1Rad)
        lon = longOrigin + Math.toDegrees(lon)

        if (!lat.isFinite() || !lon.isFinite()) return null
        if (lat !in -90.0..90.0 || lon !in -180.0..180.0) return null
        return lat to lon
    }

    private fun latitudeBand(lat: Double): Char {
        if (lat >= 84) return 'X'
        if (lat <= -80) return 'C'
        val bands = "CDEFGHJKLMNPQRSTUVWX"
        val idx = floor((lat + 80.0) / 8.0).toInt().coerceIn(0, bands.lastIndex)
        return bands[idx]
    }

    private fun latitudeBandMin(latBand: Char): Double? {
        val bounds = latitudeBandBounds(latBand) ?: return null
        return bounds.first
    }

    private fun latitudeBandBounds(latBand: Char): Pair<Double, Double>? {
        val bands = "CDEFGHJKLMNPQRSTUVWX"
        val idx = bands.indexOf(latBand)
        if (idx < 0) return null
        val min = -80.0 + idx * 8.0
        val max = if (latBand == 'X') 84.0 else min + 8.0
        return min to max
    }

    private fun utmHemisphere(value: Char): Char? {
        val c = value.uppercaseChar()
        return when {
            c == 'N' || c == 'S' -> c
            c in 'C'..'M' -> 'S'
            c in 'N'..'X' -> 'N'
            else -> null
        }
    }
}
