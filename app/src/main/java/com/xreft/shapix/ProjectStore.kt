package com.xreft.shapix

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

class Loaded(val state: EditorState, val bmp: Bitmap, val name: String)

object ProjectStore {
    const val MAX = 10

    class Meta(val id: String, val name: String, val updated: Long, val thumb: File)

    private fun root(ctx: Context): File {
        val d = File(ctx.filesDir, "projects")
        d.mkdirs()
        return d
    }

    private fun dir(ctx: Context, id: String) = File(root(ctx), id)

    fun list(ctx: Context): List<Meta> {
        val out = ArrayList<Meta>()
        for (d in root(ctx).listFiles() ?: emptyArray<File>()) {
            try {
                val m = JSONObject(File(d, "meta.json").readText())
                out.add(Meta(d.name, m.getString("name"), m.getLong("updated"), File(d, "thumb.jpg")))
            } catch (e: Exception) {
            }
        }
        out.sortByDescending { it.updated }
        return out
    }

    private fun writeMeta(d: File, name: String) {
        val m = JSONObject()
        m.put("name", name)
        m.put("updated", System.currentTimeMillis())
        File(d, "meta.json").writeText(m.toString())
    }

    private fun saveThumb(d: File, state: EditorState, base: Bitmap) {
        val st = state.copy(transparent = false, bg = 0xFF202A3D.toInt())
        val t = export(st, base, 256)
        FileOutputStream(File(d, "thumb.jpg")).use { t.compress(Bitmap.CompressFormat.JPEG, 85, it) }
    }

    fun create(ctx: Context, bmp: Bitmap, name: String, state: EditorState): String {
        val all = list(ctx)
        if (all.size >= MAX) all.drop(MAX - 1).forEach { delete(ctx, it.id) }
        val id = System.currentTimeMillis().toString() + "-" + (0..999).random()
        val d = dir(ctx, id)
        d.mkdirs()
        val png = bmp.hasAlpha()
        FileOutputStream(File(d, if (png) "original.png" else "original.jpg")).use {
            if (png) bmp.compress(Bitmap.CompressFormat.PNG, 100, it)
            else bmp.compress(Bitmap.CompressFormat.JPEG, 95, it)
        }
        writeMeta(d, name)
        File(d, "state.json").writeText(StateJson.toJson(state).toString())
        saveThumb(d, state, bmp)
        return id
    }

    fun save(ctx: Context, id: String, state: EditorState, base: Bitmap) {
        val d = dir(ctx, id)
        if (!d.exists()) return
        try {
            File(d, "state.json").writeText(StateJson.toJson(state).toString())
            val name = JSONObject(File(d, "meta.json").readText()).optString("name", "image")
            writeMeta(d, name)
            saveThumb(d, state, base)
        } catch (e: Exception) {
        }
    }

    fun load(ctx: Context, id: String): Loaded? {
        try {
            val d = dir(ctx, id)
            val f = listOf("original.jpg", "original.png").map { File(d, it) }.firstOrNull { it.exists() }
                ?: return null
            val bmp = BitmapFactory.decodeFile(f.path) ?: return null
            val st = StateJson.fromJson(JSONObject(File(d, "state.json").readText()))
            val name = JSONObject(File(d, "meta.json").readText()).optString("name", "image")
            return Loaded(st, bmp, name)
        } catch (e: Exception) {
            return null
        } catch (e: OutOfMemoryError) {
            return null
        }
    }

    fun delete(ctx: Context, id: String) {
        dir(ctx, id).deleteRecursively()
    }
}
