package com.example.myandroidapp.data.settings

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class ThemeModePref { SYSTEM, LIGHT, DARK }

object ThemeStore {
    private const val PREF = "app_settings"
    private const val KEY_MODE = "theme_mode" // system/light/dark
    private const val KEY_DARK = "dark_mode" // legacy
    private lateinit var sp: SharedPreferences

    var modePref: ThemeModePref by mutableStateOf(ThemeModePref.SYSTEM)
        private set

    fun init(context: Context) {
        if (::sp.isInitialized) return
        sp = context.applicationContext.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        modePref = readMode()
    }

    private fun readMode(): ThemeModePref {
        if (!::sp.isInitialized) return ThemeModePref.SYSTEM
        val v = sp.getString(KEY_MODE, null)
        return when (v) {
            "light" -> ThemeModePref.LIGHT
            "dark" -> ThemeModePref.DARK
            "system" -> ThemeModePref.SYSTEM
            else -> {
                if (sp.contains(KEY_DARK)) {
                    if (sp.getBoolean(KEY_DARK, false)) ThemeModePref.DARK else ThemeModePref.LIGHT
                } else ThemeModePref.SYSTEM
            }
        }
    }

    fun mode(): ThemeModePref = modePref

    fun setMode(mode: ThemeModePref) {
        modePref = mode
        if (!::sp.isInitialized) return
        val v = when (mode) {
            ThemeModePref.SYSTEM -> "system"
            ThemeModePref.LIGHT -> "light"
            ThemeModePref.DARK -> "dark"
        }
        sp.edit().putString(KEY_MODE, v).apply()
    }

    // compat
    fun isDark(): Boolean = mode() == ThemeModePref.DARK
    fun setDark(value: Boolean) = setMode(if (value) ThemeModePref.DARK else ThemeModePref.LIGHT)
}
