package com.example.myandroidapp.ads

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.myandroidapp.data.api.ApiClient
import com.google.gson.JsonArray
import com.google.gson.JsonObject

data class CustomAdvert(
    val id: Int = 0,
    val name: String = "",
    val position: Int = 0,
    val content: String = "",
    val reqType: Int = 0,
    val reqContent: String = "",
    val sort: Int = 0,
    val uiMode: Int = 0,
)

object CustomAdStore {
    var adverts by mutableStateOf<List<CustomAdvert>>(emptyList())
        private set
    private var loaded = false

    suspend fun ensureLoaded() {
        if (loaded) return
        loaded = true
        runCatching {
            val req = okhttp3.Request.Builder()
                .url(ApiClient.baseUrl.trimEnd('/') + "/v1/advert/config?platform=mobile")
                .get().build()
            ApiClient.httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                val root = com.google.gson.JsonParser.parseString(body)
                val data = when {
                    root.isJsonObject && root.asJsonObject.has("data") && root.asJsonObject.get("data").isJsonObject -> root.asJsonObject.getAsJsonObject("data")
                    root.isJsonObject -> root.asJsonObject
                    else -> JsonObject()
                }
                val adv = data.get("adverts")
                val list = when {
                    adv != null && adv.isJsonArray -> adv.asJsonArray
                    else -> JsonArray()
                }
                adverts = list.mapNotNull { el ->
                    if (!el.isJsonObject) return@mapNotNull null
                    val o = el.asJsonObject
                    CustomAdvert(
                        id = o.get("id")?.asString?.toIntOrNull() ?: 0,
                        name = o.get("name")?.asString.orEmpty(),
                        position = o.get("position")?.asString?.toIntOrNull() ?: 0,
                        content = o.get("content")?.asString.orEmpty(),
                        reqType = o.get("req_type")?.asString?.toIntOrNull() ?: 0,
                        reqContent = o.get("req_content")?.asString.orEmpty(),
                        sort = o.get("sort")?.asString?.toIntOrNull() ?: 0,
                        uiMode = o.get("ui_mode")?.asString?.toIntOrNull() ?: 0,
                    )
                }.sortedBy { it.sort }
            }
        }
    }

    fun forPosition(position: Int, dark: Boolean = false): List<CustomAdvert> {
        val mode = if (dark) 2 else 1
        return adverts.filter { it.position == position && (it.uiMode == 0 || it.uiMode == mode) && it.content.trim().isNotEmpty() }
    }
}

@Composable
fun CustomAdWidget(
    position: Int,
    height: Int = 90,
    marginStart: Int = 12,
    marginEnd: Int = 12,
    marginTop: Int = 6,
    marginBottom: Int = 6,
    radius: Int = 10,
) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { CustomAdStore.ensureLoaded() }
    val ads = CustomAdStore.forPosition(position)
    if (ads.isEmpty()) return
    val ad = ads.first() // simple: show first; carousel could be added
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = marginStart.dp, end = marginEnd.dp, top = marginTop.dp, bottom = marginBottom.dp)
            .height(height.dp)
            .clip(RoundedCornerShape(radius.dp))
            .clickable {
                val link = ad.reqContent.trim()
                if (link.isNotEmpty()) {
                    runCatching {
                        val uri = Uri.parse(link)
                        context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                }
            }
    ) {
        AsyncImage(
            model = ApiClient.resolveUrl(ad.content),
            contentDescription = ad.name,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
    }
}

@Composable
fun CustomAdIconRow(position: Int = 1) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { CustomAdStore.ensureLoaded() }
    val ads = CustomAdStore.forPosition(position)
    if (ads.isEmpty()) return
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        ads.forEach { ad ->
            AsyncImage(
                model = ApiClient.resolveUrl(ad.content),
                contentDescription = ad.name,
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable {
                        val link = ad.reqContent.trim()
                        if (link.isNotEmpty()) {
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                        }
                    },
                contentScale = ContentScale.Crop
            )
        }
    }
}
