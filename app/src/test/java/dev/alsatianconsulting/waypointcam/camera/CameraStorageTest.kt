package dev.alsatianconsulting.waypointcam.camera

import dev.alsatianconsulting.waypointcam.data.VideoCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CameraStorageTest {

    @Test
    fun codecFromMimeType_mapsH264MimeTypes() {
        assertEquals(VideoCodec.H264, CameraStorage.codecFromMimeType("video/avc"))
        assertEquals(VideoCodec.H264, CameraStorage.codecFromMimeType("video/h264"))
    }

    @Test
    fun codecFromMimeType_mapsH265MimeTypes() {
        assertEquals(VideoCodec.H265, CameraStorage.codecFromMimeType("video/hevc"))
        assertEquals(VideoCodec.H265, CameraStorage.codecFromMimeType("video/hvc1"))
    }

    @Test
    fun codecFromMimeType_returnsNullForUnknownMimeType() {
        assertNull(CameraStorage.codecFromMimeType("video/mp4"))
        assertNull(CameraStorage.codecFromMimeType(null))
    }

    @Test
    fun savedVideoMetadata_formatDescription_includesCodecWhenKnown() {
        val metadata = CameraStorage.SavedVideoMetadata(
            width = 1920,
            height = 1080,
            frameRate = 30f,
            codec = VideoCodec.H264
        )

        assertEquals("1920x1080 @ 30 FPS H.264", metadata.formatDescription())
    }

    @Test
    fun savedVideoMetadata_formatDescription_preservesFractionalFrameRates() {
        val metadata = CameraStorage.SavedVideoMetadata(
            width = 1920,
            height = 1080,
            frameRate = 29.8f,
            codec = VideoCodec.H264
        )

        assertEquals("1920x1080 @ 29.8 FPS H.264", metadata.formatDescription())
    }
}
