package com.example.myandroidapp.ui.profile

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myandroidapp.ui.icon.AppIcon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenAccountSecurity: () -> Unit = {},
    onOpenChangePassword: () -> Unit = {},
    onOpenDeviceManagement: () -> Unit = {},
    onOpenVersionManage: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var cacheSize by remember { mutableStateOf("计算中...") }
    var msg by remember { mutableStateOf<String?>(null) }
    val versionName = remember {
        runCatching {
            val pInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            pInfo.versionName ?: "1.0.0"
        }.getOrDefault("1.0.0")
    }

    fun formatSize(bytes: Long): String {
        if (bytes < 1024) return "${bytes}B"
        if (bytes < 1024 * 1024) return String.format("%.1fKB", bytes / 1024.0)
        if (bytes < 1024 * 1024 * 1024) return String.format("%.1fMB", bytes / 1024.0 / 1024.0)
        return String.format("%.2fGB", bytes / 1024.0 / 1024.0 / 1024.0)
    }

    fun dirSize(dir: File): Long {
        if (!dir.exists()) return 0L
        var total = 0L
        dir.walkTopDown().forEach { f -> if (f.isFile) total += runCatching { f.length() }.getOrDefault(0L) }
        return total
    }

    fun loadCacheSize() {
        scope.launch {
            val total = withContext(Dispatchers.IO) {
                var t = 0L
                t += dirSize(context.cacheDir)
                runCatching { context.externalCacheDir?.let { t += dirSize(it) } }
                t
            }
            cacheSize = formatSize(total)
        }
    }

    fun clearCache() {
        scope.launch {
            withContext(Dispatchers.IO) {
                fun clearDir(dir: File?) {
                    if (dir == null || !dir.exists()) return
                    dir.listFiles()?.forEach { runCatching { it.deleteRecursively() } }
                }
                clearDir(context.cacheDir)
                clearDir(context.externalCacheDir)
            }
            loadCacheSize()
            msg = "缓存已清除"
        }
    }

    LaunchedEffect(Unit) { loadCacheSize() }

    Scaffold(containerColor = androidx.compose.ui.graphics.Color.Transparent, topBar = {
        TopAppBar(
            title = { Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { Text("设置", fontWeight = FontWeight.Bold) } },
            navigationIcon = { IconButton(onClick = onBack) { AppIcon("arrow_back_rounded", contentDescription = "返回") } },
            actions = { Spacer(Modifier.width(44.dp)) },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
        )
    }) { inner ->
        Column(Modifier.fillMaxSize().padding(inner)) {
            Spacer(Modifier.height(12.dp))
            Surface(color = MaterialTheme.colorScheme.surface.copy(alpha = 0.0f)) {
                Column {
                    SettingsItem(title = "账户与安全", onClick = onOpenAccountSecurity)
                    HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                    SettingsItem(title = "修改密码", onClick = onOpenChangePassword)
                    HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                    SettingsItem(title = "登录设备管理", onClick = onOpenDeviceManagement)
                    HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                    SettingsItem(title = "清除缓存", onClick = { clearCache() }, trailing = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(cacheSize, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.width(6.dp))
                            AppIcon("chevron_right_rounded", contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, size = 20.sp)
                        }
                    })
                    HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                    SettingsItem(title = "版本管理", onClick = onOpenVersionManage, trailing = {
                        Text(versionName, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    })
                }
            }
        }
    }

    msg?.let { m -> AlertDialog(onDismissRequest = { msg = null }, confirmButton = { TextButton(onClick = { msg = null }) { Text("知道了") } }, text = { Text(m) }) }
}

@Composable
private fun SettingsItem(title: String, onClick: (() -> Unit)? = null, trailing: @Composable (() -> Unit)? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clickable(enabled = onClick != null) { onClick?.invoke() }
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.weight(1f))
        if (trailing != null) trailing()
        else if (onClick != null) AppIcon("chevron_right_rounded", contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, size = 20.sp)
    }
}
