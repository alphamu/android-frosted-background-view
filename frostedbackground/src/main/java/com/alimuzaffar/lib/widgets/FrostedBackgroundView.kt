package com.alimuzaffar.lib.widgets

import android.content.Context
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.os.Build
import android.util.AttributeSet
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.ViewTreeObserver
import android.widget.FrameLayout
import com.alimuzaffar.lib.widgets.frostedbackground.R
import com.alimuzaffar.lib.widgets.frostedbackground.core.FROSTED_BACKGROUND_MARGIN
import com.alimuzaffar.lib.widgets.frostedbackground.core.FrostedBackgroundBlur
import com.alimuzaffar.lib.widgets.frostedbackground.core.setFrostedRegion
import kotlin.math.min

/**
 * A layout that shows what is behind it blurred and tinted, like frosted glass, with its children on
 * top. It works anywhere in a layout and follows whatever scrolls or moves behind it.
 *
 * Before each frame of the window it draws the views behind it once more, into its own background:
 * those that come before it, or before one of its parents, in the drawing order. So it never draws
 * itself, and frosted views that overlap show each other.
 *
 * Created by Ali Muzaffar.
 */
public open class FrostedBackgroundView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
    defStyleRes: Int = 0,
) : FrameLayout(context, attrs, defStyleAttr, defStyleRes) {

    /** How far the background is blurred, in pixels. 0 for no blur. */
    public var blurRadius: Float = 0f
        set(value) {
            field = value.coerceAtLeast(0f)
            invalidate()
        }

    /** The color over the blurred background. Its alpha is the strength of the tint. */
    public var tint: Int
        get() = tintPaint.color
        set(value) {
            tintPaint.color = value
            invalidate()
        }

    /** The radius of the corners of the background, in pixels. Does not cut off children. */
    public var cornerRadius: Float = 0f
        set(value) {
            field = value.coerceAtLeast(0f)
            invalidateOutline()
            invalidate()
        }

    private val tintPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val blurPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    /** Null if the GPU can not blur, then [blur] does it. */
    private var node: FrostedBackgroundNode? = null
    private val blur = FrostedBackgroundBlur()

    /** This view and its parents, up to the root. Only filled during a capture. */
    private val path = ArrayList<View>()
    private val viewsBehind = ArrayList<View>()
    private val rootToView = Matrix()
    private val viewToRoot = Matrix()

    /** The bounds of the root, in the coordinates of this view. */
    private val root = RectF()
    private val region = Rect()
    private val captured: (Canvas) -> Unit = { drawBehind(it) }
    private val onPreDraw = ViewTreeObserver.OnPreDrawListener { captureBehind(); true }

    internal var isGpuAllowed = true

    init {
        val density = resources.displayMetrics.density
        val ta = context.obtainStyledAttributes(
            attrs, R.styleable.FrostedBackgroundView, defStyleAttr, defStyleRes,
        )
        try {
            blurRadius =
                ta.getDimension(R.styleable.FrostedBackgroundView_frostedBlurRadius, 6 * density)
            tint = ta.getColor(R.styleable.FrostedBackgroundView_frostedTint, 0x33FFFFFF)
            cornerRadius = ta.getDimension(R.styleable.FrostedBackgroundView_frostedCornerRadius, 0f)
        } finally {
            ta.recycle()
        }
        setWillNotDraw(false)
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) =
                outline.setRoundRect(0, 0, view.width, view.height, cornerRadius)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && isHardwareAccelerated && isGpuAllowed) {
            node = FrostedBackgroundNode()
        }
        viewTreeObserver.addOnPreDrawListener(onPreDraw)
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        viewTreeObserver.removeOnPreDrawListener(onPreDraw)
        node?.release()
        node = null
        blur.release()
    }

    // region Capture

    /**
     * Runs before every frame, whatever caused it. If something behind this view changes, there is
     * a frame, and if nothing in the window changes there is none.
     */
    private fun captureBehind() {
        val node = node
        val isVisible = blurRadius > 0 && isShown && getGlobalVisibleRect(region)
        if (node == null) {
            // Asks for one more frame, which finds that nothing changed unless it did.
            if (isVisible && updateBlur()) invalidate()
            return
        }
        if (isVisible) {
            locate()
            if (!region.isEmpty) {
                node.setBlurRadius(blurRadius)
                node.setShape(region, width, height, cornerRadius)
                node.record(region, captured)
                path.clear()
                return
            }
        }
        node.release()
    }

    private fun updateBlur(): Boolean {
        locate()
        val changed = blur.update(
            region,
            min(width, path.last().width) + 2 * FROSTED_BACKGROUND_MARGIN,
            min(height, path.last().height) + 2 * FROSTED_BACKGROUND_MARGIN,
            blurRadius,
            captured,
        )
        path.clear()
        return changed
    }

    /** Finds out where this view is, and which [region] to capture. */
    private fun locate() {
        path.clear()
        viewToRoot.reset()
        var view: View = this
        while (true) {
            path += view
            val parent = view.parent as? ViewGroup ?: break
            viewToRoot.postConcat(view.matrix)
            viewToRoot.postTranslate(
                (view.left - parent.scrollX).toFloat(), (view.top - parent.scrollY).toFloat(),
            )
            view = parent
        }
        if (viewToRoot.invert(rootToView)) {
            root.set(0f, 0f, view.width.toFloat(), view.height.toFloat())
            rootToView.mapRect(root)
            region.setFrostedRegion(width, height, root)
        } else {
            region.setEmpty() // Scaled to nothing.
        }
    }

    /** Draws everything that is behind this view, from the root down to its siblings. */
    private fun drawBehind(canvas: Canvas) {
        canvas.concat(rootToView)
        for (i in path.lastIndex downTo 1) {
            val parent = path[i] as ViewGroup
            val child = path[i - 1]
            parent.background?.let {
                it.setBounds(0, 0, parent.width, parent.height)
                it.draw(canvas)
            }
            if (parent is FrostedBackgroundView) parent.drawFrost(canvas)

            canvas.translate(-parent.scrollX.toFloat(), -parent.scrollY.toFloat())
            findViewsBehind(parent, child)
            // Any ViewGroup can draw any view this way. With the GPU this only refers to what the
            // view has drawn already, and it takes care of the position, alpha and animations.
            for (view in viewsBehind) drawChild(canvas, view, drawingTime)
            viewsBehind.clear()
            canvas.translate(child.left.toFloat(), child.top.toFloat())
            canvas.concat(child.matrix)
        }
    }

    /** Fills [viewsBehind] with the visible views that [parent] draws before [child], in order. */
    private fun findViewsBehind(parent: ViewGroup, child: View) {
        viewsBehind.clear() // Not empty if drawing one of them failed.
        val childIndex = parent.indexOfChild(child)
        for (i in 0 until parent.childCount) {
            val view = parent.getChildAt(i)
            if (view === child || (view.visibility != VISIBLE && view.animation == null)) continue
            if (view.z > child.z || (view.z == child.z && i > childIndex)) continue
            var position = viewsBehind.size
            while (position > 0 && viewsBehind[position - 1].z > view.z) position--
            viewsBehind.add(position, view)
        }
    }

    // endregion

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        drawFrost(canvas)
    }

    private fun drawFrost(canvas: Canvas) {
        val node = node
        if (blurRadius > 0 && node != null && canvas.isHardwareAccelerated &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        ) {
            node.draw(canvas)
        } else if (blurRadius > 0) {
            // Usually up to date already, but not if someone draws a GPU blurred view to a bitmap.
            if (node != null) updateBlur()
            blur.shader?.let {
                blurPaint.shader = it
                drawShape(canvas, blurPaint)
            }
        }
        drawShape(canvas, tintPaint)
    }

    private fun drawShape(canvas: Canvas, paint: Paint) {
        canvas.drawRoundRect(
            0f, 0f, width.toFloat(), height.toFloat(), cornerRadius, cornerRadius, paint,
        )
    }
}
