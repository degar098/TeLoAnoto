package dev.edgardeleonortega.teloanoto.ui.main

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import dev.edgardeleonortega.teloanoto.R
import kotlin.math.floor
import kotlin.math.roundToInt

// Timeline in milliseconds, 1.5 s in total.
private const val TOTAL_MS = 1_500f
private const val BACK_MS = 220f
private const val DROP_MS = 280f
private const val NOTE_MS = 180f
private const val WRITE_MS = 460f
private const val LINE_MS = 80f
private const val LOCK_MS = 740f
private const val CLOSE_MS = 1_040f
private const val CLOSE_LENGTH_MS = 60f
private const val STARS_MS = 1_120f
private const val FADE_OUT_MS = 1_300f

/** Icon pixels each object falls from, and how far up the open shackle sits. */
private const val DROP_PIXELS = 9
private const val OPEN_PIXELS = 3

// Line positions in splash_lines, in icon pixels.
private val LINE_TOPS = intArrayOf(22, 26, 30, 34)
private const val LINE_LEFT = 19
private const val LINE_WIDTH = 13
private const val LINE_HEIGHT = 2

// Layers are a 54x54 grid, like any adaptive icon. Shown like the Android 12 launch screen: 288 dp
// cropped to a 192 dp circle.
private val LAYER_SIZE = 288.dp
private val CIRCLE_SIZE = 192.dp
private const val LAYER_PIXELS = 54f

/**
 * The notepad drops in, its lines get written, the padlock lands and snaps shut, and it all fades
 * into the app. Moves in whole icon pixels to match the pixel art. Touches are blocked until
 * [onFinished].
 */
@Composable
fun StartupAnimation(onFinished: () -> Unit) {
    val time = remember { Animatable(0f) }
    val finished by rememberUpdatedState(onFinished)
    LaunchedEffect(Unit) {
        time.animateTo(TOTAL_MS, tween(TOTAL_MS.toInt(), easing = LinearEasing))
        finished()
    }
    val pixel = with(LocalDensity.current) { LAYER_SIZE.toPx() } / LAYER_PIXELS

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = 1f - phase(time.value, FADE_OUT_MS, TOTAL_MS - FADE_OUT_MS) }
            .background(MaterialTheme.colorScheme.background)
            .pointerInput(Unit) { detectTapGestures { } },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(CIRCLE_SIZE)
                .graphicsLayer {
                    // Pops in slightly larger, then settles.
                    val p = phase(time.value, 0f, BACK_MS)
                    val scale = 0.7f + 0.3f * easeOutBack(p)
                    scaleX = scale
                    scaleY = scale
                    alpha = p
                }
                .clip(CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Layer(R.drawable.splash_back)
            Layer(R.drawable.splash_note, Modifier.falling({ time.value }, NOTE_MS, pixel))
            Layer(
                R.drawable.splash_lines,
                Modifier.drawWithContent {
                    // One line after another.
                    LINE_TOPS.forEachIndexed { index, top ->
                        val written = floor(phase(time.value, WRITE_MS + index * LINE_MS, LINE_MS) * LINE_WIDTH)
                        if (written > 0f) {
                            clipRect(
                                left = LINE_LEFT * pixel,
                                top = top * pixel,
                                right = (LINE_LEFT + written) * pixel,
                                bottom = (top + LINE_HEIGHT) * pixel,
                            ) { this@drawWithContent.drawContent() }
                        }
                    }
                },
            )
            // Drawn behind the body so the legs slide into it.
            Layer(
                R.drawable.splash_shackle,
                Modifier.falling({ time.value }, LOCK_MS, pixel) {
                    (OPEN_PIXELS * (1f - phase(time.value, CLOSE_MS, CLOSE_LENGTH_MS))).roundToInt()
                },
            )
            Layer(R.drawable.splash_lock, Modifier.falling({ time.value }, LOCK_MS, pixel))
            Layer(
                R.drawable.splash_stars,
                Modifier.graphicsLayer {
                    // Two quick blinks, then stays on.
                    val t = time.value - STARS_MS
                    alpha = if (t < 0f || t in 60f..110f) 0f else 1f
                },
            )
        }
    }
}

@Composable
private fun Layer(drawable: Int, modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(drawable),
        contentDescription = null,
        modifier = Modifier.requiredSize(LAYER_SIZE).then(modifier),
    )
}

/** Hidden until [start]. [raised] keeps it that many pixels higher. */
private fun Modifier.falling(time: () -> Float, start: Float, pixel: Float, raised: () -> Int = { 0 }) = graphicsLayer {
    val p = phase(time(), start, DROP_MS)
    alpha = if (p > 0f) 1f else 0f
    translationY = -(dropPixels(p) + raised()) * pixel
}

/** 0 before [start], 1 after [start] + [length], linear in between. */
private fun phase(time: Float, start: Float, length: Float): Float =
    ((time - start) / length).coerceIn(0f, 1f)

/**
 * Height above where it lands, in whole icon pixels: falls faster and faster, lands, hops one pixel
 * and settles.
 */
private fun dropPixels(p: Float): Float {
    val height = when {
        p < 0.7f -> {
            val f = p / 0.7f
            DROP_PIXELS * (1f - f * f)
        }
        p < 0.85f -> (p - 0.7f) / 0.15f // up one pixel
        else -> 1f - (p - 0.85f) / 0.15f // and back down
    }
    return floor(height + 0.5f)
}

private fun easeOutBack(p: Float): Float {
    val c = 1.70158f
    val x = p - 1f
    return 1f + (c + 1f) * x * x * x + c * x * x
}
