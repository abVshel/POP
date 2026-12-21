package com.pop.notes.ui.components

import android.graphics.BitmapFactory
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pop.notes.R
import com.pop.notes.ui.theme.PopMotion
import com.pop.notes.ui.theme.PopTheme
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Lightweight dot-matrix + subtle tileable paper grain backdrop inspired by editorial ASCII print.
 * Decodes the raster grain PNG once and smoothly crossfades opacities on Dark/Light theme switch.
 */
@Composable
fun PopDotMatrixBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val colors = PopTheme.colors
    val context = LocalContext.current
    val dotAlpha by animateFloatAsState(
        targetValue = if (colors.isDark) 0.40f else 0.52f,
        animationSpec = tween(durationMillis = PopMotion.themeTransitionMs, easing = FastOutSlowInEasing),
        label = "backdrop_dot_alpha"
    )
    val grainAlpha by animateFloatAsState(
        targetValue = if (colors.isDark) 0.50f else 0.36f,
        animationSpec = tween(durationMillis = PopMotion.themeTransitionMs, easing = FastOutSlowInEasing),
        label = "backdrop_grain_alpha"
    )
    val grainBrush = remember(context) {
        runCatching {
            val bitmap = BitmapFactory.decodeResource(context.resources, R.drawable.bg_paper_grain)
                ?: return@runCatching null
            ShaderBrush(
                ImageShader(
                    image = bitmap.asImageBitmap(),
                    tileModeX = TileMode.Repeated,
                    tileModeY = TileMode.Repeated
                )
            )
        }.getOrNull()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stepPx = 18.dp.toPx()
            val dotRadius = 0.9.dp.toPx()
            val dotColor = colors.dotGrid.copy(alpha = dotAlpha)

            var y = stepPx * 0.5f
            while (y < size.height) {
                var x = stepPx * 0.5f
                while (x < size.width) {
                    drawCircle(
                        color = dotColor,
                        radius = dotRadius,
                        center = Offset(x, y)
                    )
                    x += stepPx
                }
                y += stepPx
            }

            if (grainBrush != null) {
                drawRect(
                    brush = grainBrush,
                    alpha = grainAlpha
                )
            }
        }
        content()
    }
}

private val ASCII_DECAY_STEPS = charArrayOf('#', '+', ':', '.', ' ')

internal data class AsciiParticle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var ageMs: Float,
    val delayMs: Float,
    val maxLifeMs: Float,
    val sizeSp: Float,
    val startTier: Int,
    val isAccent: Boolean
)

@Stable
class AsciiDisintegrationController {
    internal val particles = mutableStateListOf<AsciiParticle>()
    private var burstVersion by mutableIntStateOf(0)
    internal val version: Int get() = burstVersion

    fun triggerBurst(boundsInRoot: Rect?, count: Int = 48) {
        if (boundsInRoot == null || boundsInRoot.isEmpty) return
        val rng = Random(System.nanoTime())
        val safeCount = count.coerceIn(20, 68)

        // Distribute particles evenly on a jittered grid so the whole card dissolves smoothly.
        val aspect = (boundsInRoot.width / boundsInRoot.height.coerceAtLeast(1f)).coerceIn(0.6f, 4.5f)
        val cols = ceil(sqrt(safeCount * aspect)).toInt().coerceAtLeast(4)
        val rows = ceil(safeCount / cols.toFloat()).toInt().coerceAtLeast(2)

        for (r in 0 until rows) {
            for (c in 0 until cols) {
                if (particles.size >= 140) break
                val fx = ((c + 0.2f + rng.nextFloat() * 0.6f) / cols).coerceIn(0.02f, 0.98f)
                val fy = ((r + 0.2f + rng.nextFloat() * 0.6f) / rows).coerceIn(0.02f, 0.98f)
                val startX = boundsInRoot.left + boundsInRoot.width * fx
                val startY = boundsInRoot.top + boundsInRoot.height * fy
                val horizontalDrift = (fx - 0.5f) * 95f + (rng.nextFloat() - 0.5f) * 52f
                val verticalDrift = -(38f + rng.nextFloat() * 115f)
                val diagonalWave = (fx * 0.55f + fy * 0.45f) * 65f
                val life = PopMotion.disintegrationMs * (0.85f + rng.nextFloat() * 0.22f)
                val startTier = if (rng.nextFloat() < 0.72f) 0 else 1

                particles.add(
                    AsciiParticle(
                        x = startX,
                        y = startY,
                        vx = horizontalDrift,
                        vy = verticalDrift,
                        ageMs = 0f,
                        delayMs = diagonalWave,
                        maxLifeMs = life,
                        sizeSp = 10.5f + rng.nextFloat() * 3.5f,
                        startTier = startTier,
                        isAccent = (r + c) % 2 == 0
                    )
                )
            }
        }
        burstVersion++
    }

    /**
     * Lighter ~350ms dissolve/reassemble variation for archiving or restoring notes.
     * Archiving drifts softly downward/inward; restoring lifts softly upward.
     */
    fun triggerArchiveTransition(boundsInRoot: Rect?, isRestoring: Boolean) {
        if (boundsInRoot == null || boundsInRoot.isEmpty) return
        val rng = Random(System.nanoTime())
        val safeCount = 36
        val aspect = (boundsInRoot.width / boundsInRoot.height.coerceAtLeast(1f)).coerceIn(0.6f, 4.5f)
        val cols = ceil(sqrt(safeCount * aspect)).toInt().coerceAtLeast(4)
        val rows = ceil(safeCount / cols.toFloat()).toInt().coerceAtLeast(2)

        for (r in 0 until rows) {
            for (c in 0 until cols) {
                if (particles.size >= 140) break
                val fx = ((c + 0.25f + rng.nextFloat() * 0.5f) / cols).coerceIn(0.03f, 0.97f)
                val fy = ((r + 0.25f + rng.nextFloat() * 0.5f) / rows).coerceIn(0.03f, 0.97f)
                val startX = boundsInRoot.left + boundsInRoot.width * fx
                val startY = boundsInRoot.top + boundsInRoot.height * fy
                val horizontalDrift = (0.5f - fx) * 42f + (rng.nextFloat() - 0.5f) * 28f
                val verticalDrift = if (isRestoring) {
                    -(32f + rng.nextFloat() * 68f)
                } else {
                    24f + rng.nextFloat() * 58f
                }
                val waveDelay = (if (isRestoring) (1f - fy) else fy) * 55f
                val life = 320f + rng.nextFloat() * 55f

                particles.add(
                    AsciiParticle(
                        x = startX,
                        y = startY,
                        vx = horizontalDrift,
                        vy = verticalDrift,
                        ageMs = 0f,
                        delayMs = waveDelay,
                        maxLifeMs = life,
                        sizeSp = 10f + rng.nextFloat() * 2.5f,
                        startTier = if (isRestoring) 1 else 0,
                        isAccent = (r + c) % 2 == 0
                    )
                )
            }
        }
        burstVersion++
    }
}

@Composable
fun rememberAsciiDisintegrationController(): AsciiDisintegrationController =
    remember { AsciiDisintegrationController() }

/**
 * Single top-level overlay driving smooth ASCII particle disintegration (# -> + -> : -> . -> vanish).
 * Uses frame-rate-independent damping via withFrameNanos and runs zero frames when idle.
 */
@Composable
fun AsciiDisintegrationOverlay(
    controller: AsciiDisintegrationController,
    modifier: Modifier = Modifier
) {
    val colors = PopTheme.colors
    val density = LocalDensity.current
    var frameTick by remember { mutableLongStateOf(0L) }

    val paint = remember(density) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.CENTER
        }
    }

    LaunchedEffect(controller.version) {
        if (controller.particles.isEmpty()) return@LaunchedEffect
        var lastNanos = 0L
        while (controller.particles.isNotEmpty()) {
            withFrameNanos { frameNanos ->
                val dtSec = if (lastNanos == 0L) {
                    0.016f
                } else {
                    ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.033f)
                }
                lastNanos = frameNanos
                val dtMs = dtSec * 1000f
                val damping = exp(-4.2f * dtSec)

                val iterator = controller.particles.listIterator()
                while (iterator.hasNext()) {
                    val p = iterator.next()
                    p.ageMs += dtMs
                    val activeAge = p.ageMs - p.delayMs
                    if (activeAge >= p.maxLifeMs) {
                        iterator.remove()
                    } else if (activeAge > 0f) {
                        p.x += p.vx * dtSec
                        p.y += p.vy * dtSec
                        p.vx *= damping
                        p.vy *= damping
                        p.vy -= 26f * dtSec
                    }
                }
                frameTick++
            }
        }
    }

    if (controller.particles.isNotEmpty()) {
        Canvas(modifier = modifier.fillMaxSize()) {
            @Suppress("UNUSED_EXPRESSION")
            frameTick
            drawIntoCanvas { canvas ->
                val nativeCanvas = canvas.nativeCanvas
                for (p in controller.particles) {
                    val activeAge = p.ageMs - p.delayMs
                    if (activeAge < 0f) {
                        // Subtle pre-melt anchor glyph for crisp staggered onset
                        paint.color = (if (p.isAccent) colors.textPrimary else colors.textSecondary)
                            .copy(alpha = 0.65f)
                            .toArgb()
                        paint.textSize = p.sizeSp * density.density * density.fontScale
                        nativeCanvas.drawText(ASCII_DECAY_STEPS[p.startTier].toString(), p.x, p.y, paint)
                        continue
                    }

                    val progress = (activeAge / p.maxLifeMs).coerceIn(0f, 1f)
                    val alpha = (1f - progress).pow(1.4f)
                    val tierSpan = ASCII_DECAY_STEPS.lastIndex - p.startTier
                    val glyphIndex = (p.startTier + (progress * tierSpan).toInt())
                        .coerceIn(0, ASCII_DECAY_STEPS.lastIndex)
                    val glyph = ASCII_DECAY_STEPS[glyphIndex]
                    if (glyph == ' ' || alpha <= 0.02f) continue

                    val baseColor: Color = if (p.isAccent) colors.textPrimary else colors.textMuted
                    paint.color = baseColor.copy(alpha = alpha).toArgb()
                    val scale = 1f - progress * 0.22f
                    paint.textSize = p.sizeSp * scale * density.density * density.fontScale
                    nativeCanvas.drawText(glyph.toString(), p.x, p.y, paint)
                }
            }
        }
    }
}

private val CALM_ASCII_GLYPHS = listOf("·", ":", "+", "◈")

/**
 * Calm, flowing monochrome ASCII pulse wave for loading states.
 */
@Composable
fun PopAsciiSpinner(
    modifier: Modifier = Modifier,
    color: Color = PopTheme.colors.textPrimary
) {
    val transition = rememberInfiniteTransition(label = "ascii_spinner_wave")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "spinner_phase"
    )

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CALM_ASCII_GLYPHS.forEachIndexed { idx, glyph ->
            val wave = ((sin(phase - idx * 0.9f) + 1f) * 0.5f).coerceIn(0f, 1f)
            val alpha = 0.22f + wave * 0.78f
            val liftDp = -wave * 2.5f
            Text(
                text = glyph,
                style = PopTheme.typography.codeLine.copy(fontSize = 14.sp),
                color = color,
                modifier = Modifier.graphicsLayer {
                    this.alpha = alpha
                    translationY = liftDp.dp.toPx()
                }
            )
        }
    }
}

private val SOFT_SCRAMBLE_POOL = charArrayOf('·', ':', '+', '=', '*', '~', '░')

/**
 * Editorial monochrome ASCII decode/scramble-to-reveal text.
 * Softly resolves characters from left to right using a gentle glyph pool,
 * only re-running when [targetText] first appears or actually changes.
 */
@Composable
fun AsciiScrambleRevealText(
    targetText: String,
    modifier: Modifier = Modifier,
    style: TextStyle = PopTheme.typography.badge,
    color: Color = PopTheme.colors.textSecondary,
    scrambleColor: Color = PopTheme.colors.textMuted,
    maxLines: Int = 1,
    overflow: TextOverflow = TextOverflow.Ellipsis,
    durationMs: Int = 410,
    stepMs: Long = 38L
) {
    if (targetText.isEmpty()) return

    var lockedCount by remember(targetText) { mutableIntStateOf(0) }
    var visibleCount by remember(targetText) { mutableIntStateOf(0) }
    var stepTick by remember(targetText) { mutableIntStateOf(0) }

    LaunchedEffect(targetText) {
        val totalSteps = (durationMs / stepMs.toInt()).coerceAtLeast(6)
        val length = targetText.length
        for (step in 1..totalSteps) {
            val t = step.toFloat() / totalSteps.toFloat()
            val eased = 1f - (1f - t).pow(2.3f)
            lockedCount = (eased * length).toInt().coerceIn(0, length)
            visibleCount = ((eased * 1.18f).coerceAtMost(1f) * length)
                .toInt()
                .coerceIn(lockedCount.coerceAtLeast(1), length)
            stepTick = step
            if (step < totalSteps) {
                delay(stepMs)
            }
        }
        lockedCount = length
        visibleCount = length
    }

    val rendered = remember(targetText, lockedCount, visibleCount, stepTick, color, scrambleColor) {
        if (lockedCount >= targetText.length) {
            buildAnnotatedString {
                pushStyle(SpanStyle(color = color))
                append(targetText)
                pop()
            }
        } else {
            val seed = targetText.hashCode() and 0x7FFF
            val poolSize = SOFT_SCRAMBLE_POOL.size
            val end = visibleCount.coerceIn(0, targetText.length)
            val lock = lockedCount.coerceIn(0, end)

            buildAnnotatedString {
                if (lock > 0) {
                    pushStyle(SpanStyle(color = color))
                    append(targetText, 0, lock)
                    pop()
                }
                if (end > lock) {
                    pushStyle(SpanStyle(color = scrambleColor))
                    for (i in lock until end) {
                        val ch = targetText[i]
                        if (ch == ' ' || ch == '·') {
                            append(ch)
                        } else {
                            val idx = (seed + i * 7 + stepTick * 3) % poolSize
                            append(SOFT_SCRAMBLE_POOL[idx])
                        }
                    }
                    pop()
                }
            }
        }
    }

    Text(
        text = rendered,
        style = style,
        maxLines = maxLines,
        overflow = overflow,
        modifier = modifier
    )
}

/**
 * Quiet ~200ms scramble-to-check glyph state ([ ] -> [+] -> [✓] and reverse) with zero haptics.
 * Renders immediately on initial composition without spurious flicker.
 */
@Composable
fun rememberAsciiCheckboxGlyph(checked: Boolean): String {
    var previousChecked by remember { mutableStateOf(checked) }
    var glyph by remember { mutableStateOf(if (checked) "[✓]" else "[ ]") }

    LaunchedEffect(checked) {
        if (checked != previousChecked) {
            glyph = "[+]"
            delay(100L)
            glyph = if (checked) "[✓]" else "[ ]"
            previousChecked = checked
        } else {
            glyph = if (checked) "[✓]" else "[ ]"
        }
    }
    return glyph
}

/**
 * Damped horizontal shake modifier for validation errors on inputs/dialogs.
 */
fun Modifier.popErrorShake(trigger: Int): Modifier = composed {
    val offsetX = remember { Animatable(0f) }
    LaunchedEffect(trigger) {
        if (trigger > 0) {
            offsetX.snapTo(0f)
            offsetX.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = PopMotion.shakeMs, easing = FastOutSlowInEasing)
            )
            offsetX.snapTo(0f)
        }
    }
    this.offset {
        val progress = offsetX.value
        val dx = if (progress == 0f) 0f else sin(progress * 6f * PI.toFloat()) * (1f - progress) * 14f
        IntOffset(dx.roundToInt(), 0)
    }
}

/**
 * Monochrome editorial splash overlay featuring the dot-matrix [PopAsciiLogo]
 * layered over a subtle dense halftone spark backdrop with smooth fade & scale reveal.
 */
@Composable
fun PopSplashOverlay(
    onFinished: () -> Unit
) {
    val colors = PopTheme.colors
    var visible by remember { mutableStateOf(true) }
    val reveal = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        reveal.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing)
        )
        delay(PopMotion.splashMs.toLong())
        visible = false
        delay(260L)
        onFinished()
    }

    AnimatedVisibility(
        visible = visible,
        exit = fadeOut(animationSpec = tween(durationMillis = 260))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background)
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() }
                ) {
                    visible = false
                },
            contentAlignment = Alignment.Center
        ) {
            // Subtle dense halftone spark backdrop
            DenseAsciiArt(
                lines = PopDenseAsciiArt.SPLASH_HALFTONE_BACKDROP,
                fontSize = 10.sp,
                baseAlpha = 0.42f * reveal.value,
                modifier = Modifier.graphicsLayer {
                    val s = 0.96f + 0.04f * reveal.value
                    scaleX = s
                    scaleY = s
                }
            )

            // Crisp foreground wordmark & subtitle
            Column(
                modifier = Modifier
                    .graphicsLayer {
                        alpha = reveal.value
                        val s = 0.94f + 0.06f * reveal.value
                        scaleX = s
                        scaleY = s
                    }
                    .padding(PopTheme.spacing.xl),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                PopAsciiLogo(height = 42.dp)
                Spacer(modifier = Modifier.height(PopTheme.spacing.md))
                Text(
                    text = "Catatan & Pengingat",
                    style = PopTheme.typography.greeting,
                    color = colors.textSecondary
                )
                Spacer(modifier = Modifier.height(PopTheme.spacing.lg))
                PopAsciiSpinner(color = colors.textMuted)
            }
        }
    }
}
