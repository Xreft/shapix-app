package com.xreft.shapix

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import java.util.Locale

private fun systemLangCode(): String = when (Locale.getDefault().language) {
    "ar" -> "ar"
    "fa" -> "fa"
    else -> "en"
}

@Composable
fun AppRoot() {
    val ctx = LocalContext.current
    var langCode by rememberSaveable { mutableStateOf(Prefs.lang(ctx) ?: systemLangCode()) }
    var screen by rememberSaveable { mutableStateOf("home") }
    var projectId by rememberSaveable { mutableStateOf("") }
    var preset by rememberSaveable { mutableStateOf("") }
    val lang = Lang.values().first { it.code == langCode }

    CompositionLocalProvider(
        LocalLayoutDirection provides if (lang.rtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    ) {
        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (screen) {
                    "settings" -> SettingsScreen(
                        lang = lang,
                        onLang = { langCode = it.code; Prefs.setLang(ctx, it.code) },
                        onBack = { screen = "home" }
                    )
                    "editor" -> key(projectId) {
                        EditorScreen(lang, projectId, preset) { screen = "home" }
                    }
                    else -> HomeScreen(
                        lang = lang,
                        onSettings = { screen = "settings" },
                        onOpen = { id, pr -> projectId = id; preset = pr; screen = "editor" }
                    )
                }
            }
            if (!Billing.adsRemoved) BannerAd(Ads.BANNER_ID)
        }
    }
}
