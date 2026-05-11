package dev.alsatianconsulting.waypointcam.util

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.ContextCompat
import dev.alsatianconsulting.waypointcam.data.MediaPointType
import dev.alsatianconsulting.waypointcam.data.PhotoPoint
import dev.alsatianconsulting.waypointcam.data.Waypoint
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import org.w3c.dom.Element
import org.w3c.dom.Node
import java.io.BufferedReader
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.InputStreamReader
import java.io.StringReader
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import java.util.ArrayDeque
import java.util.zip.ZipInputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.xml.parsers.DocumentBuilderFactory
import javax.xml.XMLConstants
import kotlin.math.cos
import org.xml.sax.InputSource

object WaypointFileIo {

    // Maximum bytes accepted from a single KML/KMZ entry to guard against zip bombs and OOM.
    private const val MAX_KML_IMPORT_BYTES = 10 * 1024 * 1024L // 10 MB

    data class ImportResult(
        val waypoints: List<Waypoint>,
        val formatLabel: String,
        val ignoredCount: Int = 0,
        val errorMessage: String? = null
    )

    private data class KmlIconRefs(
        val waypointHref: String,
        val photoHref: String,
        val videoHref: String,
        val useTintedStockIcons: Boolean
    )

    private data class KmzAsset(
        val entryPath: String,
        val bytes: ByteArray
    )

    private data class PointExportRecord(
        val type: String,
        val name: String,
        val lat: Double,
        val lon: Double,
        val source: String,
        val createdAt: Long,
        val headingDeg: Double? = null,
        val filename: String? = null,
        val photoUri: Uri? = null,
        val attachmentPath: String? = null,
        val mediaType: MediaPointType? = null
    )

    fun importWaypoints(context: Context, uri: Uri): ImportResult {
        val extension = guessExtension(context.contentResolver, uri)
        return when (extension.lowercase(Locale.US)) {
            "csv" -> parseCsv(context, uri)
            "kml" -> parseKml(context, uri)
            "kmz" -> parseKmz(context, uri)
            "gpx" -> parseGpx(context, uri)
            else -> ImportResult(
                waypoints = emptyList(),
                formatLabel = "file",
                errorMessage = "Unsupported import file"
            )
        }
    }

    fun exportCsv(
        context: Context,
        uri: Uri,
        waypoints: List<Waypoint>,
        photoPoints: List<PhotoPoint>
    ) {
        val records = buildPointExportRecords(context, waypoints, photoPoints, emptyList())
        context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { writer ->
            writer.appendLine("type,name,filename,lat,lon,heading_deg,source,created_at")
            records.forEach { record ->
                writer.appendLine(
                    listOf(
                        escapeCsv(record.type),
                        escapeCsv(record.name),
                        escapeCsv(record.filename.orEmpty()),
                        record.lat.toString(),
                        record.lon.toString(),
                        record.headingDeg?.toString().orEmpty(),
                        escapeCsv(record.source),
                        record.createdAt.toString()
                    ).joinToString(",")
                )
            }
        }
    }

    fun exportKml(
        context: Context,
        uri: Uri,
        waypoints: List<Waypoint>,
        photoPoints: List<PhotoPoint>
    ) {
        val records = buildPointExportRecords(context, waypoints, photoPoints, emptyList())
        context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { writer ->
            writer.write(
                buildKmlDocument(
                    records = records,
                    includePhotoAttachments = false,
                    iconRefs = KmlIconRefs(
                        waypointHref = "http://maps.google.com/mapfiles/kml/shapes/flag.png",
                        photoHref = "http://maps.google.com/mapfiles/kml/shapes/camera.png",
                        videoHref = "http://maps.google.com/mapfiles/kml/shapes/movies.png",
                        useTintedStockIcons = true
                    )
                )
            )
        }
    }

    fun exportKmz(
        context: Context,
        uri: Uri,
        waypoints: List<Waypoint>,
        photoPoints: List<PhotoPoint>,
        attachPhotos: Boolean
    ) {
        val attachments = buildKmzAttachments(context.contentResolver, photoPoints, attachPhotos)
        val records = buildPointExportRecords(context, waypoints, photoPoints, attachments)
        val iconAssets = buildKmzIconAssets(context)
        context.contentResolver.openOutputStream(uri)?.use { outputStream ->
            ZipOutputStream(BufferedOutputStream(outputStream)).use { zipStream ->
                zipStream.putNextEntry(ZipEntry("doc.kml"))
                zipStream.write(
                    buildKmlDocument(
                        records = records,
                        includePhotoAttachments = attachPhotos,
                        iconRefs = KmlIconRefs(
                            waypointHref = "icons/waypoint.png",
                            photoHref = "icons/photo.png",
                            videoHref = "icons/video.png",
                            useTintedStockIcons = false
                        )
                    ).toByteArray()
                )
                zipStream.closeEntry()

                iconAssets.forEach { asset ->
                    zipStream.putNextEntry(ZipEntry(asset.entryPath))
                    zipStream.write(asset.bytes)
                    zipStream.closeEntry()
                }

                if (attachPhotos) {
                    attachments.forEach { attachment ->
                        val photoUri = attachment.photoUri ?: return@forEach
                        context.contentResolver.openInputStream(photoUri)?.use { input ->
                            zipStream.putNextEntry(ZipEntry(attachment.entryPath))
                            input.copyTo(zipStream)
                            zipStream.closeEntry()
                        }
                    }
                }
            }
        }
    }

    private fun parseCsv(context: Context, uri: Uri): ImportResult {
        val text = context.contentResolver.openInputStream(uri)?.use { input ->
            BufferedReader(InputStreamReader(input)).readText()
        } ?: return ImportResult(
            waypoints = emptyList(),
            formatLabel = "CSV",
            errorMessage = "Unable to read CSV"
        )
        return parseCsvText(text)
    }

    internal fun parseCsvText(text: String): ImportResult {
        val lines = text.lineSequence()
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .toList()
        if (lines.isEmpty()) {
            return ImportResult(emptyList(), "CSV", errorMessage = "CSV file is empty")
        }

        val header = parseCsvRow(lines.first())
        val normalizedHeader = header.map { normalizeCsvHeader(it) }
        val hasStructuredHeader = normalizedHeader.any { it in setOf("type", "name", "label", "lat", "latitude", "lon", "longitude", "lng") }

        val list = mutableListOf<Waypoint>()
        var ignoredCount = 0

        val rows = if (hasStructuredHeader) lines.drop(1) else lines
        rows.forEach { rawLine ->
            val columns = parseCsvRow(rawLine)
            if (columns.isEmpty()) return@forEach

            if (hasStructuredHeader) {
                val typeValue = csvValue(columns, normalizedHeader, "type").orEmpty()
                if (typeValue.isNotBlank() && !isImportableWaypointType(typeValue)) {
                    ignoredCount += 1
                    return@forEach
                }
            }

            val waypoint = if (hasStructuredHeader) {
                parseStructuredCsvWaypoint(columns, normalizedHeader, list.size + 1)
            } else {
                parseLegacyCsvWaypoint(columns, list.size + 1)
            }

            if (waypoint != null) {
                list += waypoint
            } else {
                ignoredCount += 1
            }
        }

        return ImportResult(
            waypoints = list,
            formatLabel = "CSV",
            ignoredCount = ignoredCount
        )
    }

    private fun parseKml(context: Context, uri: Uri): ImportResult {
        val text = context.contentResolver.openInputStream(uri)?.use { input ->
            BufferedReader(InputStreamReader(input)).readText()
        } ?: return ImportResult(
            waypoints = emptyList(),
            formatLabel = "KML",
            errorMessage = "Unable to read KML"
        )
        return parseKmlText(text)
    }

    private fun parseKmz(context: Context, uri: Uri): ImportResult {
        val kmlText = context.contentResolver.openInputStream(uri)?.use { input ->
            ZipInputStream(input).use { zipInput ->
                generateSequence { zipInput.nextEntry }
                    .firstOrNull { !it.isDirectory && it.name.lowercase(Locale.US).endsWith(".kml") }
                    ?.let {
                        // Cap reads to MAX_KML_IMPORT_BYTES to defend against zip-bomb payloads.
                        val limitedStream = zipInput.limitedTo(MAX_KML_IMPORT_BYTES)
                        BufferedReader(InputStreamReader(limitedStream)).readText()
                    }
            }
        } ?: return ImportResult(
            waypoints = emptyList(),
            formatLabel = "KMZ",
            errorMessage = "Unable to read KMZ"
        )

        if (kmlText.isBlank()) {
            return ImportResult(
                waypoints = emptyList(),
                formatLabel = "KMZ",
                errorMessage = "KMZ does not contain a KML document"
            )
        }

        val result = parseKmlText(kmlText)
        return result.copy(formatLabel = "KMZ")
    }

    internal fun parseKmlText(text: String): ImportResult {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
        }
        // Harden XML parsing against XXE while staying compatible with parser variants
        // that don't implement every optional SAX feature URI.
        val disallowDoctypeEnabled = runCatching {
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
        }.isSuccess
        runCatching {
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false)
        }
        runCatching {
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false)
        }
        runCatching {
            factory.setFeature("http://xml.apache.org/features/nonvalidating/load-external-dtd", false)
        }
        runCatching {
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true)
        }
        factory.isExpandEntityReferences = false

        if (!disallowDoctypeEnabled && text.contains("<!DOCTYPE", ignoreCase = true)) {
            return ImportResult(
                waypoints = emptyList(),
                formatLabel = "KML",
                errorMessage = "Unable to parse KML"
            )
        }
        val document = runCatching {
            factory.newDocumentBuilder().parse(InputSource(StringReader(text)))
        }.getOrElse {
            return ImportResult(
                waypoints = emptyList(),
                formatLabel = "KML",
                errorMessage = "Unable to parse KML"
            )
        }

        var ignoredCount = 0
        val list = mutableListOf<Waypoint>()

        data class TraversalNode(
            val element: Element,
            val folderPath: List<String>
        )

        val queue = ArrayDeque<TraversalNode>()
        document.documentElement?.let { root ->
            queue.add(TraversalNode(root, emptyList()))
        }

        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            val element = current.element
            when (nodeTagName(element)) {
                "Folder" -> {
                    val folderName = directChildText(element, "name").orEmpty()
                    val nextFolderPath = current.folderPath + folderName
                    elementChildElements(element).forEach { child ->
                        queue.add(TraversalNode(child, nextFolderPath))
                    }
                }

                "Placemark" -> {
                    val activeFolder = current.folderPath.lastOrNull().orEmpty()
                    val placemarkLabel = directChildText(element, "name").orEmpty()
                    val placemarkStyleUrl = directChildText(element, "styleUrl").orEmpty()
                    val pointElement = firstDescendantElement(element, "Point")
                    val pointCoordinates = pointElement?.let { directChildText(it, "coordinates") }.orEmpty()
                    val isExplicitNonWaypoint = activeFolder.equals("Photos", ignoreCase = true) ||
                        activeFolder.equals("Videos", ignoreCase = true) ||
                        placemarkStyleUrl.contains("photoStyle", ignoreCase = true) ||
                        placemarkStyleUrl.contains("videoStyle", ignoreCase = true)

                    if (!isExplicitNonWaypoint) {
                        val waypoint = waypointFromKmlPlacemark(
                            label = placemarkLabel,
                            coordinates = pointCoordinates,
                            defaultLabel = "KML ${list.size + 1}",
                            source = "kml"
                        )
                        if (waypoint != null) {
                            list += waypoint
                        } else {
                            ignoredCount += 1
                        }
                    } else {
                        ignoredCount += 1
                    }
                }

                else -> {
                    elementChildElements(element).forEach { child ->
                        queue.add(TraversalNode(child, current.folderPath))
                    }
                }
            }
        }

        return ImportResult(
            waypoints = list,
            formatLabel = "KML",
            ignoredCount = ignoredCount
        )
    }

    private fun parseGpx(context: Context, uri: Uri): ImportResult {
        val list = mutableListOf<Waypoint>()
        context.contentResolver.openInputStream(uri)?.use { input ->
            val parser = XmlPullParserFactory.newInstance().newPullParser()
            parser.setInput(input, null)

            var eventType = parser.eventType
            var insideWpt = false
            var lat: Double? = null
            var lon: Double? = null
            var label = ""
            var currentTag: String? = null
            var ignoredCount = 0

            while (eventType != XmlPullParser.END_DOCUMENT) {
                when (eventType) {
                    XmlPullParser.START_TAG -> {
                        currentTag = parser.name
                        if (parser.name.equals("wpt", ignoreCase = true)) {
                            insideWpt = true
                            label = ""
                            lat = parser.getAttributeValue(null, "lat")?.toDoubleOrNull()
                            lon = parser.getAttributeValue(null, "lon")?.toDoubleOrNull()
                        }
                    }

                    XmlPullParser.TEXT -> {
                        if (insideWpt && currentTag.equals("name", ignoreCase = true)) {
                            label = parser.text.orEmpty().trim()
                        }
                    }

                    XmlPullParser.END_TAG -> {
                        if (parser.name.equals("wpt", ignoreCase = true) && insideWpt) {
                            if (lat != null && lon != null && lat in -90.0..90.0 && lon in -180.0..180.0) {
                                list += Waypoint(
                                    id = UUID.randomUUID().toString(),
                                    label = label.ifBlank { "GPX ${list.size + 1}" },
                                    lat = lat,
                                    lon = lon,
                                    source = "gpx"
                                )
                            } else {
                                ignoredCount += 1
                            }
                            insideWpt = false
                        }
                        currentTag = null
                    }
                }
                eventType = parser.next()
            }

            return ImportResult(
                waypoints = list,
                formatLabel = "GPX",
                ignoredCount = ignoredCount
            )
        }

        return ImportResult(
            waypoints = emptyList(),
            formatLabel = "GPX",
            errorMessage = "Unable to read GPX"
        )
    }

    private fun parseCsvRow(line: String): List<String> {
        if (line.isBlank()) return emptyList()

        val values = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var index = 0

        while (index < line.length) {
            when (val char = line[index]) {
                '"' -> {
                    if (inQuotes && index + 1 < line.length && line[index + 1] == '"') {
                        current.append('"')
                        index += 1
                    } else {
                        inQuotes = !inQuotes
                    }
                }

                ',' -> {
                    if (inQuotes) {
                        current.append(char)
                    } else {
                        values += current.toString().trim()
                        current.setLength(0)
                    }
                }

                else -> current.append(char)
            }
            index += 1
        }

        values += current.toString().trim()
        return values
    }

    private fun normalizeCsvHeader(header: String): String {
        return header
            .trim()
            .lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]"), "")
    }

    private fun parseStructuredCsvWaypoint(
        columns: List<String>,
        normalizedHeader: List<String>,
        ordinal: Int
    ): Waypoint? {
        val lat = csvValue(columns, normalizedHeader, "lat", "latitude")?.toDoubleOrNull()
        val lon = csvValue(columns, normalizedHeader, "lon", "lng", "longitude")?.toDoubleOrNull()
        if (!isValidCoordinate(lat, lon)) return null

        val label = csvValue(columns, normalizedHeader, "name", "label", "waypointname")
            .orEmpty()
            .ifBlank { "CSV $ordinal" }

        return Waypoint(
            id = UUID.randomUUID().toString(),
            label = label,
            lat = lat!!,
            lon = lon!!,
            source = "csv"
        )
    }

    private fun parseLegacyCsvWaypoint(columns: List<String>, ordinal: Int): Waypoint? {
        if (columns.size < 2) return null

        val first = columns.getOrNull(0)?.toDoubleOrNull()
        val second = columns.getOrNull(1)?.toDoubleOrNull()
        val third = columns.getOrNull(2)?.toDoubleOrNull()

        val candidate = when {
            isValidCoordinate(first, second) -> {
                Triple(
                    columns.getOrNull(2).orEmpty().ifBlank { "CSV $ordinal" },
                    first!!,
                    second!!
                )
            }

            isValidCoordinate(second, third) -> {
                Triple(
                    columns.firstOrNull().orEmpty().ifBlank { "CSV $ordinal" },
                    second!!,
                    third!!
                )
            }

            else -> null
        } ?: return null

        return Waypoint(
            id = UUID.randomUUID().toString(),
            label = candidate.first,
            lat = candidate.second,
            lon = candidate.third,
            source = "csv"
        )
    }

    private fun csvValue(
        columns: List<String>,
        normalizedHeader: List<String>,
        vararg headerAliases: String
    ): String? {
        val index = normalizedHeader.indexOfFirst { normalized ->
            headerAliases.any { normalizeCsvHeader(it) == normalized }
        }
        if (index !in columns.indices) return null
        return columns[index].trim().trim('"')
    }

    private fun isImportableWaypointType(typeValue: String): Boolean {
        return when (typeValue.trim().lowercase(Locale.US)) {
            "",
            "waypoint",
            "waypoints",
            "marker",
            "markers",
            "point",
            "points",
            "wpt" -> true

            else -> false
        }
    }

    private fun waypointFromKmlPlacemark(
        label: String,
        coordinates: String,
        defaultLabel: String,
        source: String
    ): Waypoint? {
        val firstTuple = coordinates
            .trim()
            .split(Regex("\\s+"))
            .firstOrNull()
            ?: return null

        val values = firstTuple.split(',').map { it.trim() }
        val lon = values.getOrNull(0)?.toDoubleOrNull()
        val lat = values.getOrNull(1)?.toDoubleOrNull()
        if (!isValidCoordinate(lat, lon)) return null

        return Waypoint(
            id = UUID.randomUUID().toString(),
            label = label.ifBlank { defaultLabel },
            lat = lat!!,
            lon = lon!!,
            source = source
        )
    }

    private fun nodeTagName(node: Node): String {
        return node.localName ?: node.nodeName.substringAfter(':')
    }

    private fun elementChildElements(element: Element): List<Element> {
        val children = mutableListOf<Element>()
        val childNodes = element.childNodes
        for (index in 0 until childNodes.length) {
            val node = childNodes.item(index)
            if (node is Element) {
                children += node
            }
        }
        return children
    }

    private fun directChildText(element: Element, tagName: String): String? {
        return elementChildElements(element)
            .firstOrNull { nodeTagName(it).equals(tagName, ignoreCase = true) }
            ?.textContent
            ?.trim()
            ?.takeIf { it.isNotBlank() }
    }

    private fun firstDescendantElement(element: Element, tagName: String): Element? {
        if (nodeTagName(element).equals(tagName, ignoreCase = true)) {
            return element
        }
        elementChildElements(element).forEach { child ->
            val match = firstDescendantElement(child, tagName)
            if (match != null) {
                return match
            }
        }
        return null
    }

    private fun isValidCoordinate(lat: Double?, lon: Double?): Boolean {
        return lat != null &&
            lon != null &&
            lat in -90.0..90.0 &&
            lon in -180.0..180.0
    }

    private fun guessExtension(contentResolver: ContentResolver, uri: Uri): String {
        val byPath = uri.lastPathSegment.orEmpty().substringAfterLast('.', missingDelimiterValue = "")
        if (byPath.isNotBlank()) return byPath

        val mime = contentResolver.getType(uri).orEmpty().lowercase(Locale.US)
        return when {
            mime.contains("csv") -> "csv"
            mime.contains("kml") -> "kml"
            mime.contains("kmz") || mime.contains("zip") -> "kmz"
            mime.contains("gpx") || mime.contains("xml") -> "gpx"
            else -> ""
        }
    }

    private data class KmzAttachment(
        val photoPointId: String,
        val photoUri: Uri?,
        val entryPath: String
    )

    private fun buildKmzAttachments(
        contentResolver: ContentResolver,
        photoPoints: List<PhotoPoint>,
        attachPhotos: Boolean
    ): List<KmzAttachment> {
        if (!attachPhotos) return emptyList()

        return photoPoints
            .filter { it.mediaType == MediaPointType.PHOTO }
            .mapIndexedNotNull { index, point ->
            val photoUri = runCatching { Uri.parse(point.uri) }.getOrNull() ?: return@mapIndexedNotNull null
            val displayName = displayNameForUri(contentResolver, photoUri)
            val safeName = sanitizeFilename(displayName.ifBlank { "photo_${index + 1}.jpg" })
            KmzAttachment(
                photoPointId = point.id,
                photoUri = photoUri,
                entryPath = "photos/${index + 1}_$safeName"
            )
        }
    }

    private fun buildPointExportRecords(
        context: Context,
        waypoints: List<Waypoint>,
        photoPoints: List<PhotoPoint>,
        attachments: List<KmzAttachment>
    ): List<PointExportRecord> {
        val attachmentMap = attachments.associateBy { it.photoPointId }
        val waypointRecords = waypoints.map { waypoint ->
            PointExportRecord(
                type = "waypoint",
                name = waypoint.label,
                lat = waypoint.lat,
                lon = waypoint.lon,
                source = waypoint.source,
                createdAt = waypoint.createdAt
            )
        }
        val mediaRecords = photoPoints.map { photoPoint ->
            val photoUri = runCatching { Uri.parse(photoPoint.uri) }.getOrNull()
            val filename = photoUri?.let { displayNameForUri(context.contentResolver, it) }.orEmpty()
            PointExportRecord(
                type = when (photoPoint.mediaType) {
                    MediaPointType.PHOTO -> "photo"
                    MediaPointType.VIDEO -> "video"
                },
                name = photoPoint.label,
                filename = filename.ifBlank { null },
                lat = photoPoint.lat,
                lon = photoPoint.lon,
                source = when (photoPoint.mediaType) {
                    MediaPointType.PHOTO -> "photo"
                    MediaPointType.VIDEO -> "video"
                },
                createdAt = photoPoint.createdAt,
                headingDeg = photoPoint.headingDeg,
                photoUri = photoUri,
                attachmentPath = attachmentMap[photoPoint.id]?.entryPath,
                mediaType = photoPoint.mediaType
            )
        }
        return waypointRecords + mediaRecords
    }

    private fun buildKmlDocument(
        records: List<PointExportRecord>,
        includePhotoAttachments: Boolean,
        iconRefs: KmlIconRefs
    ): String {
        val waypointRecords = records.filter { it.type == "waypoint" }
        val photoRecords = records.filter { it.type == "photo" }
        val videoRecords = records.filter { it.type == "video" }
        val exportLabel = "WaypointCam Export ${formatKmlExportTimestamp()}"

        return buildString {
            appendLine("<?xml version=\"1.0\" encoding=\"UTF-8\"?>")
            appendLine("<kml xmlns=\"http://www.opengis.net/kml/2.2\">")
            appendLine("<Document>")
            appendLine("<name>${escapeXml(exportLabel)}</name>")
            appendLine("<Style id=\"waypointStyle\">")
            appendLine("<IconStyle>")
            if (iconRefs.useTintedStockIcons) {
                appendLine("<color>ff2277e8</color>")
            }
            appendLine("<scale>1.1</scale>")
            appendLine("<Icon><href>${escapeXml(iconRefs.waypointHref)}</href></Icon>")
            appendLine("</IconStyle>")
            appendLine("</Style>")
            appendLine("<Style id=\"photoStyle\">")
            appendLine("<IconStyle>")
            if (iconRefs.useTintedStockIcons) {
                appendLine("<color>ff2277e8</color>")
            }
            appendLine("<scale>1.1</scale>")
            appendLine("<Icon><href>${escapeXml(iconRefs.photoHref)}</href></Icon>")
            appendLine("</IconStyle>")
            appendLine("<LineStyle><color>be2277e8</color><width>2</width></LineStyle>")
            appendLine("<PolyStyle><color>402277e8</color></PolyStyle>")
            appendLine("</Style>")
            appendLine("<Style id=\"videoStyle\">")
            appendLine("<IconStyle>")
            if (iconRefs.useTintedStockIcons) {
                appendLine("<color>ff2277e8</color>")
            }
            appendLine("<scale>1.1</scale>")
            appendLine("<Icon><href>${escapeXml(iconRefs.videoHref)}</href></Icon>")
            appendLine("</IconStyle>")
            appendLine("<LineStyle><color>be2277e8</color><width>2</width></LineStyle>")
            appendLine("<PolyStyle><color>402277e8</color></PolyStyle>")
            appendLine("</Style>")

            if (waypointRecords.isNotEmpty()) {
                appendLine("<Folder>")
                appendLine("<name>Waypoints</name>")
                waypointRecords.forEach { record ->
                    appendLine("<Placemark>")
                    appendLine("<name>${escapeXml(record.name)}</name>")
                    appendLine("<styleUrl>#waypointStyle</styleUrl>")
                    appendLine("<Point><coordinates>${record.lon},${record.lat},0</coordinates></Point>")
                    appendLine("</Placemark>")
                }
                appendLine("</Folder>")
            }

            if (photoRecords.isNotEmpty()) {
                appendLine("<Folder>")
                appendLine("<name>Photos</name>")
                photoRecords.forEach { record ->
                    val headingText = record.headingDeg?.let {
                        "${it.toInt()}° ${headingCardinal(it.toFloat())}"
                    }.orEmpty()
                    val description = buildString {
                        if (!record.filename.isNullOrBlank()) {
                            append("Filename: ${escapeXml(record.filename)}")
                        }
                        if (headingText.isNotBlank()) {
                            if (isNotBlank()) append("<br/>")
                            append("Facing: ${escapeXml(headingText)}")
                        }
                        if (includePhotoAttachments && !record.attachmentPath.isNullOrBlank()) {
                            if (isNotBlank()) append("<br/>")
                            append("<img src=\"${escapeXml(record.attachmentPath)}\" width=\"320\" />")
                        }
                    }

                    appendLine("<Placemark>")
                    appendLine("<name>${escapeXml(record.filename ?: record.name)}</name>")
                    appendLine("<styleUrl>#photoStyle</styleUrl>")
                    if (description.isNotBlank()) {
                        appendLine("<description><![CDATA[$description]]></description>")
                    }
                    appendLine("<MultiGeometry>")
                    appendLine("<Point><coordinates>${record.lon},${record.lat},0</coordinates></Point>")
                    appendLine("<Polygon>")
                    appendLine("<extrude>0</extrude>")
                    appendLine("<altitudeMode>clampToGround</altitudeMode>")
                    appendLine("<outerBoundaryIs>")
                    appendLine("<LinearRing>")
                    appendLine("<coordinates>${buildPhotoViewFanCoordinates(record)}</coordinates>")
                    appendLine("</LinearRing>")
                    appendLine("</outerBoundaryIs>")
                    appendLine("</Polygon>")
                    appendLine("</MultiGeometry>")
                    appendLine("</Placemark>")
                }
                appendLine("</Folder>")
            }

            if (videoRecords.isNotEmpty()) {
                appendLine("<Folder>")
                appendLine("<name>Videos</name>")
                videoRecords.forEach { record ->
                    val headingText = record.headingDeg?.let {
                        "${it.toInt()}° ${headingCardinal(it.toFloat())}"
                    }.orEmpty()
                    val description = buildString {
                        if (!record.filename.isNullOrBlank()) {
                            append("Filename: ${escapeXml(record.filename)}")
                        }
                        if (headingText.isNotBlank()) {
                            if (isNotBlank()) append("<br/>")
                            append("Facing: ${escapeXml(headingText)}")
                        }
                    }

                    appendLine("<Placemark>")
                    appendLine("<name>${escapeXml(record.filename ?: record.name)}</name>")
                    appendLine("<styleUrl>#videoStyle</styleUrl>")
                    if (description.isNotBlank()) {
                        appendLine("<description><![CDATA[$description]]></description>")
                    }
                    appendLine("<MultiGeometry>")
                    appendLine("<Point><coordinates>${record.lon},${record.lat},0</coordinates></Point>")
                    appendLine("<Polygon>")
                    appendLine("<extrude>0</extrude>")
                    appendLine("<altitudeMode>clampToGround</altitudeMode>")
                    appendLine("<outerBoundaryIs>")
                    appendLine("<LinearRing>")
                    appendLine("<coordinates>${buildPhotoViewFanCoordinates(record)}</coordinates>")
                    appendLine("</LinearRing>")
                    appendLine("</outerBoundaryIs>")
                    appendLine("</Polygon>")
                    appendLine("</MultiGeometry>")
                    appendLine("</Placemark>")
                }
                appendLine("</Folder>")
            }

            appendLine("</Document>")
            appendLine("</kml>")
        }
    }

    private fun formatKmlExportTimestamp(): String {
        return ZonedDateTime.now().format(
            DateTimeFormatter.ofPattern("MM-dd-uuuu HH:mm:ss", Locale.US)
        )
    }

    private fun buildKmzIconAssets(context: Context): List<KmzAsset> {
        return listOf(
            KmzAsset(
                entryPath = "icons/waypoint.png",
                bytes = createWaypointExportIconBitmap(context).toPngBytes()
            ),
            KmzAsset(
                entryPath = "icons/photo.png",
                bytes = createPhotoExportIconBitmap(context).toPngBytes()
            ),
            KmzAsset(
                entryPath = "icons/video.png",
                bytes = createVideoExportIconBitmap(context).toPngBytes()
            )
        )
    }

    private fun createWaypointExportIconBitmap(context: Context): Bitmap {
        val density = context.resources.displayMetrics.density
        val widthPx = (42f * density).toInt().coerceAtLeast(42)
        val heightPx = (54f * density).toInt().coerceAtLeast(54)
        val poleX = widthPx * 0.38f
        val poleTopY = 6f * density
        val poleBottomY = heightPx - 3f * density
        val flagTopY = 5f * density
        val flagHeight = 17f * density
        val flagRightX = widthPx - 5f * density
        val flagPointInset = 6f * density

        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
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

    private fun createPhotoExportIconBitmap(context: Context): Bitmap {
        val density = context.resources.displayMetrics.density
        val widthPx = (40f * density).toInt().coerceAtLeast(40)
        val heightPx = (54f * density).toInt().coerceAtLeast(54)
        val circleRadius = 15f * density
        val circleCenterX = widthPx / 2f
        val circleCenterY = circleRadius + 3f * density

        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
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

        ContextCompat.getDrawable(context, android.R.drawable.ic_menu_camera)?.mutate()?.let { drawable ->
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

    private fun createVideoExportIconBitmap(context: Context): Bitmap {
        val density = context.resources.displayMetrics.density
        val widthPx = (40f * density).toInt().coerceAtLeast(40)
        val heightPx = (54f * density).toInt().coerceAtLeast(54)
        val circleRadius = 15f * density
        val circleCenterX = widthPx / 2f
        val circleCenterY = circleRadius + 3f * density

        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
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

        ContextCompat.getDrawable(context, android.R.drawable.ic_media_play)?.mutate()?.let { drawable ->
            drawable.setTint(android.graphics.Color.parseColor("#E87722"))
            val iconInset = (9f * density).toInt()
            val iconBottom = (circleCenterY + circleRadius - 7f * density).toInt()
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

    private fun Bitmap.toPngBytes(): ByteArray {
        val output = ByteArrayOutputStream()
        compress(Bitmap.CompressFormat.PNG, 100, output)
        return output.toByteArray()
    }

    private fun buildPhotoViewFanCoordinates(
        record: PointExportRecord,
        radiusMeters: Double = 45.0,
        fieldOfViewDegrees: Double = 52.0,
        segments: Int = 6
    ): String {
        val headingDeg = record.headingDeg ?: 0.0
        val startBearing = headingDeg - (fieldOfViewDegrees / 2.0)
        val bearingStep = fieldOfViewDegrees / segments

        return buildList {
            add("${record.lon},${record.lat},0")
            for (index in 0..segments) {
                val (lat, lon) = offsetCoordinate(
                    latitude = record.lat,
                    longitude = record.lon,
                    bearingDegrees = startBearing + (bearingStep * index),
                    distanceMeters = radiusMeters
                )
                add("$lon,$lat,0")
            }
            add("${record.lon},${record.lat},0")
        }.joinToString(" ")
    }

    private fun offsetCoordinate(
        latitude: Double,
        longitude: Double,
        bearingDegrees: Double,
        distanceMeters: Double
    ): Pair<Double, Double> {
        val bearingRadians = Math.toRadians(bearingDegrees)
        val northMeters = cos(bearingRadians) * distanceMeters
        val eastMeters = kotlin.math.sin(bearingRadians) * distanceMeters
        val latDelta = northMeters / 111_320.0
        val lonDelta = eastMeters /
            (111_320.0 * cos(Math.toRadians(latitude)).coerceAtLeast(0.0001))

        return latitude + latDelta to longitude + lonDelta
    }

    private fun displayNameForUri(contentResolver: ContentResolver, uri: Uri): String {
        val queried = runCatching {
            contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                val columnIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (columnIndex >= 0 && cursor.moveToFirst()) {
                    cursor.getString(columnIndex)
                } else {
                    null
                }
            }
        }.getOrNull()

        return queried
            ?.takeIf { it.isNotBlank() }
            ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
            ?: "photo"
    }

    private fun sanitizeFilename(input: String): String {
        val sanitized = input.replace(Regex("[^A-Za-z0-9._-]"), "_")
        return sanitized.ifBlank { "photo.jpg" }
    }

    private fun headingCardinal(azimuthDeg: Float): String {
        val directions = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
        val normalized = ((azimuthDeg % 360f) + 360f) % 360f
        val index = (((normalized + 22.5f) % 360f) / 45f).toInt()
        return directions[index]
    }

    private fun escapeXml(input: String): String {
        return input
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
    }

    private fun escapeCsv(input: String): String {
        // Neutralise CSV injection: values beginning with formula-trigger characters
        // (=, +, -, @) are prefixed with a single quote so spreadsheet applications
        // treat them as plain text rather than executable formulas.  This follows the
        // OWASP guidance for CSV injection prevention.
        val defused = if (input.isNotEmpty() && input.first() in setOf('=', '+', '-', '@')) {
            "'$input"
        } else {
            input
        }
        val escaped = defused.replace("\"", "\"\"")
        return if (escaped.contains(',') || escaped.contains('"') ||
            escaped.contains('\n') || escaped.contains('\r')
        ) {
            "\"$escaped\""
        } else {
            escaped
        }
    }

    /** Returns an [java.io.InputStream] that reads at most [maxBytes] from this stream. */
    private fun java.io.InputStream.limitedTo(maxBytes: Long): java.io.InputStream =
        object : java.io.FilterInputStream(this) {
            private var remaining = maxBytes
            override fun read(): Int {
                if (remaining <= 0) return -1
                val b = super.read()
                if (b != -1) remaining--
                return b
            }
            override fun read(b: ByteArray, off: Int, len: Int): Int {
                if (remaining <= 0) return -1
                val toRead = minOf(len.toLong(), remaining).toInt()
                val n = super.read(b, off, toRead)
                if (n > 0) remaining -= n
                return n
            }
        }
}
