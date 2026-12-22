package com.aimobix.plus

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.material3.MaterialTheme
import com.aimobix.plus.data.SettingsRepository
import com.aimobix.plus.ui.navigation.AimobixNavHost
import com.aimobix.plus.ui.theme.accentColorScheme
import com.aimobix.plus.util.LocaleHelper

class MainActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        // Applies the persisted language + RTL direction for Persian on every Android version.
        super.attachBaseContext(
            LocaleHelper.wrap(newBase, SettingsRepository.getLanguageSync(newBase))
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as AimobixApp
        setContent {
            val themeMode by app.settingsRepo.themeMode.collectAsState()
            val accent by app.settingsRepo.accent.collectAsState()
            val dark = when (themeMode) {
                com.aimobix.plus.data.ThemeMode.DARK -> true
                com.aimobix.plus.data.ThemeMode.LIGHT -> false
                com.aimobix.plus.data.ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }
            MaterialTheme(
                colorScheme = accentColorScheme(accent, dark)
            ) {
                AimobixNavHost(app)
            }
        }
    }
}
