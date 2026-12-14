package com.example.myandroidapp.ui.profile

import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.myandroidapp.data.download.DownloadManager
import com.example.myandroidapp.ui.icon.AppIcon
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadDetailScreen(taskId: String, onBack: () -> Unit, onPlay: (String, String) -> Unit) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { DownloadManager.restore(context) }
    val tasks = DownloadManager.tasks
    val task = tasks.find { it.id == taskId }

    Scaffold(containerColor = androidx.compose.ui.graphics.Color.Transparent, topBar = { TopAppBar(title = { Text("下载详情") }, navigationIcon = { IconButton(onClick = onBack) { AppIcon("arrow_back_rounded", contentDescription = "返回") } }, colors = TopAppBarDefaults.topAppBarColors(containerColor = androidx.compose.ui.graphics.Color.Transparent)) }) { inner ->
        Column(Modifier.fillMaxSize().padding(inner).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (task == null) {
                Text("未找到下载任务")
            } else {
                Text(task.title, style = MaterialTheme.typography.titleMedium)
                Text("类型：${when (task.type) { "novel" -> "小说"; "comic" -> "漫画"; else -> "视频" }}")
                Text("状态：${task.status}")
                LinearProgressIndicator(progress = { (task.progress / 100f).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                Text("进度：${task.progress}%" + if (task.total > 0) " (${task.done}/${task.total})" else "")
                Text("保存路径：${task.filePath ?: "-"}", style = MaterialTheme.typography.bodySmall)
                Text("源地址：${task.url}", style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (task.status == "下载中") {
                        OutlinedButton(onClick = { DownloadManager.pause(task.id) }) { Text("暂停") }
                    } else if (task.status == "已暂停" || task.status.startsWith("失败")) {
                        Button(onClick = { DownloadManager.resume(context, task.id) }) { Text("继续") }
                    }
                    if (task.status == "已完成" && !task.filePath.isNullOrBlank()) {
                        if (task.type == "video") {
                            Button(onClick = { onPlay(task.filePath!!, task.title) }) { Text("播放") }
                        }
                        OutlinedButton(onClick = {
                            runCatching {
                                val f = File(task.filePath!!)
                                val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", f)
                                val mime = when (task.type) { "novel" -> "text/plain"; "comic" -> "image/*"; else -> "video/*" }
                                val intent = Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                context.startActivity(intent)
                            }
                        }) { Text("打开") }
                    }
                }
            }
        }
    }
}
