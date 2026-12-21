package com.pop.notes.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pop.notes.ui.theme.PopTheme

/**
 * Reusable dense halftone ASCII renderer with character-density opacity hierarchy
 * and a lightweight GPU-only ambient breathing animation.
 * All colors come strictly from [PopTheme.colors] (animated smoothly across Dark/Light mode).
 */
@Composable
fun DenseAsciiArt(
    lines: List<String>,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 9.5.sp,
    animateAmbient: Boolean = true,
    baseAlpha: Float = 1f,
    revealOnMount: Boolean = false
) {
    val colors = PopTheme.colors

    // One-shot top-to-bottom dot-matrix print reveal (~460ms), keyed on lines so it never replays on recomposition.
    val revealProgress = remember(lines, revealOnMount) {
        Animatable(if (revealOnMount) 0f else 1f)
    }
    LaunchedEffect(lines, revealOnMount) {
        if (revealOnMount && revealProgress.value < 1f) {
            revealProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 460, easing = FastOutSlowInEasing)
            )
        }
    }

    val breathAlpha = if (animateAmbient) {
        val infinite = rememberInfiniteTransition(label = "dense_ascii_ambient")
        val anim by infinite.animateFloat(
            initialValue = 0.86f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "dense_ascii_breath"
        )
        anim
    } else {
        1f
    }

    val coreColor = colors.textPrimary.copy(alpha = 0.96f * baseAlpha)
    val midColor = colors.textPrimary.copy(alpha = 0.64f * baseAlpha)
    val softColor = colors.textSecondary.copy(alpha = 0.46f * baseAlpha)
    val mistColor = colors.textMuted.copy(alpha = 0.34f * baseAlpha)

    val styledText = remember(lines, coreColor, midColor, softColor, mistColor) {
        buildAnnotatedString {
            lines.forEachIndexed { rowIdx, line ->
                if (rowIdx > 0) append('\n')
                var runStart = 0
                var runTier = -1

                fun flushRun(end: Int, tier: Int) {
                    if (end <= runStart) return
                    val color: Color? = when (tier) {
                        3 -> coreColor
                        2 -> midColor
                        1 -> softColor
                        0 -> mistColor
                        else -> null
                    }
                    val startOffset = length
                    append(line, runStart, end)
                    if (color != null) {
                        addStyle(SpanStyle(color = color), startOffset, startOffset + (end - runStart))
                    }
                }

                for (i in line.indices) {
                    val tier = charDensityTier(line[i])
                    if (tier != runTier) {
                        flushRun(i, runTier)
                        runStart = i
                        runTier = tier
                    }
                }
                flushRun(line.length, runTier)
            }
        }
    }

    val revealValue = revealProgress.value
    val revealModifier = if (revealOnMount && revealValue < 0.999f) {
        Modifier
            .graphicsLayer {
                alpha = breathAlpha
                compositingStrategy = CompositingStrategy.Offscreen
            }
            .drawWithContent {
                drawContent()
                val edge = (revealValue * 1.25f).coerceIn(0f, 1.25f)
                val featherStart = (edge - 0.25f).coerceIn(0f, 1f)
                val featherEnd = edge.coerceIn(0.01f, 1f)
                drawRect(
                    brush = Brush.verticalGradient(
                        0f to Color.White,
                        featherStart to Color.White,
                        featherEnd to Color.Transparent,
                        1f to Color.Transparent
                    ),
                    blendMode = BlendMode.DstIn
                )
            }
    } else {
        Modifier.graphicsLayer { alpha = breathAlpha }
    }

    Text(
        text = styledText,
        style = TextStyle(
            fontFamily = FontFamily.Monospace,
            fontSize = fontSize,
            lineHeight = fontSize * 0.90f,
            letterSpacing = (-0.45).sp
        ),
        softWrap = false,
        overflow = TextOverflow.Clip,
        modifier = modifier.then(revealModifier)
    )
}

private fun charDensityTier(ch: Char): Int = when (ch) {
    ' ', '\t' -> -1
    '@', '#', '%', 'M', 'W', 'B', '█', '▓' -> 3
    '&', '$', '8', '0', 'X', 'O', '=', '+', '*', '▒' -> 2
    '-', '~', ':', ';', '░' -> 1
    else -> 0
}

/**
 * Curated sculptural Dense Halftone ASCII silhouettes (~24–28 cols × 13–15 rows).
 */
object PopDenseAsciiArt {

    /** Classic halftone bell silhouette with distinct top loop, curved dome, flared rim, and clapper. */
    val EMPTY_REMINDERS: List<String> = listOf(
        "·  .       :@@:       .  ·",
        "          +@::@+          ",
        "          :@@@@:          ",
        "       .:+%@@@@%+:        ",
        "      :+%###@@###%+:      ",
        "     :+%%##@@@@##%%+:     ",
        "     :%%%##@@@@##%%%:     ",
        "     :%%%%######%%%%:     ",
        "    :+%%%%%####%%%%%+:    ",
        "    +%%%%%%####%%%%%%+    ",
        "   +%@@@@@@####@@@@@@%+   ",
        "  :@@@@@@@@@@@@@@@@@@@@:  ",
        "   ·:=+====+@@+====+=:·   ",
        "      .   .+@@+.   .      "
    )

    /** Editorial note sheet silhouette with folded corner and emerging 4-point spark. */
    val EMPTY_NOTES: List<String> = listOf(
        "·  .              ::  .  ·",
        "                 +%@%+    ",
        "   .::::::::::::.  ::     ",
        "   :@@@@@@@@@@@@#+.       ",
        "   :@@%%%%%%%%%%@#%+:     ",
        "   :@@%*++==++*#@%%@+:    ",
        "   :@@#%%%%%%%%%@@@@@:    ",
        "   :@@#*++++++++==+@@:    ",
        "   :@@#%%%%%%%%%%+=@@:    ",
        "   :@@#*++++++++++=@@:    ",
        "   :@@#%%%%%%*====+@@:    ",
        "   :@@#+++++++++++=@@:    ",
        "   :@@@@@@@@@@@@@@@@@:    ",
        "·  .:::::::::::::::::.  · "
    )

    /** Sculptural minimalist archive box / folder silhouette. */
    val EMPTY_ARCHIVE: List<String> = listOf(
        "·  .                  .  ·",
        "   .::::::::.             ",
        "  :+%@@@@@@%+:            ",
        "  :@@@@@@@@@@%=:::::::::. ",
        "  :@@@@@@@@@@@@@@@@@@@@@: ",
        "  :@@@@@@@@@@@@@@@@@@@@@: ",
        "  :@@%%%%%%#%#%%%%%%%%@@: ",
        "  :@@%++++*@@@@*+++++%@@: ",
        "  :@@%====+%@@%+=====%@@: ",
        "  :@@%%%%%%%%%%%%%%%%%@@: ",
        "  :@@#================@@: ",
        "  :@@@@@@@@@@@@@@@@@@@@@: ",
        "   :::::::::::::::::::::  ",
        "·  .                  .  ·"
    )

    /** Soft dense halftone magnifying lens silhouette. */
    val EMPTY_SEARCH: List<String> = listOf(
        "·  .     .::::::.     .  ·",
        "      .:+%@@@@@@%+:       ",
        "     :+%@#+=::=+#@%+:     ",
        "    :+%@+  .  .  +@%+:    ",
        "    :@@+   .::.   +@@:    ",
        "    :@@+   .::.   +@@:    ",
        "    :+%@+  .  .  +@%+:    ",
        "     :+%@#+=::=+#@%+:     ",
        "      .:+%@@@@@@%+%@%:    ",
        "         .:::::.  +%@@%:  ",
        "                   +%@@%: ",
        "·  .                 :%+· "
    )

    /** Calm dense halftone check emblem for empty Completed Reminders filter. */
    val EMPTY_COMPLETED: List<String> = listOf(
        "·  .     .::::::::.     .  ·",
        "      .:+%%######%%+:.      ",
        "    .:+%%#+=::::=+#%%+:.    ",
        "   .:%%+:          :+%%:.   ",
        "   :%%+          .:+  +%%:  ",
        "   :%%:        :+%@@+ :%%:  ",
        "   :%%:  :+: .+%@@@+: :%%:  ",
        "   :%%+ :+%@+%@@@+:   +%%:  ",
        "   .:%%+: +@@@@+:   :+%%:.  ",
        "    .:+%%#+:+%+: .=#%%+:.   ",
        "      .:+%%######%%+:.      ",
        "·  .     .::::::::.     .  ·"
    )

    /** Atmospheric 4-point POP halftone spark & radial shimmer wave for Splash backdrop. */
    val SPLASH_HALFTONE_BACKDROP: List<String> = listOf(
        "·  .  :      ·        +        ·      :  .  ·",
        "   .        .        :+:        .        .   ",
        "      .  ·     .    :+%+:    .     ·  .      ",
        "  .        :       :+###+:       :        .  ",
        "     ·     .    .:+%#####%+: .    .     ·    ",
        "  :     .    .:+%%###@@@###%%+:.    .     :  ",
        "·   .  :  .:+%%###@@@@@@@@@###%%+:.  :  .   ·",
        "+:=+==+===+%####@@@@#####@@@@####%+=+===+==:+",
        "·   .  :  .:+%%###@@@@@@@@@###%%+:.  :  .   ·",
        "  :     .    .:+%%###@@@###%%+:.    .     :  ",
        "     ·     .    .:+%#####%+: .    .     ·    ",
        "  .        :       :+###+:       :        .  ",
        "      .  ·     .    :+%+:    .     ·  .      ",
        "   .        .        :+:        .        .   ",
        "·  .  :      ·        +        ·      :  .  ·"
    )
}

/**
 * Geometric 25×7 monochrome halftone dot-matrix wordmark for "POP".
 * Uses Canvas and animated [PopTheme.colors] so it seamlessly crossfades on Dark/Light toggle
 * and stays razor sharp from 22dp in the header up to 48dp+ on the splash screen.
 */
private val POP_LOGO_MATRIX: Array<String> = arrayOf(
    "3333320001333331000333332",
    "3300233003300033000330023",
    "3300033003300033000330003",
    "3333320003300033000333332",
    "3300000003300033000330000",
    "3300000003300033000330000",
    "3300000001333331000330000"
)

@Composable
fun PopAsciiLogo(
    modifier: Modifier = Modifier,
    height: Dp = 24.dp
) {
    val colors = PopTheme.colors
    val rows = POP_LOGO_MATRIX.size
    val cols = POP_LOGO_MATRIX[0].length
    val width = height * (cols.toFloat() / rows.toFloat())

    Canvas(
        modifier = modifier
            .width(width)
            .height(height)
            .semantics { contentDescription = "POP" }
    ) {
        val cellW = size.width / cols
        val cellH = size.height / rows
        val cellSize = minOf(cellW, cellH)

        val coreColor = colors.textPrimary
        val midColor = colors.textPrimary.copy(alpha = 0.78f)
        val softColor = colors.textMuted.copy(alpha = 0.48f)

        for (r in 0 until rows) {
            val rowStr = POP_LOGO_MATRIX[r]
            for (c in 0 until cols) {
                val level = rowStr[c] - '0'
                if (level <= 0) continue

                val cx = (c + 0.5f) * cellW
                val cy = (r + 0.5f) * cellH

                when (level) {
                    3 -> {
                        val boxSize = cellSize * 0.80f
                        drawRoundRect(
                            color = coreColor,
                            topLeft = Offset(cx - boxSize * 0.5f, cy - boxSize * 0.5f),
                            size = Size(boxSize, boxSize),
                            cornerRadius = CornerRadius(cellSize * 0.16f, cellSize * 0.16f)
                        )
                    }
                    2 -> {
                        drawCircle(
                            color = midColor,
                            radius = cellSize * 0.34f,
                            center = Offset(cx, cy)
                        )
                    }
                    else -> {
                        drawCircle(
                            color = softColor,
                            radius = cellSize * 0.22f,
                            center = Offset(cx, cy)
                        )
                    }
                }
            }
        }
    }
}
