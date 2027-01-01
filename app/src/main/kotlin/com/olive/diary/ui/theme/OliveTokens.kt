package com.olive.diary.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.ui.unit.dp

/** Unified spacing scale for Olive screens and cards. */
object OliveSpacing {
    val xxs = 2.dp
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 20.dp
    val xxl = 28.dp
}

/** Unified corner radii across Olive surfaces, pills, chips, and sheets. */
object OliveRadii {
    val xs = 6.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 14.dp
    val sheet = 16.dp
    val pill = 24.dp
}

/** Consistent border weights and restrained motion timings. */
object OliveMotion {
    const val FastMs = 140
    const val StandardMs = 220
    const val ChartMs = 620
    val EaseOut = FastOutSlowInEasing
    val Gentle = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
}

object OliveStroke {
    val hairline = 1.dp
    val thin = 0.75.dp
    val selected = 1.5.dp
}
