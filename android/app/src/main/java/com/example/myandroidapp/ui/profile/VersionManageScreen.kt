package com.example.myandroidapp.ui.profile

import com.example.myandroidapp.ui.icon.AppIcon
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.myandroidapp.data.api.ApiClient
import com.example.myandroidapp.data.session.SessionManager

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VersionManageScreen(onBack: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var loading by remember { mutableStateOf(true) }
    var current by remember { mutableStateOf("") }
    var latest by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        runCatching {
            val pm = context.packageManager
            val pInfo = pm.getPackageInfo(context.packageName, 0)
            current = pInfo.versionName ?: ""
            val res = ApiClient.api.getAppVersion()
            val data = if (res.has("data") && res.get("data").isJsonObject) res.getAsJsonObject("data") else res
            latest = data.get("version")?.asString ?: data.get("version_name")?.asString ?: ""
            url = data.get("url")?.asString ?: data.get("download_url")?.asString ?: ""
            msg = data.get("msg")?.asString ?: ""
        }
        loading = false
    }

    Scaffold(containerColor = androidx.compose.ui.graphics.Color.Transparent, topBar = { TopAppBar(title = { Text("版本管理") }, navigationIcon = { IconButton(onClick = onBack) { AppIcon("arrow_back_rounded", contentDescription = "返回") } }) }) { inner ->
        Column(Modifier.fillMaxSize().padding(inner).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (loading) CircularProgressIndicator()
            Text("当前版本：${current.ifBlank { "-" }}")
            Text("最新版本：${latest.ifBlank { "-" }}")
            if (msg.isNotBlank()) Text(msg)
            val hasUpdate = latest.isNotBlank() && current.isNotBlank() && latest != current
            Text(if (hasUpdate) "发现新版本" else "已是最新版本", color = if (hasUpdate) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            if (url.isNotBlank()) {
                Button(onClick = {
                    runCatching {
                        context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url)))
                    }
                }) { Text("下载更新") }
            }
        }
    }
}
