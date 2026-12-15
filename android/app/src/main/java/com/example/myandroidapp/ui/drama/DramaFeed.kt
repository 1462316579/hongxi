package com.example.myandroidapp.ui.drama

import android.content.Intent
import android.net.Uri
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myandroidapp.ui.icon.AppIcon
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.myandroidapp.data.api.ApiClient
import com.example.myandroidapp.data.model.VideoDetail
import com.example.myandroidapp.data.model.VideoItem
import com.example.myandroidapp.data.repository.DramaRepository
import kotlinx.coroutines.launch
import com.example.myandroidapp.data.repository.InteractionRepository

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DramaFeedCard(
    item: VideoItem,
    isActive: Boolean,
    onOpenDetail: (Int) -> Unit,
) {
    val context = LocalContext.current
    val repository = remember { DramaRepository() }
    val lifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    var isResumed by remember { mutableStateOf(true) }
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, _ ->
            isResumed = lifecycleOwner.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        isResumed = lifecycleOwner.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val active = isActive && isResumed

    var detail by remember(item.vodId) { mutableStateOf<VideoDetail?>(null) }
    var loading by remember(item.vodId) { mutableStateOf(false) }
    var error by remember(item.vodId) { mutableStateOf<String?>(null) }
    var episodeIndex by remember(item.vodId) { mutableIntStateOf(0) }
    var sourceIndex by remember(item.vodId) { mutableIntStateOf(0) }
    var isBuffering by remember(item.vodId) { mutableStateOf(false) }
    var showSettings by remember(item.vodId) { mutableStateOf(false) }
    var speed by remember(item.vodId) { mutableStateOf(1.0f) }
    var isLiked by remember(item.vodId) { mutableStateOf(false) }
    var isFav by remember(item.vodId) { mutableStateOf(false) }
    var showLikeHeart by remember(item.vodId) { mutableStateOf(false) }
    val interactionRepo = remember { InteractionRepository() }
    val likeScope = androidx.compose.runtime.rememberCoroutineScope()

    val exoPlayer = remember(item.vodId) {
        val httpFactory = androidx.media3.datasource.DefaultHttpDataSource.Factory()
            .setUserAgent("Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36")
            .setAllowCrossProtocolRedirects(true)
        val dataSourceFactory = androidx.media3.datasource.DefaultDataSource.Factory(context, httpFactory)
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(androidx.media3.exoplayer.source.DefaultMediaSourceFactory(dataSourceFactory))
            .build()
            .apply {
                repeatMode = Player.REPEAT_MODE_OFF
                playWhenReady = false
            }
    }

    // 加载详情（仅在激活或首次需要时）
    LaunchedEffect(item.vodId, active) {
        if (!active || detail != null || loading) return@LaunchedEffect
        loading = true
        error = null
        runCatching { repository.fetchDramaDetail(item.vodId) }
            .onSuccess {
                detail = it
                sourceIndex = 0
                episodeIndex = 0
                loading = false
            }
            .onFailure {
                error = it.message ?: "加载失败"
                loading = false
            }
    }

    LaunchedEffect(item.vodId) {
        isFav = runCatching { interactionRepo.isFavorite(item.vodId, 13) }.getOrDefault(false)
    }

    val sources = detail?.playList.orEmpty()
    val source = sources.getOrNull(sourceIndex)
    val episodes = source?.episodes.orEmpty()
    val currentEpisode = episodes.getOrNull(episodeIndex)

    DisposableEffect(exoPlayer, episodeIndex, episodes.size, active) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_ENDED) {
                    val next = episodeIndex + 1
                    if (next < episodes.size) {
                        episodeIndex = next
                    }
                }
            }

            override fun onPlayerError(e: PlaybackException) {
                error = "播放失败：${e.errorCodeName}"
                isBuffering = false
            }
        }
        exoPlayer.addListener(listener)
        onDispose { exoPlayer.removeListener(listener) }
    }

    // 解析并播放当前集
    LaunchedEffect(active, currentEpisode?.url, source?.code, source?.ps, source?.type, source?.parseUrl, episodeIndex, sourceIndex) {
        if (!active) {
            exoPlayer.pause()
            return@LaunchedEffect
        }
        val url = currentEpisode?.url?.trim().orEmpty()
        if (url.isBlank()) return@LaunchedEffect
        isBuffering = true
        error = null
        val resolved = repository.resolvePlayUrl(
            rawUrl = url,
            from = source?.code.orEmpty(),
            mid = 13,
            needsParse = source?.needsParse == true,
            parseApi = source?.parseUrl.orEmpty(),
        )
        if (resolved.isBlank()) {
            error = "无法解析播放地址"
            isBuffering = false
            return@LaunchedEffect
        }
        val mediaItemBuilder = MediaItem.Builder()
            .setUri(Uri.parse(resolved))
            .setMediaId("${item.vodId}-$sourceIndex-$episodeIndex")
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

    DisposableEffect(active) {
        if (!active) {
            exoPlayer.pause()
        }
        onDispose { }
    }

    DisposableEffect(Unit) {
        onDispose { exoPlayer.release() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // 封面底图
        val pic = ApiClient.resolveUrl(item.vodPic)
        if (pic.isNotBlank()) {
            AsyncImage(
                model = pic,
                contentDescription = item.vodName,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                alpha = 0.35f,
            )
        }

        // 播放器
        if (active && currentEpisode != null) {
            var isPlaying by remember(item.vodId) { mutableStateOf(false) }
            var positionMs by remember(item.vodId) { mutableLongStateOf(0L) }
            var durationMs by remember(item.vodId) { mutableLongStateOf(0L) }
            LaunchedEffect(active, item.vodId) {
                while (active) {
                    isPlaying = exoPlayer.isPlaying
                    positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                    durationMs = exoPlayer.duration.coerceAtLeast(0L)
                    kotlinx.coroutines.delay(500)
                }
            }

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
                onLongPressCenter = { showSettings = true },
                onTap = { if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play() },
                onDoubleTap = {
                    if (!isLiked) isLiked = true
                    showLikeHeart = true
                    likeScope.launch {
                        runCatching { interactionRepo.like(item.vodId, 13) }
                        kotlinx.coroutines.delay(700)
                        showLikeHeart = false
                    }
                }
            )

            if (showLikeHeart) {
                Box(modifier = Modifier.align(Alignment.Center), contentAlignment = Alignment.Center) {
                    AppIcon("heart", contentDescription = "点赞", tint = Color(0xFFFF4D6D), size = 72.sp)
                }
            }
            if (!isPlaying && !isBuffering && error == null) {
                Box(
                    modifier = Modifier.align(Alignment.Center).size(64.dp).background(Color.Black.copy(alpha = 0.35f), RoundedCornerShape(32.dp)).clickable { exoPlayer.play() },
                    contentAlignment = Alignment.Center
                ) {
                    AppIcon("play_arrow_rounded", contentDescription = "播放", tint = Color.White, size = 36.sp)
                }
            }

            // 底部控制（播放/暂停 + 时间）
            Column(modifier = Modifier.align(Alignment.BottomStart).padding(start = 16.dp, bottom = 150.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (isPlaying) "暂停" else "播放",
                        color = Color.White,
                        fontSize = 12.sp,
                        modifier = Modifier
                            .background(Color.Black.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                            .clickable { if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play() }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                    if (durationMs > 0) {
                        Spacer(Modifier.width(8.dp))
                        val total = (durationMs / 1000).coerceAtLeast(0)
                        val cur = (positionMs / 1000).coerceAtLeast(0)
                        Text(String.format("%02d:%02d/%02d:%02d", cur / 60, cur % 60, total / 60, total % 60), color = Color.White.copy(alpha = 0.85f), fontSize = 11.sp)
                    }
                }
            }
            if (durationMs > 0) {
                LinearProgressIndicator(
                    progress = { (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) },
                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(2.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = Color.White.copy(alpha = 0.18f),
                )
            }

            if (showSettings) {
                ModalBottomSheet(
                    onDismissRequest = { showSettings = false },
                    containerColor = Color(0xFF1E1E1E),
                ) {
                    FeedPlaybackSettingsSheet(
                        currentSpeed = speed,
                        onSpeedChange = { s ->
                            speed = s
                            runCatching { exoPlayer.setPlaybackSpeed(s) }
                        }
                    )
                }
            }
        }

        // 顶部/底部渐变遮罩
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.75f))
                    )
                )
        )

        // 加载/错误状态
        when {
            loading || (active && isBuffering && error == null && currentEpisode != null) -> {
                com.example.myandroidapp.ui.components.AssetGifImage(
                    assetName = "image/loading.gif",
                    modifier = Modifier.align(Alignment.Center).size(72.dp),
                    contentDescription = "加载中"
                )
            }
            error != null && active -> {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(error ?: "播放失败", color = Color.White)
                    Spacer(Modifier.height(8.dp))
                    Text("上滑/下滑切换短剧", color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.bodySmall)
                }
            }
            !active && isResumed -> {
                AppIcon(
                    name = "play_arrow_rounded",
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.8f),
                    size = 56.sp,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
        }

        if (isResumed) {
        // 右侧操作列（对齐 maccms10-app drama_page.dart）
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 12.dp, bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable {
                if (sources.size > 1) {
                    sourceIndex = (sourceIndex + 1) % sources.size
                    episodeIndex = 0
                } else {
                    android.widget.Toast.makeText(context, if (sources.isEmpty()) "暂无可切换源" else "当前只有一个播放源", android.widget.Toast.LENGTH_SHORT).show()
                }
            }) {
                AppIcon("swap_horiz_rounded", contentDescription = "换源", tint = Color.White, size = 32.sp)
                Spacer(Modifier.height(4.dp))
                Text("换源", color = Color.White, fontSize = 11.sp)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable {
                likeScope.launch {
                    val ok = runCatching { interactionRepo.toggleFavorite(item.vodId, item.vodName, item.vodPic, 13, isFav) }.getOrDefault(false)
                    if (ok) isFav = !isFav
                }
            }) {
                AppIcon("star_rounded", contentDescription = "收藏", tint = if (isFav) Color(0xFFFFC107) else Color.White, size = 32.sp)
                Spacer(Modifier.height(4.dp))
                Text("收藏", color = Color.White, fontSize = 11.sp)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { onOpenDetail(item.vodId) }) {
                AppIcon("chat_bubble_outline_rounded", contentDescription = "评论", tint = Color.White, size = 32.sp)
                Spacer(Modifier.height(4.dp))
                Text("评论", color = Color.White, fontSize = 11.sp)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable {
                if (!isLiked) {
                    isLiked = true
                    likeScope.launch { runCatching { interactionRepo.like(item.vodId, 13) } }
                }
            }) {
                AppIcon("favorite_rounded", contentDescription = "点赞", tint = if (isLiked) Color(0xFFFF5252) else Color.White, size = 32.sp)
                Spacer(Modifier.height(4.dp))
                Text("点赞", color = Color.White, fontSize = 11.sp)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { onOpenDetail(item.vodId) }) {
                AppIcon("download_rounded", contentDescription = "下载", tint = Color.White, size = 32.sp)
                Spacer(Modifier.height(4.dp))
                Text("下载", color = Color.White, fontSize = 11.sp)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, "我在看《${item.vodName.ifBlank { "短剧" }}》")
                }
                context.startActivity(Intent.createChooser(shareIntent, "分享"))
            }) {
                AppIcon("share_rounded", contentDescription = "分享", tint = Color.White, size = 32.sp)
                Spacer(Modifier.height(4.dp))
                Text("分享", color = Color.White, fontSize = 11.sp)
            }
        }

        // 底部信息
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 16.dp, end = 84.dp, bottom = 28.dp)
        ) {
            Box(
                modifier = Modifier
                    .background(Color.Black.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            ) {
                AppIcon("playlist_play_rounded", contentDescription = null, tint = Color.White, size = 18.sp)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = item.vodName.ifBlank { "未命名短剧" },
                color = Color.White,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.Black.copy(alpha = 0.35f),
                modifier = Modifier.clickable { onOpenDetail(item.vodId) }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AppIcon("play_arrow_rounded", contentDescription = null, tint = Color.White, size = 16.sp)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (episodes.isNotEmpty()) "观看完整短剧·全${episodes.size}集" else "观看完整短剧",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(Modifier.width(10.dp))
                    AppIcon("chevron_right_rounded", contentDescription = null, tint = Color.White, size = 16.sp)
                }
            }
        }
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun FeedPlaybackSettingsSheet(
    currentSpeed: Float,
    onSpeedChange: (Float) -> Unit,
) {
    val speeds = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f, 3.0f)
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text("播放设置", color = Color.White, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        Text("倍速播放", color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(10.dp))
        androidx.compose.foundation.layout.FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            speeds.forEach { s ->
                val selected = currentSpeed == s
                Box(
                    modifier = Modifier
                        .background(
                            if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.08f),
                            RoundedCornerShape(10.dp)
                        )
                        .clickable { onSpeedChange(s) }
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = if (s == 1.0f) "1.0x" else "${s}x",
                        color = if (selected) MaterialTheme.colorScheme.primary else Color.White
                    )
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
