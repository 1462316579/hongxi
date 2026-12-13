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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.myandroidapp.data.model.FavoriteItem
import com.example.myandroidapp.data.repository.InteractionRepository
import com.example.myandroidapp.data.repository.UserRepository
import com.example.myandroidapp.data.session.SessionManager
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FavoritesScreen(onBack: () -> Unit, onOpenDrama: (Int) -> Unit) {
    val repo = remember { UserRepository() }
    val interactionRepo = remember { InteractionRepository() }
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf<List<FavoriteItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    fun load() {
        scope.launch {
            loading = true; error = null
            runCatching { repo.fetchFavorites(mid = 13) }
                .onSuccess { items = it; loading = false }
                .onFailure { error = it.message; loading = false }
        }
    }

    LaunchedEffect(Unit) {
        if (!SessionManager.isLoggedIn) {
            loading = false
            error = "请先登录后查看收藏"
            return@LaunchedEffect
        }
        load()
    }

    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,topBar = {
        TopAppBar(title = { Text("我的收藏") }, navigationIcon = {
            IconButton(onClick = onBack) { AppIcon("arrow_back_rounded", contentDescription = "返回") }
        })
    }) { inner ->
        when {
            loading -> Box(Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            error != null -> Box(Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.Center) { Text(error ?: "", color = MaterialTheme.colorScheme.error) }
            items.isEmpty() -> Box(Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.Center) { Text("暂无收藏") }
            else -> LazyColumn(modifier = Modifier.fillMaxSize().padding(inner), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(items, key = { "${it.id}-${it.vodId}" }) { item ->
                    Surface(tonalElevation = 1.dp, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth().clickable { if (item.vodId > 0) onOpenDrama(item.vodId) }) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(item.name.ifBlank { "视频 ${item.vodId}" }, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.height(4.dp))
                                Text("ID: ${item.vodId}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            TextButton(onClick = {
                                scope.launch {
                                    interactionRepo.toggleFavorite(item.vodId, item.name, item.pic, mid = 13, currentlyFav = true)
                                    load()
                                }
                            }) { Text("取消") }
                        }
                    }
                }
            }
        }
    }
}
