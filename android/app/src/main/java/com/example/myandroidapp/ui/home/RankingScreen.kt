package com.example.myandroidapp.ui.home

import com.example.myandroidapp.ui.icon.AppIcon
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.myandroidapp.data.api.ApiClient
import com.example.myandroidapp.data.model.VideoItem
import com.google.gson.Gson
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RankingScreen(onBack: () -> Unit) {
    val api = remember { ApiClient.api }
    val gson = remember { Gson() }
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        scope.launch {
            runCatching {
                val res = api.getRank("day")
                val arr = when {
                    res.has("list") && res.get("list").isJsonArray -> res.getAsJsonArray("list")
                    res.has("data") && res.get("data").isJsonArray -> res.getAsJsonArray("data")
                    res.has("data") && res.get("data").isJsonObject && res.getAsJsonObject("data").has("list") -> res.getAsJsonObject("data").getAsJsonArray("list")
                    else -> com.google.gson.JsonArray()
                }
                items = arr.mapNotNull { runCatching { gson.fromJson(it, VideoItem::class.java) }.getOrNull() }.filter { it.vodId > 0 }
            }.onFailure { error = it.message }
            loading = false
        }
    }

    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,topBar = { TopAppBar(title = { Text("排行榜") }, navigationIcon = { IconButton(onClick = onBack) { AppIcon("arrow_back_rounded", contentDescription = "返回") } }) }) { inner ->
        when {
            loading -> Box(Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            error != null -> Box(Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.Center) { Text(error ?: "加载失败") }
            else -> LazyColumn(Modifier.fillMaxSize().padding(inner), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(items, key = { it.vodId }) { item -> Text("${item.vodName}  ${item.vodRemarks}") }
            }
        }
    }
}
