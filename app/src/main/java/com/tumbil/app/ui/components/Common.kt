package com.tumbil.app.ui.components

import com.tumbil.app.ui.theme.tumbilColors

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tumbil.app.ui.theme.Mono
import com.tumbil.app.ui.theme.Space
import com.tumbil.core.model.JobStage
import com.tumbil.core.model.Money

/** Bordered paper card used for every grouped block. */
@Composable
fun TumbilCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = MaterialTheme.shapes.medium
    val border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            border = border,
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = CARD_ALPHA),
        ) {
            Column(Modifier.padding(Space.lg), content = content)
        }
    } else {
        Surface(
            modifier = modifier,
            shape = shape,
            border = border,
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = CARD_ALPHA),
        ) {
            Column(Modifier.padding(Space.lg), content = content)
        }
    }
}

/** Ticket-shaped card reserved for deals and money blocks. */
@Composable
fun TicketCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = TicketShape()
    val border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            border = border,
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = CARD_ALPHA),
        ) {
            Column(Modifier.padding(Space.lg), content = content)
        }
    } else {
        Surface(
            modifier = modifier,
            shape = shape,
            border = border,
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = CARD_ALPHA),
        ) {
            Column(Modifier.padding(Space.lg), content = content)
        }
    }
}

/** Section heading with an optional text action. */
@Composable
fun SectionTitle(
    title: String,
    action: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        if (action != null && onAction != null) {
            TextButton(onClick = onAction) { Text(action) }
        }
    }
}

/** Compact metric tile for the Today and dashboard strips. */
@Composable
fun KpiTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    hint: String? = null,
    accent: Color = MaterialTheme.colorScheme.primary,
    onClick: (() -> Unit)? = null,
) {
    TumbilCard(modifier = modifier, onClick = onClick) {
        Text(
            label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(Space.xs))
        Text(value, style = MaterialTheme.typography.headlineMedium, color = accent)
        if (hint != null) {
            Text(
                hint,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Compact label with a soft tint, used for stages, statuses and counts. */
@Composable
fun StatusPill(text: String, color: Color = MaterialTheme.colorScheme.primary, modifier: Modifier = Modifier) {
    Surface(modifier = modifier, shape = RoundedCornerShape(4.dp), color = color.copy(alpha = 0.10f)) {
        Text(
            text.uppercase(),
            modifier = Modifier.padding(horizontal = Space.sm, vertical = Space.xxs),
            style = MaterialTheme.typography.labelSmall,
            color = color,
        )
    }
}

/** Stage label for a job. */
@Composable
fun StageChip(stage: JobStage, modifier: Modifier = Modifier) {
    val colour = when (stage) {
        JobStage.RECEIVED, JobStage.DIAGNOSING -> MaterialTheme.tumbilColors().info
        JobStage.PARTS_ORDERED, JobStage.REPAIR, JobStage.POLISH -> MaterialTheme.tumbilColors().warning
        JobStage.PHOTO_QA -> MaterialTheme.tumbilColors().accent
        JobStage.LISTED -> MaterialTheme.tumbilColors().success
        JobStage.SOLD -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    StatusPill(stage.label, colour, modifier)
}

/** Ring indicator for levels and stage completion. */
@Composable
fun ProgressRing(
    progress: Float,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    stroke: Dp = 5.dp,
    label: String? = null,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            modifier = Modifier.size(size),
            color = color,
            strokeWidth = stroke,
            trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
        )
        if (label != null) {
            Text(label, style = MaterialTheme.typography.labelSmall)
        }
    }
}

/** Friendly empty state that always offers a next step. */
@Composable
fun EmptyState(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(Space.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Stamp("empty", colour = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f))
        Spacer(Modifier.height(Space.md))
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(Space.xs))
        Text(
            body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(Space.md))
            TextButton(onClick = onAction) { Text(actionLabel) }
        }
    }
}

/** Money rendered in the mono face. */
@Composable
fun MoneyText(
    amount: Money,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.titleMedium,
    color: Color = Color.Unspecified,
) {
    Text(
        amount.aud(),
        modifier = modifier,
        style = style.copy(fontFamily = Mono),
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** App bar with optional back navigation and trailing actions. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FlowTopBar(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Column {
        TopAppBar(
            title = {
                Column {
                    Text(title, style = MaterialTheme.typography.titleLarge)
                    if (subtitle != null) {
                        Text(
                            subtitle.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
            navigationIcon = {
                if (onBack != null) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            },
            actions = actions,
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
    }
}

/** Tappable row with a title, subtitle and trailing action. */
@Composable
fun ActionRow(
    title: String,
    subtitle: String,
    actionLabel: String,
    modifier: Modifier = Modifier,
    onAction: () -> Unit,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = Space.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        TextButton(onClick = onAction) { Text(actionLabel) }
    }
}

/** Dashed rule for receipt-style blocks. */
@Composable
fun PerforatedDivider(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.outline,
) {
    Canvas(modifier.fillMaxWidth().height(1.dp)) {
        drawLine(
            color = color,
            start = Offset(0f, size.height / 2f),
            end = Offset(size.width, size.height / 2f),
            strokeWidth = size.height,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f)),
        )
    }
}

/** Cards stay translucent so the live background shows through. */
private const val CARD_ALPHA = 0.58f
