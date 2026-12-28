package com.alimuzaffar.sample.frostedbackground

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.SeekBar
import android.widget.TextView
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.viewinterop.AndroidView
import com.alimuzaffar.lib.widgets.FrostedBackgroundView

/** The XML version, for apps that do not use Compose. */
@Composable
internal fun ViewSample(modifier: Modifier) {
    AndroidView(
        modifier = modifier,
        factory = { context ->
            LayoutInflater.from(context).inflate(R.layout.view_frosted, null).apply { setUp(this) }
        },
    )
}

private fun setUp(root: View) {
    val text = root.findViewById<View>(R.id.text)
    val cards = root.findViewById<View>(R.id.cards)
    root.findViewById<TextView>(R.id.toggle).setOnClickListener {
        val showCards = cards.visibility != View.VISIBLE
        cards.visibility = if (showCards) View.VISIBLE else View.GONE
        text.visibility = if (showCards) View.GONE else View.VISIBLE
        (it as TextView).setText(if (showCards) R.string.show_text else R.string.show_cards)
    }

    val toolbar = root.findViewById<FrostedBackgroundView>(R.id.toolbar)
    val rounded = mutableListOf<FrostedBackgroundView>(root.findViewById(R.id.controls))
    val list = root.findViewById<ViewGroup>(R.id.card_list)
    for (card in root.resources.getStringArray(R.array.cards)) {
        val view = LayoutInflater.from(root.context).inflate(R.layout.item_card, list, false)
        view.findViewById<TextView>(R.id.card_text).text = card
        list.addView(view)
        rounded += view as FrostedBackgroundView
    }

    val density = root.resources.displayMetrics.density
    root.findViewById<SeekBar>(R.id.blur).onChange { value ->
        (rounded + toolbar).forEach { it.blurRadius = value * density }
    }
    root.findViewById<SeekBar>(R.id.tint).onChange { value ->
        (rounded + toolbar).forEach { it.tint = tintColor(value - 100f).toArgb() }
    }
    root.findViewById<SeekBar>(R.id.corners).onChange { value ->
        rounded.forEach { it.cornerRadius = value * density }
    }
}

internal fun SeekBar.onChange(action: (Int) -> Unit) {
    setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) =
            action(progress)

        override fun onStartTrackingTouch(seekBar: SeekBar) = Unit
        override fun onStopTrackingTouch(seekBar: SeekBar) = Unit
    })
}
