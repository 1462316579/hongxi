package com.example.myandroidapp.data.session

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.myandroidapp.data.api.ApiClient
import com.google.gson.Gson

data class AppUser(
    val id: Int = 0,
    val name: String = "",
    val nickName: String = "",
    val avatar: String = "",
    val phone: String = "",
    val email: String = "",
    val level: Int = 0,
    val points: Int = 0,
    val groupName: String = "",
    val qq: String = "",
    val vipEndTime: Long = 0L,
) {
    val displayName: String get() = nickName.ifBlank { name.ifBlank { "用户" } }
    val isVip: Boolean get() = vipEndTime * 1000 > System.currentTimeMillis()
}

object SessionManager {
    private const val PREF = "app_session"
    private const val KEY_TOKEN = "token"
    private const val KEY_USER_JSON = "user_json"
    private const val KEY_USER_ID = "user_id"
    private const val KEY_USER_NAME = "user_name"
    private const val KEY_NICK_NAME = "nick_name"
    private const val KEY_AVATAR = "avatar"
    private val gson = Gson()

    var token: String? by mutableStateOf(null)
        private set
    var user: AppUser? by mutableStateOf(null)
        private set

    val isLoggedIn: Boolean get() = !token.isNullOrBlank() && user != null

    fun init(context: Context) {
        val sp = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        val t = sp.getString(KEY_TOKEN, null)
        val json = sp.getString(KEY_USER_JSON, null)
        if (!t.isNullOrBlank()) {
            token = t
            ApiClient.token = t
            val parsed = runCatching { gson.fromJson(json, AppUser::class.java) }.getOrNull()
            if (parsed != null && parsed.id > 0) {
                user = parsed
            } else {
                val id = sp.getInt(KEY_USER_ID, 0)
                val name = sp.getString(KEY_USER_NAME, "") ?: ""
                val nick = sp.getString(KEY_NICK_NAME, "") ?: ""
                val avatar = sp.getString(KEY_AVATAR, "") ?: ""
                if (id > 0) user = AppUser(id = id, name = name, nickName = nick, avatar = avatar)
            }
        }
    }

    fun saveLogin(context: Context, token: String, user: AppUser) {
        this.token = token
        this.user = user
        ApiClient.token = token
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .putString(KEY_TOKEN, token)
            .putString(KEY_USER_JSON, gson.toJson(user))
            .putInt(KEY_USER_ID, user.id)
            .putString(KEY_USER_NAME, user.name)
            .putString(KEY_NICK_NAME, user.nickName)
            .putString(KEY_AVATAR, user.avatar)
            .apply()
    }

    fun updateUser(context: Context, user: AppUser) {
        this.user = user
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .putString(KEY_USER_JSON, gson.toJson(user))
            .putInt(KEY_USER_ID, user.id)
            .putString(KEY_USER_NAME, user.name)
            .putString(KEY_NICK_NAME, user.nickName)
            .putString(KEY_AVATAR, user.avatar)
            .apply()
    }

    fun logout(context: Context) {
        token = null
        user = null
        ApiClient.token = null
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().clear().apply()
    }
}
