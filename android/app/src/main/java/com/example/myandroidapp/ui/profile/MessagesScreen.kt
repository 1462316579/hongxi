package com.example.myandroidapp.ui.profile

import com.example.myandroidapp.ui.icon.AppIcon
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.myandroidapp.data.repository.UserRepository
import com.example.myandroidapp.data.session.SessionManager
import com.google.gson.JsonObject

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessagesScreen(onBack: () -> Unit) {
    val repo = remember { UserRepository() }
    var items by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        if (!SessionManager.isLoggedIn) { loading = false; error = "请先登录后查看消息"; return@LaunchedEffect }
        runCatching { repo.fetchMessages() }
            .onSuccess { items = it; loading = false }
            .onFailure { error = it.message; loading = false }
    }

    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,topBar = { TopAppBar(title = { Text("消息中心") }, navigationIcon = { IconButton(onClick = onBack) { AppIcon("arrow_back_rounded", contentDescription = "返回") } }) }) { inner ->
        when {
            loading -> Box(Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            error != null -> Box(Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.Center) { Text(error ?: "", color = MaterialTheme.colorScheme.error) }
            items.isEmpty() -> Box(Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.Center) { Text("暂无消息") }
            else -> LazyColumn(Modifier.fillMaxSize().padding(inner), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(items.size) { i ->
                    val obj = items[i]
                    val title = obj.get("title")?.asString ?: obj.get("msg_title")?.asString ?: "消息"
                    val content = obj.get("content")?.asString ?: obj.get("msg_content")?.asString ?: ""
                    Surface(tonalElevation = 1.dp, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp)) {
                            Text(title, fontWeight = FontWeight.SemiBold)
                            if (content.isNotBlank()) { Spacer(Modifier.height(4.dp)); Text(content, style = MaterialTheme.typography.bodySmall) }
                        }
                    }
                }
            }
        }
    }
}
