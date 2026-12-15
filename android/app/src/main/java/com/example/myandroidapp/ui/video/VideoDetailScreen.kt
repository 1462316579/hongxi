package com.example.myandroidapp.ui.video

import com.example.myandroidapp.ui.icon.AppIcon
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.myandroidapp.ads.AdIds
import com.example.myandroidapp.ads.AdManager
import com.example.myandroidapp.data.api.ApiClient
import com.example.myandroidapp.data.model.VideoDetail
import com.example.myandroidapp.data.repository.DramaRepository
import com.example.myandroidapp.data.repository.InteractionRepository
import com.example.myandroidapp.data.session.SessionManager
import com.google.gson.JsonObject
import com.yufeng.listener.AdError
import com.yufeng.listener.YFInterstitialAdListener
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun VideoDetailScreen(
    vodId: Int,
    onBack: () -> Unit,
    onOpenComments: (Int, Int) -> Unit = { _, _ -> },
    onWatchTogether: (Int, String, String, Int) -> Unit = { _, _, _, _ -> },
    onBrowseWatchRooms: (Int, String) -> Unit = { _, _ -> },
    onOpenWatchRoom: (Int, String, String, Int, String, String, Int) -> Unit = { _, _, _, _, _, _, _ -> },
    onOpenVideo: (Int) -> Unit = {},
    onOpenDownloads: () -> Unit = {},
) {
    val context = LocalContext.current
    val repo = remember { DramaRepository() }
    val api = remember { ApiClient.api }
    val interactionRepo = remember { InteractionRepository() }
    val watchRepo = remember { com.example.myandroidapp.data.repository.WatchTogetherRepository() }
    val scope = rememberCoroutineScope()

    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var detail by remember { mutableStateOf<VideoDetail?>(null) }
    var sourceIndex by remember { mutableIntStateOf(0) }
    var episodeIndex by remember { mutableIntStateOf(0) }
    var playError by remember { mutableStateOf<String?>(null) }
    var buffering by remember { mutableStateOf(false) }
    var retryNonce by remember { mutableIntStateOf(0) }
    var isFav by remember { mutableStateOf(false) }
    var tab by remember { mutableIntStateOf(0) }
    var showSourceSheet by remember { mutableStateOf(false) }
    var showEpisodeSheet by remember { mutableStateOf(false) }
    var showBlurbSheet by remember { mutableStateOf(false) }
    var showDownloadSheet by remember { mutableStateOf(false) }
    var resolvedPlayUrl by remember { mutableStateOf("") }
    var playing by remember { mutableStateOf(false) }
    var isFullscreen by remember { mutableStateOf(false) }
    var isLocked by remember { mutableStateOf(false) }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var showCreateWatchDialog by remember { mutableStateOf(false) }
    var watchRoomName by remember { mutableStateOf("") }
    var watchRoomPassword by remember { mutableStateOf("") }
    var creatingWatchRoom by remember { mutableStateOf(false) }
    var danmakuEnabled by remember { mutableStateOf(false) }
    var danmakuInput by remember { mutableStateOf("") }
    val danmakus = remember { mutableStateListOf<String>() }
    var danmakuOpacity by remember { mutableFloatStateOf(0.9f) }
    var danmakuFontSize by remember { mutableFloatStateOf(18f) }
    var danmakuSpeed by remember { mutableFloatStateOf(1f) } // multiplier
    var danmakuStroke by remember { mutableFloatStateOf(1.0f) }
    var danmakuArea by remember { mutableFloatStateOf(1.0f) } // 0.25/0.5/0.75/1.0
    var danmakuMassive by remember { mutableStateOf(false) }
    var showDanmakuSettings by remember { mutableStateOf(false) }
    var showDanmakuSettingsSheet by remember { mutableStateOf(false) } // 0详情 1评论 2剧评

    // comments
    var commentsLoading by remember { mutableStateOf(false) }
    var comments by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
    var commentInput by remember { mutableStateOf("") }
    var replyTo by remember { mutableStateOf<Int?>(null) }
    var replyName by remember { mutableStateOf("") }

    // reviews
    var reviewsLoading by remember { mutableStateOf(false) }
    var commentPage by remember { mutableIntStateOf(1) }
    var reviewPage by remember { mutableIntStateOf(1) }
    var commentHasMore by remember { mutableStateOf(false) }
    var reviewHasMore by remember { mutableStateOf(false) }
    var commentTotal by remember { mutableIntStateOf(0) }
    var reviewTotal by remember { mutableIntStateOf(0) }
    var commentSort by remember { mutableStateOf("最新") }
    var reviews by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
    var reviewInput by remember { mutableStateOf("") }
    var reviewScore by remember { mutableFloatStateOf(8f) }
    var showReviewSheet by remember { mutableStateOf(false) }
    var myReviewScore by remember { mutableFloatStateOf(0f) }
    var submittingReview by remember { mutableStateOf(false) }

    androidx.activity.compose.BackHandler(enabled = isFullscreen || isLocked || showSourceSheet || showEpisodeSheet || showDownloadSheet || showDanmakuSettingsSheet || showBlurbSheet || showReviewSheet || showCreateWatchDialog) {
        when {
            showCreateWatchDialog && !creatingWatchRoom -> showCreateWatchDialog = false
            showReviewSheet -> showReviewSheet = false
            showDanmakuSettingsSheet -> showDanmakuSettingsSheet = false
            showBlurbSheet -> showBlurbSheet = false
            showDownloadSheet -> showDownloadSheet = false
            showEpisodeSheet -> showEpisodeSheet = false
            showSourceSheet -> showSourceSheet = false
            isLocked -> { isLocked = false }
            isFullscreen -> isFullscreen = false
            else -> onBack()
        }
    }
    var avgScore by remember { mutableStateOf("") }
    var recommendItems by remember { mutableStateOf<List<com.example.myandroidapp.data.model.VideoItem>>(emptyList()) }

    val exoPlayer = remember {
        val httpFactory = androidx.media3.datasource.DefaultHttpDataSource.Factory()
            .setUserAgent("Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36")
            .setAllowCrossProtocolRedirects(true)
        val dataSourceFactory = androidx.media3.datasource.DefaultDataSource.Factory(context, httpFactory)
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(androidx.media3.exoplayer.source.DefaultMediaSourceFactory(dataSourceFactory))
            .build()
            .apply { playWhenReady = true }
    }
    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                exoPlayer.clearVideoSurface()
                exoPlayer.stop()
                exoPlayer.clearMediaItems()
                exoPlayer.release()
            }
        }
    }

    var adShown by remember { mutableStateOf(false) }
    LaunchedEffect(detail?.vodId) {
        val d = detail ?: return@LaunchedEffect
        if (adShown) return@LaunchedEffect
        val activity = context as? android.app.Activity ?: return@LaunchedEffect
        if (!AdManager.isReady(AdIds.INTERSTITIAL_DETAIL)) return@LaunchedEffect
        adShown = true
        AdManager.loadInterstitial(activity, AdIds.INTERSTITIAL_DETAIL, object : YFInterstitialAdListener {
            override fun onLoaded() {}
            override fun onExposure() {}
            override fun onError(p0: AdError?) {}
            override fun onClose() {}
            override fun onClick() {}
        })
    }

    fun loadComments(reset: Boolean = true) {
        scope.launch {
            if (reset) { commentPage = 1; commentHasMore = false }
            val pageToLoad = if (reset) 1 else commentPage + 1
            commentsLoading = true
            runCatching { api.getComments(vodId = vodId, mid = 1, page = pageToLoad, limit = 30) }
                .onSuccess { res ->
                    val dataObj = when {
                        res.has("data") && res.get("data").isJsonObject -> res.getAsJsonObject("data")
                        else -> null
                    }
                    val list = when {
                        res.has("data") && res.get("data").isJsonArray -> res.getAsJsonArray("data")
                        dataObj?.has("list") == true && dataObj.get("list").isJsonArray -> dataObj.getAsJsonArray("list")
                        res.has("list") && res.get("list").isJsonArray -> res.getAsJsonArray("list")
                        else -> com.google.gson.JsonArray()
                    }
                    val mapped = list.mapNotNull { if (it.isJsonObject) it.asJsonObject else null }
                    val merged = if (reset) mapped else (comments + mapped)
                    comments = if (commentSort == "最热") merged.sortedByDescending { it.get("comment_up")?.takeIf { e -> !e.isJsonNull }?.asInt ?: it.get("up")?.takeIf { e -> !e.isJsonNull }?.asInt ?: 0 } else merged
                    val total = listOfNotNull(
                        dataObj?.get("total")?.takeIf { !it.isJsonNull }?.asInt,
                        dataObj?.get("count")?.takeIf { !it.isJsonNull }?.asInt,
                        res.get("total")?.takeIf { !it.isJsonNull }?.asInt,
                        res.get("count")?.takeIf { !it.isJsonNull }?.asInt,
                    ).firstOrNull() ?: 0
                    commentTotal = if (total > 0) total else merged.size
                    commentPage = pageToLoad
                    commentHasMore = mapped.size >= 30
                }
            commentsLoading = false
        }
    }

    fun loadScoreAverage() {
        scope.launch {
            runCatching { api.getScoreAverage(vodId = vodId, mid = 1) }.onSuccess { r ->
                fun JsonObject.str(vararg keys: String): String = keys.firstNotNullOfOrNull { k ->
                    get(k)?.takeIf { !it.isJsonNull }?.let { v -> if (v.isJsonPrimitive) v.asString.trim().takeIf { t -> t.isNotBlank() } else null }
                }.orEmpty()
                val d = r.get("data")
                val fromApi = when {
                    d != null && d.isJsonObject -> d.asJsonObject.let { o -> o.str("score", "average", "avg", "vod_score").ifBlank { o.str("data") } }
                    d != null && d.isJsonPrimitive -> d.asString.trim()
                    else -> r.str("score", "average", "avg", "vod_score")
                }
                if (fromApi.isNotBlank() && fromApi != "0" && fromApi != "0.0") {
                    avgScore = fromApi
                }
            }
        }
    }

    fun loadReviews(reset: Boolean = true) {
        scope.launch {
            if (reset) { reviewPage = 1; reviewHasMore = false }
            val pageToLoad = if (reset) 1 else reviewPage + 1
            reviewsLoading = true
            runCatching { api.getReviews(vodId = vodId, mid = 1, page = pageToLoad, limit = 30) }
                .onSuccess { res ->
                    val dataObj = when {
                        res.has("data") && res.get("data").isJsonObject -> res.getAsJsonObject("data")
                        else -> null
                    }
                    val list = when {
                        res.has("data") && res.get("data").isJsonArray -> res.getAsJsonArray("data")
                        dataObj?.has("list") == true && dataObj.get("list").isJsonArray -> dataObj.getAsJsonArray("list")
                        res.has("list") && res.get("list").isJsonArray -> res.getAsJsonArray("list")
                        else -> com.google.gson.JsonArray()
                    }
                    val mapped = list.mapNotNull { if (it.isJsonObject) it.asJsonObject else null }
                    val merged = if (reset) mapped else (reviews + mapped)
                    reviews = merged
                    val total = listOfNotNull(
                        dataObj?.get("total")?.takeIf { !it.isJsonNull }?.asInt,
                        dataObj?.get("count")?.takeIf { !it.isJsonNull }?.asInt,
                        res.get("total")?.takeIf { !it.isJsonNull }?.asInt,
                        res.get("count")?.takeIf { !it.isJsonNull }?.asInt,
                    ).firstOrNull() ?: 0
                    reviewTotal = if (total > 0) total else merged.size
                    reviewPage = pageToLoad
                    reviewHasMore = mapped.size >= 30
                }
            reviewsLoading = false
        }
    }

    LaunchedEffect(vodId) {
        loading = true; error = null
        runCatching { repo.fetchVideoDetail(vodId) }
            .onSuccess {
                detail = it
                if (it.vodScore.isNotBlank() && it.vodScore != "0" && it.vodScore != "0.0") avgScore = it.vodScore
                loading = false
            }
            .onFailure { error = it.message; loading = false }
        isFav = interactionRepo.isFavorite(vodId, 1)
        loadComments()
        loadReviews()
        runCatching { api.getScoreAverage(vodId = vodId, mid = 1) }.onSuccess { r ->
            fun JsonObject.str(vararg keys: String): String = keys.firstNotNullOfOrNull { k ->
                get(k)?.takeIf { !it.isJsonNull }?.let { v -> if (v.isJsonPrimitive) v.asString.trim().takeIf { t -> t.isNotBlank() } else null }
            }.orEmpty()
            val d = r.get("data")
            val fromApi = when {
                d != null && d.isJsonObject -> d.asJsonObject.let { o -> o.str("score", "average", "avg", "vod_score").ifBlank { o.str("data") } }
                d != null && d.isJsonPrimitive -> d.asString.trim()
                else -> r.str("score", "average", "avg", "vod_score")
            }
            if (fromApi.isNotBlank() && fromApi != "0" && fromApi != "0.0") {
                avgScore = fromApi
            } else if (avgScore.isBlank()) {
                val fallback = detail?.vodScore?.trim().orEmpty()
                if (fallback.isNotBlank() && fallback != "0" && fallback != "0.0") avgScore = fallback
            }
        }
        runCatching { api.getHot(limit = 12) }.onSuccess { res ->
            val arr = when {
                res.has("data") && res.get("data").isJsonArray -> res.getAsJsonArray("data")
                res.has("list") && res.get("list").isJsonArray -> res.getAsJsonArray("list")
                res.has("data") && res.get("data").isJsonObject && res.getAsJsonObject("data").has("list") -> res.getAsJsonObject("data").getAsJsonArray("list")
                else -> com.google.gson.JsonArray()
            }
            recommendItems = arr.mapNotNull { runCatching { com.google.gson.Gson().fromJson(it, com.example.myandroidapp.data.model.VideoItem::class.java) }.getOrNull() }
                .filter { it.vodId > 0 && it.vodId != vodId }.take(9)
        }
    }

    val sources = detail?.playList.orEmpty()
    val source = sources.getOrNull(sourceIndex)
    val episodes = source?.episodes.orEmpty()
    val current = episodes.getOrNull(episodeIndex)

    val activity = context as? android.app.Activity
    LaunchedEffect(isFullscreen) {
        val act = activity ?: return@LaunchedEffect
        if (isFullscreen) {
            act.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            androidx.core.view.WindowInsetsControllerCompat(act.window, act.window.decorView).let { c ->
                c.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
                c.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            act.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            androidx.core.view.WindowInsetsControllerCompat(act.window, act.window.decorView).show(androidx.core.view.WindowInsetsCompat.Type.systemBars())
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            val act = activity ?: return@onDispose
            act.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            androidx.core.view.WindowInsetsControllerCompat(act.window, act.window.decorView).show(androidx.core.view.WindowInsetsCompat.Type.systemBars())
        }
    }

    LaunchedEffect(detail?.vodId, episodeIndex, sourceIndex) {
        val d = detail ?: return@LaunchedEffect
        interactionRepo.reportHistory(d.vodId, d.vodName, d.vodPic, mid = 1, episodeIndex = episodeIndex, progress = 0, duration = 0, playSource = source?.displayName.orEmpty(), context = context)
    }

    // 周期上报播放进度（后端同步）
    LaunchedEffect(detail?.vodId, episodeIndex, sourceIndex, playing) {
        val d = detail ?: return@LaunchedEffect
        while (true) {
            val pos = (exoPlayer.currentPosition.coerceAtLeast(0L) / 1000L).toInt()
            val dur = (exoPlayer.duration.coerceAtLeast(0L) / 1000L).toInt()
            interactionRepo.reportHistory(
                vodId = d.vodId,
                name = d.vodName,
                pic = d.vodPic,
                mid = 1,
                episodeIndex = episodeIndex,
                progress = pos,
                duration = dur,
                playSource = source?.displayName.orEmpty(),
                context = context
            )
            if (!playing) break
            kotlinx.coroutines.delay(10_000)
        }
    }

    DisposableEffect(detail?.vodId, episodeIndex, sourceIndex) {
        onDispose {
            val d = detail ?: return@onDispose
            val pos = (exoPlayer.currentPosition.coerceAtLeast(0L) / 1000L).toInt()
            val dur = (exoPlayer.duration.coerceAtLeast(0L) / 1000L).toInt()
            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                interactionRepo.reportHistory(
                    vodId = d.vodId,
                    name = d.vodName,
                    pic = d.vodPic,
                    mid = 1,
                    episodeIndex = episodeIndex,
                    progress = pos,
                    duration = dur,
                    playSource = source?.displayName.orEmpty(),
                    context = context
                )
            }
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) { buffering = playbackState == Player.STATE_BUFFERING }
            override fun onPlayerError(e: androidx.media3.common.PlaybackException) { playError = "播放失败：${e.errorCodeName}" }
        }
        exoPlayer.addListener(listener)
        onDispose { exoPlayer.removeListener(listener) }
    }

    LaunchedEffect(current?.url, source?.code, source?.ps, source?.type, source?.parseUrl, sourceIndex, episodeIndex, retryNonce) {
        val url = current?.url?.trim().orEmpty()
        if (url.isBlank()) return@LaunchedEffect
        playError = null; buffering = true
        val resolved = repo.resolvePlayUrl(
            rawUrl = url,
            from = source?.code.orEmpty(),
            mid = 1,
            needsParse = source?.needsParse == true,
            parseApi = source?.parseUrl.orEmpty(),
        )
        if (resolved.isBlank()) { playError = "无法解析播放地址"; buffering = false; return@LaunchedEffect }
        resolvedPlayUrl = resolved
        exoPlayer.stop(); exoPlayer.clearMediaItems()
        val mediaItemBuilder = MediaItem.Builder().setUri(Uri.parse(resolved))
        val lower = resolved.lowercase().substringBefore('?').substringBefore('#')
        when {
            lower.contains(".m3u8") || lower.contains("m3u8") || lower.contains(".m3u") -> mediaItemBuilder.setMimeType(androidx.media3.common.MimeTypes.APPLICATION_M3U8)
            lower.contains(".mpd") -> mediaItemBuilder.setMimeType(androidx.media3.common.MimeTypes.APPLICATION_MPD)
            lower.contains(".mp4") -> mediaItemBuilder.setMimeType(androidx.media3.common.MimeTypes.VIDEO_MP4)
            lower.contains(".webm") -> mediaItemBuilder.setMimeType(androidx.media3.common.MimeTypes.VIDEO_WEBM)
            lower.contains(".flv") -> mediaItemBuilder.setMimeType("video/x-flv")
            else -> {
                // 无扩展名时优先按 HLS 尝试，避免 m3u8 端点无后缀导致容器识别失败
                if (!lower.endsWith(".mkv") && !lower.endsWith(".avi") && !lower.endsWith(".mov") && !lower.endsWith(".ts")) {
                    mediaItemBuilder.setMimeType(androidx.media3.common.MimeTypes.APPLICATION_M3U8)
                }
            }
        }
        exoPlayer.setMediaItem(mediaItemBuilder.build())
        exoPlayer.prepare(); exoPlayer.playWhenReady = true
    }

    Scaffold(containerColor = Color.Transparent, contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0.dp)) { inner ->
        when {
            loading -> Box(Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            error != null && detail == null -> Box(Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) { Text(error ?: "加载失败"); Spacer(Modifier.height(8.dp)); Button(onClick = { scope.launch { loading = true; error = null; runCatching { repo.fetchVideoDetail(vodId) }.onSuccess { detail = it; loading = false }.onFailure { error = it.message; loading = false } } }) { Text("重试") } }
            }
            detail == null -> Box(Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.Center) { Text("无数据") }
            else -> {
                @Composable
                fun PlayerBlock(modifier: Modifier) {

                    var showPlayerControls by remember { mutableStateOf(true) }
                    var playerPos by remember { mutableLongStateOf(0L) }
                    var playerDur by remember { mutableLongStateOf(0L) }
                    var gestureHint by remember { mutableStateOf<String?>(null) }
                    LaunchedEffect(showPlayerControls) {
                        while (showPlayerControls) {
                            playerPos = exoPlayer.currentPosition.coerceAtLeast(0L)
                            playerDur = exoPlayer.duration.coerceAtLeast(0L)
                            playing = exoPlayer.isPlaying
                            kotlinx.coroutines.delay(500)
                        }
                    }
                    LaunchedEffect(showPlayerControls, playing) {
                        if (showPlayerControls && playing) {
                            kotlinx.coroutines.delay(3000)
                            if (playing) showPlayerControls = false
                        }
                    }
                    Box(
                        modifier
                            .background(Color.Black)
                            .pointerInput(isLocked, playerDur) {
                                detectTapGestures(onTap = {
                                    if (isLocked) return@detectTapGestures
                                    showPlayerControls = !showPlayerControls
                                })
                            }
                            .pointerInput(isLocked, playerDur) {
                                var totalDx = 0f
                                var totalDy = 0f
                                var startPos = 0L
                                var mode: String? = null // seek / brightness / volume
                                detectDragGestures(
                                    onDragStart = { offset ->
                                        if (isLocked) return@detectDragGestures
                                        totalDx = 0f; totalDy = 0f; startPos = exoPlayer.currentPosition; mode = null
                                    },
                                    onDragEnd = { gestureHint = null; mode = null },
                                    onDragCancel = { gestureHint = null; mode = null },
                                    onDrag = { change, dragAmount ->
                                        if (isLocked) return@detectDragGestures
                                        change.consume()
                                        totalDx += dragAmount.x
                                        totalDy += dragAmount.y
                                        if (mode == null) {
                                            mode = if (kotlin.math.abs(totalDx) > kotlin.math.abs(totalDy)) "seek" else {
                                                val w = size.width.toFloat().coerceAtLeast(1f)
                                                if (change.position.x < w / 2f) "brightness" else "volume"
                                            }
                                        }
                                        when (mode) {
                                            "seek" -> {
                                                val dur = exoPlayer.duration.coerceAtLeast(0L)
                                                if (dur > 0) {
                                                    val delta = (totalDx / size.width.toFloat().coerceAtLeast(1f) * dur.toFloat() * 0.8f).toLong()
                                                    val target = (startPos + delta).coerceIn(0L, dur)
                                                    exoPlayer.seekTo(target)
                                                    playerPos = target
                                                    val diffSec = ((target - startPos) / 1000L).toInt()
                                                    gestureHint = if (diffSec >= 0) "快进 ${kotlin.math.abs(diffSec)}秒  ${formatMs(target)}/${formatMs(dur)}" else "快退 ${kotlin.math.abs(diffSec)}秒  ${formatMs(target)}/${formatMs(dur)}"
                                                }
                                            }
                                            "brightness" -> {
                                                val act = context as? android.app.Activity
                                                if (act != null) {
                                                    val lp = act.window.attributes
                                                    val current = if (lp.screenBrightness < 0f) 0.5f else lp.screenBrightness
                                                    val next = (current - totalDy / size.height.toFloat().coerceAtLeast(1f) * 0.8f).coerceIn(0.05f, 1f)
                                                    lp.screenBrightness = next
                                                    act.window.attributes = lp
                                                    gestureHint = "亮度 ${(next * 100).toInt()}%"
                                                }
                                            }
                                            "volume" -> {
                                                val am = context.getSystemService(android.content.Context.AUDIO_SERVICE) as? android.media.AudioManager
                                                if (am != null) {
                                                    val max = am.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                                                    val cur = am.getStreamVolume(android.media.AudioManager.STREAM_MUSIC)
                                                    val deltaSteps = (-totalDy / size.height.toFloat().coerceAtLeast(1f) * max.toFloat() * 0.8f).toInt()
                                                    // apply incrementally based on total drag; simpler: recompute from base
                                                    val base = cur
                                                    val targetVol = (base + if (dragAmount.y < 0) 0 else 0).coerceIn(0, max)
                                                    val newVol = (cur + (if (dragAmount.y < 0) 1 else if (dragAmount.y > 0) -1 else 0)).coerceIn(0, max)
                                                    if (kotlin.math.abs(dragAmount.y) > 6f) {
                                                        am.setStreamVolume(android.media.AudioManager.STREAM_MUSIC, newVol, 0)
                                                        gestureHint = "音量 ${(newVol * 100 / max)}%"
                                                    } else {
                                                        gestureHint = "音量 ${(cur * 100 / max)}%"
                                                    }
                                                }
                                            }
                                        }
                                    }
                                )
                            }
                    ) {
                        AndroidView(
                            factory = { ctx -> PlayerView(ctx).apply { player = exoPlayer; useController = false } },
                            modifier = Modifier.fillMaxSize(),
                            update = { it.player = exoPlayer },
                            onRelease = { view -> view.player = null }
                        )
                        if (buffering && playError == null) {
                            com.example.myandroidapp.ui.components.AssetGifImage(
                                assetName = "image/loading.gif",
                                modifier = Modifier.align(Alignment.Center).size(72.dp),
                                contentDescription = "加载中"
                            )
                        }
                        if (playError != null) Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) { Text(playError ?: "", color = Color.White); Spacer(Modifier.height(8.dp)); Button(onClick = { retryNonce++ }) { Text("重试") } }
                        if (gestureHint != null) {
                            Box(Modifier.align(Alignment.Center).background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(10.dp)).padding(horizontal = 16.dp, vertical = 10.dp)) {
                                Text(gestureHint ?: "", color = Color.White, fontSize = 14.sp)
                            }
                        }

                        if (danmakuEnabled && danmakus.isNotEmpty()) {
                            val transition = rememberInfiniteTransition(label = "danmaku")
                            val maxLanes = ((5 * danmakuArea).toInt()).coerceAtLeast(1)
                            val visibleCount = if (danmakuMassive) 20 else 12
                            Box(Modifier.fillMaxSize().padding(top = 42.dp, bottom = 58.dp)) {
                                danmakus.take(visibleCount).forEachIndexed { i, text ->
                                    val lane = i % maxLanes
                                    val base = (9000 / danmakuSpeed.coerceIn(0.5f, 2f)).toInt()
                                    val x by transition.animateFloat(
                                        initialValue = 1.1f,
                                        targetValue = -1.4f,
                                        animationSpec = infiniteRepeatable(
                                            animation = tween(durationMillis = (base + i * 350).coerceIn(3000, 16000), easing = LinearEasing),
                                            repeatMode = RepeatMode.Restart
                                        ),
                                        label = "dm$i"
                                    )
                                    Text(
                                        text = text,
                                        color = Color.White.copy(alpha = danmakuOpacity.coerceIn(0.2f, 1f)),
                                        fontSize = danmakuFontSize.sp,
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(top = (lane * (danmakuFontSize.toInt() + 12)).dp)
                                            .graphicsLayer { translationX = x * (size.width + 360f) }
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        if (isLocked) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterEnd) {
                                Row(
                                    modifier = Modifier
                                        .padding(end = 16.dp)
                                        .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                                        .clickable { isLocked = false }
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AppIcon("lock_rounded", contentDescription = null, tint = Color.White, size = 18.sp)
                                    Spacer(Modifier.width(6.dp))
                                    Text("解锁", color = Color.White, fontSize = 13.sp)
                                }
                            }
                        } else {
                            if (!showPlayerControls && playError == null && !buffering) {
                                val dur = playerDur.coerceAtLeast(0L)
                                val pos = playerPos.coerceIn(0L, if (dur > 0) dur else Long.MAX_VALUE)
                                LinearProgressIndicator(
                                    progress = { if (dur > 0) pos.toFloat() / dur.toFloat() else 0f },
                                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(3.dp),
                                    color = Color(0xFF2FA36B),
                                    trackColor = Color.White.copy(alpha = 0.18f),
                                )
                            }
                            if (!playing && !buffering && playError == null) {
                                IconButton(
                                    onClick = { exoPlayer.play(); showPlayerControls = true },
                                    modifier = Modifier.align(Alignment.Center).size(56.dp).background(Color.Black.copy(alpha = 0.28f), RoundedCornerShape(28.dp))
                                ) {
                                    AppIcon("play_arrow_rounded", contentDescription = "播放", tint = Color.White, size = 34.sp)
                                }
                            }
                            if (showPlayerControls) {
                            // 顶部渐变
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .fillMaxHeight()
                                    .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent, Color.Transparent, Color.Black.copy(alpha = 0.78f))))
                            )

                            // 顶部栏
                            Row(
                                modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 6.dp).align(Alignment.TopCenter),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(onClick = { if (isFullscreen) isFullscreen = false else onBack() }) { AppIcon("arrow_back_rounded", contentDescription = "返回", tint = Color.White) }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(detail?.vodName ?: "", color = Color.White, maxLines = 1, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                    val srcName = source?.displayName.orEmpty()
                                    val epName = current?.name ?: "第${episodeIndex + 1}集"
                                    if (srcName.isNotBlank() || episodes.isNotEmpty()) {
                                        Text(
                                            listOfNotNull(srcName.takeIf { it.isNotBlank() }, if (episodes.isNotEmpty()) epName else null).joinToString(" · "),
                                            color = Color.White.copy(alpha = 0.75f), fontSize = 10.sp, maxLines = 1
                                        )
                                    }
                                }
                                IconButton(onClick = {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, "我在看《${detail?.vodName.orEmpty()}》") }
                                    context.startActivity(Intent.createChooser(shareIntent, "分享"))
                                }) { AppIcon("share_rounded", contentDescription = "分享", tint = Color.White, size = 20.sp) }
                                IconButton(onClick = { showDownloadSheet = true }) { AppIcon("download_rounded", contentDescription = "下载", tint = Color.White, size = 20.sp) }
                                IconButton(onClick = { isFullscreen = !isFullscreen }) {
                                    AppIcon(if (isFullscreen) "fullscreen_exit_rounded" else "fullscreen_rounded", contentDescription = if (isFullscreen) "退出全屏" else "全屏", tint = Color.White, size = 22.sp)
                                }
                            }

                            // 中间播放/暂停
                            if (!buffering && playError == null) {
                                IconButton(
                                    onClick = { if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play() },
                                    modifier = Modifier.align(Alignment.Center).size(64.dp).background(Color.White.copy(alpha = 0.18f), RoundedCornerShape(32.dp))
                                ) {
                                    AppIcon(if (playing) "pause_rounded" else "play_arrow_rounded", contentDescription = if (playing) "暂停" else "播放", tint = Color.White, size = 38.sp)
                                }
                            }

                            // 底部控制
                            Column(
                                Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                val dur = playerDur.coerceAtLeast(0L)
                                val pos = playerPos.coerceIn(0L, if (dur > 0) dur else Long.MAX_VALUE)
                                Slider(
                                    value = if (dur > 0) pos.toFloat() / dur.toFloat() else 0f,
                                    onValueChange = { v -> if (dur > 0) { val seekTo = (v * dur).toLong(); playerPos = seekTo; exoPlayer.seekTo(seekTo) } },
                                    modifier = Modifier.fillMaxWidth().height(20.dp),
                                    colors = SliderDefaults.colors(
                                        thumbColor = Color.White,
                                        activeTrackColor = Color(0xFF2FA36B),
                                        inactiveTrackColor = Color.White.copy(alpha = 0.30f)
                                    )
                                )
                                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(formatMs(pos), color = Color.White, fontSize = 11.sp)
                                    Text("  /  ", color = Color.White.copy(alpha = 0.6f), fontSize = 11.sp)
                                    Text(formatMs(dur), color = Color.White.copy(alpha = 0.75f), fontSize = 11.sp)
                                    if (episodeIndex < episodes.size - 1) {
                                        IconButton(onClick = { episodeIndex++ }, modifier = Modifier.size(30.dp)) {
                                            AppIcon("skip_next_rounded", contentDescription = "下一集", tint = Color.White, size = 22.sp)
                                        }
                                    }
                                    Spacer(Modifier.weight(1f))
                                    if (buffering) {
                                        CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 1.8.dp, color = Color.White)
                                        Spacer(Modifier.width(10.dp))
                                    }
                                    Text(
                                        "弹幕",
                                        color = if (danmakuEnabled) Color(0xFF2FA36B) else Color.White.copy(alpha = 0.85f),
                                        fontSize = 12.sp,
                                        modifier = Modifier.clickable { danmakuEnabled = !danmakuEnabled }.padding(horizontal = 6.dp, vertical = 4.dp)
                                    )
                                    IconButton(onClick = { showDanmakuSettingsSheet = true }, modifier = Modifier.size(28.dp)) {
                                        AppIcon("tune_rounded", contentDescription = "弹幕设置", tint = Color.White.copy(alpha = 0.9f), size = 18.sp)
                                    }
                                    Text(
                                        if (playbackSpeed == 1.0f) "倍速" else "${if (playbackSpeed % 1f == 0f) playbackSpeed.toInt().toString() else playbackSpeed.toString()}x",
                                        color = if (playbackSpeed == 1.0f) Color.White.copy(alpha = 0.85f) else Color(0xFF2FA36B),
                                        fontSize = 12.sp,
                                        modifier = Modifier.clickable {
                                            val speeds = listOf(1.0f, 1.25f, 1.5f, 2.0f)
                                            val next = speeds.firstOrNull { it > playbackSpeed + 0.01f } ?: 1.0f
                                            playbackSpeed = next
                                            exoPlayer.setPlaybackSpeed(next)
                                        }.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                    Text("选集", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp, modifier = Modifier.clickable { showEpisodeSheet = true }.padding(horizontal = 8.dp, vertical = 4.dp))
                                    IconButton(onClick = { isLocked = true; showPlayerControls = false }, modifier = Modifier.size(30.dp)) {
                                        AppIcon("lock_rounded", contentDescription = "锁定", tint = Color.White.copy(alpha = 0.9f), size = 20.sp)
                                    }
                                }
                            }
                        }
                        }
                    }
                }

                if (isFullscreen) {
                    PlayerBlock(Modifier.fillMaxSize())
                } else {
                    Column(Modifier.fillMaxSize()) {
                    LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth().background(if (tab == 0) Color(0xFFF6F7F9) else Color.White)) {
                        item { PlayerBlock(Modifier.fillMaxWidth().aspectRatio(16f / 9f)) }

                stickyHeader {
                    Surface(color = MaterialTheme.colorScheme.surface) {
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.Bottom) {
                                    listOf("简介" to 0, "评论${if (commentTotal > 0) " $commentTotal" else ""}" to 1, "影评${if (reviewTotal > 0) " $reviewTotal" else ""}" to 2).forEach { (label, i) ->
                                        val selected = tab == i
                                        Column(
                                            modifier = Modifier.padding(end = 24.dp).clickable { tab = i }.padding(top = 12.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text(
                                                text = label,
                                                fontSize = 15.sp,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                                color = if (selected) Color(0xFF2F7DF6) else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Spacer(Modifier.height(10.dp))
                                            Box(
                                                Modifier.height(3.dp).width(20.dp).clip(RoundedCornerShape(2.dp))
                                                    .background(if (selected) Color(0xFF2F7DF6) else Color.Transparent)
                                            )
                                        }
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = Color(0xFFF3F4F6),
                                        modifier = Modifier.clickable { danmakuEnabled = !danmakuEnabled }
                                    ) {
                                        Text(
                                            "发送弹幕",
                                            fontSize = 12.sp,
                                            color = Color(0xFF9CA3AF),
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    IconButton(onClick = { showDanmakuSettingsSheet = true }, modifier = Modifier.size(28.dp)) {
                                        AppIcon("chat_bubble_outline_rounded", contentDescription = "弹幕设置", tint = Color(0xFF6B7280), size = 20.sp)
                                    }
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))
                        }
                    }
                }

                when (tab) {
                    0 -> {
                item {
                    // 视频信息卡（对齐 vedios_content.dart：海报+标题/详情+标签+操作按钮，同一卡片）
                    Surface(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                        shape = RoundedCornerShape(18.dp),
                        color = Color.White,
                        tonalElevation = 0.dp,
                        shadowElevation = 0.dp
                    ) {
                        Column(Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.Top) {
                                coil.compose.AsyncImage(
                                    model = com.example.myandroidapp.data.api.ApiClient.resolveUrl(detail!!.vodPic),
                                    contentDescription = detail!!.vodName,
                                    modifier = Modifier.width(90.dp).height(125.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
                                    contentScale = androidx.compose.ui.layout.ContentScale.Crop
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.Top) {
                                        Text(
                                            detail!!.vodName,
                                            style = MaterialTheme.typography.titleLarge.copy(fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 24.sp),
                                            modifier = Modifier.weight(1f),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            color = Color(0xFF111827)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Row(
                                            modifier = Modifier.clickable { showBlurbSheet = true },
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text("简介", color = Color(0xFF6B7280), fontSize = 13.sp)
                                            AppIcon("chevron_right_rounded", contentDescription = null, tint = Color(0xFF9CA3AF), size = 18.sp)
                                        }
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        val typeTag = detail!!.typeName.ifBlank { detail!!.vodClass }.trim()
                                        if (typeTag.isNotBlank()) {
                                            Box(Modifier.background(Color(0xFFEAF7F1), RoundedCornerShape(999.dp)).padding(horizontal = 8.dp, vertical = 3.dp)) {
                                                Text(typeTag, fontSize = 11.sp, color = Color(0xFF2FA36B), fontWeight = FontWeight.Medium)
                                            }
                                            Spacer(Modifier.width(8.dp))
                                        }
                                        val statusText = when {
                                            detail!!.vodRemarks.isNotBlank() && episodes.isNotEmpty() && !detail!!.vodRemarks.contains("集") -> "${detail!!.vodRemarks} 共${episodes.size}集"
                                            detail!!.vodRemarks.isNotBlank() -> detail!!.vodRemarks
                                            episodes.isNotEmpty() -> "共${episodes.size}集"
                                            else -> ""
                                        }
                                        if (statusText.isNotBlank()) {
                                            Text(statusText, fontSize = 12.sp, color = Color(0xFF6B7280), maxLines = 1)
                                        }
                                        if (avgScore.isNotBlank()) {
                                            if (statusText.isNotBlank()) Spacer(Modifier.width(8.dp))
                                            Box(Modifier.background(Color(0xFFFFF7E6), RoundedCornerShape(999.dp)).padding(horizontal = 8.dp, vertical = 3.dp)) {
                                                Text(avgScore, fontSize = 11.sp, color = Color(0xFFF59E0B), fontWeight = FontWeight.Medium)
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    val actorText = detail!!.vodActor
                                        .replace(",", " / ")
                                        .replace("，", " / ")
                                        .replace("、", " / ")
                                        .replace(Regex("\\s*/\\s*"), " / ")
                                        .trim()
                                    val subLine = when {
                                        actorText.isNotBlank() -> actorText
                                        detail!!.vodContent.isNotBlank() -> detail!!.vodContent.replace(Regex("<[^>]+>"), "").trim()
                                        detail!!.vodYear.isNotBlank() -> detail!!.vodYear
                                        else -> "精彩内容持续更新"
                                    }
                                    Text(subLine, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp, color = Color(0xFF6B7280))

                                }
                            }
                            Spacer(Modifier.height(18.dp))
                            Row(modifier = Modifier.fillMaxWidth()) {
                                ActionIcon(
                                    if (isFav) "bookmark_rounded" else "bookmark_border_rounded",
                                    if (isFav) "已收藏" else "收藏",
                                    onClick = {
                                        scope.launch { val ok = interactionRepo.toggleFavorite(vodId, detail!!.vodName, detail!!.vodPic, 1, isFav); if (ok) isFav = !isFav }
                                    },
                                    iconTint = if (isFav) Color(0xFFF59E0B) else Color(0xFF374151),
                                    bgColor = if (isFav) Color(0xFFFFF8E8) else Color(0xFFF3F5F8),
                                    modifier = Modifier.weight(1f)
                                )
                                ActionIcon("share_rounded", "分享", onClick = {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, "我在看《${detail!!.vodName}》") }
                                    context.startActivity(Intent.createChooser(shareIntent, "分享"))
                                }, modifier = Modifier.weight(1f))
                                ActionIcon("download_rounded", "下载", onClick = { showDownloadSheet = true }, modifier = Modifier.weight(1f))
                                ActionIcon(
                                    "group_rounded",
                                    "建房间",
                                    onClick = {
                                        val user = com.example.myandroidapp.data.session.SessionManager.user
                                        if (user == null) {
                                            android.widget.Toast.makeText(context, "请先登录后再使用一起看", android.widget.Toast.LENGTH_SHORT).show()
                                        } else {
                                            watchRoomName = "${user.displayName}的一起看"
                                            watchRoomPassword = ""
                                            showCreateWatchDialog = true
                                        }
                                    },
                                    onLongClick = { onBrowseWatchRooms(vodId, detail!!.vodName) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                        item {
                            Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                                // 播放源卡片（对齐 maccms10-app：在选集上方）
                                if (sources.isNotEmpty()) {
                                    Surface(shape = RoundedCornerShape(18.dp), color = Color.White, tonalElevation = 0.dp, shadowElevation = 0.dp, modifier = Modifier.fillMaxWidth()) {
                                        Column(Modifier.padding(14.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Box(Modifier.size(22.dp).background(Color(0xFFE9F8FF), RoundedCornerShape(6.dp)), contentAlignment = Alignment.Center) {
                                                    AppIcon("play_arrow_rounded", contentDescription = null, tint = Color(0xFF00B0F0), size = 14.sp)
                                                }
                                                Spacer(Modifier.width(8.dp))
                                                Text("播放源", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color(0xFF111827))
                                                Spacer(Modifier.weight(1f))
                                                Text("共${episodes.size}集", fontSize = 12.sp, color = Color(0xFF6B7280))
                                            }
                                            Spacer(Modifier.height(12.dp))
                                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                itemsIndexed(sources) { idx, src ->
                                                    val selected = idx == sourceIndex
                                                    val count = src.episodes.size
                                                    Box(modifier = Modifier.padding(top = 6.dp, end = 6.dp)) {
                                                        Box(
                                                            modifier = Modifier
                                                                .background(if (selected) Color(0xFFE9F8FF) else Color(0xFFF5F6F8), RoundedCornerShape(10.dp))
                                                                .then(if (selected) Modifier.border(1.dp, Color(0xFF00B0F0), RoundedCornerShape(10.dp)) else Modifier)
                                                                .clickable { sourceIndex = idx; episodeIndex = 0 }
                                                                .padding(horizontal = 18.dp, vertical = 8.dp)
                                                        ) {
                                                            Text(
                                                                src.displayName.ifBlank { "线路${idx + 1}" },
                                                                color = if (selected) Color(0xFF00B0F0) else Color(0xFF4B5563),
                                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                                fontSize = 13.sp,
                                                                maxLines = 1
                                                            )
                                                        }
                                                        Box(
                                                            modifier = Modifier
                                                                .align(Alignment.TopEnd)
                                                                .offset(x = 6.dp, y = (-6).dp)
                                                                .background(if (selected) Color(0xFF00B0F0) else Color(0xFFE5E7EB), RoundedCornerShape(4.dp))
                                                                .padding(horizontal = 4.dp, vertical = 1.dp)
                                                        ) {
                                                            Text("$count", fontSize = 9.sp, color = if (selected) Color.White else Color(0xFF6B7280), fontWeight = FontWeight.SemiBold)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(12.dp))
                                }

                                // 选集卡片
                                Surface(shape = RoundedCornerShape(18.dp), color = Color.White, tonalElevation = 0.dp, shadowElevation = 0.dp, modifier = Modifier.fillMaxWidth()) {
                                    Column(Modifier.padding(14.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box(Modifier.size(22.dp).background(Color(0xFFE9F8FF), RoundedCornerShape(6.dp)), contentAlignment = Alignment.Center) {
                                                AppIcon("menu_book_rounded", contentDescription = null, tint = Color(0xFF00B0F0), size = 14.sp)
                                            }
                                            Spacer(Modifier.width(8.dp))
                                            Text("选集", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color(0xFF111827))
                                            Spacer(Modifier.weight(1f))
                                            Row(modifier = Modifier.clickable { showEpisodeSheet = true }, verticalAlignment = Alignment.CenterVertically) {
                                                Text("展开", fontSize = 13.sp, color = Color(0xFF6B7280))
                                                AppIcon("chevron_right_rounded", contentDescription = null, tint = Color(0xFF6B7280), size = 16.sp)
                                            }
                                        }
                                        Spacer(Modifier.height(12.dp))
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            itemsIndexed(episodes) { idx, ep ->
                                                val selected = idx == episodeIndex
                                                Box(
                                                    modifier = Modifier
                                                        .background(if (selected) Color(0xFFE9F8FF) else Color(0xFFF5F6F8), RoundedCornerShape(10.dp))
                                                        .then(if (selected) Modifier.border(1.dp, Color(0xFF00B0F0), RoundedCornerShape(10.dp)) else Modifier)
                                                        .clickable { episodeIndex = idx }
                                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        ep.name.ifBlank { "第${idx + 1}集" },
                                                        color = if (selected) Color(0xFF00B0F0) else Color(0xFF374151),
                                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                        fontSize = 13.sp,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                            }
                        }
                        if (recommendItems.isNotEmpty()) {
                            item {
                                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 10.dp)) {
                                        Box(Modifier.size(22.dp).background(Color(0xFFEAF7F1), RoundedCornerShape(6.dp)), contentAlignment = Alignment.Center) {
                                            AppIcon("play_arrow_rounded", contentDescription = null, tint = Color(0xFF2FA36B), size = 14.sp)
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        Text("相关推荐", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        recommendItems.forEach { rec ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .clickable { onOpenVideo(rec.vodId) },
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .width(96.dp)
                                                        .height(128.dp)
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                                ) {
                                                    coil.compose.AsyncImage(
                                                        model = com.example.myandroidapp.data.api.ApiClient.resolveUrl(rec.vodPic),
                                                        contentDescription = rec.vodName,
                                                        modifier = Modifier.fillMaxSize(),
                                                        contentScale = androidx.compose.ui.layout.ContentScale.Crop
                                                    )
                                                    if (rec.vodRemarks.isNotBlank()) {
                                                        Box(
                                                            modifier = Modifier
                                                                .align(Alignment.TopEnd)
                                                                .padding(4.dp)
                                                                .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                                                                .padding(horizontal = 5.dp, vertical = 2.dp)
                                                        ) {
                                                            Text(rec.vodRemarks, color = Color.White, fontSize = 9.sp, maxLines = 1)
                                                        }
                                                    }
                                                }
                                                Spacer(Modifier.width(12.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(rec.vodName, maxLines = 2, overflow = TextOverflow.Ellipsis, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                                                    Spacer(Modifier.height(6.dp))
                                                    val meta = listOf(rec.vodYear, rec.vodArea, rec.vodRemarks).filter { it.isNotBlank() }.joinToString(" / ")
                                                    if (meta.isNotBlank()) {
                                                        Text(meta, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                    }
                                                    if (rec.vodScore.isNotBlank() && rec.vodScore != "0" && rec.vodScore != "0.0") {
                                                        Spacer(Modifier.height(4.dp))
                                                        Text("评分 ${rec.vodScore}", maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp, color = Color(0xFFF59E0B))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(16.dp))
                                }
                            }
                        }
                    }
                    1 -> {
                        item {
                            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("全部评论", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                Spacer(Modifier.width(6.dp))
                                Text("${if (commentTotal > 0) commentTotal else comments.size}", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.weight(1f))
                                listOf("最新", "最热").forEach { opt ->
                                    val sel = commentSort == opt
                                    Text(
                                        opt,
                                        fontSize = 13.sp,
                                        color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                                        modifier = Modifier.clickable {
                                            if (commentSort != opt) {
                                                commentSort = opt
                                                // 重新加载以应用排序（最热本地排序）
                                                scope.launch {
                                                    commentPage = 1; commentHasMore = false; commentsLoading = true
                                                    runCatching { api.getComments(vodId = vodId, mid = 1, page = 1, limit = 30) }
                                                        .onSuccess { res ->
                                                            val list = when {
                                                                res.has("data") && res.get("data").isJsonArray -> res.getAsJsonArray("data")
                                                                res.has("data") && res.get("data").isJsonObject && res.getAsJsonObject("data").has("list") -> res.getAsJsonObject("data").getAsJsonArray("list")
                                                                res.has("list") && res.get("list").isJsonArray -> res.getAsJsonArray("list")
                                                                else -> com.google.gson.JsonArray()
                                                            }
                                                            val mapped = list.mapNotNull { if (it.isJsonObject) it.asJsonObject else null }
                                                            comments = if (opt == "最热") mapped.sortedByDescending { it.get("comment_up")?.takeIf { e -> !e.isJsonNull }?.asInt ?: it.get("up")?.takeIf { e -> !e.isJsonNull }?.asInt ?: 0 } else mapped
                                                            commentPage = 1
                                                            commentHasMore = mapped.size >= 30
                                                        }
                                                    commentsLoading = false
                                                }
                                            }
                                        }.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                        if (commentsLoading) item { Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
                        items(comments, key = { "c-${it.hashCode()}-${it.get("comment_id")?.toString() ?: ""}" }) { c ->
                            CommentRow(
                                c = c,
                                onReply = { id, name -> replyTo = id; replyName = name },
                                onLike = {
                                    val id = c.get("comment_id")?.takeIf { !it.isJsonNull }?.asInt ?: return@CommentRow
                                    scope.launch { runCatching { api.likeComment(mapOf("comment_id" to id)) }; loadComments() }
                                },
                                onDelete = {
                                    val id = c.get("comment_id")?.takeIf { !it.isJsonNull }?.asInt ?: return@CommentRow
                                    scope.launch { runCatching { api.deleteComment(mapOf("comment_id" to id)) }; loadComments() }
                                }
                            )
                        }
                        if (commentHasMore) {
                            item {
                                LaunchedEffect(comments.size, commentHasMore, commentsLoading) {
                                    if (commentHasMore && !commentsLoading) loadComments(reset = false)
                                }
                                Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                                    if (commentsLoading) CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                                }
                            }
                        }
                        if (!commentsLoading && comments.isEmpty()) item { Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { Text("暂无评论", color = MaterialTheme.colorScheme.onSurfaceVariant) } }
                    }
                    2 -> {
                        item {
                            // 评分概览卡片（对齐 maccms10-app）
                            val avg = avgScore.toDoubleOrNull() ?: 0.0
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface,
                                tonalElevation = 0.dp,
                                shadowElevation = 0.dp,
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
                            ) {
                                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(horizontalAlignment = Alignment.Start, modifier = Modifier.weight(1f)) {
                                        Text(
                                            if (avg > 0) String.format("%.1f", avg) else "0.0",
                                            fontSize = 34.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFFFFB300)
                                        )
                                        Spacer(Modifier.height(8.dp))
                                        Row {
                                            val filled = ((avg / 2.0).coerceIn(0.0, 5.0)).toInt()
                                            repeat(5) { i ->
                                                AppIcon("star_rounded", contentDescription = null, tint = if (i < filled) Color(0xFFFFB300) else Color(0xFFDDDDDD), size = 14.sp)
                                            }
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            if ((reviewTotal > 0) || reviews.isNotEmpty()) "${if (reviewTotal > 0) reviewTotal else reviews.size} 人评分" else "暂无评分",
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Box(Modifier.width(1.dp).height(72.dp).background(Color(0xFFE5E7EB)))
                                    Spacer(Modifier.width(14.dp))
                                    Column(Modifier.weight(1.4f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        val labels = mapOf(5 to "佳作", 4 to "不错", 3 to "还行", 2 to "一般", 1 to "较差")
                                        val counts = (1..5).associateWith { star ->
                                            reviews.count { r ->
                                                val sc = r.get("score")?.takeIf { !it.isJsonNull }?.asInt
                                                    ?: r.get("comment_score")?.takeIf { !it.isJsonNull }?.asInt
                                                    ?: r.get("score")?.takeIf { !it.isJsonNull }?.asString?.toIntOrNull() ?: 0
                                                val bucket = ((sc / 2.0) + 0.5).toInt().coerceIn(1, 5)
                                                bucket == star && sc > 0
                                            }
                                        }
                                        val maxCount = counts.values.maxOrNull()?.coerceAtLeast(1) ?: 1
                                        for (star in 5 downTo 1) {
                                            val c = counts[star] ?: 0
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text("${star}星 ${labels[star]}", fontSize = 10.sp, color = Color(0xFF6B7280), modifier = Modifier.width(52.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Box(Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp)).background(Color(0xFFEDEDED))) {
                                                    val frac = if (maxCount > 0) c.toFloat() / maxCount.toFloat() else 0f
                                                    Box(Modifier.fillMaxWidth(frac).fillMaxHeight().background(Color(0xFF333333), RoundedCornerShape(3.dp)))
                                                }
                                                Spacer(Modifier.width(6.dp))
                                                Text("$c", fontSize = 10.sp, color = Color(0xFF6B7280), modifier = Modifier.width(12.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        if (reviewsLoading && reviews.isEmpty()) item { Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
                        if (!reviewsLoading && reviews.isEmpty()) item { Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { Text("暂无评分，快来打个分吧", color = MaterialTheme.colorScheme.onSurfaceVariant) } }
                        items(reviews, key = { "r-${it.hashCode()}-${it.get("review_id")?.toString() ?: it.get("comment_id")?.toString() ?: ""}" }) { r ->
                            ReviewRow(r = r, onLike = {
                                val id = r.get("review_id")?.takeIf { !it.isJsonNull }?.asInt ?: r.get("comment_id")?.takeIf { !it.isJsonNull }?.asInt ?: return@ReviewRow
                                scope.launch { runCatching { api.likeReview(mapOf("comment_id" to id, "dianzan" to true)) }; loadReviews() }
                            })
                        }
                        if (reviewHasMore) {
                            item {
                                LaunchedEffect(reviews.size, reviewHasMore, reviewsLoading) {
                                    if (reviewHasMore && !reviewsLoading) loadReviews(reset = false)
                                }
                                Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                                    if (reviewsLoading) CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                                }
                            }
                        }
                    }
                }
                    }

                    // 底部固定互动栏（对齐 maccms10-app）
                    if (tab == 1) {
                        Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 6.dp) {
                            Row(
                                modifier = Modifier.fillMaxWidth().imePadding().padding(horizontal = 12.dp, vertical = 10.dp).navigationBarsPadding(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = commentInput,
                                    onValueChange = { commentInput = it },
                                    modifier = Modifier.weight(1f).height(44.dp),
                                    placeholder = { Text(if (replyTo != null) "回复 $replyName..." else "发表你的评论...", fontSize = 13.sp, color = Color(0xFF9CA3AF)) },
                                    shape = RoundedCornerShape(22.dp),
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        unfocusedBorderColor = Color(0xFFE5E7EB),
                                        focusedBorderColor = Color(0xFF2F7DF6),
                                        unfocusedContainerColor = Color(0xFFF9FAFB),
                                        focusedContainerColor = Color(0xFFF9FAFB)
                                    )
                                )
                                Spacer(Modifier.width(10.dp))
                                Button(
                                    onClick = {
                                        val text = commentInput.trim()
                                        if (text.isBlank()) return@Button
                                        scope.launch {
                                            runCatching {
                                                api.addComment(mapOf("vod_id" to vodId, "mid" to 1, "content" to text, "pid" to (replyTo ?: 0), "comment_content" to text, "comment_pid" to (replyTo ?: 0)))
                                            }.onSuccess { res ->
                                                val code = res.get("code")?.takeIf { !it.isJsonNull }?.asInt ?: -1
                                                val msg = res.get("msg")?.takeIf { !it.isJsonNull }?.asString ?: ""
                                                if (code == 0 || code == 200 || msg.contains("成功")) {
                                                    commentInput = ""; replyTo = null; replyName = ""; loadComments()
                                                } else {
                                                    android.widget.Toast.makeText(context, msg.ifBlank { "评论失败，请先登录" }, android.widget.Toast.LENGTH_SHORT).show()
                                                }
                                            }.onFailure {
                                                android.widget.Toast.makeText(context, "评论失败，请检查网络", android.widget.Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    },
                                    shape = RoundedCornerShape(20.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2F7DF6)),
                                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp)
                                ) { Text("发送", color = Color.White, fontSize = 14.sp) }
                            }
                        }
                    } else if (tab == 2) {
                        Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 6.dp) {
                            Row(
                                modifier = Modifier.fillMaxWidth().imePadding().padding(horizontal = 12.dp, vertical = 10.dp).navigationBarsPadding(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .background(Color(0xFFF9FAFB), RoundedCornerShape(22.dp))
                                        .border(1.dp, Color(0xFFE5E7EB), RoundedCornerShape(22.dp))
                                        .clickable { showReviewSheet = true }
                                        .padding(horizontal = 16.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    Text("发表你的看法，给这部剧打个分吧～", fontSize = 13.sp, color = Color(0xFF9CA3AF), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Spacer(Modifier.width(10.dp))
                                Button(
                                    onClick = { showReviewSheet = true },
                                    shape = RoundedCornerShape(20.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2F7DF6)),
                                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp)
                                ) { Text("评分", color = Color.White, fontSize = 14.sp) }
                            }
                        }
                    }
                }
            }
        }
        }
    }

    if (showReviewSheet) {
        ModalBottomSheet(onDismissRequest = { if (!submittingReview) showReviewSheet = false }) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp).imePadding()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("发表影评", fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    IconButton(onClick = { if (!submittingReview) showReviewSheet = false }) {
                        AppIcon("close_rounded", contentDescription = "关闭", tint = Color(0xFF6B7280), size = 20.sp)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    if (myReviewScore > 0f) String.format("%.1f 分", myReviewScore) else "轻触星星打分",
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    fontSize = 13.sp,
                    color = Color(0xFF6B7280)
                )
                Spacer(Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    for (i in 0 until 5) {
                        val leftValue = i * 2f + 1f
                        val rightValue = i * 2f + 2f
                        val full = myReviewScore >= rightValue
                        val half = !full && myReviewScore >= leftValue
                        Box(modifier = Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                            // base empty star
                            AppIcon("star_rounded", contentDescription = null, tint = if (full || half) Color(0xFFFFD89A) else Color(0xFFDDDDDD), size = 34.sp)
                            if (full) {
                                AppIcon("star_rounded", contentDescription = null, tint = Color(0xFFFFB300), size = 34.sp)
                            } else if (half) {
                                // approximate half by clipping left half overlay
                                Box(Modifier.width(17.dp).height(34.dp).align(Alignment.CenterStart).clip(RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp))) {
                                    AppIcon("star_rounded", contentDescription = null, tint = Color(0xFFFFB300), size = 34.sp)
                                }
                            }
                            Row(Modifier.matchParentSize()) {
                                Box(Modifier.weight(1f).fillMaxHeight().clickable { myReviewScore = leftValue })
                                Box(Modifier.weight(1f).fillMaxHeight().clickable { myReviewScore = rightValue })
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                OutlinedTextField(
                    value = reviewInput,
                    onValueChange = { if (it.length <= 200) reviewInput = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("发表你的看法，给这部剧打个分吧～", fontSize = 13.sp, color = Color(0xFF9CA3AF)) },
                    minLines = 4,
                    maxLines = 4,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedBorderColor = Color.Transparent,
                        focusedBorderColor = Color(0xFF2F7DF6),
                        unfocusedContainerColor = Color(0xFFF6F7FA),
                        focusedContainerColor = Color(0xFFF6F7FA)
                    )
                )
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Spacer(Modifier.weight(1f))
                    Text("${reviewInput.length}/200", fontSize = 12.sp, color = Color(0xFF9CA3AF))
                    Spacer(Modifier.width(10.dp))
                    Button(
                        onClick = {
                            if (myReviewScore <= 0f || submittingReview) return@Button
                            val content = reviewInput.trim()
                            submittingReview = true
                            scope.launch {
                                runCatching {
                                    api.addReview(mapOf("vod_id" to vodId, "mid" to 1, "score" to myReviewScore.toInt(), "content" to content))
                                }.onSuccess { res ->
                                    val code = res.get("code")?.takeIf { !it.isJsonNull }?.asInt ?: -1
                                    val msg = res.get("msg")?.takeIf { !it.isJsonNull }?.asString ?: ""
                                    if (code == 0 || code == 200 || msg.contains("成功")) {
                                        showReviewSheet = false
                                        myReviewScore = 0f
                                        reviewInput = ""
                                        loadReviews()
                                        loadScoreAverage()
                                    } else {
                                        android.widget.Toast.makeText(context, msg.ifBlank { "评分失败" }, android.widget.Toast.LENGTH_SHORT).show()
                                    }
                                }.onFailure {
                                    android.widget.Toast.makeText(context, "评分失败", android.widget.Toast.LENGTH_SHORT).show()
                                }
                                submittingReview = false
                            }
                        },
                        enabled = myReviewScore > 0f && !submittingReview,
                        shape = RoundedCornerShape(20.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2F7DF6), disabledContainerColor = Color(0x802F7DF6)),
                        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 10.dp)
                    ) {
                        Text(if (submittingReview) "发送中..." else "发送", color = Color.White)
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showDanmakuSettingsSheet) {
        ModalBottomSheet(onDismissRequest = { showDanmakuSettingsSheet = false }) {
            val areaLabels = listOf("1/4" to 0.25f, "半屏" to 0.5f, "3/4" to 0.75f, "全屏" to 1f)
            val sizeLabels = listOf(16f, 18f, 20f, 22f, 24f)
            val strokeLabels = listOf("纤细" to 0.8f, "适中" to 1.0f, "粗体" to 1.5f)
            val speedLabels = listOf("极慢" to 0.6f, "较慢" to 0.8f, "适中" to 1.0f, "较快" to 1.3f, "极快" to 1.6f)
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("弹幕设置", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text("关闭", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.clickable { showDanmakuSettingsSheet = false })
                }
                Spacer(Modifier.height(12.dp))
                Text("显示区域", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    areaLabels.forEach { (label, v) ->
                        FilterChip(selected = kotlin.math.abs(danmakuArea - v) < 0.01f, onClick = { danmakuArea = v }, label = { Text(label) })
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("不透明度 ${(danmakuOpacity * 100).toInt()}%", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Slider(value = danmakuOpacity, onValueChange = { danmakuOpacity = it }, valueRange = 0.2f..1f)
                Text("字号 ${danmakuFontSize.toInt()}", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    sizeLabels.forEach { v ->
                        FilterChip(selected = kotlin.math.abs(danmakuFontSize - v) < 0.1f, onClick = { danmakuFontSize = v }, label = { Text(v.toInt().toString()) })
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("描边", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    strokeLabels.forEach { (label, v) ->
                        FilterChip(selected = kotlin.math.abs(danmakuStroke - v) < 0.01f, onClick = { danmakuStroke = v }, label = { Text(label) })
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("速度", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    speedLabels.forEach { (label, v) ->
                        FilterChip(selected = kotlin.math.abs(danmakuSpeed - v) < 0.01f, onClick = { danmakuSpeed = v }, label = { Text(label) })
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("海量弹幕", modifier = Modifier.weight(1f))
                    Switch(checked = danmakuMassive, onCheckedChange = { danmakuMassive = it })
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showCreateWatchDialog) {
        AlertDialog(
            onDismissRequest = { if (!creatingWatchRoom) showCreateWatchDialog = false },
            title = { Text("创建一起看房间") },
            text = {
                Column {
                    OutlinedTextField(
                        value = watchRoomName,
                        onValueChange = { watchRoomName = it },
                        singleLine = true,
                        label = { Text("房间名称") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = watchRoomPassword,
                        onValueChange = { watchRoomPassword = it },
                        singleLine = true,
                        label = { Text("房间密码（可选）") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(enabled = !creatingWatchRoom, onClick = {
                    val name = watchRoomName.trim()
                    if (name.isEmpty()) {
                        android.widget.Toast.makeText(context, "请输入房间名称", android.widget.Toast.LENGTH_SHORT).show()
                        return@TextButton
                    }
                    val user = com.example.myandroidapp.data.session.SessionManager.user
                    if (user == null) {
                        android.widget.Toast.makeText(context, "请先登录后再使用一起看", android.widget.Toast.LENGTH_SHORT).show()
                        return@TextButton
                    }
                    creatingWatchRoom = true
                    scope.launch {
                        runCatching {
                            watchRepo.createRoom(
                                roomName = name,
                                vodId = vodId,
                                vodName = detail?.vodName.orEmpty().ifBlank { "视频" },
                                userName = user.displayName,
                                playUrl = resolvedPlayUrl,
                                episodeIndex = episodeIndex,
                                password = watchRoomPassword,
                            )
                        }.onSuccess { res ->
                            creatingWatchRoom = false
                            val room = if (res.has("room") && res.get("room").isJsonObject) res.getAsJsonObject("room") else res
                            val roomId = room.get("room_id")?.takeIf { !it.isJsonNull }?.asInt ?: res.get("room_id")?.takeIf { !it.isJsonNull }?.asInt ?: 0
                            if (roomId <= 0) {
                                android.widget.Toast.makeText(context, res.get("msg")?.takeIf { !it.isJsonNull }?.asString ?: "创建失败", android.widget.Toast.LENGTH_SHORT).show()
                                return@onSuccess
                            }
                            showCreateWatchDialog = false
                            onOpenWatchRoom(
                                roomId,
                                room.get("room_name")?.takeIf { !it.isJsonNull }?.asString?.ifBlank { name } ?: name,
                                watchRoomPassword,
                                room.get("vod_id")?.takeIf { !it.isJsonNull }?.asInt ?: vodId,
                                room.get("vod_name")?.takeIf { !it.isJsonNull }?.asString?.ifBlank { detail?.vodName.orEmpty() } ?: detail?.vodName.orEmpty(),
                                res.get("play_url")?.takeIf { !it.isJsonNull }?.asString?.ifBlank { resolvedPlayUrl } ?: resolvedPlayUrl,
                                room.get("episode_index")?.takeIf { !it.isJsonNull }?.asInt ?: episodeIndex
                            )
                        }.onFailure { e ->
                            creatingWatchRoom = false
                            android.widget.Toast.makeText(context, e.message ?: "开启一起看失败", android.widget.Toast.LENGTH_SHORT).show()
                        }
                    }
                }) { Text(if (creatingWatchRoom) "创建中..." else "创建") }
            },
            dismissButton = {
                TextButton(enabled = !creatingWatchRoom, onClick = { showCreateWatchDialog = false }) { Text("取消") }
            }
        )
    }

    if (showDownloadSheet) {
        ModalBottomSheet(onDismissRequest = { showDownloadSheet = false }) {
            var reverse by remember { mutableStateOf(false) }
            var selectMode by remember { mutableStateOf(false) }
            val selectedSet = remember { mutableStateListOf<Int>() }
            val displayEpisodes = if (reverse) episodes.mapIndexed { i, e -> i to e }.reversed() else episodes.mapIndexed { i, e -> i to e }
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("下载", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text(if (selectMode) "完成" else "多选", fontSize = 14.sp, color = MaterialTheme.colorScheme.primary, modifier = Modifier.clickable {
                        selectMode = !selectMode
                        if (!selectMode) selectedSet.clear()
                    }.padding(horizontal = 8.dp))
                    Text(if (reverse) "↓ 倒序" else "↑ 正序", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.clickable { reverse = !reverse }.padding(horizontal = 8.dp))
                    Text("关闭", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.clickable { showDownloadSheet = false })
                }
                Spacer(Modifier.height(8.dp))
                Text("当前：${detail?.vodName.orEmpty()} - ${episodes.getOrNull(episodeIndex)?.name?.ifBlank { "第${episodeIndex + 1}集" } ?: "当前集"}", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))

                androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                    columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(4),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp)
                ) {
                    items(displayEpisodes.size) { i ->
                        val (idx, ep) = displayEpisodes[i]
                        val selected = idx == episodeIndex
                        val checked = selectedSet.contains(idx)
                        Box(
                            modifier = Modifier
                                .background(
                                    when {
                                        checked -> Color(0xFFDFF5EA)
                                        selected -> Color(0xFFEAF7F1)
                                        else -> Color(0xFFF5F6F8)
                                    }, RoundedCornerShape(10.dp)
                                )
                                .clickable {
                                    if (selectMode) {
                                        if (checked) selectedSet.remove(idx) else selectedSet.add(idx)
                                    } else {
                                        episodeIndex = idx
                                        val epName = ep.name.ifBlank { "第${idx + 1}集" }
                                        android.widget.Toast.makeText(context, "正在解析下载地址...", android.widget.Toast.LENGTH_SHORT).show()
                                        scope.launch {
                                            val resolved = repo.resolvePlayUrl(
                                                rawUrl = ep.url.trim(),
                                                from = source?.code.orEmpty(),
                                                mid = 1,
                                                needsParse = source?.needsParse == true,
                                                parseApi = source?.parseUrl.orEmpty(),
                                            )
                                            if (resolved.isBlank()) {
                                                android.widget.Toast.makeText(context, "解析失败：$epName", android.widget.Toast.LENGTH_SHORT).show()
                                            } else {
                                                com.example.myandroidapp.data.download.DownloadManager.enqueue(context, "${detail?.vodName.orEmpty()}-$epName", resolved, vodName = detail?.vodName.orEmpty(), vodPic = detail?.vodPic.orEmpty(), vodId = detail?.vodId ?: 0, mid = 1, episodeName = epName)
                                                android.widget.Toast.makeText(context, "已加入下载：$epName", android.widget.Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    }
                                }
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(ep.name.ifBlank { "第${idx + 1}集" }, color = if (checked || selected) Color(0xFF2FA36B) else Color(0xFF374151), fontWeight = if (checked || selected) FontWeight.Bold else FontWeight.Medium, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        onClick = {
                            val targets = if (selectMode && selectedSet.isNotEmpty()) episodes.mapIndexed { idx, ep -> idx to ep }.filter { it.first in selectedSet } else episodes.mapIndexed { idx, ep -> idx to ep }
                            if (targets.isEmpty()) return@Button
                            android.widget.Toast.makeText(context, "开始批量解析下载（共${targets.size}集）", android.widget.Toast.LENGTH_SHORT).show()
                            scope.launch {
                                var ok = 0
                                targets.forEach { (idx, ep) ->
                                    val epName = ep.name.ifBlank { "第${idx + 1}集" }
                                    val resolved = repo.resolvePlayUrl(
                                        rawUrl = ep.url.trim(),
                                        from = source?.code.orEmpty(),
                                        mid = 1,
                                        needsParse = source?.needsParse == true,
                                        parseApi = source?.parseUrl.orEmpty(),
                                    )
                                    if (resolved.isNotBlank()) {
                                        com.example.myandroidapp.data.download.DownloadManager.enqueue(context, "${detail?.vodName.orEmpty()}-$epName", resolved, vodName = detail?.vodName.orEmpty(), vodPic = detail?.vodPic.orEmpty(), vodId = detail?.vodId ?: 0, mid = 1, episodeName = epName)
                                        ok++
                                    }
                                }
                                android.widget.Toast.makeText(context, "批量下载已加入：$ok/${targets.size}", android.widget.Toast.LENGTH_SHORT).show()
                                showDownloadSheet = false
                            }
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    ) { Text(if (selectMode && selectedSet.isNotEmpty()) "下载已选(${selectedSet.size})" else "全部下载") }
                    OutlinedButton(
                        onClick = { showDownloadSheet = false; onOpenDownloads() },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    ) { Text("查看下载页") }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = {
                        val url = resolvedPlayUrl
                        if (url.isBlank()) {
                            android.widget.Toast.makeText(context, "当前播放地址未就绪，请先播放", android.widget.Toast.LENGTH_SHORT).show()
                        } else {
                            val currentName = episodes.getOrNull(episodeIndex)?.name?.ifBlank { "第${episodeIndex + 1}集" } ?: "当前集"
                            com.example.myandroidapp.data.download.DownloadManager.enqueue(context, "${detail?.vodName.orEmpty()}-$currentName", url, vodName = detail?.vodName.orEmpty(), vodPic = detail?.vodPic.orEmpty(), vodId = detail?.vodId ?: 0, mid = 1, episodeName = currentName)
                            android.widget.Toast.makeText(context, "已加入下载", android.widget.Toast.LENGTH_SHORT).show()
                            showDownloadSheet = false
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) { Text("下载当前播放（已解析）") }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showBlurbSheet && detail != null) {
        ModalBottomSheet(onDismissRequest = { showBlurbSheet = false }) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("详情", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                    AppIcon("close", contentDescription = "关闭", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.clickable { showBlurbSheet = false })
                }
                Spacer(Modifier.height(12.dp))
                Text(detail!!.vodName, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.height(8.dp))
                val meta = listOfNotNull(detail!!.vodYear.takeIf { it.isNotBlank() }, detail!!.vodArea.takeIf { it.isNotBlank() }, detail!!.vodRemarks.takeIf { it.isNotBlank() }).joinToString(" / ")
                if (meta.isNotBlank()) Text(meta, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (detail!!.vodActor.isNotBlank()) { Spacer(Modifier.height(8.dp)); Text("演员：${detail!!.vodActor}", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 20.sp) }
                if (detail!!.vodDirector.isNotBlank()) { Spacer(Modifier.height(6.dp)); Text("导演：${detail!!.vodDirector}", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                Spacer(Modifier.height(10.dp))
                val content = detail!!.vodContent.replace(Regex("<[^>]+>"), "").trim()
                Text(content.ifBlank { "暂无详情" }, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface, lineHeight = 22.sp)
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (showEpisodeSheet && episodes.isNotEmpty()) {
        ModalBottomSheet(onDismissRequest = { showEpisodeSheet = false }) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("选集", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color(0xFF111827))
                    Spacer(Modifier.weight(1f))
                    Text("共${episodes.size}集", fontSize = 12.sp, color = Color(0xFF6B7280))
                }
                Spacer(Modifier.height(12.dp))
                androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                    columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(4),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp)
                ) {
                    items(episodes.size) { idx ->
                        val ep = episodes[idx]
                        val selected = idx == episodeIndex
                        Box(
                            modifier = Modifier
                                .background(if (selected) Color(0xFFE9F8FF) else Color(0xFFF5F6F8), RoundedCornerShape(10.dp))
                                .then(if (selected) Modifier.border(1.dp, Color(0xFF00B0F0), RoundedCornerShape(10.dp)) else Modifier)
                                .clickable { episodeIndex = idx; showEpisodeSheet = false }
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                ep.name.ifBlank { "第${idx + 1}集" },
                                color = if (selected) Color(0xFF00B0F0) else Color(0xFF374151),
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showSourceSheet && sources.isNotEmpty()) {
        ModalBottomSheet(onDismissRequest = { showSourceSheet = false }) {
            Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Text(
                    "选择播放源",
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    fontSize = 13.sp,
                    color = Color(0xFF6B7280)
                )
                Spacer(Modifier.height(6.dp))
                sources.forEachIndexed { idx, s ->
                    val selected = idx == sourceIndex
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { sourceIndex = idx; episodeIndex = 0; showSourceSheet = false }
                            .padding(vertical = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            s.displayName,
                            fontSize = 18.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) Color(0xFF00B0F0) else Color(0xFF111827)
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "共${s.episodes.size}集",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (idx != sources.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

private fun formatMs(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val sec = total % 60
    return if (h > 0) String.format("%d:%02d:%02d", h, m, sec) else String.format("%02d:%02d", m, sec)
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun ActionIcon(
    icon: String,
    label: String,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    iconTint: androidx.compose.ui.graphics.Color = Color(0xFF374151),
    bgColor: androidx.compose.ui.graphics.Color = Color(0xFFF3F5F8),
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        Box(
            modifier = Modifier.size(44.dp).background(bgColor, RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center
        ) {
            AppIcon(icon, contentDescription = label, tint = iconTint, size = 21.sp)
        }
        Spacer(Modifier.height(8.dp))
        Text(label, fontSize = 12.sp, color = Color(0xFF6B7280), fontWeight = FontWeight.Medium)
    }
}

private fun formatCommentTime(value: String): String {
    val raw = value.trim()
    if (raw.isBlank()) return ""
    val num = raw.toLongOrNull()
    if (num != null) {
        val ms = if (num < 100000000000L) num * 1000L else num
        return try {
            java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.getDefault()).format(java.util.Date(ms))
        } catch (_: Exception) {
            raw
        }
    }
    // already formatted string
    return raw
}

private fun jsonTimeString(obj: JsonObject, vararg keys: String): String {
    for (k in keys) {
        val el = obj.get(k) ?: continue
        if (el.isJsonNull) continue
        if (el.isJsonPrimitive) {
            val p = el.asJsonPrimitive
            val raw = if (p.isNumber) p.asLong.toString() else p.asString
            val formatted = formatCommentTime(raw)
            if (formatted.isNotBlank()) return formatted
        }
    }
    return ""
}

@Composable
private fun CommentRow(c: JsonObject, onReply: (Int, String) -> Unit, onLike: () -> Unit, onDelete: () -> Unit) {
    val name = c.get("comment_name")?.takeIf { !it.isJsonNull }?.asString ?: c.get("user_name")?.takeIf { !it.isJsonNull }?.asString ?: "用户"
    val content = c.get("comment_content")?.takeIf { !it.isJsonNull }?.asString ?: c.get("content")?.takeIf { !it.isJsonNull }?.asString ?: ""
    val time = jsonTimeString(c, "time", "comment_time", "create_time")
    val likes = c.get("comment_up")?.takeIf { !it.isJsonNull }?.asInt ?: c.get("up")?.takeIf { !it.isJsonNull }?.asInt ?: c.get("likes")?.takeIf { !it.isJsonNull }?.asInt ?: 0
    val uid = c.get("user_id")?.takeIf { !it.isJsonNull }?.asInt ?: 0
    val myId = SessionManager.user?.id ?: 0
    val initial = name.trim().firstOrNull()?.toString() ?: "用"
    val avatar = listOf("user_portrait", "avatar", "user_avatar", "pic").firstNotNullOfOrNull { k ->
        c.get(k)?.takeIf { !it.isJsonNull }?.asString?.trim()?.takeIf { it.isNotBlank() && it != "null" }
    }.orEmpty()
    val replies = when {
        c.get("children")?.isJsonArray == true -> c.getAsJsonArray("children")
        c.get("reply")?.isJsonArray == true -> c.getAsJsonArray("reply")
        c.get("replies")?.isJsonArray == true -> c.getAsJsonArray("replies")
        c.get("sub")?.isJsonArray == true -> c.getAsJsonArray("sub")
        else -> com.google.gson.JsonArray()
    }

    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            Box(
                Modifier.size(40.dp).clip(RoundedCornerShape(20.dp)).background(Color(0xFF2F7DF6)),
                contentAlignment = Alignment.Center
            ) {
                val avatarUrl = com.example.myandroidapp.data.api.ApiClient.resolveUrl(avatar)
                if (avatarUrl.isNotBlank() && (avatarUrl.startsWith("http://") || avatarUrl.startsWith("https://"))) {
                    coil.compose.AsyncImage(model = avatarUrl, contentDescription = name, modifier = Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                } else {
                    AppIcon("person_rounded", contentDescription = null, tint = Color.White, size = 20.sp)
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(name, fontSize = 14.sp, color = Color(0xFF111827), fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                    if (time.isNotBlank()) Text(time, fontSize = 12.sp, color = Color(0xFF9CA3AF))
                }
                Spacer(Modifier.height(4.dp))
                Text(content, fontSize = 13.sp, color = Color(0xFF4B5563), lineHeight = 18.sp)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("回复", fontSize = 12.sp, color = Color(0xFF9CA3AF), modifier = Modifier.clickable { onReply(c.get("comment_id")?.takeIf { !it.isJsonNull }?.asInt ?: 0, name) })
                    Text(if (likes > 0) "赞 $likes" else "赞", fontSize = 12.sp, color = Color(0xFF9CA3AF), modifier = Modifier.clickable(onClick = onLike))
                    if (myId > 0 && uid == myId) {
                        Text("删除", fontSize = 12.sp, color = MaterialTheme.colorScheme.error, modifier = Modifier.clickable(onClick = onDelete))
                    }
                }

                if (replies.size() > 0) {
                    Spacer(Modifier.height(8.dp))
                    Column(
                        modifier = Modifier.fillMaxWidth().background(Color(0xFFF5F5F5), RoundedCornerShape(8.dp)).padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        replies.forEach { el ->
                            val r = el.takeIf { it.isJsonObject }?.asJsonObject ?: return@forEach
                            val rName = r.get("comment_name")?.takeIf { !it.isJsonNull }?.asString ?: r.get("user_name")?.takeIf { !it.isJsonNull }?.asString ?: "匿名用户"
                            val rContent = r.get("comment_content")?.takeIf { !it.isJsonNull }?.asString ?: r.get("content")?.takeIf { !it.isJsonNull }?.asString ?: ""
                            val rId = r.get("comment_id")?.takeIf { !it.isJsonNull }?.asInt ?: (c.get("comment_id")?.takeIf { !it.isJsonNull }?.asInt ?: 0)
                            Row(modifier = Modifier.clickable { onReply(rId, rName) }) {
                                Text("$rName：", fontSize = 13.sp, color = Color(0xFF6B7280))
                                Text(rContent, fontSize = 13.sp, color = Color(0xFF111827))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReviewRow(r: JsonObject, onLike: () -> Unit) {
    val name = r.get("user_name")?.takeIf { !it.isJsonNull }?.asString ?: r.get("comment_name")?.takeIf { !it.isJsonNull }?.asString ?: "匿名用户"
    val content = r.get("review_content")?.takeIf { !it.isJsonNull }?.asString ?: r.get("comment_content")?.takeIf { !it.isJsonNull }?.asString ?: r.get("content")?.takeIf { !it.isJsonNull }?.asString ?: ""
    val scoreRaw = r.get("score")?.takeIf { !it.isJsonNull }
        ?: r.get("comment_score")?.takeIf { !it.isJsonNull }
        ?: r.get("review_score")?.takeIf { !it.isJsonNull }
    val score = when {
        scoreRaw == null -> 0
        scoreRaw.isJsonPrimitive && scoreRaw.asJsonPrimitive.isNumber -> scoreRaw.asNumber.toDouble().toInt()
        scoreRaw.isJsonPrimitive -> scoreRaw.asString.trim().toDoubleOrNull()?.toInt() ?: 0
        else -> 0
    }
    val time = jsonTimeString(r, "time", "comment_time", "create_time")
    val likes = r.get("up_count")?.takeIf { !it.isJsonNull }?.asInt ?: r.get("likes")?.takeIf { !it.isJsonNull }?.asInt ?: r.get("comment_up")?.takeIf { !it.isJsonNull }?.asInt ?: 0
    val avatar = listOf("user_portrait", "avatar", "user_avatar", "pic").firstNotNullOfOrNull { k ->
        r.get(k)?.takeIf { !it.isJsonNull }?.asString?.trim()?.takeIf { it.isNotBlank() && it != "null" }
    }.orEmpty()

    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        HorizontalDivider(color = Color(0xFFE5E7EB))
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.Top) {
            Box(
                Modifier.size(32.dp).clip(RoundedCornerShape(16.dp)).background(Color(0xFFE5E7EB)),
                contentAlignment = Alignment.Center
            ) {
                val avatarUrl = com.example.myandroidapp.data.api.ApiClient.resolveUrl(avatar)
                if (avatarUrl.isNotBlank() && (avatarUrl.startsWith("http://") || avatarUrl.startsWith("https://"))) {
                    coil.compose.AsyncImage(model = avatarUrl, contentDescription = name, modifier = Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                } else {
                    AppIcon("person_rounded", contentDescription = null, tint = Color(0xFF9CA3AF), size = 16.sp)
                }
            }
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF111827))
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val filled = (score / 2.0).coerceIn(0.0, 5.0)
                    repeat(5) { i ->
                        val on = i < filled.toInt()
                        AppIcon("star_rounded", contentDescription = null, tint = if (on) Color(0xFFFFB300) else Color(0xFFDDDDDD), size = 12.sp)
                    }
                    if (score > 0) {
                        Spacer(Modifier.width(4.dp))
                        Text(String.format("%.1f", score.toFloat()), fontSize = 11.sp, color = Color(0xFFFFB300))
                    }
                }
            }
            if (time.isNotBlank()) Text(time, fontSize = 11.sp, color = Color(0xFF9CA3AF))
        }
        if (content.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(content, fontSize = 14.sp, color = Color(0xFF111827), lineHeight = 20.sp)
        }
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(modifier = Modifier.clickable(onClick = onLike), verticalAlignment = Alignment.CenterVertically) {
                AppIcon("thumb_up_alt_outlined", contentDescription = null, tint = Color(0xFF9CA3AF), size = 14.sp)
                Spacer(Modifier.width(4.dp))
                Text("$likes", fontSize = 12.sp, color = Color(0xFF9CA3AF))
            }
            Spacer(Modifier.width(18.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIcon("flag_rounded", contentDescription = null, tint = Color(0xFF9CA3AF), size = 14.sp)
                Spacer(Modifier.width(4.dp))
                Text("举报", fontSize = 12.sp, color = Color(0xFF9CA3AF))
            }
        }
    }
}
