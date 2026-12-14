package com.example.myandroidapp.ui.reading

import com.example.myandroidapp.ui.icon.AppIcon
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.imageLoader
import coil.request.ImageRequest
import com.example.myandroidapp.data.api.ApiClient
import com.example.myandroidapp.data.reading.ReadingStore
import com.example.myandroidapp.data.repository.BookChapter
import com.example.myandroidapp.data.repository.InteractionRepository
import com.example.myandroidapp.data.repository.ReadingRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ComicReaderScreen(mangaId: Int, title: String, initialChapterIndex: Int = -1, onBack: () -> Unit) {
    val context = LocalContext.current
    val repo = remember { ReadingRepository() }
    val interactionRepo = remember { InteractionRepository() }
    val scope = rememberCoroutineScope()
    var chapters by remember { mutableStateOf<List<BookChapter>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var chapterIndex by remember { mutableIntStateOf(if (initialChapterIndex >= 0) initialChapterIndex else ReadingStore.getChapterIndex(context, ReadingStore.key("comic", mangaId))) }
    var images by remember { mutableStateOf<List<String>>(emptyList()) }
    var reading by remember { mutableStateOf(false) }
    var loadingChapter by remember { mutableStateOf(false) }
    var readError by remember { mutableStateOf<String?>(null) }
    var mode by remember { mutableStateOf(ReadingStore.getMode(context, "comic", "page")) } // page / scroll
    val progressKey = ReadingStore.key("comic", mangaId)

    LaunchedEffect(mode) { ReadingStore.setMode(context, "comic", mode) }

    LaunchedEffect(mangaId) {
        runCatching { repo.fetchComicChapters(mangaId) }
            .onSuccess {
                chapters = it
                chapterIndex = chapterIndex.coerceIn(0, (it.size - 1).coerceAtLeast(0))
                loading = false
            }
            .onFailure { error = it.message; loading = false }
    }

    fun extractImages(text: String): List<String> {
        val urls = mutableListOf<String>()
        Regex("""(?:src|data-src|data-original)=["']([^"']+)["']""", RegexOption.IGNORE_CASE).findAll(text).forEach {
            val u = it.groupValues[1].trim().replace("\\/", "/")
            if (u.startsWith("http")) urls.add(u)
        }
        if (urls.isEmpty()) {
            Regex("""https?://[^\s"'<>\\]+""").findAll(text).forEach {
                val u = it.value.trim().replace("\\/", "/")
                if (Regex("""\.(jpg|jpeg|png|webp|gif)""", RegexOption.IGNORE_CASE).containsMatchIn(u)) urls.add(u)
            }
        }
        return urls.distinct()
    }

    fun openChapter(index: Int) {
        val ch = chapters.getOrNull(index) ?: return
        chapterIndex = index
        reading = true
        loadingChapter = true
        readError = null
        images = emptyList()
        ReadingStore.saveProgress(context, progressKey, index, 0)
        scope.launch {
            interactionRepo.reportHistory(vodId = mangaId, name = title, pic = "", mid = 12, episodeIndex = index, progress = 0, context = context)
            val cacheId = ch.id.takeIf { it > 0 } ?: index
            val cached = ReadingStore.readCache(context, "comic", mangaId, cacheId)
            if (!cached.isNullOrBlank()) {
                val imgs = cached.lines().map { it.trim() }.filter { it.startsWith("http") }
                if (imgs.isNotEmpty()) {
                    images = imgs
                    loadingChapter = false
                    return@launch
                }
            }
            runCatching {
                val raw = ch.url.trim()
                if (raw.isBlank()) error("章节地址为空")
                // 云端解析（与视频一致）
                val resolved = repo.resolveReaderContent(raw, mid = 12)
                if (resolved.isBlank()) error("云端解析失败")
                // 解析结果可能是图片URL列表（换行/JSON）或一个页面URL
                val directImgs = resolved.lines().map { it.trim() }.filter { it.startsWith("http") && Regex("""\.(jpg|jpeg|png|webp|gif)""", RegexOption.IGNORE_CASE).containsMatchIn(it) }
                if (directImgs.isNotEmpty()) {
                    directImgs.joinToString("\n")
                } else if (resolved.startsWith("http")) {
                    withContext(Dispatchers.IO) {
                        val client = okhttp3.OkHttpClient()
                        val req = Request.Builder().url(ApiClient.resolveUrl(resolved)).header("User-Agent", "Mozilla/5.0").build()
                        client.newCall(req).execute().use { resp -> resp.body?.string().orEmpty() }
                    }
                } else {
                    // 可能是JSON数组或HTML内容
                    resolved
                }
            }.onSuccess { body ->
                val imgs = extractImages(body)
                val finalImgs = if (imgs.isNotEmpty()) imgs else body.lines().map { it.trim() }.filter { it.startsWith("http") }
                if (finalImgs.isNotEmpty()) {
                    images = finalImgs
                    ReadingStore.writeCache(context, "comic", mangaId, cacheId, finalImgs.joinToString("\n"))
                } else {
                    readError = "未解析到图片内容（可能需要后端解析/鉴权）"
                }
                loadingChapter = false
            }.onFailure {
                readError = it.message ?: "加载失败"
                loadingChapter = false
            }
        }
    }

    // 自动恢复上次进度
    LaunchedEffect(chapters) {
        if (chapters.isNotEmpty() && !reading) {
            openChapter(chapterIndex.coerceIn(0, chapters.size - 1))
        }
    }

    // 图片预加载（前后几张）
    LaunchedEffect(images) {
        if (images.isEmpty()) return@LaunchedEffect
        val loader = context.imageLoader
        images.take(6).forEach { url ->
            val req = ImageRequest.Builder(context).data(ApiClient.resolveUrl(url)).build()
            loader.enqueue(req)
        }
    }

    val current = chapters.getOrNull(chapterIndex)

    var showControls by remember { mutableStateOf(true) }

    Scaffold(containerColor = Color.Transparent) { inner ->
        Box(Modifier.fillMaxSize().padding(inner)) {
            when {
                loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                error != null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(error ?: "加载失败") }
                !reading -> {
                    Column(Modifier.fillMaxSize()) {
                        TopAppBar(
                            title = { Text(title, maxLines = 1) },
                            navigationIcon = { IconButton(onClick = onBack) { AppIcon("arrow_back_rounded", contentDescription = "返回") } }
                        )
                        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            item { Text("章节列表（共${chapters.size}章）", fontWeight = FontWeight.SemiBold); Spacer(Modifier.height(8.dp)) }
                            itemsIndexed(chapters) { index, ch ->
                                val isCurrent = index == chapterIndex
                                Surface(tonalElevation = if (isCurrent) 3.dp else 1.dp, color = if (isCurrent) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth().clickable { openChapter(index) }) {
                                    Text(ch.name.ifBlank { "章节 ${index + 1}" }, modifier = Modifier.padding(14.dp), fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal)
                                }
                            }
                        }
                    }
                }
                loadingChapter -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                readError != null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(readError ?: "加载失败") }
                images.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("无图片") }
                else -> {
                    Box(Modifier.fillMaxSize().background(Color.Black)) {
                        if (mode == "scroll") {
                            LazyColumn(Modifier.fillMaxSize()) {
                                itemsIndexed(images) { _, img ->
                                    AsyncImage(
                                        model = ApiClient.resolveUrl(img),
                                        contentDescription = null,
                                        modifier = Modifier.fillMaxWidth().clickable { showControls = !showControls },
                                        contentScale = ContentScale.FillWidth
                                    )
                                }
                            }
                        } else {
                            val pagerState = rememberPagerState(pageCount = { images.size })
                            LaunchedEffect(pagerState.currentPage, chapterIndex) {
                                ReadingStore.saveProgress(context, progressKey, chapterIndex, pagerState.currentPage)
                            }
                            HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
                                AsyncImage(
                                    model = ApiClient.resolveUrl(images[page]),
                                    contentDescription = null,
                                    modifier = Modifier.fillMaxSize().clickable { showControls = !showControls },
                                    contentScale = ContentScale.Fit
                                )
                            }
                            Text(
                                "${pagerState.currentPage + 1}/${images.size}",
                                color = Color.White,
                                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 70.dp).background(Color.Black.copy(alpha = 0.45f), shape = MaterialTheme.shapes.small).padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }

                        if (showControls) {
                            Surface(color = Color.Black.copy(alpha = 0.55f), modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter)) {
                                Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 4.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = { if (reading) { reading = false; showControls = true } else onBack() }) { AppIcon("arrow_back_rounded", contentDescription = "返回", tint = Color.White) }
                                    Text(current?.name ?: title, modifier = Modifier.weight(1f), maxLines = 1, style = MaterialTheme.typography.titleMedium, color = Color.White)
                                    TextButton(onClick = { mode = if (mode == "page") "scroll" else "page" }) {
                                        Text(if (mode == "page") "翻页" else "滚动", color = Color.White)
                                    }
                                }
                            }
                        }

                        if (showControls && chapters.isNotEmpty()) {
                            Surface(color = Color.Black.copy(alpha = 0.55f), modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter)) {
                                Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
                                    Text("${chapterIndex + 1} / ${chapters.size}", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.85f))
                                    Spacer(Modifier.height(6.dp))
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        TextButton(onClick = { if (chapterIndex > 0) openChapter(chapterIndex - 1) }, enabled = chapterIndex > 0) { Text("上一话", color = Color.White) }
                                        TextButton(onClick = { reading = false; showControls = true }) { Text("目录", color = Color.White) }
                                        TextButton(onClick = { if (chapterIndex < chapters.size - 1) openChapter(chapterIndex + 1) }, enabled = chapterIndex < chapters.size - 1) { Text("下一话", color = Color.White) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
