package com.example.myandroidapp.data.download

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File

data class DownloadTask(
    val id: String,
    val title: String,
    val url: String,
    var progress: Int = 0,
    var status: String = "等待中", // 等待中/下载中/已完成/失败
    var filePath: String? = null,
)

object DownloadManager {
    val tasks = mutableStateListOf<DownloadTask>()
    private val client = OkHttpClient()

    fun enqueue(context: Context, title: String, url: String) {
        if (url.isBlank()) return
        val existing = tasks.find { it.url == url }
        if (existing != null) {
            if (existing.status.startsWith("失败")) {
                tasks.remove(existing)
            } else {
                return
            }
        }
        val task = DownloadTask(id = System.currentTimeMillis().toString(), title = title, url = url)
        tasks.add(0, task)
        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                update(task.id, status = "下载中", progress = 0)
                val dir = File(context.getExternalFilesDir(null), "downloads").apply { mkdirs() }
                val name = "${title.replace(Regex("[^a-zA-Z0-9\\u4e00-\\u9fa5._-]"), "_")}_${task.id}.mp4"
                val finalFile = File(dir, name)
                val partFile = File(dir, "$name.part")
                val downloaded = if (partFile.exists()) partFile.length() else 0L

                val reqBuilder = Request.Builder().url(url)
                if (downloaded > 0) reqBuilder.addHeader("Range", "bytes=$downloaded-")
                val req = reqBuilder.build()

                client.newCall(req).execute().use { resp ->
                    if (!(resp.isSuccessful || resp.code == 206)) error("HTTP ${resp.code}")
                    val body = resp.body ?: error("空响应")
                    val isPartial = resp.code == 206
                    val append = isPartial && downloaded > 0
                    val total = body.contentLength().let { if (it > 0 && append) it + downloaded else it }

                    java.io.FileOutputStream(partFile, append).use { out ->
                        val buf = ByteArray(8 * 1024)
                        var read: Int
                        var copied = if (append) downloaded else 0L
                        val input = body.byteStream()
                        while (input.read(buf).also { read = it } != -1) {
                            out.write(buf, 0, read)
                            copied += read
                            if (total > 0) {
                                val p = ((copied * 100) / total).toInt().coerceIn(0, 100)
                                update(task.id, progress = p, status = "下载中")
                            }
                        }
                    }
                    if (finalFile.exists()) finalFile.delete()
                    partFile.renameTo(finalFile)
                    update(task.id, progress = 100, status = "已完成", filePath = finalFile.absolutePath)
                }
            }.onFailure {
                update(task.id, status = "失败：${it.message}")
            }
        }
    }

    fun remove(id: String) {
        val idx = tasks.indexOfFirst { it.id == id }
        if (idx >= 0) {
            val t = tasks[idx]
            t.filePath?.let { runCatching { File(it).delete() } }
            tasks.removeAt(idx)
        }
    }

    private fun update(id: String, progress: Int? = null, status: String? = null, filePath: String? = null) {
        val idx = tasks.indexOfFirst { it.id == id }
        if (idx < 0) return
        val old = tasks[idx]
        tasks[idx] = old.copy(
            progress = progress ?: old.progress,
            status = status ?: old.status,
            filePath = filePath ?: old.filePath,
        )
    }
}
