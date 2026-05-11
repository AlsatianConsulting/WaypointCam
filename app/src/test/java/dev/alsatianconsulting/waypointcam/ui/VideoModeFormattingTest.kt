package dev.alsatianconsulting.waypointcam.ui

import dev.alsatianconsulting.waypointcam.camera.CameraStorage
import dev.alsatianconsulting.waypointcam.data.VideoCodec
import dev.alsatianconsulting.waypointcam.data.VideoQualityOption
import dev.alsatianconsulting.waypointcam.data.VideoQualitySetting
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoModeFormattingTest {

    @Test
    fun formatRequestedVideoMode_usesExactResolutionAndCodecLabel() {
        val mode = formatRequestedVideoMode(
            qualityOption = qualityOption(width = 1920, height = 1080),
            quality = VideoQualitySetting.FHD,
            frameRate = 30,
            codec = VideoCodec.H264
        )

        assertEquals("1920x1080 @ 30 FPS H.264", mode)
    }

    @Test
    fun formatRequestedVideoMode_usesQualityLabelWhenResolutionUnknown() {
        val mode = formatRequestedVideoMode(
            qualityOption = null,
            quality = VideoQualitySetting.UHD,
            frameRate = 60,
            codec = VideoCodec.AUTO
        )

        assertEquals("UHD @ 60 FPS", mode)
    }

    @Test
    fun savedVideoMatchesRequestedMode_acceptsRotatedDimensionsAndSmallFrameRateVariance() {
        val metadata = CameraStorage.SavedVideoMetadata(
            width = 1080,
            height = 1920,
            frameRate = 29.2f,
            codec = VideoCodec.H264
        )

        assertTrue(
            savedVideoMatchesRequestedMode(
                metadata = metadata,
                qualityOption = qualityOption(width = 1920, height = 1080),
                requestedFrameRate = 30,
                requestedCodec = VideoCodec.H264
            )
        )
    }

    @Test
    fun savedVideoMatchesRequestedMode_rejectsCodecMismatchForExplicitCodec() {
        val metadata = CameraStorage.SavedVideoMetadata(
            width = 1920,
            height = 1080,
            frameRate = 30f,
            codec = VideoCodec.H264
        )

        assertFalse(
            savedVideoMatchesRequestedMode(
                metadata = metadata,
                qualityOption = qualityOption(width = 1920, height = 1080),
                requestedFrameRate = 30,
                requestedCodec = VideoCodec.H265
            )
        )
    }

    @Test
    fun savedVideoMatchesRequestedMode_ignoresUnknownCodecMetadata() {
        val metadata = CameraStorage.SavedVideoMetadata(
            width = 1920,
            height = 1080,
            frameRate = 30f,
            codec = null
        )

        assertTrue(
            savedVideoMatchesRequestedMode(
                metadata = metadata,
                qualityOption = qualityOption(width = 1920, height = 1080),
                requestedFrameRate = 30,
                requestedCodec = VideoCodec.H265
            )
        )
    }

    @Test
    fun savedVideoMatchesRequestedMode_rejectsLargeFrameRateVariance() {
        val metadata = CameraStorage.SavedVideoMetadata(
            width = 1920,
            height = 1080,
            frameRate = 26f,
            codec = VideoCodec.H264
        )

        assertFalse(
            savedVideoMatchesRequestedMode(
                metadata = metadata,
                qualityOption = qualityOption(width = 1920, height = 1080),
                requestedFrameRate = 30,
                requestedCodec = VideoCodec.H264
            )
        )
    }

    private fun qualityOption(width: Int, height: Int): VideoQualityOption {
        return VideoQualityOption(
            quality = VideoQualitySetting.FHD,
            width = width,
            height = height,
            supportedFrameRates = listOf(24, 30, 60)
        )
    }
}
