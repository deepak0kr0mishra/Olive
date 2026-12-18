package com.olive.diary.ui.secret

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.olive.diary.data.security.PinHasher
import com.olive.diary.ui.theme.LocalOlivePalette
import kotlin.math.hypot

/**
 * Interactive 3x3 Android-style lock screen dot grid enforcing a 4-dot pattern.
 */
@Composable
fun PatternLockGrid(
    onPatternCompleted: (List<Int>) -> Unit,
    onPatternIncomplete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalOlivePalette.current
    val selectedDots = remember { mutableStateListOf<Int>() }
    var currentTouch by remember { mutableStateOf<Offset?>(null) }

    val latestCompleted by rememberUpdatedState(onPatternCompleted)
    val latestIncomplete by rememberUpdatedState(onPatternIncomplete)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .pointerInput(Unit) {
                fun dotCenters(): List<Offset> {
                    val w = size.width.toFloat()
                    val h = size.height.toFloat()
                    val cols = listOf(w * 0.2f, w * 0.5f, w * 0.8f)
                    val rows = listOf(h * 0.2f, h * 0.5f, h * 0.8f)
                    return buildList(9) {
                        for (r in 0..2) {
                            for (c in 0..2) {
                                add(Offset(cols[c], rows[r]))
                            }
                        }
                    }
                }

                fun hitTestDot(pos: Offset, centers: List<Offset>): Int? {
                    val hitRadius = size.width * 0.12f
                    centers.forEachIndexed { index, center ->
                        if (hypot(pos.x - center.x, pos.y - center.y) <= hitRadius) {
                            return index
                        }
                    }
                    return null
                }

                detectDragGestures(
                    onDragStart = { startOffset ->
                        selectedDots.clear()
                        currentTouch = startOffset
                        val hit = hitTestDot(startOffset, dotCenters())
                        if (hit != null) {
                            selectedDots.add(hit)
                        }
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        val pos = change.position
                        currentTouch = pos
                        if (selectedDots.size < PinHasher.REQUIRED_PATTERN_DOTS) {
                            val hit = hitTestDot(pos, dotCenters())
                            if (hit != null && !selectedDots.contains(hit)) {
                                selectedDots.add(hit)
                            }
                        }
                    },
                    onDragEnd = {
                        currentTouch = null
                        val result = selectedDots.toList()
                        selectedDots.clear()
                        if (result.size == PinHasher.REQUIRED_PATTERN_DOTS) {
                            latestCompleted(result)
                        } else if (result.isNotEmpty()) {
                            latestIncomplete()
                        }
                    },
                    onDragCancel = {
                        currentTouch = null
                        selectedDots.clear()
                    },
                )
            },
    ) {
        val canvasWidth = size.width
        val canvasHeight = size.height
        val centers = buildList<Offset>(9) {
            val cols = listOf(canvasWidth * 0.2f, canvasWidth * 0.5f, canvasWidth * 0.8f)
            val rows = listOf(canvasHeight * 0.2f, canvasHeight * 0.5f, canvasHeight * 0.8f)
            for (r in 0..2) {
                for (c in 0..2) {
                    add(Offset(cols[c], rows[r]))
                }
            }
        }

        val lineWidth = 2.5.dp.toPx()
        // Connecting segments
        for (i in 0 until selectedDots.size - 1) {
            drawLine(
                color = palette.primary.copy(alpha = 0.75f),
                start = centers[selectedDots[i]],
                end = centers[selectedDots[i + 1]],
                strokeWidth = lineWidth,
                cap = StrokeCap.Round,
            )
        }

        // Trailing finger line while drawing (until 4th dot is reached)
        val touch = currentTouch
        if (touch != null && selectedDots.isNotEmpty() && selectedDots.size < PinHasher.REQUIRED_PATTERN_DOTS) {
            drawLine(
                color = palette.primary.copy(alpha = 0.4f),
                start = centers[selectedDots.last()],
                end = touch,
                strokeWidth = lineWidth,
                cap = StrokeCap.Round,
            )
        }

        // 9 Dots
        val outerRadius = 15.dp.toPx()
        val innerRadius = 5.5.dp.toPx()
        val ringStroke = 1.25.dp.toPx()

        centers.forEachIndexed { index, center ->
            val selected = selectedDots.contains(index)
            if (selected) {
                drawCircle(
                    color = palette.primary.copy(alpha = 0.16f),
                    radius = outerRadius,
                    center = center,
                )
                drawCircle(
                    color = palette.primary,
                    radius = outerRadius,
                    center = center,
                    style = Stroke(width = ringStroke),
                )
                drawCircle(
                    color = palette.primary,
                    radius = innerRadius + 1.5.dp.toPx(),
                    center = center,
                )
            } else {
                drawCircle(
                    color = palette.surfaceCard,
                    radius = outerRadius * 0.72f,
                    center = center,
                )
                drawCircle(
                    color = palette.border,
                    radius = outerRadius * 0.72f,
                    center = center,
                    style = Stroke(width = ringStroke),
                )
                drawCircle(
                    color = palette.mutedInk.copy(alpha = 0.65f),
                    radius = innerRadius * 0.7f,
                    center = center,
                )
            }
        }
    }
}
