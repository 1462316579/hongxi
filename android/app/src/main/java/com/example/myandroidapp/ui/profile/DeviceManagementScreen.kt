package com.example.myandroidapp.ui.profile

import com.example.myandroidapp.ui.icon.AppIcon
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myandroidapp.data.api.ApiClient
import com.example.myandroidapp.data.session.SessionManager
import com.google.gson.JsonObject
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeviceManagementScreen(onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var msg by remember { mutableStateOf<String?>(null) }
    var showDeleteOthersConfirm by remember { mutableStateOf(false) }

    fun load() {
        scope.launch {
            loading = true
            error = null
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
                }.onFailure { e -> error = e.message ?: "加载失败"; loading = false }
        }
    }

    fun deleteDevice(id: Int) {
        if (id <= 0) return
        scope.launch {
            runCatching { ApiClient.api.deleteDevice(mapOf("id" to id)) }
                .onSuccess { msg = it.get("msg")?.asString ?: "已删除"; load() }
                .onFailure { e -> msg = e.message ?: "删除失败" }
        }
    }

    fun deleteOthers() {
        scope.launch {
            // best-effort: try dedicated endpoint name if backend supports it, fallback to deleting non-current one by one
            val others = items.filter { !it.isCurrentDevice() }
            var ok = true
            for (d in others) {
                val id = d.int("id")
                if (id <= 0) continue
                val r = runCatching { ApiClient.api.deleteDevice(mapOf("id" to id)) }
                if (r.isFailure) ok = false
            }
            msg = if (ok) "已删除其他设备" else "部分设备删除失败"
            load()
        }
    }

    LaunchedEffect(Unit) {
        if (!SessionManager.isLoggedIn) { error = "请先登录"; loading = false } else load()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { Text("登录设备管理", fontWeight = FontWeight.Bold, fontSize = 18.sp) } },
                navigationIcon = { IconButton(onClick = onBack) { AppIcon("arrow_back_rounded", contentDescription = "返回") } },
                actions = {
                    TextButton(onClick = { showDeleteOthersConfirm = true }, enabled = items.count { !it.isCurrentDevice() } > 0) {
                        Text("删除其他")
                    }
                }
            )
        }
    ) { inner ->
        when {
            loading -> Box(Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            error != null -> Box(Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(error ?: "加载失败")
                    Spacer(Modifier.height(12.dp))
                    TextButton(onClick = { load() }) { Text("重试") }
                }
            }
            items.isEmpty() -> Box(Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.Center) { Text("暂无设备记录") }
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(inner),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(items, key = { it.int("id").takeIf { id -> id > 0 } ?: it.hashCode() }) { d ->
                    val isCurrent = d.isCurrentDevice()
                    val name = d.str("device_name").ifBlank { d.str("name").ifBlank { "未知设备" } }
                    val ip = d.str("login_ip").ifBlank { d.str("ip") }
                    val time = formatDeviceTime(d.long("last_active_time").takeIf { it > 0 } ?: d.long("created_at"))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp,
                        shadowElevation = 0.dp,
                        modifier = Modifier.fillMaxWidth().border(1.dp, if (isCurrent) Color(0xFFBFDBFE) else MaterialTheme.colorScheme.outline.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                    ) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            AppIcon("phone_android_rounded", contentDescription = null, tint = if (isCurrent) Color(0xFF2F7DF6) else MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                                    if (isCurrent) {
                                        Spacer(Modifier.width(6.dp))
                                        Box(Modifier.background(Color(0xFFEFF6FF), RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 2.dp)) {
                                            Text("当前设备", fontSize = 11.sp, color = Color(0xFF2F7DF6))
                                        }
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(listOf(ip, time).filter { it.isNotBlank() }.joinToString("  "), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (!isCurrent) {
                                TextButton(onClick = { deleteDevice(d.int("id")) }) { Text("删除") }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDeleteOthersConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteOthersConfirm = false },
            title = { Text("删除其他设备") },
            text = { Text("将删除除当前设备外的所有登录设备，确认继续？") },
            confirmButton = {
                TextButton(onClick = { showDeleteOthersConfirm = false; deleteOthers() }) { Text("确认") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteOthersConfirm = false }) { Text("取消") }
            }
        )
    }

    msg?.let { m ->
        AlertDialog(onDismissRequest = { msg = null }, confirmButton = { TextButton(onClick = { msg = null }) { Text("知道了") } }, text = { Text(m) })
    }
}

private fun JsonObject.isCurrentDevice(): Boolean {
    val v = get("is_current") ?: get("current") ?: return false
    return when {
        v.isJsonNull -> false
        v.isJsonPrimitive && v.asJsonPrimitive.isBoolean -> v.asBoolean
        v.isJsonPrimitive && v.asJsonPrimitive.isNumber -> v.asInt == 1
        v.isJsonPrimitive -> v.asString == "1" || v.asString.equals("true", true)
        else -> false
    }
}

private fun JsonObject.str(key: String): String = get(key)?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
private fun JsonObject.int(key: String): Int = get(key)?.takeIf { !it.isJsonNull }?.let { runCatching { it.asInt }.getOrNull() ?: runCatching { it.asString.toInt() }.getOrNull() } ?: 0
private fun JsonObject.long(key: String): Long = get(key)?.takeIf { !it.isJsonNull }?.let { runCatching { it.asLong }.getOrNull() ?: runCatching { it.asString.toLong() }.getOrNull() } ?: 0L

private fun formatDeviceTime(ts: Long): String {
    if (ts <= 0) return "-"
    val ms = if (ts < 10_000_000_000L) ts * 1000 else ts
    return runCatching { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(ms)) }.getOrDefault("-")
}
