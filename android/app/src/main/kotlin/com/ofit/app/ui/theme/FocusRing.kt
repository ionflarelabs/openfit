package com.ofit.app.ui.theme

import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * The default indication for every clickable (Android TV, issue #2): the usual ripple for touch,
 * plus a bright rounded ring while the element has focus. Focus only comes from a remote's D-pad or
 * a keyboard, so on a tablet used by touch nothing changes; on a TV it shows where you are from
 * across the room, which Material's faint focus overlay did not on this dark theme.
 */
class FocusRing(private val color: Color, private val ripple: IndicationNodeFactory) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        FocusRingNode(interactionSource, color, ripple.create(interactionSource))

    override fun equals(other: Any?) = other is FocusRing && other.color == color && other.ripple == ripple
    override fun hashCode() = 31 * color.hashCode() + ripple.hashCode()
}

private class FocusRingNode(
    private val interactions: InteractionSource,
    private val color: Color,
    rippleNode: DelegatableNode,
) : DelegatingNode(), DrawModifierNode {
    private var focused = false

    init {
        delegate(rippleNode)
    }

    override fun onAttach() {
        coroutineScope.launch {
            interactions.interactions.collect { interaction ->
                when (interaction) {
                    is FocusInteraction.Focus -> { focused = true; invalidateDraw() }
                    is FocusInteraction.Unfocus -> { focused = false; invalidateDraw() }
                }
            }
        }
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        if (focused) {
            // White, with a dark line inside it, so it shows on light buttons as well as dark cards.
            val outer = 4.dp.toPx()
            val inner = 2.dp.toPx()
            val radius = minOf(size.height / 2, 24.dp.toPx())
            drawRoundRect(
                color = color,
                topLeft = androidx.compose.ui.geometry.Offset(outer / 2, outer / 2),
                size = androidx.compose.ui.geometry.Size(size.width - outer, size.height - outer),
                cornerRadius = CornerRadius(radius - outer / 2),
                style = Stroke(outer),
            )
            val inset = outer + inner / 2
            drawRoundRect(
                color = Color(0xFF111111),
                topLeft = androidx.compose.ui.geometry.Offset(inset, inset),
                size = androidx.compose.ui.geometry.Size(size.width - 2 * inset, size.height - 2 * inset),
                cornerRadius = CornerRadius((radius - inset).coerceAtLeast(0f)),
                style = Stroke(inner),
            )
        }
    }
}
