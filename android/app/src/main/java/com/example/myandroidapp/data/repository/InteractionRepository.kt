package com.example.myandroidapp.data.repository

import android.content.Context
import com.example.myandroidapp.data.api.ApiClient
import com.example.myandroidapp.data.history.HistoryStore
import com.example.myandroidapp.data.history.LocalHistoryItem
import com.google.gson.JsonObject

class InteractionRepository {
    private val api get() = ApiClient.api

    private fun JsonObject.ok(): Boolean {
        val code = get("code")?.asInt ?: 0
        val msg = get("msg")?.asString?.lowercase().orEmpty()
        return code == 1 || code == 200 || (code == 0 && (msg == "success" || msg == "ok"))
    }

    suspend fun reportHistory(
        vodId: Int,
        name: String,
        pic: String,
        mid: Int = 13,
        episodeIndex: Int = 0,
        progress: Int = 0,
        duration: Int = 0,
        playSource: String = "",
        context: Context? = null,
    ) {
        if (context != null) {
            runCatching { HistoryStore.add(context, LocalHistoryItem(vodId = vodId, name = name, pic = pic, mid = mid, episodeIndex = episodeIndex, progress = progress)) }
        }
        runCatching {
            api.addHistory(mapOf(
                "vod_id" to vodId,
                "name" to name,
                "pic" to pic,
                "mid" to mid,
                "episode_index" to episodeIndex,
                "progress" to progress,
                "play_progress" to progress,
                "play_duration" to duration,
                "play_source" to playSource,
            ))
        }
    }

    suspend fun isFavorite(vodId: Int, mid: Int = 13): Boolean {
        val res = runCatching { api.getFavorites(page = 1, limit = 50, mid = mid) }.getOrNull() ?: return false
        val list = when {
            res.has("list") && res.get("list").isJsonArray -> res.getAsJsonArray("list")
            res.has("data") && res.get("data").isJsonObject && res.getAsJsonObject("data").has("list") -> res.getAsJsonObject("data").getAsJsonArray("list")
            else -> com.google.gson.JsonArray()
        }
        return list.any { it.isJsonObject && it.asJsonObject.get("vod_id")?.asInt == vodId }
    }

    suspend fun toggleFavorite(vodId: Int, name: String, pic: String, mid: Int = 13, currentlyFav: Boolean = false): Boolean {
        val res = runCatching {
            if (currentlyFav) api.deleteFavorite(mapOf("vod_id" to vodId, "mid" to mid))
            else api.addFavoriteSimple(mapOf("vod_id" to vodId, "name" to name, "pic" to pic, "mid" to mid))
        }.getOrNull() ?: return false
        return res.ok() || res.get("msg")?.asString?.isNotBlank() == true
    }

    suspend fun like(vodId: Int, mid: Int = 13): Boolean {
        val res = runCatching { api.likeVod(mapOf("vod_id" to vodId, "mid" to mid, "dianzan" to true)) }.getOrNull() ?: return false
        return res.ok()
    }
}
