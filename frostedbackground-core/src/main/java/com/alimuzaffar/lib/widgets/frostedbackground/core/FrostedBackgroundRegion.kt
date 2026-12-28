package com.alimuzaffar.lib.widgets.frostedbackground.core

import android.graphics.Rect
import android.graphics.RectF
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Blurring blends in what is next to a widget, so this many pixels around it are captured too. */
public const val FROSTED_BACKGROUND_MARGIN: Int = 64

/** One pixel of the software blur covers this many pixels of the screen in each direction. */
internal const val DOWNSCALE = 4

/**
 * Sets this to the part of [backdrop] that a widget of the given size has to capture. Everything is
 * in the coordinates of the widget. Empty if there is nothing to capture.
 *
 * The region starts at a multiple of [DOWNSCALE] from the start of the backdrop. A widget that moves
 * over a still picture then always blurs the same pixels, otherwise the blur would shimmer.
 */
public fun Rect.setFrostedRegion(width: Int, height: Int, backdrop: RectF) {
    left = regionStart(backdrop.left.roundToInt())
    top = regionStart(backdrop.top.roundToInt())
    right = min(width + FROSTED_BACKGROUND_MARGIN, backdrop.right.roundToInt())
    bottom = min(height + FROSTED_BACKGROUND_MARGIN, backdrop.bottom.roundToInt())
    if (right <= left || bottom <= top) setEmpty()
}

private fun regionStart(backdropStart: Int): Int {
    val skipped = max(0, -FROSTED_BACKGROUND_MARGIN - backdropStart)
    return backdropStart + skipped / DOWNSCALE * DOWNSCALE
}
