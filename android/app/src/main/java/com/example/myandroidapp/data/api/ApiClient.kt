package com.example.myandroidapp.data.api

import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object ApiClient {
    // 与 maccms10-app 默认接口保持一致，可按需修改
    var baseUrl: String = "http://2026.homes/api/"
        set(value) {
            val normalized = value.trim().trimEnd('/') + "/"
            if (normalized == field) return
            field = normalized
            _api = buildApi(normalized)
        }

    @Volatile
    var token: String? = null

    fun resolveUrl(raw: String?): String {
        val value = raw?.trim()?.replace("\\/", "/").orEmpty()
        if (value.isEmpty()) return ""
        if (value.startsWith("http://") || value.startsWith("https://") ||
            value.startsWith("data:") || value.startsWith("file:")
        ) return value
        val base = java.net.URI(baseUrl)
        val origin = "${base.scheme}://${base.host}${if (base.port != -1) ":${base.port}" else ""}"
        val path = if (value.startsWith("/")) value else "/$value"
        return origin + path
    }

    val httpClient: OkHttpClient by lazy {
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val reqBuilder = chain.request().newBuilder()
                val t = token
                if (!t.isNullOrBlank()) {
                    reqBuilder.addHeader("Authorization", "Bearer $t")
                    reqBuilder.addHeader("X-User-Token", t)
                }
                chain.proceed(reqBuilder.build())
            }
            .addInterceptor(logging)
            .build()
    }

    @Volatile
    private var _api: MaccmsApi = buildApi(baseUrl)

    val api: MaccmsApi get() = _api

    private fun buildApi(url: String): MaccmsApi {
        return Retrofit.Builder()
            .baseUrl(url)
            .client(httpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(MaccmsApi::class.java)
    }
}
