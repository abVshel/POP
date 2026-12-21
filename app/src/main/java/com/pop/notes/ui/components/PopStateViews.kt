package com.pop.notes.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pop.notes.R
import com.pop.notes.ui.theme.PopTheme

@Composable
fun PopLoadingState(
    message: String = "Memuat catatan…",
    modifier: Modifier = Modifier
) {
    val colors = PopTheme.colors
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = PopTheme.spacing.xxl, horizontal = PopTheme.spacing.lg),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 260.dp)
                .dottedEditorialFrame(colors.borderStrong)
                .padding(horizontal = PopTheme.spacing.xl, vertical = PopTheme.spacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            PopAsciiSpinner(color = colors.textPrimary)
            Spacer(modifier = Modifier.height(PopTheme.spacing.md))
            Text(
                text = message,
                style = PopTheme.typography.bodyMedium,
                color = colors.textSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun PopEmptyState(
    asciiLines: List<String>,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val colors = PopTheme.colors
    val shape = RoundedCornerShape(PopTheme.radii.subtle)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = PopTheme.spacing.xl, horizontal = PopTheme.spacing.xs),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 320.dp)
                .background(colors.surface.copy(alpha = 0.78f), shape)
                .dottedEditorialFrame(colors.borderStrong)
                .padding(horizontal = PopTheme.spacing.lg, vertical = PopTheme.spacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            DenseAsciiArt(
                lines = asciiLines,
                fontSize = 9.5.sp,
                revealOnMount = true
            )
            Spacer(modifier = Modifier.height(PopTheme.spacing.xl))
            Text(
                text = title,
                style = PopTheme.typography.noteTitle,
                color = colors.textPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = PopTheme.typography.bodyMedium,
                color = colors.textMuted,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(PopTheme.spacing.lg))
                PopButton(
                    text = actionLabel,
                    iconRes = R.drawable.ic_pop_add,
                    variant = PopButtonVariant.Primary,
                    onClick = onAction
                )
            }
        }
    }
}

@Composable
fun PopErrorState(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    shakeTrigger: Int = 1
) {
    val colors = PopTheme.colors
    val shape = RoundedCornerShape(PopTheme.radii.subtle)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(PopTheme.spacing.lg),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .popErrorShake(shakeTrigger)
                .background(colors.surface, shape)
                .border(PopTheme.radii.borderWidth, colors.statusOverdue, shape)
                .padding(PopTheme.spacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(PopTheme.spacing.sm)
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_pop_warning),
                contentDescription = null,
                tint = colors.statusOverdue,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = "Ada sedikit kendala",
                style = PopTheme.typography.noteTitle,
                color = colors.statusOverdue
            )
            Text(
                text = message,
                style = PopTheme.typography.bodyMedium,
                color = colors.textSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(PopTheme.spacing.xs))
            PopButton(
                text = "Coba Lagi",
                variant = PopButtonVariant.Destructive,
                onClick = onRetry
            )
        }
    }
}

@Composable
fun PopFeedbackBanner(
    message: String,
    isError: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PopTheme.colors
    val shape = RoundedCornerShape(PopTheme.radii.subtle)
    val accent = if (isError) colors.statusOverdue else colors.statusDone
    val prefix = if (isError) "!" else "✓"

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.surfaceElevated, shape)
            .border(PopTheme.radii.borderWidth, accent, shape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = prefix,
            style = PopTheme.typography.codeLine,
            color = accent
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = message,
            style = PopTheme.typography.caption,
            color = colors.textPrimary,
            modifier = Modifier.weight(1f)
        )
        Icon(
            painter = painterResource(id = R.drawable.ic_pop_close),
            contentDescription = "Tutup pesan",
            tint = colors.textMuted,
            modifier = Modifier.size(14.dp)
        )
    }
}

private fun Modifier.dottedEditorialFrame(color: Color): Modifier = this.drawBehind {
    val strokeWidth = 1.dp.toPx()
    drawRoundRect(
        color = color,
        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
        style = Stroke(
            width = strokeWidth,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 7f), 0f)
        )
    )
}
