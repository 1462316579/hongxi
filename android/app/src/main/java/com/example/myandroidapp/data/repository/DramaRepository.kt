package com.example.myandroidapp.data.repository

import com.example.myandroidapp.data.api.ApiClient
import com.example.myandroidapp.data.model.CategoryItem
import com.example.myandroidapp.data.model.ExtendOptions
import com.example.myandroidapp.data.model.VideoDetail
import com.example.myandroidapp.data.model.VideoItem
import com.google.gson.Gson
import com.google.gson.JsonObject

class DramaRepository {
    private val api get() = ApiClient.api
    private val gson = Gson()

    private fun isOk(code: Int, msg: String): Boolean {
        val lower = msg.lowercase().trim()
        return code == 1 || code == 200 || (code == 0 && (lower == "success" || lower == "ok"))
    }

    suspend fun fetchCategories(mid: Int = 13): List<CategoryItem> {
        val res = api.getTypes(mid = mid)
        if (!isOk(res.code, res.msg)) error(res.msg.ifBlank { "加载分类失败(${res.code})" })
        return res.data.orEmpty().filter { it.typeId > 0 }
    }

    suspend fun fetchDramaList(
        typeId: Int,
        keyword: String,
        page: Int,
        limit: Int = 20,
    ): Pair<List<VideoItem>, Int> {
        val res = api.getDramaList(typeId = typeId, keyword = keyword, page = page, limit = limit)
        if (!isOk(res.code, res.msg)) error(res.msg.ifBlank { "加载列表失败(${res.code})" })
        return res.list.filter { it.vodId > 0 } to res.pagecount
    }

    suspend fun fetchDramaDetail(vodId: Int): VideoDetail {
        val obj: JsonObject = api.getDramaDetail(vodId)
        val code = obj.get("code")?.takeIf { !it.isJsonNull }?.asInt ?: 0
        val msg = obj.get("msg")?.takeIf { !it.isJsonNull }?.asString.orEmpty()
        if (!isOk(code, msg)) error(msg.ifBlank { "加载详情失败(${code})" })

        val detailObj = when {
            obj.has("data") && obj.get("data").isJsonObject -> obj.getAsJsonObject("data")
            obj.has("vod_id") -> obj
            else -> null
        } ?: error("短剧不存在")

        return gson.fromJson(detailObj, VideoDetail::class.java) ?: error("短剧不存在")
    }

    suspend fun fetchVideoDetail(vodId: Int): VideoDetail {
        val obj: JsonObject = api.getVideoDetail(vodId)
        val code = obj.get("code")?.takeIf { !it.isJsonNull }?.asInt ?: 0
        val msg = obj.get("msg")?.takeIf { !it.isJsonNull }?.asString.orEmpty()
        if (!isOk(code, msg)) error(msg.ifBlank { "加载详情失败(${code})" })
        val detailObj = when {
            obj.has("data") && obj.get("data").isJsonObject -> obj.getAsJsonObject("data")
            obj.has("vod_id") -> obj
            else -> null
        } ?: error("视频不存在")
        return gson.fromJson(detailObj, VideoDetail::class.java) ?: error("视频不存在")
    }

    suspend fun fetchExtendOptions(typeId: Int, mid: Int = 13): ExtendOptions {
        return runCatching {
            val obj = api.getVodExtends(typeId = typeId, mid = mid)
            val dataObj = when {
                obj.has("data") && obj.get("data").isJsonObject -> obj.getAsJsonObject("data")
                else -> obj
            }

            fun pickList(key: String): List<String> {
                val el = dataObj.get(key) ?: return emptyList()
                return when {
                    el.isJsonArray -> el.asJsonArray.mapNotNull {
                        if (it.isJsonNull) null else it.asString.trim().ifBlank { null }
                    }
                    el.isJsonPrimitive -> el.asString.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                    else -> emptyList()
                }
            }

            ExtendOptions(
                classes = pickList("class"),
                area = pickList("area"),
                lang = pickList("lang"),
                year = pickList("year"),
            )
        }.getOrDefault(ExtendOptions())
    }

    suspend fun fetchDramaExtendList(
        typeId: Int,
        page: Int,
        limit: Int = 20,
        className: String = "",
        sort: String = "new",
        mid: Int = 13,
    ): Pair<List<VideoItem>, Int> {
        val res = api.getVodExtendList(
            typeId = typeId,
            mid = mid,
            page = page,
            limit = limit,
            className = className,
            sort = sort,
        )
        if (!isOk(res.code, res.msg)) error(res.msg.ifBlank { "加载列表失败(${res.code})" })
        return res.list.filter { it.vodId > 0 } to res.pagecount
    }

    /**
     * 按后端配置解析播放地址（仅对接后端接口）：
     * - needsParse=false（直连）：直接返回原始播放地址
     * - needsParse=true（解析）：调用后端 /v1/parse 云端解析后返回播放地址
     */
    suspend fun resolvePlayUrl(
        rawUrl: String,
        from: String = "",
        mid: Int = 13,
        needsParse: Boolean = false,
        parseApi: String = "",
    ): String {
        val url = rawUrl.trim().replace("\\/", "/")
        if (url.isBlank()) return ""

        // 后端配置为直连：直接播放
        if (!needsParse) {
            return when {
                isHttpUrl(url) -> url
                else -> {
                    val resolved = com.example.myandroidapp.data.api.ApiClient.resolveUrl(url)
                    if (isHttpUrl(resolved)) resolved else ""
                }
            }
        }

        // 后端配置为解析：走后端云端解析接口
        return runCatching {
            val obj = api.parsePlayUrl(url = url, from = from, mid = mid, parseApi = parseApi)
            extractPlayableUrl(obj)
        }.getOrDefault("")
    }

    private fun extractPlayableUrl(obj: JsonObject): String {
        // 兼容 {url:...} / {data:{url:...}} / {data:"..."} / 顶层字符串字段
        val direct = obj.get("url")?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
        if (isHttpUrl(direct)) return direct

        val dataEl = obj.get("data")
        when {
            dataEl == null || dataEl.isJsonNull -> {}
            dataEl.isJsonPrimitive && dataEl.asJsonPrimitive.isString -> {
                val v = dataEl.asString.trim()
                if (isHttpUrl(v)) return v
            }
            dataEl.isJsonObject -> {
                val d = dataEl.asJsonObject
                val u = d.get("url")?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
                if (isHttpUrl(u)) return u
                // 有些解析返回 play_url
                val p = d.get("play_url")?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
                if (isHttpUrl(p)) return p
            }
            else -> {}
        }

        val playUrl = obj.get("play_url")?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
        if (isHttpUrl(playUrl)) return playUrl
        return ""
    }

    private fun isHttpUrl(url: String): Boolean =
        url.startsWith("http://") || url.startsWith("https://")
}
