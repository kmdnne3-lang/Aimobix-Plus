package com.aimobix.plus.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Supported app languages. Persian is the default and RTL-first. */
enum class AppLanguage(val tag: String) {
    FA("fa"),
    EN("en");

    companion object {
        fun fromTag(tag: String?): AppLanguage = if (tag == "en") EN else FA
    }
}

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class AccentColor {
    PURPLE, BLUE, GREEN, RED, YELLOW, PINK;

    companion object {
        fun fromName(name: String?): AccentColor =
            entries.firstOrNull { it.name == name } ?: PURPLE
    }
}

/** How the connection is established. */
enum class ConnectionMethod { DNS_ONLY, WIREGUARD }

/**
 * Central, real persisted settings store (SharedPreferences).
 * Values are exposed as StateFlows so the whole UI reacts live to changes.
 */
class SettingsRepository(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _language = MutableStateFlow(AppLanguage.fromTag(prefs.getString(KEY_LANGUAGE, null)))
    private val _themeMode = MutableStateFlow(
        prefs.getString(KEY_THEME_MODE, null)?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
            ?: ThemeMode.SYSTEM
    )
    private val _accent = MutableStateFlow(AccentColor.fromName(prefs.getString(KEY_ACCENT, null)))
    private val _dnsPrimary = MutableStateFlow(prefs.getString(KEY_DNS_PRIMARY, null) ?: "8.8.8.8")
    private val _dnsSecondary = MutableStateFlow(prefs.getString(KEY_DNS_SECONDARY, null) ?: "1.1.1.1")
    private val _notificationsEnabled = MutableStateFlow(prefs.getBoolean(KEY_NOTIFICATIONS, true))
    private val _excludedApps = MutableStateFlow(prefs.getStringSet(KEY_EXCLUDED_APPS, emptySet()).orEmpty().toSet())
    private val _method = MutableStateFlow(
        prefs.getString(KEY_METHOD, null)?.let { runCatching { ConnectionMethod.valueOf(it) }.getOrNull() }
            ?: ConnectionMethod.DNS_ONLY
    )
    private val _selectedDnsHost = MutableStateFlow(prefs.getString(KEY_SELECTED_DNS, null) ?: "8.8.8.8")
    private val _selectedWgName = MutableStateFlow(prefs.getString(KEY_SELECTED_WG, null))

    val language: StateFlow<AppLanguage> = _language
    val themeMode: StateFlow<ThemeMode> = _themeMode
    val accent: StateFlow<AccentColor> = _accent
    val dnsPrimary: StateFlow<String> = _dnsPrimary
    val dnsSecondary: StateFlow<String> = _dnsSecondary
    val notificationsEnabled: StateFlow<Boolean> = _notificationsEnabled
    val excludedApps: StateFlow<Set<String>> = _excludedApps
    val method: StateFlow<ConnectionMethod> = _method
    val selectedDnsHost: StateFlow<String> = _selectedDnsHost
    val selectedWgName: StateFlow<String?> = _selectedWgName

    fun setLanguage(value: AppLanguage) {
        prefs.edit().putString(KEY_LANGUAGE, value.tag).apply()
        _language.value = value
    }

    fun setThemeMode(value: ThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, value.name).apply()
        _themeMode.value = value
    }

    fun setAccent(value: AccentColor) {
        prefs.edit().putString(KEY_ACCENT, value.name).apply()
        _accent.value = value
    }

    fun setDns(primary: String, secondary: String?) {
        prefs.edit().putString(KEY_DNS_PRIMARY, primary)
            .putString(KEY_DNS_SECONDARY, secondary?.takeIf { it.isNotBlank() }).apply()
        _dnsPrimary.value = primary
        _dnsSecondary.value = secondary?.takeIf { it.isNotBlank() } ?: ""
    }

    fun setNotificationsEnabled(value: Boolean) {
        prefs.edit().putBoolean(KEY_NOTIFICATIONS, value).apply()
        _notificationsEnabled.value = value
    }

    fun setExcludedApps(value: Set<String>) {
        prefs.edit().putStringSet(KEY_EXCLUDED_APPS, value).apply()
        _excludedApps.value = value
    }

    fun setMethod(value: ConnectionMethod) {
        prefs.edit().putString(KEY_METHOD, value.name).apply()
        _method.value = value
    }

    fun setSelectedDns(host: String) {
        prefs.edit().putString(KEY_SELECTED_DNS, host).apply()
        _selectedDnsHost.value = host
    }

    fun setSelectedWg(name: String?) {
        prefs.edit().putString(KEY_SELECTED_WG, name).apply()
        _selectedWgName.value = name
    }

    fun clearAll() {
        prefs.edit().clear().apply()
        _language.value = AppLanguage.FA
        _themeMode.value = ThemeMode.SYSTEM
        _accent.value = AccentColor.PURPLE
        _dnsPrimary.value = "8.8.8.8"
        _dnsSecondary.value = "1.1.1.1"
        _notificationsEnabled.value = true
        _excludedApps.value = emptySet()
        _method.value = ConnectionMethod.DNS_ONLY
        _selectedDnsHost.value = "8.8.8.8"
        _selectedWgName.value = null
    }

    companion object {
        private const val PREFS_NAME = "aimobix_settings"
        private const val KEY_LANGUAGE = "language"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_ACCENT = "accent"
        private const val KEY_DNS_PRIMARY = "dns_primary"
        private const val KEY_DNS_SECONDARY = "dns_secondary"
        private const val KEY_NOTIFICATIONS = "notifications_enabled"
        private const val KEY_EXCLUDED_APPS = "excluded_apps"
        private const val KEY_METHOD = "connection_method"
        private const val KEY_SELECTED_DNS = "selected_dns"
        private const val KEY_SELECTED_WG = "selected_wg"

        /** Synchronous read used by MainActivity.attachBaseContext. */
        fun getLanguageSync(context: Context): String {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            return AppLanguage.fromTag(prefs.getString(KEY_LANGUAGE, null)).tag
        }
    }
}
