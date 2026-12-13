package com.example.myandroidapp.data.repository

import com.example.myandroidapp.data.api.ApiClient
import com.google.gson.JsonObject

data class BookItem(
    val id: Int,
    val name: String,
    val pic: String,
    val remarks: String,
    val score: String,
)

data class BookChapter(
    val id: Int,
    val name: String,
    val url: String,
)

class ReadingRepository {
    private val api get() = ApiClient.api
    private val gson = com.google.gson.Gson()

    private fun JsonObject.str(key: String): String = get(key)?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
    private fun JsonObject.int(key: String): Int = get(key)?.takeIf { !it.isJsonNull }?.let { runCatching { it.asInt }.getOrNull() ?: runCatching { it.asString.toInt() }.getOrNull() } ?: 0
    private fun isOk(obj: JsonObject): Boolean {
        val code = obj.int("code"); val msg = obj.str("msg").lowercase()
        return code == 1 || code == 200 || (code == 0 && (msg == "success" || msg == "ok"))
    }
    private fun dataObj(obj: JsonObject): JsonObject = if (obj.has("data") && obj.get("data").isJsonObject) obj.getAsJsonObject("data") else obj
    private fun listFrom(obj: JsonObject): List<JsonObject> {
        val arr = when {
            obj.has("list") && obj.get("list").isJsonArray -> obj.getAsJsonArray("list")
            dataObj(obj).has("list") && dataObj(obj).get("list").isJsonArray -> dataObj(obj).getAsJsonArray("list")
            obj.has("data") && obj.get("data").isJsonArray -> obj.getAsJsonArray("data")
            else -> com.google.gson.JsonArray()
        }
        return arr.mapNotNull { if (it.isJsonObject) it.asJsonObject else null }
    }

    suspend fun fetchNovelList(typeId: Int = 0, keyword: String = "", page: Int = 1): Pair<List<BookItem>, Int> {
        val res = api.getNovelList(typeId = typeId, keyword = keyword, page = page, limit = 20)
        if (!isOk(res)) error(res.str("msg").ifBlank { "加载失败" })
        val items = listFrom(res).map {
            BookItem(
                id = it.int("art_id").takeIf { v -> v > 0 } ?: it.int("id"),
                name = it.str("art_name").ifBlank { it.str("name") },
                pic = it.str("art_pic").ifBlank { it.str("pic") },
                remarks = it.str("art_remarks").ifBlank { it.str("remarks") },
                score = it.str("art_score").ifBlank { it.str("score") },
            )
        }.filter { it.id > 0 }
        return items to res.int("pagecount").coerceAtLeast(1)
    }

    suspend fun fetchNovelDetail(artId: Int): JsonObject {
        val res = api.getNovelDetail(artId)
        if (!isOk(res)) error(res.str("msg").ifBlank { "加载失败" })
        return dataObj(res)
    }

    suspend fun fetchNovelChapters(artId: Int): List<BookChapter> {
        val res = api.getNovelChapters(artId)
        val list = if (res.isJsonArray) res.getAsJsonArray("list") else null
        val items = when {
            res.has("list") && res.get("list").isJsonArray -> res.getAsJsonArray("list")
            res.has("data") && res.get("data").isJsonArray -> res.getAsJsonArray("data")
            res.has("data") && res.get("data").isJsonObject -> {
                val d = res.getAsJsonObject("data")
                if (d.has("list") && d.get("list").isJsonArray) d.getAsJsonArray("list") else com.google.gson.JsonArray()
            }
            else -> com.google.gson.JsonArray()
        }
        return items.mapNotNull { el ->
            if (!el.isJsonObject) return@mapNotNull null
            val it = el.asJsonObject
            BookChapter(id = it.int("chapter_id").takeIf { v -> v > 0 } ?: it.int("id"), name = it.str("chapter_name").ifBlank { it.str("name") }, url = it.str("chapter_url").ifBlank { it.str("url") })
        }
    }

    suspend fun fetchComicList(typeId: Int = 0, keyword: String = "", page: Int = 1): Pair<List<BookItem>, Int> {
        val res = api.getComicList(typeId = typeId, keyword = keyword, page = page, limit = 20)
        if (!isOk(res)) error(res.str("msg").ifBlank { "加载失败" })
        val items = listFrom(res).map {
            BookItem(
                id = it.int("manga_id").takeIf { v -> v > 0 } ?: it.int("art_id").takeIf { v -> v > 0 } ?: it.int("id"),
                name = it.str("manga_name").ifBlank { it.str("art_name").ifBlank { it.str("name") } },
                pic = it.str("manga_pic").ifBlank { it.str("art_pic").ifBlank { it.str("pic") } },
                remarks = it.str("manga_remarks").ifBlank { it.str("art_remarks").ifBlank { it.str("remarks") } },
                score = it.str("manga_score").ifBlank { it.str("art_score").ifBlank { it.str("score") } },
            )
        }.filter { it.id > 0 }
        return items to res.int("pagecount").coerceAtLeast(1)
    }

    suspend fun fetchComicDetail(mangaId: Int): JsonObject {
        val res = api.getComicDetail(mangaId)
        if (!isOk(res)) error(res.str("msg").ifBlank { "加载失败" })
        return dataObj(res)
    }

    suspend fun fetchComicChapters(mangaId: Int): List<BookChapter> {
        val res = api.getComicChapters(mangaId)
        val items = when {
            res.has("list") && res.get("list").isJsonArray -> res.getAsJsonArray("list")
            res.has("data") && res.get("data").isJsonArray -> res.getAsJsonArray("data")
            res.has("data") && res.get("data").isJsonObject -> {
                val d = res.getAsJsonObject("data")
                if (d.has("list") && d.get("list").isJsonArray) d.getAsJsonArray("list") else com.google.gson.JsonArray()
            }
            else -> com.google.gson.JsonArray()
        }
        return items.mapNotNull { el ->
            if (!el.isJsonObject) return@mapNotNull null
            val it = el.asJsonObject
            BookChapter(id = it.int("chapter_id").takeIf { v -> v > 0 } ?: it.int("id"), name = it.str("chapter_name").ifBlank { it.str("name") }, url = it.str("chapter_url").ifBlank { it.str("url") })
        }
    }

    /**
     * 阅读地址云端解析（小说/漫画章节）：与视频一致，统一走后端 /v1/parse 云端解析。
     */
    suspend fun resolveReaderContent(rawUrl: String, mid: Int, from: String = ""): String {
        val url = rawUrl.trim().replace("\\/", "/")
        if (url.isBlank()) return ""
        return runCatching {
            val obj = api.parsePlayUrl(url = url, from = from, mid = mid, parseApi = "")
            val direct = obj.get("url")?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
            if (direct.startsWith("http")) return@runCatching direct
            val content = obj.get("content")?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
            if (content.isNotBlank()) return@runCatching content
            val data = obj.get("data")
            when {
                data == null || data.isJsonNull -> ""
                data.isJsonPrimitive -> data.asString.trim()
                data.isJsonArray -> data.asJsonArray.joinToString("\n") {
                    when {
                        it.isJsonPrimitive -> it.asString.trim()
                        it.isJsonObject -> it.asJsonObject.get("url")?.asString?.trim().orEmpty()
                        else -> ""
                    }
                }.trim()
                data.isJsonObject -> {
                    val d = data.asJsonObject
                    d.get("url")?.takeIf { !it.isJsonNull }?.asString?.trim()
                        ?: d.get("content")?.takeIf { !it.isJsonNull }?.asString?.trim()
                        ?: d.get("text")?.takeIf { !it.isJsonNull }?.asString?.trim()
                        ?: ""
                }
                else -> ""
            }
        }.getOrDefault("")
    }
}
