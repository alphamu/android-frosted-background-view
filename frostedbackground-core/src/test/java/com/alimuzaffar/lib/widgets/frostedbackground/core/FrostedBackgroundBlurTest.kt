package com.alimuzaffar.lib.widgets.frostedbackground.core

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.abs
import kotlin.math.exp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val SIZE = 400

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [28, 35])
class FrostedBackgroundBlurTest {
    private val blur = FrostedBackgroundBlur()
    private val all = Rect(0, 0, SIZE, SIZE)

    private fun update(region: Rect = all, radius: Float = 40f, draw: (Canvas) -> Unit) =
        blur.update(region, SIZE, SIZE, radius, draw)

    private fun picture(): Bitmap {
        val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply { shader = blur.shader }
        return Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
            .also { Canvas(it).drawRect(0f, 0f, SIZE.toFloat(), SIZE.toFloat(), paint) }
    }

    @Test
    fun `one color stays the same up to the edges`() {
        for (radius in listOf(0.1f, 1f, 7f, 40f, 300f)) {
            update(radius = radius) { it.drawColor(0xFF3377FF.toInt()) }
            val picture = picture()
            for (x in listOf(0, 1, 200, 398, 399)) for (y in listOf(0, 200, 399)) {
                assertEquals("$radius $x $y", 0xFF3377FF.toInt(), picture.getPixel(x, y))
            }
        }
    }

    @Test
    fun `an edge is blurred like RenderEffect does`() {
        val black = Paint()
        update(radius = 40f) {
            it.drawColor(Color.WHITE)
            it.drawRect(200f, 0f, 400f, 400f, black)
        }
        val picture = picture()
        val sigma = 40 * 0.57735 + 0.5
        for (x in 100..300 step 10) {
            var covered = 0.0
            for (i in -100..100) if (x + i < 200) covered += exp(-i * i / (2 * sigma * sigma))
            val expected = 255 * covered / (sigma * 2.50663)
            assertTrue("$x", abs(expected - Color.red(picture.getPixel(x, 200))) < 8)
        }
    }

    @Test
    fun `a larger radius never blurs less`() {
        val black = Paint()
        val steps = (0..80).map { radius ->
            update(radius = radius.toFloat()) {
                it.drawColor(Color.WHITE)
                it.drawRect(200f, 0f, 400f, 400f, black)
            }
            Color.red(picture().getPixel(180, 200))
        }
        assertEquals(steps.sortedDescending(), steps)
        assertTrue(steps.toString(), steps.zipWithNext().all { (a, b) -> a - b < 16 })
    }

    @Test
    fun `tells whether anything changed`() {
        assertTrue(update { it.drawColor(Color.RED) })
        assertFalse(update { it.drawColor(Color.RED) })
        assertTrue(update { it.drawColor(Color.BLUE) })
        assertTrue(update(radius = 41f) { it.drawColor(Color.BLUE) })
        assertTrue(update(Rect(0, 0, 200, 200), 41f) { it.drawColor(Color.BLUE) })
        assertTrue(update(Rect()) { })
        assertNull(blur.shader)
        assertFalse(update(Rect()) { })
    }

    @Test
    fun `content that only the GPU can draw is left out`() {
        val hardware = Bitmap.createBitmap(40, 40, Bitmap.Config.ARGB_8888)
            .copy(Bitmap.Config.HARDWARE, false) ?: return
        val paint = Paint().apply {
            shader = BitmapShader(hardware, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        }
        update {
            it.drawColor(Color.GREEN)
            it.drawCircle(200f, 200f, 100f, paint)
        }
        assertNotNull(blur.shader)
        assertEquals(Color.GREEN, picture().getPixel(10, 10))
    }

    @Test
    fun `hardware bitmaps are drawn`() {
        val hardware = Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888)
            .apply { eraseColor(Color.RED) }.copy(Bitmap.Config.HARDWARE, false) ?: return
        val right = Rect(200, 0, 400, 200)
        update(radius = 1f) {
            it.drawBitmap(hardware, 0f, 0f, null)
            it.drawBitmap(hardware, Rect(100, 100, 200, 200), right, null)
            it.drawBitmap(hardware, null, RectF(0f, 200f, 200f, 400f), null)
            it.drawBitmap(hardware, Matrix().apply { setTranslate(200f, 200f) }, null)
        }
        val picture = picture()
        for (x in listOf(100, 300)) for (y in listOf(100, 300)) {
            assertEquals("$x $y", Color.RED, picture.getPixel(x, y))
        }
    }

    @Test
    fun `works again after a release`() {
        update { it.drawColor(Color.RED) }
        blur.release()
        assertNull(blur.shader)
        assertTrue(update { it.drawColor(Color.RED) })
        assertEquals(Color.RED, picture().getPixel(200, 200))
    }

    @Test
    fun `the region stays inside the backdrop and on its grid`() {
        val region = Rect()
        region.setFrostedRegion(300, 100, RectF(-501f, -10f, 579f, 2390f))
        assertEquals(Rect(-65, -10, 364, 164), region)
        assertEquals(0, (region.left + 501) % DOWNSCALE)
        region.setFrostedRegion(300, 100, RectF(400f, 0f, 500f, 100f))
        assertTrue(region.isEmpty)
    }
}
