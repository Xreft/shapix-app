package com.xreft.shapix

import android.graphics.Color

enum class ShapeType { Rect, Circle, Triangle, Square, Rounded, Star, Hexagon }
enum class FilterType { None, Bw, Sepia, Invert, Vintage, Cool, Warm }
enum class Ratio(val value: Float?) {
    R11(1f), R34(3f / 4f), R23(2f / 3f), R43(4f / 3f), R169(16f / 9f), Orig(null), Free(null)
}

data class Stroke(val color: Int, val size: Float, val pts: List<Float>)

data class EditorState(
    val shape: ShapeType = ShapeType.Rect,
    val ratio: Ratio = Ratio.R11,
    val freeRatio: Float = 1f,
    val zoom: Float = 1f, val rotation: Float = 0f, val size: Float = 1f,
    val x: Float = 0f, val y: Float = 0f,
    val flipX: Boolean = false, val flipY: Boolean = false,
    val filter: FilterType = FilterType.None,
    val brightness: Float = 100f, val contrast: Float = 100f,
    val saturate: Float = 100f, val blur: Float = 0f,
    val transparent: Boolean = true, val bg: Int = Color.WHITE,
    val strokes: List<Stroke> = emptyList()
)
