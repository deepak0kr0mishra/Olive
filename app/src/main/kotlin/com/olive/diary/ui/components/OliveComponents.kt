package com.olive.diary.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.olive.diary.ui.theme.LocalOlivePalette

@Composable
fun HairlineDivider(modifier: Modifier = Modifier) {
    val palette = LocalOlivePalette.current
    HorizontalDivider(
        modifier = modifier,
        thickness = 1.dp,
        color = palette.border,
    )
}

@Composable
fun PaperCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 10.dp,
    backgroundColor: Color? = null,
    borderColor: Color? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = LocalOlivePalette.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(cornerRadius),
        color = backgroundColor ?: palette.surfaceCard,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = BorderStroke(1.dp, borderColor ?: palette.border),
    ) {
        Column(content = content)
    }
}

@Composable
fun OliveTopBar(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val palette = LocalOlivePalette.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(palette.background)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = OliveIcons.Back,
                    contentDescription = "Back",
                    tint = palette.ink,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.mutedInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                content = actions,
            )
        }
        HairlineDivider()
    }
}

/** Circular monogram badge representing the active diary profile. */
@Composable
fun ProfileMonogramBadge(
    name: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
) {
    val palette = LocalOlivePalette.current
    val initial = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "P"
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(palette.surfaceCard)
            .border(1.dp, palette.border, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initial,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = palette.primary,
        )
    }
}

/** Subtle status badge used in editors to show "Saving..." or "Saved". */
enum class SaveStatus {
    IDLE,
    SAVING,
    SAVED,
}

@Composable
fun SaveStatusLabel(
    status: SaveStatus,
    modifier: Modifier = Modifier,
) {
    val palette = LocalOlivePalette.current
    AnimatedVisibility(
        visible = status != SaveStatus.IDLE,
        enter = fadeIn(tween(180)),
        exit = fadeOut(tween(240)),
        modifier = modifier,
    ) {
        AnimatedContent(
            targetState = status,
            transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(140)) },
            label = "save_status_transition",
        ) { target ->
            Row(
                modifier = Modifier.padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (target == SaveStatus.SAVED) {
                    Icon(
                        imageVector = OliveIcons.Check,
                        contentDescription = null,
                        tint = palette.primaryMuted,
                        modifier = Modifier.size(13.dp),
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                }
                Text(
                    text = if (target == SaveStatus.SAVING) "Saving" else "Saved",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.mutedInk,
                )
            }
        }
    }
}
