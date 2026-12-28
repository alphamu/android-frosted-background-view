package com.alimuzaffar.lib.widgets.compose

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.TraversableNode
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.platform.InspectorInfo

/**
 * Makes this the content that a [frostedBackground] with the same [state] shows blurred. Each state
 * can have one source.
 *
 * The frosted content has to be next to the source and on top of it, usually in the same `Box`, not
 * inside the source. A source can contain content that is frosted by another source further back.
 */
public fun Modifier.frostedSource(state: FrostedBackgroundState): Modifier =
    this then FrostedSourceElement(state)

private data class FrostedSourceElement(
    private val state: FrostedBackgroundState,
) : ModifierNodeElement<FrostedSourceNode>() {
    override fun create() = FrostedSourceNode(state)

    override fun update(node: FrostedSourceNode) = node.update(state)

    override fun InspectorInfo.inspectableProperties() {
        name = "frostedSource"
        properties["state"] = state
    }
}

internal object FrostedSourceKey

internal class FrostedSourceNode(
    var state: FrostedBackgroundState,
) : Modifier.Node(), DrawModifierNode, GlobalPositionAwareModifierNode, TraversableNode {
    override val traverseKey: Any get() = FrostedSourceKey

    private var layer: GraphicsLayer? = null
    private var coordinates: LayoutCoordinates? = null

    override fun onAttach() {
        layer = requireGraphicsContext().createGraphicsLayer()
        state.layer = layer
    }

    override fun onDetach() {
        disconnect()
        coordinates = null
        layer?.let { requireGraphicsContext().releaseGraphicsLayer(it) }
        layer = null
    }

    fun update(newState: FrostedBackgroundState) {
        if (newState === state) return
        disconnect()
        state = newState
        state.layer = layer
        state.coordinates = coordinates
    }

    private fun disconnect() {
        // Another source may have taken over already.
        if (state.layer !== layer) return
        state.layer = null
        state.coordinates = null
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        this.coordinates = coordinates
        if (state.layer === layer) state.coordinates = coordinates
    }

    override fun ContentDrawScope.draw() {
        val layer = layer ?: return drawContent()
        layer.record { this@draw.drawContent() }
        drawLayer(layer)
    }
}
