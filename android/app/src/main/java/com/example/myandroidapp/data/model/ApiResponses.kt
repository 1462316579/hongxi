package com.example.myandroidapp.data.model

data class TypesResponse(
    val code: Int = 0,
    val msg: String = "",
    val data: List<CategoryItem>? = null,
    val list: List<CategoryItem>? = null,
)

data class DramaListResponse(
    val code: Int = 0,
    val msg: String = "",
    val list: List<VideoItem> = emptyList(),
    val total: Int = 0,
    val pagecount: Int = 0,
    val limit: Int = 0,
    val page: Int = 0,
)

data class DramaDetailResponse(
    val code: Int = 0,
    val msg: String = "",
    val data: VideoDetail? = null,
)

data class ExtendResponse(
    val code: Int = 0,
    val msg: String = "",
    val data: ExtendOptions? = null,
)
