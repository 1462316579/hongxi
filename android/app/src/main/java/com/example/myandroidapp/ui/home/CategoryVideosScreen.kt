package com.example.myandroidapp.ui.home

import com.example.myandroidapp.ui.icon.AppIcon
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.myandroidapp.data.api.ApiClient
import com.example.myandroidapp.data.model.VideoItem
import com.google.gson.Gson
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryVideosScreen(typeId: Int, title: String, onBack: () -> Unit, onOpenVideo: (Int) -> Unit) {
    val scope = rememberCoroutineScope()
    val gson = remember { Gson() }
    var items by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var page by remember { mutableIntStateOf(1) }
    var pageCount by remember { mutableIntStateOf(1) }
    var loading by remember { mutableStateOf(true) }
    var loadingMore by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun parseList(obj: com.google.gson.JsonObject): Pair<List<VideoItem>, Int> {
        val arr = when {
            obj.has("list") && obj.get("list").isJsonArray -> obj.getAsJsonArray("list")
            obj.has("data") && obj.get("data").isJsonArray -> obj.getAsJsonArray("data")
            obj.has("data") && obj.get("data").isJsonObject && obj.getAsJsonObject("data").has("list") -> obj.getAsJsonObject("data").getAsJsonArray("list")
            else -> com.google.gson.JsonArray()
        }
        val list = arr.mapNotNull { runCatching { gson.fromJson(it, VideoItem::class.java) }.getOrNull() }.filter { it.vodId > 0 }
        val pc = obj.get("pagecount")?.asInt ?: obj.getAsJsonObject("data")?.get("pagecount")?.asInt ?: 1
        return list to pc
    }

    fun load(reset: Boolean) {
        scope.launch {
            if (reset) { loading = true; page = 1 } else { loadingMore = true }
            error = null
            runCatching { ApiClient.api.getClassify(typeId = typeId, page = if (reset) 1 else page + 1, limit = 20) }
                .onSuccess { res ->
                    val (list, pc) = parseList(res)
                    pageCount = pc
                    if (reset) { items = list; page = 1 } else { items = items + list; page += 1 }
                    loading = false; loadingMore = false
                }
                .onFailure { error = it.message; loading = false; loadingMore = false }
        }
    }

    LaunchedEffect(typeId) { load(true) }

    Scaffold(containerColor = androidx.compose.ui.graphics.Color.Transparent, topBar = { TopAppBar(title = { Text(title.ifBlank { "分类" }) }, navigationIcon = { IconButton(onClick = onBack) { AppIcon("arrow_back_rounded", contentDescription = "返回") } }) }) { inner ->
        when {
            loading -> Box(Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            error != null && items.isEmpty() -> Box(Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.Center) { Text(error ?: "加载失败") }
            else -> LazyColumn(Modifier.fillMaxSize().padding(inner), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(items, key = { it.vodId }) { item ->
                    Surface(tonalElevation = 1.dp, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth().clickable { onOpenVideo(item.vodId) }) {
                        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            AsyncImage(model = ApiClient.resolveUrl(item.vodPic), contentDescription = item.vodName, modifier = Modifier.size(72.dp, 96.dp).clip(RoundedCornerShape(8.dp)), contentScale = ContentScale.Crop)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(item.vodName, fontWeight = FontWeight.SemiBold, maxLines = 2)
                                Spacer(Modifier.height(4.dp))
                                Text(item.vodRemarks.ifBlank { item.vodYear }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                if (page < pageCount) {
                    item {
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            OutlinedButton(onClick = { if (!loadingMore) load(false) }, enabled = !loadingMore) { Text(if (loadingMore) "加载中..." else "加载更多") }
                        }
                    }
                }
            }
        }
    }
}
