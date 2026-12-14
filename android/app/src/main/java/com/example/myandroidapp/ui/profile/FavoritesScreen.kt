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
import com.example.myandroidapp.data.model.FavoriteItem
import com.example.myandroidapp.data.repository.InteractionRepository
import com.example.myandroidapp.data.repository.UserRepository
import com.example.myandroidapp.data.session.SessionManager
import com.example.myandroidapp.ui.icon.AppIcon
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FavoritesScreen(onBack: () -> Unit, onOpenItem: (mid: Int, vodId: Int, name: String, pic: String) -> Unit) {
    val repo = remember { UserRepository() }
    val interactionRepo = remember { InteractionRepository() }
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf<List<FavoriteItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    val modules = listOf(0 to "全部", 1 to "剧集", 13 to "短剧", 2 to "小说", 12 to "漫画")
    var selectedMid by remember { mutableIntStateOf(0) }
    var gen by remember { mutableIntStateOf(0) }
    val removing = remember { mutableStateMapOf<String, Boolean>() }

    fun load() {
        if (!SessionManager.isLoggedIn) { error = "请先登录后查看收藏"; loading = false; return }
        val myGen = ++gen
        loading = true; error = null
        scope.launch {
            runCatching {
                if (selectedMid == 0) {
                    val merged = mutableListOf<FavoriteItem>()
                    for (m in listOf(1, 13, 2, 12)) merged.addAll(repo.fetchFavorites(mid = m))
                    val seen = HashSet<String>()
                    merged.filter { seen.add("${it.mid}-${it.vodId}-${it.id}") }
                } else {
                    repo.fetchFavorites(mid = selectedMid)
                }
            }.onSuccess {
                if (myGen != gen) return@launch
                items = it; loading = false
            }.onFailure {
                if (myGen != gen) return@launch
                error = it.message; loading = false
            }
        }
    }

    LaunchedEffect(selectedMid) { load() }

    Scaffold(containerColor = Color.Transparent, topBar = {
        TopAppBar(title = { Text("我的收藏") }, navigationIcon = { IconButton(onClick = onBack) { AppIcon("arrow_back_rounded", contentDescription = "返回") } }, colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent))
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
                error != null && items.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(error ?: "加载失败", color = MaterialTheme.colorScheme.error) }
                items.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("暂无收藏内容", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    itemsIndexed(items, key = { _, fav -> "${fav.mid}-${fav.vodId}-${fav.id}" }) { _, item ->
                        val key = "${item.mid}-${item.vodId}-${item.id}"
                        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth().clickable { onOpenItem(item.mid, item.vodId, item.name, item.pic) }) {
                            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.width(74.dp).height(104.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
                                    AsyncImage(model = ApiClient.resolveUrl(item.pic), contentDescription = item.name, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                                    Box(Modifier.align(Alignment.TopEnd).padding(6.dp).background(Color.Black.copy(alpha = 0.58f), RoundedCornerShape(8.dp)).padding(horizontal = 6.dp, vertical = 2.dp)) {
                                        Text(moduleLabel(item.mid), color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                                Spacer(Modifier.width(14.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(item.name.ifBlank { "视频 ${item.vodId}" }, maxLines = 2, overflow = TextOverflow.Ellipsis, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                    Spacer(Modifier.height(8.dp))
                                    Text(moduleLabel(item.mid), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        if (item.time > 0) java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.getDefault()).format(java.util.Date(item.time * 1000L)) else "",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                TextButton(enabled = removing[key] != true, onClick = {
                                    removing[key] = true
                                    scope.launch {
                                        runCatching { interactionRepo.toggleFavorite(item.vodId, item.name, item.pic, mid = item.mid, currentlyFav = true) }
                                        removing.remove(key)
                                        load()
                                    }
                                }) { Text(if (removing[key] == true) "..." else "取消收藏") }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun moduleLabel(mid: Int): String = when (mid) { 13 -> "短剧"; 2 -> "小说"; 12 -> "漫画"; else -> "剧集" }
