package com.example.myandroidapp.data.repository

import com.example.myandroidapp.data.api.ApiClient
import com.google.gson.JsonObject

data class WatchRoomItem(
    val roomId: Int,
    val roomName: String,
    val vodId: Int,
    val vodName: String,
    val userName: String,
    val onlineCount: Int,
    val status: String,
    val hasPassword: Boolean = false,
)

class WatchTogetherRepository {
    private val api get() = ApiClient.api

    suspend fun fetchRooms(vodId: Int? = null, keyword: String = ""): List<WatchRoomItem> {
        val obj = api.getWatchRooms(vodId = vodId?.takeIf { it > 0 }, keyword = keyword.ifBlank { null })
        val rawList = when {
            obj.has("list") && obj.get("list").isJsonArray -> obj.getAsJsonArray("list")
            obj.has("data") && obj.get("data").isJsonArray -> obj.getAsJsonArray("data")
            obj.has("data") && obj.get("data").isJsonObject -> {
                val d = obj.getAsJsonObject("data")
                when {
                    d.has("list") && d.get("list").isJsonArray -> d.getAsJsonArray("list")
                    else -> com.google.gson.JsonArray()
                }
            }
            else -> com.google.gson.JsonArray()
        }
        return rawList.mapNotNull { el ->
            if (!el.isJsonObject) return@mapNotNull null
            val m = el.asJsonObject
            WatchRoomItem(
                roomId = m.int("room_id"),
                roomName = m.str("room_name").ifBlank { "一起看房间" },
                vodId = m.int("vod_id"),
                vodName = m.str("vod_name"),
                userName = m.str("user_name"),
                onlineCount = m.int("online_count"),
                status = m.str("status"),
                hasPassword = runCatching { m.get("has_password")?.asBoolean ?: false }.getOrDefault(false),
            )
        }.filter { it.onlineCount > 0 || it.status == "active" }
    }

    suspend fun createRoom(
        roomName: String,
        vodId: Int,
        vodName: String,
        userName: String,
        playUrl: String = "",
        episodeIndex: Int = 0,
        password: String = "",
    ): JsonObject {
        return api.createWatchRoom(
            buildMap {
                put("room_name", roomName)
                put("vod_id", vodId)
                put("vod_name", vodName)
                put("user_name", userName)
                put("max_users", 10)
                if (playUrl.isNotBlank()) put("play_url", playUrl)
                put("episode_index", episodeIndex)
                if (password.isNotBlank()) put("password", password)
            }
        )
    }

    suspend fun joinRoom(roomId: Int, password: String = ""): JsonObject {
        return api.joinWatchRoom(
            buildMap {
                put("room_id", roomId)
                if (password.isNotBlank()) put("password", password)
            }
        )
    }

    fun watchWsUrl(): String {
        val base = java.net.URI(ApiClient.baseUrl)
        val scheme = if (base.scheme == "https") "wss" else "ws"
        val port = if (base.port != -1) ":${base.port}" else ""
        val path = base.path.trimEnd('/')
        return "$scheme://${base.host}$port$path/v1/watch/ws"
    }

    private fun JsonObject.str(key: String): String =
        get(key)?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()

    private fun JsonObject.int(key: String): Int =
        get(key)?.takeIf { !it.isJsonNull }?.let {
            runCatching { it.asInt }.getOrNull() ?: runCatching { it.asString.toInt() }.getOrNull()
        } ?: 0
}
