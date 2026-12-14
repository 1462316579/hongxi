package com.example.myandroidapp.data.model

import com.google.gson.annotations.SerializedName

data class ApiEnvelope<T>(
    val code: Int = 0,
    val msg: String = "",
    val data: T? = null,
    val list: List<T>? = null,
    val total: Int = 0,
    val pagecount: Int = 0,
    val limit: Int = 0,
    val page: Int = 0,
)

data class CategoryItem(
    @SerializedName("type_id") val typeId: Int = 0,
    @SerializedName("type_name") val typeName: String = "",
    @SerializedName("type_en") val typeEn: String = "",
    @SerializedName("type_pid") val typePid: Int = 0,
    @SerializedName("type_mid") val typeMid: Int = 0,
)

data class VideoItem(
    @SerializedName("vod_id") val vodId: Int = 0,
    @SerializedName("vod_name") val vodName: String = "",
    @SerializedName("vod_pic") val vodPic: String = "",
    @SerializedName("vod_remarks") val vodRemarks: String = "",
    @SerializedName("vod_score") val vodScore: String = "",
    @SerializedName("vod_year") val vodYear: String = "",
    @SerializedName("vod_area") val vodArea: String = "",
    @SerializedName("vod_lang") val vodLang: String = "",
    @SerializedName("type_id") val typeId: Int = 0,
)

data class PagedData<T>(
    val list: List<T> = emptyList(),
    val total: Int = 0,
    val pagecount: Int = 0,
    val limit: Int = 0,
    val page: Int = 0,
)

data class PlayEpisode(
    val name: String = "",
    val url: String = "",
)

data class PlaySource(
    @SerializedName("source") val source: String = "",
    @SerializedName("player") val player: String = "",
    val show: String = "",
    val type: String = "",
    @SerializedName("url") val parseUrl: String = "",
    val ps: Int = 0,
    val episodes: List<PlayEpisode> = emptyList(),
) {
    val displayName: String get() = show.ifBlank { source.ifBlank { player.ifBlank { "线路" } } }
    val code: String get() = source.ifBlank { player }

    // 对齐后端/maccms10-app：ps==1 或 type=json/sniff 且有解析地址时走解析
    val needsParse: Boolean
        get() = ps == 1 || ((type.equals("json", true) || type.equals("sniff", true)) && parseUrl.isNotBlank())
}

data class VideoDetail(
    @SerializedName("vod_id") val vodId: Int = 0,
    @SerializedName("vod_name") val vodName: String = "",
    @SerializedName("vod_pic") val vodPic: String = "",
    @SerializedName("vod_remarks") val vodRemarks: String = "",
    @SerializedName("vod_score") val vodScore: String = "",
    @SerializedName("vod_year") val vodYear: String = "",
    @SerializedName("vod_area") val vodArea: String = "",
    @SerializedName("vod_lang") val vodLang: String = "",
    @SerializedName("vod_actor") val vodActor: String = "",
    @SerializedName("vod_director") val vodDirector: String = "",
    @SerializedName("vod_content") val vodContent: String = "",
    @SerializedName("vod_blurb") val vodBlurb: String = "",
    @SerializedName("vod_hits") val vodHits: Int = 0,
    @SerializedName("vod_hits_day") val vodHitsDay: Int = 0,
    @SerializedName("vod_hits_week") val vodHitsWeek: Int = 0,
    @SerializedName("vod_hits_month") val vodHitsMonth: Int = 0,
    @SerializedName("type_name") val typeName: String = "",
    @SerializedName("vod_class") val vodClass: String = "",
    @SerializedName("play_list") val playList: List<PlaySource> = emptyList(),
)

data class ExtendOptions(
    @SerializedName("class") val classes: List<String> = emptyList(),
    val area: List<String> = emptyList(),
    val lang: List<String> = emptyList(),
    val year: List<String> = emptyList(),
)
