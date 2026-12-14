package com.example.myandroidapp.ui.drama

import com.example.myandroidapp.ui.icon.AppIcon
import android.net.Uri
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import com.example.myandroidapp.data.repository.DramaRepository
import com.example.myandroidapp.data.repository.WatchTogetherRepository
import com.example.myandroidapp.data.session.SessionManager
import com.google.gson.Gson
import com.google.gson.JsonObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.TimeUnit
import kotlin.math.abs

private data class RoomMsg(val user: String, val text: String, val system: Boolean = false, val mine: Boolean = false)

@Composable
fun WatchRoomScreen(
    roomId: Int,
    roomName: String,
    password: String = "",
    vodId: Int = 0,
    vodName: String = "",
    initialPlayUrl: String = "",
    initialEpisodeIndex: Int = 0,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val watchRepo = remember { WatchTogetherRepository() }
    val dramaRepo = remember { DramaRepository() }
    val gson = remember { Gson() }

    var status by remember { mutableStateOf("连接中...") }
    var onlineCount by remember { mutableIntStateOf(0) }
    var isHost by remember { mutableStateOf(false) }
    var input by remember { mutableStateOf("") }
    var playUrl by remember { mutableStateOf(initialPlayUrl) }
    var reconnectNonce by remember { mutableIntStateOf(0) }
    var reconnectAttempts by remember { mutableIntStateOf(0) }
    var welcomeReceivedState by remember { mutableStateOf(false) }
    val messages = remember { mutableStateListOf<RoomMsg>() }
    val listState = rememberLazyListState()

    val exoPlayer = remember {
        ExoPlayer.Builder(context).build().apply { playWhenReady = false }
    }
    var wsRef by remember { mutableStateOf<WebSocket?>(null) }

    // 播放地址准备（无直链时从剧集详情取；支持短剧/剧集视频）
    LaunchedEffect(vodId, initialPlayUrl) {
        if (playUrl.isNotBlank()) return@LaunchedEffect
        if (vodId <= 0) return@LaunchedEffect
        runCatching {
            // 先尝试视频详情（剧集视频），失败再尝试短剧详情
            val (detail, mid) = runCatching { dramaRepo.fetchVideoDetail(vodId) to 1 }
                .getOrElse { dramaRepo.fetchDramaDetail(vodId) to 13 }
            val source = detail.playList.firstOrNull()
            val ep = source?.episodes?.getOrNull(initialEpisodeIndex.coerceAtLeast(0)) ?: source?.episodes?.firstOrNull()
            val raw = ep?.url.orEmpty()
            if (raw.isBlank()) return@runCatching ""
            dramaRepo.resolvePlayUrl(
                rawUrl = raw,
                from = source?.code.orEmpty(),
                mid = mid,
                needsParse = source?.needsParse == true,
                parseApi = source?.parseUrl.orEmpty(),
            )
        }.onSuccess { resolved ->
            if (resolved.isNotBlank()) playUrl = resolved
        }
    }

    // 设置播放源
    LaunchedEffect(playUrl) {
        val url = playUrl.trim()
        if (url.isBlank()) return@LaunchedEffect
        exoPlayer.setMediaItem(MediaItem.fromUri(Uri.parse(url)))
        exoPlayer.prepare()
    }

    // WebSocket 同步
    DisposableEffect(roomId, password, playUrl, reconnectNonce) {
        val client = OkHttpClient.Builder()
            .readTimeout(0, TimeUnit.MILLISECONDS)
            .pingInterval(20, TimeUnit.SECONDS)
            .build()

        var ws: WebSocket? = null
        var closed = false
        var syncJob: Job? = null
        var applyingRemote = false
        var lastPos = 0L
        var lastPlaying = false
        var welcomeReceived = false
        var reconnectAttempts = reconnectNonce // reuse as marker only; actual attempts tracked by state below
        var attempts = 0

        fun send(type: String, payload: Map<String, Any?> = emptyMap()) {
            val obj = JsonObject()
            obj.addProperty("type", type)
            payload.forEach { (k, v) ->
                when (v) {
                    is String -> obj.addProperty(k, v)
                    is Number -> obj.addProperty(k, v)
                    is Boolean -> obj.addProperty(k, v)
                    null -> {}
                    else -> obj.addProperty(k, v.toString())
                }
            }
            ws?.send(gson.toJson(obj))
        }

        fun sendSync(action: String? = null) {
            if (!isHost) return
            val p = exoPlayer
            val a = action ?: if (p.isPlaying) "play" else "pause"
            send("sync", mapOf("action" to a, "time" to (p.currentPosition / 1000.0)))
        }

        fun applyRemote(action: String, seconds: Double) {
            if (isHost) return
            val target = (seconds * 1000).toLong().coerceAtLeast(0L)
            scope.launch(Dispatchers.Main) {
                applyingRemote = true
                try {
                    if (abs(exoPlayer.currentPosition - target) > 900) {
                        exoPlayer.seekTo(target)
                    }
                    when (action) {
                        "play" -> exoPlayer.playWhenReady = true
                        "pause" -> exoPlayer.playWhenReady = false
                        "seek" -> { /* seek 已处理 */ }
                    }
                } finally {
                    delay(120)
                    applyingRemote = false
                    lastPos = exoPlayer.currentPosition
                    lastPlaying = exoPlayer.isPlaying
                }
            }
        }

        val listener = object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                ws = webSocket
                scope.launch(Dispatchers.Main) { wsRef = webSocket }
                val token = ApiClient.token.orEmpty()
                val userName = SessionManager.user?.displayName?.ifBlank { "我" } ?: "我"
                val auth = JsonObject().apply {
                    addProperty("type", "auth")
                    addProperty("room_id", roomId)
                    addProperty("token", token)
                    addProperty("user_name", userName)
                    addProperty("password", password)
                }
                webSocket.send(gson.toJson(auth))
                scope.launch(Dispatchers.Main) { status = "已连接，等待房间确认..." }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                text.lineSequence().forEach { line ->
                    val t = line.trim()
                    if (t.isEmpty()) return@forEach
                    val data = runCatching { gson.fromJson(t, JsonObject::class.java) }.getOrNull() ?: return@forEach
                    val type = data.str("type")
                    scope.launch(Dispatchers.Main) {
                        when (type) {
                            "welcome" -> {
                                val reconnecting = reconnectAttempts > 0
                                reconnectAttempts = 0
                                welcomeReceived = true
                                welcomeReceivedState = true
                                isHost = data.bool("is_creator")
                                onlineCount = data.int("online_count").takeIf { it > 0 } ?: onlineCount
                                status = "已连接"
                                messages.add(RoomMsg("系统", if (reconnecting) "已重新连接房间" else "已进入房间 ${roomName}", system = true))
                                if (!isHost) messages.add(RoomMsg("系统", "当前为观看模式，播放进度将跟随房主", system = true))
                                syncJob?.cancel()
                                syncJob = scope.launch {
                                    var tick = 0
                                    while (!closed) {
                                        delay(5000)
                                        tick++
                                        if (isHost) sendSync()
                                        if (tick % 4 == 0) send("ping") // 20s
                                    }
                                }
                            }
                            "online_count" -> onlineCount = data.int("online_count")
                            "chat" -> {
                                val msg = RoomMsg(
                                    user = data.str("user_name").ifBlank { "匿名" },
                                    text = data.str("message"),
                                    system = false,
                                    mine = false,
                                )
                                messages.add(msg)
                            }
                            "sync", "snapshot" -> {
                                val action = data.str("action")
                                val time = data.double("time")
                                if (action.isNotBlank() && !isHost) applyRemote(action, time)
                            }
                            "user_join" -> messages.add(RoomMsg("系统", "${data.str("user_name").ifBlank { "成员" }} 加入了房间", system = true))
                            "user_leave" -> messages.add(RoomMsg("系统", "${data.str("user_name").ifBlank { "成员" }} 离开了房间", system = true))
                            "ping" -> send("pong")
                            "error" -> {
                                val msg = data.str("msg").ifBlank { "连接错误" }
                                val fatal = listOf("房间", "未登录", "密码", "401", "403").any { msg.contains(it) }
                                if (fatal) {
                                    status = msg
                                    reconnectAttempts = 99
                                    closed = true
                                    runCatching { ws?.close(1000, "error") }
                                    messages.add(RoomMsg("系统", msg, system = true))
                                } else if (welcomeReceived) {
                                    messages.add(RoomMsg("系统", msg, system = true))
                                } else {
                                    status = msg
                                    messages.add(RoomMsg("系统", msg, system = true))
                                }
                            }
                        }
                    }
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (closed) return
                scope.launch(Dispatchers.Main) {
                    wsRef = null
                    reconnectAttempts++
                    if (!welcomeReceivedState && reconnectAttempts > 3) {
                        status = "连接失败，请重新进入房间"
                        return@launch
                    }
                    if (reconnectAttempts > 8) {
                        status = "连接已断开，请重新进入房间"
                        return@launch
                    }
                    val sec = (reconnectAttempts * 2).coerceIn(2, 10)
                    status = "连接已断开，$sec 秒后重连"
                    delay(sec * 1000L)
                    if (!closed) reconnectNonce++
                }
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (closed) return
                scope.launch(Dispatchers.Main) {
                    wsRef = null
                    reconnectAttempts++
                    if (!welcomeReceivedState && reconnectAttempts > 3) {
                        status = "连接失败，请重新进入房间"
                        return@launch
                    }
                    if (reconnectAttempts > 8) {
                        status = "连接已断开，请重新进入房间"
                        return@launch
                    }
                    val sec = (reconnectAttempts * 2).coerceIn(2, 10)
                    status = "连接已断开，$sec 秒后重连"
                    delay(sec * 1000L)
                    if (!closed) reconnectNonce++
                }
            }
        }

        val request = Request.Builder().url(watchRepo.watchWsUrl()).build()
        client.newWebSocket(request, listener)

        // 房主本地操作同步（play/pause/seek）
        val playerListener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (!isHost || applyingRemote || closed) return
                sendSync(if (isPlaying) "play" else "pause")
                lastPlaying = isPlaying
                lastPos = exoPlayer.currentPosition
            }

            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int,
            ) {
                if (!isHost || applyingRemote || closed) return
                val delta = abs(newPosition.positionMs - oldPosition.positionMs)
                if (delta >= 1200) {
                    sendSync("seek")
                }
                lastPos = newPosition.positionMs
            }
        }
        exoPlayer.addListener(playerListener)

        onDispose {
            closed = true
            syncJob?.cancel()
            exoPlayer.removeListener(playerListener)
            runCatching { ws?.close(1000, "leave") }
            wsRef = null
            client.dispatcher.executorService.shutdown()
        }
    }

    DisposableEffect(Unit) {
        onDispose { exoPlayer.release() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF101010))
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                AppIcon("arrow_back_rounded", contentDescription = "返回", tint = Color.White)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(roomName.ifBlank { "一起看房间" }, color = Color.White, fontWeight = FontWeight.Bold)
                val sub = buildList {
                    if (vodName.isNotBlank()) add(vodName)
                    add(status)
                    add("在线 $onlineCount 人")
                    if (isHost) add("房主")
                }.joinToString(" · ")
                Text(
                    sub,
                    color = Color.White.copy(alpha = 0.72f),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1
                )
            }
            Button(onClick = { reconnectAttempts = 0; reconnectNonce++; status = "重连中..." }) { Text("重连") }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(Color.Black)
        ) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        player = exoPlayer
                        useController = true
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    }
                },
                modifier = Modifier.fillMaxSize(),
                update = { it.player = exoPlayer }
            )
            if (playUrl.isBlank()) {
                Text(
                    "等待播放地址...",
                    color = Color.White,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
        }

        Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
            Text("聊天/同步消息", color = Color.White, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(messages.size) { idx ->
                    val msg = messages[idx]
                    val bg = when {
                        msg.system -> Color(0xFF203040)
                        msg.mine -> Color(0xFF2F6B4F)
                        else -> Color(0xFF2A2A2A)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (msg.mine) Arrangement.End else Arrangement.Start
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth(0.86f)
                                .background(bg, RoundedCornerShape(10.dp))
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            if (!msg.system) {
                                Text(
                                    msg.user.ifBlank { "用户" },
                                    color = Color.White.copy(alpha = 0.65f),
                                    style = MaterialTheme.typography.labelSmall
                                )
                                Spacer(Modifier.height(2.dp))
                            }
                            Text(
                                if (msg.system) msg.text else msg.text,
                                color = if (msg.system) Color(0xFF9FD3FF) else Color.White.copy(alpha = 0.95f),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
            LaunchedEffect(messages.size) {
                if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1)
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    placeholder = { Text("发消息（同步由房主控制）") }
                )
                Spacer(Modifier.width(8.dp))
                Button(onClick = {
                    val text = input.trim()
                    if (text.isBlank()) return@Button
                    if (text.length > 500) {
                        messages.add(RoomMsg("系统", "消息不能超过 500 个字符", system = true))
                        return@Button
                    }
                    val hasLink = Regex("""https?://|www\.|[a-z0-9][a-z0-9\-]{1,62}\.(com|cn|net|org|io|me|tv|cc|vip|xyz|top|info|app|live|site|shop|link|co|uk|jp|kr|ru|de|fr|edu|gov|biz|pro|mobi|asia)(/|\?|#|:|\s|$)""", RegexOption.IGNORE_CASE)
                        .containsMatchIn(text)
                    if (hasLink) {
                        messages.add(RoomMsg("系统", "聊天消息不允许发送网页链接", system = true))
                        return@Button
                    }
                    messages.add(RoomMsg(SessionManager.user?.displayName?.ifBlank { "我" } ?: "我", text, mine = true))
                    input = ""
                    val obj = JsonObject().apply {
                        addProperty("type", "chat")
                        addProperty("message", text)
                    }
                    wsRef?.send(gson.toJson(obj))
                }) { Text("发送") }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                if (isHost) "你是房主：播放/暂停/拖动会同步给房间成员" else "观看模式：播放进度跟随房主",
                color = Color.White.copy(alpha = 0.65f),
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

private fun JsonObject.str(key: String): String = get(key)?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
private fun JsonObject.int(key: String): Int = get(key)?.takeIf { !it.isJsonNull }?.let { runCatching { it.asInt }.getOrNull() ?: runCatching { it.asString.toInt() }.getOrNull() } ?: 0
private fun JsonObject.double(key: String): Double = get(key)?.takeIf { !it.isJsonNull }?.let { runCatching { it.asDouble }.getOrNull() ?: runCatching { it.asString.toDouble() }.getOrNull() } ?: 0.0
private fun JsonObject.bool(key: String): Boolean {
    val el = get(key) ?: return false
    if (el.isJsonNull) return false
    return runCatching { el.asBoolean }.getOrElse { runCatching { el.asInt == 1 }.getOrDefault(false) || el.asString == "1" || el.asString.equals("true", true) }
}
