package com.example.myandroidapp.ui.profile

import com.example.myandroidapp.ui.icon.AppIcon
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.myandroidapp.data.api.ApiClient
import com.example.myandroidapp.data.session.SessionManager
import com.google.gson.JsonObject
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LikesScreen(onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        if (!SessionManager.isLoggedIn) { error = "请先登录"; loading = false; return@LaunchedEffect }
        scope.launch {
            runCatching { ApiClient.api.getLikes(mid = 13) }
                .onSuccess { res ->
                    val arr = when {
                        res.has("list") && res.get("list").isJsonArray -> res.getAsJsonArray("list")
                        res.has("data") && res.get("data").isJsonObject && res.getAsJsonObject("data").has("list") -> res.getAsJsonObject("data").getAsJsonArray("list")
                        else -> com.google.gson.JsonArray()
                    }
                    items = arr.mapNotNull { if (it.isJsonObject) it.asJsonObject else null }
                    loading = false
                }.onFailure { error = it.message; loading = false }
        }
    }

    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,topBar = { TopAppBar(title = { Text("我的点赞（短剧）") }, navigationIcon = { IconButton(onClick = onBack) { AppIcon("arrow_back_rounded", contentDescription = "返回") } }) }) { inner ->
        when {
            loading -> Box(Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            error != null -> Box(Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.Center) { Text(error ?: "") }
            items.isEmpty() -> Box(Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.Center) { Text("暂无点赞") }
            else -> LazyColumn(Modifier.fillMaxSize().padding(inner), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(items.size) { i ->
                    val o = items[i]
                    val name = o.get("name")?.asString ?: o.get("vod_name")?.asString ?: "内容"
                    Surface(tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) { Column(Modifier.padding(14.dp)) { Text(name, fontWeight = FontWeight.SemiBold) } }
                }
            }
        }
    }
}
