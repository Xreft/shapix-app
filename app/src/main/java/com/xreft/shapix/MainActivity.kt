package com.xreft.shapix

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Billing.init(this)
        if (!Billing.adsRemoved) Ads.init(this)
        val bars = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = TEAL, onPrimary = Color(0xFF041C29), background = BG, surface = PANEL
                )
            ) {
                Surface(Modifier.fillMaxSize(), color = BG, contentColor = TEXT) { AppRoot() }
            }
        }
    }

    override fun onDestroy() {
        Billing.dispose()
        super.onDestroy()
    }
}
