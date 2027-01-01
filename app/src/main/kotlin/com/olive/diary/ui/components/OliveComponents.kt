package com.olive.diary.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.olive.diary.ui.theme.LocalOlivePalette
import com.olive.diary.ui.theme.OliveMotion
import com.olive.diary.ui.theme.OliveRadii
import com.olive.diary.ui.theme.OliveSpacing
import com.olive.diary.ui.theme.OliveStroke

@Composable
fun HairlineDivider(modifier: Modifier = Modifier) {
    val palette = LocalOlivePalette.current
    HorizontalDivider(
        modifier = modifier,
        thickness = OliveStroke.hairline,
        color = palette.border,
    )
}

@Composable
fun PaperCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = OliveRadii.lg,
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
        border = BorderStroke(OliveStroke.hairline, borderColor ?: palette.border),
    ) {
        Column(content = content)
    }
}

/** Shared section heading with optional subtitle and trailing action link. */
@Composable
fun OliveSectionHeader(
    title: String,
    subtitle: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val palette = LocalOlivePalette.current
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = palette.ink,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.mutedInk,
                )
            }
        }
        if (!actionLabel.isNullOrBlank() && onAction != null) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelMedium,
                color = palette.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(OliveRadii.xs))
                    .clickable(onClick = onAction)
                    .padding(horizontal = OliveSpacing.sm, vertical = OliveSpacing.xs),
            )
        }
    }
}

/** Unified segmented control across Olive tabs (Statistics, Habits/Goals, etc.). */
@Composable
fun OliveSegmentedTabs(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalOlivePalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(OliveRadii.md))
            .background(palette.surfaceCard)
            .border(OliveStroke.hairline, palette.border, RoundedCornerShape(OliveRadii.md))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        options.forEachIndexed { idx, label ->
            val selected = idx == selectedIndex
            val bg by animateColorAsState(
                targetValue = if (selected) palette.primary else Color.Transparent,
                animationSpec = tween(OliveMotion.FastMs, easing = OliveMotion.EaseOut),
                label = "seg_bg_$label",
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(OliveRadii.sm))
                    .background(bg)
                    .clickable { onSelect(idx) }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                    color = if (selected) palette.onPrimary else palette.mutedInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Restrained primary/secondary pill/rectangle action button with subtle tactile press feedback. */
@Composable
fun OliveActionButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = true,
    enabled: Boolean = true,
) {
    val palette = LocalOlivePalette.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = tween(OliveMotion.FastMs, easing = OliveMotion.EaseOut),
        label = "olive_btn_scale",
    )
    if (primary) {
        Button(
            onClick = onClick,
            enabled = enabled,
            interactionSource = interaction,
            modifier = modifier.graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
            shape = RoundedCornerShape(OliveRadii.md),
            colors = ButtonDefaults.buttonColors(
                containerColor = palette.primary,
                contentColor = palette.onPrimary,
            ),
            elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
            contentPadding = PaddingValues(horizontal = OliveSpacing.xl, vertical = OliveSpacing.md),
        ) {
            Text(text = label, style = MaterialTheme.typography.labelLarge)
        }
    } else {
        OutlinedButton(
            onClick = onClick,
            enabled = enabled,
            interactionSource = interaction,
            modifier = modifier.graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
            shape = RoundedCornerShape(OliveRadii.md),
            border = BorderStroke(OliveStroke.hairline, palette.border),
            contentPadding = PaddingValues(horizontal = OliveSpacing.lg, vertical = OliveSpacing.md),
        ) {
            Text(text = label, style = MaterialTheme.typography.labelLarge, color = palette.ink)
        }
    }
}

/** Centered calm empty state card shared across Habits, Goals, Pages, Search, and Reminders. */
@Composable
fun OliveEmptyState(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val palette = LocalOlivePalette.current
    PaperCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = OliveSpacing.xl, vertical = OliveSpacing.xxl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(OliveSpacing.md),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(palette.background)
                    .border(OliveStroke.hairline, palette.border, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = palette.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = palette.ink,
                textAlign = TextAlign.Center,
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = palette.mutedInk,
                textAlign = TextAlign.Center,
            )
            if (!actionLabel.isNullOrBlank() && onAction != null) {
                Spacer(modifier = Modifier.height(OliveSpacing.xxs))
                OliveActionButton(label = actionLabel, onClick = onAction)
            }
        }
    }
}

/** Top-level persistent bottom navigation tabs across Olive. */
enum class OliveBottomDestination(
    val label: String,
) {
    HOME("Home"),
    JOURNAL("Journal"),
    TRACKERS("Habits"),
    STATS("Stats"),
    SETTINGS("Settings"),
}

/** Minimal rounded search input field used consistently in Search and Journal filtering. */
@Composable
fun OliveSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    val palette = LocalOlivePalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(OliveRadii.md))
            .background(palette.surfaceCard)
            .border(OliveStroke.thin, palette.border.copy(alpha = 0.7f), RoundedCornerShape(OliveRadii.md))
            .padding(horizontal = OliveSpacing.md, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = OliveIcons.Search,
            contentDescription = null,
            tint = palette.mutedInk,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(OliveSpacing.sm))
        Box(modifier = Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.mutedInk.copy(alpha = 0.75f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.ink),
                cursorBrush = SolidColor(palette.primary),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (query.isNotEmpty()) {
            Spacer(modifier = Modifier.width(OliveSpacing.xs))
            Text(
                text = "Clear",
                style = MaterialTheme.typography.labelSmall,
                color = palette.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(OliveRadii.xs))
                    .clickable { onQueryChange("") }
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
    }
}

/** Refined list item row with optional icon tile, primary/secondary labels, and trailing slot. */
@Composable
fun OliveListItem(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leadingIcon: ImageVector? = null,
    trailingText: String? = null,
    showChevron: Boolean = false,
) {
    val palette = LocalOlivePalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = OliveSpacing.lg, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingIcon != null) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(OliveRadii.sm))
                    .background(palette.accentTint),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = palette.primary,
                    modifier = Modifier.size(17.dp),
                )
            }
            Spacer(modifier = Modifier.width(OliveSpacing.md))
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = palette.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.mutedInk,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (!trailingText.isNullOrBlank()) {
            Text(
                text = trailingText,
                style = MaterialTheme.typography.labelMedium,
                color = palette.primary,
                modifier = Modifier.padding(start = OliveSpacing.sm),
            )
        }
        if (showChevron) {
            Spacer(modifier = Modifier.width(OliveSpacing.xs))
            Icon(
                imageVector = OliveIcons.ChevronRight,
                contentDescription = null,
                tint = palette.mutedInk,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
fun OliveBottomBar(
    current: OliveBottomDestination,
    onSelect: (OliveBottomDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalOlivePalette.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(palette.background)
            .navigationBarsPadding(),
    ) {
        HairlineDivider()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp)
                .padding(horizontal = OliveSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceAround,
        ) {
            OliveBottomDestination.entries.forEach { dest ->
                val selected = dest == current
                val iconVector = when (dest) {
                    OliveBottomDestination.HOME -> OliveIcons.Home
                    OliveBottomDestination.JOURNAL -> OliveIcons.Book
                    OliveBottomDestination.TRACKERS -> OliveIcons.Target
                    OliveBottomDestination.STATS -> OliveIcons.StatsChart
                    OliveBottomDestination.SETTINGS -> OliveIcons.Settings
                }
                val tint by animateColorAsState(
                    targetValue = if (selected) palette.primary else palette.mutedInk,
                    animationSpec = tween(OliveMotion.FastMs),
                    label = "nav_tint_${dest.name}",
                )
                val pillBg by animateColorAsState(
                    targetValue = if (selected) palette.primary.copy(alpha = 0.13f) else Color.Transparent,
                    animationSpec = tween(OliveMotion.FastMs),
                    label = "nav_bg_${dest.name}",
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(OliveRadii.md))
                        .clickable { onSelect(dest) }
                        .padding(vertical = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(OliveRadii.pill))
                            .background(pillBg)
                            .padding(horizontal = 14.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = iconVector,
                            contentDescription = dest.label,
                            tint = tint,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Text(
                        text = dest.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                        color = tint,
                        maxLines = 1,
                    )
                }
            }
        }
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
