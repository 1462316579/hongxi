package com.example.myandroidapp.ui.reading

import com.example.myandroidapp.ui.icon.AppIcon
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.myandroidapp.data.reading.ReadingStore
import com.example.myandroidapp.data.repository.BookChapter
import com.example.myandroidapp.data.repository.ReadingRepository
import androidx.compose.ui.platform.LocalContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ComicDetailScreen(
    mangaId: Int,
    title: String,
    onBack: () -> Unit,
    onRead: (Int) -> Unit,
) {
    val context = LocalContext.current
    val repo = remember { ReadingRepository() }
    var chapters by remember { mutableStateOf<List<BookChapter>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    val savedIndex = ReadingStore.getChapterIndex(context, ReadingStore.key("comic", mangaId))

    LaunchedEffect(mangaId) {
        runCatching { repo.fetchComicChapters(mangaId) }
            .onSuccess { chapters = it; loading = false }
            .onFailure { error = it.message; loading = false }
    }

    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,topBar = {
        TopAppBar(title = { Text(title, maxLines = 1) }, navigationIcon = {
            IconButton(onClick = onBack) { AppIcon("arrow_back_rounded", contentDescription = "返回") }
        })
    }) { inner ->
        when {
            loading -> Box(Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            error != null -> Box(Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.Center) { Text(error ?: "加载失败") }
            else -> LazyColumn(Modifier.fillMaxSize().padding(inner), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Text("共 ${chapters.size} 章", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = { onRead(savedIndex.coerceIn(0, (chapters.size - 1).coerceAtLeast(0))) }, enabled = chapters.isNotEmpty()) {
                            Text(if (savedIndex > 0) "继续阅读" else "开始阅读")
                        }
                        OutlinedButton(onClick = { if (chapters.isNotEmpty()) onRead(0) }, enabled = chapters.isNotEmpty()) { Text("从头开始") }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("章节目录", fontWeight = FontWeight.SemiBold)
                }
                itemsIndexed(chapters) { index, ch ->
                    Surface(tonalElevation = if (index == savedIndex) 2.dp else 0.dp, modifier = Modifier.fillMaxWidth().clickable { onRead(index) }) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(ch.name, modifier = Modifier.weight(1f), color = if (index == savedIndex) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                            if (index == savedIndex) Text("上次", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}
