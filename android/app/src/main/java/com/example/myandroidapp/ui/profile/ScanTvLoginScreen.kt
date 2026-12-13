package com.example.myandroidapp.ui.profile

import com.example.myandroidapp.ui.icon.AppIcon
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.myandroidapp.data.repository.UserRepository
import com.example.myandroidapp.data.session.SessionManager
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScanTvLoginScreen(onBack: () -> Unit) {
    val repo = remember { UserRepository() }
    val scope = rememberCoroutineScope()
    var ticket by remember { mutableStateOf("") }
    var status by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    var scanning by remember { mutableStateOf(true) }

    fun extractTicket(raw: String): String {
        val s = raw.trim()
        if (s.isBlank()) return ""
        val m = Regex("""[?&]ticket=([^&\s]+)""").find(s)
        if (m != null) return m.groupValues[1]
        return s
    }

    fun confirm(t: String) {
        val tk = extractTicket(t)
        if (tk.isBlank()) { status = "未识别到 ticket"; return }
        loading = true
        status = "确认中..."
        scope.launch {
            runCatching { repo.confirmTvTicket(tk) }
                .onSuccess { status = "已确认 TV 登录"; loading = false }
                .onFailure { status = it.message ?: "确认失败"; loading = false }
        }
    }

    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,topBar = {
        TopAppBar(
            title = { Text("扫码登录 TV") },
            navigationIcon = { IconButton(onClick = onBack) { AppIcon("arrow_back_rounded", contentDescription = "返回") } },
            actions = {
                TextButton(onClick = { scanning = !scanning }) { Text(if (scanning) "手动输入" else "扫码") }
            }
        )
    }) { inner ->
        Column(Modifier.fillMaxSize().padding(inner).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (!SessionManager.isLoggedIn) {
                Text("请先登录后再使用扫码登录 TV", color = MaterialTheme.colorScheme.error)
                return@Column
            }

            if (scanning) {
                Text("对准电视端二维码进行扫描（MLKit + CameraX）")
                Box(Modifier.fillMaxWidth().height(320.dp)) {
                    QrScannerView(
                        modifier = Modifier.fillMaxSize(),
                        onScanned = { value ->
                            scanning = false
                            ticket = value
                            status = "已识别二维码，正在确认..."
                            confirm(value)
                        }
                    )
                }
            }

            OutlinedTextField(ticket, { ticket = it }, label = { Text("二维码内容 / ticket") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
            if (status != null) Text(status ?: "")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = {
                    val t = extractTicket(ticket)
                    if (t.isBlank()) { status = "请输入 ticket"; return@OutlinedButton }
                    loading = true; status = "查询中..."
                    scope.launch {
                        runCatching { repo.queryTvTicket(t) }
                            .onSuccess { status = "票据有效：${it.get("msg")?.asString ?: "可确认登录"}"; loading = false }
                            .onFailure { status = it.message ?: "票据无效"; loading = false }
                    }
                }, enabled = !loading) { Text("检查票据") }
                Button(onClick = { confirm(ticket) }, enabled = !loading) { Text(if (loading) "处理中..." else "确认登录") }
            }
        }
    }
}
