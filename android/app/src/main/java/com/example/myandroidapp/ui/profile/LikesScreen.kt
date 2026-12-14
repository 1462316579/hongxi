package com.example.myandroidapp.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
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
import kotlinx.coroutines.launch

private data class LikeItem(val id: Int, val vodId: Int, val mid: Int, val name: String, val pic: String)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LikesScreen(onBack: () -> Unit, onOpenItem: (mid: Int, vodId: Int, name: String, pic: String) -> Unit) {
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf<List<LikeItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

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
        loading = true; error = null
        scope.launch {
            runCatching {
                val res = ApiClient.api.getLikes(mid = 13, page = 1, limit = 100)
                val arr = when {
                    res.has("list") && res.get("list").isJsonArray -> res.getAsJsonArray("list")
                    res.has("data") && res.get("data").isJsonObject && res.getAsJsonObject("data").has("list") -> res.getAsJsonObject("data").getAsJsonArray("list")
                    res.has("data") && res.get("data").isJsonArray -> res.getAsJsonArray("data")
                    else -> com.google.gson.JsonArray()
                }
                parseList(arr, 13)
            }.onSuccess { items = it; loading = false }
                .onFailure { error = it.message; loading = false }
        }
    }

    LaunchedEffect(Unit) { fetch() }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Surface(
                    onClick = onBack,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .size(40.dp)
                        .border(1.dp, Color(0xFFE5E7EB), CircleShape)
                        .align(Alignment.CenterStart)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        AppIcon("arrow_back_rounded", contentDescription = "返回", tint = MaterialTheme.colorScheme.onSurface, size = 20.sp)
                    }
                }
                Text(
                    "我的喜欢",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.align(Alignment.Center)
                )
                Spacer(Modifier.size(40.dp).align(Alignment.CenterEnd))
            }
        }
    ) { inner ->
        when {
            loading -> Box(Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            error != null && items.isEmpty() -> Box(Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.Center) { Text(error ?: "加载失败") }
            items.isEmpty() -> Box(Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.Center) { Text("暂无喜欢内容", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(inner),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                itemsIndexed(items, key = { _, it -> "${it.mid}-${it.vodId}-${it.id}" }) { _, item ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                        tonalElevation = 0.dp,
                        shadowElevation = 0.dp,
                        modifier = Modifier.fillMaxWidth().clickable { onOpenItem(item.mid, item.vodId, item.name, item.pic) }
                    ) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(modifier = Modifier.size(72.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFFECEFF3))) {
                                val pic = item.pic.trim()
                                if (pic.isNotBlank()) {
                                    AsyncImage(model = ApiClient.resolveUrl(pic), contentDescription = item.name, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                                } else {
                                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        AppIcon("movie_rounded", contentDescription = null, tint = Color(0xFF9AA0A6), size = 28.sp)
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .padding(4.dp)
                                        .background(Color.Black.copy(alpha = 0.75f), RoundedCornerShape(6.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text("短剧", color = Color.White, fontSize = 10.sp)
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.name.ifBlank { "短剧 ${item.vodId}" }, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.height(8.dp))
                                Text("已喜欢短剧", fontSize = 13.sp, color = Color(0xFF2F7DF6), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            AppIcon("chevron_right_rounded", contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}
