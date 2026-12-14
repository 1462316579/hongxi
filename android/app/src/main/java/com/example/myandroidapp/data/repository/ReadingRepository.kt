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

data class BookChapterSource(
    val sid: String = "",
    val from: String = "",
    val note: String = "",
    val server: String = "",
    val order: Int = 0,
    val chapters: List<BookChapter> = emptyList(),
    val ps: String = "0",
    val parse: String = "",
) {
    val label: String
        get() = when {
            note.isNotBlank() -> note
            from.isNotBlank() && !from.equals("direct", true) -> from
            else -> "线路$order"
        }
}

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

    private fun parseChapterString(raw: String, fallbackUnit: String): List<BookChapter> {
        val normalized = raw.replace("\r", "").replace("\n", "#").replace("\\/", "/")
        val out = mutableListOf<BookChapter>()
        for (part in normalized.split("#")) {
            var value = part.trim()
            if (value.isEmpty()) continue
            var name = ""
            val sep = value.indexOf("$")
            if (sep > 0) {
                name = value.substring(0, sep).trim()
                value = value.substring(sep + 1).trim()
            }
            if (value.isEmpty()) continue
            out.add(BookChapter(id = out.size, name = name.ifBlank { "第${out.size + 1}$fallbackUnit" }, url = value))
        }
        return out
    }

    private fun parseChapterSources(obj: JsonObject, fallbackUnit: String): List<BookChapterSource> {
        val arr = when {
            obj.has("list") && obj.get("list").isJsonArray -> obj.getAsJsonArray("list")
            obj.has("data") && obj.get("data").isJsonArray -> obj.getAsJsonArray("data")
            obj.has("data") && obj.get("data").isJsonObject -> {
                val d = obj.getAsJsonObject("data")
                when {
                    d.has("list") && d.get("list").isJsonArray -> d.getAsJsonArray("list")
                    d.has("sources") && d.get("sources").isJsonArray -> d.getAsJsonArray("sources")
                    else -> com.google.gson.JsonArray()
                }
            }
            else -> com.google.gson.JsonArray()
        }
        val sources = mutableListOf<BookChapterSource>()
        arr.forEachIndexed { i, el ->
            if (!el.isJsonObject) return@forEachIndexed
            val it = el.asJsonObject
            val rawUrl = it.str("url")
            // source-grouped format: url contains "name$url#..."
            val chapters = if (rawUrl.contains("#") || rawUrl.contains("$")) {
                parseChapterString(rawUrl, fallbackUnit)
            } else {
                // flat chapter list format
                val one = BookChapter(
                    id = it.int("chapter_id").takeIf { v -> v > 0 } ?: it.int("id"),
                    name = it.str("chapter_name").ifBlank { it.str("name").ifBlank { "第${i + 1}$fallbackUnit" } },
                    url = rawUrl.ifBlank { it.str("chapter_url") }
                )
                if (one.url.isBlank()) emptyList() else listOf(one)
            }
            if (chapters.isEmpty()) return@forEachIndexed
            val sid = it.str("sid")
            val from = it.str("from")
            val note = it.str("note")
            // if flat format (no sid/from/note and parsed as single per item), we'll merge later
            sources.add(BookChapterSource(sid = sid, from = from, note = note, server = it.str("server"), order = i + 1, chapters = chapters, ps = it.str("ps").ifBlank { "0" }, parse = it.str("parse")))
        }

        // merge flat items into one source when they look like plain chapter rows
        val looksFlat = sources.isNotEmpty() && sources.all { it.sid.isBlank() && it.from.isBlank() && it.note.isBlank() && it.chapters.size == 1 }
        if (looksFlat) {
            return listOf(BookChapterSource(order = 1, chapters = sources.map { it.chapters.first() }))
        }
        return sources
    }

    suspend fun fetchNovelChapterSources(artId: Int): List<BookChapterSource> {
        val res = api.getNovelChapters(artId)
        return parseChapterSources(res, "章")
    }

    suspend fun fetchNovelChapters(artId: Int): List<BookChapter> {
        return fetchNovelChapterSources(artId).flatMap { it.chapters }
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

    suspend fun fetchComicChapterSources(mangaId: Int): List<BookChapterSource> {
        val res = api.getComicChapters(mangaId)
        return parseChapterSources(res, "话")
    }

    suspend fun fetchComicChapters(mangaId: Int): List<BookChapter> {
        return fetchComicChapterSources(mangaId).flatMap { it.chapters }
    }

    /**
     * 阅读地址云端解析（小说/漫画章节）：与视频一致，统一走后端 /v1/parse 云端解析。
     */
    suspend fun resolveReaderContent(rawUrl: String, mid: Int, from: String = ""): String {
        val url = rawUrl.trim().replace("\\/", "/")
        if (url.isBlank()) return ""
        return runCatching {
            val obj = api.parsePlayUrl(url = url, from = from, mid = mid, parseApi = "")
            val content = obj.get("content")?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
            if (content.isNotBlank()) return@runCatching content
            val direct = obj.get("url")?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
            if (direct.isNotBlank()) return@runCatching direct
            val data = obj.get("data")
            when {
                data == null || data.isJsonNull -> ""
                data.isJsonPrimitive -> data.asString.trim()
                data.isJsonArray -> data.asJsonArray.joinToString("\n") {
                    when {
                        it.isJsonPrimitive -> it.asString.trim()
                        it.isJsonObject -> {
                            val o = it.asJsonObject
                            o.get("url")?.takeIf { x -> !x.isJsonNull }?.asString?.trim()
                                ?: o.get("content")?.takeIf { x -> !x.isJsonNull }?.asString?.trim()
                                ?: ""
                        }
                        else -> ""
                    }
                }.trim()
                data.isJsonObject -> {
                    val d = data.asJsonObject
                    d.get("content")?.takeIf { !it.isJsonNull }?.asString?.trim()
                        ?: d.get("url")?.takeIf { !it.isJsonNull }?.asString?.trim()
                        ?: d.get("text")?.takeIf { !it.isJsonNull }?.asString?.trim()
                        ?: ""
                }
                else -> ""
            }
        }.getOrDefault("").ifBlank { url }
    }
}
