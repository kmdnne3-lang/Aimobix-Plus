package com.aimobix.plus.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/** An imported, real WireGuard server configuration (stored encrypted at rest). */
data class WgServerConfig(
    val name: String,
    val confText: String,
    val savedAt: Long
)

/**
 * Stores WireGuard configurations with EncryptedSharedPreferences (AES-256-GCM).
 * Private keys never touch the disk in plain text.
 */
class SecureConfigStore(context: Context) {

    private val esp: SharedPreferences by lazy {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context,
            "aimobix_secure",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    fun getAll(): List<WgServerConfig> {
        val names = esp.getStringSet(KEY_NAMES, emptySet()).orEmpty()
        return names.mapNotNull { name ->
            val conf = esp.getString("conf_$name", null)
            if (conf.isNullOrBlank()) return@mapNotNull null
            val savedAt = esp.getLong("ts_$name", 0L)
            WgServerConfig(name, conf, savedAt)
        }.sortedByDescending { it.savedAt }
    }

    fun get(name: String): WgServerConfig? =
        esp.getString("conf_$name", null)?.let { conf ->
            WgServerConfig(name, conf, esp.getLong("ts_$name", 0L))
        }

    /** @return the stored name of the configuration. */
    fun save(name: String, confText: String): String {
        val finalName = if (name.isBlank()) "WG-${System.currentTimeMillis() % 100000}" else name
        val names = esp.getStringSet(KEY_NAMES, emptySet()).orEmpty().toMutableSet()
        names += finalName
        esp.edit()
            .putStringSet(KEY_NAMES, names)
            .putString("conf_$finalName", confText)
            .putLong("ts_$finalName", System.currentTimeMillis())
            .apply()
        return finalName
    }

    fun delete(name: String) {
        val names = esp.getStringSet(KEY_NAMES, emptySet()).orEmpty().toMutableSet()
        names -= name
        esp.edit()
            .putStringSet(KEY_NAMES, names)
            .remove("conf_$name")
            .remove("ts_$name")
            .apply()
    }

    fun clear() {
        esp.edit().clear().apply()
    }

    private companion object {
        const val KEY_NAMES = "wg_config_names"
    }
}
