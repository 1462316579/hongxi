package com.example.myandroidapp.ui.profile

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.myandroidapp.data.download.DownloadManager
import com.example.myandroidapp.ui.icon.AppIcon
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadScreen(onBack: () -> Unit, onPlayLocal: (String, String) -> Unit = { _, _ -> }, onOpenDetail: (String) -> Unit = {}) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { DownloadManager.restore(context) }
    val tasks = DownloadManager.tasks
    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        topBar = { TopAppBar(title = { Text("我的下载") }, navigationIcon = { IconButton(onClick = onBack) { AppIcon("arrow_back_rounded", contentDescription = "返回") } }, colors = TopAppBarDefaults.topAppBarColors(containerColor = androidx.compose.ui.graphics.Color.Transparent)) }
    ) { inner ->
        if (tasks.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.Center) {
                Text("暂无下载任务\n（视频详情/小说/漫画可下载）", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(Modifier.fillMaxSize().padding(inner), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(tasks, key = { it.id }) { task ->
                    Surface(tonalElevation = 1.dp, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth().clickable { onOpenDetail(task.id) }) {
                        Column(Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(task.title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                                IconButton(onClick = { DownloadManager.remove(context, task.id) }) { AppIcon("delete_outline", contentDescription = "删除") }
                            }
                            Text("${typeLabel(task.type)} · ${task.status}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(8.dp))
                            LinearProgressIndicator(progress = { (task.progress / 100f).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.height(4.dp))
                            Text(if (task.total > 0 && task.type != "file") "进度：${task.progress}% (${task.done}/${task.total})" else "进度：${task.progress}%", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                TextButton(onClick = { onOpenDetail(task.id) }) { Text("详情") }
                                if (task.status == "下载中") {
                                    TextButton(onClick = { DownloadManager.pause(task.id) }) { Text("暂停") }
                                } else if (task.status == "已暂停" || task.status.startsWith("失败")) {
                                    TextButton(onClick = { DownloadManager.resume(context, task.id) }) { Text("继续") }
                                }
                                val path = task.filePath
                                if (!path.isNullOrBlank() && task.status == "已完成") {
                                    if (task.type == "video") {
                                        TextButton(onClick = { onPlayLocal(path, task.title) }) { Text("播放") }
                                    }
                                    TextButton(onClick = { openPath(context, path, task.type) }) { Text("打开") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun typeLabel(type: String) = when (type) { "novel" -> "小说"; "comic" -> "漫画"; else -> "视频" }

private fun openPath(context: android.content.Context, path: String, type: String) {
    runCatching {
        val f = File(path)
        val uri = if (f.isDirectory) null else FileProvider.getUriForFile(context, context.packageName + ".fileprovider", f)
        if (uri != null) {
            val mime = when {
                type == "novel" -> "text/plain"
                type == "comic" -> "image/*"
                path.endsWith(".ts", true) || path.endsWith(".mp4", true) || path.endsWith(".mkv", true) -> "video/*"
                else -> "*/*"
            }
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mime)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(intent)
        } else {
            // directory
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(Uri.parse(f.absolutePath), "*/*")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }
}
