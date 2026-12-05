package com.onestankin.smartWH.ui.settings

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.edit

object ThemeSettings {

    const val MODE_LIGHT = "light"
    const val MODE_DARK = "dark"
    const val MODE_SYSTEM = "system"

    private const val PREFS_NAME = "app_settings"
    private const val KEY_THEME_MODE = "theme_mode"
    private const val KEY_LEGACY_DARK_THEME = "dark_theme"

    fun currentMode(context: Context): String {
        val preferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        preferences.getString(KEY_THEME_MODE, null)?.let { return it }

        if (preferences.contains(KEY_LEGACY_DARK_THEME)) {
            return if (preferences.getBoolean(KEY_LEGACY_DARK_THEME, false)) {
                MODE_DARK
            } else {
                MODE_LIGHT
            }
        }

        return MODE_SYSTEM
    }

    fun save(context: Context, mode: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit {
                putString(KEY_THEME_MODE, mode)
            }
    }

    fun applySaved(context: Context) {
        AppCompatDelegate.setDefaultNightMode(nightModeFor(currentMode(context)))
    }

    fun apply(mode: String) {
        AppCompatDelegate.setDefaultNightMode(nightModeFor(mode))
    }

    private fun nightModeFor(mode: String): Int = when (mode) {
        MODE_LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
        MODE_DARK -> AppCompatDelegate.MODE_NIGHT_YES
        else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
    }
}
