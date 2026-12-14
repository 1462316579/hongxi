package com.example.myandroidapp.ads

import android.app.Activity
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.example.myandroidapp.data.api.ApiClient
import com.google.gson.JsonObject
import com.yufeng.listener.AdError
import com.yufeng.listener.YFSplashAdListener
import kotlinx.coroutines.delay

@Composable
fun SplashAdScreen(onFinished: () -> Unit) {
    val context = LocalContext.current
    val activity = context as? Activity
    val finished = remember { mutableStateOf(false) }
    var startupImage by remember { mutableStateOf("") }
    var sdkSplashReady by remember { mutableStateOf(false) }

    fun finishOnce() {
        if (!finished.value) {
            finished.value = true
            onFinished()
        }
    }

    // 尝试从后端获取启动图/广告配置（APP管理-自定义广告/启动图）
    LaunchedEffect(Unit) {
        runCatching {
            val cfg = ApiClient.api.getAppConfig()
            startupImage = pickStartupImage(cfg)
        }
        // 若后端返回了广告位配置，尝试刷新 AdIds（简化：仅识别 YF splash/app_id）
        runCatching {
            val req = okhttp3.Request.Builder().url(ApiClient.baseUrl.trimEnd('/') + "/v1/advert/config").get().build()
            ApiClient.httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                val res = com.google.gson.JsonParser.parseString(body)
                val arr = when {
                    res.isJsonArray -> res.asJsonArray
                    res.isJsonObject -> {
                        val o = res.asJsonObject
                        when {
                            o.has("data") && o.get("data").isJsonArray -> o.getAsJsonArray("data")
                            o.has("list") && o.get("list").isJsonArray -> o.getAsJsonArray("list")
                            else -> null
                        }
                    }
                    else -> null
                }
                arr?.forEach { el ->
                    if (!el.isJsonObject) return@forEach
                    val o = el.asJsonObject
                    val sdkId = o.get("sdk_id")?.asString ?: o.get("sdk_id")?.toString()?.trim('"') ?: ""
                    val enabled = o.get("enabled")?.let { if (it.isJsonPrimitive && it.asJsonPrimitive.isBoolean) it.asBoolean else it.asString == "1" } ?: false
                    val appId = o.get("app_id")?.asString?.trim().orEmpty()
                    val splashId = o.get("splash_id")?.asString?.trim().orEmpty()
                    if (enabled && sdkId == "4" && appId.isNotBlank()) {
                        AdIdsRuntime.appId = appId
                        if (splashId.isNotBlank() && splashId != "1") AdIdsRuntime.splashId = splashId
                    }
                }
            }
        }

        sdkSplashReady = activity != null && AdIdsRuntime.readySplash()
        if (!sdkSplashReady) {
            if (startupImage.isNotBlank()) {
                // 仅后端配置了启动图时展示
                delay(1800)
            }
            // 无后端启动图且无SDK开屏广告时，直接进入应用（不显示本地启动图）
            finishOnce()
        }
    }

    // 仅在有后端启动图或SDK开屏时显示启动层
    if (sdkSplashReady || startupImage.isNotBlank()) {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
            if (startupImage.isNotBlank() && !sdkSplashReady) {
                AsyncImage(model = ApiClient.resolveUrl(startupImage), contentDescription = "启动图", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }

            if (activity != null && sdkSplashReady) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        FrameLayout(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            AdManager.loadSplash(activity, this, AdIdsRuntime.splashId, object : YFSplashAdListener {
                                override fun onLoaded() {}
                                override fun onExposure() {}
                                override fun onError(p0: AdError?) { finishOnce() }
                                override fun onClose() { finishOnce() }
                                override fun onClick() {}
                            })
                        }
                    }
                )
            }
        }
    }
}

private fun pickStartupImage(cfg: JsonObject): String {
    val data = if (cfg.has("data") && cfg.get("data").isJsonObject) cfg.getAsJsonObject("data") else cfg
    val keys = listOf("startup_image", "splash_image", "launch_image", "app_splash", "splash", "startup_ad", "start_image")
    for (k in keys) {
        val v = data.get(k)?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
        if (v.isNotBlank()) return v
    }
    // nested custom_ad / ads
    val custom = data.get("custom_ad")?.takeIf { it.isJsonObject }?.asJsonObject
    if (custom != null) {
        for (k in keys) {
            val v = custom.get(k)?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
            if (v.isNotBlank()) return v
        }
    }
    return ""
}

object AdIdsRuntime {
    var appId: String = AdIds.APP_ID
    var splashId: String = AdIds.SPLASH
    fun readySplash(): Boolean = appId.isNotBlank() && appId != "YOUR_APP_ID" && splashId.isNotBlank() && !splashId.startsWith("YOUR_")
}
