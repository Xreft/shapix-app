package com.xreft.shapix

import android.graphics.*
import kotlin.math.*

const val W = 800
const val MAX_ZOOM = 5f

class CSize(val w: Float, val h: Float)

fun canvasSize(s: EditorState, img: Bitmap): CSize {
    val r = when (s.ratio) {
        Ratio.Orig -> img.width.toFloat() / img.height.toFloat()
        Ratio.Free -> s.freeRatio.coerceIn(0.1f, 10f)
        else -> s.ratio.value ?: 1f
    }
    return if (r >= 1f) CSize(W.toFloat(), W / r) else CSize(W * r, W.toFloat())
}

fun shapePath(t: ShapeType, cs: CSize, size: Float) = Path().apply {
    val r = min(cs.w, cs.h) * .5f * size
    val hw = cs.w * .5f * size
    val hh = cs.h * .5f * size
    when (t) {
        ShapeType.Rect -> addRect(-hw, -hh, hw, hh, Path.Direction.CW)
        ShapeType.Rounded -> {
            val cr = min(hw, hh) * .26f
            addRoundRect(-hw, -hh, hw, hh, cr, cr, Path.Direction.CW)
        }
        ShapeType.Circle -> addCircle(0f, 0f, r, Path.Direction.CW)
        ShapeType.Square -> addRect(-r, -r, r, r, Path.Direction.CW)
        else -> {
            val n = when (t) { ShapeType.Triangle -> 3; ShapeType.Hexagon -> 6; else -> 10 }
            for (i in 0 until n) {
                val rr = if (t == ShapeType.Star && i % 2 == 1) r * .46f else r
                val a = (-PI / 2 + i * 2 * PI / n).toFloat()
                val px = cos(a) * rr; val py = sin(a) * rr
                if (i == 0) moveTo(px, py) else lineTo(px, py)
            }
            close()
        }
    }
}

fun baseFit(img: Bitmap, s: EditorState): Float {
    val cs = canvasSize(s, img)
    return max(cs.w / img.width, cs.h / img.height)
}

fun fit(img: Bitmap, s: EditorState): Float = baseFit(img, s) * s.zoom

private fun imageFrameExtents(s: EditorState, cs: CSize): Pair<Float, Float> {
    val r = min(cs.w, cs.h) * .5f * s.size
    if (s.shape != ShapeType.Rect && s.shape != ShapeType.Rounded) return Pair(r, r)
    val ex = cs.w * .5f * s.size
    val ey = cs.h * .5f * s.size
    val th = Math.toRadians(s.rotation.toDouble())
    val c = abs(cos(th)).toFloat()
    val sn = abs(sin(th)).toFloat()
    return Pair(ex * c + ey * sn, ex * sn + ey * c)
}

fun minZoom(s: EditorState, img: Bitmap): Float {
    val cs = canvasSize(s, img)
    val (a, b) = imageFrameExtents(s, cs)
    return max(a / (img.width / 2f), b / (img.height / 2f)) / baseFit(img, s)
}

fun clamp(s: EditorState, img: Bitmap): EditorState {
    val cs = canvasSize(s, img)
    val mz = minZoom(s, img)
    val z = s.zoom.coerceIn(mz, max(MAX_ZOOM, mz))
    val s2 = s.copy(zoom = z)
    val f = fit(img, s2)
    val (a, b) = imageFrameExtents(s2, cs)
    val ux = max(0f, img.width * f / 2f - a)
    val vy = max(0f, img.height * f / 2f - b)
    val th = Math.toRadians(s2.rotation.toDouble())
    val c = cos(th).toFloat()
    val sn = sin(th).toFloat()
    val u = (s2.x * c + s2.y * sn).coerceIn(-ux, ux)
    val v = (-s2.x * sn + s2.y * c).coerceIn(-vy, vy)
    return s2.copy(x = u * c - v * sn, y = u * sn + v * c)
}

fun Bitmap.fastBlur(r: Float): Bitmap {
    if (r <= 0f) return this
    val k = 1f / (1f + r)
    val small = Bitmap.createScaledBitmap(this, max(1, (width * k).toInt()), max(1, (height * k).toInt()), true)
    return Bitmap.createScaledBitmap(small, width, height, true)
}

fun drawStrokes(c: Canvas, cs: CSize, strokes: List<Stroke>, live: Stroke?) {
    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    fun one(st: Stroke) {
        p.color = st.color
        p.strokeWidth = st.size * W
        val n = st.pts.size / 2
        if (n == 0) return
        if (n == 1) { c.drawPoint(st.pts[0] * cs.w, st.pts[1] * cs.h, p); return }
        val path = Path()
        path.moveTo(st.pts[0] * cs.w, st.pts[1] * cs.h)
        for (i in 1 until n) path.lineTo(st.pts[2 * i] * cs.w, st.pts[2 * i + 1] * cs.h)
        c.drawPath(path, p)
    }
    strokes.forEach { one(it) }
    live?.let { one(it) }
}

fun render(c: Canvas, s: EditorState, src: Bitmap, live: Stroke? = null) {
    val cs = canvasSize(s, src)
    val save = c.save()
    if (!s.transparent) c.drawRect(0f, 0f, cs.w, cs.h, Paint().apply { color = s.bg })
    c.translate(cs.w / 2f, cs.h / 2f)
    c.clipPath(shapePath(s.shape, cs, s.size))
    c.translate(s.x, s.y)
    c.rotate(s.rotation)
    c.scale(if (s.flipX) -1f else 1f, if (s.flipY) -1f else 1f)
    val f = fit(src, s); val w = src.width * f; val h = src.height * f
    val p = Paint(Paint.FILTER_BITMAP_FLAG).apply { colorFilter = ColorMatrixColorFilter(filterMatrix(s)) }
    c.drawBitmap(src, null, RectF(-w / 2, -h / 2, w / 2, h / 2), p)
    c.restoreToCount(save)
    c.save()
    c.clipRect(0f, 0f, cs.w, cs.h)
    drawStrokes(c, cs, s.strokes, live)
    c.restore()
}

fun export(s: EditorState, src: Bitmap, longSide: Int = W): Bitmap {
    val cs = canvasSize(s, src)
    val k = longSide / W.toFloat()
    val out = Bitmap.createBitmap(
        max(1, (cs.w * k).roundToInt()), max(1, (cs.h * k).roundToInt()), Bitmap.Config.ARGB_8888
    )
    val c = Canvas(out)
    c.scale(k, k)
    render(c, s, src)
    return out
}

private fun filterMatrix(s: EditorState): ColorMatrix {
    val m = ColorMatrix()
    when (s.filter) {
        FilterType.Bw -> m.setSaturation(0f)
        FilterType.Sepia -> m.set(sepia(1f))
        FilterType.Invert -> m.set(floatArrayOf(-1f,0f,0f,0f,255f, 0f,-1f,0f,0f,255f, 0f,0f,-1f,0f,255f, 0f,0f,0f,1f,0f))
        FilterType.Vintage -> { m.set(sepia(.5f)); m.postConcat(ColorMatrix(hue(-8f))) }
        FilterType.Cool -> m.set(hue(180f))
        FilterType.Warm -> m.set(hue(-20f))
        FilterType.None -> {}
    }
    val b = s.brightness / 100f
    m.postConcat(ColorMatrix(floatArrayOf(b,0f,0f,0f,0f, 0f,b,0f,0f,0f, 0f,0f,b,0f,0f, 0f,0f,0f,1f,0f)))
    val c = s.contrast / 100f; val t = 128f * (1 - c)
    m.postConcat(ColorMatrix(floatArrayOf(c,0f,0f,0f,t, 0f,c,0f,0f,t, 0f,0f,c,0f,t, 0f,0f,0f,1f,0f)))
    m.postConcat(ColorMatrix().apply { setSaturation(s.saturate / 100f) })
    return m
}

private fun sepia(a: Float): FloatArray { val k = 1 - a; return floatArrayOf(
    .393f + .607f*k, .769f - .769f*k, .189f - .189f*k, 0f, 0f,
    .349f - .349f*k, .686f + .314f*k, .168f - .168f*k, 0f, 0f,
    .272f - .272f*k, .534f - .534f*k, .131f + .869f*k, 0f, 0f,
    0f, 0f, 0f, 1f, 0f) }

private fun hue(deg: Float): FloatArray {
    val r = Math.toRadians(deg.toDouble()); val c = cos(r).toFloat(); val s = sin(r).toFloat()
    return floatArrayOf(
        .213f + c*.787f - s*.213f, .715f - c*.715f - s*.715f, .072f - c*.072f + s*.928f, 0f, 0f,
        .213f - c*.213f + s*.143f, .715f + c*.285f + s*.140f, .072f - c*.072f - s*.283f, 0f, 0f,
        .213f - c*.213f - s*.787f, .715f - c*.715f + s*.715f, .072f + c*.928f + s*.072f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f)
}
