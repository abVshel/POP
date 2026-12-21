package com.pop.notes.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pop.notes.R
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

    val backgroundColor = when (variant) {
        PopButtonVariant.Primary -> if (pressed) colors.textSecondary else colors.accent
        PopButtonVariant.Secondary -> if (pressed) colors.surfacePressed else colors.surfaceElevated
        PopButtonVariant.Ghost -> if (pressed) colors.surfacePressed else Color.Transparent
        PopButtonVariant.Destructive -> if (pressed) colors.statusOverdue.copy(alpha = 0.25f) else Color.Transparent
    }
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
        PopButtonVariant.Destructive -> colors.statusOverdue.copy(alpha = 0.7f)
    }.let { if (enabled) it else it.copy(alpha = 0.3f) }

    val shape = RoundedCornerShape(PopTheme.radii.sharp)
    val hPad = if (compact) PopTheme.spacing.sm else PopTheme.spacing.md
    val vPad = if (compact) 6.dp else 10.dp

    Row(
        modifier = modifier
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
                modifier = Modifier.size(if (compact) 14.dp else 16.dp)
            )
            Spacer(modifier = Modifier.width(PopTheme.spacing.xs))
        }
        Text(
            text = text.uppercase(),
            style = PopTheme.typography.buttonLabel.copy(
                fontSize = if (compact) PopTheme.typography.badge.fontSize else PopTheme.typography.buttonLabel.fontSize
            ),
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
    val shape = RoundedCornerShape(PopTheme.radii.sharp)

    Box(
        modifier = modifier
            .size(36.dp)
            .clip(shape)
            .background(if (pressed) colors.surfacePressed else Color.Transparent, shape)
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
    val shape = RoundedCornerShape(PopTheme.radii.sharp)

    val bg = when {
        pressed && onClick != null -> colors.surfacePressed
        accented -> colors.surfaceElevated
        else -> colors.surface
    }
    val borderColor = if (accented) colors.borderStrong else colors.borderHairline

    Box(
        modifier = modifier
            .fillMaxWidth()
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
                color = colors.textMuted,
                modifier = Modifier.matchParentSize()
            )
        }
        Box(modifier = Modifier.padding(PopTheme.spacing.md)) {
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
        val stroke = 1.2.dp.toPx()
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
    bracketed: Boolean = false
) {
    val label = if (bracketed) "[$text]" else text
    val shape = RoundedCornerShape(PopTheme.radii.sharp)
    Text(
        text = label.uppercase(),
        style = PopTheme.typography.badge,
        color = textColor,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .background(backgroundColor, shape)
            .border(PopTheme.radii.borderWidth, borderColor, shape)
            .padding(horizontal = 6.dp, vertical = 3.dp)
    )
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
                text = "── ${label.uppercase()}",
                style = PopTheme.typography.sectionHeader,
                color = colors.textMuted
            )
            if (count != null) {
                Spacer(modifier = Modifier.width(PopTheme.spacing.xs))
                Text(
                    text = "[${count.toString().padStart(2, '0')}]",
                    style = PopTheme.typography.sectionHeader,
                    color = colors.textSecondary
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
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f), 0f)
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
                text = label.uppercase(),
                style = PopTheme.typography.sectionHeader,
                color = if (errorText != null) colors.statusOverdue else colors.textMuted
            )
            Spacer(modifier = Modifier.height(PopTheme.spacing.xs))
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surface, shape)
                .border(PopTheme.radii.borderWidth, borderColor, shape)
                .padding(horizontal = PopTheme.spacing.md, vertical = 10.dp),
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
                text = "[!] $errorText",
                style = PopTheme.typography.timestamp,
                color = colors.statusOverdue
            )
        }
    }
}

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
    val shape = RoundedCornerShape(PopTheme.radii.sharp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.surface, shape)
            .border(PopTheme.radii.borderWidth, colors.borderStrong, shape)
            .padding(2.dp)
    ) {
        SegmentTab(
            label = leftLabel,
            count = leftCount,
            selected = selectedIndex == 0,
            onClick = { onSelect(0) },
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(2.dp))
        SegmentTab(
            label = rightLabel,
            count = rightCount,
            selected = selectedIndex == 1,
            onClick = { onSelect(1) },
            modifier = Modifier.weight(1f)
        )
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
    val shape = RoundedCornerShape(PopTheme.radii.sharp)
    val bg = if (selected) colors.accent else Color.Transparent
    val fg = if (selected) colors.onAccent else colors.textSecondary
    val counterColor = if (selected) colors.onAccent.copy(alpha = 0.72f) else colors.textMuted

    Row(
        modifier = modifier
            .clip(shape)
            .background(bg, shape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(vertical = 9.dp, horizontal = PopTheme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Text(
            text = label.uppercase(),
            style = PopTheme.typography.buttonLabel,
            color = fg,
            maxLines = 1
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = "[${count.toString().padStart(2, '0')}]",
            style = PopTheme.typography.badge,
            color = counterColor
        )
    }
}
