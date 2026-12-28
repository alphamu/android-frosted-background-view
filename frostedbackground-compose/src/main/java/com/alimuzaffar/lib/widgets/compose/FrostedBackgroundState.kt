package com.alimuzaffar.lib.widgets.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.neverEqualPolicy
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates

/** Connects a [frostedSource] with the [frostedBackground]s on top of it. */
@Stable
public class FrostedBackgroundState {
    /** What the source draws. Null while there is no source. */
    internal var layer: GraphicsLayer? by mutableStateOf(null)

    /** Where the source is. The same object again means that it moved. */
    internal var coordinates: LayoutCoordinates? by mutableStateOf(null, neverEqualPolicy())
}

@Composable
public fun rememberFrostedBackgroundState(): FrostedBackgroundState =
    remember { FrostedBackgroundState() }
