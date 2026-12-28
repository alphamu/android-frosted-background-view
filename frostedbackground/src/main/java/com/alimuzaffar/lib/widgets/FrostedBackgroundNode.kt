package com.alimuzaffar.lib.widgets

import android.annotation.TargetApi
import android.graphics.Canvas
import android.graphics.Outline
import android.graphics.Rect
import android.graphics.RenderEffect
import android.graphics.RenderNode
import android.graphics.Shader
import android.os.Build

/** The blur on the GPU. */
@TargetApi(Build.VERSION_CODES.S)
internal class FrostedBackgroundNode {
    private val node = RenderNode("FrostedBackground").apply { clipToOutline = true }
    private val outline = Outline()
    private var blurRadius = 0f

    fun setBlurRadius(radius: Float) {
        if (radius == blurRadius) return
        blurRadius = radius
        node.setRenderEffect(
            if (radius > 0) RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP)
            else null,
        )
    }

    /** Sets the shape to cut out of [region], for a view of the given size. */
    fun setShape(region: Rect, width: Int, height: Int, cornerRadius: Float) {
        outline.setRoundRect(
            -region.left, -region.top, width - region.left, height - region.top, cornerRadius,
        )
        node.setOutline(outline)
    }

    /**
     * Records what [draw] draws in [region]. This is enough to have it blurred again, the view that
     * draws this node does not have to be invalidated.
     */
    fun record(region: Rect, draw: (Canvas) -> Unit) {
        node.setPosition(region)
        val canvas = node.beginRecording()
        try {
            canvas.translate(-region.left.toFloat(), -region.top.toFloat())
            draw(canvas)
        } finally {
            node.endRecording()
        }
    }

    fun draw(canvas: Canvas) = canvas.drawRenderNode(node)

    fun release() = node.discardDisplayList()
}
