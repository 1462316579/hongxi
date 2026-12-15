package com.example.myandroidapp.data.api

import com.example.myandroidapp.data.model.DramaListResponse
import com.example.myandroidapp.data.model.ExtendResponse
import com.example.myandroidapp.data.model.TypesResponse
import com.google.gson.JsonObject
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query

interface MaccmsApi {
    @GET("v1/types")
    suspend fun getTypes(
        @Query("type_mid") mid: Int = 13,
    ): TypesResponse

    @GET("v1/drama/list")
    suspend fun getDramaList(
        @Query("type_id") typeId: Int = 0,
        @Query("keyword") keyword: String = "",
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 20,
    ): DramaListResponse

    @GET("v1/drama/detail")
    suspend fun getDramaDetail(
        @Query("vod_id") vodId: Int,
    ): JsonObject

    @GET("v1/vod_extends")
    suspend fun getVodExtends(
        @Query("type_id") typeId: Int,
        @Query("mid") mid: Int = 13,
    ): JsonObject

    @GET("v1/vod_extend_list")
    suspend fun getVodExtendList(
        @Query("type_id") typeId: Int,
        @Query("mid") mid: Int = 13,
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 20,
        @Query("class") className: String = "",
        @Query("sort") sort: String = "",
        @Query("area") area: String = "",
        @Query("year") year: String = "",
        @Query("lang") lang: String = "",
    ): DramaListResponse

    @GET("v1/vod_extend_list")
    suspend fun getVodExtendListRaw(
        @Query("type_id") typeId: Int,
        @Query("mid") mid: Int = 1,
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 20,
        @Query("class") className: String = "",
        @Query("sort") sort: String = "",
        @Query("area") area: String = "",
        @Query("year") year: String = "",
        @Query("lang") lang: String = "",
    ): JsonObject

    @GET("v1/module_config")
    suspend fun getModuleConfig(): JsonObject

    @GET("v1/parse")
    suspend fun parsePlayUrl(
        @Query("url") url: String,
        @Query("from") from: String = "",
        @Query("mid") mid: Int = 13,
        @Query("parse_api") parseApi: String = "",
    ): JsonObject

    @GET("v1/watch/list")
    suspend fun getWatchRooms(
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 50,
        @Query("vod_id") vodId: Int? = null,
        @Query("keyword") keyword: String? = null,
    ): JsonObject

    @POST("v1/watch/create")
    suspend fun createWatchRoom(
        @Body body: Map<String, @JvmSuppressWildcards Any>,
    ): JsonObject

    @POST("v1/watch/join")
    suspend fun joinWatchRoom(
        @Body body: Map<String, @JvmSuppressWildcards Any>,
    ): JsonObject

    // ---- 用户 ----
    @POST("v1/user/login")
    suspend fun login(@Body body: Map<String, @JvmSuppressWildcards Any>): JsonObject

    @POST("v1/user/register")
    suspend fun register(@Body body: Map<String, @JvmSuppressWildcards Any>): JsonObject

    @GET("v1/user/info")
    suspend fun getUserInfo(): JsonObject

    @GET("v1/user/history")
    suspend fun getHistory(
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 50,
        @Query("mid") mid: Int? = null,
    ): JsonObject

    @GET("v1/user/favorites")
    suspend fun getFavorites(
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 50,
        @Query("mid") mid: Int? = null,
    ): JsonObject

    @POST("v1/user/favorite/add")
    suspend fun addFavorite(@Body body: Map<String, @JvmSuppressWildcards Any>): JsonObject

    @POST("v1/user/favorite/delete")
    suspend fun deleteFavorite(@Body body: Map<String, @JvmSuppressWildcards Any>): JsonObject

    @GET("v1/user/messages")
    suspend fun getMessages(
        @Query("type") type: String = "system",
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 50,
    ): JsonObject

    @GET("v1/task/list")
    suspend fun getTaskList(): JsonObject

    @POST("v1/task/sign")
    suspend fun signIn(@Body body: Map<String, @JvmSuppressWildcards Any> = emptyMap()): JsonObject

    @POST("v1/task/claim")
    suspend fun claimTask(@Body body: Map<String, @JvmSuppressWildcards Any>): JsonObject

    @POST("v1/task/claim_milestone")
    suspend fun claimMilestone(@Body body: Map<String, @JvmSuppressWildcards Any>): JsonObject

    @POST("v1/advert/reward_callback")
    suspend fun reportAdWatchReward(@Body body: Map<String, @JvmSuppressWildcards Any>): JsonObject

    @GET("v1/user/member")
    suspend fun getMemberInfo(): JsonObject

    @POST("v1/user/card_redeem")
    suspend fun redeemCard(@Body body: Map<String, @JvmSuppressWildcards Any>): JsonObject

    @POST("v1/mall/buy")
    suspend fun buyMallGoods(@Body body: Map<String, @JvmSuppressWildcards Any>): JsonObject

    @GET("v1/payment/config")
    suspend fun getPaymentConfig(): JsonObject

    @POST("v1/payment/gopay")
    suspend fun goPay(@Body body: Map<String, @JvmSuppressWildcards Any>): JsonObject

    @GET("v1/payment/order_status")
    suspend fun queryPaymentOrder(@Query("order_code") orderCode: String): JsonObject

    @GET("v1/banners")
    suspend fun getBanners(@Query("limit") limit: Int = 8): JsonObject

    @GET("v1/hotvedios")
    suspend fun getHot(@Query("limit") limit: Int = 20): JsonObject

    @GET("v1/classify")
    suspend fun getClassify(
        @Query("type_id") typeId: Int = 0,
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 18,
    ): JsonObject

    @GET("v1/search")
    suspend fun search(
        @Query("keyword") keyword: String,
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 18,
    ): JsonObject

    @GET("v1/videos/{id}")
    suspend fun getVideoDetail(@retrofit2.http.Path("id") id: Int): JsonObject

    @GET("v1/notice/list")
    suspend fun getNotices(@Query("page") page: Int = 1, @Query("limit") limit: Int = 20): JsonObject

    @GET("v1/rank")
    suspend fun getRank(@Query("type") type: String = "day"): JsonObject

    @GET("v1/user/likes")
    suspend fun getLikes(@Query("page") page: Int = 1, @Query("limit") limit: Int = 50, @Query("mid") mid: Int? = null): JsonObject

    @GET("v1/user/devices")
    suspend fun getDevices(): JsonObject

    @POST("v1/user/change_password")
    suspend fun changePassword(@Body body: Map<String, @JvmSuppressWildcards Any>): JsonObject

    @POST("v1/user/reset_password")
    suspend fun resetPassword(@Body body: Map<String, @JvmSuppressWildcards Any>): JsonObject

    @POST("v1/user/devices/delete")
    suspend fun deleteDevice(@Body body: Map<String, @JvmSuppressWildcards Any>): JsonObject

    @GET("v1/schedule")
    suspend fun getSchedule(@Query("week_offset") weekOffset: Int = 0): JsonObject

    @GET("v1/live/list")
    suspend fun getLiveList(@Query("page") page: Int = 1, @Query("limit") limit: Int = 30): JsonObject

    @POST("v1/user/favorite/add")
    suspend fun addFavoriteSimple(@Body body: Map<String, @JvmSuppressWildcards Any>): JsonObject

    @POST("v1/user/history/add")
    suspend fun addHistory(@Body body: Map<String, @JvmSuppressWildcards Any>): JsonObject

    @POST("v1/user/like")
    suspend fun likeVod(@Body body: Map<String, @JvmSuppressWildcards Any>): JsonObject

    @GET("v1/comment/list")
    suspend fun getComments(@Query("vod_id") vodId: Int, @Query("mid") mid: Int = 13, @Query("page") page: Int = 1, @Query("limit") limit: Int = 30): JsonObject

    @POST("v1/comment/add")
    suspend fun addComment(@Body body: Map<String, @JvmSuppressWildcards Any>): JsonObject

    @POST("v1/comment/delete")
    suspend fun deleteComment(@Body body: Map<String, @JvmSuppressWildcards Any>): JsonObject

    @POST("v1/comment/like")
    suspend fun likeComment(@Body body: Map<String, @JvmSuppressWildcards Any>): JsonObject

    @GET("v1/config")
    suspend fun getAppConfig(): JsonObject

    @GET("v1/version")
    suspend fun getAppVersion(): JsonObject

    @POST("v1/user/profile")
    suspend fun updateProfile(@Body body: Map<String, @JvmSuppressWildcards Any>): JsonObject

    @GET("v1/custom_menus")
    suspend fun getCustomMenus(): com.google.gson.JsonElement

    @GET("v1/tv/ticket/detail")
    suspend fun queryTvTicket(@Query("ticket") ticket: String): JsonObject

    @POST("v1/tv/ticket/confirm")
    suspend fun confirmTvTicket(@Body body: Map<String, @JvmSuppressWildcards Any>): JsonObject

    // ---- 小说 / 漫画 ----
    @GET("v1/novel/list")
    suspend fun getNovelList(
        @Query("type_id") typeId: Int = 0,
        @Query("keyword") keyword: String = "",
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 20,
    ): JsonObject

    @GET("v1/novel/detail")
    suspend fun getNovelDetail(@Query("art_id") artId: Int): JsonObject

    @GET("v1/novel/chapters")
    suspend fun getNovelChapters(@Query("art_id") artId: Int): JsonObject

    @GET("v1/comic/list")
    suspend fun getComicList(
        @Query("type_id") typeId: Int = 0,
        @Query("keyword") keyword: String = "",
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 20,
    ): JsonObject

    @GET("v1/comic/detail")
    suspend fun getComicDetail(@Query("manga_id") mangaId: Int): JsonObject

    @GET("v1/comic/chapters")
    suspend fun getComicChapters(@Query("manga_id") mangaId: Int): JsonObject

    // ---- 剧评/评分 ----
    @GET("v1/score/list")
    suspend fun getReviews(
        @Query("vod_id") vodId: Int,
        @Query("mid") mid: Int = 1,
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 20,
    ): JsonObject

    @GET("v1/score/average")
    suspend fun getScoreAverage(@Query("vod_id") vodId: Int, @Query("mid") mid: Int = 1): JsonObject

    @GET("v1/score/details")
    suspend fun getScoreDetails(@Query("vod_id") vodId: Int, @Query("mid") mid: Int = 1): JsonObject

    @POST("v1/score/add")
    suspend fun addReview(@Body body: Map<String, @JvmSuppressWildcards Any>): JsonObject

    @POST("v1/score/like")
    suspend fun likeReview(@Body body: Map<String, @JvmSuppressWildcards Any>): JsonObject

    @POST("v1/score/report")
    suspend fun reportReview(@Body body: Map<String, @JvmSuppressWildcards Any>): JsonObject
}
