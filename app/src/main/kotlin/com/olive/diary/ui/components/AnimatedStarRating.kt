package com.olive.diary.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.olive.diary.ui.theme.LocalOlivePalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Interactive 1-to-5 star rating row with staggered spring pop, subtle tilt, and smooth color transition.
 */
@Composable
fun AnimatedStarRatingRow(
    rating: Int,
    readOnly: Boolean,
    onRate: (Int?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalOlivePalette.current

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (star in 1..5) {
            val isFilled = star <= rating
            val scaleAnim = remember { Animatable(1f) }
            val rotationAnim = remember { Animatable(0f) }

            LaunchedEffect(rating) {
                if (isFilled) {
                    delay((star - 1) * 32L)
                    launch {
                        scaleAnim.snapTo(0.82f)
                        scaleAnim.animateTo(
                            targetValue = 1.24f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium,
                            ),
                        )
                        scaleAnim.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(140, easing = FastOutSlowInEasing),
                        )
                    }
                    launch {
                        rotationAnim.snapTo(-10f)
                        rotationAnim.animateTo(
                            targetValue = 0f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium,
                            ),
                        )
                    }
                } else {
                    scaleAnim.animateTo(1f, animationSpec = tween(120))
                    rotationAnim.animateTo(0f, animationSpec = tween(120))
                }
            }

            val tint by animateColorAsState(
                targetValue = if (isFilled) palette.primary else palette.border,
                animationSpec = tween(180),
                label = "star_tint_$star",
            )

            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .then(
                        if (!readOnly) {
                            Modifier.clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = androidx.compose.material3.ripple(bounded = true, radius = 15.dp),
                            ) {
                                val next = if (rating == star) null else star
                                onRate(next)
                            }
                        } else {
                            Modifier
                        },
                    )
                    .padding(3.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isFilled) OliveIcons.StarFilled else OliveIcons.StarOutline,
                    contentDescription = "$star star",
                    tint = tint,
                    modifier = Modifier
                        .size(20.dp)
                        .graphicsLayer {
                            scaleX = scaleAnim.value
                            scaleY = scaleAnim.value
                            rotationZ = rotationAnim.value
                        },
                )
            }
        }
    }
}
