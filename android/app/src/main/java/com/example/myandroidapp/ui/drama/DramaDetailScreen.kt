package com.example.myandroidapp.ui.drama

import com.example.myandroidapp.ui.icon.AppIcon
import android.app.Activity
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.view.ViewGroup
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.myandroidapp.data.repository.DramaRepository
import com.example.myandroidapp.data.repository.InteractionRepository
import com.example.myandroidapp.data.download.DownloadManager
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DramaDetailScreen(
    vodId: Int,
    onBack: () -> Unit,
    onOpenComments: (Int, Int) -> Unit = { _, _ -> },
    viewModel: DramaDetailViewModel = viewModel(),
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsState()
    val interactionRepo = remember { InteractionRepository() }
    var isFav by remember { mutableStateOf(false) }
    var isLiked by remember { mutableStateOf(false) }
    var likeCount by remember { mutableStateOf(0) }
    LaunchedEffect(vodId) {
        viewModel.load(vodId)
        isFav = interactionRepo.isFavorite(vodId, 13)
        runCatching { interactionRepo.isLiked(vodId, 13) }.onSuccess { isLiked = it }
    }

    val detail = state.detail
    val sources = detail?.playList.orEmpty()
    val source = sources.getOrNull(state.sourceIndex)
    val episodes = source?.episodes.orEmpty()

    LaunchedEffect(detail?.vodId, state.episodeIndex, state.sourceIndex) {
        val d = detail ?: return@LaunchedEffect
        interactionRepo.reportHistory(
            vodId = d.vodId,
            name = d.vodName,
            pic = d.vodPic,
            mid = 13,
            episodeIndex = state.episodeIndex,
            progress = 0,
            context = context
        )
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        when {
            state.loading -> {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center), color = Color.White)
            }
            state.error != null && detail == null -> {
                Column(
                    modifier = Modifier.align(Alignment.Center).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(state.error ?: "加载失败", color = Color.White)
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = { viewModel.load(vodId) }) { Text("重试") }
                }
            }
            detail == null -> {
                Text("暂无数据", color = Color.White, modifier = Modifier.align(Alignment.Center))
            }
            episodes.isEmpty() -> {
                Text("暂无选集", color = Color.White, modifier = Modifier.align(Alignment.Center))
                BackButton(onBack = onBack, modifier = Modifier.align(Alignment.TopStart).statusBarsPadding().padding(8.dp))
            }
            else -> {
                val pagerState = rememberPagerState(
                    initialPage = state.episodeIndex.coerceIn(0, (episodes.size - 1).coerceAtLeast(0)),
                    pageCount = { episodes.size }
                )
                val scope = rememberCoroutineScope()
                var showEpisodeSheet by remember { mutableStateOf(false) }
                var showSourceSheet by remember { mutableStateOf(false) }
                var isFullscreen by remember { mutableStateOf(false) }
                val activity = context as? Activity

                androidx.activity.compose.BackHandler(enabled = isFullscreen || showEpisodeSheet || showSourceSheet) {
                    when {
                        showSourceSheet -> showSourceSheet = false
                        showEpisodeSheet -> showEpisodeSheet = false
                        isFullscreen -> {
                            isFullscreen = false
                            activity?.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                        }
                        else -> onBack()
                    }
                }

                // 同步 pager -> viewmodel
                LaunchedEffect(pagerState.currentPage) {
                    if (pagerState.currentPage != state.episodeIndex) {
                        viewModel.selectEpisode(pagerState.currentPage)
                    }
                }
                // 同步 viewmodel -> pager（选集面板/源切换）
                LaunchedEffect(state.episodeIndex) {
                    if (pagerState.currentPage != state.episodeIndex) {
                        pagerState.scrollToPage(state.episodeIndex.coerceIn(0, (episodes.size - 1).coerceAtLeast(0)))
                    }
                }

                DisposableEffect(activity) {
                    activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    onDispose {
                        activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                    }
                }

                VerticalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize(),
                    beyondViewportPageCount = 0,
                    key = { index -> "${detail.vodId}-${state.sourceIndex}-$index" },
                ) { page ->
                    val ep = episodes[page]
                    DramaEpisodePlayerPage(
                        vodId = detail.vodId,
                        title = detail.vodName,
                        episodeName = ep.name.ifBlank { "第${page + 1}集" },
                        episodeUrl = ep.url,
                        sourceCode = source?.code.orEmpty(),
                        needsParse = source?.needsParse == true,
                        parseApi = source?.parseUrl.orEmpty(),
                        sourceIndex = state.sourceIndex,
                        episodeIndex = page,
                        isActive = pagerState.currentPage == page,
                        isFullscreen = isFullscreen,
                        onToggleFullscreen = {
                            isFullscreen = !isFullscreen
                            activity?.requestedOrientation = if (isFullscreen) {
                                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                            } else {
                                ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                            }
                        },
                        onOpenEpisodes = { showEpisodeSheet = true },
                        onSwitchSource = { if (sources.size > 1) showSourceSheet = true },
                    )
                }

                // 顶部返回
                BackButton(
                    onBack = onBack,
                    modifier = Modifier.align(Alignment.TopStart).statusBarsPadding().padding(8.dp)
                )

                // 右侧操作列（对齐 maccms10-app drama_page.dart）
                if (!isFullscreen) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 12.dp, bottom = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        ActionIconBubble(icon = "swap_horiz_rounded", text = "换源", tint = Color.White) {
                            if (sources.size > 1) showSourceSheet = true else android.widget.Toast.makeText(context, "暂无其他播放源", android.widget.Toast.LENGTH_SHORT).show()
                        }
                        ActionIconBubble(icon = "star_rounded", text = "收藏", tint = if (isFav) Color(0xFFFFC107) else Color.White) {
                            scope.launch {
                                runCatching { interactionRepo.toggleFavorite(detail.vodId, detail.vodName, detail.vodPic, mid = 13, currentlyFav = isFav) }
                                    .onSuccess { isFav = it; android.widget.Toast.makeText(context, if (it) "已收藏" else "已取消收藏", android.widget.Toast.LENGTH_SHORT).show() }
                                    .onFailure { android.widget.Toast.makeText(context, "操作失败", android.widget.Toast.LENGTH_SHORT).show() }
                            }
                        }
                        ActionIconBubble(icon = "chat_bubble_rounded", text = "评论", tint = Color.White) {
                            onOpenComments(detail.vodId, 13)
                        }
                        ActionIconBubble(icon = "favorite_rounded", text = "点赞", tint = if (isLiked) Color(0xFFFF5252) else Color.White) {
                            if (!isLiked) {
                                isLiked = true
                                likeCount += 1
                                scope.launch {
                                    runCatching { interactionRepo.toggleLike(detail.vodId, 13, currentlyLiked = false) }
                                        .onFailure {
                                            isLiked = false
                                            likeCount = (likeCount - 1).coerceAtLeast(0)
                                        }
                                }
                            }
                        }
                        ActionIconBubble(icon = "download_rounded", text = "下载", tint = Color.White) {
                            val ep = episodes.getOrNull(state.episodeIndex)
                            val url = ep?.url.orEmpty()
                            if (url.isNotBlank()) {
                                DownloadManager.enqueue(context, "${detail.vodName}-${ep?.name.orEmpty()}", url, vodName = detail.vodName, vodPic = detail.vodPic, vodId = detail.vodId, mid = 13, episodeName = ep?.name.orEmpty())
                                android.widget.Toast.makeText(context, "已加入下载任务", android.widget.Toast.LENGTH_SHORT).show()
                            } else {
                                android.widget.Toast.makeText(context, "暂无可下载地址", android.widget.Toast.LENGTH_SHORT).show()
                            }
                        }
                        ActionIconBubble(icon = "share_rounded", text = "分享", tint = Color.White) {
                            val shareIntent = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, "我在看《${detail.vodName}》") }
                            context.startActivity(Intent.createChooser(shareIntent, "分享"))
                        }
                    }
                }

                // 底部信息区（对齐 maccms10-app）
                if (!isFullscreen) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))))
                            .padding(start = 16.dp, end = 86.dp, bottom = 20.dp, top = 40.dp)
                    ) {
                        Text(detail.vodName, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(6.dp))
                        if (detail.vodBlurb.isNotBlank()) {
                            Text(detail.vodBlurb, color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { showEpisodeSheet = true },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("选集", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            Spacer(Modifier.width(6.dp))
                            Text("第 ${state.episodeIndex + 1}/${episodes.size} 集", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                            Spacer(Modifier.weight(1f))
                            AppIcon("chevron_right_rounded", contentDescription = null, tint = Color.White, size = 18.sp)
                        }
                    }
                }

                // 选集面板
                if (showEpisodeSheet) {
                    ModalBottomSheet(
                        onDismissRequest = { showEpisodeSheet = false },
                        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                        containerColor = Color(0xFF1E1E1E),
                    ) {
                        EpisodeSheetContent(
                            title = "选集 · ${episodes.size}集",
                            episodes = episodes.map { it.name },
                            selectedIndex = pagerState.currentPage,
                            onSelect = { index ->
                                showEpisodeSheet = false
                                scope.launch { pagerState.animateScrollToPage(index) }
                            }
                        )
                    }
                }

                // 换源面板
                if (showSourceSheet) {
                    ModalBottomSheet(
                        onDismissRequest = { showSourceSheet = false },
                        containerColor = Color(0xFF1E1E1E),
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                            Text("切换播放源", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Spacer(Modifier.height(12.dp))
                            sources.forEachIndexed { index, s ->
                                val selected = index == state.sourceIndex
                                Surface(
                                    color = if (selected) Color.White.copy(alpha = 0.12f) else Color.Transparent,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth().clickable {
                                        showSourceSheet = false
                                        viewModel.selectSource(index)
                                    }
                                ) {
                                    Text(
                                        text = s.displayName,
                                        color = if (selected) MaterialTheme.colorScheme.primary else Color.White,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(20.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DramaEpisodePlayerPage(
    vodId: Int,
    title: String,
    episodeName: String,
    episodeUrl: String,
    sourceCode: String,
    needsParse: Boolean,
    parseApi: String,
    sourceIndex: Int,
    episodeIndex: Int,
    isActive: Boolean,
    isFullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    onOpenEpisodes: () -> Unit,
    onSwitchSource: () -> Unit,
) {
    val context = LocalContext.current
    val repository = remember { DramaRepository() }
    var error by remember(episodeUrl, sourceCode, sourceIndex) { mutableStateOf<String?>(null) }
    var buffering by remember(episodeUrl, sourceCode, sourceIndex) { mutableStateOf(false) }
    var retryNonce by remember { mutableStateOf(0) }
    var showSettings by remember { mutableStateOf(false) }
    var selectedSpeed by remember { mutableStateOf(1.0f) }
    var resolvedUrl by remember(episodeUrl, sourceCode, sourceIndex) { mutableStateOf("") }

    val exoPlayer = remember {
        val httpFactory = androidx.media3.datasource.DefaultHttpDataSource.Factory()
            .setUserAgent("Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36")
            .setAllowCrossProtocolRedirects(true)
        val dataSourceFactory = androidx.media3.datasource.DefaultDataSource.Factory(context, httpFactory)
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(androidx.media3.exoplayer.source.DefaultMediaSourceFactory(dataSourceFactory))
            .build()
            .apply { playWhenReady = false }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                buffering = playbackState == Player.STATE_BUFFERING
            }
            override fun onPlayerError(e: PlaybackException) {
                error = "播放失败：${e.errorCodeName}"
                buffering = false
            }
        }
        exoPlayer.addListener(listener)
        onDispose { exoPlayer.removeListener(listener) }
    }

    LaunchedEffect(isActive, episodeUrl, sourceCode, needsParse, parseApi, retryNonce) {
        if (!isActive) {
            exoPlayer.pause()
            return@LaunchedEffect
        }
        val url = episodeUrl.trim().replace("\\/", "/")
        if (url.isBlank()) return@LaunchedEffect
        error = null
        buffering = true
        val resolved = repository.resolvePlayUrl(
            rawUrl = url,
            from = sourceCode,
            mid = 13,
            needsParse = needsParse,
            parseApi = parseApi,
        )
        if (resolved.isBlank()) {
            error = if (needsParse) "云端解析失败，请稍后重试" else "播放地址无效"
            buffering = false
            return@LaunchedEffect
        }
        resolvedUrl = resolved
        val mediaItemBuilder = MediaItem.Builder()
            .setUri(Uri.parse(resolved))
            .setMediaId("$vodId-$sourceIndex-$episodeIndex")
        val lower = resolved.lowercase().substringBefore('?').substringBefore('#')
        when {
            lower.contains(".m3u8") || lower.contains("m3u8") || lower.contains(".m3u") -> mediaItemBuilder.setMimeType(androidx.media3.common.MimeTypes.APPLICATION_M3U8)
            lower.contains(".mpd") -> mediaItemBuilder.setMimeType(androidx.media3.common.MimeTypes.APPLICATION_MPD)
            lower.contains(".mp4") -> mediaItemBuilder.setMimeType(androidx.media3.common.MimeTypes.VIDEO_MP4)
            lower.contains(".webm") -> mediaItemBuilder.setMimeType(androidx.media3.common.MimeTypes.VIDEO_WEBM)
            lower.contains(".flv") -> mediaItemBuilder.setMimeType("video/x-flv")
            else -> {
                // drama 常见为 HLS；无扩展名时优先按 HLS 尝试，避免容器识别失败
                if (!lower.endsWith(".mkv") && !lower.endsWith(".avi") && !lower.endsWith(".mov") && !lower.endsWith(".ts")) {
                    mediaItemBuilder.setMimeType(androidx.media3.common.MimeTypes.APPLICATION_M3U8)
                }
            }
        }
        val mediaItem = mediaItemBuilder.build()
        exoPlayer.stop()
        exoPlayer.clearMediaItems()
        exoPlayer.setMediaItem(mediaItem)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    DisposableEffect(Unit) { onDispose { exoPlayer.release() } }

    var isPlaying by remember { mutableStateOf(false) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(isActive) {
        while (isActive) {
            isPlaying = exoPlayer.isPlaying
            positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            durationMs = exoPlayer.duration.coerceAtLeast(0L)
            kotlinx.coroutines.delay(500)
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            modifier = Modifier.fillMaxSize(),
            update = { it.player = exoPlayer }
        )

        // 手势层：单击播放暂停 / 侧边长按倍速/上滑锁定 / 中间长按更多设置
        PlayerGestureOverlay(
            exoPlayer = exoPlayer,
            modifier = Modifier.fillMaxSize(),
            boostSpeed = 2.0f,
            onLongPressCenter = { if (isActive) showSettings = true },
            onTap = { if (isActive) { if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play() } }
        )

        if (buffering && error == null) {
            CircularProgressIndicator(modifier = Modifier.align(Alignment.Center), color = Color.White)
        }

        if (!isPlaying && !buffering && error == null && isActive) {
            IconButton(
                onClick = { exoPlayer.play() },
                modifier = Modifier.align(Alignment.Center).size(64.dp).background(Color.Black.copy(alpha = 0.35f), CircleShape)
            ) {
                AppIcon("play_arrow_rounded", contentDescription = "播放", tint = Color.White, size = 36.sp)
            }
        }

        if (error != null) {
            Column(
                modifier = Modifier.align(Alignment.Center).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(error ?: "播放失败", color = Color.White)
                Spacer(Modifier.height(10.dp))
                Button(onClick = { retryNonce++ }) { Text("重试") }
            }
        }

        // 顶部当前集名 + 操作
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(start = 56.dp, end = 8.dp, top = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = episodeName,
                color = Color.White.copy(alpha = 0.9f),
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "${selectedSpeed}x",
                color = Color.White,
                fontSize = 12.sp,
                modifier = Modifier.clickable {
                    val speeds = listOf(1.0f, 1.25f, 1.5f, 2.0f)
                    val next = speeds.firstOrNull { it > selectedSpeed + 0.01f } ?: 1.0f
                    selectedSpeed = next
                    exoPlayer.setPlaybackSpeed(next)
                }.padding(horizontal = 8.dp, vertical = 6.dp)
            )
            IconButton(onClick = {
                if (resolvedUrl.isNotBlank()) {
                    DownloadManager.enqueue(context, "$title-$episodeName", resolvedUrl, vodName = title, vodPic = "", vodId = 0, mid = 13, episodeName = episodeName)
                    android.widget.Toast.makeText(context, "已加入下载任务", android.widget.Toast.LENGTH_SHORT).show()
                } else {
                    android.widget.Toast.makeText(context, "暂无可下载地址", android.widget.Toast.LENGTH_SHORT).show()
                }
            }) {
                AppIcon("download_rounded", contentDescription = "下载", tint = Color.White)
            }
            IconButton(onClick = onToggleFullscreen) {
                AppIcon(
                    name = if (isFullscreen) "fullscreen_exit_rounded" else "fullscreen_rounded",
                    contentDescription = "全屏",
                    tint = Color.White
                )
            }
        }

        // 底部进度条 + 播放/暂停
        Column(modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isPlaying) "暂停" else "播放",
                    color = Color.White,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .background(Color.Black.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                        .clickable { if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play() }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
                Spacer(Modifier.width(8.dp))
                val total = (durationMs / 1000).coerceAtLeast(0)
                val cur = (positionMs / 1000).coerceAtLeast(0)
                Text(
                    text = String.format("%02d:%02d/%02d:%02d", cur / 60, cur % 60, total / 60, total % 60),
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 11.sp
                )
            }
            if (durationMs > 0) {
                LinearProgressIndicator(
                    progress = { (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(2.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = Color.White.copy(alpha = 0.2f),
                )
            }
        }

        if (showSettings) {
            ModalBottomSheet(
                onDismissRequest = { showSettings = false },
                containerColor = Color(0xFFF7F8FA),
            ) {
                PlaybackSettingsSheet(
                    currentSpeed = selectedSpeed,
                    onSpeedChange = { speed ->
                        selectedSpeed = speed
                        runCatching { exoPlayer.setPlaybackSpeed(speed) }
                    },
                    onDismiss = { showSettings = false },
                    onClearScreen = { showSettings = false },
                    onDownload = {
                        showSettings = false
                        if (resolvedUrl.isNotBlank()) {
                            DownloadManager.enqueue(context, "$title-$episodeName", resolvedUrl, vodName = title, vodPic = "", vodId = 0, mid = 13, episodeName = episodeName)
                            android.widget.Toast.makeText(context, "已加入下载任务", android.widget.Toast.LENGTH_SHORT).show()
                        } else {
                            android.widget.Toast.makeText(context, "暂无可下载地址", android.widget.Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun BackButton(onBack: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(
        onClick = onBack,
        modifier = modifier
            .size(40.dp)
            .background(Color.Black.copy(alpha = 0.35f), CircleShape)
    ) {
        AppIcon("arrow_back_rounded", contentDescription = "返回", tint = Color.White)
    }
}

@Composable
private fun ActionIconBubble(icon: String, text: String, tint: Color = Color.White, onClick: () -> Unit) {
    Column(
        modifier = Modifier.clickable(onClick = onClick).padding(bottom = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AppIcon(icon, contentDescription = text, tint = tint, size = 32.sp)
        Spacer(Modifier.height(4.dp))
        Text(text = text, color = Color.White, fontSize = 11.sp)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EpisodeSheetContent(
    title: String,
    episodes: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Spacer(Modifier.height(12.dp))
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                episodes.forEachIndexed { index, name ->
                    val selected = index == selectedIndex
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                                else Color.White.copy(alpha = 0.08f)
                            )
                            .clickable { onSelect(index) }
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Text(
                            text = name.ifBlank { "${index + 1}" },
                            color = if (selected) MaterialTheme.colorScheme.primary else Color.White,
                            fontSize = 14.sp
                        )
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun PlaybackSettingsSheet(
    currentSpeed: Float,
    onSpeedChange: (Float) -> Unit,
    onDismiss: () -> Unit,
    onClearScreen: () -> Unit = {},
    onDownload: () -> Unit = {},
) {
    val speeds = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f, 3.0f)
    Column(modifier = Modifier.padding(horizontal = 0.dp, vertical = 8.dp)) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Box(Modifier.width(40.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color(0xFFBDBDBD)))
        }
        Spacer(Modifier.height(20.dp))
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            shape = RoundedCornerShape(12.dp),
            color = Color.White
        ) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppIcon("speed_rounded", contentDescription = null, tint = Color(0xFF111827), size = 22.sp)
                    Spacer(Modifier.width(8.dp))
                    Text("倍速", fontSize = 16.sp, fontWeight = FontWeight.Medium, color = Color(0xFF111827))
                }
                Spacer(Modifier.height(12.dp))
                androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    speeds.forEach { speed ->
                        val selected = currentSpeed == speed
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (selected) Color.White else Color(0xFFF2F3F5))
                                .then(if (selected) Modifier.border(1.dp, Color(0xFF222222), RoundedCornerShape(6.dp)) else Modifier)
                                .clickable { onSpeedChange(speed) }
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = if (speed % 1f == 0f) speed.toInt().toString() + ".0" else speed.toString(),
                                color = if (selected) Color(0xFF111111) else Color(0xFF666666),
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            shape = RoundedCornerShape(12.dp),
            color = Color.White
        ) {
            Column {
                SettingRow(icon = "fullscreen_exit_rounded", title = "清屏播放", onClick = onClearScreen)
                HorizontalDivider(color = Color(0xFFF0F0F0), thickness = 1.dp, modifier = Modifier.padding(start = 50.dp))
                SettingRow(icon = "picture_in_picture_alt_rounded", title = "小窗模式", trailing = { Text("暂不支持", fontSize = 12.sp, color = Color(0xFF999999)) }, onClick = {})
                HorizontalDivider(color = Color(0xFFF0F0F0), thickness = 1.dp, modifier = Modifier.padding(start = 50.dp))
                SettingRow(icon = "download_rounded", title = "离线缓存", trailing = { AppIcon("chevron_right_rounded", contentDescription = null, tint = Color(0xFFBDBDBD), size = 16.sp) }, onClick = onDownload)
                HorizontalDivider(color = Color(0xFFF0F0F0), thickness = 1.dp, modifier = Modifier.padding(start = 50.dp))
                SettingRow(icon = "cast_rounded", title = "投屏", trailing = { AppIcon("chevron_right_rounded", contentDescription = null, tint = Color(0xFFBDBDBD), size = 16.sp) }, onClick = { })
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun SettingRow(icon: String, title: String, trailing: @Composable (() -> Unit)? = null, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable { onClick() }.padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppIcon(icon, contentDescription = null, tint = Color(0xFF222222), size = 24.sp)
        Spacer(Modifier.width(12.dp))
        Text(title, fontSize = 16.sp, color = Color(0xFF222222), modifier = Modifier.weight(1f))
        if (trailing != null) trailing()
    }
}
