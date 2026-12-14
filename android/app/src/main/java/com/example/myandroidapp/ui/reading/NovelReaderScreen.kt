package com.example.myandroidapp.ui.reading

import com.example.myandroidapp.ui.icon.AppIcon
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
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
import kotlin.math.ceil
import kotlin.math.max

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NovelReaderScreen(artId: Int, title: String, initialChapterIndex: Int = -1, onBack: () -> Unit) {
    val context = LocalContext.current
    val repo = remember { ReadingRepository() }
    val interactionRepo = remember { InteractionRepository() }
    val scope = rememberCoroutineScope()
    var chapters by remember { mutableStateOf<List<BookChapter>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var chapterIndex by remember { mutableIntStateOf(if (initialChapterIndex >= 0) initialChapterIndex else ReadingStore.getChapterIndex(context, ReadingStore.key("novel", artId))) }
    var chapterText by remember { mutableStateOf("") }
    var reading by remember { mutableStateOf(false) }
    var loadingChapter by remember { mutableStateOf(false) }
    val scrollState = rememberScrollState()
    val progressKey = ReadingStore.key("novel", artId)

    var fontSize by remember { mutableFloatStateOf(16f * ReadingStore.getFontScale(context, "novel")) }
    var brightness by remember { mutableFloatStateOf(ReadingStore.getBrightness(context, "novel")) } // 0.3 - 1.0
    var pageMode by remember { mutableStateOf(ReadingStore.getMode(context, "novel", "scroll")) } // scroll / page
    var showSettings by remember { mutableStateOf(false) }

    LaunchedEffect(fontSize) { ReadingStore.setFontScale(context, "novel", fontSize / 16f) }
    LaunchedEffect(brightness) { ReadingStore.setBrightness(context, "novel", brightness) }
    LaunchedEffect(pageMode) { ReadingStore.setMode(context, "novel", pageMode) }

    LaunchedEffect(artId) {
        runCatching { repo.fetchNovelChapters(artId) }
            .onSuccess {
                chapters = it
                chapterIndex = chapterIndex.coerceIn(0, (it.size - 1).coerceAtLeast(0))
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

    fun openChapter(index: Int) {
        val ch = chapters.getOrNull(index) ?: return
        chapterIndex = index
        reading = true
        loadingChapter = true
        chapterText = ""
        ReadingStore.saveProgress(context, progressKey, index, 0)
        scope.launch {
            // 云端进度上报（基础）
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
                // 先尝试后端解析（兼容需要解析的章节）
                val resolved = repo.resolveReaderContent(raw, mid = 2)
                val contentSource = if (resolved.startsWith("http")) {
                    withContext(Dispatchers.IO) {
                        val client = okhttp3.OkHttpClient()
                        val req = Request.Builder().url(ApiClient.resolveUrl(resolved)).header("User-Agent", "Mozilla/5.0").build()
                        client.newCall(req).execute().use { resp -> resp.body?.string().orEmpty() }
                    }
                } else {
                    // 解析接口直接返回了内容
                    resolved
                }
                parseNovelText(contentSource).ifBlank { "暂无内容（可能需要后端解析/鉴权）" }
            }.getOrElse { "加载失败：${it.message}" }
            chapterText = text
            if (!text.startsWith("加载失败") && !text.startsWith("暂无内容")) {
                ReadingStore.writeCache(context, "novel", artId, cacheId, text)
            }
            loadingChapter = false
            scrollState.scrollTo(0)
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

    var showControls by remember { mutableStateOf(true) }

    Scaffold(containerColor = androidx.compose.ui.graphics.Color.Transparent) { inner ->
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
                else -> {
                    // 阅读内容（点击切换控制栏）
                    Box(Modifier.fillMaxSize().clickable { showControls = !showControls }) {
                        if (pageMode == "page" && pages.isNotEmpty()) {
                            val pagerState = rememberPagerState(pageCount = { pages.size })
                            LaunchedEffect(chapterIndex) { pagerState.scrollToPage(0) }
                            Column(Modifier.fillMaxSize()) {
                                HorizontalPager(state = pagerState, modifier = Modifier.weight(1f)) { p ->
                                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 20.dp)) {
                                        Text(pages[p], fontSize = fontSize.sp, lineHeight = (fontSize * 1.8f).sp)
                                    }
                                }
                                Text("${pagerState.currentPage + 1}/${pages.size} 页", modifier = Modifier.align(Alignment.CenterHorizontally).padding(6.dp), style = MaterialTheme.typography.bodySmall)
                            }
                        } else {
                            Column(Modifier.fillMaxSize().verticalScroll(scrollState).padding(horizontal = 16.dp, vertical = 20.dp)) {
                                Text(chapterText, fontSize = fontSize.sp, lineHeight = (fontSize * 1.8f).sp)
                                Spacer(Modifier.height(48.dp))
                            }
                        }

                        // 顶部控制栏
                        if (showControls) {
                            Surface(color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f), tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter)) {
                                Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 4.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = { if (reading) { reading = false; showControls = true } else onBack() }) { AppIcon("arrow_back_rounded", contentDescription = "返回") }
                                    Text(current?.name ?: title, modifier = Modifier.weight(1f), maxLines = 1, style = MaterialTheme.typography.titleMedium)
                                    IconButton(onClick = { showSettings = true }) { AppIcon("settings_rounded", contentDescription = "设置") }
                                }
                            }
                        }

                        // 底部控制栏
                        if (showControls && chapters.isNotEmpty()) {
                            Surface(color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f), tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter)) {
                                Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
                                    Text("${chapterIndex + 1} / ${chapters.size}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(Modifier.height(6.dp))
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        TextButton(onClick = { if (chapterIndex > 0) openChapter(chapterIndex - 1) }, enabled = chapterIndex > 0) { Text("上一章") }
                                        TextButton(onClick = { reading = false; showControls = true }) { Text("目录") }
                                        TextButton(onClick = { if (chapterIndex < chapters.size - 1) openChapter(chapterIndex + 1) }, enabled = chapterIndex < chapters.size - 1) { Text("下一章") }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 亮度遮罩
            if (brightness < 1f) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = (1f - brightness).coerceIn(0f, 0.7f))))
            }
        }
    }

    if (showSettings) {
        ModalBottomSheet(onDismissRequest = { showSettings = false }) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("阅读设置", fontWeight = FontWeight.Bold)
                Text("字号：${fontSize.toInt()}")
                Slider(value = fontSize, onValueChange = { fontSize = it }, valueRange = 14f..28f)
                Text("亮度：${(brightness * 100).toInt()}%")
                Slider(value = brightness, onValueChange = { brightness = it }, valueRange = 0.3f..1f)
                Text("翻页模式")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilterChip(selected = pageMode == "scroll", onClick = { pageMode = "scroll" }, label = { Text("滚动") })
                    FilterChip(selected = pageMode == "page", onClick = { pageMode = "page" }, label = { Text("翻页") })
                }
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
