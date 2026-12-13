package com.example.myandroidapp.ui.reading

import com.example.myandroidapp.ui.icon.AppIcon
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.myandroidapp.data.api.ApiClient
import com.example.myandroidapp.data.repository.BookItem
import com.example.myandroidapp.data.repository.ReadingRepository
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NovelScreen(onOpenDetail: (Int, String, String) -> Unit) {
    val repo = remember { ReadingRepository() }
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf<List<BookItem>>(emptyList()) }
    var page by remember { mutableIntStateOf(1) }
    var pageCount by remember { mutableIntStateOf(1) }
    var keyword by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var loadingMore by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val gridState = rememberLazyGridState()

    fun load(refresh: Boolean) {
        if (loading || loadingMore) return
        val target = if (refresh) 1 else page + 1
        scope.launch {
            if (refresh) { loading = true; error = null } else loadingMore = true
            runCatching { repo.fetchNovelList(keyword = keyword, page = target) }
                .onSuccess { (list, pc) ->
                    items = if (refresh) list else (items + list).distinctBy { it.id }
                    page = target; pageCount = pc; loading = false; loadingMore = false
                }
                .onFailure { error = it.message; loading = false; loadingMore = false }
        }
    }

    LaunchedEffect(Unit) { load(true) }
    val shouldLoadMore by remember { derivedStateOf { val last = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0; items.isNotEmpty() && last >= items.size - 4 } }
    LaunchedEffect(shouldLoadMore) { if (shouldLoadMore && !loading && !loadingMore && page < pageCount) load(false) }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Text("小说", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(16.dp))
        Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(value = query, onValueChange = { query = it }, modifier = Modifier.weight(1f), singleLine = true, placeholder = { Text("搜索小说") }, leadingIcon = { AppIcon("search_rounded", null) })
            Spacer(Modifier.width(8.dp))
            Button(onClick = { keyword = query.trim(); load(true) }) { Text("搜索") }
        }
        Spacer(Modifier.height(8.dp))
        when {
            loading && items.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            error != null && items.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Column(horizontalAlignment = Alignment.CenterHorizontally) { Text(error ?: "加载失败"); Spacer(Modifier.height(8.dp)); Button(onClick = { load(true) }) { Text("重试") } } }
            else -> LazyVerticalGrid(columns = GridCells.Fixed(3), state = gridState, contentPadding = PaddingValues(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize()) {
                itemsIndexed(items, key = { _, it -> it.id }) { _, item ->
                    BookCard(item) { onOpenDetail(item.id, item.name, item.pic) }
                }
                if (loadingMore) item(span = { GridItemSpan(maxLineSpan) }) { Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(modifier = Modifier.size(24.dp)) } }
            }
        }
    }
}

@Composable
fun BookCard(item: BookItem, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        AsyncImage(model = ApiClient.resolveUrl(item.pic), contentDescription = item.name, modifier = Modifier.fillMaxWidth().aspectRatio(0.72f).clip(RoundedCornerShape(8.dp)), contentScale = ContentScale.Crop)
        Spacer(Modifier.height(6.dp))
        Text(item.name.ifBlank { "未命名" }, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
        if (item.remarks.isNotBlank()) Text(item.remarks, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
