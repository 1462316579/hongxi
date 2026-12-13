package com.example.myandroidapp.ui.profile

import com.example.myandroidapp.ui.icon.AppIcon
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.myandroidapp.BuildConfig
import com.example.myandroidapp.data.api.ApiClient
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var checking by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf<String?>(null) }
    var downloadUrl by remember { mutableStateOf<String?>(null) }

    fun checkVersion() {
        scope.launch {
            checking = true
            msg = null
            downloadUrl = null
            runCatching {
                val res = runCatching { ApiClient.api.getAppVersion() }.getOrElse { ApiClient.api.getAppConfig() }
                val data = when {
                    res.has("data") && res.get("data").isJsonObject -> res.getAsJsonObject("data")
                    else -> res
                }
                val latestVersion = data.get("version_name")?.asString
                    ?: data.get("version")?.asString
                    ?: data.get("latest_version")?.asString
                    ?: ""
                val url = data.get("download_url")?.asString
                    ?: data.get("apk_url")?.asString
                    ?: data.get("url")?.asString
                    ?: ""
                val note = data.get("content")?.asString
                    ?: data.get("desc")?.asString
                    ?: data.get("update_log")?.asString
                    ?: ""
                Triple(latestVersion, url, note)
            }.onSuccess { (latest, url, note) ->
                downloadUrl = url.ifBlank { null }
                msg = when {
                    latest.isBlank() -> "已获取服务端信息，但未返回版本号"
                    latest == BuildConfig.VERSION_NAME -> "当前已是最新版本（$latest）"
                    else -> "发现新版本：$latest（当前 ${BuildConfig.VERSION_NAME}）${if (note.isNotBlank()) "\n$note" else ""}"
                }
                checking = false
            }.onFailure {
                msg = "检查失败：${it.message}"
                checking = false
            }
        }
    }

    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,topBar = { TopAppBar(title = { Text("关于 / 版本") }, navigationIcon = { IconButton(onClick = onBack) { AppIcon("arrow_back_rounded", contentDescription = "返回") } }) }) { inner ->
        Column(Modifier.fillMaxSize().padding(inner).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("宏曦影视", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text("版本名：${BuildConfig.VERSION_NAME}")
            Text("版本号：${BuildConfig.VERSION_CODE}")
            Text("基于 maccms-go API 的原生 Android 客户端（Jetpack Compose）。")
            Spacer(Modifier.height(8.dp))
            Button(onClick = { if (!checking) checkVersion() }, enabled = !checking) {
                Text(if (checking) "检查中..." else "检查在线更新")
            }
            if (msg != null) Text(msg!!)
            if (!downloadUrl.isNullOrBlank()) {
                OutlinedButton(onClick = {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(downloadUrl))) }
                }) { Text("打开下载链接") }
            }
        }
    }
}
