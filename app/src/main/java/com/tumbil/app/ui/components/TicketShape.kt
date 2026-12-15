package com.tumbil.app.ui.components

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/**
 * Rounded card with a punched notch on the top and bottom edges, like a ticket.
 *
 * Used only for deals and money blocks so the motif keeps its meaning.
 */
class TicketShape(
    private val notchRadius: Dp = 8.dp,
    private val cornerRadius: Dp = 14.dp,
) : Shape {

    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val notch = with(density) { notchRadius.toPx() }
        val corner = with(density) { cornerRadius.toPx() }
        val body = Path().apply {
            addRoundRect(
                RoundRect(
                    0f, 0f, size.width, size.height,
                    CornerRadius(corner), CornerRadius(corner),
                    CornerRadius(corner), CornerRadius(corner),
                ),
            )
        }
        val cut = Path().apply {
            addOval(Rect(Offset(size.width / 2f, 0f), notch))
            addOval(Rect(Offset(size.width / 2f, size.height), notch))
        }
        val result = Path().apply { op(body, cut, PathOperation.Difference) }
        return Outline.Generic(result)
    }
}
