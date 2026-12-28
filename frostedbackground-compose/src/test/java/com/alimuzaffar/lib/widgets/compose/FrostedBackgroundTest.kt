package com.alimuzaffar.lib.widgets.compose

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import java.io.File
import kotlin.math.abs
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val STRIPE = 20

/** Tests the software blur, the only one that Robolectric can draw. One dp is one pixel. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [28, 35], qualifiers = "w400dp-h600dp-mdpi")
class FrostedBackgroundTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    /** Shows [content] and draws it once, because a source that was never drawn is still empty. */
    private fun show(content: @Composable () -> Unit) {
        rule.setContent(content)
        picture()
    }

    private fun picture(name: String? = null): Bitmap {
        rule.waitForIdle()
        return rule.runOnUiThread {
            val content = rule.activity.findViewById<android.view.View>(android.R.id.content)
            val picture = Bitmap.createBitmap(400, 500, Bitmap.Config.ARGB_8888)
            content.viewTreeObserver.dispatchOnPreDraw()
            content.draw(Canvas(picture))
            if (name != null) {
                File("build/frames").apply { mkdirs() }
                    .resolve("$name-${Build.VERSION.SDK_INT}.png")
                    .outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
            picture
        }
    }

    private fun assertColor(expected: Color, actual: Int) {
        val isClose = listOf(0, 8, 16, 24).all {
            abs((expected.toArgb() ushr it and 0xFF) - (actual ushr it and 0xFF)) <= 2
        }
        assertTrue("$expected ${Integer.toHexString(actual)}", isClose)
    }

    private fun gray(picture: Bitmap, x: Int, y: Int) =
        android.graphics.Color.red(picture.getPixel(x, y))

    @Composable
    private fun Stripes(modifier: Modifier) {
        Box(
            modifier.drawBehind {
                drawRect(Color.White)
                for (y in 0 until size.height.toInt() step 2 * STRIPE) {
                    drawRect(Color.Black, Offset(0f, y.toFloat()), Size(size.width, STRIPE.toFloat()))
                }
            },
        )
    }

    @Test
    fun `controls work at runtime`() {
        var radius by mutableStateOf(12.dp)
        var tint by mutableStateOf(Color.Transparent)
        var shape by mutableStateOf<Shape>(RectangleShape)
        show {
            val state = rememberFrostedBackgroundState()
            Box {
                Stripes(Modifier.fillMaxSize().frostedSource(state))
                Box(
                    Modifier.offset(100.dp, 100.dp).size(200.dp)
                        .frostedBackground(state, radius, tint, shape),
                )
            }
        }
        val y = 8 * STRIPE + STRIPE / 2
        val normal = gray(picture("blur"), 200, y)
        assertTrue("$normal", normal in 40..140)
        radius = 60.dp
        assertTrue(gray(picture(), 200, y) > normal)
        radius = 0.dp
        assertEquals(0, gray(picture(), 200, y))
        tint = Color.White.copy(alpha = 0.5f)
        assertEquals(128, gray(picture(), 200, y))
        tint = Color.Black
        assertEquals(0, gray(picture(), 200, y + STRIPE))
        shape = RoundedCornerShape(60.dp)
        val picture = picture("corners")
        assertEquals(255, gray(picture, 102, 100 + STRIPE / 2))
        assertEquals(0, gray(picture, 200, 100 + STRIPE / 2))
    }

    @Test
    fun `follows the scroll position without a frame of delay`() {
        lateinit var scroll: ScrollState
        show {
            val state = rememberFrostedBackgroundState()
            scroll = rememberScrollState()
            Box(Modifier.fillMaxSize()) {
                Column(Modifier.frostedSource(state).verticalScroll(scroll)) {
                    Stripes(Modifier.fillMaxWidth().height(4000.dp))
                }
                Box(
                    Modifier.offset(0.dp, 100.dp).size(200.dp)
                        .frostedBackground(state, 12.dp, Color.Transparent),
                )
            }
        }
        val y = 8 * STRIPE + STRIPE / 2
        val black = gray(picture(), 100, y)
        rule.runOnUiThread { runBlocking { scroll.scrollTo(STRIPE) } }
        val white = gray(picture(), 100, y)
        assertTrue("$black $white", black in 40..125 && white in 130..215)
    }

    @Test
    fun `only draws the tint without a source, or inside of it`() {
        var hasSource by mutableStateOf(true)
        show {
            val state = rememberFrostedBackgroundState()
            val other = rememberFrostedBackgroundState()
            Box(Modifier.fillMaxSize()) {
                if (hasSource) {
                    Box(Modifier.fillMaxSize().frostedSource(state).background(Color.Red)) {
                        Box(Modifier.size(50.dp).frostedBackground(state, tint = Color.Blue))
                    }
                }
                Box(
                    Modifier.offset(100.dp).size(50.dp)
                        .frostedBackground(state, tint = Color.Transparent),
                )
                Box(Modifier.offset(200.dp).size(50.dp).frostedBackground(other, tint = Color.Blue))
            }
        }
        var picture = picture()
        assertColor(Color.Blue, picture.getPixel(25, 25))
        assertColor(Color.Red, picture.getPixel(125, 25))
        assertColor(Color.Blue, picture.getPixel(225, 25))
        hasSource = false
        picture = picture()
        assertTrue(picture.getPixel(125, 25) != Color.Red.toArgb())
    }

    @Test
    fun `can be rotated, and be behind another one`() {
        show {
            val back = rememberFrostedBackgroundState()
            val both = rememberFrostedBackgroundState()
            Box {
                Box(Modifier.frostedSource(both)) {
                    Stripes(Modifier.fillMaxSize().frostedSource(back))
                    Box(
                        Modifier.offset(50.dp, 50.dp).graphicsLayer { rotationZ = 30f }
                            .size(200.dp)
                            .frostedBackground(back, shape = CutCornerShape(30.dp)),
                    )
                }
                Box(
                    Modifier.offset(200.dp, 200.dp).size(150.dp).frostedBackground(
                        both, 4.dp, Color(0x6600FF00), RoundedCornerShape(topStart = 40.dp),
                    ),
                )
            }
        }
        val picture = picture("nested")
        // White stays white in the middle of a stripe only where nothing is frosted.
        assertEquals(255, gray(picture, 10, 7 * STRIPE + STRIPE / 2))
        assertTrue(gray(picture, 150, 7 * STRIPE + STRIPE / 2) < 250)
    }

    @Test
    fun `does nothing when nothing changes`() {
        var isRed by mutableStateOf(true)
        show {
            val state = rememberFrostedBackgroundState()
            Box(Modifier.fillMaxSize()) {
                Box(
                    Modifier.fillMaxSize().frostedSource(state)
                        .drawBehind { drawRect(if (isRed) Color.Red else Color.Blue) },
                )
                Box(
                    Modifier.size(100.dp)
                        .frostedBackground(state, tint = Color.Transparent),
                )
            }
        }
        picture()
        val viewTree = rule.activity.window.decorView.viewTreeObserver
        var frames = 0
        rule.runOnUiThread { viewTree.addOnPreDrawListener { frames++; true } }
        rule.waitForIdle()
        frames = 0
        rule.mainClock.advanceTimeBy(500)
        rule.waitForIdle()
        assertEquals(0, frames)
        isRed = false
        assertColor(Color.Blue, picture().getPixel(50, 50))
    }
}
