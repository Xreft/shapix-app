@file:OptIn(ExperimentalMaterial3Api::class)

package com.xreft.shapix

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke as DrawStroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import android.graphics.Color as AColor

private val PICKER_STRINGS: Map<Lang, Map<String, String>> = mapOf(
    Lang.Ar to mapOf("pickFromImage" to "من الصورة", "eyedropperHint" to "اضغط على الصورة لاختيار لون"),
    Lang.Fa to mapOf("pickFromImage" to "از روی عکس", "eyedropperHint" to "برای انتخاب رنگ روی عکس بزنید"),
    Lang.En to mapOf("pickFromImage" to "From image", "eyedropperHint" to "Tap the image to pick a color")
)

fun pickerText(lang: Lang, key: String): String = PICKER_STRINGS[lang]?.get(key) ?: key

private fun toHex(c: Int) = String.format("#%06X", c and 0xFFFFFF)

@Composable
fun ColorPickerDialog(
    lang: Lang,
    initial: Int,
    color: Int,
    onColor: (Int) -> Unit,
    onApply: () -> Unit,
    onCancel: () -> Unit,
    onEyedropper: () -> Unit
) {
    Dialog(onDismissRequest = onCancel, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color(0xFF1C1C1E),
                modifier = Modifier.fillMaxWidth().padding(16.dp)
            ) {
                PickerBody(lang, initial, color, onColor, onApply, onCancel, onEyedropper)
            }
        }
    }
}

@Composable
private fun PickerBody(
    lang: Lang,
    initial: Int,
    color: Int,
    onColor: (Int) -> Unit,
    onApply: () -> Unit,
    onCancel: () -> Unit,
    onEyedropper: () -> Unit
) {
    val init = remember { FloatArray(3).also { AColor.colorToHSV(color, it) } }
    var h by remember { mutableFloatStateOf(init[0]) }
    var sat by remember { mutableFloatStateOf(init[1]) }
    var v by remember { mutableFloatStateOf(init[2]) }
    var hex by remember { mutableStateOf(toHex(color)) }
    var tab by remember { mutableIntStateOf(0) }

    fun cur(): Int = AColor.HSVToColor(floatArrayOf(h, sat, v))
    fun push() {
        val c = cur()
        hex = toHex(c)
        onColor(c)
    }
    fun setFrom(c: Int) {
        val a = FloatArray(3)
        AColor.colorToHSV(c, a)
        h = a[0]
        sat = a[1]
        v = a[2]
        hex = toHex(c)
        onColor(c)
    }

    LaunchedEffect(color) {
        if (color != cur()) {
            val a = FloatArray(3)
            AColor.colorToHSV(color, a)
            h = a[0]
            sat = a[1]
            v = a[2]
            hex = toHex(color)
        }
    }

    Column(
        Modifier.fillMaxWidth().heightIn(max = 640.dp).verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onCancel) { Text("✕", fontSize = 22.sp, color = Color.White) }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onApply) { Text("✓", fontSize = 24.sp, color = TEAL) }
        }

        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(Modifier.weight(1f).height(48.dp).border(1.dp, Color.White)) {
                Box(Modifier.weight(1f).fillMaxHeight().background(Color(initial)))
                Box(Modifier.weight(1f).fillMaxHeight().background(Color(color)))
            }
            OutlinedButton(onClick = onEyedropper) {
                Text("🎯 ${pickerText(lang, "pickFromImage")}", fontSize = 12.sp)
            }
        }

        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Wheel(h, sat, v, { h = it; push() }) { s2, v2 ->
                sat = s2
                v = v2
                push()
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            TextButton(onClick = { tab = 0 }) {
                Text("HSB", fontWeight = if (tab == 0) FontWeight.Bold else FontWeight.Normal, color = if (tab == 0) TEAL else MUTED)
            }
            TextButton(onClick = { tab = 1 }) {
                Text("RGB", fontWeight = if (tab == 1) FontWeight.Bold else FontWeight.Normal, color = if (tab == 1) TEAL else MUTED)
            }
        }

        if (tab == 0) {
            StepSlider("H", "${h.roundToInt()}", h, 0f..360f, 1f) { h = it; push() }
            StepSlider("S", "${(sat * 100).roundToInt()}", sat, 0f..1f, 0.01f) { sat = it; push() }
            StepSlider("B", "${(v * 100).roundToInt()}", v, 0f..1f, 0.01f) { v = it; push() }
        } else {
            val c0 = cur()
            val r = AColor.red(c0)
            val g = AColor.green(c0)
            val b = AColor.blue(c0)
            StepSlider("R", "$r", r.toFloat(), 0f..255f, 1f) { setFrom(AColor.rgb(it.roundToInt(), g, b)) }
            StepSlider("G", "$g", g.toFloat(), 0f..255f, 1f) { setFrom(AColor.rgb(r, it.roundToInt(), b)) }
            StepSlider("B", "$b", b.toFloat(), 0f..255f, 1f) { setFrom(AColor.rgb(r, g, it.roundToInt())) }
        }

        OutlinedTextField(
            value = hex,
            onValueChange = { t ->
                hex = t
                val s = t.trim().removePrefix("#")
                if (s.length == 6) {
                    try {
                        setFrom(AColor.parseColor("#$s"))
                    } catch (e: Exception) {
                    }
                }
            },
            singleLine = true,
            textStyle = TextStyle(fontSize = 15.sp, textDirection = TextDirection.Ltr),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun StepSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    step: Float,
    onValue: (Float) -> Unit
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.width(22.dp))
        Text(
            "−", color = Color.White, fontSize = 22.sp,
            modifier = Modifier.clickable { onValue((value - step).coerceIn(range.start, range.endInclusive)) }
                .padding(horizontal = 10.dp, vertical = 6.dp)
        )
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValue,
            valueRange = range,
            modifier = Modifier.weight(1f),
            colors = SliderDefaults.colors(thumbColor = TEAL, activeTrackColor = TEAL)
        )
        Text(
            "+", color = Color.White, fontSize = 22.sp,
            modifier = Modifier.clickable { onValue((value + step).coerceIn(range.start, range.endInclusive)) }
                .padding(horizontal = 10.dp, vertical = 6.dp)
        )
        Text(
            valueText, color = Color.White, fontSize = 14.sp, textAlign = TextAlign.End,
            modifier = Modifier.width(36.dp)
        )
    }
}

@Composable
private fun Wheel(h: Float, s: Float, v: Float, onHue: (Float) -> Unit, onSv: (Float, Float) -> Unit) {
    val hueColors = remember { List(361) { Color.hsv(it.toFloat(), 1f, 1f) } }
    val onHueS by rememberUpdatedState(onHue)
    val onSvS by rememberUpdatedState(onSv)

    Canvas(
        Modifier.size(230.dp).pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown()
                val w = size.width.toFloat()
                val cx = w / 2f
                val cy = size.height / 2f
                val outer = w / 2f
                val ring = outer * 0.22f
                val inner = outer - ring
                val half = inner * 0.68f
                val dx0 = down.position.x - cx
                val dy0 = down.position.y - cy
                val ringMode = sqrt(dx0 * dx0 + dy0 * dy0) > inner

                fun applyAt(p: Offset) {
                    if (ringMode) {
                        val a = Math.toDegrees(atan2((p.y - cy).toDouble(), (p.x - cx).toDouble())).toFloat()
                        onHueS(((a % 360f) + 360f) % 360f)
                    } else {
                        val sx = ((p.x - (cx - half)) / (2f * half)).coerceIn(0f, 1f)
                        val vy = 1f - ((p.y - (cy - half)) / (2f * half)).coerceIn(0f, 1f)
                        onSvS(sx, vy)
                    }
                }

                down.consume()
                applyAt(down.position)
                drag(down.id) { change ->
                    change.consume()
                    applyAt(change.position)
                }
            }
        }
    ) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val outer = size.width / 2f
        val ring = outer * 0.22f
        val inner = outer - ring
        val half = inner * 0.68f

        drawCircle(
            brush = Brush.sweepGradient(hueColors, center = Offset(cx, cy)),
            radius = outer - ring / 2f,
            center = Offset(cx, cy),
            style = DrawStroke(width = ring)
        )

        val left = cx - half
        val top = cy - half
        val side = 2f * half
        drawRect(
            Brush.horizontalGradient(listOf(Color.White, Color.hsv(h, 1f, 1f)), startX = left, endX = left + side),
            Offset(left, top), Size(side, side)
        )
        drawRect(
            Brush.verticalGradient(listOf(Color.Transparent, Color.Black), startY = top, endY = top + side),
            Offset(left, top), Size(side, side)
        )

        val ang = Math.toRadians(h.toDouble())
        val hr = outer - ring / 2f
        val hp = Offset(cx + (cos(ang) * hr).toFloat(), cy + (sin(ang) * hr).toFloat())
        drawCircle(Color.hsv(h, 1f, 1f), radius = ring * 0.42f, center = hp)
        drawCircle(Color.White, radius = ring * 0.42f, center = hp, style = DrawStroke(width = 3f))

        val sp = Offset(left + s * side, top + (1f - v) * side)
        drawCircle(Color.hsv(h, s, v), radius = 10f, center = sp)
        drawCircle(Color.White, radius = 10f, center = sp, style = DrawStroke(width = 3f))
    }
}
