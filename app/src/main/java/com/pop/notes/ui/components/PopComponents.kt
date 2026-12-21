package com.pop.notes.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pop.notes.R
import com.pop.notes.ui.theme.PopMotion
import com.pop.notes.ui.theme.PopTheme

enum class PopButtonVariant {
    Primary,
    Secondary,
    Ghost,
    Destructive
}

@Composable
fun PopButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: PopButtonVariant = PopButtonVariant.Secondary,
    @DrawableRes iconRes: Int? = null,
    enabled: Boolean = true,
    compact: Boolean = false
) {
    val colors = PopTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 620f),
        label = "pop_btn_scale"
    )

    val targetBg = when (variant) {
        PopButtonVariant.Primary -> if (pressed) colors.textSecondary else colors.accent
        PopButtonVariant.Secondary -> if (pressed) colors.surfacePressed else colors.surfaceElevated
        PopButtonVariant.Ghost -> if (pressed) colors.surfacePressed else Color.Transparent
        PopButtonVariant.Destructive -> if (pressed) colors.statusOverdue.copy(alpha = 0.22f) else Color.Transparent
    }
    val backgroundColor by animateColorAsState(
        targetValue = targetBg,
        animationSpec = tween(durationMillis = PopMotion.microMs),
        label = "pop_btn_bg"
    )
    val contentColor = when (variant) {
        PopButtonVariant.Primary -> colors.onAccent
        PopButtonVariant.Secondary -> colors.textPrimary
        PopButtonVariant.Ghost -> colors.textSecondary
        PopButtonVariant.Destructive -> colors.statusOverdue
    }.let { if (enabled) it else it.copy(alpha = 0.42f) }

    val borderColor = when (variant) {
        PopButtonVariant.Primary -> colors.accent
        PopButtonVariant.Secondary -> colors.borderStrong
        PopButtonVariant.Ghost -> colors.borderHairline
        PopButtonVariant.Destructive -> colors.statusOverdue.copy(alpha = 0.65f)
    }.let { if (enabled) it else it.copy(alpha = 0.3f) }

    val shape = RoundedCornerShape(PopTheme.radii.sharp)
    val hPad = if (compact) 11.dp else PopTheme.spacing.lg
    val vPad = if (compact) 7.dp else 11.dp

    Row(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(backgroundColor, shape)
            .border(PopTheme.radii.borderWidth, borderColor, shape)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = hPad, vertical = vPad),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (iconRes != null) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(if (compact) 15.dp else 16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = text,
            style = if (compact) {
                PopTheme.typography.buttonLabel.copy(fontSize = PopTheme.typography.caption.fontSize)
            } else {
                PopTheme.typography.buttonLabel
            },
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun PopIconButton(
    @DrawableRes iconRes: Int,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = PopTheme.colors.textSecondary,
    bordered: Boolean = true
) {
    val colors = PopTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 640f),
        label = "pop_icon_btn_scale"
    )
    val bg by animateColorAsState(
        targetValue = if (pressed) colors.surfacePressed else Color.Transparent,
        animationSpec = tween(durationMillis = PopMotion.microMs),
        label = "pop_icon_btn_bg"
    )
    val shape = RoundedCornerShape(PopTheme.radii.sharp)

    Box(
        modifier = modifier
            .size(36.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(bg, shape)
            .then(
                if (bordered) Modifier.border(PopTheme.radii.borderWidth, colors.borderHairline, shape)
                else Modifier
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(id = iconRes),
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
fun PopCard(
    modifier: Modifier = Modifier,
    accented: Boolean = false,
    showBrackets: Boolean = false,
    onClick: (() -> Unit)? = null,
    onBoundsChanged: ((Rect) -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val colors = PopTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val shape = RoundedCornerShape(PopTheme.radii.subtle)

    val scale by animateFloatAsState(
        targetValue = if (pressed && onClick != null) 0.985f else 1f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 560f),
        label = "pop_card_scale"
    )
    val targetBg = when {
        pressed && onClick != null -> colors.surfacePressed
        accented -> colors.surfaceElevated
        else -> colors.surface
    }
    val bg by animateColorAsState(
        targetValue = targetBg,
        animationSpec = tween(durationMillis = PopMotion.microMs),
        label = "pop_card_bg"
    )
    val borderColor = if (accented) colors.borderStrong else colors.borderHairline

    Box(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(
                if (onBoundsChanged != null) {
                    Modifier.onGloballyPositioned { coords ->
                        if (coords.isAttached) {
                            onBoundsChanged(coords.boundsInRoot())
                        }
                    }
                } else Modifier
            )
            .clip(shape)
            .background(bg, shape)
            .border(PopTheme.radii.borderWidth, borderColor, shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onClick
                    )
                } else Modifier
            )
    ) {
        if (showBrackets) {
            CornerTicks(
                color = colors.textMuted.copy(alpha = 0.7f),
                modifier = Modifier.matchParentSize()
            )
        }
        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            content()
        }
    }
}

@Composable
private fun CornerTicks(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val len = 6.dp.toPx()
        val stroke = 1.dp.toPx()
        // Top-left
        drawLine(color, Offset(0f, 0f), Offset(len, 0f), stroke)
        drawLine(color, Offset(0f, 0f), Offset(0f, len), stroke)
        // Top-right
        drawLine(color, Offset(size.width, 0f), Offset(size.width - len, 0f), stroke)
        drawLine(color, Offset(size.width, 0f), Offset(size.width, len), stroke)
        // Bottom-left
        drawLine(color, Offset(0f, size.height), Offset(len, size.height), stroke)
        drawLine(color, Offset(0f, size.height), Offset(0f, size.height - len), stroke)
        // Bottom-right
        drawLine(color, Offset(size.width, size.height), Offset(size.width - len, size.height), stroke)
        drawLine(color, Offset(size.width, size.height), Offset(size.width, size.height - len), stroke)
    }
}

@Composable
fun PopBadge(
    text: String,
    modifier: Modifier = Modifier,
    textColor: Color = PopTheme.colors.badgeText,
    backgroundColor: Color = PopTheme.colors.badgeBackground,
    borderColor: Color = PopTheme.colors.borderHairline,
    @DrawableRes iconRes: Int? = null
) {
    val shape = RoundedCornerShape(PopTheme.radii.sharp)
    Row(
        modifier = modifier
            .background(backgroundColor, shape)
            .border(PopTheme.radii.borderWidth, borderColor, shape)
            .padding(horizontal = 7.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (iconRes != null) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = null,
                tint = textColor,
                modifier = Modifier.size(11.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
        }
        Text(
            text = text,
            style = PopTheme.typography.badge,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun PopDivider(
    label: String? = null,
    count: Int? = null,
    modifier: Modifier = Modifier
) {
    val colors = PopTheme.colors
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (label != null) {
            Text(
                text = label,
                style = PopTheme.typography.sectionHeader,
                color = colors.textSecondary
            )
            if (count != null) {
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = count.toString(),
                    style = PopTheme.typography.timestamp,
                    color = colors.textMuted
                )
            }
            Spacer(modifier = Modifier.width(PopTheme.spacing.sm))
        }
        Canvas(
            modifier = Modifier
                .weight(1f)
                .height(1.dp)
        ) {
            drawLine(
                color = colors.borderHairline,
                start = Offset(0f, 0f),
                end = Offset(size.width, 0f),
                strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f), 0f)
            )
        }
    }
}

@Composable
fun PopTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    label: String? = null,
    errorText: String? = null,
    singleLine: Boolean = true,
    @DrawableRes leadingIcon: Int? = null,
    textStyle: TextStyle = PopTheme.typography.bodyMedium
) {
    val colors = PopTheme.colors
    val shape = RoundedCornerShape(PopTheme.radii.sharp)
    val borderColor = if (errorText != null) colors.statusOverdue else colors.borderStrong

    Column(modifier = modifier.fillMaxWidth()) {
        if (label != null) {
            Text(
                text = label,
                style = PopTheme.typography.caption,
                color = if (errorText != null) colors.statusOverdue else colors.textSecondary
            )
            Spacer(modifier = Modifier.height(6.dp))
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surface, shape)
                .border(PopTheme.radii.borderWidth, borderColor, shape)
                .padding(horizontal = PopTheme.spacing.md, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (leadingIcon != null) {
                Icon(
                    painter = painterResource(id = leadingIcon),
                    contentDescription = null,
                    tint = colors.textMuted,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(PopTheme.spacing.sm))
            }
            Box(modifier = Modifier.weight(1f)) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = textStyle,
                        color = colors.textMuted,
                        maxLines = if (singleLine) 1 else 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = singleLine,
                    textStyle = textStyle.copy(color = colors.textPrimary),
                    cursorBrush = SolidColor(colors.accent),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (value.isNotEmpty() && singleLine) {
                Spacer(modifier = Modifier.width(PopTheme.spacing.xs))
                Icon(
                    painter = painterResource(id = R.drawable.ic_pop_close),
                    contentDescription = "Hapus teks",
                    tint = colors.textMuted,
                    modifier = Modifier
                        .size(16.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onValueChange("") }
                )
            }
        }
        if (errorText != null) {
            Spacer(modifier = Modifier.height(PopTheme.spacing.xs))
            Text(
                text = errorText,
                style = PopTheme.typography.caption,
                color = colors.statusOverdue
            )
        }
    }
}

/**
 * Primary segmented control with a smooth spring-driven sliding pill indicator
 * and subtle numeric count badges (no rigid bracket syntax).
 */
@Composable
fun PopSegmentedControl(
    leftLabel: String,
    leftCount: Int,
    rightLabel: String,
    rightCount: Int,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PopTheme.colors
    val containerShape = RoundedCornerShape(PopTheme.radii.subtle)
    val indicatorShape = RoundedCornerShape(PopTheme.radii.sharp)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(42.dp)
            .background(colors.surface, containerShape)
            .border(PopTheme.radii.borderWidth, colors.borderStrong, containerShape)
            .padding(3.dp)
    ) {
        val segmentWidth = maxWidth / 2
        val indicatorOffset by animateDpAsState(
            targetValue = if (selectedIndex == 0) 0.dp else segmentWidth,
            animationSpec = spring(
                dampingRatio = 0.82f,
                stiffness = Spring.StiffnessMediumLow
            ),
            label = "segment_slide"
        )

        Box(
            modifier = Modifier
                .offset(x = indicatorOffset)
                .width(segmentWidth)
                .fillMaxHeight()
                .background(colors.accent, indicatorShape)
        )

        Row(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
            SegmentTab(
                label = leftLabel,
                count = leftCount,
                selected = selectedIndex == 0,
                onClick = { onSelect(0) },
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
            SegmentTab(
                label = rightLabel,
                count = rightCount,
                selected = selectedIndex == 1,
                onClick = { onSelect(1) },
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
        }
    }
}

@Composable
private fun SegmentTab(
    label: String,
    count: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PopTheme.colors
    val fg by animateColorAsState(
        targetValue = if (selected) colors.onAccent else colors.textSecondary,
        animationSpec = tween(durationMillis = PopMotion.standardMs),
        label = "segment_fg"
    )
    val counterBg by animateColorAsState(
        targetValue = if (selected) colors.onAccent.copy(alpha = 0.16f) else colors.badgeBackground,
        animationSpec = tween(durationMillis = PopMotion.standardMs),
        label = "segment_counter_bg"
    )
    val counterFg by animateColorAsState(
        targetValue = if (selected) colors.onAccent.copy(alpha = 0.9f) else colors.textMuted,
        animationSpec = tween(durationMillis = PopMotion.standardMs),
        label = "segment_counter_fg"
    )

    Row(
        modifier = modifier
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = PopTheme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Text(
            text = label,
            style = PopTheme.typography.buttonLabel,
            color = fg,
            maxLines = 1
        )
        if (count > 0) {
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = count.toString(),
                style = PopTheme.typography.badge.copy(fontSize = PopTheme.typography.timestamp.fontSize),
                color = counterFg,
                modifier = Modifier
                    .background(counterBg, RoundedCornerShape(PopTheme.radii.sharp))
                    .padding(horizontal = 5.dp, vertical = 1.dp)
            )
        }
    }
}

/**
 * Compact sliding two-option filter toggle (e.g., Aktif / Arsip).
 */
@Composable
fun PopSlidingToggle(
    leftLabel: String,
    rightLabel: String,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    PopSlidingToggle(
        options = listOf(leftLabel, rightLabel),
        selectedIndex = selectedIndex,
        onSelect = onSelect,
        modifier = modifier
    )
}

/**
 * Compact sliding multi-option filter toggle (e.g., Aktif / Hari Ini / Selesai)
 * with spring-damped sliding indicator matching editorial monochrome styling.
 */
@Composable
fun PopSlidingToggle(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (options.isEmpty()) return
    val colors = PopTheme.colors
    val containerShape = RoundedCornerShape(PopTheme.radii.sharp)
    val safeIndex = selectedIndex.coerceIn(0, options.lastIndex)
    val defaultWidth = (78 * options.size).dp

    BoxWithConstraints(
        modifier = modifier
            .width(defaultWidth)
            .height(32.dp)
            .background(colors.surface, containerShape)
            .border(PopTheme.radii.borderWidth, colors.borderHairline, containerShape)
            .padding(2.dp)
    ) {
        val segmentWidth = maxWidth / options.size
        val indicatorOffset by animateDpAsState(
            targetValue = segmentWidth * safeIndex,
            animationSpec = spring(
                dampingRatio = 0.84f,
                stiffness = Spring.StiffnessMediumLow
            ),
            label = "toggle_slide"
        )

        Box(
            modifier = Modifier
                .offset(x = indicatorOffset)
                .width(segmentWidth)
                .fillMaxHeight()
                .background(colors.surfaceElevated, containerShape)
                .border(PopTheme.radii.borderWidth, colors.borderStrong, containerShape)
        )

        Row(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
            options.forEachIndexed { index, label ->
                ToggleOption(
                    label = label,
                    selected = safeIndex == index,
                    onClick = { onSelect(index) },
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
            }
        }
    }
}

@Composable
private fun ToggleOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PopTheme.colors
    val fg by animateColorAsState(
        targetValue = if (selected) colors.textPrimary else colors.textMuted,
        animationSpec = tween(durationMillis = PopMotion.standardMs),
        label = "toggle_fg"
    )
    Box(
        modifier = modifier
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = PopTheme.typography.caption.copy(
                fontWeight = if (selected) PopTheme.typography.sectionHeader.fontWeight else PopTheme.typography.caption.fontWeight
            ),
            color = fg,
            maxLines = 1
        )
    }
}
