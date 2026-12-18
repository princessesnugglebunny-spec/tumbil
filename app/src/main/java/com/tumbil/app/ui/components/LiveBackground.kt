package com.tumbil.app.ui.components

import android.provider.Settings
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.tumbil.core.weather.WeatherMood

/**
 * Animated sky for the Dashboard.
 *
 * A drifting gradient with clouds, rain or snow, a sun or moon, and a
 * readability scrim so text contrast is unchanged. With animations turned off
 * in the system settings the scene is drawn frozen.
 */
@Composable
fun LiveBackground(mood: WeatherMood, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val animated = remember(context) {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) > 0f
    }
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
    val background = MaterialTheme.colorScheme.background
    // Only the header band is washed; the rest of the page shows the real sky.
    val scrim = Brush.verticalGradient(
        colorStops = arrayOf(
            0f to background.copy(alpha = 0.45f),
            0.14f to background.copy(alpha = 0.08f),
            1f to Color.Transparent,
        ),
    )
    val palette = mood.palette()
    val night = mood.isNight()

    Canvas(modifier) {
        val w = size.width
        val h = size.height
        drawRect(Brush.verticalGradient(palette))

        if (mood != WeatherMood.FOG) {
            drawCircle(
                color = if (night) Color(0xFFF4F1E8) else Color(0xFFFFE3A9),
                radius = h * 0.10f,
                center = Offset(w * 0.8f, h * 0.14f),
                alpha = 0.7f,
            )
        }

        if (night) {
            for (index in 0 until 26) {
                val x = ((index * 73) % 100) / 100f * w
                val y = ((index * 37) % 45) / 100f * h
                drawCircle(
                    color = Color.White,
                    radius = 1.4f + twinkle,
                    center = Offset(x, y),
                    alpha = 0.5f * twinkle,
                )
            }
        }

        val cloudAlpha = when (mood) {
            WeatherMood.CLOUDY_DAY, WeatherMood.CLOUDY_NIGHT, WeatherMood.RAIN, WeatherMood.STORM -> 0.75f
            WeatherMood.FOG -> 0.6f
            else -> 0.35f
        }
        for (index in 0 until 4) {
            val x = (((index * 0.31f) + drift) % 1f) * (w + w * 0.3f) - w * 0.15f
            val y = h * (0.08f + index * 0.07f)
            drawOval(
                color = Color.White.copy(alpha = cloudAlpha * 0.6f),
                topLeft = Offset(x, y),
                size = Size(w * 0.34f, h * 0.05f),
            )
            drawOval(
                color = Color.White.copy(alpha = cloudAlpha * 0.45f),
                topLeft = Offset(x + w * 0.09f, y - h * 0.018f),
                size = Size(w * 0.22f, h * 0.04f),
            )
        }

        when (mood) {
            WeatherMood.RAIN, WeatherMood.STORM -> {
                for (index in 0 until 44) {
                    val x = ((index * 41) % 100) / 100f * w
                    val y = ((((index * 17) % 100) / 100f) + fall) % 1f * h
                    drawLine(
                        color = Color(0xFF8CA0B8),
                        start = Offset(x, y),
                        end = Offset(x - 5f, y + 24f),
                        strokeWidth = 2.5f,
                        alpha = 0.5f,
                    )
                }
            }
            WeatherMood.SNOW -> {
                for (index in 0 until 32) {
                    val x = ((((index * 29) % 100) / 100f) + drift * 0.04f) % 1f * w
                    val y = ((((index * 13) % 100) / 100f) + fall * 0.3f) % 1f * h
                    drawCircle(Color.White, radius = 2.2f, center = Offset(x, y), alpha = 0.6f)
                }
            }
            else -> Unit
        }

        drawRect(scrim)
    }
}

/** Soft tint per mood; the scrim keeps it subtle. */
private fun WeatherMood.palette(): List<Color> = when (this) {
    WeatherMood.CLEAR_DAY -> listOf(Color(0xFFFFD98A), Color(0xFFFFB86B))
    WeatherMood.CLEAR_NIGHT -> listOf(Color(0xFF0B1430), Color(0xFF1E2C52))
    WeatherMood.CLOUDY_DAY -> listOf(Color(0xFFC9D4E0), Color(0xFFA7B6C6))
    WeatherMood.CLOUDY_NIGHT -> listOf(Color(0xFF12161F), Color(0xFF232A38))
    WeatherMood.RAIN -> listOf(Color(0xFF6F87A0), Color(0xFF465A70))
    WeatherMood.STORM -> listOf(Color(0xFF3D4555), Color(0xFF22262F))
    WeatherMood.FOG -> listOf(Color(0xFFD6D2C8), Color(0xFFB3AEA2))
    WeatherMood.SNOW -> listOf(Color(0xFFD8E8F8), Color(0xFFB4CFE8))
    WeatherMood.DAWN -> listOf(Color(0xFFFFC49B), Color(0xFFEF9FB7))
    WeatherMood.DUSK -> listOf(Color(0xFFEE9B5E), Color(0xFF9C6FA8))
}

/** True for moods that read as night. */
private fun WeatherMood.isNight(): Boolean =
    this == WeatherMood.CLEAR_NIGHT || this == WeatherMood.CLOUDY_NIGHT
