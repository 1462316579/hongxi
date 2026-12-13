package com.example.myandroidapp.ui.video

import com.example.myandroidapp.ui.icon.AppIcon
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.myandroidapp.data.api.ApiClient
import com.example.myandroidapp.data.model.VideoDetail
import com.example.myandroidapp.data.repository.DramaRepository
import com.example.myandroidapp.data.repository.InteractionRepository
import com.example.myandroidapp.ads.AdManager
import com.example.myandroidapp.ads.AdIds
import com.yufeng.base.AdError
import com.yufeng.listener.YFInterstitialAdListener
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoDetailScreen(
    vodId: Int,
    onBack: () -> Unit,
    onOpenComments: (Int, Int) -> Unit = { _, _ -> },
    onWatchTogether: (Int, String) -> Unit = { _, _ -> },
) {
    val context = LocalContext.current
    val repo = remember { DramaRepository() }
    val interactionRepo = remember { InteractionRepository() }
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

    val exoPlayer = remember { ExoPlayer.Builder(context).build().apply { playWhenReady = true } }
    DisposableEffect(Unit) { onDispose { exoPlayer.release() } }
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

    LaunchedEffect(vodId) {
        loading = true; error = null
        runCatching { repo.fetchVideoDetail(vodId) }
            .onSuccess { detail = it; loading = false }
            .onFailure { error = it.message; loading = false }
        isFav = interactionRepo.isFavorite(vodId, 1)
    }

    val sources = detail?.playList.orEmpty()
    val source = sources.getOrNull(sourceIndex)
    val episodes = source?.episodes.orEmpty()
    val current = episodes.getOrNull(episodeIndex)

    LaunchedEffect(detail?.vodId, episodeIndex, sourceIndex) {
        val d = detail ?: return@LaunchedEffect
        interactionRepo.reportHistory(d.vodId, d.vodName, d.vodPic, mid = 1, episodeIndex = episodeIndex, context = context)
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
        exoPlayer.stop(); exoPlayer.clearMediaItems()
        exoPlayer.setMediaItem(MediaItem.fromUri(Uri.parse(resolved)))
        exoPlayer.prepare(); exoPlayer.playWhenReady = true
    }

    Scaffold(topBar = { TopAppBar(title = { Text(detail?.vodName ?: "视频详情", maxLines = 1) }, navigationIcon = { IconButton(onClick = onBack) { AppIcon("arrow_back_rounded", contentDescription = "返回") } }) }) { inner ->
        when {
            loading -> Box(Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            error != null && detail == null -> Box(Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.Center) { Column(horizontalAlignment = Alignment.CenterHorizontally) { Text(error ?: "加载失败"); Spacer(Modifier.height(8.dp)); Button(onClick = { scope.launch { loading = true; error = null; runCatching { repo.fetchVideoDetail(vodId) }.onSuccess { detail = it; loading = false }.onFailure { error = it.message; loading = false } } }) { Text("重试") } } }
            detail == null -> Box(Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.Center) { Text("无数据") }
            else -> Column(Modifier.fillMaxSize().padding(inner).verticalScroll(rememberScrollState())) {
                Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(Color.Black)) {
                    AndroidView(factory = { ctx -> PlayerView(ctx).apply { player = exoPlayer; useController = true } }, modifier = Modifier.fillMaxSize(), update = { it.player = exoPlayer })
                    if (buffering && playError == null) CircularProgressIndicator(Modifier.align(Alignment.Center), color = Color.White)
                    if (playError != null) Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) { Text(playError ?: "", color = Color.White); Spacer(Modifier.height(8.dp)); Button(onClick = { retryNonce++ }) { Text("重试") } }
                }
                Column(Modifier.padding(16.dp)) {
                    Text(detail!!.vodName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text(listOfNotNull(detail!!.vodYear.takeIf { it.isNotBlank() }, detail!!.vodArea.takeIf { it.isNotBlank() }, detail!!.vodRemarks.takeIf { it.isNotBlank() }).joinToString(" · "), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (detail!!.vodActor.isNotBlank()) { Spacer(Modifier.height(4.dp)); Text("演员：${detail!!.vodActor}", style = MaterialTheme.typography.bodySmall) }
                    if (detail!!.vodContent.isNotBlank()) { Spacer(Modifier.height(8.dp)); Text(detail!!.vodContent.replace(Regex("<[^>]+>"), "").trim(), style = MaterialTheme.typography.bodySmall) }
                    Spacer(Modifier.height(12.dp))
                    if (sources.size > 1) {
                        Text("播放源", fontWeight = FontWeight.SemiBold); Spacer(Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { itemsIndexed(sources) { idx, s -> FilterChip(selected = idx == sourceIndex, onClick = { sourceIndex = idx; episodeIndex = 0 }, label = { Text(s.displayName) }) } }
                        Spacer(Modifier.height(10.dp))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { scope.launch { val ok = interactionRepo.toggleFavorite(vodId, detail!!.vodName, detail!!.vodPic, 1, isFav); if (ok) isFav = !isFav } }) { Text(if (isFav) "已收藏" else "收藏") }
                        OutlinedButton(onClick = { onOpenComments(vodId, 1) }) { Text("评论") }
                        OutlinedButton(onClick = { onWatchTogether(vodId, detail!!.vodName) }) { Text("一起看") }
                        OutlinedButton(onClick = {
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, "我在看《${detail!!.vodName}》 $vodId")
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "分享"))
                        }) { Text("分享") }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("选集", fontWeight = FontWeight.SemiBold); Spacer(Modifier.height(8.dp))
                    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        episodes.forEachIndexed { idx, ep ->
                            val selected = idx == episodeIndex
                            Surface(shape = RoundedCornerShape(10.dp), color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.clickable { episodeIndex = idx }) {
                                Text(ep.name.ifBlank { "${idx + 1}" }, modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
