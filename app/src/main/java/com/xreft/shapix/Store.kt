package com.xreft.shapix

import android.content.Context
import android.content.Intent
import android.net.Uri

object Store {
    private const val PKG = "com.xreft.shapix"
    private const val MYKET = "ir.mservices.market"
    private const val BAZAAR = "com.farsitel.bazaar"

    @Suppress("DEPRECATION")
    private fun installer(ctx: Context): String? {
        return try {
            ctx.packageManager.getInstallerPackageName(ctx.packageName)
        } catch (e: Exception) {
            null
        }
    }

    fun isBazaar(ctx: Context): Boolean = installer(ctx) == BAZAAR

    fun linksText(ctx: Context): String = when (installer(ctx)) {
        BAZAAR -> "https://cafebazaar.ir/app/$PKG"
        MYKET -> "https://myket.ir/app/$PKG"
        else -> "Myket: https://myket.ir/app/$PKG\nBazaar: https://cafebazaar.ir/app/$PKG"
    }

    private fun webLink(ctx: Context): String =
        if (isBazaar(ctx)) "https://cafebazaar.ir/app/$PKG" else "https://myket.ir/app/$PKG"

    fun rate(ctx: Context) {
        try {
            if (isBazaar(ctx)) {
                val i = Intent(Intent.ACTION_EDIT, Uri.parse("bazaar://details?id=$PKG"))
                i.setPackage(BAZAAR)
                ctx.startActivity(i)
            } else {
                ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(webLink(ctx))))
            }
        } catch (e: Exception) {
            try {
                ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(webLink(ctx))))
            } catch (e2: Exception) {
            }
        }
    }

    fun shareApp(ctx: Context, text: String) {
        try {
            val send = Intent(Intent.ACTION_SEND)
            send.type = "text/plain"
            send.putExtra(Intent.EXTRA_TEXT, text)
            ctx.startActivity(Intent.createChooser(send, null))
        } catch (e: Exception) {
        }
    }
}
