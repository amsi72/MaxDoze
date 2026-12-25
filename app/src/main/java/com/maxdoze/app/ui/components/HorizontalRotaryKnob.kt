package com.maxdoze.app.ui.components

import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import com.maxdoze.app.ui.theme.MaxDozeAccent
import kotlin.math.abs

/**
 * Tactile horizontal rotary jog-wheel knob with step-by-step haptic tick feedback.
 * Dragging right increments the value; dragging left decrements it point by point.
 */
@Composable
fun HorizontalRotaryKnob(
    value: Int,
    range: IntRange,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    pixelsPerStep: Float = 22f
) {
    val context = LocalContext.current
    val view = LocalView.current
    val currentValue by rememberUpdatedState(value)
    val currentOnChange by rememberUpdatedState(onValueChange)

    var dragAccumulator by remember { mutableFloatStateOf(0f) }
    var visualPhase by remember { mutableFloatStateOf(0f) }

    fun triggerTick() {
        val performed = view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        if (!performed) {
            runCatching {
                val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    context.getSystemService(VibratorManager::class.java)?.defaultVibrator
                } else {
                    @Suppress("DEPRECATION")
                    context.getSystemService(Vibrator::class.java)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    vibrator?.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK))
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator?.vibrate(VibrationEffect.createOneShot(12L, 80))
                }
            }
        }
    }

    val isLight = com.maxdoze.app.ui.theme.LocalAppThemeMode.current == com.maxdoze.app.ui.theme.AppThemeMode.LIGHT
    val accentColor = androidx.compose.material3.MaterialTheme.colorScheme.primary
    val borderColor = androidx.compose.material3.MaterialTheme.colorScheme.outline
    val bgTopBottom = if (isLight) Color(0xFFD6E0EC) else Color(0xFF0A0C0E)
    val bgMidHigh = if (isLight) Color(0xFFF1F5FB) else Color(0xFF20242A)
    val bgMidLow = if (isLight) Color(0xFFE4ECF6) else Color(0xFF14171B)
    val tickBaseColor = if (isLight) Color(0xFF334155) else Color(0xFF9AA3AE)
    val vignetteColor = if (isLight) Color(0xCCCDD9E8) else Color(0xE608090B)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bgMidLow)
            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
            .pointerInput(range) {
                detectHorizontalDragGestures(
                    onDragStart = { dragAccumulator = 0f },
                    onDragEnd = { dragAccumulator = 0f },
                    onDragCancel = { dragAccumulator = 0f }
                ) { change, dragAmount ->
                    change.consume()
                    dragAccumulator += dragAmount
                    visualPhase += dragAmount

                    val steps = (dragAccumulator / pixelsPerStep).toInt()
                    if (steps != 0) {
                        dragAccumulator -= steps * pixelsPerStep
                        val next = (currentValue + steps).coerceIn(range.first, range.last)
                        if (next != currentValue) {
                            currentOnChange(next)
                            triggerTick()
                        }
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val centerX = w / 2f
            val spacing = 14.dp.toPx()

            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(bgTopBottom, bgMidHigh, bgMidLow, bgTopBottom)
                )
            )

            val offsetPx = ((value * spacing) + (visualPhase * 0.45f)) % spacing
            var x = offsetPx - spacing
            while (x < w + spacing) {
                val distNorm = (abs(x - centerX) / (w / 2f)).coerceIn(0f, 1f)
                val alpha = (1f - distNorm * 0.85f).coerceIn(0.08f, 0.72f)
                val tickHalf = h * (0.28f - distNorm * 0.08f)
                drawLine(
                    color = tickBaseColor.copy(alpha = alpha),
                    start = Offset(x, h / 2f - tickHalf),
                    end = Offset(x, h / 2f + tickHalf),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )
                x += spacing
            }

            drawRect(
                brush = Brush.horizontalGradient(
                    0.0f to vignetteColor,
                    0.18f to Color.Transparent,
                    0.82f to Color.Transparent,
                    1.0f to vignetteColor
                )
            )

            drawLine(
                color = accentColor.copy(alpha = 0.35f),
                start = Offset(centerX, 4.dp.toPx()),
                end = Offset(centerX, h - 4.dp.toPx()),
                strokeWidth = 7.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = accentColor,
                start = Offset(centerX, 4.dp.toPx()),
                end = Offset(centerX, h - 4.dp.toPx()),
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}
