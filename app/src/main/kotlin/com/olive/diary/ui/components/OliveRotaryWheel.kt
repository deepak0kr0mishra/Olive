package com.olive.diary.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.olive.diary.ui.theme.LocalOlivePalette
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Tactile rotating dial dialog for rating a day (1–5) inspired by Slice's circular reward wheel.
 * Supports smooth rotational dragging around the ring as well as direct number taps.
 */
@Composable
fun DayRatingWheelDialog(
    initialRating: Int?,
    onSave: (Int?) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalOlivePalette.current
    val haptic = LocalHapticFeedback.current
    var selectedRating by remember(initialRating) { mutableIntStateOf((initialRating ?: 3).coerceIn(1, 5)) }
    val targetAngleDeg = ratingToAngleDegrees(selectedRating)
    val animatedAngleDeg by animateFloatAsState(
        targetValue = targetAngleDeg,
        animationSpec = tween(140),
        label = "day_rating_wheel_angle",
    )

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = palette.background,
            border = BorderStroke(1.dp, palette.border),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Rate Today",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.ink,
                )
                Text(
                    text = "Spin the wheel or tap a score",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.mutedInk,
                )

                Box(
                    modifier = Modifier.size(224.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(
                        modifier = Modifier
                            .size(216.dp)
                            .pointerInput(Unit) {
                                detectTapGestures { pos ->
                                    val r = angleToDayRating(
                                        cx = size.width / 2f,
                                        cy = size.height / 2f,
                                        x = pos.x,
                                        y = pos.y,
                                    )
                                    if (r != selectedRating) {
                                        selectedRating = r
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                }
                            }
                            .pointerInput(Unit) {
                                detectDragGestures { change, _ ->
                                    change.consume()
                                    val r = angleToDayRating(
                                        cx = size.width / 2f,
                                        cy = size.height / 2f,
                                        x = change.position.x,
                                        y = change.position.y,
                                    )
                                    if (r != selectedRating) {
                                        selectedRating = r
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                }
                            },
                    ) {
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val radius = size.minDimension / 2f - 22.dp.toPx()
                        val trackStroke = 16.dp.toPx()
                        val topLeft = Offset(center.x - radius, center.y - radius)
                        val arcSize = Size(radius * 2f, radius * 2f)

                        // Track arc (300° sweep starting at 120°)
                        drawArc(
                            color = palette.surfaceCard,
                            startAngle = 120f,
                            sweepAngle = 300f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = trackStroke, cap = StrokeCap.Round),
                        )
                        drawArc(
                            color = palette.border,
                            startAngle = 120f,
                            sweepAngle = 300f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = 1.dp.toPx(), cap = StrokeCap.Round),
                        )

                        // Active progress sweep
                        val sweep = (animatedAngleDeg - 120f).coerceIn(0f, 300f)
                        if (sweep > 0f) {
                            drawArc(
                                color = palette.primary,
                                startAngle = 120f,
                                sweepAngle = sweep,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = trackStroke, cap = StrokeCap.Round),
                            )
                        }

                        // Dial notch ticks for 1..5
                        for (score in 1..5) {
                            val deg = ratingToAngleDegrees(score)
                            val rad = deg * (PI / 180.0)
                            val dotCenter = Offset(
                                x = center.x + (radius * cos(rad)).toFloat(),
                                y = center.y + (radius * sin(rad)).toFloat(),
                            )
                            val active = score <= selectedRating
                            drawCircle(
                                color = if (active) palette.onPrimary else palette.mutedInk.copy(alpha = 0.45f),
                                radius = if (score == selectedRating) 3.5.dp.toPx() else 2.2.dp.toPx(),
                                center = dotCenter,
                            )
                        }

                        // Draggable rotary knob
                        val knobRad = animatedAngleDeg * (PI / 180.0)
                        val knobCenter = Offset(
                            x = center.x + (radius * cos(knobRad)).toFloat(),
                            y = center.y + (radius * sin(knobRad)).toFloat(),
                        )
                        drawCircle(
                            color = palette.background,
                            radius = 13.dp.toPx(),
                            center = knobCenter,
                        )
                        drawCircle(
                            color = palette.primary,
                            radius = 10.dp.toPx(),
                            center = knobCenter,
                        )
                        drawCircle(
                            color = palette.onPrimary,
                            radius = 3.5.dp.toPx(),
                            center = knobCenter,
                        )
                    }

                    // Center readout
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "$selectedRating / 5",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.ink,
                        )
                        Text(
                            text = dayRatingLabel(selectedRating),
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.primary,
                        )
                    }
                }

                // Quick 1..5 pill selectors below dial for 1-tap accessibility
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    (1..5).forEach { score ->
                        val active = score == selectedRating
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) palette.primary else palette.surfaceCard)
                                .border(
                                    1.dp,
                                    if (active) palette.primary else palette.border,
                                    RoundedCornerShape(8.dp),
                                )
                                .clickable {
                                    selectedRating = score
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "$score★",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) palette.onPrimary else palette.ink,
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = { onSave(null) },
                        enabled = initialRating != null,
                    ) {
                        Text(
                            text = "Clear",
                            color = if (initialRating != null) palette.error else palette.border,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = onDismiss) {
                            Text("Cancel", color = palette.mutedInk)
                        }
                        Button(
                            onClick = { onSave(selectedRating) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.primary,
                                contentColor = palette.onPrimary,
                            ),
                            elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                        ) {
                            Text("Save")
                        }
                    }
                }
            }
        }
    }
}

/**
 * Continuous Slice-style rotating wheel for picking expense amounts smoothly.
 * Supports unlimited multi-turn spinning forward or backward and selectable step sizes.
 */
@Composable
fun RotaryAmountWheel(
    amount: Double,
    onAmountChange: (Double) -> Unit,
    modifier: Modifier = Modifier,
    wheelSize: Dp = 178.dp,
) {
    val palette = LocalOlivePalette.current
    val haptic = LocalHapticFeedback.current
    var stepUnit by remember { mutableIntStateOf(50) }
    var visualAngleDeg by remember { mutableFloatStateOf(-90f) }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier.size(wheelSize),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(
                modifier = Modifier
                    .size(wheelSize)
                    .pointerInput(stepUnit) {
                        var lastPointerAngle = 0f
                        var accumulatedDeg = 0f
                        var workingAmount = amount.coerceAtLeast(0.0)
                        val degreesPerNotch = 18f

                        detectDragGestures(
                            onDragStart = { startOffset ->
                                val cx = size.width / 2f
                                val cy = size.height / 2f
                                lastPointerAngle = atan2(startOffset.y - cy, startOffset.x - cx) * (180f / PI.toFloat())
                                accumulatedDeg = 0f
                                workingAmount = amount.coerceAtLeast(0.0)
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                val cx = size.width / 2f
                                val cy = size.height / 2f
                                val currentAngle = atan2(change.position.y - cy, change.position.x - cx) * (180f / PI.toFloat())
                                val delta = normalizeAngleDeltaDegrees(lastPointerAngle, currentAngle)
                                lastPointerAngle = currentAngle
                                visualAngleDeg += delta
                                accumulatedDeg += delta

                                val notches = floor(accumulatedDeg / degreesPerNotch).toInt()
                                if (notches != 0) {
                                    accumulatedDeg -= notches * degreesPerNotch
                                    val next = (workingAmount + notches * stepUnit).coerceIn(0.0, 999_999.0)
                                    if (next != workingAmount) {
                                        workingAmount = next
                                        onAmountChange(next)
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                }
                            },
                        )
                    },
            ) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val radius = size.minDimension / 2f - 18.dp.toPx()

                // Outer tactile dial ring
                drawCircle(
                    color = palette.surfaceCard,
                    radius = radius,
                    center = center,
                    style = Stroke(width = 18.dp.toPx()),
                )
                drawCircle(
                    color = palette.border,
                    radius = radius + 9.dp.toPx(),
                    center = center,
                    style = Stroke(width = 1.dp.toPx()),
                )
                drawCircle(
                    color = palette.border,
                    radius = radius - 9.dp.toPx(),
                    center = center,
                    style = Stroke(width = 1.dp.toPx()),
                )

                // 20 rotating notch markers
                for (i in 0 until 20) {
                    val deg = visualAngleDeg + i * 18f
                    val rad = deg * (PI / 180.0)
                    val innerR = radius - 5.dp.toPx()
                    val outerR = radius + 5.dp.toPx()
                    val isAccent = i % 5 == 0
                    drawLine(
                        color = if (isAccent) palette.primary else palette.mutedInk.copy(alpha = 0.4f),
                        start = Offset(
                            center.x + (innerR * cos(rad)).toFloat(),
                            center.y + (innerR * sin(rad)).toFloat(),
                        ),
                        end = Offset(
                            center.x + (outerR * cos(rad)).toFloat(),
                            center.y + (outerR * sin(rad)).toFloat(),
                        ),
                        strokeWidth = if (isAccent) 2.2.dp.toPx() else 1.2.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }

                // Active spinner thumb
                val knobRad = visualAngleDeg * (PI / 180.0)
                val knobCenter = Offset(
                    x = center.x + (radius * cos(knobRad)).toFloat(),
                    y = center.y + (radius * sin(knobRad)).toFloat(),
                )
                drawCircle(color = palette.background, radius = 11.dp.toPx(), center = knobCenter)
                drawCircle(color = palette.primary, radius = 8.5.dp.toPx(), center = knobCenter)
                drawCircle(color = palette.onPrimary, radius = 3.dp.toPx(), center = knobCenter)
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = formatDialAmount(amount),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.ink,
                )
                Text(
                    text = "Spin · ±$stepUnit",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.primary,
                )
            }
        }

        // Step selector chips for fine vs large amounts
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            listOf(10, 50, 100, 500).forEach { unit ->
                val selected = stepUnit == unit
                Text(
                    text = "×$unit",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) palette.onPrimary else palette.ink,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (selected) palette.primary else palette.surfaceCard)
                        .border(0.8.dp, if (selected) palette.primary else palette.border, RoundedCornerShape(6.dp))
                        .clickable { stepUnit = unit }
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                )
            }
        }
    }
}

internal fun ratingToAngleDegrees(rating: Int): Float {
    val clamped = rating.coerceIn(1, 5)
    return 120f + ((clamped - 1) * (300f / 4f))
}

internal fun angleToDayRating(cx: Float, cy: Float, x: Float, y: Float): Int {
    var deg = atan2(y - cy, x - cx) * (180f / PI.toFloat())
    if (deg < 0f) deg += 360f
    // Map arc starting at 120 deg sweeping clockwise 300 deg -> 1..5
    val offset = ((deg - 120f + 360f) % 360f)
    return when {
        offset in 300f..330f -> 5
        offset > 330f -> 1
        else -> (1 + ((offset / 300f) * 4f).roundToInt()).coerceIn(1, 5)
    }
}

internal fun normalizeAngleDeltaDegrees(previousDeg: Float, currentDeg: Float): Float {
    var delta = currentDeg - previousDeg
    while (delta > 180f) delta -= 360f
    while (delta < -180f) delta += 360f
    return delta
}

internal fun dayRatingLabel(rating: Int): String = when (rating) {
    1 -> "Rough day"
    2 -> "Low day"
    3 -> "Steady day"
    4 -> "Good day"
    5 -> "Great day"
    else -> "Unrated"
}

private fun formatDialAmount(amount: Double): String {
    return if (amount % 1.0 == 0.0) {
        amount.toLong().toString()
    } else {
        String.format(java.util.Locale.US, "%.2f", amount)
    }
}
