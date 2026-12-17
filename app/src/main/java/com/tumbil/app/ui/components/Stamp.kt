package com.tumbil.app.ui.components

import com.tumbil.app.ui.theme.Space

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.tumbil.app.ui.theme.Motion
import com.tumbil.app.ui.theme.TumbilEasing

/** Outlined, slightly rotated label used for badges and stages. */
@Composable
fun Stamp(
    text: String,
    modifier: Modifier = Modifier,
    colour: Color = MaterialTheme.colorScheme.primary,
    rotate: Float = -6f,
) {
    Box(
        modifier = modifier
            .rotate(rotate)
            .border(2.dp, colour, RoundedCornerShape(4.dp))
            .padding(horizontal = Space.sm, vertical = Space.xxs),
    ) {
        Text(text.uppercase(), style = MaterialTheme.typography.labelSmall, color = colour)
    }
}

/** Renders [count] as groups of five: four marks then a diagonal. */
fun tally(count: Int): String = buildString {
    repeat(count) { index ->
        append(if ((index + 1) % 5 == 0) "/" else "|")
    }
}

/** XP as tally marks instead of a popup. */
@Composable
fun TallyStrip(
    count: Int,
    modifier: Modifier = Modifier,
    colour: Color = MaterialTheme.colorScheme.primary,
) {
    Text(
        text = tally(count),
        modifier = modifier,
        style = MaterialTheme.typography.labelMedium,
        color = colour,
    )
}

/** Presence state of the agent. */
enum class SparkState { IDLE, THINKING, PROPOSAL }

/**
 * The agent's presence: a dot that pulses once per state change.
 *
 * It never loops; the ring only shows while a proposal waits.
 */
@Composable
fun SparkDot(state: SparkState, modifier: Modifier = Modifier) {
    val colour = when (state) {
        SparkState.IDLE -> MaterialTheme.colorScheme.secondary
        SparkState.THINKING, SparkState.PROPOSAL -> MaterialTheme.colorScheme.primary
    }
    val pulse = remember { Animatable(1f) }
    LaunchedEffect(state) {
        if (state != SparkState.IDLE) {
            pulse.snapTo(1.4f)
            pulse.animateTo(1f, tween(durationMillis = Motion.HERO, easing = TumbilEasing.Emphasized))
        }
    }
    Box(modifier.size(28.dp), contentAlignment = Alignment.Center) {
        if (state == SparkState.PROPOSAL) {
            Box(Modifier.size(24.dp).border(1.5.dp, colour, CircleShape))
        }
        Box(
            Modifier
                .size(10.dp)
                .scale(pulse.value)
                .background(colour, CircleShape),
        )
    }
}

/** Tappable spark that opens the Copilot. */
@Composable
fun SparkButton(state: SparkState, onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(
        onClick = onClick,
        modifier = modifier.semantics { contentDescription = "Copilot" },
    ) { SparkDot(state) }
}
