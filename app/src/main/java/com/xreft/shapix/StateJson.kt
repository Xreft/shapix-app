package com.xreft.shapix

import org.json.JSONArray
import org.json.JSONObject

object StateJson {
    fun toJson(s: EditorState): JSONObject {
        val o = JSONObject()
        o.put("shape", s.shape.name)
        o.put("ratio", s.ratio.name)
        o.put("freeRatio", s.freeRatio.toDouble())
        o.put("zoom", s.zoom.toDouble())
        o.put("rotation", s.rotation.toDouble())
        o.put("size", s.size.toDouble())
        o.put("x", s.x.toDouble())
        o.put("y", s.y.toDouble())
        o.put("flipX", s.flipX)
        o.put("flipY", s.flipY)
        o.put("filter", s.filter.name)
        o.put("brightness", s.brightness.toDouble())
        o.put("contrast", s.contrast.toDouble())
        o.put("saturate", s.saturate.toDouble())
        o.put("blur", s.blur.toDouble())
        o.put("transparent", s.transparent)
        o.put("bg", s.bg)
        val arr = JSONArray()
        for (st in s.strokes) {
            val so = JSONObject()
            so.put("c", st.color)
            so.put("s", st.size.toDouble())
            val pa = JSONArray()
            for (v in st.pts) pa.put(v.toDouble())
            so.put("p", pa)
            arr.put(so)
        }
        o.put("strokes", arr)
        return o
    }

    private inline fun <reified T : Enum<T>> enumOr(name: String, def: T): T =
        enumValues<T>().firstOrNull { it.name == name } ?: def

    fun fromJson(o: JSONObject): EditorState {
        val d = EditorState()
        val strokes = ArrayList<Stroke>()
        val arr = o.optJSONArray("strokes")
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val so = arr.getJSONObject(i)
                val pa = so.getJSONArray("p")
                val pts = ArrayList<Float>(pa.length())
                for (j in 0 until pa.length()) pts.add(pa.getDouble(j).toFloat())
                strokes.add(Stroke(so.getInt("c"), so.getDouble("s").toFloat(), pts))
            }
        }
        return EditorState(
            shape = enumOr(o.optString("shape"), d.shape),
            ratio = enumOr(o.optString("ratio"), d.ratio),
            freeRatio = o.optDouble("freeRatio", d.freeRatio.toDouble()).toFloat(),
            zoom = o.optDouble("zoom", d.zoom.toDouble()).toFloat(),
            rotation = o.optDouble("rotation", d.rotation.toDouble()).toFloat(),
            size = o.optDouble("size", d.size.toDouble()).toFloat(),
            x = o.optDouble("x", d.x.toDouble()).toFloat(),
            y = o.optDouble("y", d.y.toDouble()).toFloat(),
            flipX = o.optBoolean("flipX", d.flipX),
            flipY = o.optBoolean("flipY", d.flipY),
            filter = enumOr(o.optString("filter"), d.filter),
            brightness = o.optDouble("brightness", d.brightness.toDouble()).toFloat(),
            contrast = o.optDouble("contrast", d.contrast.toDouble()).toFloat(),
            saturate = o.optDouble("saturate", d.saturate.toDouble()).toFloat(),
            blur = o.optDouble("blur", d.blur.toDouble()).toFloat(),
            transparent = o.optBoolean("transparent", d.transparent),
            bg = o.optInt("bg", d.bg),
            strokes = strokes
        )
    }
}
