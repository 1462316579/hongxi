package com.example.myandroidapp.data.repository

import com.example.myandroidapp.data.api.ApiClient
import com.example.myandroidapp.data.model.FavoriteItem
import com.example.myandroidapp.data.model.HistoryItem
import com.example.myandroidapp.data.session.AppUser
import com.google.gson.Gson
import com.google.gson.JsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.RequestBody.Companion.toRequestBody

class UserRepository {
    private val api get() = ApiClient.api
    private val gson = Gson()

    private fun JsonObject.str(key: String): String = get(key)?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
    private fun JsonObject.int(key: String): Int = get(key)?.takeIf { !it.isJsonNull }?.let { runCatching { it.asInt }.getOrNull() ?: runCatching { it.asString.toInt() }.getOrNull() } ?: 0
    private fun JsonObject.obj(key: String): JsonObject = get(key)?.takeIf { it.isJsonObject }?.asJsonObject ?: JsonObject()
    private fun JsonObject.arr(key: String) = get(key)?.takeIf { it.isJsonArray }?.asJsonArray ?: com.google.gson.JsonArray()

    private fun isOk(obj: JsonObject): Boolean {
        val code = obj.int("code")
        val msg = obj.str("msg").lowercase()
        return code == 1 || code == 200 || (code == 0 && (msg == "success" || msg == "ok"))
    }

    private fun msg(obj: JsonObject, fallback: String): String = obj.str("msg").ifBlank { fallback }

    private fun dataObj(obj: JsonObject): JsonObject {
        val d = obj.get("data")
        return if (d != null && d.isJsonObject) d.asJsonObject else obj
    }

    suspend fun login(account: String, password: String): Pair<String, AppUser> {
        val res = api.login(mapOf("user_name" to account, "user_pwd" to password))
        if (!isOk(res)) error(msg(res, "登录失败"))
        val d = dataObj(res)
        val token = d.str("token").ifBlank { res.str("token") }
        val user = AppUser(
            id = d.int("user_id"),
            name = d.str("user_name").ifBlank { account },
            nickName = d.str("nick_name"),
            avatar = d.str("user_portrait"),
            phone = d.str("user_phone"),
            email = d.str("user_email"),
            level = d.int("group_id"),
            points = d.int("user_points"),
            groupName = d.str("group_name").ifBlank { d.str("user_group_name") },
            qq = d.str("user_qq"),
            vipEndTime = d.get("user_end_time")?.takeIf { !it.isJsonNull }?.asLong ?: d.int("user_end_time").toLong(),
        )
        if (token.isBlank()) error("登录成功但未返回token")
        return token to user
    }

    suspend fun register(account: String, password: String): Pair<String, AppUser> {
        val res = api.register(mapOf("user_name" to account, "user_pwd" to password, "user_pwd2" to password))
        if (!isOk(res)) error(msg(res, "注册失败"))
        // 注册后尝试登录
        return login(account, password)
    }

    suspend fun fetchProfile(): AppUser {
        val res = api.getUserInfo()
        if (!isOk(res)) error(msg(res, "获取用户信息失败"))
        val d = dataObj(res)
        return AppUser(
            id = d.int("user_id"),
            name = d.str("user_name"),
            nickName = d.str("nick_name"),
            avatar = d.str("user_portrait"),
            phone = d.str("user_phone"),
            email = d.str("user_email"),
            level = d.int("group_id"),
            points = d.int("user_points"),
            groupName = d.str("group_name").ifBlank { d.str("user_group_name") },
            qq = d.str("user_qq"),
            vipEndTime = d.get("user_end_time")?.takeIf { !it.isJsonNull }?.asLong ?: d.int("user_end_time").toLong(),
        )
    }

    suspend fun fetchHistory(mid: Int? = null): List<HistoryItem> {
        val res = api.getHistory(page = 1, limit = 50, mid = mid)
        if (!isOk(res)) return emptyList()
        val list = when {
            res.has("list") && res.get("list").isJsonArray -> res.getAsJsonArray("list")
            dataObj(res).has("list") && dataObj(res).get("list").isJsonArray -> dataObj(res).getAsJsonArray("list")
            else -> com.google.gson.JsonArray()
        }
        return list.mapNotNull { runCatching { gson.fromJson(it, HistoryItem::class.java) }.getOrNull() }
    }

    suspend fun fetchFavorites(mid: Int? = null): List<FavoriteItem> {
        val res = api.getFavorites(page = 1, limit = 50, mid = mid)
        if (!isOk(res)) return emptyList()
        val list = when {
            res.has("list") && res.get("list").isJsonArray -> res.getAsJsonArray("list")
            dataObj(res).has("list") && dataObj(res).get("list").isJsonArray -> dataObj(res).getAsJsonArray("list")
            else -> com.google.gson.JsonArray()
        }
        return list.mapNotNull { runCatching { gson.fromJson(it, FavoriteItem::class.java) }.getOrNull() }
    }

    suspend fun fetchMessages(type: String = "system"): List<JsonObject> {
        val res = api.getMessages(type = type)
        if (!isOk(res)) return emptyList()
        val list = when {
            res.has("list") && res.get("list").isJsonArray -> res.getAsJsonArray("list")
            dataObj(res).has("list") && dataObj(res).get("list").isJsonArray -> dataObj(res).getAsJsonArray("list")
            else -> com.google.gson.JsonArray()
        }
        return list.mapNotNull { if (it.isJsonObject) it.asJsonObject else null }
    }

    suspend fun fetchTasks(): JsonObject = api.getTaskList()

    suspend fun signIn(): JsonObject = api.signIn()

    suspend fun claimTask(taskId: Int): JsonObject = api.claimTask(mapOf("task_id" to taskId))

    suspend fun claimMilestone(milestoneId: Int): JsonObject {
        val res = api.claimMilestone(mapOf("milestone_id" to milestoneId))
        if (!isOk(res)) error(msg(res, "领取失败"))
        return if (res.has("data") && res.get("data").isJsonObject) res.getAsJsonObject("data") else res
    }

    suspend fun reportAdWatchReward(transId: String): JsonObject {
        val uid = com.example.myandroidapp.data.session.SessionManager.user?.id ?: 0
        val res = api.reportAdWatchReward(mapOf("trans_id" to transId, "user_id" to uid))
        if (!isOk(res)) error(msg(res, "领取失败"))
        return if (res.has("data") && res.get("data").isJsonObject) res.getAsJsonObject("data") else res
    }

    suspend fun fetchMemberInfo(): JsonObject = api.getMemberInfo()

    suspend fun redeemCard(code: String): JsonObject {
        val res = api.redeemCard(mapOf("code" to code))
        if (!isOk(res)) error(msg(res, "兑换失败"))
        return res
    }

    suspend fun buyMallGoods(goodsId: Int, payType: String = "points"): JsonObject {
        val res = api.buyMallGoods(mapOf("goods_id" to goodsId, "pay_type" to payType))
        if (!isOk(res)) error(msg(res, "购买失败"))
        return if (res.has("data") && res.get("data").isJsonObject) res.getAsJsonObject("data") else res
    }

    suspend fun fetchPaymentConfig(): JsonObject = api.getPaymentConfig()

    suspend fun goPay(orderCode: String, payType: String = "", payment: String = ""): JsonObject {
        val body = mutableMapOf<String, Any>("order_code" to orderCode)
        if (payType.isNotBlank()) body["pay_type"] = payType
        if (payment.isNotBlank()) body["payment"] = payment
        val res = api.goPay(body)
        if (!isOk(res)) error(msg(res, "获取支付信息失败"))
        return if (res.has("data") && res.get("data").isJsonObject) res.getAsJsonObject("data") else res
    }

    suspend fun queryPaymentOrder(orderCode: String): JsonObject {
        val res = api.queryPaymentOrder(orderCode)
        return if (res.has("data") && res.get("data").isJsonObject) res.getAsJsonObject("data") else res
    }

    suspend fun updateProfile(nickname: String, qq: String, email: String, phone: String, avatar: String = ""): AppUser {
        val body = mutableMapOf<String, Any>("nickname" to nickname, "qq" to qq, "email" to email, "phone" to phone)
        if (avatar.isNotBlank()) {
            body["avatar"] = avatar
            body["user_portrait"] = avatar
        }
        val res = api.updateProfile(body)
        if (!isOk(res)) error(msg(res, "保存失败"))
        val d = dataObj(res)
        return AppUser(
            id = d.int("user_id"),
            name = d.str("user_name"),
            nickName = d.str("nick_name").ifBlank { nickname },
            avatar = d.str("user_portrait").ifBlank { avatar },
            phone = d.str("user_phone").ifBlank { phone },
            email = d.str("user_email").ifBlank { email },
            level = d.int("group_id"),
            points = d.int("user_points"),
        )
    }

    suspend fun fetchCustomMenus(): List<Pair<String, String>> {
        val res = api.getCustomMenus()
        val arr = when {
            res.isJsonArray -> res.asJsonArray
            res.isJsonObject -> {
                val obj = res.asJsonObject
                when {
                    obj.has("data") && obj.get("data").isJsonArray -> obj.getAsJsonArray("data")
                    obj.has("list") && obj.get("list").isJsonArray -> obj.getAsJsonArray("list")
                    else -> com.google.gson.JsonArray()
                }
            }
            else -> com.google.gson.JsonArray()
        }
        return arr.mapNotNull {
            if (!it.isJsonObject) return@mapNotNull null
            val o = it.asJsonObject
            val name = o.str("name")
            val url = o.str("url")
            if (name.isBlank()) null else name to url
        }
    }

    suspend fun queryTvTicket(ticket: String): JsonObject {
        val res = api.queryTvTicket(ticket)
        if (!isOk(res)) error(msg(res, "票据无效"))
        return dataObj(res)
    }

    suspend fun confirmTvTicket(ticket: String) {
        val res = api.confirmTvTicket(mapOf("ticket" to ticket))
        if (!isOk(res)) error(msg(res, "确认失败"))
    }

    suspend fun uploadAvatar(context: android.content.Context, uri: android.net.Uri): String {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: error("无法读取图片")
        val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
        val fileName = "avatar_${System.currentTimeMillis()}.jpg"
        val mediaType = mime.toMediaTypeOrNull() ?: "image/jpeg".toMediaType()
        val body = okhttp3.MultipartBody.Builder().setType(okhttp3.MultipartBody.FORM)
            .addFormDataPart("file", fileName, bytes.toRequestBody(mediaType))
            .addFormDataPart("avatar", fileName, bytes.toRequestBody(mediaType))
            .build()

        val endpoints = listOf("v1/user/avatar", "v1/upload/avatar", "v1/upload")
        var lastErr: Throwable? = null
        for (ep in endpoints) {
            val req = okhttp3.Request.Builder()
                .url(ApiClient.baseUrl.trimEnd('/') + "/" + ep.trimStart('/'))
                .post(body)
                .build()
            val result = runCatching {
                ApiClient.httpClient.newCall(req).execute().use { resp ->
                    val text = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) error("HTTP ${resp.code}")
                    val obj = gson.fromJson(text, JsonObject::class.java)
                    val d = dataObj(obj)
                    val url = d.str("url").ifBlank { d.str("avatar").ifBlank { d.str("user_portrait").ifBlank { obj.str("url") } } }
                    if (url.isBlank()) error(msg(obj, "上传失败"))
                    url
                }
            }
            if (result.isSuccess) return result.getOrThrow()
            lastErr = result.exceptionOrNull()
        }
        throw (lastErr ?: IllegalStateException("上传失败"))
    }
}
