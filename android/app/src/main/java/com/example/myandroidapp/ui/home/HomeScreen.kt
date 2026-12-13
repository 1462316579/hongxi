package com.example.myandroidapp.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.myandroidapp.data.api.ApiClient
import com.example.myandroidapp.data.model.VideoItem
import com.example.myandroidapp.ads.BannerAdView
import com.example.myandroidapp.ui.icon.AppIcon
import com.google.gson.Gson
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(onOpenVideo: (Int) -> Unit, onOpenSearch: () -> Unit, onOpenRanking: () -> Unit = {}, onOpenLive: () -> Unit = {}, onOpenSchedule: () -> Unit = {}) {
    val api = remember { ApiClient.api }
    val gson = remember { Gson() }
    val scope = rememberCoroutineScope()
    var hot by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var latest by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    fun load() {
        scope.launch {
            loading = true; error = null
            runCatching {
                val hotRes = api.getHot(limit = 12)
                val latestRes = api.getClassify(typeId = 0, page = 1, limit = 12)
                fun parseList(obj: com.google.gson.JsonObject, key: String = "list"): List<VideoItem> {
                    val arr = when {
                        obj.has("data") && obj.get("data").isJsonArray -> obj.getAsJsonArray("data")
                        obj.has("list") && obj.get("list").isJsonArray -> obj.getAsJsonArray("list")
                        obj.has("data") && obj.get("data").isJsonObject && obj.getAsJsonObject("data").has("list") -> obj.getAsJsonObject("data").getAsJsonArray("list")
                        else -> com.google.gson.JsonArray()
                    }
                    return arr.mapNotNull { runCatching { gson.fromJson(it, VideoItem::class.java) }.getOrNull() }.filter { it.vodId > 0 }
                }
                hot = parseList(hotRes)
                latest = parseList(latestRes)
            }.onFailure { error = it.message }
            loading = false
        }
    }

    LaunchedEffect(Unit) { load() }

    Scaffold(topBar = { TopAppBar(title = { Text("剧集", fontWeight = FontWeight.Bold) }, actions = { IconButton(onClick = onOpenSearch) { AppIcon("search_rounded", contentDescription = "搜索") } }) }) { inner ->
        when {
            loading -> Box(Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            error != null && hot.isEmpty() && latest.isEmpty() -> Box(Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.Center) { Column(horizontalAlignment = Alignment.CenterHorizontally) { Text(error ?: "加载失败"); Spacer(Modifier.height(8.dp)); Button(onClick = { load() }) { Text("重试") } } }
            else -> LazyColumn(Modifier.fillMaxSize().padding(inner), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    BannerAdView(modifier = Modifier.fillMaxWidth().height(60.dp))
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AssistChip(onClick = onOpenRanking, label = { Text("排行") })
                        AssistChip(onClick = onOpenLive, label = { Text("直播") })
                        AssistChip(onClick = onOpenSchedule, label = { Text("排期") })
                    }
                }
                item { Text("热门推荐", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium) }
                items(hot, key = { "hot-${it.vodId}" }) { item -> VideoRow(item) { onOpenVideo(item.vodId) } }
                item { Spacer(Modifier.height(8.dp)); Text("最新更新", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium) }
                items(latest, key = { "latest-${it.vodId}" }) { item -> VideoRow(item) { onOpenVideo(item.vodId) } }
            }
        }
    }
}

@Composable
private fun VideoRow(item: VideoItem, onClick: () -> Unit) {
    Surface(tonalElevation = 1.dp, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(model = ApiClient.resolveUrl(item.vodPic), contentDescription = item.vodName, modifier = Modifier.size(72.dp, 96.dp), contentScale = ContentScale.Crop)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(item.vodName, fontWeight = FontWeight.SemiBold, maxLines = 2)
                Spacer(Modifier.height(4.dp))
                Text(item.vodRemarks.ifBlank { item.vodYear }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
