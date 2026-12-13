package com.example.myandroidapp.ui.profile

import com.example.myandroidapp.ui.icon.AppIcon
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.myandroidapp.data.download.DownloadManager

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadDetailScreen(taskId: String, onBack: () -> Unit, onPlay: (String, String) -> Unit) {
    val tasks = DownloadManager.tasks
    val task = tasks.find { it.id == taskId }
    val context = androidx.compose.ui.platform.LocalContext.current

    Scaffold(containerColor = androidx.compose.ui.graphics.Color.Transparent, topBar = { TopAppBar(title = { Text("下载详情") }, navigationIcon = { IconButton(onClick = onBack) { AppIcon("arrow_back_rounded", contentDescription = "返回") } }) }) { inner ->
        Column(Modifier.fillMaxSize().padding(inner).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (task == null) {
                Text("未找到下载任务")
            } else {
                Text(task.title, style = MaterialTheme.typography.titleMedium)
                Text("状态：${task.status}")
                LinearProgressIndicator(progress = { (task.progress / 100f).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                Text("进度：${task.progress}%")
                Text("保存路径：${task.filePath ?: "-"}", style = MaterialTheme.typography.bodySmall)
                Text("源地址：${task.url}", style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (task.status == "已完成" && !task.filePath.isNullOrBlank()) {
                        Button(onClick = { onPlay(task.filePath!!, task.title) }) { Text("播放") }
                        OutlinedButton(onClick = {
                            runCatching {
                                val uri = androidx.core.content.FileProvider.getUriForFile(context, context.packageName + ".fileprovider", java.io.File(task.filePath!!))
                                val intent = android.content.Intent(android.content.Intent.ACTION_VIEW).setDataAndType(uri, "video/*").addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                context.startActivity(intent)
                            }
                        }) { Text("外部打开") }
                    }
                }
            }
        }
    }
}
