package com.example.shalatku

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.shalatku.ui.theme.ShalatkuTheme
import com.example.shalatku.ui.theme.UiiBlue
import com.example.shalatku.ui.theme.UiiGold
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * @author      masjohncook
 * @status      Development
 *
 * Own bottom-nav tab (feature request: "Kiblah should have a compass image... own menu
 * in the bottom"). [direction] is the Qibla bearing in degrees from true North, loaded
 * once via AlAdhan's free Qibla API (see PrayerRepository.getQiblaDirection) -- it does
 * not change as the phone moves, only as the phone *rotates*, which [rememberDeviceHeading]
 * tracks live from the device's rotation-vector sensor.
 *
 * How the needle math works: the whole compass face (the N/E/S/W labels and the Qibla
 * arrow, which is drawn at a FIXED angle of [direction] on that face) is rotated by
 * `-heading` degrees. That single rotation is what keeps N pointing at true north and
 * the arrow pointing at the real Qibla bearing in physical space as the user turns the
 * phone, without the arrow's own angle ever needing to be recomputed per frame.
 */
@Composable
fun QiblaScreen(direction: Double?, modifier: Modifier = Modifier) {
    val heading = rememberDeviceHeading()
    Column(
        modifier = modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Qibla Finder", style = MaterialTheme.typography.headlineMedium)
        Text(
            if (direction != null) "${direction.roundToInt()}\u00B0 from true North" else "Loading direction...",
            style = MaterialTheme.typography.bodyLarge
        )
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            CompassFace(qiblaDirection = direction ?: 0.0, deviceHeading = heading)
        }
        Text(
            "Hold the phone flat. The arrow points toward the Qibla once the compass " +
                "sensor has a reading.",
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Draws the compass face: outer dial ring with degree ticks, N/E/S/W cardinal labels,
 * and a UII-blue Qibla arrow from the center pointing at [qiblaDirection] degrees,
 * rotated as a whole by `-deviceHeading` so it stays earth-fixed as the phone turns.
 *
 * @param qiblaDirection Qibla bearing in degrees from true North.
 * @param deviceHeading current device heading in degrees from magnetic North.
 */
@Composable
private fun CompassFace(qiblaDirection: Double, deviceHeading: Float, modifier: Modifier = Modifier) {
    val textMeasurer = rememberTextMeasurer()
    val dialColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
    val ringColor = MaterialTheme.colorScheme.outline
    val minorTickColor = MaterialTheme.colorScheme.outlineVariant
    val labelColor = MaterialTheme.colorScheme.onSurface
    val northLabelColor = MaterialTheme.colorScheme.primary

    Box(modifier.size(260.dp), contentAlignment = Alignment.Center) {
        // Rotating the whole face by -heading is the one piece of math described in
        // QiblaScreen's doc comment above; everything drawn inside is at a fixed angle.
        Canvas(Modifier.fillMaxSize().rotate(-deviceHeading)) {
            val radius = size.minDimension / 2f
            val center = Offset(size.width / 2f, size.height / 2f)

            // Compass dial fill and outer ring.
            drawCircle(color = dialColor, radius = radius, center = center)
            drawCircle(
                color = ringColor,
                radius = radius,
                center = center,
                style = Stroke(width = 2.dp.toPx())
            )

            // Degree tick marks every 15 degrees around the perimeter (major ticks at 90°).
            for (angle in 0 until 360 step 15) {
                val isCardinal = angle % 90 == 0
                val isMajor = angle % 30 == 0
                val tickLength = when {
                    isCardinal -> 10.dp.toPx()
                    isMajor -> 7.dp.toPx()
                    else -> 4.dp.toPx()
                }
                val rad = Math.toRadians(angle - 90.0)
                val cosA = cos(rad).toFloat()
                val sinA = sin(rad).toFloat()
                val outerPoint = Offset(
                    x = center.x + (radius - 2.dp.toPx()) * cosA,
                    y = center.y + (radius - 2.dp.toPx()) * sinA
                )
                val innerPoint = Offset(
                    x = center.x + (radius - 2.dp.toPx() - tickLength) * cosA,
                    y = center.y + (radius - 2.dp.toPx() - tickLength) * sinA
                )
                drawLine(
                    color = if (isCardinal) ringColor else minorTickColor,
                    start = innerPoint,
                    end = outerPoint,
                    strokeWidth = if (isCardinal) 2.dp.toPx() else 1.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Cardinal labels (N/E/S/W) positioned inside the ring; -90° aligns 0° upward.
            val labelRadius = radius - 26.dp.toPx()
            listOf("N" to 0.0, "E" to 90.0, "S" to 180.0, "W" to 270.0).forEach { (label, angle) ->
                val isNorth = label == "N"
                val style = TextStyle(
                    color = if (isNorth) northLabelColor else labelColor,
                    fontSize = 16.sp,
                    fontWeight = if (isNorth) FontWeight.Bold else FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
                val rad = Math.toRadians(angle - 90.0)
                val labelCenter = Offset(
                    x = center.x + labelRadius * cos(rad).toFloat(),
                    y = center.y + labelRadius * sin(rad).toFloat()
                )
                val measured = textMeasurer.measure(label, style)
                drawText(
                    textLayoutResult = measured,
                    topLeft = Offset(
                        x = labelCenter.x - measured.size.width / 2f,
                        y = labelCenter.y - measured.size.height / 2f
                    )
                )
            }

            // Qibla direction arrow drawn from center toward qiblaDirection in UII blue.
            val arrowRad = Math.toRadians(qiblaDirection - 90.0)
            val arrowLength = radius - 42.dp.toPx()
            val tip = Offset(
                x = center.x + arrowLength * cos(arrowRad).toFloat(),
                y = center.y + arrowLength * sin(arrowRad).toFloat()
            )
            val shaftWidth = 4.dp.toPx()
            drawLine(
                color = UiiBlue,
                start = center,
                end = tip,
                strokeWidth = shaftWidth,
                cap = StrokeCap.Round
            )

            // Arrowhead wings and tip accent.
            val headLength = 14.dp.toPx()
            val wingSpreadRad = Math.toRadians(150.0)
            val leftWing = Offset(
                x = tip.x + headLength * cos(arrowRad + wingSpreadRad).toFloat(),
                y = tip.y + headLength * sin(arrowRad + wingSpreadRad).toFloat()
            )
            val rightWing = Offset(
                x = tip.x + headLength * cos(arrowRad - wingSpreadRad).toFloat(),
                y = tip.y + headLength * sin(arrowRad - wingSpreadRad).toFloat()
            )
            drawLine(
                color = UiiBlue,
                start = tip,
                end = leftWing,
                strokeWidth = shaftWidth,
                cap = StrokeCap.Round
            )
            drawLine(
                color = UiiBlue,
                start = tip,
                end = rightWing,
                strokeWidth = shaftWidth,
                cap = StrokeCap.Round
            )
            drawCircle(color = UiiBlue, radius = 4.dp.toPx(), center = tip)

            // Center compass pivot hub (UII blue ring with UII gold core).
            drawCircle(color = UiiBlue, radius = 7.dp.toPx(), center = center)
            drawCircle(color = UiiGold, radius = 3.dp.toPx(), center = center)
        }
    }
}

/** Live device heading (0-360, degrees from magnetic North) from the rotation-vector sensor. */
@Composable
private fun rememberDeviceHeading(): Float {
    val context = LocalContext.current
    var heading by remember { mutableFloatStateOf(0f) }
    DisposableEffect(context) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val rotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val rotationMatrix = FloatArray(9)
                SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                val orientation = FloatArray(3)
                SensorManager.getOrientation(rotationMatrix, orientation)
                val degrees = Math.toDegrees(orientation[0].toDouble()).toFloat()
                heading = (degrees + 360f) % 360f
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (rotationSensor != null) {
            sensorManager.registerListener(listener, rotationSensor, SensorManager.SENSOR_DELAY_UI)
        }
        onDispose { sensorManager.unregisterListener(listener) }
    }
    return heading
}

/** Preview of [QiblaScreen] with a fixed sample Qibla direction. */
@Preview(showBackground = true)
@Composable
fun QiblaScreenPreview() {
    ShalatkuTheme {
        QiblaScreen(direction = 295.4)
    }
}
