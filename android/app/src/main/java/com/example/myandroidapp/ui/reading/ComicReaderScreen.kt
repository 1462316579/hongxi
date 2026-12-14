package com.example.myandroidapp.ui.reading

import com.example.myandroidapp.ui.icon.AppIcon
import android.app.Activity
import android.content.Intent
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    val activity = context as? Activity
    val repo = remember { ReadingRepository() }
    val interactionRepo = remember { InteractionRepository() }
    val scope = rememberCoroutineScope()
    var sources by remember { mutableStateOf<List<com.example.myandroidapp.data.repository.BookChapterSource>>(emptyList()) }
    var sourceIndex by remember { mutableIntStateOf(0) }
    val chapters = sources.getOrNull(sourceIndex)?.chapters.orEmpty()
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var chapterIndex by remember { mutableIntStateOf(if (initialChapterIndex >= 0) initialChapterIndex else ReadingStore.getChapterIndex(context, ReadingStore.key("comic", mangaId))) }
    var images by remember { mutableStateOf<List<String>>(emptyList()) }
    var reading by remember { mutableStateOf(false) }
    var loadingChapter by remember { mutableStateOf(false) }
    var readError by remember { mutableStateOf<String?>(null) }
    var mode by remember { mutableStateOf(ReadingStore.getMode(context, "comic", "page")) } // page / scroll
    var brightness by remember { mutableFloatStateOf(ReadingStore.getBrightness(context, "comic")) }
    var showControls by remember { mutableStateOf(true) }
    var showCatalog by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showSourceSheet by remember { mutableStateOf(false) }
    var isFav by remember { mutableStateOf(false) }
    val progressKey = ReadingStore.key("comic", mangaId)

    DisposableEffect(activity) {
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }
    LaunchedEffect(mode) { ReadingStore.setMode(context, "comic", mode) }
    LaunchedEffect(brightness) { ReadingStore.setBrightness(context, "comic", brightness) }
    LaunchedEffect(mangaId) { isFav = interactionRepo.isFavorite(mangaId, 12) }

    LaunchedEffect(mangaId) {
        runCatching { repo.fetchComicChapterSources(mangaId) }
            .onSuccess {
                sources = it
                sourceIndex = 0
                chapterIndex = chapterIndex.coerceIn(0, (it.firstOrNull()?.chapters?.size ?: 1) - 1).coerceAtLeast(0)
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

    fun openChapter(index: Int, srcIdx: Int = sourceIndex) {
        val list = sources.getOrNull(srcIdx)?.chapters.orEmpty()
        val ch = list.getOrNull(index) ?: return
        sourceIndex = srcIdx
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
                val resolved = repo.resolveReaderContent(raw, mid = 12, from = sources.getOrNull(srcIdx)?.from.orEmpty())
                if (resolved.isBlank()) error("云端解析失败")
                val directImgs = resolved.lines().map { it.trim() }.filter { (it.startsWith("http") || it.startsWith("//") || it.startsWith("/")) && Regex("""\.(jpg|jpeg|png|webp|gif)""", RegexOption.IGNORE_CASE).containsMatchIn(it) }
                if (directImgs.isNotEmpty()) {
                    directImgs.joinToString("\n")
                } else if (resolved.startsWith("http") || resolved.startsWith("//") || resolved.startsWith("/")) {
                    withContext(Dispatchers.IO) {
                        val client = okhttp3.OkHttpClient()
                        val req = Request.Builder().url(ApiClient.resolveUrl(resolved)).header("User-Agent", "Mozilla/5.0").build()
                        client.newCall(req).execute().use { resp -> resp.body?.string().orEmpty() }
                    }
                } else resolved
            }.onSuccess { body ->
                val imgs = extractImages(body)
                val finalImgs = if (imgs.isNotEmpty()) imgs else body.lines().map { it.trim() }.filter { it.startsWith("http") }
                if (finalImgs.isNotEmpty()) {
                    images = finalImgs
                    ReadingStore.writeCache(context, "comic", mangaId, cacheId, finalImgs.joinToString("\n"))
                    // 预缓存下一章
                    val next = list.getOrNull(index + 1)
                    if (next != null) {
                        val nextId = next.id.takeIf { it > 0 } ?: (index + 1)
                        val nextCached = ReadingStore.readCache(context, "comic", mangaId, nextId)
                        if (nextCached.isNullOrBlank()) {
                            scope.launch {
                                runCatching {
                                    val rawN = next.url.trim()
                                    if (rawN.isNotBlank()) {
                                        val resolvedN = repo.resolveReaderContent(rawN, mid = 12, from = sources.getOrNull(srcIdx)?.from.orEmpty())
                                        val isImgList = resolvedN.lines().all { it.isBlank() || it.trim().startsWith("http") || it.trim().startsWith("//") || it.trim().startsWith("/") } && Regex("""\.(jpg|jpeg|png|webp|gif)""", RegexOption.IGNORE_CASE).containsMatchIn(resolvedN)
                                        val bodyN = if ((resolvedN.startsWith("http") || resolvedN.startsWith("//") || resolvedN.startsWith("/")) && !isImgList) {
                                            withContext(Dispatchers.IO) {
                                                val client = okhttp3.OkHttpClient()
                                                val req = Request.Builder().url(ApiClient.resolveUrl(resolvedN)).header("User-Agent", "Mozilla/5.0").build()
                                                client.newCall(req).execute().use { resp -> resp.body?.string().orEmpty() }
                                            }
                                        } else resolvedN
                                        val imgsN = extractImages(bodyN)
                                        val finalN = if (imgsN.isNotEmpty()) imgsN else bodyN.lines().map { it.trim() }.filter { it.startsWith("http") }
                                        if (finalN.isNotEmpty()) ReadingStore.writeCache(context, "comic", mangaId, nextId, finalN.joinToString("\n"))
                                    }
                                }
                            }
                        }
                    }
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

    LaunchedEffect(chapters) {
        if (chapters.isNotEmpty() && !reading) {
            openChapter(chapterIndex.coerceIn(0, chapters.size - 1))
        }
    }
    LaunchedEffect(images) {
        if (images.isEmpty()) return@LaunchedEffect
        val loader = context.imageLoader
        images.take(6).forEach { url -> loader.enqueue(ImageRequest.Builder(context).data(ApiClient.resolveUrl(url)).build()) }
    }

    val current = chapters.getOrNull(chapterIndex)

    Scaffold(containerColor = Color.Transparent) { inner ->
        Box(Modifier.fillMaxSize().padding(inner)) {
            when {
                loading -> Box(Modifier.fillMaxSize()) {
                    IconButton(onClick = onBack, modifier = Modifier.statusBarsPadding().padding(4.dp).align(Alignment.TopStart)) { AppIcon("arrow_back_rounded", contentDescription = "返回") }
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }
                error != null -> Box(Modifier.fillMaxSize()) {
                    IconButton(onClick = onBack, modifier = Modifier.statusBarsPadding().padding(4.dp).align(Alignment.TopStart)) { AppIcon("arrow_back_rounded", contentDescription = "返回") }
                    Text(error ?: "加载失败", modifier = Modifier.align(Alignment.Center))
                }
                !reading -> {
                    Column(Modifier.fillMaxSize()) {
                        TopAppBar(title = { Text(title, maxLines = 1) }, navigationIcon = { IconButton(onClick = onBack) { AppIcon("arrow_back_rounded", contentDescription = "返回") } })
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
                loadingChapter -> Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Color.White) }
                readError != null -> Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) { Text(readError ?: "加载失败", color = Color.White) }
                images.isEmpty() -> Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) { Text("无图片", color = Color.White) }
                else -> {
                    Box(Modifier.fillMaxSize().background(Color.Black)) {
                        if (mode == "scroll") {
                            LazyColumn(Modifier.fillMaxSize()) {
                                itemsIndexed(images) { _, img ->
                                    AsyncImage(
                                        model = ApiClient.resolveUrl(img),
                                        contentDescription = null,
                                        modifier = Modifier.fillMaxWidth().clickable(
                                            indication = null,
                                            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                                        ) { showControls = !showControls },
                                        contentScale = ContentScale.FillWidth
                                    )
                                }
                                item { Spacer(Modifier.height(80.dp)) }
                            }
                        } else {
                            val pagerState = rememberPagerState(pageCount = { images.size })
                            LaunchedEffect(pagerState.currentPage, chapterIndex) { ReadingStore.saveProgress(context, progressKey, chapterIndex, pagerState.currentPage) }
                            Box(Modifier.fillMaxSize()) {
                                HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
                                    AsyncImage(model = ApiClient.resolveUrl(images[page]), contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                                }
                                val tapL = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                                val tapM = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                                val tapR = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                                Row(Modifier.fillMaxSize()) {
                                    Box(Modifier.weight(1f).fillMaxHeight().clickable(indication = null, interactionSource = tapL) {
                                        scope.launch { val prev = pagerState.currentPage - 1; if (prev >= 0) pagerState.animateScrollToPage(prev) else if (chapterIndex > 0) openChapter(chapterIndex - 1) }
                                    })
                                    Box(Modifier.weight(1f).fillMaxHeight().clickable(indication = null, interactionSource = tapM) { showControls = !showControls })
                                    Box(Modifier.weight(1f).fillMaxHeight().clickable(indication = null, interactionSource = tapR) {
                                        scope.launch { val next = pagerState.currentPage + 1; if (next < images.size) pagerState.animateScrollToPage(next) else if (chapterIndex < chapters.size - 1) openChapter(chapterIndex + 1) }
                                    })
                                }
                            }
                            Text("${pagerState.currentPage + 1}/${images.size}", color = Color.White, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 78.dp).background(Color.Black.copy(alpha = 0.45f), shape = MaterialTheme.shapes.small).padding(horizontal = 10.dp, vertical = 4.dp))
                        }

                        if (showControls) {
                            Surface(color = Color.Black.copy(alpha = 0.60f), modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter)) {
                                Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 4.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = onBack) { AppIcon("arrow_back_rounded", contentDescription = "返回", tint = Color.White) }
                                    Text(current?.name ?: title, modifier = Modifier.weight(1f), maxLines = 1, style = MaterialTheme.typography.titleMedium, color = Color.White)
                                    IconButton(onClick = { scope.launch { runCatching { interactionRepo.toggleFavorite(mangaId, title, "", mid = 12, currentlyFav = isFav) }.onSuccess { isFav = it } } }) { AppIcon(if (isFav) "favorite_rounded" else "favorite_border", contentDescription = "收藏", tint = if (isFav) Color(0xFFFF6B81) else Color.White) }
                                    IconButton(onClick = { showCatalog = true }) { AppIcon("menu_book_rounded", contentDescription = "目录", tint = Color.White) }
                                    IconButton(onClick = {
                                        if (images.isNotEmpty()) {
                                            com.example.myandroidapp.data.download.DownloadManager.enqueueComicChapter(
                                                context = context,
                                                comicTitle = title,
                                                chapterName = current?.name?.ifBlank { "章节${chapterIndex + 1}" } ?: "章节${chapterIndex + 1}",
                                                images = images,
                                                index = chapterIndex
                                            )
                                            android.widget.Toast.makeText(context, "已加入下载：${images.size}张图片", android.widget.Toast.LENGTH_SHORT).show()
                                        }
                                    }) { AppIcon("download_rounded", contentDescription = "下载", tint = Color.White) }
                                    IconButton(onClick = { val shareIntent = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, "我在看《$title》") }; context.startActivity(Intent.createChooser(shareIntent, "分享")) }) { AppIcon("share_rounded", contentDescription = "分享", tint = Color.White) }
                                    IconButton(onClick = { showSettings = true }) { AppIcon("settings_rounded", contentDescription = "设置", tint = Color.White) }
                                }
                            }
                        }

                        if (showControls && chapters.isNotEmpty()) {
                            Surface(color = Color.Black.copy(alpha = 0.60f), modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter)) {
                                Column(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 10.dp).navigationBarsPadding()) {
                                    val chapterProgress = if (chapters.size <= 1) 1f else (chapterIndex.toFloat() / (chapters.size - 1).toFloat()).coerceIn(0f, 1f)
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        TextButton(onClick = { if (chapterIndex > 0) openChapter(chapterIndex - 1) }, enabled = chapterIndex > 0) {
                                            Text("上一话", color = Color.White.copy(alpha = if (chapterIndex > 0) 1f else 0.4f), fontSize = 13.sp)
                                        }
                                        Column(Modifier.weight(1f).padding(horizontal = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                            Slider(
                                                value = chapterProgress,
                                                onValueChange = { v ->
                                                    val target = ((chapters.size - 1).coerceAtLeast(0) * v).toInt().coerceIn(0, (chapters.size - 1).coerceAtLeast(0))
                                                    if (target != chapterIndex) openChapter(target)
                                                },
                                                valueRange = 0f..1f,
                                                colors = SliderDefaults.colors(
                                                    thumbColor = Color.White,
                                                    activeTrackColor = Color.White.copy(alpha = 0.85f),
                                                    inactiveTrackColor = Color.White.copy(alpha = 0.2f)
                                                )
                                            )
                                            Text("${(chapterProgress * 100).toInt()}% · 本章进度", fontSize = 11.sp, color = Color.White.copy(alpha = 0.7f))
                                        }
                                        TextButton(onClick = { if (chapterIndex < chapters.size - 1) openChapter(chapterIndex + 1) }, enabled = chapterIndex < chapters.size - 1) {
                                            Text("下一话", color = Color.White.copy(alpha = if (chapterIndex < chapters.size - 1) 1f else 0.4f), fontSize = 13.sp)
                                        }
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                                        ComicBottomMenuItem("menu_book_rounded", "目录") { showCatalog = true }
                                        ComicBottomMenuItem("swap_horiz_rounded", "换源") { showSourceSheet = true }
                                        ComicBottomMenuItem("settings_rounded", "设置") { showSettings = true }
                                    }
                                }
                            }
                        }

                        if (brightness < 1f) { Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = (1f - brightness).coerceIn(0f, 0.7f)))) }
                    }
                }
            }
        }
    }

    if (showCatalog) {
        ModalBottomSheet(onDismissRequest = { showCatalog = false }) {
            Text("目录（${chapters.size}章）", modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp), fontWeight = FontWeight.Bold)
            LazyColumn(Modifier.fillMaxHeight(0.7f), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(chapters) { index, ch ->
                    val isCurrent = index == chapterIndex
                    Surface(tonalElevation = if (isCurrent) 2.dp else 0.dp, color = if (isCurrent) MaterialTheme.colorScheme.primaryContainer else Color.Transparent, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth().clickable { showCatalog = false; openChapter(index) }) {
                        Text(ch.name.ifBlank { "章节 ${index + 1}" }, modifier = Modifier.padding(12.dp), color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
    }

    if (showSourceSheet) {
        ModalBottomSheet(onDismissRequest = { showSourceSheet = false }) {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Text("换源", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Spacer(Modifier.height(12.dp))
                if (sources.isEmpty()) {
                    Text("暂无可用来源", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    sources.forEachIndexed { i, src ->
                        val selected = i == sourceIndex
                        Row(
                            Modifier.fillMaxWidth().clickable {
                                val target = chapterIndex.coerceIn(0, (src.chapters.size - 1).coerceAtLeast(0))
                                showSourceSheet = false
                                openChapter(target, i)
                            }.padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(src.label, color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal, modifier = Modifier.weight(1f))
                            Text("共${src.chapters.size}章", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (i < sources.lastIndex) HorizontalDivider()
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }

    if (showSettings) {
        ModalBottomSheet(onDismissRequest = { showSettings = false }) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("阅读设置", fontWeight = FontWeight.Bold)
                Text("阅读模式")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilterChip(selected = mode == "page", onClick = { mode = "page" }, label = { Text("翻页") })
                    FilterChip(selected = mode == "scroll", onClick = { mode = "scroll" }, label = { Text("滚动") })
                }
                Text("亮度：${(brightness * 100).toInt()}%")
                Slider(value = brightness, onValueChange = { brightness = it }, valueRange = 0.3f..1f)
                if (sources.size > 1) {
                    Text("来源")
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        sources.forEachIndexed { i, src ->
                            FilterChip(selected = sourceIndex == i, onClick = { val target = chapterIndex.coerceIn(0, (src.chapters.size - 1).coerceAtLeast(0)); showSettings = false; openChapter(target, i) }, label = { Text(src.label) })
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}


@Composable
private fun ComicBottomMenuItem(icon: String, label: String, onClick: () -> Unit) {
    androidx.compose.foundation.layout.Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 6.dp)
    ) {
        com.example.myandroidapp.ui.icon.AppIcon(icon, contentDescription = label, tint = Color.White, size = 24.sp)
        Spacer(Modifier.height(4.dp))
        Text(label, color = Color.White, fontSize = 12.sp)
    }
}
