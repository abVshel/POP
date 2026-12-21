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
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pop.notes.R
import com.pop.notes.ui.theme.PopMotion
import com.pop.notes.ui.theme.PopTheme
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Lightweight dot-matrix + subtle tileable paper grain backdrop inspired by editorial ASCII print.
 * Decodes the raster grain PNG once and caches it for zero jank during scrolling.
 */
@Composable
fun PopDotMatrixBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val colors = PopTheme.colors
    val context = LocalContext.current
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
            val dotColor = colors.dotGrid.copy(alpha = if (colors.isDark) 0.42f else 0.55f)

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
                    alpha = if (colors.isDark) 0.55f else 0.40f
                )
            }
        }
        content()
    }
}

private val ASCII_DECAY_STEPS = charArrayOf('@', '#', '%', '*', '+', '=', '-', ':', '.', ' ')

internal data class AsciiParticle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var ageMs: Float,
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

    fun triggerBurst(boundsInRoot: Rect?, count: Int = 52) {
        if (boundsInRoot == null || boundsInRoot.isEmpty) return
        val rng = Random(System.nanoTime())
        val safeCount = count.coerceIn(16, 72)

        repeat(safeCount) { i ->
            val fx = rng.nextFloat()
            val fy = rng.nextFloat()
            val startX = boundsInRoot.left + boundsInRoot.width * fx
            val startY = boundsInRoot.top + boundsInRoot.height * fy
            val horizontalBias = (fx - 0.5f) * 140f
            val vx = horizontalBias + (rng.nextFloat() - 0.5f) * 70f
            val vy = -(45f + rng.nextFloat() * 145f)
            val life = PopMotion.disintegrationMs * (0.68f + rng.nextFloat() * 0.52f)
            val tier = rng.nextInt(0, 4)
            particles.add(
                AsciiParticle(
                    x = startX,
                    y = startY,
                    vx = vx,
                    vy = vy,
                    ageMs = 0f,
                    maxLifeMs = life,
                    sizeSp = 10f + rng.nextFloat() * 4f,
                    startTier = tier,
                    isAccent = i % 3 == 0
                )
            )
        }
        burstVersion++
    }
}

@Composable
fun rememberAsciiDisintegrationController(): AsciiDisintegrationController =
    remember { AsciiDisintegrationController() }

/**
 * Single top-level overlay driving ASCII particle disintegration via withFrameNanos.
 * Runs zero frames when idle so LazyColumn scrolling remains locked at 60–120fps.
 */
@Composable
fun AsciiDisintegrationOverlay(
    controller: AsciiDisintegrationController,
    modifier: Modifier = Modifier
) {
    val colors = PopTheme.colors
    val density = LocalDensity.current
    var frameTick by remember { mutableIntStateOf(0) }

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
                    ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                }
                lastNanos = frameNanos
                val dtMs = dtSec * 1000f

                val iterator = controller.particles.listIterator()
                while (iterator.hasNext()) {
                    val p = iterator.next()
                    p.ageMs += dtMs
                    if (p.ageMs >= p.maxLifeMs) {
                        iterator.remove()
                    } else {
                        p.x += p.vx * dtSec
                        p.y += p.vy * dtSec
                        p.vx *= 0.94f
                        p.vy *= 0.96f
                        p.vy -= 18f * dtSec
                    }
                }
                frameTick++
            }
        }
    }

    if (controller.particles.isNotEmpty()) {
        Canvas(modifier = modifier.fillMaxSize()) {
            // Read frameTick to re-draw cleanly on each animation tick
            @Suppress("UNUSED_EXPRESSION")
            frameTick
            drawIntoCanvas { canvas ->
                val nativeCanvas = canvas.nativeCanvas
                for (p in controller.particles) {
                    val progress = (p.ageMs / p.maxLifeMs).coerceIn(0f, 1f)
                    val alpha = (1f - progress) * (1f - progress * 0.35f)
                    val tierSpan = ASCII_DECAY_STEPS.lastIndex - p.startTier
                    val glyphIndex = (p.startTier + (progress * tierSpan).toInt())
                        .coerceIn(0, ASCII_DECAY_STEPS.lastIndex)
                    val glyph = ASCII_DECAY_STEPS[glyphIndex]
                    if (glyph == ' ' || alpha <= 0.02f) continue

                    val baseColor: Color = if (p.isAccent) colors.textPrimary else colors.textMuted
                    paint.color = baseColor.copy(alpha = alpha).toArgb()
                    paint.textSize = p.sizeSp * density.density * density.fontScale
                    nativeCanvas.drawText(glyph.toString(), p.x, p.y, paint)
                }
            }
        }
    }
}

private val SPINNER_FRAMES = listOf("⠋", "⠙", "⠹", "⠸", "⠼", "⠴", "⠦", "⠧", "⠇", "⠏")

@Composable
fun PopAsciiSpinner(
    modifier: Modifier = Modifier,
    color: Color = PopTheme.colors.textPrimary
) {
    val transition = rememberInfiniteTransition(label = "ascii_spinner")
    val index by transition.animateFloat(
        initialValue = 0f,
        targetValue = SPINNER_FRAMES.size.toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 820, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "spinner_index"
    )
    val frame = SPINNER_FRAMES[index.toInt().coerceIn(0, SPINNER_FRAMES.lastIndex)]
    Text(
        text = frame,
        style = PopTheme.typography.codeLine,
        color = color,
        modifier = modifier
    )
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

private val SPLASH_FOLDER_ART = """
    +------==##==------+
    |  ::POP//NOTES::  |
    |==================|
    | ##  . : . :   ## |
    | %%  ========= %% |
    | ==  -------   == |
    | ::  . . . .   :: |
    +------------------+
""".trimIndent()

/**
 * Monochrome editorial splash overlay inspired by the dotted frame & ASCII folder references.
 * Plays briefly on cold start (~900ms) and can be dismissed immediately on tap.
 */
@Composable
fun PopSplashOverlay(
    onFinished: () -> Unit
) {
    val colors = PopTheme.colors
    var visible by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        delay(PopMotion.splashMs.toLong())
        visible = false
        delay(260L)
        onFinished()
    }

    AnimatedVisibility(
        visible = visible,
        exit = fadeOut(animationSpec = tween(durationMillis = 240))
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
            Column(
                modifier = Modifier
                    .widthIn(max = 280.dp)
                    .border(PopTheme.radii.borderWidth, colors.borderStrong)
                    .padding(PopTheme.spacing.xl),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "· · · · · · · · · · ·",
                    style = PopTheme.typography.sectionHeader,
                    color = colors.textMuted
                )
                Spacer(modifier = Modifier.height(PopTheme.spacing.md))
                Text(
                    text = SPLASH_FOLDER_ART,
                    style = PopTheme.typography.codeLine.copy(
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        letterSpacing = 0.2.sp
                    ),
                    color = colors.textPrimary,
                    textAlign = TextAlign.Start
                )
                Spacer(modifier = Modifier.height(PopTheme.spacing.lg))
                Text(
                    text = "POP",
                    style = PopTheme.typography.masthead.copy(fontSize = 28.sp, letterSpacing = 8.sp),
                    color = colors.textPrimary
                )
                Spacer(modifier = Modifier.height(PopTheme.spacing.xs))
                Text(
                    text = "CATATAN & PENGINGAT",
                    style = PopTheme.typography.sectionHeader,
                    color = colors.textMuted
                )
                Spacer(modifier = Modifier.height(PopTheme.spacing.md))
                PopAsciiSpinner(color = colors.textSecondary)
            }
        }
    }
}
