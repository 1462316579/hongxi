package com.example.myandroidapp.data.model

import com.google.gson.annotations.SerializedName

data class LoginResponse(
    val code: Int = 0,
    val msg: String = "",
    val data: LoginData? = null,
)

data class LoginData(
    val token: String = "",
    @SerializedName("user_id") val userId: Int = 0,
    @SerializedName("user_name") val userName: String = "",
    @SerializedName("nick_name") val nickName: String = "",
    @SerializedName("user_portrait") val avatar: String = "",
    @SerializedName("user_phone") val phone: String = "",
    @SerializedName("user_email") val email: String = "",
    @SerializedName("group_id") val groupId: Int = 0,
    @SerializedName("user_points") val points: Int = 0,
)

data class SimpleResponse(
    val code: Int = 0,
    val msg: String = "",
    val data: Any? = null,
)

data class FavoriteItem(
    @SerializedName("id") val id: Int = 0,
    @SerializedName("vod_id") val vodId: Int = 0,
    @SerializedName("name") val name: String = "",
    @SerializedName("pic") val pic: String = "",
    @SerializedName("mid") val mid: Int = 0,
    @SerializedName("time") val time: Long = 0,
)

data class HistoryItem(
    @SerializedName("id") val id: Int = 0,
    @SerializedName("vod_id") val vodId: Int = 0,
    @SerializedName("name") val name: String = "",
    @SerializedName("pic") val pic: String = "",
    @SerializedName("mid") val mid: Int = 0,
    @SerializedName("episode_index") val episodeIndex: Int = 0,
    @SerializedName("progress") val progress: Int = 0,
    @SerializedName("duration") val duration: Int = 0,
    @SerializedName("play_source") val playSource: String = "",
    @SerializedName("time") val time: Long = 0,
)
