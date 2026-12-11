package com.xreft.shapix

import android.content.Context

object Prefs {
    private const val P = "shapix_prefs"

    fun lang(ctx: Context): String? =
        ctx.getSharedPreferences(P, Context.MODE_PRIVATE).getString("lang", null)

    fun setLang(ctx: Context, code: String) {
        ctx.getSharedPreferences(P, Context.MODE_PRIVATE).edit().putString("lang", code).apply()
    }
}
