package com.example.myandroidapp.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.myandroidapp.data.api.ApiClient
import com.example.myandroidapp.data.session.SessionManager
import com.example.myandroidapp.ui.icon.AppIcon
import com.google.gson.JsonObject
import kotlinx.coroutines.launch

private data class LikeItem(val id: Int, val vodId: Int, val mid: Int, val name: String, val pic: String)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LikesScreen(onBack: () -> Unit, onOpenItem: (mid: Int, vodId: Int, name: String, pic: String) -> Unit) {
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf<List<LikeItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    val modules = listOf(0 to "全部", 1 to "剧集", 13 to "短剧", 2 to "小说", 12 to "漫画")
    var selectedMid by remember { mutableIntStateOf(0) }
    var gen by remember { mutableIntStateOf(0) }

    fun parseList(arr: com.google.gson.JsonArray, fallbackMid: Int): List<LikeItem> {
        return arr.mapNotNull { el ->
            val o = el.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
            LikeItem(
                id = o.get("id")?.takeIf { !it.isJsonNull }?.asInt ?: 0,
                vodId = o.get("vod_id")?.takeIf { !it.isJsonNull }?.asInt ?: 0,
                mid = o.get("mid")?.takeIf { !it.isJsonNull }?.asInt ?: fallbackMid,
                name = o.get("name")?.takeIf { !it.isJsonNull }?.asString ?: o.get("vod_name")?.takeIf { !it.isJsonNull }?.asString ?: "内容",
                pic = o.get("pic")?.takeIf { !it.isJsonNull }?.asString ?: o.get("vod_pic")?.takeIf { !it.isJsonNull }?.asString ?: ""
            )
        }
    }

    fun fetch() {
        if (!SessionManager.isLoggedIn) { error = "请先登录"; loading = false; return }
        val myGen = ++gen
        loading = true; error = null
        scope.launch {
            runCatching {
                if (selectedMid == 0) {
                    val mids = listOf(1, 13, 2, 12)
                    val merged = mutableListOf<LikeItem>()
                    for (m in mids) {
                        val res = ApiClient.api.getLikes(mid = m, page = 1, limit = 20)
                        val arr = when {
                            res.has("list") && res.get("list").isJsonArray -> res.getAsJsonArray("list")
                            res.has("data") && res.get("data").isJsonObject && res.getAsJsonObject("data").has("list") -> res.getAsJsonObject("data").getAsJsonArray("list")
                            else -> com.google.gson.JsonArray()
                        }
                        merged.addAll(parseList(arr, m))
                    }
                    val seen = HashSet<String>()
                    merged.filter { seen.add("${it.mid}-${it.vodId}-${it.id}") }
                } else {
                    val res = ApiClient.api.getLikes(mid = selectedMid, page = 1, limit = 50)
                    val arr = when {
                        res.has("list") && res.get("list").isJsonArray -> res.getAsJsonArray("list")
                        res.has("data") && res.get("data").isJsonObject && res.getAsJsonObject("data").has("list") -> res.getAsJsonObject("data").getAsJsonArray("list")
                        else -> com.google.gson.JsonArray()
                    }
                    parseList(arr, selectedMid)
                }
            }.onSuccess {
                if (myGen != gen) return@launch
                items = it
                loading = false
            }.onFailure {
                if (myGen != gen) return@launch
                error = it.message; loading = false
            }
        }
    }

    LaunchedEffect(selectedMid) { fetch() }

    Scaffold(containerColor = Color.Transparent, topBar = {
        TopAppBar(title = { Text("我的喜欢") }, navigationIcon = { IconButton(onClick = onBack) { AppIcon("arrow_back_rounded", contentDescription = "返回") } }, colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent))
    }) { inner ->
        Column(Modifier.fillMaxSize().padding(inner)) {
            androidx.compose.foundation.lazy.LazyRow(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 4.dp)
            ) {
                itemsIndexed(modules) { _, pair ->
                    val (mid, label) = pair
                    FilterChip(selected = selectedMid == mid, onClick = { selectedMid = mid }, label = { Text(label) })
                }
            }
            HorizontalDivider()
            when {
                loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                error != null && items.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(error ?: "加载失败") }
                items.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("暂无喜欢内容", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    itemsIndexed(items, key = { _, it -> "${it.mid}-${it.vodId}-${it.id}" }) { _, item ->
                        Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth().clickable { onOpenItem(item.mid, item.vodId, item.name, item.pic) }) {
                            Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                AsyncImage(
                                    model = ApiClient.resolveUrl(item.pic),
                                    contentDescription = item.name,
                                    modifier = Modifier.width(72.dp).height(96.dp).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
                                    contentScale = ContentScale.Crop
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(item.name, maxLines = 2, overflow = TextOverflow.Ellipsis, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                    Spacer(Modifier.height(8.dp))
                                    Text(moduleLabel(item.mid), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                AppIcon("chevron_right_rounded", contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun moduleLabel(mid: Int): String = when (mid) { 13 -> "短剧"; 2 -> "小说"; 12 -> "漫画"; else -> "剧集" }
