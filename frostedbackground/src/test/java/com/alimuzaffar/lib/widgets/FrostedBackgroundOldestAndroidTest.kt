package com.alimuzaffar.lib.widgets

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.Looper
import android.view.View
import android.widget.FrameLayout
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * Robolectric can not render on these versions, this checks that no newer API is called. It does not
 * support API 23, which is left to lint.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [24, 25])
class FrostedBackgroundOldestAndroidTest {
    @Test
    fun `captures and draws`() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        val parent = FrameLayout(activity)
        val behind = View(activity).apply { setBackgroundColor(Color.RED) }
        val view = FrostedBackgroundView(activity)
        parent.addView(behind)
        parent.addView(view, 200, 200)
        activity.setContentView(parent)
        shadowOf(Looper.getMainLooper()).idle()
        val canvas = Canvas(Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888))
        repeat(3) {
            view.blurRadius = 10f * it
            view.cornerRadius = 5f * it
            view.viewTreeObserver.dispatchOnPreDraw()
            view.draw(canvas)
        }
        parent.removeView(view)
    }
}
