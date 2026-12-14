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
import com.example.myandroidapp.data.model.FavoriteItem
import com.example.myandroidapp.data.repository.InteractionRepository
import com.example.myandroidapp.data.repository.UserRepository
import com.example.myandroidapp.data.session.SessionManager
import com.example.myandroidapp.ui.icon.AppIcon
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FavoritesScreen(onBack: () -> Unit, onOpenItem: (mid: Int, vodId: Int, name: String, pic: String) -> Unit) {
    val repo = remember { UserRepository() }
    val interactionRepo = remember { InteractionRepository() }
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf<List<FavoriteItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var gen by remember { mutableIntStateOf(0) }
    val removing = remember { mutableStateMapOf<String, Boolean>() }

    fun load() {
        if (!SessionManager.isLoggedIn) { error = "请先登录后查看收藏"; loading = false; return }
        val myGen = ++gen
        loading = true; error = null
        scope.launch {
            runCatching {
                val merged = mutableListOf<FavoriteItem>()
                for (m in listOf(1, 13, 2, 12)) merged.addAll(repo.fetchFavorites(mid = m))
                val seen = HashSet<String>()
                merged.filter { seen.add("${it.mid}-${it.vodId}-${it.id}") }
            }.onSuccess {
                if (myGen != gen) return@launch
                items = it; loading = false
            }.onFailure {
                if (myGen != gen) return@launch
                error = it.message; loading = false
            }
        }
    }

    LaunchedEffect(Unit) { load() }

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
                    "我的收藏",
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
            error != null && items.isEmpty() -> Box(Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.Center) { Text(error ?: "加载失败", color = MaterialTheme.colorScheme.error) }
            items.isEmpty() -> Box(Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.Center) { Text("暂无收藏内容", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(inner),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                itemsIndexed(items, key = { _, fav -> "${fav.mid}-${fav.vodId}-${fav.id}" }) { _, item ->
                    val key = "${item.mid}-${item.vodId}-${item.id}"
                    val typeLabel = moduleLabel(item.mid)
                    val timeText = if (item.time > 0) SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(item.time * 1000L)) else ""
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
                                    AsyncImage(
                                        model = ApiClient.resolveUrl(pic),
                                        contentDescription = item.name,
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop
                                    )
                                } else {
                                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        AppIcon(
                                            when (item.mid) { 2 -> "menu_book_rounded"; 12 -> "photo_library_outlined"; 13 -> "movie_rounded"; else -> "play_circle_outline" },
                                            contentDescription = null,
                                            tint = Color(0xFF9AA0A6),
                                            size = 28.sp
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .padding(4.dp)
                                        .background(Color.Black.copy(alpha = 0.75f), RoundedCornerShape(6.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(typeLabel, color = Color.White, fontSize = 10.sp)
                                }
                            }

                            Spacer(Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    item.name.ifBlank { "$typeLabel ${item.vodId}" },
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    "已收藏$typeLabel",
                                    fontSize = 13.sp,
                                    color = Color(0xFF2F7DF6),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    if (timeText.isNotBlank()) timeText else " ",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Spacer(Modifier.width(8.dp))

                            Surface(
                                onClick = {
                                    removing[key] = true
                                    scope.launch {
                                        runCatching { interactionRepo.toggleFavorite(item.vodId, item.name, item.pic, mid = item.mid, currentlyFav = true) }
                                        removing.remove(key)
                                        load()
                                    }
                                },
                                shape = CircleShape,
                                color = Color(0xFFF3F4F6),
                                modifier = Modifier.size(34.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (removing[key] == true) {
                                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                    } else {
                                        AppIcon("delete_outline", contentDescription = "取消收藏", tint = Color(0xFFFF6B6B), size = 18.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun moduleLabel(mid: Int): String = when (mid) { 13 -> "短剧"; 2 -> "小说"; 12 -> "漫画"; else -> "剧集" }
