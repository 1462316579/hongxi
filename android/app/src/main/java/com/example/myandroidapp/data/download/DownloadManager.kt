package com.example.myandroidapp.data.download

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.*
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap

data class DownloadTask(
    val id: String,
    val title: String,
    val url: String,
    val type: String = "video", // video/novel/comic/file
    var progress: Int = 0,
    var status: String = "等待中", // 等待中/下载中/已暂停/已完成/失败
    var filePath: String? = null,
    var localFiles: List<String> = emptyList(), // comic images / multi files
    var total: Int = 0,
    var done: Int = 0,
)

object DownloadManager {
    val tasks = mutableStateListOf<DownloadTask>()
    private val client = OkHttpClient.Builder()
        .followRedirects(true)
        .followSslRedirects(true)
        .build()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val jobs = ConcurrentHashMap<String, Job>()
    private val paused = ConcurrentHashMap<String, Boolean>()
    private const val PREF = "download_tasks"
    private const val KEY = "tasks_v2"
    private val gson = Gson()

    fun restore(context: Context) {
        if (tasks.isNotEmpty()) return
        val sp = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        val raw = sp.getString(KEY, null) ?: return
        runCatching {
            val list: List<DownloadTask> = gson.fromJson(raw, object : TypeToken<List<DownloadTask>>() {}.type)
            tasks.clear()
            tasks.addAll(list.map { t ->
                if (t.status == "下载中") t.copy(status = "已暂停") else t
            })
        }
    }

    private fun persist(context: Context) {
        val sp = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        sp.edit().putString(KEY, gson.toJson(tasks.toList())).apply()
    }

    fun enqueue(context: Context, title: String, url: String, type: String = inferType(url)) {
        if (url.isBlank()) return
        restore(context)
        val existing = tasks.find { it.url == url && it.title == title }
        if (existing != null) {
            if (existing.status.startsWith("失败") || existing.status == "已暂停") {
                resume(context, existing.id)
            }
            return
        }
        val task = DownloadTask(
            id = System.currentTimeMillis().toString() + "_" + (url.hashCode().toString().replace("-", "")),
            title = title.ifBlank { "下载文件" },
            url = url.trim(),
            type = type,
        )
        tasks.add(0, task)
        persist(context)
        start(context, task.id)
    }

    fun enqueueNovelChapter(context: Context, novelTitle: String, chapterName: String, content: String, index: Int) {
        restore(context)
        val safeTitle = sanitize(novelTitle.ifBlank { "小说" })
        val safeChapter = sanitize(chapterName.ifBlank { "章节${index + 1}" })
        val dir = File(context.getExternalFilesDir(null), "downloads/novels/$safeTitle").apply { mkdirs() }
        val file = File(dir, "${index + 1}_$safeChapter.txt")
        file.writeText(content)
        val id = "novel_${novelTitle.hashCode()}_${index}_${System.currentTimeMillis()}"
        val task = DownloadTask(
            id = id,
            title = "$novelTitle - $chapterName",
            url = file.absolutePath,
            type = "novel",
            progress = 100,
            status = "已完成",
            filePath = file.absolutePath,
            total = 1,
            done = 1
        )
        tasks.add(0, task)
        persist(context)
    }

    fun enqueueComicChapter(context: Context, comicTitle: String, chapterName: String, images: List<String>, index: Int) {
        restore(context)
        if (images.isEmpty()) return
        val id = "comic_${comicTitle.hashCode()}_${index}_${System.currentTimeMillis()}"
        val task = DownloadTask(
            id = id,
            title = "$comicTitle - $chapterName",
            url = images.first(),
            type = "comic",
            progress = 0,
            status = "等待中",
            total = images.size,
            done = 0
        )
        tasks.add(0, task)
        persist(context)
        start(context, task.id, comicImages = images, comicDirName = "${sanitize(comicTitle)}/${index + 1}_${sanitize(chapterName)}")
    }

    fun pause(id: String) {
        paused[id] = true
        jobs[id]?.cancel()
        update(id, status = "已暂停")
    }

    fun resume(context: Context, id: String) {
        restore(context)
        val t = tasks.find { it.id == id } ?: return
        if (t.status == "已完成" || t.status == "下载中") return
        paused[id] = false
        start(context, id)
    }

    fun remove(context: Context, id: String) {
        pause(id)
        val idx = tasks.indexOfFirst { it.id == id }
        if (idx >= 0) {
            val t = tasks[idx]
            t.filePath?.let { p -> runCatching { File(p).delete() } }
            t.localFiles.forEach { p -> runCatching { File(p).delete() } }
            // comic dir
            if (t.type == "comic") {
                val dir = t.filePath?.let { File(it) }?.takeIf { it.isDirectory }
                dir?.deleteRecursively()
            }
            tasks.removeAt(idx)
            persist(context)
        }
    }

    private fun start(context: Context, id: String, comicImages: List<String>? = null, comicDirName: String? = null) {
        val task = tasks.find { it.id == id } ?: return
        paused[id] = false
        jobs[id]?.cancel()
        jobs[id] = scope.launch {
            try {
                update(id, status = "下载中")
                when {
                    task.type == "comic" -> downloadComic(context, id, task, comicImages, comicDirName)
                    isM3u8(task.url) -> downloadM3u8(context, id, task)
                    else -> downloadDirect(context, id, task)
                }
                val cur = tasks.find { it.id == id }
                if (cur != null && cur.status != "已暂停" && !cur.status.startsWith("失败")) {
                    update(id, status = "已完成", progress = 100)
                }
                persist(context)
            } catch (e: CancellationException) {
                if (paused[id] == true) update(id, status = "已暂停") else update(id, status = "已暂停")
                persist(context)
            } catch (e: Throwable) {
                update(id, status = "失败：${e.message?.take(80)}")
                persist(context)
            }
        }
    }

    private fun downloadDirect(context: Context, id: String, task: DownloadTask) {
        val dir = File(context.getExternalFilesDir(null), "downloads/videos").apply { mkdirs() }
        val ext = guessExt(task.url, defaultExt = if (task.type == "novel") "txt" else "mp4")
        val finalFile = File(task.filePath?.takeIf { it.isNotBlank() } ?: File(dir, "${sanitize(task.title)}_${task.id}.$ext").absolutePath)
        val partFile = File(finalFile.absolutePath + ".part")
        val downloaded = if (partFile.exists()) partFile.length() else 0L

        val reqBuilder = Request.Builder().url(task.url).header("User-Agent", UA)
        if (downloaded > 0) reqBuilder.addHeader("Range", "bytes=$downloaded-")
        val resp = client.newCall(reqBuilder.build()).execute()
        resp.use { r ->
            if (!(r.isSuccessful || r.code == 206)) error("HTTP ${r.code}")
            val body = r.body ?: error("空响应")
            val isPartial = r.code == 206
            val append = isPartial && downloaded > 0
            val total = body.contentLength().let { if (it > 0 && append) it + downloaded else it }
            FileOutputStream(partFile, append).use { out ->
                val buf = ByteArray(8 * 1024)
                var read: Int
                var copied = if (append) downloaded else 0L
                val input = body.byteStream()
                while (input.read(buf).also { read = it } != -1) {
                    if (paused[id] == true) throw CancellationException("paused")
                    out.write(buf, 0, read)
                    copied += read
                    if (total > 0) {
                        val p = ((copied * 100) / total).toInt().coerceIn(0, 99)
                        update(id, progress = p, status = "下载中", filePath = finalFile.absolutePath, total = 100, done = p)
                    }
                }
            }
            if (finalFile.exists()) finalFile.delete()
            partFile.renameTo(finalFile)
            update(id, progress = 100, status = "已完成", filePath = finalFile.absolutePath, total = 100, done = 100)
        }
    }

    private fun downloadM3u8(context: Context, id: String, task: DownloadTask) {
        val dir = File(context.getExternalFilesDir(null), "downloads/videos").apply { mkdirs() }
        val finalFile = File(task.filePath?.takeIf { it.endsWith(".ts") } ?: File(dir, "${sanitize(task.title)}_${task.id}.ts").absolutePath)
        val partFile = File(finalFile.absolutePath + ".part")
        val playlist = fetchText(task.url)
        val base = task.url.substringBeforeLast('/') + "/"
        val lines = playlist.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()

        // nested playlist
        val nested = lines.firstOrNull { !it.startsWith("#") && (it.contains(".m3u8")) }
        if (nested != null) {
            val nestedUrl = resolveUrl(base, nested)
            val nestedTask = task.copy(url = nestedUrl)
            return downloadM3u8Nested(context, id, nestedTask, finalFile, partFile)
        }

        val segments = lines.filter { !it.startsWith("#") }.map { resolveUrl(base, it) }
        if (segments.isEmpty()) error("m3u8 无分片")
        // support resume by skipping already written bytes count approximation? simpler: restart segment merge into part
        val startIndex = 0
        FileOutputStream(partFile, false).use { out ->
            segments.forEachIndexed { index, segUrl ->
                if (paused[id] == true) throw CancellationException("paused")
                val req = Request.Builder().url(segUrl).header("User-Agent", UA).build()
                client.newCall(req).execute().use { r ->
                    if (!r.isSuccessful) error("分片${index + 1} HTTP ${r.code}")
                    val body = r.body ?: error("分片空响应")
                    val bytes = body.bytes()
                    // handle AES-128 encryption? not supported; write raw (most are plain ts)
                    out.write(bytes)
                }
                val p = (((index + 1) * 100) / segments.size).coerceIn(0, 99)
                update(id, progress = p, status = "下载中 ${index + 1}/${segments.size}", filePath = finalFile.absolutePath, total = segments.size, done = index + 1)
            }
        }
        if (finalFile.exists()) finalFile.delete()
        partFile.renameTo(finalFile)
        update(id, progress = 100, status = "已完成", filePath = finalFile.absolutePath, total = segments.size, done = segments.size)
    }

    private fun downloadM3u8Nested(context: Context, id: String, task: DownloadTask, finalFile: File, partFile: File) {
        val playlist = fetchText(task.url)
        val base = task.url.substringBeforeLast('/') + "/"
        val segments = playlist.lineSequence().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }.map { resolveUrl(base, it) }.toList()
        if (segments.isEmpty()) error("m3u8 无分片")
        FileOutputStream(partFile, false).use { out ->
            segments.forEachIndexed { index, segUrl ->
                if (paused[id] == true) throw CancellationException("paused")
                val req = Request.Builder().url(segUrl).header("User-Agent", UA).build()
                client.newCall(req).execute().use { r ->
                    if (!r.isSuccessful) error("分片${index + 1} HTTP ${r.code}")
                    out.write((r.body ?: error("分片空响应")).bytes())
                }
                val p = (((index + 1) * 100) / segments.size).coerceIn(0, 99)
                update(id, progress = p, status = "下载中 ${index + 1}/${segments.size}", filePath = finalFile.absolutePath, total = segments.size, done = index + 1)
            }
        }
        if (finalFile.exists()) finalFile.delete()
        partFile.renameTo(finalFile)
        update(id, progress = 100, status = "已完成", filePath = finalFile.absolutePath, total = segments.size, done = segments.size)
    }

    private fun downloadComic(context: Context, id: String, task: DownloadTask, comicImages: List<String>?, comicDirName: String?) {
        val dir = File(context.getExternalFilesDir(null), "downloads/comics/${comicDirName ?: sanitize(task.title)}").apply { mkdirs() }
        val images = comicImages ?: task.localFiles.takeIf { it.isNotEmpty() } ?: listOf(task.url)
        val saved = mutableListOf<String>()
        images.forEachIndexed { index, imgUrl ->
            if (paused[id] == true) throw CancellationException("paused")
            val ext = guessExt(imgUrl, defaultExt = "jpg")
            val file = File(dir, String.format("%04d.%s", index + 1, ext))
            if (!file.exists() || file.length() <= 0L) {
                val req = Request.Builder().url(imgUrl).header("User-Agent", UA).build()
                client.newCall(req).execute().use { r ->
                    if (!r.isSuccessful) error("图片${index + 1} HTTP ${r.code}")
                    file.writeBytes((r.body ?: error("空响应")).bytes())
                }
            }
            saved.add(file.absolutePath)
            val p = (((index + 1) * 100) / images.size).coerceIn(0, 99)
            update(id, progress = p, status = "下载中 ${index + 1}/${images.size}", filePath = dir.absolutePath, localFiles = saved.toList(), total = images.size, done = index + 1)
        }
        update(id, progress = 100, status = "已完成", filePath = dir.absolutePath, localFiles = saved, total = images.size, done = images.size)
    }

    private fun fetchText(url: String): String {
        val req = Request.Builder().url(url).header("User-Agent", UA).build()
        client.newCall(req).execute().use { r ->
            if (!r.isSuccessful) error("HTTP ${r.code}")
            return r.body?.string().orEmpty()
        }
    }

    private fun resolveUrl(base: String, ref: String): String {
        return when {
            ref.startsWith("http://") || ref.startsWith("https://") -> ref
            ref.startsWith("//") -> "https:$ref"
            ref.startsWith("/") -> {
                val m = Regex("^(https?://[^/]+)").find(base)?.groupValues?.getOrNull(1).orEmpty()
                m + ref
            }
            else -> base + ref
        }
    }

    private fun isM3u8(url: String): Boolean = url.contains(".m3u8", ignoreCase = true)

    private fun inferType(url: String): String {
        val u = url.lowercase()
        return when {
            u.contains(".m3u8") || u.contains(".mp4") || u.contains(".mkv") || u.contains(".webm") || u.contains(".avi") || u.contains(".mov") || u.contains(".flv") -> "video"
            u.contains(".txt") || u.contains(".epub") -> "novel"
            u.contains(".jpg") || u.contains(".jpeg") || u.contains(".png") || u.contains(".webp") -> "comic"
            else -> "video"
        }
    }

    private fun guessExt(url: String, defaultExt: String): String {
        val clean = url.substringBefore('?').substringBefore('#')
        val ext = clean.substringAfterLast('.', "").lowercase()
        val ok = ext.matches(Regex("[a-z0-9]{2,5}")) && ext !in listOf("com", "cn", "net", "html", "php")
        return if (ok) ext else defaultExt
    }

    private fun sanitize(name: String): String = name.replace(Regex("[\\\\/:*?\"<>|\\n\\r]"), "_").trim().take(60).ifBlank { "file" }

    private fun update(id: String, progress: Int? = null, status: String? = null, filePath: String? = null, localFiles: List<String>? = null, total: Int? = null, done: Int? = null) {
        val idx = tasks.indexOfFirst { it.id == id }
        if (idx < 0) return
        val old = tasks[idx]
        tasks[idx] = old.copy(
            progress = progress ?: old.progress,
            status = status ?: old.status,
            filePath = filePath ?: old.filePath,
            localFiles = localFiles ?: old.localFiles,
            total = total ?: old.total,
            done = done ?: old.done,
        )
    }

    private const val UA = "Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
}
