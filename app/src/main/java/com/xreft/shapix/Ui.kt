@file:OptIn(ExperimentalMaterial3Api::class)

package com.xreft.shapix

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val BG = Color(0xFF0B1020)
val PANEL = Color(0xFF151E31)
val TEAL = Color(0xFF66DFC7)
val MUTED = Color(0xFF9CAEC5)
val TEXT = Color(0xFFF3F4F6)

@Composable
fun Panel(content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(PANEL).padding(16.dp), content = content)

@Composable
fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 14.dp)) {
        Text(title, color = MUTED, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        content()
    }
}

@Composable
fun Chip(selected: Boolean, label: String, onClick: () -> Unit) = FilterChip(
    selected = selected, onClick = onClick, label = { Text(label, fontSize = 12.sp) },
    colors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = Color(0xFF17534E), selectedLabelColor = Color(0xFFBFFFEE)
    )
)

@Composable
fun Swatch(color: Long, selected: Boolean, onClick: () -> Unit) = Box(
    Modifier.size(30.dp).clip(CircleShape).background(Color(color))
        .border(if (selected) 3.dp else 1.dp, if (selected) Color.White else Color(0xFF30415B), CircleShape)
        .clickable(onClick = onClick)
)

@Composable
fun Sl(label: String, text: String, v: Float, r: ClosedFloatingPointRange<Float>, on: (Float) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, fontSize = 14.sp)
            Text(text, color = TEAL, fontSize = 14.sp, style = TextStyle(textDirection = TextDirection.Ltr))
        }
        Slider(
            value = v, onValueChange = on, valueRange = r,
            colors = SliderDefaults.colors(thumbColor = TEAL, activeTrackColor = TEAL)
        )
    }
}

@Composable
fun AdOffBadge(onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(6.dp)).border(1.dp, MUTED, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text("AD", fontSize = 12.sp, color = MUTED, textDecoration = TextDecoration.LineThrough)
    }
}

fun formatSize(bytes: Long): String =
    if (bytes < 1024L * 1024L) "${(bytes / 1024).coerceAtLeast(1)} KB"
    else String.format("%.1f MB", bytes / 1048576.0)
