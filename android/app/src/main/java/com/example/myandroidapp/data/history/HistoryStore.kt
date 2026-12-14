package com.example.myandroidapp.data.history

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

data class LocalHistoryItem(
    val vodId: Int = 0,
    val name: String = "",
    val pic: String = "",
    val mid: Int = 0,
    val episodeIndex: Int = 0,
    val progress: Int = 0,
    val time: Long = System.currentTimeMillis(),
)

object HistoryStore {
    private const val PREF = "history_store"
    private const val KEY = "items"
    private val gson = Gson()

    private fun prefs(context: Context) = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    fun add(context: Context, item: LocalHistoryItem) {
        val list = getAll(context).toMutableList()
        list.removeAll { it.vodId == item.vodId && it.mid == item.mid }
        list.add(0, item.copy(time = System.currentTimeMillis()))
        val trimmed = list.take(100)
        prefs(context).edit().putString(KEY, gson.toJson(trimmed)).apply()
    }

    fun getAll(context: Context): List<LocalHistoryItem> {
        val raw = prefs(context).getString(KEY, null) ?: return emptyList()
        return runCatching {
            val type = object : TypeToken<List<LocalHistoryItem>>() {}.type
            gson.fromJson<List<LocalHistoryItem>>(raw, type) ?: emptyList()
        }.getOrElse { emptyList() }
    }

    fun remove(context: Context, vodId: Int, mid: Int) {
        val list = getAll(context).filterNot { it.vodId == vodId && it.mid == mid }
        prefs(context).edit().putString(KEY, gson.toJson(list)).apply()
    }

    fun clear(context: Context) {
        prefs(context).edit().remove(KEY).apply()
    }
}
