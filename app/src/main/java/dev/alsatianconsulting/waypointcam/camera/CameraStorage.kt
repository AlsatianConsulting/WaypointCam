package dev.alsatianconsulting.waypointcam.camera

import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.location.Location
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.camera.core.ImageCapture
import androidx.camera.video.FileDescriptorOutputOptions
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.OutputOptions
import androidx.exifinterface.media.ExifInterface
import dev.alsatianconsulting.waypointcam.util.ArMarkerOverlayState
import dev.alsatianconsulting.waypointcam.util.drawProjectedArMarkers
import dev.alsatianconsulting.waypointcam.util.projectArMarkers
import dev.alsatianconsulting.waypointcam.data.PhotoFormat
import dev.alsatianconsulting.waypointcam.data.VideoCodec
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object CameraStorage {
    private enum class MediaCollectionType {
        IMAGE,
        VIDEO
    }

    enum class SavePathSupport {
        FULLY_SUPPORTED,
        IMAGE_ONLY,
        VIDEO_ONLY,
        UNSUPPORTED
    }

    data class PendingMedia(
        val uri: Uri,
        val displayName: String
    )

    data class OverlayWriteResult(
        val applied: Boolean,
        val preservedOrientationTag: String?
    )

    data class SavedVideoMetadata(
        val width: Int?,
        val height: Int?,
        val frameRate: Float?,
        val codec: VideoCodec?
    ) {
        fun formatDescription(): String {
            val resolution = if (width != null && height != null) {
                "${width}x${height}"
            } else {
                "unknown resolution"
            }
            val fpsText = frameRate
                ?.takeIf { it > 0f }
                ?.let {
                    val rounded = kotlin.math.round(it)
                    val displayValue = if (kotlin.math.abs(it - rounded) < 0.05f) {
                        rounded.toInt().toString()
                    } else {
                        String.format(Locale.US, "%.1f", it)
                    }
                    "$displayValue FPS"
                }
                ?: "unknown FPS"
            val codecText = codec?.let { " ${it.displayLabel()}" }.orEmpty()
            return "$resolution @ $fpsText$codecText"
        }
    }

    data class SavePathValidation(
        val support: SavePathSupport,
        val message: String
    )

    data class VideoOutputTarget(
        val outputOptions: OutputOptions,
        val displayName: String,
        val outputUri: Uri? = null,
        val finalizePending: Boolean = false,
        val parcelFileDescriptor: ParcelFileDescriptor? = null
    )

    fun createPhotoOutput(
        context: Context,
        photoFormat: PhotoFormat,
        relativePath: String
    ): Pair<ImageCapture.OutputFileOptions, String> {
        val stamp = timestamp()
        val extension = when (photoFormat) {
            PhotoFormat.JPEG -> "jpg"
            PhotoFormat.HEIC -> "heic"
            PhotoFormat.RAW_DNG -> "dng"
        }
        val mimeType = when (photoFormat) {
            PhotoFormat.JPEG -> "image/jpeg"
            PhotoFormat.HEIC -> "image/heic"
            PhotoFormat.RAW_DNG -> "image/x-adobe-dng"
        }
        val name = "WP_$stamp.$extension"
        val collectionUri = collectionUriFor(MediaCollectionType.IMAGE, relativePath)

        val contentValues = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
            if (collectionUri == externalFilesCollectionUri()) {
                put(
                    MediaStore.Files.FileColumns.MEDIA_TYPE,
                    MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE
                )
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
        }

        val options = ImageCapture.OutputFileOptions.Builder(
            context.contentResolver,
            collectionUri,
            contentValues
        ).build()

        return options to name
    }

    fun createVideoOutput(
        context: Context,
        relativePath: String,
        location: Location? = null
    ): VideoOutputTarget? {
        val name = "WP_${timestamp()}.mp4"
        val collectionUri = collectionUriFor(MediaCollectionType.VIDEO, relativePath)

        if (collectionUri != externalFilesCollectionUri()) {
            val contentValues = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, name)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, relativePath)
                location?.let {
                    put(MediaStore.Video.VideoColumns.LATITUDE, it.latitude)
                    put(MediaStore.Video.VideoColumns.LONGITUDE, it.longitude)
                }
            }
            val options = MediaStoreOutputOptions.Builder(
                context.contentResolver,
                collectionUri
            )
                .setContentValues(contentValues)
                .build()
            return VideoOutputTarget(
                outputOptions = options,
                displayName = name
            )
        }

        val pending = createPendingVideoEntry(context, relativePath) ?: return null
        val parcelFileDescriptor = context.contentResolver.openFileDescriptor(
            pending.uri,
            "rw"
        ) ?: run {
            deleteMedia(context, pending.uri)
            return null
        }

        val options = FileDescriptorOutputOptions.Builder(parcelFileDescriptor)
            .apply {
                location?.let { setLocation(it) }
            }
            .build()

        return VideoOutputTarget(
            outputOptions = options,
            displayName = pending.displayName,
            outputUri = pending.uri,
            finalizePending = true,
            parcelFileDescriptor = parcelFileDescriptor
        )
    }

    fun validateSavePath(relativePath: String): SavePathValidation {
        val normalized = relativePath
            .replace('\\', '/')
            .trim('/')
            .trim()

        if (normalized.isBlank()) {
            return SavePathValidation(
                support = SavePathSupport.FULLY_SUPPORTED,
                message = "Saves to DCIM/WaypointCam."
            )
        }

        val primaryDirectory = normalized.substringBefore('/').uppercase(Locale.US)
        return when (primaryDirectory) {
            "DCIM", "PICTURES" -> SavePathValidation(
                support = SavePathSupport.FULLY_SUPPORTED,
                message = "Photo and video capture save directly to this folder."
            )

            "MOVIES" -> SavePathValidation(
                support = SavePathSupport.VIDEO_ONLY,
                message = "Video capture is supported here. Photos should use DCIM or Pictures."
            )

            "DOCUMENTS", "DOWNLOAD" -> SavePathValidation(
                support = SavePathSupport.FULLY_SUPPORTED,
                message = "Saved through shared files. Some gallery apps may not surface this folder automatically."
            )

            else -> SavePathValidation(
                support = SavePathSupport.FULLY_SUPPORTED,
                message = "Saved through shared files. Verify external apps can read this folder."
            )
        }
    }

    fun createPendingImageEntry(
        context: Context,
        photoFormat: PhotoFormat,
        relativePath: String
    ): PendingMedia? {
        val stamp = timestamp()
        val extension = when (photoFormat) {
            PhotoFormat.JPEG -> "jpg"
            PhotoFormat.HEIC -> "heic"
            PhotoFormat.RAW_DNG -> "dng"
        }
        val mimeType = when (photoFormat) {
            PhotoFormat.JPEG -> "image/jpeg"
            PhotoFormat.HEIC -> "image/heic"
            PhotoFormat.RAW_DNG -> "image/x-adobe-dng"
        }
        return createPendingImageEntry(context, extension, mimeType, relativePath, "WP_$stamp.$extension")
    }

    fun createPendingImageEntry(
        context: Context,
        extension: String,
        mimeType: String,
        relativePath: String
    ): PendingMedia? {
        val stamp = timestamp()
        return createPendingImageEntry(
            context = context,
            extension = extension,
            mimeType = mimeType,
            relativePath = relativePath,
            displayName = "WP_$stamp.$extension"
        )
    }

    private fun createPendingImageEntry(
        context: Context,
        extension: String,
        mimeType: String,
        relativePath: String,
        displayName: String
    ): PendingMedia? {
        val collectionUri = collectionUriFor(MediaCollectionType.IMAGE, relativePath)
        val contentValues = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
            put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
            if (collectionUri == externalFilesCollectionUri()) {
                put(
                    MediaStore.Files.FileColumns.MEDIA_TYPE,
                    MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE
                )
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
        }

        val uri = context.contentResolver.insert(
            collectionUri,
            contentValues
        ) ?: return null

        return PendingMedia(uri = uri, displayName = displayName)
    }

    fun createPendingVideoEntry(context: Context, relativePath: String): PendingMedia? {
        val displayName = "WP_${timestamp()}.mp4"
        val collectionUri = collectionUriFor(MediaCollectionType.VIDEO, relativePath)
        val contentValues = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, relativePath)
            if (collectionUri == externalFilesCollectionUri()) {
                put(
                    MediaStore.Files.FileColumns.MEDIA_TYPE,
                    MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO
                )
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
        }
        val uri = context.contentResolver.insert(
            collectionUri,
            contentValues
        ) ?: return null
        return PendingMedia(uri = uri, displayName = displayName)
    }

    fun applyHudOverlay(
        context: Context,
        imageUri: Uri,
        overlayText: String,
        photoFormat: PhotoFormat,
        markerOverlayState: ArMarkerOverlayState? = null
    ): OverlayWriteResult {
        if (overlayText.isBlank() && markerOverlayState == null) {
            return OverlayWriteResult(applied = false, preservedOrientationTag = null)
        }

        val compressFormat = when (photoFormat) {
            PhotoFormat.JPEG -> Bitmap.CompressFormat.JPEG
            PhotoFormat.HEIC -> return OverlayWriteResult(
                applied = false,
                preservedOrientationTag = null
            )
            PhotoFormat.RAW_DNG -> return OverlayWriteResult(
                applied = false,
                preservedOrientationTag = null
            )
        }

        return runCatching {
            val sourceOrientation = context.contentResolver
                .openFileDescriptor(imageUri, "r")
                ?.use { pfd ->
                    ExifInterface(pfd.fileDescriptor).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                } ?: ExifInterface.ORIENTATION_NORMAL

            val sourceBitmap = context.contentResolver.openInputStream(imageUri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            } ?: return OverlayWriteResult(
                applied = false,
                preservedOrientationTag = sourceOrientation.toString()
            )

            val orientedBitmap = sourceBitmap.orientForExif(sourceOrientation)
            if (orientedBitmap !== sourceBitmap) {
                sourceBitmap.recycle()
            }

            val mutableBitmap = orientedBitmap.copy(Bitmap.Config.ARGB_8888, true)
            orientedBitmap.recycle()
            if (mutableBitmap == null) {
                return OverlayWriteResult(
                    applied = false,
                    preservedOrientationTag = sourceOrientation.toString()
                )
            }

            val canvas = Canvas(mutableBitmap)
            val projectionResult = projectArMarkers(
                state = markerOverlayState,
                frameWidthPx = mutableBitmap.width,
                frameHeightPx = mutableBitmap.height
            )
            if (
                projectionResult.visibleMarkers.isNotEmpty() ||
                projectionResult.hasLeftMarkers ||
                projectionResult.hasRightMarkers
            ) {
                drawProjectedArMarkers(
                    canvas = canvas,
                    projectionResult = projectionResult,
                    frameWidthPx = mutableBitmap.width,
                    frameHeightPx = mutableBitmap.height,
                    density = context.resources.displayMetrics.density
                )
            }

            if (overlayText.isBlank()) {
                val writeBack = context.contentResolver.openOutputStream(imageUri, "w")?.use { out ->
                    mutableBitmap.compress(compressFormat, 95, out)
                } ?: false
                mutableBitmap.recycle()

                return OverlayWriteResult(
                    applied = writeBack,
                    preservedOrientationTag = if (writeBack) {
                        ExifInterface.ORIENTATION_NORMAL.toString()
                    } else {
                        sourceOrientation.toString()
                    }
                )
            }

            val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.WHITE
                textSize = (mutableBitmap.width * 0.022f).coerceIn(32f, 72f)
            }
            val margin = (mutableBitmap.width * 0.03f).coerceAtLeast(28f)
            val horizontalPadding = (mutableBitmap.width * 0.016f).coerceAtLeast(14f)
            val verticalPadding = (textPaint.textSize * 0.5f).coerceAtLeast(14f)
            val maxTextWidth = (mutableBitmap.width - (margin * 2f) - (horizontalPadding * 2f))
                .coerceAtLeast(220f)
            val widestRawLine = overlayText
                .lineSequence()
                .maxOfOrNull { line -> textPaint.measureText(line) }
                ?: 220f
            val layoutTextWidth = widestRawLine
                .coerceAtLeast(220f)
                .coerceAtMost(maxTextWidth)
                .toInt()

            val textLayout = StaticLayout.Builder
                .obtain(overlayText, 0, overlayText.length, textPaint, layoutTextWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setIncludePad(false)
                .build()

            val widestRenderedLine = (0 until textLayout.lineCount)
                .maxOfOrNull { index -> textLayout.getLineWidth(index) }
                ?: layoutTextWidth.toFloat()

            val rectWidth = (widestRenderedLine + horizontalPadding * 2f)
                .coerceAtMost(mutableBitmap.width - margin * 2f)
            val rectHeight = textLayout.height + verticalPadding * 2f
            val left = margin
            val top = (mutableBitmap.height - margin - rectHeight).coerceAtLeast(margin)
            val rect = RectF(left, top, left + rectWidth, top + rectHeight)

            val backgroundPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.argb(220, 0, 0, 0)
            }
            canvas.drawRoundRect(rect, 18f, 18f, backgroundPaint)
            canvas.save()
            canvas.translate(left + horizontalPadding, top + verticalPadding)
            textLayout.draw(canvas)
            canvas.restore()

            val writeBack = context.contentResolver.openOutputStream(imageUri, "w")?.use { out ->
                mutableBitmap.compress(compressFormat, 95, out)
            } ?: false
            mutableBitmap.recycle()

            OverlayWriteResult(
                applied = writeBack,
                preservedOrientationTag = if (writeBack) {
                    ExifInterface.ORIENTATION_NORMAL.toString()
                } else {
                    sourceOrientation.toString()
                }
            )
        }.getOrElse {
            OverlayWriteResult(applied = false, preservedOrientationTag = null)
        }
    }

    private fun Bitmap.orientForExif(exifOrientation: Int): Bitmap {
        val matrix = Matrix()
        when (exifOrientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> {
                matrix.setRotate(180f)
                matrix.postScale(-1f, 1f)
            }

            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.setRotate(90f)
                matrix.postScale(-1f, 1f)
            }

            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.setRotate(-90f)
                matrix.postScale(-1f, 1f)
            }

            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(-90f)
            else -> return this
        }

        return runCatching {
            Bitmap.createBitmap(this, 0, 0, width, height, matrix, true)
        }.getOrElse { this }
    }

    fun writeExifLocationAndHeading(
        context: Context,
        imageUri: Uri,
        location: Location,
        headingDeg: Double,
        finalizePending: Boolean = true,
        auditComment: String? = null,
        preservedOrientationTag: String? = null
    ): Boolean {
        val writeOk = runCatching {
            context.contentResolver.openFileDescriptor(imageUri, "rw")?.use { pfd ->
                val exif = ExifInterface(pfd.fileDescriptor)
                // Write full GPS block first for best reader compatibility.
                exif.setGpsInfo(location)
                exif.setLatLong(location.latitude, location.longitude)
                exif.setAttribute(ExifInterface.TAG_GPS_IMG_DIRECTION_REF, "T")
                exif.setAttribute(
                    ExifInterface.TAG_GPS_IMG_DIRECTION,
                    headingDeg.toString()
                )
                if (!auditComment.isNullOrBlank()) {
                    exif.setAttribute(ExifInterface.TAG_USER_COMMENT, auditComment)
                    exif.setAttribute(ExifInterface.TAG_IMAGE_DESCRIPTION, auditComment)
                }
                if (!preservedOrientationTag.isNullOrBlank()) {
                    exif.setAttribute(ExifInterface.TAG_ORIENTATION, preservedOrientationTag)
                }
                exif.saveAttributes()
            }
            val verified = context.contentResolver.openFileDescriptor(imageUri, "r")?.use { pfd ->
                val exif = ExifInterface(pfd.fileDescriptor)
                val latLon = exif.latLong
                latLon != null
            } == true
            verified
        }.getOrElse { false }

        if (!writeOk) return false
        if (!finalizePending) return true

        return finalizePendingMedia(context, imageUri)
    }

    fun writeVideoLocation(
        context: Context,
        videoUri: Uri,
        location: Location,
        finalizePending: Boolean = false
    ): Boolean {
        val updated = runCatching {
            context.contentResolver.update(
                videoUri,
                ContentValues().apply {
                    put(MediaStore.Video.VideoColumns.LATITUDE, location.latitude)
                    put(MediaStore.Video.VideoColumns.LONGITUDE, location.longitude)
                },
                null,
                null
            ) >= 0
        }.getOrElse { false }

        if (!updated) return false
        if (!finalizePending) return true
        return finalizePendingMedia(context, videoUri)
    }

    fun readSavedVideoMetadata(
        context: Context,
        videoUri: Uri
    ): SavedVideoMetadata? {
        return runCatching {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, videoUri)
                val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                    ?.toIntOrNull()
                val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                    ?.toIntOrNull()
                val captureFrameRate = retriever.extractMetadata(
                    MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE
                )?.toFloatOrNull()
                val mimeType = retriever.extractMetadata(
                    MediaMetadataRetriever.METADATA_KEY_MIMETYPE
                )
                val frameCount = retriever.extractMetadata(
                    MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT
                )?.toLongOrNull()
                val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull()

                val derivedFrameRate = if (
                    captureFrameRate == null &&
                    frameCount != null &&
                    durationMs != null &&
                    durationMs > 0L
                ) {
                    (frameCount * 1000f) / durationMs.toFloat()
                } else {
                    null
                }

                SavedVideoMetadata(
                    width = width,
                    height = height,
                    frameRate = captureFrameRate ?: derivedFrameRate,
                    codec = codecFromMimeType(mimeType)
                )
            } finally {
                retriever.release()
            }
        }.getOrNull()
    }

    fun finalizePendingMedia(context: Context, uri: Uri): Boolean {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val rows = context.contentResolver.update(
                    uri,
                    ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) },
                    null,
                    null
                )
                rows >= 0
            } else {
                true
            }
        }.getOrElse { false }
    }

    fun closeVideoOutputTarget(target: VideoOutputTarget?) {
        runCatching { target?.parcelFileDescriptor?.close() }
    }

    fun cleanupFailedVideoOutput(context: Context, target: VideoOutputTarget?) {
        closeVideoOutputTarget(target)
        val uri = target?.outputUri ?: return
        deleteMedia(context, uri)
    }

    fun deleteMedia(context: Context, uri: Uri): Boolean {
        return runCatching {
            deleteMediaInternal(context, uri)
        }.getOrElse { false }
    }

    private fun deleteMediaInternal(context: Context, uri: Uri): Boolean {
        val resolver = context.contentResolver

        if (resolver.delete(uri, null, null) > 0) {
            return true
        }

        if (uri.scheme == ContentResolver.SCHEME_CONTENT) {
            if (DocumentsContract.isDocumentUri(context, uri)) {
                val deletedDocument = runCatching {
                    DocumentsContract.deleteDocument(resolver, uri)
                }.getOrDefault(false)
                if (deletedDocument) {
                    return true
                }
            }

            canonicalMediaUri(uri)?.let { canonicalUri ->
                if (canonicalUri != uri && resolver.delete(canonicalUri, null, null) > 0) {
                    return true
                }
            }
        }

        if (uri.scheme == ContentResolver.SCHEME_FILE) {
            return uri.path?.let { File(it).delete() } == true
        }

        return false
    }

    private fun canonicalMediaUri(uri: Uri): Uri? {
        val id = runCatching { ContentUris.parseId(uri) }.getOrNull() ?: return null
        val value = uri.toString().lowercase(Locale.US)
        return when {
            value.contains("/images/") -> {
                ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id)
            }
            value.contains("/video/") -> {
                ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id)
            }
            else -> null
        }
    }

    private fun timestamp(): String {
        return SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())
    }

    private fun collectionUriFor(type: MediaCollectionType, relativePath: String): Uri {
        val primaryDirectory = relativePath
            .substringBefore('/')
            .trim()
            .uppercase(Locale.US)

        return when (type) {
            MediaCollectionType.IMAGE -> {
                if (primaryDirectory in setOf("DCIM", "PICTURES")) {
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                } else {
                    externalFilesCollectionUri()
                }
            }

            MediaCollectionType.VIDEO -> {
                if (primaryDirectory in setOf("DCIM", "PICTURES", "MOVIES")) {
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                } else {
                    externalFilesCollectionUri()
                }
            }
        }
    }

    private fun externalFilesCollectionUri(): Uri {
        return MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
    }

    internal fun codecFromMimeType(mimeType: String?): VideoCodec? {
        val normalized = mimeType?.lowercase(Locale.US)?.trim().orEmpty()
        return when {
            normalized.contains("hevc") ||
                normalized.contains("h265") ||
                normalized.contains("hev1") ||
                normalized.contains("hvc1") -> VideoCodec.H265

            normalized.contains("avc") ||
                normalized.contains("h264") -> VideoCodec.H264

            else -> null
        }
    }

    private fun VideoCodec.displayLabel(): String {
        return when (this) {
            VideoCodec.AUTO -> "Auto"
            VideoCodec.H264 -> "H.264"
            VideoCodec.H265 -> "H.265"
        }
    }
}
