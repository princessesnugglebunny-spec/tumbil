package com.tumbil.app.ui.components

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateColorAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.tumbil.core.weather.Precipitation
import com.tumbil.core.weather.SkyRules
import com.tumbil.core.weather.SkyScene
import kotlin.random.Random
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

/**
 * Animated sky for the Dashboard.
 *
 * Draws the resolved [SkyScene]: a three-stop sky, a blooming sun or moon,
 * cloud layers, rain or snow, stars and lightning, with smooth transitions
 * between scenes. A light scrim keeps text readable. With animations turned
 * off in the system settings the scene is drawn frozen.
 */
@Composable
fun LiveBackground(scene: SkyScene, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val animated = remember(context) {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) > 0f
    }
    val slow = tween<Color>(durationMillis = 2_000)
    val skyTop by animateColorAsState(scene.skyTop.toColor(), slow, label = "top")
    val skyMid by animateColorAsState(scene.skyMid.toColor(), slow, label = "mid")
    val skyHorizon by animateColorAsState(scene.skyHorizon.toColor(), slow, label = "horizon")
    val sunColor by animateColorAsState(scene.sunColor.toColor(), slow, label = "sun")
    val cloudColor by animateColorAsState(scene.cloudColor.toColor(), slow, label = "cloud")
    val coverage by animateFloatAsState(scene.cloudCoverage, tween(2_000), label = "coverage")
    val intensity by animateFloatAsState(scene.precipitationIntensity, tween(2_000), label = "intensity")
    val stars by animateFloatAsState(scene.stars, tween(2_000), label = "stars")
    val height by animateFloatAsState(scene.sunHeight, tween(2_000), label = "height")
    val bloom by animateFloatAsState(scene.sunBloom, tween(2_000), label = "bloom")

    val transition = rememberInfiniteTransition(label = "sky")
    val driftState by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 60_000, easing = LinearEasing)),
        label = "drift",
    )
    val fallState by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 1_600, easing = LinearEasing)),
        label = "fall",
    )
    val twinkleState by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 3_000), repeatMode = RepeatMode.Reverse),
        label = "twinkle",
    )
    val drift = if (animated) driftState else 0.3f
    val fall = if (animated) fallState else 0.2f
    val twinkle = if (animated) twinkleState else 0.7f

    val flash = remember { Animatable(0f) }
    LaunchedEffect(scene.lightning, animated) {
        if (!scene.lightning || !animated) return@LaunchedEffect
        while (isActive) {
            delay(Random.nextLong(5_000, 9_000))
            flash.snapTo(0.5f)
            flash.animateTo(0f, tween(180))
        }
    }

    val background = MaterialTheme.colorScheme.background
    val night = SkyRules.luminance(scene.skyTop) < 0.2
    val scrim = Brush.verticalGradient(
        colorStops = arrayOf(
            0f to background.copy(alpha = if (night) 0.62f else 0.35f),
            0.18f to background.copy(alpha = 0.06f),
            1f to Color.Transparent,
        ),
    )

    Canvas(modifier) {
        val w = size.width
        val h = size.height
        drawRect(Brush.verticalGradient(0f to skyTop, 0.55f to skyMid, 1f to skyHorizon))

        val moon = stars > 0.1f
        val body = if (moon) {
            Offset(w * 0.78f, h * 0.22f)
        } else {
            Offset(w * 0.5f, h * (0.42f - 0.28f * height))
        }
        if (scene.sunVisible) {
            val radius = h * 0.05f
            val glow = radius * (2f + 3f * bloom)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(sunColor.copy(alpha = 0.55f), Color.Transparent),
                    center = body,
                    radius = glow,
                ),
                radius = glow,
                center = body,
            )
            drawCircle(color = sunColor, radius = radius, center = body)
        }

        val starCount = (stars * 40).toInt()
        for (index in 0 until starCount) {
            val x = ((index * 73) % 100) / 100f * w
            val y = ((index * 37) % 45) / 100f * h
            drawCircle(
                color = Color.White,
                radius = 1.2f + twinkle,
                center = Offset(x, y),
                alpha = 0.35f + 0.45f * twinkle,
            )
        }

        val cloudCount = (coverage * 10).toInt()
        for (index in 0 until cloudCount) {
            val x = (((index * 0.17f) + drift * 0.6f) % 1f) * (w + w * 0.3f) - w * 0.15f
            val y = h * (0.05f + (index % 5) * 0.06f)
            val alpha = 0.25f + coverage * 0.4f
            drawOval(
                color = cloudColor.copy(alpha = alpha),
                topLeft = Offset(x, y),
                size = Size(w * (0.28f + (index % 3) * 0.06f), h * 0.045f),
            )
            drawOval(
                color = cloudColor.copy(alpha = alpha * 0.8f),
                topLeft = Offset(x + w * 0.08f, y - h * 0.015f),
                size = Size(w * 0.18f, h * 0.035f),
            )
        }

        when (scene.precipitation) {
            Precipitation.RAIN -> {
                val count = (intensity * 70).toInt()
                for (index in 0 until count) {
                    val x = ((index * 41) % 100) / 100f * w
                    val y = ((((index * 17) % 100) / 100f) + fall) % 1f * h
                    drawLine(
                        color = Color(0xFF9FB3C8),
                        start = Offset(x, y),
                        end = Offset(x - 5f, y + 26f),
                        strokeWidth = 2f,
                        alpha = 0.35f + intensity * 0.3f,
                    )
                }
            }
            Precipitation.SNOW -> {
                val count = (intensity * 50).toInt()
                for (index in 0 until count) {
                    val x = ((((index * 29) % 100) / 100f) + drift * 0.04f) % 1f * w
                    val y = ((((index * 13) % 100) / 100f) + fall * 0.3f) % 1f * h
                    drawCircle(Color.White, radius = 2.4f, center = Offset(x, y), alpha = 0.75f)
                }
            }
            Precipitation.NONE -> Unit
        }

        if (flash.value > 0f) {
            drawRect(Color.White.copy(alpha = flash.value))
        }

        drawRect(scrim)
    }
}

/** Parses a #RRGGBB string into a Compose colour. */
private fun String.toColor(): Color = Color(android.graphics.Color.parseColor(this))
