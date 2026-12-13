package com.example.myandroidapp.ui.home

import com.example.myandroidapp.ui.icon.AppIcon
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.myandroidapp.data.api.ApiClient
import com.google.gson.JsonObject
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleScreen(onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        scope.launch {
            runCatching { ApiClient.api.getSchedule() }
                .onSuccess { res ->
                    val arr = when {
                        res.has("list") && res.get("list").isJsonArray -> res.getAsJsonArray("list")
                        res.has("data") && res.get("data").isJsonArray -> res.getAsJsonArray("data")
                        else -> com.google.gson.JsonArray()
                    }
                    items = arr.mapNotNull { if (it.isJsonObject) it.asJsonObject else null }
                    loading = false
                }.onFailure { error = it.message; loading = false }
        }
    }

    Scaffold(topBar = { TopAppBar(title = { Text("排期") }, navigationIcon = { IconButton(onClick = onBack) { AppIcon("arrow_back_rounded", contentDescription = "返回") } }) }) { inner ->
        when {
            loading -> Box(Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            error != null -> Box(Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.Center) { Text(error ?: "加载失败") }
            items.isEmpty() -> Box(Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.Center) { Text("暂无排期") }
            else -> LazyColumn(Modifier.fillMaxSize().padding(inner), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(items.size) { i ->
                    val o = items[i]
                    val name = o.get("name")?.asString ?: o.get("title")?.asString ?: "节目"
                    val time = o.get("time")?.asString ?: o.get("start_time")?.asString ?: ""
                    Surface(tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) { Column(Modifier.padding(14.dp)) { Text(name); if (time.isNotBlank()) Text(time, style = MaterialTheme.typography.bodySmall) } }
                }
            }
        }
    }
}
