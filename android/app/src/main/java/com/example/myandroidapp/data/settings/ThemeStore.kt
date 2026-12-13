package com.example.myandroidapp.data.settings

import android.content.Context
import android.content.SharedPreferences

object ThemeStore {
    private const val PREF = "app_settings"
    private const val KEY_DARK = "dark_mode"
    private lateinit var sp: SharedPreferences

    fun init(context: Context) {
        if (::sp.isInitialized) return
        sp = context.applicationContext.getSharedPreferences(PREF, Context.MODE_PRIVATE)
    }

    fun isDark(): Boolean = if (::sp.isInitialized) sp.getBoolean(KEY_DARK, false) else false

    fun setDark(value: Boolean) {
        if (!::sp.isInitialized) return
        sp.edit().putBoolean(KEY_DARK, value).apply()
    }
}
