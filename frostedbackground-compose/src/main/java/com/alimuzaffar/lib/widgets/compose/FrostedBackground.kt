package com.alimuzaffar.lib.widgets.compose

import android.annotation.SuppressLint
import android.os.Build
import android.view.View
import android.view.ViewTreeObserver
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSimple
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireDensity
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.node.requireLayoutDirection
import androidx.compose.ui.node.requireView
import androidx.compose.ui.node.traverseAncestors
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.alimuzaffar.lib.widgets.frostedbackground.core.FROSTED_BACKGROUND_MARGIN
import com.alimuzaffar.lib.widgets.frostedbackground.core.FrostedBackgroundBlur
import com.alimuzaffar.lib.widgets.frostedbackground.core.setFrostedRegion
import kotlin.math.min

/**
 * Draws what the [frostedSource] with the same [state] shows here behind the content, blurred and
 * tinted, like frosted glass. It follows the source when that scrolls, moves or changes.
 *
 * If there is nothing to blur, such as without a source or inside of it, only the [tint] is drawn.
 *
 * @param blurRadius how far to blur, 0 for no blur
 * @param tint the color over the blurred background, its alpha is the strength of the tint
 * @param shape the shape of the background, for example a `RoundedCornerShape`. It does not clip the
 *   content.
 */
public fun Modifier.frostedBackground(
    state: FrostedBackgroundState,
    blurRadius: Dp = 6.dp,
    tint: Color = Color(0x33FFFFFF),
    shape: Shape = RectangleShape,
): Modifier = this then FrostedBackgroundElement(state, blurRadius, tint, shape)

private data class FrostedBackgroundElement(
    private val state: FrostedBackgroundState,
    private val blurRadius: Dp,
    private val tint: Color,
    private val shape: Shape,
) : ModifierNodeElement<FrostedBackgroundNode>() {
    override fun create() = FrostedBackgroundNode(state, blurRadius, tint, shape)

    override fun update(node: FrostedBackgroundNode) {
        node.state = state
        node.blurRadius = blurRadius
        node.tint = tint
        node.shape = shape
        node.invalidateDraw()
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "frostedBackground"
        properties["state"] = state
        properties["blurRadius"] = blurRadius
        properties["tint"] = tint
        properties["shape"] = shape
    }
}

/** For tests, to see the software blur on versions that do not need it. */
internal var isFrostedBackgroundGpuAllowed = true

internal class FrostedBackgroundNode(
    var state: FrostedBackgroundState,
    var blurRadius: Dp,
    var tint: Color,
    var shape: Shape,
) : Modifier.Node(), DrawModifierNode, GlobalPositionAwareModifierNode {
    // The element invalidates this node if one of its values really changed.
    override val shouldAutoInvalidate: Boolean get() = false

    private var coordinates: LayoutCoordinates? = null

    /** Converts from the coordinates of the source to those of this node. */
    private val matrix = Matrix()
    private val region = android.graphics.Rect()

    /** The blur on the GPU. Null if that can not blur, then [blur] does it. */
    private var layer: GraphicsLayer? = null
    private val blur = FrostedBackgroundBlur()
    private val softwareScope = CanvasDrawScope()
    private val captured: (android.graphics.Canvas) -> Unit = { drawSource(it) }

    private var view: View? = null
    private val onPreDraw = ViewTreeObserver.OnPreDrawListener { updateBlurBeforeDraw(); true }

    override fun onAttach() {
        val view = requireView()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && view.isHardwareAccelerated &&
            isFrostedBackgroundGpuAllowed
        ) {
            layer = requireGraphicsContext().createGraphicsLayer().apply { clip = true }
        } else {
            view.viewTreeObserver.addOnPreDrawListener(onPreDraw)
            this.view = view
        }
    }

    override fun onDetach() {
        layer?.let { requireGraphicsContext().releaseGraphicsLayer(it) }
        layer = null
        view?.viewTreeObserver?.removeOnPreDrawListener(onPreDraw)
        view = null
        blur.release()
        coordinates = null
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        this.coordinates = coordinates
        invalidateDraw()
    }

    // region Blur

    /** Finds out which [region] to capture. Returns the source, or null if there is none. */
    private fun locateSource(): GraphicsLayer? {
        val source = state.layer ?: return null
        val sourceCoordinates = state.coordinates?.takeIf { it.isAttached } ?: return null
        val coordinates = coordinates?.takeIf { it.isAttached } ?: return null
        // Another window, for example.
        if (sourceCoordinates.findRootCoordinates() !== coordinates.findRootCoordinates()) return null
        if (blurRadius <= 0.dp || isInsideSource()) return null

        matrix.reset()
        coordinates.transformFrom(sourceCoordinates, matrix)
        val bounds = matrix.map(Rect(Offset.Zero, sourceCoordinates.size.toSize()))
        region.setFrostedRegion(
            coordinates.size.width,
            coordinates.size.height,
            android.graphics.RectF(bounds.left, bounds.top, bounds.right, bounds.bottom),
        )
        return source.takeIf { !region.isEmpty }
    }

    /** Drawing a source inside itself would never end. */
    private fun isInsideSource(): Boolean {
        var isInside = false
        traverseAncestors(FrostedSourceKey) {
            isInside = (it as FrostedSourceNode).state === state
            !isInside
        }
        return isInside
    }

    /**
     * Runs before every frame, because a source that scrolls does not draw itself again and so
     * nothing else tells that it changed.
     */
    @SuppressLint("VisibleForTests")
    private fun updateBlurBeforeDraw() {
        // Not only for tests: Compose puts off layout until it draws, which would be too late here.
        (view as? ViewRootForTest)?.measureAndLayoutForTest()
        // Asks for one more frame, which finds that nothing changed unless it did.
        if (updateBlur()) invalidateDraw()
    }

    private fun updateBlur(): Boolean {
        if (locateSource() == null) region.setEmpty()
        val size = coordinates?.size ?: return false
        val sourceSize = state.coordinates?.size ?: IntSize.Zero
        return blur.update(
            region,
            min(size.width, sourceSize.width) + 2 * FROSTED_BACKGROUND_MARGIN,
            min(size.height, sourceSize.height) + 2 * FROSTED_BACKGROUND_MARGIN,
            with(requireDensity()) { blurRadius.toPx() },
            captured,
        )
    }

    private fun drawSource(canvas: android.graphics.Canvas) {
        val source = state.layer ?: return
        val size = source.size.toSize()
        softwareScope.draw(requireDensity(), requireLayoutDirection(), Canvas(canvas), size) {
            withTransform({ transform(matrix) }) { drawLayer(source) }
        }
    }

    // endregion

    override fun ContentDrawScope.draw() {
        val outline = shape.createOutline(size, layoutDirection, this)
        val layer = layer
        if (layer != null && drawContext.canvas.nativeCanvas.isHardwareAccelerated) {
            locateSource()?.let { drawGpuBlur(it, layer, outline) }
        } else {
            // Usually up to date already, but not if someone draws a GPU blurred node to a bitmap.
            if (layer != null) updateBlur()
            drawSoftwareBlur(outline)
        }
        drawOutline(outline, tint)
        drawContent()
    }

    private fun ContentDrawScope.drawGpuBlur(
        source: GraphicsLayer,
        layer: GraphicsLayer,
        outline: Outline,
    ) {
        val radius = blurRadius.toPx()
        layer.renderEffect = BlurEffect(radius, radius, TileMode.Clamp)
        layer.topLeft = IntOffset(region.left, region.top)
        layer.setOutline(outline, Offset(-region.left.toFloat(), -region.top.toFloat()))
        layer.record(size = IntSize(region.width(), region.height())) {
            withTransform({
                translate(-region.left.toFloat(), -region.top.toFloat())
                transform(matrix)
            }) { drawLayer(source) }
        }
        drawLayer(layer)
    }

    private fun DrawScope.drawSoftwareBlur(outline: Outline) {
        val shader = blur.shader ?: return
        // Like with the GPU, there is nothing outside of the source.
        clipRect(
            region.left.toFloat(), region.top.toFloat(),
            region.right.toFloat(), region.bottom.toFloat(),
        ) { drawOutline(outline, ShaderBrush(shader)) }
    }
}

private fun GraphicsLayer.setOutline(outline: Outline, offset: Offset) {
    when (outline) {
        is Outline.Rectangle -> setRectOutline(offset + outline.rect.topLeft, outline.rect.size)
        is Outline.Rounded -> {
            val shape = outline.roundRect
            if (shape.isSimple) {
                val topLeft = offset + Offset(shape.left, shape.top)
                setRoundRectOutline(
                    topLeft,
                    Size(shape.width, shape.height),
                    shape.topLeftCornerRadius.x,
                )
            } else {
                setPathOutline(Path().apply { addRoundRect(shape); translate(offset) })
            }
        }
        is Outline.Generic -> setPathOutline(Path().apply { addPath(outline.path, offset) })
    }
}
