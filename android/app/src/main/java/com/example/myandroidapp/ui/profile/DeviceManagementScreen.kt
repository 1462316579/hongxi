package com.example.myandroidapp.ui.profile

import com.example.myandroidapp.ui.icon.AppIcon
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.myandroidapp.data.api.ApiClient
import com.example.myandroidapp.data.session.SessionManager
import com.google.gson.JsonObject
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeviceManagementScreen(onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var msg by remember { mutableStateOf<String?>(null) }

    fun load() {
        scope.launch {
            loading = true
            runCatching { ApiClient.api.getDevices() }
                .onSuccess { res ->
                    val arr = when {
                        res.has("list") && res.get("list").isJsonArray -> res.getAsJsonArray("list")
                        res.has("data") && res.get("data").isJsonArray -> res.getAsJsonArray("data")
                        res.has("data") && res.get("data").isJsonObject && res.getAsJsonObject("data").has("list") -> res.getAsJsonObject("data").getAsJsonArray("list")
                        else -> com.google.gson.JsonArray()
                    }
                    items = arr.mapNotNull { if (it.isJsonObject) it.asJsonObject else null }
                    loading = false
                }.onFailure { msg = it.message; loading = false }
        }
    }

    LaunchedEffect(Unit) {
        if (!SessionManager.isLoggedIn) { msg = "请先登录"; loading = false } else load()
    }

    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,topBar = { TopAppBar(title = { Text("登录设备管理") }, navigationIcon = { IconButton(onClick = onBack) { AppIcon("arrow_back_rounded", contentDescription = "返回") } }) }) { inner ->
        Column(Modifier.fillMaxSize().padding(inner).padding(16.dp)) {
            if (msg != null) Text(msg ?: "")
            if (loading) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            else LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(items.size) { i ->
                    val o = items[i]
                    val name = o.get("device_name")?.asString ?: o.get("name")?.asString ?: "设备"
                    val id = o.get("id")?.asInt ?: 0
                    Surface(tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(name, modifier = Modifier.weight(1f))
                            TextButton(onClick = {
                                scope.launch {
                                    runCatching { ApiClient.api.deleteDevice(mapOf("id" to id)) }
                                        .onSuccess { msg = it.get("msg")?.asString ?: "已删除"; load() }
                                        .onFailure { msg = it.message ?: "删除失败" }
                                }
                            }) { Text("删除") }
                        }
                    }
                }
            }
        }
    }
}
