package com.olive.diary.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class OliveRotaryWheelTest {

    @Test
    fun dayRatingAngle_roundTripsAcrossAllFiveScores() {
        for (score in 1..5) {
            val angleDeg = ratingToAngleDegrees(score)
            val rad = Math.toRadians(angleDeg.toDouble())
            val x = 100f + (60f * kotlin.math.cos(rad)).toFloat()
            val y = 100f + (60f * kotlin.math.sin(rad)).toFloat()
            assertEquals(score, angleToDayRating(cx = 100f, cy = 100f, x = x, y = y))
        }
    }

    @Test
    fun normalizeAngleDelta_wrapsCleanlyAcrossPiBoundary() {
        assertEquals(20f, normalizeAngleDeltaDegrees(170f, -170f), 0.01f)
        assertEquals(-20f, normalizeAngleDeltaDegrees(-170f, 170f), 0.01f)
        assertEquals(15f, normalizeAngleDeltaDegrees(30f, 45f), 0.01f)
    }
}
