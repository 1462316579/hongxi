package com.example.myandroidapp.ui.reading

import android.app.Activity
import android.content.Intent
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.viewinterop.AndroidView
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myandroidapp.data.api.ApiClient
import com.example.myandroidapp.data.reading.ReadingStore
import com.example.myandroidapp.data.repository.InteractionRepository
import com.example.myandroidapp.data.repository.ReadingRepository
import com.example.myandroidapp.ui.icon.AppIcon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request
import kotlin.math.max

private enum class NovelBgMode(val bg: Color, val fg: Color) {
    Day(Color(0xFFF7F4EC), Color(0xFF1E2430)),
    Night(Color(0xFF111318), Color(0xFFE5E7EB)),
    Sepia(Color(0xFFE9DCC3), Color(0xFF3A2F23)),
    Green(Color(0xFFDCE8D2), Color(0xFF243126))
}

private enum class TurnMode(val label: String) {
    Simulation("仿真"),
    Cover("覆盖"),
    Slide("平移"),
    Vertical("上下")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NovelReaderScreen(artId: Int, title: String, initialChapterIndex: Int = -1, onBack: () -> Unit) {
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
    var chapterIndex by remember { mutableIntStateOf(if (initialChapterIndex >= 0) initialChapterIndex else ReadingStore.getChapterIndex(context, ReadingStore.key("novel", artId))) }
    var chapterText by remember { mutableStateOf("") }
    var loadingChapter by remember { mutableStateOf(false) }
    val scrollState = rememberScrollState()
    val progressKey = ReadingStore.key("novel", artId)

    var fontSize by remember { mutableFloatStateOf(18f * ReadingStore.getFontScale(context, "novel")) }
    var bgMode by remember {
        mutableStateOf(
            runCatching { NovelBgMode.valueOf(context.getSharedPreferences("novel_reader", 0).getString("bg_mode", "Day") ?: "Day") }
                .getOrDefault(NovelBgMode.Day)
        )
    }
    var turnMode by remember {
        mutableStateOf(
            runCatching { TurnMode.valueOf(context.getSharedPreferences("novel_reader", 0).getString("turn_mode", "Simulation") ?: "Simulation") }
                .getOrDefault(TurnMode.Simulation)
        )
    }
    var keepScreenOn by remember { mutableStateOf(context.getSharedPreferences("novel_reader", 0).getBoolean("keep_screen_on", true)) }
    var volumeKeyPaging by remember { mutableStateOf(context.getSharedPreferences("novel_reader", 0).getBoolean("volume_key_paging", true)) }
    var showSettings by remember { mutableStateOf(false) }
    var showCatalog by remember { mutableStateOf(false) }
    var showSourceSheet by remember { mutableStateOf(false) }
    var showOverlay by remember { mutableStateOf(false) }
    var isFav by remember { mutableStateOf(false) }
    var chapterProgress by remember { mutableFloatStateOf(0f) }
    var pagedTurn by remember { mutableStateOf<((Boolean) -> Unit)?>(null) } // true=next

    LaunchedEffect(volumeKeyPaging, showOverlay) {
        VolumeKeyBus.enabled = volumeKeyPaging && !showOverlay
    }
    DisposableEffect(Unit) {
        onDispose { VolumeKeyBus.enabled = false }
    }

    fun savePrefs() {
        context.getSharedPreferences("novel_reader", 0).edit()
            .putString("bg_mode", bgMode.name)
            .putString("turn_mode", turnMode.name)
            .putBoolean("keep_screen_on", keepScreenOn)
            .putBoolean("volume_key_paging", volumeKeyPaging)
            .apply()
    }

    DisposableEffect(activity, keepScreenOn) {
        if (keepScreenOn) activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }

    LaunchedEffect(fontSize) { ReadingStore.setFontScale(context, "novel", fontSize / 18f) }
    LaunchedEffect(artId) { isFav = interactionRepo.isFavorite(artId, 2) }

    LaunchedEffect(artId) {
        runCatching { repo.fetchNovelChapterSources(artId) }
            .onSuccess {
                sources = it
                sourceIndex = 0
                chapterIndex = chapterIndex.coerceIn(0, (it.firstOrNull()?.chapters?.size ?: 1) - 1).coerceAtLeast(0)
                loading = false
            }
            .onFailure { error = it.message; loading = false }
    }

    fun parseNovelText(raw: String): String {
        var t = raw
        val bodyMatch = Regex("""<(div|article|section)[^>]*(id|class)=["'][^"']*(content|chapter|read|article)[^"']*["'][^>]*>([\s\S]*?)</\1>""", RegexOption.IGNORE_CASE).find(t)
        if (bodyMatch != null) t = bodyMatch.groupValues[4]
        t = t.replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("</p>", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("<[^>]+>"), "")
            .replace("&nbsp;", " ").replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"")
            .replace(Regex("\n{3,}"), "\n\n").trim()
        return t
    }

    fun openChapter(index: Int, srcIdx: Int = sourceIndex) {
        val list = sources.getOrNull(srcIdx)?.chapters.orEmpty()
        val ch = list.getOrNull(index) ?: return
        sourceIndex = srcIdx
        chapterIndex = index
        loadingChapter = true
        chapterText = ""
        chapterProgress = 0f
        ReadingStore.saveProgress(context, progressKey, index, 0)
        scope.launch {
            interactionRepo.reportHistory(vodId = artId, name = title, pic = "", mid = 2, episodeIndex = index, progress = 0, context = context)
            val cacheId = ch.id.takeIf { it > 0 } ?: index
            val cached = ReadingStore.readCache(context, "novel", artId, cacheId)
            if (!cached.isNullOrBlank()) {
                chapterText = cached
                loadingChapter = false
                scrollState.scrollTo(0)
                return@launch
            }
            val text = runCatching {
                val raw = ch.url.trim()
                if (raw.isBlank()) return@runCatching "章节地址为空"
                val resolved = repo.resolveReaderContent(raw, mid = 2, from = sources.getOrNull(srcIdx)?.from.orEmpty())
                val contentSource = when {
                    resolved.startsWith("http") || resolved.startsWith("//") || resolved.startsWith("/") -> withContext(Dispatchers.IO) {
                        val client = okhttp3.OkHttpClient()
                        val req = Request.Builder().url(ApiClient.resolveUrl(resolved)).header("User-Agent", "Mozilla/5.0").build()
                        client.newCall(req).execute().use { resp -> resp.body?.string().orEmpty() }
                    }
                    else -> resolved
                }
                parseNovelText(contentSource).ifBlank { "暂无内容（可能需要后端解析/鉴权）" }
            }.getOrElse { "加载失败：${it.message}" }
            chapterText = text
            val ok = !text.startsWith("加载失败") && !text.startsWith("暂无内容")
            if (ok) ReadingStore.writeCache(context, "novel", artId, cacheId, text)
            loadingChapter = false
            scrollState.scrollTo(0)
            if (ok) {
                val next = list.getOrNull(index + 1)
                if (next != null) {
                    val nextId = next.id.takeIf { it > 0 } ?: (index + 1)
                    val nextCached = ReadingStore.readCache(context, "novel", artId, nextId)
                    if (nextCached.isNullOrBlank()) {
                        scope.launch {
                            runCatching {
                                val rawN = next.url.trim()
                                if (rawN.isNotBlank()) {
                                    val resolvedN = repo.resolveReaderContent(rawN, mid = 2, from = sources.getOrNull(srcIdx)?.from.orEmpty())
                                    val srcN = when {
                                        resolvedN.startsWith("http") || resolvedN.startsWith("//") || resolvedN.startsWith("/") -> withContext(Dispatchers.IO) {
                                            val client = okhttp3.OkHttpClient()
                                            val req = Request.Builder().url(ApiClient.resolveUrl(resolvedN)).header("User-Agent", "Mozilla/5.0").build()
                                            client.newCall(req).execute().use { resp -> resp.body?.string().orEmpty() }
                                        }
                                        else -> resolvedN
                                    }
                                    val tN = parseNovelText(srcN)
                                    if (tN.isNotBlank() && !tN.startsWith("暂无内容")) ReadingStore.writeCache(context, "novel", artId, nextId, tN)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    LaunchedEffect(chapters) {
        if (chapters.isNotEmpty() && chapterText.isBlank() && !loadingChapter) {
            openChapter(chapterIndex.coerceIn(0, chapters.size - 1))
        }
    }
    LaunchedEffect(scrollState.value, scrollState.maxValue, chapterIndex) {
        val maxV = scrollState.maxValue
        chapterProgress = if (maxV > 0) (scrollState.value.toFloat() / maxV.toFloat()).coerceIn(0f, 1f) else 0f
        ReadingStore.saveProgress(context, progressKey, chapterIndex, scrollState.value)
    }

    val showOverlayState = rememberUpdatedState(showOverlay)
    val volumeKeyPagingState = rememberUpdatedState(volumeKeyPaging)
    LaunchedEffect(Unit) {
        VolumeKeyBus.events.collect { keyCode ->
            if (!volumeKeyPagingState.value) return@collect
            if (showOverlayState.value) return@collect
            val next = keyCode == android.view.KeyEvent.KEYCODE_VOLUME_DOWN
            if (turnMode == TurnMode.Vertical || chapterText.isBlank()) {
                val maxV = scrollState.maxValue
                if (next) {
                    if (scrollState.value >= maxV - 10) {
                        if (chapterIndex < chapters.size - 1) openChapter(chapterIndex + 1)
                    } else {
                        val delta = (scrollState.viewportSize * 0.85f).toInt().coerceAtLeast(200)
                        scope.launch { scrollState.animateScrollTo((scrollState.value + delta).coerceAtMost(maxV)) }
                    }
                } else {
                    if (scrollState.value <= 10) {
                        if (chapterIndex > 0) openChapter(chapterIndex - 1)
                    } else {
                        val delta = (scrollState.viewportSize * 0.85f).toInt().coerceAtLeast(200)
                        scope.launch { scrollState.animateScrollTo((scrollState.value - delta).coerceAtLeast(0)) }
                    }
                }
            } else {
                pagedTurn?.invoke(next)
            }
        }
    }

    val current = chapters.getOrNull(chapterIndex)
    val pages = remember(chapterText, fontSize) {
        if (chapterText.isBlank()) emptyList() else splitNovelPages(chapterText, charsPerPage = max(300, (1200 - (fontSize - 16).toInt() * 30)))
    }
    val bg = bgMode.bg
    val fg = bgMode.fg
    val isDarkBg = bgMode == NovelBgMode.Night
    val barBg = if (isDarkBg) bg.copy(alpha = 0.96f) else Color.White
    val barFg = if (isDarkBg) Color.White else Color(0xFF1F2937)

    Scaffold(containerColor = bg) { inner ->
        Box(Modifier.fillMaxSize().padding(inner).background(bg)) {
            when {
                loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = fg) }
                error != null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(error ?: "加载失败", color = fg)
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = { loading = true; error = null; scope.launch { runCatching { repo.fetchNovelChapterSources(artId) }.onSuccess { sources = it; sourceIndex = 0; loading = false }.onFailure { error = it.message; loading = false } } }) { Text("重试") }
                    }
                }
                else -> {
                    // 阅读内容
                    Box(Modifier.fillMaxSize()) {
                        if (loadingChapter) {
                            Box(Modifier.fillMaxSize().clickable { showOverlay = !showOverlay }, contentAlignment = Alignment.Center) { CircularProgressIndicator(color = fg) }
                        } else if (turnMode == TurnMode.Vertical || chapterText.isBlank()) {
                            Column(
                                Modifier.fillMaxSize().verticalScroll(scrollState).clickable { showOverlay = !showOverlay }.padding(horizontal = 18.dp, vertical = 24.dp)
                            ) {
                                Text(current?.name ?: title, fontSize = (fontSize + 2).sp, fontWeight = FontWeight.Bold, color = fg, lineHeight = ((fontSize + 2) * 1.35f).sp)
                                Spacer(Modifier.height(16.dp))
                                Text(chapterText, fontSize = fontSize.sp, lineHeight = (fontSize * 1.8f).sp, color = fg)
                                Spacer(Modifier.height(56.dp))
                            }
                        } else {
                            val isSimulation = turnMode == TurnMode.Simulation
                            if (isSimulation) {
                                // 仿真翻页：原生自定义 View（贝塞尔曲线裁剪 + 阴影）
                                val curlRef = remember { mutableStateOf<PageCurlView?>(null) }
                                LaunchedEffect(chapterIndex, chapterText, pages.size) {
                                    pagedTurn = { next ->
                                        if (next) curlRef.value?.nextPage(true) else curlRef.value?.prevPage(true)
                                    }
                                }
                                Box(Modifier.fillMaxSize()) {
                                    AndroidView(
                                        factory = { ctx ->
                                            PageCurlView(ctx).apply {
                                                bgColor = android.graphics.Color.argb((bg.alpha*255).toInt(), (bg.red*255).toInt(), (bg.green*255).toInt(), (bg.blue*255).toInt())
                                                curlRef.value = this
                                                val pageList = pages
                                                val chapterName = current?.name ?: title
                                                provider = object : PageCurlView.PageProvider {
                                                    override fun pageCount(): Int = pageList.size.coerceAtLeast(1)
                                                    override fun drawPage(canvas: Canvas, index: Int, width: Int, height: Int) {
                                                        val p = Paint(Paint.ANTI_ALIAS_FLAG)
                                                        p.color = android.graphics.Color.argb((fg.alpha*255).toInt(), (fg.red*255).toInt(), (fg.green*255).toInt(), (fg.blue*255).toInt())
                                                        val padH = (18f * resources.displayMetrics.density)
                                                        val padV = (24f * resources.displayMetrics.density)
                                                        var y = padV
                                                        val maxW = width - padH * 2
                                                        if (index == 0) {
                                                            p.textSize = (fontSize + 2f) * resources.displayMetrics.scaledDensity
                                                            p.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                                                            y += p.textSize
                                                            y = drawWrappedText(canvas, chapterName, padH, y, maxW, p, (p.textSize * 1.35f))
                                                            y += 16f * resources.displayMetrics.density
                                                        }
                                                        p.textSize = fontSize * resources.displayMetrics.scaledDensity
                                                        p.typeface = Typeface.DEFAULT
                                                        p.color = android.graphics.Color.argb((fg.alpha*255).toInt(), (fg.red*255).toInt(), (fg.green*255).toInt(), (fg.blue*255).toInt())
                                                        val lineH = p.textSize * 1.8f
                                                        y += p.textSize
                                                        val text = pageList.getOrNull(index).orEmpty()
                                                        drawWrappedText(canvas, text, padH, y, maxW, p, lineH)
                                                    }
                                                    override fun onPageChanged(index: Int) {
                                                        if (index >= pageList.size - 1 && chapterIndex < chapters.size - 1) {
                                                            // 到末页继续下一章
                                                            post { openChapter(chapterIndex + 1) }
                                                        } else if (index <= 0 && chapterIndex > 0 && false) {
                                                            post { openChapter(chapterIndex - 1) }
                                                        }
                                                    }
                                                }
                                            }
                                        },
                                        modifier = Modifier.fillMaxSize(),
                                        update = { view ->
                                            view.bgColor = android.graphics.Color.argb((bg.alpha*255).toInt(), (bg.red*255).toInt(), (bg.green*255).toInt(), (bg.blue*255).toInt())
                                            val pageList = pages
                                            val chapterName = current?.name ?: title
                                            view.provider = object : PageCurlView.PageProvider {
                                                override fun pageCount(): Int = pageList.size.coerceAtLeast(1)
                                                override fun drawPage(canvas: Canvas, index: Int, width: Int, height: Int) {
                                                    val pnt = Paint(Paint.ANTI_ALIAS_FLAG)
                                                    pnt.color = android.graphics.Color.argb((fg.alpha*255).toInt(), (fg.red*255).toInt(), (fg.green*255).toInt(), (fg.blue*255).toInt())
                                                    val padH = (18f * view.resources.displayMetrics.density)
                                                    val padV = (24f * view.resources.displayMetrics.density)
                                                    var y = padV
                                                    val maxW = width - padH * 2
                                                    if (index == 0) {
                                                        pnt.textSize = (fontSize + 2f) * view.resources.displayMetrics.scaledDensity
                                                        pnt.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                                                        y += pnt.textSize
                                                        y = drawWrappedText(canvas, chapterName, padH, y, maxW, pnt, (pnt.textSize * 1.35f))
                                                        y += 16f * view.resources.displayMetrics.density
                                                    }
                                                    pnt.textSize = fontSize * view.resources.displayMetrics.scaledDensity
                                                    pnt.typeface = Typeface.DEFAULT
                                                    pnt.color = android.graphics.Color.argb((fg.alpha*255).toInt(), (fg.red*255).toInt(), (fg.green*255).toInt(), (fg.blue*255).toInt())
                                                    val lineH = pnt.textSize * 1.8f
                                                    y += pnt.textSize
                                                    val text = pageList.getOrNull(index).orEmpty()
                                                    drawWrappedText(canvas, text, padH, y, maxW, pnt, lineH)
                                                }
                                                override fun onPageChanged(index: Int) {
                                                    // no-op; chapter boundary handled by tap zones / volume
                                                }
                                            }
                                            view.onReachEnd = { if (chapterIndex < chapters.size - 1) openChapter(chapterIndex + 1) }
                                            view.onReachStart = { if (chapterIndex > 0) openChapter(chapterIndex - 1) }
                                            view.onCenterTap = { showOverlay = !showOverlay }
                                            view.invalidateCache()
                                            view.invalidate()
                                        }
                                    )
                                }
                            } else {
                                val pagerState = rememberPagerState(pageCount = { pages.size.coerceAtLeast(1) })
                                LaunchedEffect(chapterIndex, chapterText) { if (pages.isNotEmpty()) pagerState.scrollToPage(0) }
                                LaunchedEffect(pagerState, pages.size, chapterIndex, chapters.size) {
                                    pagedTurn = { next ->
                                        scope.launch {
                                            if (next) {
                                                val np = pagerState.currentPage + 1
                                                if (np < pages.size) pagerState.animateScrollToPage(np)
                                                else if (chapterIndex < chapters.size - 1) openChapter(chapterIndex + 1)
                                            } else {
                                                val pp = pagerState.currentPage - 1
                                                if (pp >= 0) pagerState.animateScrollToPage(pp)
                                                else if (chapterIndex > 0) openChapter(chapterIndex - 1)
                                            }
                                        }
                                    }
                                }
                                Box(Modifier.fillMaxSize()) {
                                    HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize(), userScrollEnabled = true) { p ->
                                        val pageOffset = ((pagerState.currentPage - p) + pagerState.currentPageOffsetFraction)
                                        val isCover = turnMode == TurnMode.Cover
                                        val pageMod = if (isCover) Modifier
                                            .fillMaxSize()
                                            .graphicsLayer {
                                                val t = pageOffset
                                                if (t < 0) {
                                                    translationX = size.width * t
                                                    shadowElevation = 10f
                                                } else {
                                                    translationX = 0f
                                                    shadowElevation = 0f
                                                }
                                            }
                                            .background(bg) else Modifier.fillMaxSize().background(bg)
                                        Box(pageMod) {
                                            Column(
                                                Modifier
                                                    .fillMaxSize()
                                                    .verticalScroll(rememberScrollState())
                                                    .padding(horizontal = 18.dp, vertical = 24.dp)
                                            ) {
                                                if (p == 0) {
                                                    Text(current?.name ?: title, fontSize = (fontSize + 2).sp, fontWeight = FontWeight.Bold, color = fg, lineHeight = ((fontSize + 2) * 1.35f).sp)
                                                    Spacer(Modifier.height(16.dp))
                                                }
                                                Text(pages.getOrNull(p).orEmpty(), fontSize = fontSize.sp, lineHeight = (fontSize * 1.8f).sp, color = fg)
                                                Spacer(Modifier.height(40.dp))
                                            }
                                        }
                                    }
                                    // 点击区域：左/中/右（对齐参考的翻页交互）
                                    val tapInteractionLeft = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                                    val tapInteractionMid = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                                    val tapInteractionRight = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                                    Row(Modifier.fillMaxSize()) {
                                        Box(Modifier.weight(1f).fillMaxHeight().clickable(indication = null, interactionSource = tapInteractionLeft) {
                                            scope.launch { val prev = pagerState.currentPage - 1; if (prev >= 0) pagerState.animateScrollToPage(prev) else if (chapterIndex > 0) openChapter(chapterIndex - 1) }
                                        })
                                        Box(Modifier.weight(1f).fillMaxHeight().clickable(indication = null, interactionSource = tapInteractionMid) { showOverlay = !showOverlay })
                                        Box(Modifier.weight(1f).fillMaxHeight().clickable(indication = null, interactionSource = tapInteractionRight) {
                                            scope.launch { val next = pagerState.currentPage + 1; if (next < pages.size) pagerState.animateScrollToPage(next) else if (chapterIndex < chapters.size - 1) openChapter(chapterIndex + 1) }
                                        })
                                    }
                                }
                            }
                        }
                    }

                    // 顶部遮罩（对齐 maccms10-app：返回 + 加入书架 + 下载）
                    if (showOverlay) {
                        Surface(color = barBg, tonalElevation = 0.dp, shadowElevation = 2.dp, modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter)) {
                            Row(
                                Modifier.fillMaxWidth().statusBarsPadding().padding(start = 4.dp, end = 8.dp, top = 4.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(onClick = onBack) {
                                    AppIcon("arrow_back_rounded", contentDescription = "返回", tint = barFg, size = 22.sp)
                                }
                                Spacer(Modifier.weight(1f))
                                TextButton(onClick = {
                                    scope.launch { runCatching { interactionRepo.toggleFavorite(artId, title, "", mid = 2, currentlyFav = isFav) }.onSuccess { isFav = it } }
                                }) {
                                    AppIcon(if (isFav) "bookmark_rounded" else "bookmark_border_rounded", contentDescription = null, tint = barFg, size = 20.sp)
                                    Spacer(Modifier.width(4.dp))
                                    Text("加入书架", color = barFg, fontSize = 14.sp)
                                }
                                IconButton(onClick = {
                                    val ch = chapters.getOrNull(chapterIndex)
                                    val cacheId = ch?.id?.takeIf { it > 0 } ?: chapterIndex
                                    if (chapterText.isNotBlank()) {
                                        ReadingStore.writeCache(context, "novel", artId, cacheId, chapterText)
                                        com.example.myandroidapp.data.download.DownloadManager.enqueueNovelChapter(
                                            context = context,
                                            novelTitle = title,
                                            chapterName = ch?.name?.ifBlank { "章节${chapterIndex + 1}" } ?: "章节${chapterIndex + 1}",
                                            content = chapterText,
                                            index = chapterIndex
                                        )
                                        android.widget.Toast.makeText(context, "本章已下载", android.widget.Toast.LENGTH_SHORT).show()
                                    }
                                }) {
                                    AppIcon("download_rounded", contentDescription = "下载", tint = barFg, size = 22.sp)
                                }
                            }
                        }
                    }

                    // 底部遮罩（对齐 maccms10-app：上一章/进度/下一章 + 目录/换源/设置）
                    if (showOverlay) {
                        Surface(color = barBg, tonalElevation = 0.dp, shadowElevation = 6.dp, modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter)) {
                            Column(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 10.dp).navigationBarsPadding()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    TextButton(onClick = { if (chapterIndex > 0) openChapter(chapterIndex - 1) }, enabled = chapterIndex > 0) {
                                        Text("上一章", color = barFg.copy(alpha = if (chapterIndex > 0) 1f else 0.4f), fontSize = 13.sp)
                                    }
                                    Column(Modifier.weight(1f).padding(horizontal = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                        Slider(
                                            value = chapterProgress.coerceIn(0f, 1f),
                                            onValueChange = { v ->
                                                chapterProgress = v
                                                val maxV = scrollState.maxValue
                                                if (maxV > 0) scope.launch { scrollState.scrollTo((maxV * v).toInt()) }
                                            },
                                            valueRange = 0f..1f,
                                            colors = SliderDefaults.colors(
                                                thumbColor = Color.White,
                                                activeTrackColor = barFg.copy(alpha = 0.85f),
                                                inactiveTrackColor = barFg.copy(alpha = 0.2f)
                                            )
                                        )
                                        Text("${(chapterProgress * 100).toInt()}% · 本章进度", fontSize = 11.sp, color = barFg.copy(alpha = 0.7f))
                                    }
                                    TextButton(onClick = { if (chapterIndex < chapters.size - 1) openChapter(chapterIndex + 1) }, enabled = chapterIndex < chapters.size - 1) {
                                        Text("下一章", color = barFg.copy(alpha = if (chapterIndex < chapters.size - 1) 1f else 0.4f), fontSize = 13.sp)
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                                    BottomMenuItem("menu_rounded", "目录", barFg) { showCatalog = true }
                                    BottomMenuItem("swap_horiz_rounded", "换源", barFg) { showSourceSheet = true }
                                    BottomMenuItem("settings_outlined", "设置", barFg) { showSettings = true }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCatalog) {
        ModalBottomSheet(onDismissRequest = { showCatalog = false }, containerColor = MaterialTheme.colorScheme.surface) {
            Text("目录 · ${chapters.size} 章", modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp), fontWeight = FontWeight.Bold, fontSize = 16.sp)
            LazyColumn(Modifier.fillMaxHeight(0.72f), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(chapters) { index, ch ->
                    val isCurrent = index == chapterIndex
                    Surface(
                        tonalElevation = 0.dp,
                        color = if (isCurrent) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f) else Color.Transparent,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth().clickable { showCatalog = false; openChapter(index) }
                    ) {
                        Text(
                            ch.name.ifBlank { "章节 ${index + 1}" },
                            modifier = Modifier.padding(12.dp),
                            color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal
                        )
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
                            Text("共${src.chapters.size}集", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text("阅读设置", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.height(16.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("字号", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                    Slider(
                        value = fontSize,
                        onValueChange = { fontSize = it },
                        valueRange = 14f..28f,
                        steps = 13,
                        modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                    )
                    Text("${fontSize.toInt()}", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                Spacer(Modifier.height(8.dp))
                Text("背景颜色", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                Spacer(Modifier.height(8.dp))
                Row {
                    listOf(NovelBgMode.Day, NovelBgMode.Night, NovelBgMode.Sepia, NovelBgMode.Green).forEach { mode ->
                        val selected = bgMode == mode
                        Box(
                            Modifier
                                .padding(end = 10.dp)
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(mode.bg)
                                .border(if (selected) 2.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f), CircleShape)
                                .clickable { bgMode = mode; savePrefs() }
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("屏幕常亮", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
                        Text("阅读时保持屏幕不息屏", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = keepScreenOn, onCheckedChange = { keepScreenOn = it; savePrefs() })
                }

                Spacer(Modifier.height(8.dp))
                Text("翻页", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TurnMode.entries.forEach { mode ->
                        FilterChip(
                            selected = turnMode == mode,
                            onClick = { turnMode = mode; savePrefs() },
                            label = { Text(mode.label) }
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("音量键翻页", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
                        Text("音量上键上一页，音量下键下一页", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = volumeKeyPaging, onCheckedChange = { volumeKeyPaging = it; savePrefs() })
                }

                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun BottomMenuItem(icon: String, label: String, fg: Color, onClick: () -> Unit) {
    Column(
        modifier = Modifier.clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AppIcon(icon, contentDescription = label, tint = fg, size = 24.sp)
        Spacer(Modifier.height(2.dp))
        Text(label, color = fg, fontSize = 12.sp)
    }
}

private fun drawWrappedText(canvas: android.graphics.Canvas, text: String, x: Float, startY: Float, maxWidth: Float, paint: android.graphics.Paint, lineHeight: Float): Float {
    var y = startY
    val paragraphs = text.replace("\r\n", "\n").split("\n")
    for (para in paragraphs) {
        if (para.isEmpty()) { y += lineHeight * 0.6f; continue }
        var i = 0
        while (i < para.length) {
            val count = paint.breakText(para, i, para.length, true, maxWidth, null)
            val end = (i + count).coerceAtMost(para.length)
            if (end <= i) break
            val line = para.substring(i, end)
            canvas.drawText(line, x, y, paint)
            y += lineHeight
            i = end
            if (y > canvas.height - lineHeight) return y
        }
    }
    return y
}

private fun splitNovelPages(text: String, charsPerPage: Int): List<String> {
    if (text.length <= charsPerPage) return listOf(text)
    val pages = mutableListOf<String>()
    var i = 0
    while (i < text.length) {
        val end = (i + charsPerPage).coerceAtMost(text.length)
        pages.add(text.substring(i, end))
        i = end
    }
    return pages
}
