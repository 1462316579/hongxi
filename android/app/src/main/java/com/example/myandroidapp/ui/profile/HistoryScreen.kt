package com.example.myandroidapp.ui.profile

import com.example.myandroidapp.ui.icon.AppIcon
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.myandroidapp.data.history.HistoryStore
import com.example.myandroidapp.data.model.HistoryItem
import com.example.myandroidapp.data.repository.UserRepository
import com.example.myandroidapp.data.session.SessionManager
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(onBack: () -> Unit, onOpenItem: (mid: Int, id: Int, episodeIndex: Int, name: String) -> Unit) {
    val context = LocalContext.current
    val repo = remember { UserRepository() }
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf<List<HistoryItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    fun load() {
        scope.launch {
            loading = true; error = null
            val local = HistoryStore.getAll(context).map {
                HistoryItem(vodId = it.vodId, name = it.name, pic = it.pic, episodeIndex = it.episodeIndex, progress = it.progress, mid = it.mid)
            }
            val cloud = if (SessionManager.isLoggedIn) {
                val mids = listOf(13, 1, 2, 12)
                mids.flatMap { mid -> runCatching { repo.fetchHistory(mid = mid) }.getOrElse { emptyList() }.map { if (it.mid == 0) it.copy(mid = mid) else it } }
            } else emptyList()
            // 合并：本地优先，按 vodId+mid 去重
            val merged = LinkedHashMap<String, HistoryItem>()
            (local + cloud).forEach { item ->
                val key = "${item.mid}-${item.vodId}"
                if (item.vodId > 0 && !merged.containsKey(key)) merged[key] = item
            }
            items = merged.values.toList()
            if (items.isEmpty() && !SessionManager.isLoggedIn) {
                error = "暂无本地历史，登录后可同步云端历史"
            }
            loading = false
        }
    }

    LaunchedEffect(Unit) { load() }

    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,topBar = {
        TopAppBar(title = { Text("观看历史") }, navigationIcon = {
            IconButton(onClick = onBack) { AppIcon("arrow_back_rounded", contentDescription = "返回") }
        }, actions = { TextButton(onClick = { load() }) { Text("刷新") } })
    }) { inner ->
        when {
            loading -> Box(Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            items.isEmpty() -> Box(Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.Center) { Text(error ?: "暂无观看历史") }
            else -> LazyColumn(modifier = Modifier.fillMaxSize().padding(inner), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(items, key = { "${it.mid}-${it.vodId}-${it.episodeIndex}" }) { item ->
                    val typeLabel = when (item.mid) { 13 -> "短剧"; 1 -> "视频"; 2 -> "小说"; 12 -> "漫画"; else -> "内容" }
                    Surface(tonalElevation = 1.dp, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth().clickable { if (item.vodId > 0) onOpenItem(item.mid, item.vodId, item.episodeIndex, item.name) }) {
                        Column(Modifier.padding(14.dp)) {
                            Text(item.name.ifBlank { "$typeLabel ${item.vodId}" }, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(4.dp))
                            Text("$typeLabel · 第 ${item.episodeIndex + 1} 集/章 · 进度 ${item.progress}s", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}
