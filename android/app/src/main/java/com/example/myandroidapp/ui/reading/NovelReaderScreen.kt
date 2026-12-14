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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myandroidapp.data.api.ApiClient
import com.example.myandroidapp.data.reading.ReadingStore
import com.example.myandroidapp.data.repository.BookChapter
import com.example.myandroidapp.data.repository.InteractionRepository
import com.example.myandroidapp.data.repository.ReadingRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request
import kotlin.math.max

private enum class NovelBgMode(val label: String, val bg: Color, val fg: Color) {
    Day("日间", Color(0xFFF7F4EC), Color(0xFF222222)),
    Night("夜间", Color(0xFF171717), Color(0xFFD8D8D8)),
    Sepia("护眼", Color(0xFFEDE4D3), Color(0xFF3A2F23))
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
    var reading by remember { mutableStateOf(false) }
    var loadingChapter by remember { mutableStateOf(false) }
    val scrollState = rememberScrollState()
    val progressKey = ReadingStore.key("novel", artId)

    var fontSize by remember { mutableFloatStateOf(18f * ReadingStore.getFontScale(context, "novel")) }
    var brightness by remember { mutableFloatStateOf(ReadingStore.getBrightness(context, "novel")) } // 0.3 - 1.0
    var pageMode by remember { mutableStateOf(ReadingStore.getMode(context, "novel", "scroll")) } // scroll / page
    var bgMode by remember { mutableStateOf(runCatching { NovelBgMode.valueOf(context.getSharedPreferences("novel_reader", 0).getString("bg_mode", "Day") ?: "Day") }.getOrDefault(NovelBgMode.Day)) }
    var showSettings by remember { mutableStateOf(false) }
    var showCatalog by remember { mutableStateOf(false) }
    var showControls by remember { mutableStateOf(true) }
    var isFav by remember { mutableStateOf(false) }

    DisposableEffect(activity) {
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }

    LaunchedEffect(fontSize) { ReadingStore.setFontScale(context, "novel", fontSize / 18f) }
    LaunchedEffect(brightness) { ReadingStore.setBrightness(context, "novel", brightness) }
    LaunchedEffect(pageMode) { ReadingStore.setMode(context, "novel", pageMode) }
    LaunchedEffect(bgMode) { context.getSharedPreferences("novel_reader", 0).edit().putString("bg_mode", bgMode.name).apply() }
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
        reading = true
        loadingChapter = true
        chapterText = ""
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
            if (ok) {
                ReadingStore.writeCache(context, "novel", artId, cacheId, text)
            }
            loadingChapter = false
            scrollState.scrollTo(0)
            // 预缓存下一章（不阻塞当前阅读）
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
                                    if (tN.isNotBlank() && !tN.startsWith("暂无内容")) {
                                        ReadingStore.writeCache(context, "novel", artId, nextId, tN)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    LaunchedEffect(chapters) {
        if (chapters.isNotEmpty() && !reading) {
            openChapter(chapterIndex.coerceIn(0, chapters.size - 1))
        }
    }
    LaunchedEffect(scrollState.value, chapterIndex, reading) {
        if (reading) ReadingStore.saveProgress(context, progressKey, chapterIndex, scrollState.value)
    }

    val current = chapters.getOrNull(chapterIndex)
    val pages = remember(chapterText, fontSize) {
        if (chapterText.isBlank()) emptyList() else splitNovelPages(chapterText, charsPerPage = max(300, (1200 - (fontSize - 16).toInt() * 30)))
    }
    val bg = bgMode.bg
    val fg = bgMode.fg

    Scaffold(containerColor = Color.Transparent) { inner ->
        Box(Modifier.fillMaxSize().padding(inner).background(bg)) {
            when {
                loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                error != null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) { Text(error ?: "加载失败", color = fg); Spacer(Modifier.height(8.dp)); Button(onClick = { loading = true; error = null; scope.launch { runCatching { repo.fetchNovelChapterSources(artId) }.onSuccess { sources = it; sourceIndex = 0; loading = false }.onFailure { error = it.message; loading = false } } }) { Text("重试") } }
                }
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
                else -> {
                    Box(Modifier.fillMaxSize().clickable { showControls = !showControls }) {
                        if (pageMode == "page" && pages.isNotEmpty()) {
                            val pagerState = rememberPagerState(pageCount = { pages.size })
                            LaunchedEffect(chapterIndex) { pagerState.scrollToPage(0) }
                            Column(Modifier.fillMaxSize()) {
                                HorizontalPager(state = pagerState, modifier = Modifier.weight(1f)) { p ->
                                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 24.dp)) {
                                        if (p == 0) {
                                            Text(current?.name ?: title, fontSize = (fontSize + 4).sp, fontWeight = FontWeight.Bold, color = fg)
                                            Spacer(Modifier.height(16.dp))
                                        }
                                        Text(pages[p], fontSize = fontSize.sp, lineHeight = (fontSize * 1.8f).sp, color = fg)
                                    }
                                }
                                Text("${pagerState.currentPage + 1}/${pages.size} 页", modifier = Modifier.align(Alignment.CenterHorizontally).padding(6.dp), style = MaterialTheme.typography.bodySmall, color = fg.copy(alpha = 0.7f))
                            }
                        } else {
                            Column(Modifier.fillMaxSize().verticalScroll(scrollState).padding(horizontal = 18.dp, vertical = 24.dp)) {
                                Text(current?.name ?: title, fontSize = (fontSize + 4).sp, fontWeight = FontWeight.Bold, color = fg)
                                Spacer(Modifier.height(16.dp))
                                Text(chapterText, fontSize = fontSize.sp, lineHeight = (fontSize * 1.8f).sp, color = fg)
                                Spacer(Modifier.height(56.dp))
                            }
                        }

                        val controlBg = if (bgMode == NovelBgMode.Night) Color(0xFF1E1E1E).copy(alpha = 0.96f) else MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)
                        val controlFg = if (bgMode == NovelBgMode.Night) Color(0xFFE6E6E6) else MaterialTheme.colorScheme.onSurface
                        if (showControls) {
                            Surface(color = controlBg, tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter)) {
                                Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 4.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = { if (reading) { reading = false; showControls = true } else onBack() }) { AppIcon("arrow_back_rounded", contentDescription = "返回", tint = controlFg) }
                                    Text(current?.name ?: title, modifier = Modifier.weight(1f), maxLines = 1, style = MaterialTheme.typography.titleMedium, color = controlFg)
                                    IconButton(onClick = {
                                        scope.launch { runCatching { interactionRepo.toggleFavorite(artId, title, "", mid = 2, currentlyFav = isFav) }.onSuccess { isFav = it } }
                                    }) { AppIcon(if (isFav) "favorite_rounded" else "favorite_border", contentDescription = "收藏", tint = if (isFav) Color(0xFFFF6B81) else controlFg) }
                                    IconButton(onClick = { showCatalog = true }) { AppIcon("menu_book_rounded", contentDescription = "目录", tint = controlFg) }
                                    IconButton(onClick = {
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, "我在看《$title》") }
                                        context.startActivity(Intent.createChooser(shareIntent, "分享"))
                                    }) { AppIcon("share_rounded", contentDescription = "分享", tint = controlFg) }
                                    IconButton(onClick = { showSettings = true }) { AppIcon("settings_rounded", contentDescription = "设置", tint = controlFg) }
                                }
                            }
                        }

                        if (showControls && chapters.isNotEmpty()) {
                            Surface(color = controlBg, tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter)) {
                                Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("${chapterIndex + 1}", style = MaterialTheme.typography.bodySmall, color = controlFg.copy(alpha = 0.75f))
                                        Slider(
                                            value = chapterIndex.toFloat(),
                                            onValueChange = { v -> chapterIndex = v.toInt() },
                                            onValueChangeFinished = { openChapter(chapterIndex.coerceIn(0, chapters.size - 1)) },
                                            valueRange = 0f..(chapters.size - 1).coerceAtLeast(0).toFloat(),
                                            modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                                        )
                                        Text("${chapters.size}", style = MaterialTheme.typography.bodySmall, color = controlFg.copy(alpha = 0.75f))
                                    }
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        TextButton(onClick = { if (chapterIndex > 0) openChapter(chapterIndex - 1) }, enabled = chapterIndex > 0) { Text("上一章") }
                                        TextButton(onClick = { showCatalog = true }) { Text("目录") }
                                        TextButton(onClick = { if (chapterIndex < chapters.size - 1) openChapter(chapterIndex + 1) }, enabled = chapterIndex < chapters.size - 1) { Text("下一章") }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (brightness < 1f) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = (1f - brightness).coerceIn(0f, 0.7f))))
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

    if (showSettings) {
        ModalBottomSheet(onDismissRequest = { showSettings = false }) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("阅读设置", fontWeight = FontWeight.Bold)
                Text("字号：${fontSize.toInt()}")
                Slider(value = fontSize, onValueChange = { fontSize = it }, valueRange = 14f..30f)
                Text("亮度：${(brightness * 100).toInt()}%")
                Slider(value = brightness, onValueChange = { brightness = it }, valueRange = 0.3f..1f)
                Text("背景")
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    NovelBgMode.entries.forEach { m ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { bgMode = m }) {
                            Box(
                                Modifier.size(34.dp).background(m.bg, RoundedCornerShape(17.dp))
                                    .then(if (bgMode == m) Modifier.background(m.bg, RoundedCornerShape(17.dp)) else Modifier)
                            ) {
                                Box(Modifier.fillMaxSize().padding(2.dp).background(m.bg, RoundedCornerShape(16.dp)))
                                if (bgMode == m) Box(Modifier.align(Alignment.Center).size(10.dp).background(MaterialTheme.colorScheme.primary, RoundedCornerShape(5.dp)))
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(m.label, fontSize = 12.sp, color = if (bgMode == m) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Text("翻页模式")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilterChip(selected = pageMode == "scroll", onClick = { pageMode = "scroll" }, label = { Text("滚动") })
                    FilterChip(selected = pageMode == "page", onClick = { pageMode = "page" }, label = { Text("翻页") })
                }
                if (sources.size > 1) {
                    Text("来源")
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        sources.forEachIndexed { i, src ->
                            FilterChip(selected = sourceIndex == i, onClick = { val target = chapterIndex.coerceIn(0, (src.chapters.size - 1).coerceAtLeast(0)); showSettings = false; openChapter(target, i) }, label = { Text(src.label) })
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                OutlinedButton(onClick = {
                    val ch = chapters.getOrNull(chapterIndex)
                    val cacheId = ch?.id?.takeIf { it > 0 } ?: chapterIndex
                    if (chapterText.isNotBlank()) {
                        ReadingStore.writeCache(context, "novel", artId, cacheId, chapterText)
                        android.widget.Toast.makeText(context, "本章已缓存", android.widget.Toast.LENGTH_SHORT).show()
                    }
                }, modifier = Modifier.fillMaxWidth()) { Text("缓存本章（下载）") }
                Spacer(Modifier.height(20.dp))
            }
        }
    }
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
