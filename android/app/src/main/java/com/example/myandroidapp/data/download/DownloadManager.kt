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
    val vodName: String = "",
    val vodPic: String = "",
    val vodId: Int = 0,
    val mid: Int = 1,
    val episodeName: String = "",
    var progress: Int = 0,
    var status: String = "等待中", // 等待中/下载中/已暂停/已完成/失败
    var filePath: String? = null,
    var localFiles: List<String> = emptyList(), // comic images / multi files
    var total: Int = 0,
    var done: Int = 0,
) {
    fun moduleLabel(): String = when (mid) { 13 -> "短剧"; 12 -> "漫画"; 2 -> "小说"; else -> "剧集" }
    fun isVideoType(): Boolean = mid == 1 || mid == 13 || type == "video"
}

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

    fun enqueue(
        context: Context,
        title: String,
        url: String,
        type: String = inferType(url),
        vodName: String = title,
        vodPic: String = "",
        vodId: Int = 0,
        mid: Int = 1,
        episodeName: String = ""
    ) {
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
            vodName = vodName.ifBlank { title },
            vodPic = vodPic,
            vodId = vodId,
            mid = mid,
            episodeName = episodeName,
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
            vodName = novelTitle,
            vodPic = "",
            vodId = novelTitle.hashCode(),
            mid = 2,
            episodeName = chapterName,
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
            vodName = comicTitle,
            vodPic = "",
            vodId = comicTitle.hashCode(),
            mid = 12,
            episodeName = chapterName,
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
        val probeName = task.url.substringBefore('?').lowercase()
        val ext = when {
            probeName.endsWith(".m3u8") -> "ts" // will be adjusted by playlist type
            else -> "ts"
        }
        val finalFile = File(task.filePath?.takeIf { it.isNotBlank() } ?: File(dir, "${sanitize(task.title)}_${task.id}.$ext").absolutePath)
        downloadM3u8ToFile(id, task.url, finalFile)
    }

    private fun downloadM3u8ToFile(id: String, url: String, finalFile: File) {
        val playlist = fetchText(url)
        val base = baseUrl(url)
        val lines = playlist.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()

        // Master playlist: pick best variant (also media playlists may appear)
        val variants = mutableListOf<Pair<Int, String>>()
        var lastBw: Int? = null
        val isMaster = lines.any { it.startsWith("#EXT-X-STREAM-INF") }
        if (isMaster) {
            for (line in lines) {
                if (line.startsWith("#EXT-X-STREAM-INF")) {
                    val bw = Regex("BANDWIDTH=(\\d+)").find(line)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
                    lastBw = bw
                } else if (!line.startsWith("#") && lastBw != null) {
                    variants.add(lastBw to resolveUrl(base, line))
                    lastBw = null
                }
            }
            if (variants.isNotEmpty()) {
                val best = variants.maxByOrNull { it.first }!!.second
                return downloadM3u8ToFile(id, best, finalFile)
            }
        }

        val segments = mutableListOf<String>()
        var initSegmentUrl: String? = null
        var initRange: String? = null
        var currentKey: HlsKey? = null
        val keyCache = mutableMapOf<String, ByteArray>()
        var seq = 0
        var pendingByteRange: String? = null
        var pendingByteRangeOffset = 0L

        for (i in lines.indices) {
            val line = lines[i]
            when {
                line.startsWith("#EXT-X-MEDIA-SEQUENCE:") -> {
                    seq = line.substringAfter(":").trim().toIntOrNull() ?: 0
                }
                line.startsWith("#EXT-X-KEY:") -> {
                    currentKey = parseHlsKey(line, base)
                }
                line.startsWith("#EXT-X-MAP:") -> {
                    val uri = Regex("URI=\"([^\"]+)\"").find(line)?.groupValues?.getOrNull(1)
                    initRange = Regex("BYTERANGE=\"([^\"]+)\"").find(line)?.groupValues?.getOrNull(1)
                    if (!uri.isNullOrBlank()) initSegmentUrl = resolveUrl(base, uri)
                }
                line.startsWith("#EXT-X-BYTERANGE:") -> {
                    pendingByteRange = line.substringAfter(":").trim()
                }
                line.startsWith("#") -> { /* ignore */ }
                else -> {
                    val segUrl = resolveUrl(base, line)
                    segments.add(segUrl)
                }
            }
        }
        if (segments.isEmpty()) error("m3u8 无分片")

        // fMP4 (init.mp4 / .m4s segments) -> save as .mp4
        val isFmp4 = initSegmentUrl != null || segments.any { it.substringBefore('?').lowercase().let { u -> u.endsWith(".m4s") || u.endsWith(".mp4") || u.endsWith(".m4a") } }
        val targetFile = if (isFmp4 && targetFile.extension.lowercase() == "ts") {
            File(targetFile.parentFile, targetFile.nameWithoutExtension + ".mp4")
        } else targetFile
        val targetPart = File(targetFile.absolutePath + ".part")
        val targetMeta = File(targetFile.absolutePath + ".m3u8meta")

        // resume support: count already merged segments from meta
        var startIndex = 0
        if (targetPart.exists() && targetMeta.exists()) {
            val doneCount = runCatching { targetMeta.readText().trim().toInt() }.getOrDefault(0)
            if (doneCount > 0 && doneCount < segments.size) startIndex = doneCount
            else if (doneCount >= segments.size) startIndex = 0
        }
        if (startIndex == 0 && targetPart.exists()) targetPart.delete()

        // prefetch key
        fun keyBytes(key: HlsKey?): ByteArray? {
            if (key == null || key.method == "NONE") return null
            return keyCache.getOrPut(key.uri) {
                when {
                    key.uri.startsWith("data:") -> decodeDataUri(key.uri)
                    else -> fetchBytesWithRetry(key.uri)
                }
            }
        }

        // Write init segment if present
        if (startIndex == 0 && initSegmentUrl != null) {
            FileOutputStream(targetPart, false).use { out ->
                val initBytes = fetchBytesWithRetry(initSegmentUrl, rangeHeader = initRange?.let { toRangeHeader(it, 0L) })
                out.write(initBytes)
            }
        }

        FileOutputStream(targetPart, startIndex > 0).use { out ->
            // If resuming, we cannot precisely know offset for IV; we re-download from start for encrypted streams
            val resumeIndex = if (currentKey != null && currentKey!!.method != "NONE" && startIndex > 0) 0 else startIndex
            if (resumeIndex == 0 && startIndex > 0) {
                out.flush()
            }
            val from = if (resumeIndex == 0 && startIndex > 0) {
                // encrypted resume unsafe: restart
                0
            } else startIndex
            if (from == 0 && targetPart.exists() && initSegmentUrl == null) {
                // truncate by reopening not possible here; handled above
            }

            // Need to rebuild key state per segment by scanning again
            val segInfos = buildSegmentInfos(lines, base)
            val actualFrom = if (segInfos.any { it.key != null && it.key.method != "NONE" }) 0 else from
            if (actualFrom == 0) {
                // restart file for encrypted or fresh start
                out.close()
                FileOutputStream(targetPart, false).use { out2 ->
                    if (initSegmentUrl != null) {
                        val initBytes = fetchBytesWithRetry(initSegmentUrl, rangeHeader = initRange?.let { toRangeHeader(it, 0L) })
                        out2.write(initBytes)
                    }
                    var mediaSeq = 0
                    for (line in lines) { if (line.startsWith("#EXT-X-MEDIA-SEQUENCE:")) { mediaSeq = line.substringAfter(":").trim().toIntOrNull() ?: 0; break } }
                    var segIndex = 0
                    var curKey: HlsKey? = null
                    var curRange: String? = null
                    var rangeOffset = 0L
                    for (line in lines) {
                        when {
                            line.startsWith("#EXT-X-KEY:") -> curKey = parseHlsKey(line, base)
                            line.startsWith("#EXT-X-BYTERANGE:") -> curRange = line.substringAfter(":").trim()
                            line.startsWith("#") -> {}
                            else -> {
                                if (paused[id] == true) throw CancellationException("paused")
                                val segUrl = resolveUrl(base, line)
                                val rangeHeader = curRange?.let { toRangeHeader(it, rangeOffset) }
                                var bytes = fetchBytesWithRetry(segUrl, rangeHeader = rangeHeader)
                                if (curRange != null) {
                                    val len = curRange.substringBefore('@').toLongOrNull() ?: bytes.size.toLong()
                                    rangeOffset += len
                                }
                                if (curKey != null && curKey.method != "NONE") {
                                    val k = keyBytes(curKey) ?: error("下载密钥失败")
                                    val iv = curKey.iv ?: sequenceIv(mediaSeq + segIndex)
                                    bytes = when (curKey.method) {
                                        "AES-128" -> decryptAes128(bytes, k, iv)
                                        "SAMPLE-AES" -> decryptSampleAes(bytes, k, iv)
                                        else -> error("不支持的加密方式: ${curKey.method}")
                                    }
                                }
                                out2.write(bytes)
                                segIndex++
                                targetMeta.writeText(segIndex.toString())
                                val p = ((segIndex * 100) / segInfos.size.coerceAtLeast(1)).coerceIn(0, 99)
                                update(id, progress = p, status = "下载中 ${segIndex}/${segInfos.size}", filePath = targetFile.absolutePath, total = segInfos.size, done = segIndex)
                                curRange = null
                            }
                        }
                    }
                }
                targetMeta.delete()
                if (targetFile.exists()) targetFile.delete()
                targetPart.renameTo(targetFile)
                update(id, progress = 100, status = "已完成", filePath = targetFile.absolutePath, total = segInfos.size, done = segInfos.size)
                return
            }

            // Non-encrypted resume path
            var segIndex = 0
            var curKey: HlsKey? = null
            var curRange: String? = null
            var rangeOffset = 0L
            for (line in lines) {
                when {
                    line.startsWith("#EXT-X-KEY:") -> curKey = parseHlsKey(line, base)
                    line.startsWith("#EXT-X-BYTERANGE:") -> curRange = line.substringAfter(":").trim()
                    line.startsWith("#") -> {}
                    else -> {
                        val segUrl = resolveUrl(base, line)
                        if (segIndex < actualFrom) { segIndex++; curRange = null; continue }
                        if (paused[id] == true) throw CancellationException("paused")
                        val rangeHeader = curRange?.let { toRangeHeader(it, rangeOffset) }
                        val bytes = fetchBytesWithRetry(segUrl, rangeHeader = rangeHeader)
                        if (curRange != null) {
                            val len = curRange.substringBefore('@').toLongOrNull() ?: bytes.size.toLong()
                            rangeOffset += len
                        }
                        out.write(bytes)
                        segIndex++
                        targetMeta.writeText(segIndex.toString())
                        val p = ((segIndex * 100) / segInfos.size.coerceAtLeast(1)).coerceIn(0, 99)
                        update(id, progress = p, status = "下载中 ${segIndex}/${segInfos.size}", filePath = targetFile.absolutePath, total = segInfos.size, done = segIndex)
                        curRange = null
                    }
                }
            }
        }
        targetMeta.delete()
        if (targetFile.exists()) targetFile.delete()
        targetPart.renameTo(targetFile)
        val total = buildSegmentInfos(lines, base).size
        update(id, progress = 100, status = "已完成", filePath = targetFile.absolutePath, total = total, done = total)
    }

    private data class HlsKey(val method: String, val uri: String, val iv: ByteArray?)
    private data class SegInfo(val url: String, val key: HlsKey?, val range: String?)

    private fun buildSegmentInfos(lines: List<String>, base: String): List<SegInfo> {
        val out = mutableListOf<SegInfo>()
        var curKey: HlsKey? = null
        var curRange: String? = null
        for (line in lines) {
            when {
                line.startsWith("#EXT-X-KEY:") -> curKey = parseHlsKey(line, base)
                line.startsWith("#EXT-X-BYTERANGE:") -> curRange = line.substringAfter(":").trim()
                line.startsWith("#") -> {}
                else -> {
                    out.add(SegInfo(resolveUrl(base, line), curKey, curRange))
                    curRange = null
                }
            }
        }
        return out
    }

    private fun parseHlsKey(line: String, base: String): HlsKey? {
        val method = Regex("METHOD=([^,\\s]+)").find(line)?.groupValues?.getOrNull(1)?.trim()?.uppercase() ?: return null
        if (method == "NONE") return HlsKey("NONE", "", null)
        val uriRaw = Regex("URI=\"([^\"]+)\"").find(line)?.groupValues?.getOrNull(1)
            ?: Regex("URI='([^']+)'").find(line)?.groupValues?.getOrNull(1)
            ?: Regex("URI=([^,\\s]+)").find(line)?.groupValues?.getOrNull(1)
            ?: return null
        val ivRaw = Regex("IV=0x([0-9a-fA-F]+)").find(line)?.groupValues?.getOrNull(1)
            ?: Regex("IV=([0-9]+)").find(line)?.groupValues?.getOrNull(1)
        val iv = when {
            ivRaw == null -> null
            Regex("^[0-9a-fA-F]+$").matches(ivRaw) && ivRaw.length >= 16 -> hexToBytes(ivRaw)
            else -> sequenceIv(ivRaw.toLongOrNull() ?: 0L)
        }
        val uri = if (uriRaw.startsWith("data:")) uriRaw else resolveUrl(base, uriRaw)
        return HlsKey(method, uri, iv)
    }

    private fun hexToBytes(hex: String): ByteArray {
        val clean = if (hex.length % 2 == 0) hex else "0$hex"
        val out = ByteArray(16)
        val bytes = ByteArray(clean.length / 2)
        for (i in bytes.indices) {
            val idx = i * 2
            bytes[i] = clean.substring(idx, idx + 2).toInt(16).toByte()
        }
        // left-pad to 16
        val start = (16 - bytes.size).coerceAtLeast(0)
        val copyLen = minOf(bytes.size, 16)
        System.arraycopy(bytes, bytes.size - copyLen, out, 16 - copyLen, copyLen)
        return out
    }

    private fun sequenceIv(seq: Long): ByteArray {
        val out = ByteArray(16)
        var v = seq
        for (i in 15 downTo 0) {
            out[i] = (v and 0xFF).toByte()
            v = v ushr 8
        }
        return out
    }

    private fun decryptAes128(data: ByteArray, key: ByteArray, iv: ByteArray): ByteArray {
        // Some streams use whole-segment CBC without standard padding; try common modes.
        return runCatching {
            val cipher = javax.crypto.Cipher.getInstance("AES/CBC/PKCS7Padding")
            cipher.init(javax.crypto.Cipher.DECRYPT_MODE, javax.crypto.spec.SecretKeySpec(key, "AES"), javax.crypto.spec.IvParameterSpec(iv))
            cipher.doFinal(data)
        }.getOrElse {
            runCatching {
                val cipher = javax.crypto.Cipher.getInstance("AES/CBC/PKCS5Padding")
                cipher.init(javax.crypto.Cipher.DECRYPT_MODE, javax.crypto.spec.SecretKeySpec(key, "AES"), javax.crypto.spec.IvParameterSpec(iv))
                cipher.doFinal(data)
            }.getOrElse {
                val cipher = javax.crypto.Cipher.getInstance("AES/CBC/NoPadding")
                cipher.init(javax.crypto.Cipher.DECRYPT_MODE, javax.crypto.spec.SecretKeySpec(key, "AES"), javax.crypto.spec.IvParameterSpec(iv))
                val dec = cipher.doFinal(data)
                // remove PKCS7 padding manually if present
                unpadPkcs7(dec)
            }
        }
    }

    private fun decryptSampleAes(data: ByteArray, key: ByteArray, iv: ByteArray): ByteArray {
        // Best-effort: some providers label SAMPLE-AES but use full-segment AES-128 CBC.
        return runCatching { decryptAes128(data, key, iv) }.getOrElse {
            // For TS SAMPLE-AES the encryption is packet-level; full support needs TS parsing.
            // Fallback: try no-op decryption impossible, so report clearly.
            error("SAMPLE-AES 分片加密暂不支持该源（需要TS采样级解密）: ${it.message}")
        }
    }

    private fun unpadPkcs7(data: ByteArray): ByteArray {
        if (data.isEmpty()) return data
        val pad = data.last().toInt() and 0xFF
        if (pad in 1..16 && data.size >= pad) {
            val ok = data.takeLast(pad).all { (it.toInt() and 0xFF) == pad }
            if (ok) return data.copyOfRange(0, data.size - pad)
        }
        return data
    }

    private fun decodeDataUri(uri: String): ByteArray {
        // data:...;base64,xxxx or data:text/plain,xxxx
        val comma = uri.indexOf(',')
        if (comma < 0) error("无效 data URI key")
        val meta = uri.substring(5, comma)
        val payload = uri.substring(comma + 1)
        return if (meta.contains(";base64", ignoreCase = true)) {
            android.util.Base64.decode(payload, android.util.Base64.DEFAULT)
        } else {
            java.net.URLDecoder.decode(payload, "UTF-8").toByteArray()
        }
    }

    private fun toRangeHeader(byteRange: String, lastOffset: Long): String {
        val parts = byteRange.split('@')
        val len = parts.getOrNull(0)?.trim()?.toLongOrNull() ?: return ""
        val start = parts.getOrNull(1)?.trim()?.toLongOrNull() ?: lastOffset
        val end = start + len - 1
        return "bytes=$start-$end"
    }

    private fun fetchBytesWithRetry(url: String, rangeHeader: String? = null, maxRetry: Int = 3): ByteArray {
        var last: Throwable? = null
        for (i in 0 until maxRetry) {
            try {
                val req = Request.Builder().url(url).header("User-Agent", UA).apply {
                    if (!rangeHeader.isNullOrBlank()) addHeader("Range", rangeHeader)
                }.build()
                client.newCall(req).execute().use { r ->
                    if (!r.isSuccessful && r.code != 206) error("HTTP ${r.code}")
                    return r.body?.bytes() ?: error("空响应")
                }
            } catch (e: Throwable) {
                last = e
                if (i < maxRetry - 1) Thread.sleep((300L * (i + 1)))
            }
        }
        throw last ?: RuntimeException("下载失败")
    }

    private fun baseUrl(url: String): String {
        val noQuery = url.substringBefore('?')
        return noQuery.substringBeforeLast('/') + "/"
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
