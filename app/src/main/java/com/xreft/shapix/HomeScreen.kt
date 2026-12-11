@file:OptIn(ExperimentalMaterial3Api::class)

package com.xreft.shapix

import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun presetState(p: String): EditorState = when (p) {
    "id" -> EditorState(ratio = Ratio.R34, transparent = false, bg = 0xFFFFFFFF.toInt())
    "sticker" -> EditorState(ratio = Ratio.R11)
    "profile" -> EditorState(ratio = Ratio.R11, shape = ShapeType.Circle)
    "post" -> EditorState(ratio = Ratio.R11, transparent = false, bg = 0xFFFFFFFF.toInt())
    else -> EditorState(ratio = Ratio.Orig)
}

@Composable
fun HomeScreen(lang: Lang, onSettings: () -> Unit, onOpen: (String, String) -> Unit) {
    val ctx = LocalContext.current
    fun t(k: String) = tr(lang, k)
    fun toast(key: String) = Toast.makeText(ctx, tr(lang, key), Toast.LENGTH_SHORT).show()

    var projects by remember { mutableStateOf(ProjectStore.list(ctx)) }
    var pendingPreset by remember { mutableStateOf("") }
    var toDelete by remember { mutableStateOf<ProjectStore.Meta?>(null) }
    val dateFmt = remember { SimpleDateFormat("MM/dd HH:mm", Locale.getDefault()) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            when (val r = ImageIO.load(ctx, uri)) {
                is ImageIO.Load.Ok -> {
                    val id = ProjectStore.create(ctx, r.bmp, r.name, presetState(pendingPreset))
                    onOpen(id, pendingPreset)
                }
                is ImageIO.Load.Err -> toast(r.key)
            }
        }
    }
    fun start(preset: String) {
        pendingPreset = preset
        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("✂️ ${t("appName")}", fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            if (!Billing.adsRemoved && !Store.isBazaar(ctx)) {
                AdOffBadge { ctx.findActivity()?.let { a -> Billing.buy(a) { key -> toast(key) } } }
                Spacer(Modifier.width(8.dp))
            }
            TextButton(onClick = onSettings) { Text("⚙️", fontSize = 22.sp) }
        }

        Button(
            onClick = { start("") },
            modifier = Modifier.fillMaxWidth().height(100.dp),
            shape = RoundedCornerShape(16.dp)
        ) { Text("🖼️  ${t("homeEdit")}", fontSize = 18.sp) }

        Text(t("quickStart"), color = MUTED, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PresetCard(Modifier.weight(1f), t("presetId"), t("presetIdSub")) { start("id") }
            PresetCard(Modifier.weight(1f), t("presetSticker"), t("presetStickerSub")) { start("sticker") }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PresetCard(Modifier.weight(1f), t("presetProfile"), t("presetProfileSub")) { start("profile") }
            PresetCard(Modifier.weight(1f), t("presetPost"), t("presetPostSub")) { start("post") }
        }

        Text(t("projectsTitle"), color = MUTED, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        if (projects.isEmpty()) {
            Text(t("projectsEmpty"), color = MUTED, fontSize = 13.sp)
        } else {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                projects.forEach { p ->
                    Column(Modifier.width(100.dp)) {
                        Box {
                            val bmp = remember(p.id, p.updated) {
                                BitmapFactory.decodeFile(p.thumb.path)?.asImageBitmap()
                            }
                            val box = Modifier.size(100.dp).clip(RoundedCornerShape(12.dp))
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp, contentDescription = null, contentScale = ContentScale.Crop,
                                    modifier = box.clickable { onOpen(p.id, "") }
                                )
                            } else {
                                Box(box.background(PANEL).clickable { onOpen(p.id, "") })
                            }
                            Text(
                                "🗑", fontSize = 16.sp,
                                modifier = Modifier.align(Alignment.TopEnd).clickable { toDelete = p }.padding(6.dp)
                            )
                        }
                        Text(p.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp)
                        Text(dateFmt.format(Date(p.updated)), color = MUTED, fontSize = 11.sp)
                    }
                }
            }
            Text(t("projectsLimit"), color = MUTED, fontSize = 11.sp)
        }
    }

    toDelete?.let { p ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text(t("deleteTitle")) },
            text = { Text(t("deleteMsg")) },
            confirmButton = {
                TextButton(onClick = {
                    ProjectStore.delete(ctx, p.id)
                    projects = ProjectStore.list(ctx)
                    toDelete = null
                }) { Text(t("yesDelete")) }
            },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text(t("cancel")) } }
        )
    }
}

@Composable
private fun PresetCard(modifier: Modifier, title: String, sub: String, onClick: () -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(14.dp)).background(PANEL).clickable(onClick = onClick).padding(14.dp)
    ) {
        Text(title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        Text(sub, color = MUTED, fontSize = 12.sp)
    }
}
