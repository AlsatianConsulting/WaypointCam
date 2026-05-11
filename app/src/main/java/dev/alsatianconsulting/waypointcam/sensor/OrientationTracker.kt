package dev.alsatianconsulting.waypointcam.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.Surface
import dev.alsatianconsulting.waypointcam.data.OrientationData
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

class OrientationTracker(context: Context) {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager

    fun orientationFlow(): Flow<OrientationData> = callbackFlow {
        val rotationVector = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        if (rotationVector == null) {
            trySend(OrientationData())
            close()
            return@callbackFlow
        }

        val rotationMatrix = FloatArray(9)
        val remappedRotationMatrix = FloatArray(9)
        val orientation = FloatArray(3)
        var smoothedOrientation: OrientationData? = null

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                val displayRotation = displayManager.getDisplay(Display.DEFAULT_DISPLAY)?.rotation
                    ?: Surface.ROTATION_0
                val (axisX, axisY) = when (displayRotation) {
                    Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
                    Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
                    Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
                    else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
                }
                val orientationMatrix = if (
                    SensorManager.remapCoordinateSystem(
                        rotationMatrix,
                        axisX,
                        axisY,
                        remappedRotationMatrix
                    )
                ) {
                    remappedRotationMatrix
                } else {
                    rotationMatrix
                }

                SensorManager.getOrientation(orientationMatrix, orientation)

                val azimuth = Math.toDegrees(orientation[0].toDouble()).toFloat()
                val pitch = Math.toDegrees(orientation[1].toDouble()).toFloat()
                val roll = Math.toDegrees(orientation[2].toDouble()).toFloat()
                val nextOrientation = OrientationData(
                    azimuthDeg = ((azimuth + 360f) % 360f),
                    pitchDeg = pitch,
                    rollDeg = roll
                )
                val isLandscapeRotation = displayRotation == Surface.ROTATION_90 ||
                    displayRotation == Surface.ROTATION_270
                val azimuthDeltaMagnitude = smoothedOrientation?.let { previous ->
                    kotlin.math.abs(
                        ((nextOrientation.azimuthDeg - previous.azimuthDeg + 540f) % 360f) - 180f
                    )
                } ?: 0f
                val pitchDeltaMagnitude = smoothedOrientation?.let { previous ->
                    kotlin.math.abs(nextOrientation.pitchDeg - previous.pitchDeg)
                } ?: 0f
                val rollDeltaMagnitude = smoothedOrientation?.let { previous ->
                    kotlin.math.abs(nextOrientation.rollDeg - previous.rollDeg)
                } ?: 0f
                val azimuthAlpha = when {
                    !isLandscapeRotation -> 0.18f
                    azimuthDeltaMagnitude >= 20f -> 0.18f
                    azimuthDeltaMagnitude >= 8f -> 0.1f
                    else -> 0.05f
                }
                val pitchRollAlpha = when {
                    !isLandscapeRotation -> 0.2f
                    maxOf(pitchDeltaMagnitude, rollDeltaMagnitude) >= 12f -> 0.18f
                    maxOf(pitchDeltaMagnitude, rollDeltaMagnitude) >= 6f -> 0.12f
                    else -> 0.08f
                }
                val azimuthDeadbandDeg = if (isLandscapeRotation) 1.1f else 0.25f
                val filteredOrientation = smoothedOrientation?.let { previous ->
                    OrientationData(
                        azimuthDeg = smoothAngleDegrees(
                            current = previous.azimuthDeg,
                            target = nextOrientation.azimuthDeg,
                            alpha = azimuthAlpha,
                            deadbandDeg = azimuthDeadbandDeg
                        ),
                        pitchDeg = smoothLinearDegrees(
                            current = previous.pitchDeg,
                            target = nextOrientation.pitchDeg,
                            alpha = pitchRollAlpha
                        ),
                        rollDeg = smoothLinearDegrees(
                            current = previous.rollDeg,
                            target = nextOrientation.rollDeg,
                            alpha = pitchRollAlpha
                        )
                    )
                } ?: nextOrientation
                smoothedOrientation = filteredOrientation
                trySend(
                    filteredOrientation
                )
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        sensorManager.registerListener(listener, rotationVector, SensorManager.SENSOR_DELAY_GAME)
        awaitClose { sensorManager.unregisterListener(listener) }
    }

    private fun smoothAngleDegrees(
        current: Float,
        target: Float,
        alpha: Float,
        deadbandDeg: Float = 0f
    ): Float {
        val delta = ((target - current + 540f) % 360f) - 180f
        if (kotlin.math.abs(delta) < deadbandDeg) return current
        return ((current + (delta * alpha)) % 360f + 360f) % 360f
    }

    private fun smoothLinearDegrees(current: Float, target: Float, alpha: Float): Float {
        return current + ((target - current) * alpha)
    }
}
