package com.alimuzaffar.sample.frostedbackground

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/** How strong the tint is, in percent. */
internal val Int.tintStrength: Int get() = ((this ushr 24) / 2.55f).roundToInt()

internal fun Int.withTintStrength(percent: Int): Int =
    ((percent * 2.55f).roundToInt() shl 24) or (this and 0xFFFFFF)

/** Reads RRGGBB, which keeps the strength of [current], or AARRGGBB. Null if it is neither. */
private fun parseHex(hex: String, current: Int): Int? = when (hex.length) {
    6 -> hex.toInt(16) or (current and 0xFF000000.toInt())
    8 -> hex.toLong(16).toInt()
    else -> null
}

/** Not calculated from the color each time, because black and white have no hue. */
private data class Hsv(val hue: Float, val saturation: Float, val value: Float) {
    fun toRgb(): Int = Color.hsv(hue, saturation, value).toArgb() and 0xFFFFFF
}

private fun Int.toHsv(): Hsv {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(this, hsv)
    return Hsv(hsv[0], hsv[1], hsv[2])
}

private val Hues = List(7) { Color.hsv(it * 60f % 360, 1f, 1f) }
private val Corners = RoundedCornerShape(8.dp)

/** Picks a color by touch, or by typing its red, green and blue or its hex code. */
@Composable
internal fun ColorPicker(tint: MutableIntState, modifier: Modifier, onDone: () -> Unit) {
    var hsv by remember { mutableStateOf(tint.intValue.toHsv()) }
    val focus = LocalFocusManager.current

    fun pick(new: Hsv) {
        focus.clearFocus()
        hsv = new
        tint.intValue = new.toRgb() or (tint.intValue and 0xFF000000.toInt())
    }

    fun type(color: Int) {
        tint.intValue = color
        hsv = color.toHsv()
    }

    Column(
        modifier
            .background(Color.White, Corners)
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            BasicText(
                stringResource(R.string.tint_color),
                style = TextStyle(fontWeight = FontWeight.Bold),
            )
            BasicText(
                stringResource(R.string.done),
                Modifier.clickable(role = Role.Button, onClick = onDone).padding(16.dp),
            )
        }

        val shades = stringResource(R.string.shades)
        Spacer(
            Modifier
                .fillMaxWidth()
                .height(120.dp)
                .semantics { contentDescription = shades }
                .onTouch { x, y -> pick(hsv.copy(saturation = x, value = 1 - y)) }
                .drawBehind {
                    drawRect(
                        Brush.horizontalGradient(listOf(Color.White, Color.hsv(hsv.hue, 1f, 1f))),
                    )
                    drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
                    drawThumb(hsv.saturation * size.width, (1 - hsv.value) * size.height)
                },
        )
        val hue = stringResource(R.string.hue)
        Spacer(
            Modifier
                .fillMaxWidth()
                .height(32.dp)
                .semantics { contentDescription = hue }
                .onTouch { x, _ -> pick(hsv.copy(hue = x * 360)) }
                .drawBehind {
                    drawRect(Brush.horizontalGradient(Hues))
                    drawThumb(hsv.hue / 360 * size.width, size.height / 2)
                },
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((name, shift) in listOf(R.string.red to 16, R.string.green to 8, R.string.blue to 0)) {
                Field(
                    stringResource(name),
                    (tint.intValue ushr shift and 0xFF).toString(),
                    KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                    Modifier.weight(1f),
                ) { typed ->
                    val digits = typed.filter { it in '0'..'9' }.take(3)
                    digits.toIntOrNull()?.let {
                        val others = tint.intValue and (0xFF shl shift).inv()
                        type(others or (it.coerceAtMost(255) shl shift))
                    }
                    digits
                }
            }
            Field(
                stringResource(R.string.hex),
                "%08X".format(tint.intValue),
                KeyboardOptions(
                    KeyboardCapitalization.Characters,
                    autoCorrectEnabled = false,
                    keyboardType = KeyboardType.Ascii,
                    imeAction = ImeAction.Done,
                ),
                Modifier.weight(2f),
            ) { typed ->
                val hex = typed.uppercase().filter { it in '0'..'9' || it in 'A'..'F' }.take(8)
                parseHex(hex, tint.intValue)?.let { type(it) }
                hex
            }
        }
    }
}

/** Shows [value], but leaves alone what is being typed. [onType] returns the text to keep. */
@Composable
private fun Field(
    name: String,
    value: String,
    keyboard: KeyboardOptions,
    modifier: Modifier,
    onType: (String) -> String,
) {
    var typed by remember { mutableStateOf<String?>(null) }
    val focus = LocalFocusManager.current
    Column(modifier, Arrangement.spacedBy(4.dp)) {
        BasicText(name, style = TextStyle(Color.DarkGray))
        BasicTextField(
            value = typed ?: value,
            onValueChange = { typed = onType(it) },
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = name }
                .onFocusChanged { if (!it.isFocused) typed = null }
                .border(1.dp, Color.Gray, Corners)
                .padding(8.dp, 12.dp),
            keyboardOptions = keyboard,
            keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
            singleLine = true,
        )
    }
}

/** Calls [action] with the position of the finger, from 0 to 1. */
private fun Modifier.onTouch(action: (x: Float, y: Float) -> Unit) = pointerInput(Unit) {
    fun report(position: Offset) = action(
        (position.x / size.width).coerceIn(0f, 1f), (position.y / size.height).coerceIn(0f, 1f),
    )
    awaitEachGesture {
        val down = awaitFirstDown()
        down.consume()
        report(down.position)
        drag(down.id) {
            it.consume()
            report(it.position)
        }
    }
}

private fun DrawScope.drawThumb(x: Float, y: Float) {
    val radius = 10.dp.toPx()
    // Two rings, so that it can be seen on any color.
    drawCircle(Color.Black, radius, Offset(x, y), style = Stroke(4.dp.toPx()))
    drawCircle(Color.White, radius, Offset(x, y), style = Stroke(2.dp.toPx()))
}
