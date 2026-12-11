@file:OptIn(ExperimentalMaterial3Api::class)

package com.xreft.shapix

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private const val CONTACT_EMAIL = ""

@Composable
fun SettingsScreen(lang: Lang, onLang: (Lang) -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    fun t(k: String) = tr(lang, k)
    fun toast(key: String) = Toast.makeText(ctx, tr(lang, key), Toast.LENGTH_SHORT).show()
    BackHandler(onBack = onBack)
    val showBuy = !Store.isBazaar(ctx)

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text(if (lang.rtl) "→" else "←", fontSize = 22.sp, color = TEXT) }
            Text(t("settingsTitle"), fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }

        Section(t("languageHeading")) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Lang.values().forEach { l -> Chip(l == lang, l.label) { onLang(l) } }
            }
        }

        if (showBuy) {
            Section(t("adsHeading")) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(t("removeAdsRow"), fontSize = 14.sp)
                        Text(t("removeAdsSub"), color = MUTED, fontSize = 11.sp)
                    }
                    if (Billing.adsRemoved) {
                        Text(t("adsRemovedLabel"), color = TEAL, fontSize = 13.sp)
                    } else {
                        Button(onClick = {
                            ctx.findActivity()?.let { a -> Billing.buy(a) { key -> toast(key) } }
                        }) { Text(t("buyBtn")) }
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { ctx.findActivity()?.let { a -> Billing.restorePurchases(a) { key -> toast(key) } } },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(t("restoreBtn")) }
            }
        }

        Section(t("aboutHeading")) {
            Row(Modifier.fillMaxWidth()) {
                Text(t("versionLabel"), fontSize = 14.sp, modifier = Modifier.weight(1f))
                Text(BuildConfig.VERSION_NAME, color = MUTED, fontSize = 14.sp)
            }
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    val msg = tr(lang, "shareAppMsg").replace("{link}", Store.linksText(ctx))
                    Store.shareApp(ctx, msg)
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text(t("shareAppLabel")) }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = { Store.rate(ctx) }, modifier = Modifier.fillMaxWidth()) {
                Text(t("rateLabel"))
            }
            if (CONTACT_EMAIL.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        try {
                            ctx.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$CONTACT_EMAIL")))
                        } catch (e: Exception) {
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(t("contactLabel")) }
            }
        }
    }
}
