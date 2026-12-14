package com.example.myandroidapp.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.myandroidapp.data.api.ApiClient
import com.example.myandroidapp.data.download.DownloadManager
import com.example.myandroidapp.data.download.DownloadTask
import com.example.myandroidapp.ui.icon.AppIcon
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadScreen(onBack: () -> Unit, onPlayLocal: (String, String) -> Unit = { _, _ -> }, onOpenDetail: (String) -> Unit = {}) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { DownloadManager.restore(context) }
    val tasks = DownloadManager.tasks
    var editMode by remember { mutableStateOf(false) }
    var showDownloadingList by remember { mutableStateOf(false) }

    val downloading = tasks.filter { it.status == "下载中" || it.status == "等待中" || it.status == "已暂停" || it.status.startsWith("失败") }
    val completed = tasks.filter { it.status == "已完成" }
    val failed = tasks.filter { it.status.startsWith("失败") }

    val completedGroups = completed.groupBy { "${it.mid}_${it.vodId}_${it.vodName}" }
    val failedGroups = failed.groupBy { "${it.mid}_${it.vodId}_${it.vodName}" }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text("下载管理", fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { AppIcon("arrow_back_rounded", contentDescription = "返回") } },
                actions = {
                    IconButton(onClick = { editMode = !editMode }) {
                        AppIcon(if (editMode) "check_rounded" else "edit_rounded", contentDescription = if (editMode) "完成" else "编辑")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        }
    ) { inner ->
        if (tasks.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.Center) {
                Text("暂无下载任务", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(Modifier.fillMaxSize().padding(inner), contentPadding = PaddingValues(bottom = 24.dp)) {
                if (downloading.isNotEmpty()) {
                    item {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 18.dp).clickable { showDownloadingList = !showDownloadingList },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("正在缓存", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                            Spacer(Modifier.weight(1f))
                            AppIcon(if (showDownloadingList) "keyboard_arrow_down_rounded" else "chevron_right_rounded", contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    item {
                        val t = downloading.first()
                        DownloadVodRow(
                            task = t,
                            subtitle = "${downloading.size} 个内容正在缓存",
                            extra = if (t.status.startsWith("失败")) t.status else null,
                            countText = null,
                            editMode = editMode,
                            onClick = { showDownloadingList = !showDownloadingList },
                            onDelete = { downloading.forEach { DownloadManager.remove(context, it.id) } }
                        )
                    }
                    if (showDownloadingList) {
                        items(downloading, key = { "d-${it.id}" }) { task ->
                            DownloadTaskRow(task = task, onOpen = { onOpenDetail(task.id) }, onPause = { DownloadManager.pause(task.id) }, onResume = { DownloadManager.resume(context, task.id) }, onDelete = { DownloadManager.remove(context, task.id) })
                        }
                    }
                    item { HorizontalDivider(modifier = Modifier.padding(vertical = 18.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)) }
                }

                item {
                    Text("已缓存内容", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(start = 16.dp, bottom = 8.dp))
                }
                if (completedGroups.isEmpty()) {
                    item { Text("暂无已缓存内容", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) }
                } else {
                    items(completedGroups.values.toList(), key = { g -> "c-${g.first().mid}-${g.first().vodId}-${g.first().vodName}" }) { group ->
                        val first = group.first()
                        DownloadVodRow(
                            task = first,
                            subtitle = groupTotalSizeText(group),
                            extra = null,
                            countText = "${first.moduleLabel()} · 共${group.size}${if (first.isVideoType()) "集" else "章"}",
                            editMode = editMode,
                            onClick = {
                                if (!editMode) {
                                    val f = group.firstOrNull()
                                    if (f != null) onOpenDetail(f.id)
                                }
                            },
                            onDelete = { group.forEach { DownloadManager.remove(context, it.id) } }
                        )
                    }
                }

                if (failedGroups.isNotEmpty()) {
                    item {
                        Text("下载失败", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(start = 16.dp, top = 10.dp, bottom = 8.dp))
                    }
                    items(failedGroups.values.toList(), key = { g -> "f-${g.first().mid}-${g.first().vodId}-${g.first().vodName}" }) { group ->
                        val first = group.first()
                        DownloadVodRow(
                            task = first,
                            subtitle = "失败 ${group.size} 个任务",
                            extra = first.status,
                            countText = first.moduleLabel(),
                            editMode = editMode,
                            onClick = { onOpenDetail(first.id) },
                            onDelete = { group.forEach { DownloadManager.remove(context, it.id) } }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DownloadVodRow(
    task: DownloadTask,
    subtitle: String,
    extra: String?,
    countText: String?,
    editMode: Boolean,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp).clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.width(70.dp).height(110.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
            val pic = task.vodPic
            if (pic.isNotBlank()) {
                AsyncImage(model = ApiClient.resolveUrl(pic), contentDescription = task.vodName, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    AppIcon(if (task.mid == 2) "menu_book_rounded" else if (task.mid == 12) "photo_library_outlined" else "movie_rounded", contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(task.vodName.ifBlank { task.title }, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!extra.isNullOrBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(extra, fontSize = 12.sp, color = MaterialTheme.colorScheme.error, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(18.dp))
            if (!countText.isNullOrBlank()) {
                Text(countText, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (editMode) {
            TextButton(onClick = onDelete) { Text("删除", color = MaterialTheme.colorScheme.error) }
        } else {
            AppIcon("chevron_right_rounded", contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun DownloadTaskRow(task: DownloadTask, onOpen: () -> Unit, onPause: () -> Unit, onResume: () -> Unit, onDelete: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).clickable(onClick = onOpen)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(task.title, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(2.dp))
                Text(task.status, fontSize = 12.sp, color = if (task.status.startsWith("失败")) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (task.status == "下载中") TextButton(onClick = onPause) { Text("暂停") }
            else if (task.status == "已暂停" || task.status.startsWith("失败")) TextButton(onClick = onResume) { Text("继续") }
            TextButton(onClick = onDelete) { Text("删除") }
        }
        LinearProgressIndicator(progress = { (task.progress / 100f).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(4.dp))
    }
}

private fun groupTotalSizeText(tasks: List<DownloadTask>): String {
    var bytes = 0L
    for (t in tasks) {
        val p = t.filePath ?: continue
        val f = File(p)
        bytes += if (f.isDirectory) (f.walkTopDown().filter { it.isFile }.sumOf { it.length() }) else f.length()
    }
    if (bytes <= 0L) return "已缓存 ${tasks.size} 个文件"
    val mb = bytes / 1024.0 / 1024.0
    return if (mb >= 1024) String.format("%.2f GB", mb / 1024.0) else String.format("%.1f MB", mb)
}
