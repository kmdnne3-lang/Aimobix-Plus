package com.aimobix.plus.util

import android.content.Context
import android.content.res.Configuration
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Wraps the activity base context with the persisted app language.
 * Works on all Android versions without relying on system per-app language.
 */
object LocaleHelper {

    fun wrap(context: Context, languageTag: String): Context {
        val locale = Locale.forLanguageTag(languageTag)
        Locale.setDefault(locale)
        val config = Configuration(context.resources.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        return context.createConfigurationContext(config)
    }
}

object Formatters {

    /** 00:12:34 style connection timer. */
    fun formatDuration(totalSeconds: Long): String {
        val s = totalSeconds.coerceAtLeast(0)
        val h = s / 3600
        val m = (s % 3600) / 60
        val sec = s % 60
        return String.format(Locale.US, "%02d:%02d:%02d", h, m, sec)
    }

    /** Human readable byte size (B / KB / MB / GB). */
    fun formatBytes(bytes: Long): String {
        if (bytes < 0) return "0 B"
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        val gb = mb / 1024.0
        return when {
            gb >= 1.0 -> String.format(Locale.US, "%.2f GB", gb)
            mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
            kb >= 1.0 -> String.format(Locale.US, "%.1f KB", kb)
            else -> "$bytes B"
        }
    }

    fun formatTimestamp(timestamp: Long, locale: Locale): String {
        val sdf = SimpleDateFormat("yyyy/MM/dd • HH:mm", locale)
        return sdf.format(Date(timestamp))
    }

    fun formatTime(timestamp: Long, locale: Locale): String {
        val sdf = SimpleDateFormat("HH:mm", locale)
        return sdf.format(Date(timestamp))
    }
}
