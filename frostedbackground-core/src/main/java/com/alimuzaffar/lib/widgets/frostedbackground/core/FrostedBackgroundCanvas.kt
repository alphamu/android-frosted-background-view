package com.alimuzaffar.lib.widgets.frostedbackground.core

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.os.Build
import java.util.WeakHashMap
import kotlin.math.max

/**
 * Draws hardware bitmaps, which image loaders like to use and which a canvas for a bitmap normally
 * refuses, by drawing a small software copy.
 */
internal class FrostedBackgroundCanvas(bitmap: Bitmap) : Canvas(bitmap) {
    private val copies = WeakHashMap<Bitmap, Bitmap>()
    private val source = Rect()
    private val destination = RectF()

    override fun drawBitmap(bitmap: Bitmap, left: Float, top: Float, paint: Paint?) {
        val copy = softwareCopy(bitmap) ?: return super.drawBitmap(bitmap, left, top, paint)
        destination.set(
            left, top, left + bitmap.getScaledWidth(this), top + bitmap.getScaledHeight(this),
        )
        super.drawBitmap(copy, null, destination, paint)
    }

    override fun drawBitmap(bitmap: Bitmap, src: Rect?, dst: RectF, paint: Paint?) {
        val copy = softwareCopy(bitmap) ?: return super.drawBitmap(bitmap, src, dst, paint)
        super.drawBitmap(copy, scaled(src, bitmap, copy), dst, paint)
    }

    override fun drawBitmap(bitmap: Bitmap, src: Rect?, dst: Rect, paint: Paint?) {
        val copy = softwareCopy(bitmap) ?: return super.drawBitmap(bitmap, src, dst, paint)
        super.drawBitmap(copy, scaled(src, bitmap, copy), dst, paint)
    }

    override fun drawBitmap(bitmap: Bitmap, matrix: Matrix, paint: Paint?) {
        val copy = softwareCopy(bitmap) ?: return super.drawBitmap(bitmap, matrix, paint)
        save()
        concat(matrix)
        destination.set(0f, 0f, bitmap.width.toFloat(), bitmap.height.toFloat())
        super.drawBitmap(copy, null, destination, paint)
        restore()
    }

    private fun softwareCopy(bitmap: Bitmap): Bitmap? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return null
        if (bitmap.config != Bitmap.Config.HARDWARE) return null
        return copies[bitmap] ?: bitmap.copy(Bitmap.Config.ARGB_8888, false)?.let { full ->
            val width = max(1, bitmap.width / DOWNSCALE)
            val height = max(1, bitmap.height / DOWNSCALE)
            Bitmap.createScaledBitmap(full, width, height, true).also { copies[bitmap] = it }
        }
    }

    private fun scaled(src: Rect?, bitmap: Bitmap, copy: Bitmap): Rect? {
        if (src == null) return null
        source.set(
            src.left * copy.width / bitmap.width,
            src.top * copy.height / bitmap.height,
            max(1, src.right * copy.width / bitmap.width),
            max(1, src.bottom * copy.height / bitmap.height),
        )
        return source
    }
}
