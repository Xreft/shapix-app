@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.xreft.shapix

import android.graphics.Bitmap
import android.graphics.Paint
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke as DrawStroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private val PALETTE = listOf(
    0xFFFF3B3B, 0xFFFFB020, 0xFFFFE14D, 0xFF4DD67A,
    0xFF39C7FF, 0xFF8C6BFF, 0xFFFFFFFF, 0xFF111111
)
private val SHAPES = listOf(
    Triple(ShapeType.Rect, "▭", "shapeRect"), Triple(ShapeType.Circle, "●", "shapeCircle"),
    Triple(ShapeType.Triangle, "▲", "shapeTriangle"), Triple(ShapeType.Square, "■", "shapeSquare"),
    Triple(ShapeType.Rounded, "▢", "shapeRounded"), Triple(ShapeType.Star, "★", "shapeStar"),
    Triple(ShapeType.Hexagon, "⬡", "shapeHexagon")
)
private val FILTERS = listOf(
    FilterType.None to "filterNone", FilterType.Bw to "filterBw", FilterType.Sepia to "filterSepia",
    FilterType.Invert to "filterInvert", FilterType.Vintage to "filterVintage",
    FilterType.Cool to "filterCool", FilterType.Warm to "filterWarm"
)

private fun ratioLabel(r: Ratio) = when (r) {
    Ratio.R11 -> "1:1"
    Ratio.R34 -> "3:4"
    Ratio.R23 -> "2:3"
    Ratio.R43 -> "4:3"
    Ratio.R169 -> "16:9"
    Ratio.Orig -> ""
    Ratio.Free -> ""
}

private enum class Tool { Size, Shape, Adjust, Filters, Draw }

private class CropRect(val l: Float, val t: Float, val r: Float, val b: Float)

@Composable
fun EditorScreen(lang: Lang, projectId: String, preset: String, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val loaded = remember(projectId) { ProjectStore.load(ctx, projectId) }
    if (loaded == null) {
        LaunchedEffect(projectId) { onClose() }
    } else {
        EditorContent(lang, projectId, preset, loaded, onClose)
    }
}

@Composable
private fun EditorContent(lang: Lang, projectId: String, preset: String, loaded: Loaded, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val original = loaded.bmp
    val fileName = loaded.name
    fun t(k: String) = tr(lang, k)
    fun toast(key: String) = Toast.makeText(ctx, tr(lang, key), Toast.LENGTH_SHORT).show()

    var s by remember { mutableStateOf(loaded.state) }
    var tool by remember { mutableStateOf(Tool.Size) }
    var adj by remember { mutableStateOf("br") }
    var drawColor by remember { mutableStateOf(PALETTE[0].toInt()) }
    var brushSize by remember { mutableFloatStateOf(8f) }
    var live by remember { mutableStateOf<Stroke?>(null) }
    var cropMode by remember { mutableStateOf(false) }
    var crop by remember { mutableStateOf(CropRect(0f, 0f, 1f, 1f)) }
    var pickerTarget by remember { mutableStateOf<String?>(null) }
    var pickerStart by remember { mutableIntStateOf(0) }
    var pickerColor by remember { mutableIntStateOf(0) }
    var eyedropper by remember { mutableStateOf(false) }
    var sample by remember { mutableStateOf<Bitmap?>(null) }
    var showSheet by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var estimate by remember { mutableStateOf<Long?>(null) }
    var exportSize by remember {
        mutableIntStateOf(if (preset == "sticker" || preset == "profile") 512 else if (preset == "post") 1080 else 800)
    }
    var exportFmt by remember {
        mutableStateOf(if (preset == "id" || preset == "post") ExportFormat.Jpeg else ExportFormat.Png)
    }
    var exportQuality by remember { mutableIntStateOf(92) }
    var saveCount by remember { mutableIntStateOf(0) }
    val history = remember { History() }
    val lastEdit = remember { longArrayOf(0L) }
    val previewRect = remember { Paint().apply { color = 0x22FFFFFF } }
    val scrimSrc = remember { MutableInteractionSource() }
    val sheetSrc = remember { MutableInteractionSource() }
    val src = remember(s.blur) { original.fastBlur(s.blur) }
    val drawMode = tool == Tool.Draw
    val showBuy = !Billing.adsRemoved && !Store.isBazaar(ctx)

    fun upd(n: EditorState) { s = clamp(n, original) }
    fun edit(n: EditorState) {
        val now = System.currentTimeMillis()
        if (now - lastEdit[0] > 600L) history.record(s)
        lastEdit[0] = now
        upd(n)
    }
    fun doUndo() { history.undo(s)?.let { s = it; lastEdit[0] = 0L } }
    fun doRedo() { history.redo(s)?.let { s = it; lastEdit[0] = 0L } }
    fun clearDraw() {
        if (s.strokes.isEmpty()) return
        history.record(s)
        lastEdit[0] = 0L
        s = s.copy(strokes = emptyList())
    }
    fun selectTool(nt: Tool) { cropMode = false; tool = nt }
    fun startCrop() {
        crop = CropRect(0f, 0f, 1f, 1f)
        tool = Tool.Size
        cropMode = true
    }
    fun applyCrop() {
        val r = crop
        val cs = canvasSize(s, original)
        val rw = (r.r - r.l) * cs.w
        val rh = (r.b - r.t) * cs.h
        val rcx = ((r.l + r.r) / 2f - 0.5f) * cs.w
        val rcy = ((r.t + r.b) / 2f - 0.5f) * cs.h
        val tmp = s.copy(ratio = Ratio.Free, freeRatio = rw / rh)
        val cs2 = canvasSize(tmp, original)
        val k = cs2.w / rw
        val newZoom = fit(original, s) * k / baseFit(original, tmp)
        val wRel = r.r - r.l
        val hRel = r.b - r.t
        val mapped = s.strokes.map { st ->
            Stroke(
                st.color,
                st.size * k,
                st.pts.mapIndexed { i, v -> if (i % 2 == 0) (v - r.l) / wRel else (v - r.t) / hRel }
            )
        }
        history.record(s)
        lastEdit[0] = 0L
        upd(tmp.copy(zoom = newZoom, x = (s.x - rcx) * k, y = (s.y - rcy) * k, strokes = mapped))
        cropMode = false
    }
    fun persist() { ProjectStore.save(ctx, projectId, s, original.fastBlur(s.blur)) }
    fun closeEditor() { persist(); onClose() }
    fun doSave(share: Boolean) {
        val st = if (exportFmt == ExportFormat.Jpeg && s.transparent)
            s.copy(transparent = false, bg = 0xFFFFFFFF.toInt()) else s
        val uri = ImageIO.save(ctx, export(st, src, exportSize), fileName, exportFmt, exportQuality)
        showSheet = false
        if (uri == null) { toast("msgExportFail"); return }
        if (share) {
            ImageIO.share(ctx, uri, exportFmt.mime)
        } else {
            toast("msgDownloaded")
            saveCount++
            if (saveCount % 2 == 0) Ads.showInterstitialIfReady()
        }
    }

    DisposableEffect(projectId) {
        val act = ctx.findActivity() as? ComponentActivity
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_STOP) persist() }
        act?.lifecycle?.addObserver(obs)
        onDispose { act?.lifecycle?.removeObserver(obs) }
    }
    BackHandler { closeEditor() }
    BackHandler(enabled = showSheet) { showSheet = false }
    BackHandler(enabled = eyedropper) { eyedropper = false }
    BackHandler(enabled = cropMode) { cropMode = false }

    LaunchedEffect(s, exportSize, exportFmt, exportQuality, showSheet) {
        if (!showSheet) return@LaunchedEffect
        delay(250)
        val st = if (exportFmt == ExportFormat.Jpeg && s.transparent)
            s.copy(transparent = false, bg = 0xFFFFFFFF.toInt()) else s
        estimate = withContext(Dispatchers.Default) {
            val bmp = export(st, src, exportSize)
            val bos = ByteArrayOutputStream()
            if (exportFmt == ExportFormat.Png) bmp.compress(Bitmap.CompressFormat.PNG, 100, bos)
            else bmp.compress(Bitmap.CompressFormat.JPEG, exportQuality, bos)
            bos.size().toLong()
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = { closeEditor() }) { Text("✕", fontSize = 20.sp, color = TEXT) }
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Row {
                        TextButton(onClick = { doUndo() }, enabled = history.canUndo) { Text("↩", fontSize = 22.sp) }
                        TextButton(onClick = { doRedo() }, enabled = history.canRedo) { Text("↪", fontSize = 22.sp) }
                    }
                }
                Spacer(Modifier.weight(1f))
                if (showBuy) {
                    AdOffBadge { ctx.findActivity()?.let { a -> Billing.buy(a) { key -> toast(key) } } }
                    Spacer(Modifier.width(4.dp))
                }
                Box {
                    TextButton(onClick = { showMenu = true }) { Text("⋮", fontSize = 22.sp, color = TEXT) }
                    DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                        DropdownMenuItem(
                            text = { Text(t("resetBtn")) },
                            onClick = {
                                showMenu = false
                                edit(EditorState(shape = s.shape, ratio = s.ratio, freeRatio = s.freeRatio, transparent = s.transparent, bg = s.bg))
                            }
                        )
                    }
                }
                Button(onClick = { showSheet = true }) { Text(t("saveTitle")) }
            }

            Box(Modifier.weight(1f).fillMaxWidth().background(Color(0xFF202A3D))) {
                Canvas(
                    Modifier.fillMaxSize().pointerInput(drawMode, eyedropper, cropMode) {
                        val bw = size.width.toFloat()
                        val bh = size.height.toFloat()
                        if (cropMode) {
                            awaitEachGesture {
                                val down = awaitFirstDown()
                                val cs = canvasSize(s, original)
                                val kk = min(bw / cs.w, bh / cs.h)
                                val ox = (bw - cs.w * kk) / 2f
                                val oy = (bh - cs.h * kk) / 2f
                                val fw = cs.w * kk
                                val fh = cs.h * kk
                                val tol = 28.dp.toPx()
                                val c0 = crop
                                val cl = ox + c0.l * fw
                                val ct = oy + c0.t * fh
                                val cr = ox + c0.r * fw
                                val cb = oy + c0.b * fh
                                val px = down.position.x
                                val py = down.position.y
                                val inX = px >= cl - tol && px <= cr + tol
                                val inY = py >= ct - tol && py <= cb + tol
                                val hl = abs(px - cl) < tol && inY
                                val hr = abs(px - cr) < tol && inY
                                val ht = abs(py - ct) < tol && inX
                                val hb = abs(py - cb) < tol && inX
                                val move = !(hl || hr || ht || hb) && px >= cl && px <= cr && py >= ct && py <= cb
                                if (hl || hr || ht || hb || move) {
                                    down.consume()
                                    drag(down.id) { change ->
                                        change.consume()
                                        val dx = (change.position.x - change.previousPosition.x) / fw
                                        val dy = (change.position.y - change.previousPosition.y) / fh
                                        val c = crop
                                        var l = c.l
                                        var t2 = c.t
                                        var r2 = c.r
                                        var b2 = c.b
                                        if (move) {
                                            val w2 = r2 - l
                                            val h2 = b2 - t2
                                            l = (l + dx).coerceIn(0f, 1f - w2)
                                            r2 = l + w2
                                            t2 = (t2 + dy).coerceIn(0f, 1f - h2)
                                            b2 = t2 + h2
                                        } else {
                                            if (hl) l = (l + dx).coerceIn(0f, r2 - 0.1f)
                                            if (hr) r2 = (r2 + dx).coerceIn(l + 0.1f, 1f)
                                            if (ht) t2 = (t2 + dy).coerceIn(0f, b2 - 0.1f)
                                            if (hb) b2 = (b2 + dy).coerceIn(t2 + 0.1f, 1f)
                                        }
                                        crop = CropRect(l, t2, r2, b2)
                                    }
                                }
                            }
                        } else if (eyedropper) {
                            detectTapGestures { o ->
                                val bmp = sample
                                if (bmp != null) {
                                    val cs = canvasSize(s, original)
                                    val kk = min(bw / cs.w, bh / cs.h)
                                    val ox = (bw - cs.w * kk) / 2f
                                    val oy = (bh - cs.h * kk) / 2f
                                    val px = ((o.x - ox) / (cs.w * kk) * bmp.width).toInt()
                                    val py = ((o.y - oy) / (cs.h * kk) * bmp.height).toInt()
                                    if (px in 0 until bmp.width && py in 0 until bmp.height) {
                                        val c = bmp.getPixel(px, py)
                                        if ((c ushr 24) > 0) {
                                            pickerColor = c or 0xFF000000.toInt()
                                            eyedropper = false
                                        }
                                    }
                                }
                            }
                        } else if (!drawMode) {
                            detectTransformGestures { centroid, pan, zoom, _ ->
                                val cs = canvasSize(s, original)
                                val kk = min(bw / cs.w, bh / cs.h)
                                val cx = (centroid.x - bw / 2f) / kk
                                val cy = (centroid.y - bh / 2f) / kk
                                val lo = minZoom(s, original)
                                val nz = min(max(s.zoom * zoom, lo), max(MAX_ZOOM, lo))
                                val r = nz / s.zoom
                                edit(
                                    s.copy(
                                        zoom = nz,
                                        x = cx + (s.x - cx) * r + pan.x / kk,
                                        y = cy + (s.y - cy) * r + pan.y / kk
                                    )
                                )
                            }
                        } else {
                            fun norm(o: Offset): Offset {
                                val cs = canvasSize(s, original)
                                val kk = min(bw / cs.w, bh / cs.h)
                                val ox = (bw - cs.w * kk) / 2f
                                val oy = (bh - cs.h * kk) / 2f
                                return Offset((o.x - ox) / (cs.w * kk), (o.y - oy) / (cs.h * kk))
                            }
                            detectDragGestures(
                                onDragStart = { o ->
                                    val n = norm(o)
                                    live = Stroke(drawColor, brushSize / W, listOf(n.x, n.y))
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    val n = norm(change.position)
                                    live = live?.let { it.copy(pts = it.pts + n.x + n.y) }
                                },
                                onDragEnd = {
                                    live?.let { st ->
                                        history.record(s)
                                        lastEdit[0] = 0L
                                        upd(s.copy(strokes = s.strokes + st))
                                    }
                                    live = null
                                },
                                onDragCancel = { live = null }
                            )
                        }
                    }
                ) {
                    drawIntoCanvas { c ->
                        val nc = c.nativeCanvas
                        val cs = canvasSize(s, src)
                        val kk = min(size.width / cs.w, size.height / cs.h)
                        nc.save()
                        nc.translate((size.width - cs.w * kk) / 2f, (size.height - cs.h * kk) / 2f)
                        nc.scale(kk, kk)
                        nc.drawRect(0f, 0f, cs.w, cs.h, previewRect)
                        render(nc, s, src, live)
                        nc.restore()
                    }
                    if (cropMode) {
                        val cs = canvasSize(s, src)
                        val kk = min(size.width / cs.w, size.height / cs.h)
                        val ox = (size.width - cs.w * kk) / 2f
                        val oy = (size.height - cs.h * kk) / 2f
                        val cl = ox + crop.l * cs.w * kk
                        val ct = oy + crop.t * cs.h * kk
                        val cr = ox + crop.r * cs.w * kk
                        val cb = oy + crop.b * cs.h * kk
                        val dim = Color(0x99000000)
                        drawRect(dim, Offset(0f, 0f), Size(size.width, ct))
                        drawRect(dim, Offset(0f, cb), Size(size.width, size.height - cb))
                        drawRect(dim, Offset(0f, ct), Size(cl, cb - ct))
                        drawRect(dim, Offset(cr, ct), Size(size.width - cr, cb - ct))
                        for (i in 1..2) {
                            val gx = cl + (cr - cl) * i / 3f
                            val gy = ct + (cb - ct) * i / 3f
                            drawLine(Color(0x66FFFFFF), Offset(gx, ct), Offset(gx, cb), 1.dp.toPx())
                            drawLine(Color(0x66FFFFFF), Offset(cl, gy), Offset(cr, gy), 1.dp.toPx())
                        }
                        drawRect(Color.White, Offset(cl, ct), Size(cr - cl, cb - ct), style = DrawStroke(2.dp.toPx()))
                        val hx = floatArrayOf(cl, (cl + cr) / 2f, cr, cl, cr, cl, (cl + cr) / 2f, cr)
                        val hy = floatArrayOf(ct, ct, ct, (ct + cb) / 2f, (ct + cb) / 2f, cb, cb, cb)
                        for (i in 0 until 8) drawCircle(Color.White, 7.dp.toPx(), Offset(hx[i], hy[i]))
                    }
                }
                if (eyedropper) {
                    Row(
                        Modifier.align(Alignment.TopCenter).padding(8.dp)
                            .clip(RoundedCornerShape(12.dp)).background(Color(0xCC000000))
                            .padding(start = 12.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(pickerText(lang, "eyedropperHint"), fontSize = 13.sp, color = Color.White)
                        TextButton(onClick = { eyedropper = false }) { Text(t("cancel")) }
                    }
                }
            }

            Column(
                Modifier.fillMaxWidth().heightIn(max = 230.dp).background(PANEL)
                    .verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                when (tool) {
                    Tool.Size -> {
                        if (cropMode) {
                            Text(cropText(lang, "cropHint"), color = MUTED, fontSize = 12.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { cropMode = false }, modifier = Modifier.weight(1f)) {
                                    Text(t("cancel"))
                                }
                                Button(onClick = { applyCrop() }, modifier = Modifier.weight(1f)) {
                                    Text(cropText(lang, "applyBtn"))
                                }
                            }
                        } else {
                            HRow {
                                Ratio.values().filter { it != Ratio.Free }.forEach { r ->
                                    val label = if (r == Ratio.Orig) t("ratioOrig") else ratioLabel(r)
                                    Chip(s.ratio == r, label) { edit(s.copy(ratio = r)) }
                                }
                                Chip(s.ratio == Ratio.Free, "✂️ ${cropText(lang, "manualCrop")}") { startCrop() }
                            }
                            Text(t("previewHint"), color = MUTED, fontSize = 11.sp)
                        }
                    }
                    Tool.Shape -> {
                        HRow {
                            SHAPES.forEach { (sh, g, key) ->
                                Chip(s.shape == sh, "$g ${t(key)}") { edit(s.copy(shape = sh)) }
                            }
                        }
                        Sl(t("sizeLabel"), "${(s.size * 100).roundToInt()}%", s.size * 100, 20f..100f) {
                            edit(s.copy(size = it / 100f))
                        }
                        Sl(t("rotationLabel"), "${s.rotation.roundToInt()}°", s.rotation, -180f..180f) {
                            edit(s.copy(rotation = it))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { edit(s.copy(flipX = !s.flipX)) }, modifier = Modifier.weight(1f)) {
                                Text("⇋ ${t("flipH")}")
                            }
                            OutlinedButton(onClick = { edit(s.copy(flipY = !s.flipY)) }, modifier = Modifier.weight(1f)) {
                                Text("⇵ ${t("flipV")}")
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = s.transparent, onCheckedChange = { edit(s.copy(transparent = it)) })
                            Text(t("transparentLabel"), fontSize = 14.sp)
                        }
                        if (!s.transparent) {
                            Text(t("bgColorLabel"), color = MUTED, fontSize = 13.sp)
                            HRow {
                                if (PALETTE.none { it.toInt() == s.bg }) {
                                    Swatch(s.bg.toLong() and 0xFFFFFFFFL, true) { }
                                }
                                PALETTE.forEach { c -> Swatch(c, s.bg == c.toInt()) { edit(s.copy(bg = c.toInt())) } }
                                Chip(false, "🎨 ${t("customColor")}") {
                                    pickerStart = s.bg
                                    pickerColor = s.bg
                                    pickerTarget = "bg"
                                }
                            }
                        }
                    }
                    Tool.Adjust -> {
                        HRow {
                            Chip(adj == "br", t("brightnessLabel")) { adj = "br" }
                            Chip(adj == "ct", t("contrastLabel")) { adj = "ct" }
                            Chip(adj == "sa", t("saturateLabel")) { adj = "sa" }
                            Chip(adj == "bl", t("blurLabel")) { adj = "bl" }
                        }
                        when (adj) {
                            "ct" -> Sl(t("contrastLabel"), "${s.contrast.roundToInt()}%", s.contrast, 40f..180f) {
                                edit(s.copy(contrast = it))
                            }
                            "sa" -> Sl(t("saturateLabel"), "${s.saturate.roundToInt()}%", s.saturate, 0f..220f) {
                                edit(s.copy(saturate = it))
                            }
                            "bl" -> Sl(t("blurLabel"), "${s.blur}px", s.blur, 0f..10f) {
                                edit(s.copy(blur = (it * 2).roundToInt() / 2f))
                            }
                            else -> Sl(t("brightnessLabel"), "${s.brightness.roundToInt()}%", s.brightness, 40f..180f) {
                                edit(s.copy(brightness = it))
                            }
                        }
                    }
                    Tool.Filters -> {
                        HRow {
                            FILTERS.forEach { (f, key) -> Chip(s.filter == f, t(key)) { edit(s.copy(filter = f)) } }
                        }
                    }
                    Tool.Draw -> {
                        HRow {
                            if (PALETTE.none { it.toInt() == drawColor }) {
                                Swatch(drawColor.toLong() and 0xFFFFFFFFL, true) { }
                            }
                            PALETTE.forEach { c -> Swatch(c, drawColor == c.toInt()) { drawColor = c.toInt() } }
                            Chip(false, "🎨 ${t("customColor")}") {
                                pickerStart = drawColor
                                pickerColor = drawColor
                                pickerTarget = "draw"
                            }
                        }
                        Sl(t("brushLabel"), "${brushSize.roundToInt()}", brushSize, 2f..40f) { brushSize = it }
                        OutlinedButton(onClick = { clearDraw() }) { Text(t("clearBtn")) }
                    }
                }
            }

            Row(
                Modifier.fillMaxWidth().background(BG).horizontalScroll(rememberScrollState())
                    .padding(horizontal = 4.dp, vertical = 6.dp)
            ) {
                ToolItem("📐", t("toolSize"), tool == Tool.Size) { selectTool(Tool.Size) }
                ToolItem("🔷", t("toolShape"), tool == Tool.Shape) { selectTool(Tool.Shape) }
                ToolItem("🎚️", t("toolAdjust"), tool == Tool.Adjust) { selectTool(Tool.Adjust) }
                ToolItem("🎨", t("toolFilters"), tool == Tool.Filters) { selectTool(Tool.Filters) }
                ToolItem("✏️", t("toolDraw"), tool == Tool.Draw) { selectTool(Tool.Draw) }
            }
        }

        if (showSheet) {
            Box(
                Modifier.fillMaxSize().background(Color(0x99000000))
                    .clickable(interactionSource = scrimSrc, indication = null) { showSheet = false }
            ) {
                Column(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                        .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                        .background(Color(0xFF1A2236))
                        .clickable(interactionSource = sheetSrc, indication = null) { }
                        .heightIn(max = 520.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(t("exportTitle"), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(t("formatLabel"), color = MUTED, fontSize = 13.sp)
                    HRow {
                        Chip(exportFmt == ExportFormat.Png, "PNG") { exportFmt = ExportFormat.Png }
                        Chip(exportFmt == ExportFormat.Jpeg, "JPG") { exportFmt = ExportFormat.Jpeg }
                    }
                    Text(t("exportSizeLabel"), color = MUTED, fontSize = 13.sp)
                    HRow {
                        listOf(512, 800, 1080).forEach { n -> Chip(exportSize == n, "$n") { exportSize = n } }
                    }
                    if (exportFmt == ExportFormat.Jpeg) {
                        Sl(t("qualityLabel"), "$exportQuality", exportQuality.toFloat(), 60f..100f) {
                            exportQuality = it.roundToInt()
                        }
                        if (s.transparent) Text(t("jpgNote"), color = MUTED, fontSize = 11.sp)
                    }
                    Text("${t("estimatedSize")}: ${estimate?.let { formatSize(it) } ?: "…"}", fontSize = 13.sp)
                    Button(onClick = { doSave(false) }, modifier = Modifier.fillMaxWidth()) { Text(t("downloadBtn")) }
                    OutlinedButton(onClick = { doSave(true) }, modifier = Modifier.fillMaxWidth()) { Text(t("shareBtn")) }
                }
            }
        }

        if (pickerTarget != null && !eyedropper) {
            ColorPickerDialog(
                lang = lang,
                initial = pickerStart,
                color = pickerColor,
                onColor = { pickerColor = it },
                onApply = {
                    if (pickerTarget == "draw") drawColor = pickerColor else edit(s.copy(bg = pickerColor))
                    pickerTarget = null
                },
                onCancel = { pickerTarget = null },
                onEyedropper = {
                    sample = export(s, src, W)
                    eyedropper = true
                }
            )
        }
    }
}

@Composable
private fun HRow(content: @Composable RowScope.() -> Unit) = Row(
    Modifier.horizontalScroll(rememberScrollState()),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
    content = content
)

@Composable
private fun ToolItem(glyph: String, label: String, on: Boolean, onClick: () -> Unit) {
    Column(
        Modifier.width(72.dp).clip(RoundedCornerShape(12.dp))
            .background(if (on) Color(0xFF17534E) else Color.Transparent)
            .clickable(onClick = onClick).padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(glyph, fontSize = 20.sp)
        Text(label, fontSize = 11.sp, color = if (on) TEAL else MUTED)
    }
}
