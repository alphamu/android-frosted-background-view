package com.alimuzaffar.lib.widgets.frostedbackground.core

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Rect
import android.graphics.Shader
import java.nio.Buffer
import java.nio.IntBuffer
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Blurs without the GPU, for Android versions that have no `RenderEffect`.
 *
 * Everything happens at a quarter of the size, in memory that is allocated once and used again until
 * the widget gets larger. Not thread safe.
 */
public class FrostedBackgroundBlur {
    private var capture: Bitmap? = null
    private var canvas: FrostedBackgroundCanvas? = null
    private var pixels = IntArray(0)
    private var spare = IntArray(0)
    private var pixelBuffer = IntBuffer.wrap(pixels)

    /** Not the same bitmap as [capture]: this one may still be on its way to the screen. */
    private var result: Bitmap? = null
    private val matrix = Matrix()

    private val lastRegion = Rect()
    private var lastBlurRadius = 0f
    private var lastHash = 0

    /** The blurred picture, in the coordinates of the widget. Null if there is none. */
    public var shader: Shader? = null
        private set

    /**
     * Captures what [draw] draws in [region], and blurs it if it is not the same as last time.
     *
     * @param maxWidth the widest region to expect, so that a region that changes needs no new memory
     * @param blurRadius in pixels, looks the same as this radius in `RenderEffect`
     * @return whether [shader] changed
     */
    public fun update(
        region: Rect,
        maxWidth: Int,
        maxHeight: Int,
        blurRadius: Float,
        draw: (Canvas) -> Unit,
    ): Boolean {
        if (region.isEmpty) {
            val hadShader = shader != null
            shader = null
            return hadShader
        }
        allocate(
            max(maxWidth, region.width()) / DOWNSCALE + 1,
            max(maxHeight, region.height()) / DOWNSCALE + 1,
        )
        val capture = capture!!
        capture(capture, region, draw)

        // A Buffer, because the methods of IntBuffer have other signatures on old versions.
        (pixelBuffer as Buffer).rewind()
        capture.copyPixelsToBuffer(pixelBuffer)
        val hash = pixels.contentHashCode()
        if (shader != null && hash == lastHash && region == lastRegion &&
            blurRadius == lastBlurRadius
        ) {
            return false
        }
        lastHash = hash
        lastRegion.set(region)
        lastBlurRadius = blurRadius

        // Rounded down: a pixel that is only partly inside the region would be half transparent.
        val columns = max(1, region.width() / DOWNSCALE)
        val rows = max(1, region.height() / DOWNSCALE)
        blur(columns, rows, capture.width, capture.height, blurRadius / DOWNSCALE)
        extendEdges(columns, rows, capture.width, capture.height)
        val result = result!!
        (pixelBuffer as Buffer).rewind()
        result.copyPixelsFromBuffer(pixelBuffer)

        matrix.setScale(DOWNSCALE.toFloat(), DOWNSCALE.toFloat())
        matrix.postTranslate(region.left.toFloat(), region.top.toFloat())
        // A shader does not notice when the pixels of its bitmap change, so this needs a new one.
        shader = BitmapShader(result, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            .apply { setLocalMatrix(matrix) }
        return true
    }

    /** Frees the memory. The bitmaps are not recycled, because they may still be drawn. */
    public fun release() {
        capture = null
        canvas = null
        result = null
        shader = null
        pixels = IntArray(0)
        spare = pixels
        pixelBuffer = IntBuffer.wrap(pixels)
    }

    private fun allocate(width: Int, height: Int) {
        val current = capture
        if (current != null && current.width >= width && current.height >= height) return
        val newWidth = max(width, current?.width ?: 0)
        val newHeight = max(height, current?.height ?: 0)
        val bitmap = Bitmap.createBitmap(newWidth, newHeight, Bitmap.Config.ARGB_8888)
        capture = bitmap
        canvas = FrostedBackgroundCanvas(bitmap)
        result = Bitmap.createBitmap(newWidth, newHeight, Bitmap.Config.ARGB_8888)
        shader = null
        pixels = IntArray(newWidth * newHeight)
        spare = IntArray(newWidth * newHeight)
        pixelBuffer = IntBuffer.wrap(pixels)
    }

    private fun capture(bitmap: Bitmap, region: Rect, draw: (Canvas) -> Unit) {
        val canvas = canvas!!
        bitmap.eraseColor(Color.TRANSPARENT)
        val saved = canvas.save()
        canvas.scale(1f / DOWNSCALE, 1f / DOWNSCALE)
        canvas.translate(-region.left.toFloat(), -region.top.toFloat())
        try {
            draw(canvas)
        } catch (_: IllegalArgumentException) {
            // Something can only be drawn by the GPU, such as a shader with a hardware bitmap. The
            // frosted background then lacks it, which is better than a crash.
        } finally {
            canvas.restoreToCount(saved)
        }
    }

    /** Three box blurs in a row look like a Gaussian blur, and take equally long for any radius. */
    private fun blur(columns: Int, rows: Int, columnStride: Int, rowStride: Int, radius: Float) {
        val sigma = radius * 0.57735f + 0.5f / DOWNSCALE // As in RenderEffect.
        // The boxes may differ by one pixel, so that the blur grows in smaller steps.
        val boxRadii = (3 * (sqrt(4 * sigma * sigma + 1) - 1) / 2).roundToInt()
        for (i in 0 until 3) {
            val boxRadius = (boxRadii + i) / 3
            if (boxRadius == 0) continue
            blurRows(pixels, spare, columns, rows, columnStride, rowStride, boxRadius)
            blurRows(spare, pixels, rows, columns, rowStride, columnStride, boxRadius)
        }
    }

    /** Blurs the rows of [from], and writes them as the columns of [to]. */
    private fun blurRows(
        from: IntArray,
        to: IntArray,
        columns: Int,
        rows: Int,
        fromStride: Int,
        toStride: Int,
        boxRadius: Int,
    ) {
        val last = columns - 1
        val boxSize = 2 * boxRadius + 1
        // Multiplying by this and shifting by 16 bits divides by the size of the box.
        val factor = (65536 + boxRadius) / boxSize
        for (row in 0 until rows) {
            val start = row * fromStride
            var sum0 = 0
            var sum1 = 0
            var sum2 = 0
            var sum3 = 0
            for (i in -boxRadius..boxRadius) {
                val pixel = from[start + i.coerceIn(0, last)]
                sum0 += pixel and 0xFF
                sum1 += pixel ushr 8 and 0xFF
                sum2 += pixel ushr 16 and 0xFF
                sum3 += pixel ushr 24
            }
            var target = row
            for (column in 0..last) {
                to[target] = (sum0 * factor + 32768 ushr 16) or
                    (sum1 * factor + 32768 ushr 16 shl 8) or
                    (sum2 * factor + 32768 ushr 16 shl 16) or
                    (sum3 * factor + 32768 ushr 16 shl 24)
                target += toStride
                val leaving = from[start + max(column - boxRadius, 0)]
                val entering = from[start + min(column + boxRadius + 1, last)]
                sum0 += (entering and 0xFF) - (leaving and 0xFF)
                sum1 += (entering ushr 8 and 0xFF) - (leaving ushr 8 and 0xFF)
                sum2 += (entering ushr 16 and 0xFF) - (leaving ushr 16 and 0xFF)
                sum3 += (entering ushr 24) - (leaving ushr 24)
            }
        }
    }

    /** Repeats the last column and row, which smooth scaling blends with what comes after them. */
    private fun extendEdges(columns: Int, rows: Int, columnStride: Int, rowStride: Int) {
        if (columns < columnStride) {
            for (row in 0 until rows) {
                val end = row * columnStride + columns
                pixels[end] = pixels[end - 1]
            }
        }
        if (rows < rowStride) {
            val end = rows * columnStride
            pixels.copyInto(pixels, end, end - columnStride, end)
        }
    }
}
