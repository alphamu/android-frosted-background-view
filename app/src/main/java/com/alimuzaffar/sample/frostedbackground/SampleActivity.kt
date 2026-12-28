package com.alimuzaffar.sample.frostedbackground

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

class SampleActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { Sample() }
    }
}

@Composable
private fun Sample() {
    var showView by rememberSaveable { mutableStateOf(false) }
    val tint = rememberSaveable { mutableIntStateOf(0x33FFFFFF) }
    var showPicker by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(Color.White).safeDrawingPadding()) {
        Row(Modifier.fillMaxWidth()) {
            Tab(stringResource(R.string.tab_compose), !showView, Modifier.weight(1f)) { showView = false }
            Tab(stringResource(R.string.tab_view), showView, Modifier.weight(1f)) { showView = true }
        }
        Box(Modifier.fillMaxSize().clipToBounds()) {
            val pickColor = { showPicker = true }
            if (showView) ViewSample(tint, pickColor) else ComposeSample(tint, pickColor)
            if (showPicker) {
                BackHandler { showPicker = false }
                // Covers the sliders, so that the color can be seen on what is above.
                ColorPicker(tint, Modifier.align(Alignment.BottomCenter).padding(16.dp)) {
                    showPicker = false
                }
            }
        }
    }
}

@Composable
private fun Tab(name: String, isSelected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    BasicText(
        name,
        modifier.clickable(role = Role.Tab, onClick = onClick).padding(16.dp),
        style = TextStyle(
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
            textAlign = TextAlign.Center,
        ),
    )
}
