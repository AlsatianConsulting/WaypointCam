package dev.alsatianconsulting.waypointcam.ui

import dev.alsatianconsulting.waypointcam.camera.CameraEngine
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoFlashHeuristicTest {

    @Test
    fun resolveAutoFlashEnabled_respectsExplicitOffAndOn() {
        assertFalse(
            resolveAutoFlashEnabled(
                mode = CameraEngine.PhotoFlashMode.OFF,
                averageLuminance = 0.05f
            )
        )
        assertTrue(
            resolveAutoFlashEnabled(
                mode = CameraEngine.PhotoFlashMode.ON,
                averageLuminance = 0.95f
            )
        )
    }

    @Test
    fun resolveAutoFlashEnabled_turnsOnForDarkPreviewInAuto() {
        assertTrue(
            resolveAutoFlashEnabled(
                mode = CameraEngine.PhotoFlashMode.AUTO,
                averageLuminance = 0.20f
            )
        )
    }

    @Test
    fun resolveAutoFlashEnabled_turnsOffForBrightPreviewInAuto() {
        assertFalse(
            resolveAutoFlashEnabled(
                mode = CameraEngine.PhotoFlashMode.AUTO,
                averageLuminance = 0.75f
            )
        )
    }

    @Test
    fun resolveAutoFlashEnabled_defaultsToOffWhenPreviewUnavailableInAuto() {
        assertFalse(
            resolveAutoFlashEnabled(
                mode = CameraEngine.PhotoFlashMode.AUTO,
                averageLuminance = null
            )
        )
    }
}
