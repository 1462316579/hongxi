package com.example.myandroidapp.ui.home

import com.example.myandroidapp.ui.icon.AppIcon
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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

    // filters
    var sort by remember { mutableStateOf("") }
    var area by remember { mutableStateOf("") }
    var year by remember { mutableStateOf("") }
    var lang by remember { mutableStateOf("") }
    var className by remember { mutableStateOf("") }
    var showFilterSheet by remember { mutableStateOf(false) }
    var options by remember { mutableStateOf<Map<String, List<String>>>(emptyMap()) }

    val sortOptions = listOf("" to "最新", "hot" to "最热", "score" to "评分", "hits" to "播放")
    val hasFilter = area.isNotBlank() || year.isNotBlank() || lang.isNotBlank() || className.isNotBlank() || sort.isNotBlank()

    fun parseList(obj: com.google.gson.JsonObject): Pair<List<VideoItem>, Int> {
        val arr = when {
            obj.has("list") && obj.get("list").isJsonArray -> obj.getAsJsonArray("list")
            obj.has("data") && obj.get("data").isJsonArray -> obj.getAsJsonArray("data")
            obj.has("data") && obj.get("data").isJsonObject && obj.getAsJsonObject("data").has("list") -> obj.getAsJsonObject("data").getAsJsonArray("list")
            else -> com.google.gson.JsonArray()
        }
        val list = arr.mapNotNull { runCatching { gson.fromJson(it, VideoItem::class.java) }.getOrNull() }.filter { it.vodId > 0 }
        val pc = obj.get("pagecount")?.takeIf { !it.isJsonNull }?.asInt
            ?: obj.getAsJsonObject("data")?.get("pagecount")?.takeIf { !it.isJsonNull }?.asInt
            ?: 1
        return list to pc
    }

    fun load(reset: Boolean) {
        scope.launch {
            if (reset) { loading = true; page = 1 } else { loadingMore = true }
            error = null
            runCatching {
                val p = if (reset) 1 else page + 1
                if (hasFilter) {
                    ApiClient.api.getVodExtendListRaw(typeId = typeId, mid = 1, page = p, limit = 24, className = className, sort = sort, area = area, year = year, lang = lang)
                } else {
                    ApiClient.api.getClassify(typeId = typeId, page = p, limit = 24)
                }
            }.onSuccess { res ->
                val (list, pc) = parseList(res)
                pageCount = pc
                if (reset) { items = list; page = 1 } else { items = items + list; page += 1 }
                loading = false; loadingMore = false
            }.onFailure { error = it.message; loading = false; loadingMore = false }
        }
    }

    LaunchedEffect(typeId) {
        load(true)
        runCatching { ApiClient.api.getVodExtends(typeId = typeId, mid = 1) }
            .onSuccess { res ->
                val data = if (res.has("data") && res.get("data").isJsonObject) res.getAsJsonObject("data") else res
                fun arr(key: String): List<String> {
                    val a = data.get(key)
                    return when {
                        a == null || a.isJsonNull -> emptyList()
                        a.isJsonArray -> a.asJsonArray.mapNotNull { it.takeIf { e -> !e.isJsonNull }?.asString?.trim() }.filter { it.isNotBlank() }
                        else -> emptyList()
                    }
                }
                options = mapOf("class" to arr("class"), "area" to arr("area"), "year" to arr("year"), "lang" to arr("lang")).filterValues { it.isNotEmpty() }
            }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text(title.ifBlank { "分类" }) },
                navigationIcon = { IconButton(onClick = onBack) { AppIcon("arrow_back_rounded", contentDescription = "返回") } },
                actions = {
                    TextButton(onClick = { showFilterSheet = true }) {
                        Text(if (hasFilter) "筛选·已选" else "筛选")
                    }
                }
            )
        }
    ) { inner ->
        Column(Modifier.fillMaxSize().padding(inner)) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                sortOptions.forEach { (v, label) ->
                    val selected = sort == v
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (selected) Color(0xFF2F7DF6) else Color(0xFFF3F4F6))
                            .clickable { sort = v; load(true) }
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                    ) {
                        Text(label, fontSize = 13.sp, color = if (selected) Color.White else Color(0xFF4B5563), fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
                    }
                }
            }

            when {
                loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                error != null && items.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(error ?: "加载失败") }
                else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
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

    if (showFilterSheet) {
        ModalBottomSheet(onDismissRequest = { showFilterSheet = false }) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("筛选", fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    TextButton(onClick = { area = ""; year = ""; lang = ""; className = ""; sort = ""; load(true); showFilterSheet = false }) { Text("重置") }
                }
                @Composable
                fun Section(name: String, key: String, current: String, onSelect: (String) -> Unit) {
                    val opts = options[key].orEmpty()
                    if (opts.isEmpty()) return
                    Text(name, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("" to "全部").plus(opts.map { it to it }).forEach { (v, label) ->
                            val sel = current == v
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (sel) Color(0xFFEAF2FF) else Color(0xFFF3F4F6))
                                    .clickable { onSelect(v) }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) { Text(label, fontSize = 12.sp, color = if (sel) Color(0xFF2F7DF6) else Color(0xFF4B5563)) }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }
                Section("类型", "class", className) { className = it }
                Section("地区", "area", area) { area = it }
                Section("年份", "year", year) { year = it }
                Section("语言", "lang", lang) { lang = it }
                Spacer(Modifier.height(8.dp))
                Button(onClick = { load(true); showFilterSheet = false }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp)) { Text("确定") }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}
