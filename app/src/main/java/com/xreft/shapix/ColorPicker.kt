@file:OptIn(ExperimentalMaterial3Api::class)

package com.xreft.shapix

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import android.graphics.Color as AColor

private fun toHex(c: Int) = String.format("#%06X", c and 0xFFFFFF)

@Composable
fun ColorPicker(lang: Lang, color: Int, onColor: (Int) -> Unit) {
    val init = remember { FloatArray(3).also { AColor.colorToHSV(color, it) } }
    var h by remember { mutableFloatStateOf(init[0]) }
    var sat by remember { mutableFloatStateOf(init[1]) }
    var v by remember { mutableFloatStateOf(init[2]) }
    var hex by remember { mutableStateOf(toHex(color)) }

    fun cur(): Int = AColor.HSVToColor(floatArrayOf(h, sat, v))
    fun push() {
        val c = cur()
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

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(36.dp).clip(CircleShape).background(Color(cur())).border(1.dp, MUTED, CircleShape))
            OutlinedTextField(
                value = hex,
                onValueChange = { t ->
                    hex = t
                    val s = t.trim().removePrefix("#")
                    if (s.length == 6) {
                        try {
                            val c = AColor.parseColor("#$s")
                            val a = FloatArray(3)
                            AColor.colorToHSV(c, a)
                            h = a[0]
                            sat = a[1]
                            v = a[2]
                            onColor(c)
                        } catch (e: Exception) {
                        }
                    }
                },
                singleLine = true,
                textStyle = TextStyle(fontSize = 14.sp, textDirection = TextDirection.Ltr),
                modifier = Modifier.width(140.dp)
            )
        }
        Sl(tr(lang, "colorLabel"), "${h.roundToInt()}°", h, 0f..360f) { h = it; push() }
        Sl(tr(lang, "saturateLabel"), "${(sat * 100).roundToInt()}%", sat, 0f..1f) { sat = it; push() }
        Sl(tr(lang, "brightnessLabel"), "${(v * 100).roundToInt()}%", v, 0f..1f) { v = it; push() }
    }
}
