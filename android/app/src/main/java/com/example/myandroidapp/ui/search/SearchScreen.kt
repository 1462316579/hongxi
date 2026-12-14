package com.example.myandroidapp.ui.search

import com.example.myandroidapp.ui.icon.AppIcon
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.myandroidapp.data.api.ApiClient
import com.example.myandroidapp.data.model.VideoItem
import com.google.gson.Gson
import kotlinx.coroutines.launch

private data class SearchHit(val item: VideoItem, val typeMid: Int)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(onBack: () -> Unit, onOpenItem: (mid: Int, id: Int, name: String, pic: String) -> Unit) {
    val api = remember { ApiClient.api }
    val gson = remember { Gson() }
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var items by remember { mutableStateOf<List<SearchHit>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var loadingMore by remember { mutableStateOf(false) }
    var page by remember { mutableIntStateOf(1) }
    var hasMore by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    fun doSearch(reset: Boolean = true) {
        val k = query.trim()
        if (k.isBlank()) return
        val targetPage = if (reset) 1 else page + 1
        scope.launch {
            if (reset) { loading = true; error = null } else loadingMore = true
            runCatching {
                val res = api.search(keyword = k, page = targetPage, limit = 30)
                val arr = when {
                    res.has("list") && res.get("list").isJsonArray -> res.getAsJsonArray("list")
                    res.has("data") && res.get("data").isJsonObject && res.getAsJsonObject("data").has("list") -> res.getAsJsonObject("data").getAsJsonArray("list")
                    else -> com.google.gson.JsonArray()
                }
                val list = arr.mapNotNull { el ->
                    runCatching {
                        val obj = el.asJsonObject
                        val item = gson.fromJson(obj, VideoItem::class.java) ?: return@runCatching null
                        if (item.vodId <= 0) return@runCatching null
                        val mid = obj.get("type_mid")?.takeIf { !it.isJsonNull }?.asInt
                            ?: obj.get("mid")?.takeIf { !it.isJsonNull }?.asInt
                            ?: 0
                        SearchHit(item = item, typeMid = mid)
                    }.getOrNull()
                }
                items = if (reset) list else (items + list).distinctBy { "${it.typeMid}-${it.item.vodId}" }
                page = targetPage
                val pagecount = res.get("pagecount")?.takeIf { !it.isJsonNull }?.asInt ?: if (list.size < 30) targetPage else targetPage + 1
                hasMore = targetPage < pagecount && list.isNotEmpty()
            }.onFailure { if (reset) error = it.message }
            loading = false
            loadingMore = false
        }
    }

    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,topBar = { TopAppBar(title = { Text("搜索") }, navigationIcon = { IconButton(onClick = onBack) { AppIcon("arrow_back_rounded", contentDescription = "返回") } }) }) { inner ->
        Column(Modifier.fillMaxSize().padding(inner).padding(16.dp)) {
            OutlinedTextField(query, { query = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("关键词") }, trailingIcon = { Button(onClick = { doSearch(reset = true) }) { Text("搜索") } })
            Spacer(Modifier.height(12.dp))
            when {
                loading -> Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                error != null -> Text(error ?: "搜索失败", color = MaterialTheme.colorScheme.error)
                else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(items, key = { "${it.typeMid}-${it.item.vodId}" }) { hit ->
                        val item = hit.item
                        Surface(tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth().clickable { onOpenItem(hit.typeMid, item.vodId, item.vodName, item.vodPic) }) {
                            Row(Modifier.padding(10.dp)) {
                                AsyncImage(model = ApiClient.resolveUrl(item.vodPic), contentDescription = item.vodName, modifier = Modifier.size(72.dp, 96.dp), contentScale = ContentScale.Crop)
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(item.vodName)
                                    Spacer(Modifier.height(4.dp))
                                    Text(item.vodRemarks, style = MaterialTheme.typography.bodySmall)
                                    if (hit.typeMid == 2 || hit.typeMid == 12) {
                                        Spacer(Modifier.height(4.dp))
                                        Text(if (hit.typeMid == 2) "小说" else "漫画", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }
                    if (items.isNotEmpty()) {
                        item("search-load-more") {
                            LaunchedEffect(items.size, hasMore, loadingMore) {
                                if (hasMore && !loadingMore && !loading) doSearch(reset = false)
                            }
                            if (loadingMore) Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                            }
                        }
                    }
                }
            }
        }
    }
}
