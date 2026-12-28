package com.alimuzaffar.sample.frostedbackground

import android.widget.SeekBar
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.alimuzaffar.lib.widgets.compose.frostedBackground
import com.alimuzaffar.lib.widgets.compose.frostedSource
import com.alimuzaffar.lib.widgets.compose.rememberFrostedBackgroundState

/** With a shadow, so that it can be read on any background. */
private val WhiteText = TextStyle(Color.White, 16.sp, shadow = Shadow(blurRadius = 6f))

@Composable
internal fun ComposeSample(modifier: Modifier) {
    var showCards by rememberSaveable { mutableStateOf(false) }
    var blur by rememberSaveable { mutableFloatStateOf(6f) }
    var tint by rememberSaveable { mutableFloatStateOf(20f) }
    var corners by rememberSaveable { mutableFloatStateOf(8f) }
    val shape = RoundedCornerShape(corners.dp)
    val content = rememberFrostedBackgroundState()

    Box(modifier) {
        Box(Modifier.fillMaxSize().frostedSource(content)) {
            if (showCards) {
                val picture = rememberFrostedBackgroundState()
                Image(
                    painterResource(R.drawable.baking),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize().frostedSource(picture),
                    contentScale = ContentScale.Crop,
                )
                Cards(Modifier.frostedBackground(picture, blur.dp, tintColor(tint), shape))
            } else {
                Text()
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .height(56.dp)
                .frostedBackground(content, blur.dp, tintColor(tint))
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicText(
                stringResource(R.string.app_name),
                style = WhiteText.copy(fontWeight = FontWeight.Bold, fontSize = 18.sp),
            )
            BasicText(
                stringResource(if (showCards) R.string.show_text else R.string.show_cards),
                Modifier.clickable(role = Role.Button) { showCards = !showCards }.padding(8.dp),
                style = WhiteText,
            )
        }
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp)
                .frostedBackground(content, blur.dp, tintColor(tint), shape)
                .padding(8.dp),
        ) {
            Slider(stringResource(R.string.blur), blur, 0..25) { blur = it }
            Slider(stringResource(R.string.tint), tint, -100..100) { tint = it }
            Slider(stringResource(R.string.corners), corners, 0..40) { corners = it }
        }
    }
}

@Composable
private fun Text() {
    Column(Modifier.fillMaxSize().background(Color.White).verticalScroll(rememberScrollState())) {
        Image(
            painterResource(R.drawable.background),
            contentDescription = null,
            modifier = Modifier.fillMaxWidth(),
            contentScale = ContentScale.FillWidth,
        )
        BasicText(
            stringResource(R.string.large_text),
            Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 200.dp),
        )
    }
}

@Composable
private fun Cards(cardModifier: Modifier) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 32.dp, top = 88.dp, end = 32.dp, bottom = 200.dp),
        verticalArrangement = Arrangement.spacedBy(32.dp),
    ) {
        for (card in stringArrayResource(R.array.cards)) {
            BasicText(card, cardModifier.fillMaxWidth().padding(16.dp), style = WhiteText)
        }
    }
}

/** Foundation has no slider, so this borrows the one for Views. */
@Composable
private fun Slider(name: String, value: Float, range: IntRange, onChange: (Float) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        BasicText(name, Modifier.width(64.dp), style = WhiteText)
        AndroidView(
            factory = { context ->
                SeekBar(context).apply {
                    contentDescription = name
                    max = range.last - range.first
                    progress = value.toInt() - range.first
                    onChange { onChange((it + range.first).toFloat()) }
                }
            },
            modifier = Modifier.weight(1f).height(40.dp),
        )
    }
}
