package com.alimuzaffar.lib.widgets

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Looper
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import com.alimuzaffar.lib.widgets.frostedbackground.R
import java.io.File
import java.time.Duration
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowChoreographer

/**
 * Tests the software blur, the only one that Robolectric can draw. Which views are captured, and
 * when, is the same with the GPU.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Suppress("DEPRECATION") // buildAttributeSet, which has no simple replacement.
@Config(sdk = [28, 35], qualifiers = "w360dp-h640dp-xhdpi")
class FrostedBackgroundViewTest {
    private class CountingView(context: Context, attrs: AttributeSet? = null) :
        FrostedBackgroundView(context, attrs) {
        var invalidations = 0

        override fun invalidate() {
            super.invalidate()
            invalidations++
        }
    }

    /** Black and white stripes, each [STRIPE] pixels high. */
    private class Stripes(context: Context) : View(context) {
        private val paint = Paint()

        override fun onDraw(canvas: Canvas) {
            canvas.drawColor(Color.WHITE)
            for (y in 0 until 4000 step 2 * STRIPE) {
                canvas.drawRect(0f, y.toFloat(), width.toFloat(), y + STRIPE.toFloat(), paint)
            }
        }
    }

    private lateinit var controller: ActivityController<Activity>
    private lateinit var parent: FrameLayout
    private val context get() = controller.get()

    @Before
    fun setUp() {
        ShadowChoreographer.setPaused(true)
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(16))
        controller = Robolectric.buildActivity(Activity::class.java)
        context.setTheme(android.R.style.Theme_Material_Light_NoActionBar)
        controller.setup()
        context.window.setBackgroundDrawable(ColorDrawable(Color.GREEN))
        parent = FrameLayout(context)
        context.setContentView(parent)
        frames()
    }

    private fun frames(count: Int = 3) = repeat(count) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(16))
    }

    private fun add(view: View, x: Int, y: Int, size: Int = SIZE) = view.also {
        parent.addView(it, FrameLayout.LayoutParams(size, size, Gravity.TOP or Gravity.LEFT).apply {
            leftMargin = x
            topMargin = y
        })
    }

    private fun block(color: Int) = View(context).apply { setBackgroundColor(color) }

    private fun frosted(tint: Int = 0) = CountingView(context).apply { this.tint = tint }

    private fun picture(name: String? = null): Bitmap {
        frames()
        val picture = Bitmap.createBitmap(parent.width, parent.height, Bitmap.Config.ARGB_8888)
        context.window.decorView.draw(Canvas(picture))
        if (name != null) {
            File("build/frames").apply { mkdirs() }.resolve("$name-${Build.VERSION.SDK_INT}.png")
                .outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        return picture
    }

    private fun assertColor(expected: Int, actual: Int) {
        val isClose = listOf(0, 8, 16, 24).all {
            abs((expected ushr it and 0xFF) - (actual ushr it and 0xFF)) <= 2
        }
        assertTrue("${Integer.toHexString(expected)} ${Integer.toHexString(actual)}", isClose)
    }

    private fun gray(picture: Bitmap, x: Int, y: Int) = Color.red(picture.getPixel(x, y))

    @Test
    fun `blurs what is behind and draws children sharp`() {
        add(Stripes(context), 0, 0, 720)
        val view = add(frosted(), 100, 100) as FrameLayout
        view.addView(block(Color.RED), FrameLayout.LayoutParams(50, 50, Gravity.CENTER))
        val picture = picture("blur")
        // Next to the view, and in it.
        assertEquals(0, gray(picture, 50, 8 * STRIPE + STRIPE / 2))
        assertTrue(gray(picture, 150, 8 * STRIPE + STRIPE / 2) in 40..140)
        assertEquals(Color.RED, picture.getPixel(200, 200))
    }

    @Test
    fun `only shows what is behind it`() {
        val view = add(frosted(), 100, 100)
        add(block(Color.RED), 100, 100, 50)
        assertColor(Color.GREEN, picture().getPixel(200, 200))
        // On top of the view, because it is higher.
        add(block(Color.BLUE), 100, 100).elevation = 5f
        parent.removeView(view)
        parent.addView(view)
        picture()
        view.elevation = 10f
        assertColor(Color.BLUE, picture().getPixel(200, 200))
    }

    @Test
    fun `follows the scroll position without a frame of delay`() {
        val scroller = FrameLayout(context)
        scroller.addView(block(Color.RED), FrameLayout.LayoutParams(720, 2000))
        scroller.addView(
            block(Color.BLUE),
            FrameLayout.LayoutParams(720, 2000).apply { topMargin = 2000 },
        )
        add(scroller, 0, 0, 720)
        add(frosted(), 100, 100)
        assertColor(Color.RED, picture().getPixel(200, 200))
        scroller.scrollTo(0, 2000)
        parent.viewTreeObserver.dispatchOnPreDraw()
        val picture = Bitmap.createBitmap(parent.width, parent.height, Bitmap.Config.ARGB_8888)
        parent.draw(Canvas(picture))
        assertColor(Color.BLUE, picture.getPixel(200, 200))
    }

    @Test
    fun `does nothing when nothing changes`() {
        add(Stripes(context), 0, 0, 720)
        val below = add(frosted(), 100, 100) as CountingView
        val above = add(frosted(), 200, 200) as CountingView
        picture()
        frames(10)
        below.invalidations = 0
        above.invalidations = 0
        var draws = 0
        parent.viewTreeObserver.addOnPreDrawListener { draws++; true }
        frames(10)
        assertEquals(0, draws)
        // Something else in the window changes.
        parent.viewTreeObserver.dispatchOnPreDraw()
        assertEquals(0, below.invalidations + above.invalidations)
    }

    @Test
    fun `controls work at runtime`() {
        add(Stripes(context), 0, 0, 720)
        val view = add(frosted(), 100, 100) as CountingView
        val y = 8 * STRIPE + STRIPE / 2
        val normal = gray(picture(), 200, y)
        view.blurRadius = 60f
        assertTrue(gray(picture(), 200, y) > normal)
        view.blurRadius = 0f
        assertEquals(0, gray(picture(), 200, y))
        view.tint = 0x80FFFFFF.toInt()
        assertEquals(128, gray(picture(), 200, y))
        view.tint = Color.BLACK
        assertEquals(0, gray(picture(), 200, y + STRIPE))
        view.cornerRadius = 100f
        val picture = picture("corners")
        assertEquals(255, gray(picture, 102, 100 + STRIPE / 2))
        assertEquals(0, gray(picture, 200, 100 + STRIPE / 2))
    }

    @Test
    fun `has no border at the edges of the window`() {
        add(block(Color.RED), 0, 0, 2000)
        add(frosted().apply { blurRadius = 50f }, 0, 0)
        val picture = picture()
        for (x in listOf(0, 1, 100, SIZE - 1)) assertColor(Color.RED, picture.getPixel(x, 0))
    }

    @Test
    fun `can be moved, rotated, scaled, nested and overlapped`() {
        add(Stripes(context), 0, 0, 720)
        val view = add(frosted(0x33FFFFFF), 100, 100) as CountingView
        view.rotation = 30f
        view.cornerRadius = 40f
        view.addView(
            frosted(0x66FF0000).apply { blurRadius = 1f },
            FrameLayout.LayoutParams(80, 80, Gravity.CENTER),
        )
        add(frosted(0x6600FF00), 220, 220).apply {
            translationX = 20f
            scaleX = 1.5f
        }
        add(frosted(0x660000FF), 600, 600).scaleX = 0f
        val picture = picture("nested")
        // The inner view shows the blur of the outer one.
        assertTrue(Color.green(picture.getPixel(200, 8 * STRIPE + STRIPE / 2)) > 20)
    }

    @Test
    fun `leaves out what can not be drawn, and only that long`() {
        var draws = 0
        var isBroken = true
        val screenWidth = parent.width
        add(block(Color.RED), 0, 0, 720)
        add(object : View(context) {
            override fun onDraw(canvas: Canvas) {
                draws++
                // As with a shader that has a hardware bitmap.
                require(!isBroken || canvas.width == screenWidth)
                canvas.drawColor(Color.BLUE)
            }
        }, 0, 0, 720)
        val view = add(frosted().apply { isGpuAllowed = false }, 100, 100)
        repeat(5) {
            view.invalidate()
            frames(1)
        }
        assertColor(Color.RED, picture().getPixel(200, 200))
        // Once for the capture, however often it failed before.
        draws = 0
        isBroken = false
        view.viewTreeObserver.dispatchOnPreDraw()
        assertEquals(1, draws)
        assertColor(Color.BLUE, picture().getPixel(200, 200))
    }

    @Test
    fun `can be removed and added again`() {
        add(block(Color.RED), 0, 0, 720)
        val view = add(frosted(), 100, 100)
        picture()
        parent.removeView(view)
        picture()
        parent.addView(view)
        assertColor(Color.RED, picture().getPixel(200, 200))
        view.visibility = View.INVISIBLE
        picture()
        parent.getChildAt(0).setBackgroundColor(Color.BLUE)
        view.visibility = View.VISIBLE
        assertColor(Color.BLUE, picture().getPixel(200, 200))
    }

    @Test
    fun `reads its attributes`() {
        val attrs = Robolectric.buildAttributeSet()
            .addAttribute(R.attr.frostedBlurRadius, "10dp")
            .addAttribute(R.attr.frostedTint, "#80000000")
            .addAttribute(R.attr.frostedCornerRadius, "4dp")
            .build()
        val view = FrostedBackgroundView(context, attrs)
        assertEquals(20f, view.blurRadius)
        assertEquals(0x80000000.toInt(), view.tint)
        assertEquals(8f, view.cornerRadius)
        assertEquals(12f, FrostedBackgroundView(context).blurRadius)
        assertEquals(0x33FFFFFF, FrostedBackgroundView(context).tint)
    }

    private companion object {
        const val SIZE = 200
        const val STRIPE = 20
    }
}
