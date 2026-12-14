package com.example.myandroidapp.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.myandroidapp.data.api.ApiClient
import com.example.myandroidapp.data.history.HistoryStore
import com.example.myandroidapp.data.history.LocalHistoryItem
import com.example.myandroidapp.data.repository.UserRepository
import com.example.myandroidapp.data.session.SessionManager
import com.example.myandroidapp.ui.icon.AppIcon
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(onBack: () -> Unit, onOpenItem: (mid: Int, id: Int, episodeIndex: Int, name: String) -> Unit) {
    val context = LocalContext.current
    val repo = remember { UserRepository() }
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf<List<LocalHistoryItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }

    fun formatTime(ts: Long): String {
        if (ts <= 0L) return ""
        val now = System.currentTimeMillis()
        val diff = (now - ts).coerceAtLeast(0L)
        val min = diff / 60000L
        val hour = diff / 3600000L
        val day = diff / 86400000L
        return when {
            min < 1 -> "刚刚"
            min < 60 -> "${min}分钟前"
            hour < 24 -> "${hour}小时前"
            day < 7 -> "${day}天前"
            else -> SimpleDateFormat("MM-dd", Locale.getDefault()).format(Date(ts))
        }
    }

    fun load() {
        scope.launch {
            loading = true
            val local = HistoryStore.getAll(context)
            val cloud = if (SessionManager.isLoggedIn) {
                val mids = listOf(13, 1, 2, 12)
                mids.flatMap { mid ->
                    runCatching { repo.fetchHistory(mid = mid) }.getOrElse { emptyList() }.map { h ->
                        LocalHistoryItem(
                            vodId = h.vodId,
                            name = h.name,
                            pic = h.pic,
                            mid = if (h.mid == 0) mid else h.mid,
                            episodeIndex = h.episodeIndex,
                            progress = h.progress,
                            time = 0L
                        )
                    }
                }
            } else emptyList()

            val merged = LinkedHashMap<String, LocalHistoryItem>()
            (local + cloud).forEach { item ->
                val key = "${item.mid}-${item.vodId}"
                if (item.vodId > 0 && !merged.containsKey(key)) merged[key] = item
            }
            items = merged.values.toList()
            loading = false
        }
    }

    fun clearAll() {
        HistoryStore.clear(context)
        items = emptyList()
    }

    fun deleteOne(item: LocalHistoryItem) {
        HistoryStore.remove(context, item.vodId, item.mid)
        items = items.filterNot { it.vodId == item.vodId && it.mid == item.mid }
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
                    "观看历史",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.align(Alignment.Center)
                )

                Surface(
                    onClick = { clearAll() },
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .border(1.dp, Color(0xFFE0E2E8), RoundedCornerShape(18.dp))
                        .align(Alignment.CenterEnd)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AppIcon("delete_outline", contentDescription = null, tint = Color(0xFF8A8F98), size = 16.sp)
                        Spacer(Modifier.width(4.dp))
                        Text("清空", color = Color(0xFF8A8F98), fontSize = 14.sp)
                    }
                }
            }
        }
    ) { inner ->
        when {
            loading -> Box(Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            items.isEmpty() -> Box(Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.Center) {
                Text("暂无历史记录", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(inner),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(items, key = { "${it.mid}-${it.vodId}-${it.episodeIndex}" }) { item ->
                    val typeLabel = when (item.mid) { 13 -> "短剧"; 1 -> "视频"; 2 -> "小说"; 12 -> "漫画"; else -> "内容" }
                    val progressText = when (item.mid) {
                        2 -> "第 ${item.episodeIndex + 1} 章 · 已读到第 ${item.episodeIndex + 1} 章"
                        12 -> "第 ${item.episodeIndex + 1} 话 · 已看到第 ${item.episodeIndex + 1} 话"
                        else -> "第 ${item.episodeIndex + 1} 集 · 已看到第 ${item.episodeIndex + 1} 集"
                    }
                    val timeText = formatTime(item.time)

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                        tonalElevation = 0.dp,
                        shadowElevation = 0.dp,
                        modifier = Modifier.fillMaxWidth().clickable {
                            if (item.vodId > 0) onOpenItem(item.mid, item.vodId, item.episodeIndex, item.name)
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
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
                                    progressText,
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
                                onClick = { deleteOne(item) },
                                shape = CircleShape,
                                color = Color(0xFFF3F4F6),
                                modifier = Modifier.size(34.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    AppIcon("delete_outline", contentDescription = "删除", tint = Color(0xFFFF6B6B), size = 18.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
