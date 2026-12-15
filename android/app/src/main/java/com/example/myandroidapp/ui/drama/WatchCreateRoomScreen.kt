package com.example.myandroidapp.ui.drama

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myandroidapp.R
import com.example.myandroidapp.data.model.VideoItem
import com.example.myandroidapp.data.repository.DramaRepository
import com.example.myandroidapp.data.repository.WatchTogetherRepository
import com.example.myandroidapp.data.session.SessionManager
import com.example.myandroidapp.ui.icon.AppIcon
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WatchCreateRoomScreen(
    initialVodId: Int = 0,
    initialVodName: String = "",
    initialPlayUrl: String = "",
    initialEpisodeIndex: Int = 0,
    onBack: () -> Unit,
    onRoomCreated: (roomId: Int, roomName: String, wsUrl: String, password: String, vodId: Int, vodName: String, playUrl: String, episodeIndex: Int) -> Unit,
) {
    val dramaRepo = remember { DramaRepository() }
    val watchRepo = remember { WatchTogetherRepository() }
    val scope = rememberCoroutineScope()
    val defaultUserName = SessionManager.user?.displayName?.ifBlank { "我" } ?: "我"

    var title by remember { mutableStateOf(if (initialVodName.isNotBlank()) "${defaultUserName}的一起看" else "") }
    var password by remember { mutableStateOf("") }
    var obscure by remember { mutableStateOf(true) }
    var selectedVodId by remember { mutableStateOf(initialVodId) }
    var selectedVodName by remember { mutableStateOf(initialVodName) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    // 选择视频（对齐 maccms10-app：搜索页选择）
    var showPicker by remember { mutableStateOf(false) }
    var keyword by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }

    LaunchedEffect(showPicker) {
        if (showPicker && results.isEmpty()) {
            doSearch()
        }
    }

    fun doSearch() {
        scope.launch {
            searching = true
            runCatching { dramaRepo.fetchDramaList(typeId = 0, keyword = keyword.trim(), page = 1, limit = 30) }
                .onSuccess { (list, _) -> results = list }
                .onFailure { message = it.message ?: "搜索失败" }
            searching = false
        }
    }

    fun create() {
        if (busy) return
        val vodId = selectedVodId
        if (vodId <= 0) { message = "请先选择视频"; return }
        val name = title.trim()
        if (name.isEmpty()) { message = "请输入房间标题"; return }
        val pwd = password
        if (pwd.isNotEmpty() && (pwd.length < 6 || pwd.length > 20)) { message = "房间密码需为6-20位"; return }
        busy = true
        message = null
        scope.launch {
            runCatching {
                watchRepo.createRoom(
                    roomName = name,
                    vodId = vodId,
                    vodName = selectedVodName,
                    userName = defaultUserName,
                    playUrl = initialPlayUrl,
                    episodeIndex = initialEpisodeIndex,
                    password = pwd,
                )
            }.onSuccess { res ->
                busy = false
                val room = res.obj("room")
                val roomId = room.int("room_id").takeIf { it > 0 } ?: res.int("room_id")
                if (roomId <= 0) {
                    message = res.str("msg").ifBlank { "创建失败" }
                    return@onSuccess
                }
                onRoomCreated(
                    roomId,
                    room.str("room_name").ifBlank { name },
                    res.str("ws_url"),
                    pwd,
                    room.int("vod_id").takeIf { it > 0 } ?: vodId,
                    room.str("vod_name").ifBlank { selectedVodName },
                    res.str("play_url").ifBlank { initialPlayUrl },
                    room.int("episode_index").let { if (it > 0) it else initialEpisodeIndex },
                )
            }.onFailure {
                busy = false
                message = it.message ?: "创建失败"
            }
        }
    }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { inner ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(inner)
                .statusBarsPadding()
        ) {
            // 顶部栏（对齐 maccms10-app：返回 + 居中“创建房间” + 右占位）
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 12.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    AppIcon("arrow_back_rounded", contentDescription = "返回", size = 20.sp)
                }
                Text(
                    "创建房间",
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.width(40.dp))
            }

            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp)
            ) {
                // 封面图（对齐 maccms10-app：id.jpg，16:9，圆角16，覆盖文案）
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(16.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.watch_create_cover),
                        contentDescription = "封面",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.18f)))
                    Text(
                        text = "房间名: ${title.trim().ifEmpty { "未命名" }}",
                        modifier = Modifier.padding(start = 14.dp, top = 14.dp),
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (selectedVodName.isNotBlank()) {
                        Text(
                            text = selectedVodName,
                            modifier = Modifier.align(Alignment.BottomStart).padding(start = 14.dp, bottom = 14.dp, end = 14.dp),
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(Modifier.height(20.dp))
                Text("房间标题", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        modifier = Modifier.weight(1f),
                        placeholder = { Text("请输入房间标题") },
                        leadingIcon = { AppIcon("edit_rounded", contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "选择视频",
                        modifier = Modifier.clickable { showPicker = true }.padding(horizontal = 10.dp, vertical = 12.dp),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Spacer(Modifier.height(18.dp))
                Text("房间密码", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.height(10.dp))
                val borderColor = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) Color.White.copy(alpha = 0.14f) else Color(0xFFE7E9EE)
                val fieldBg = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) Color(0xCC1A1F34) else Color.White
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(fieldBg, RoundedCornerShape(14.dp))
                        .border(1.dp, borderColor, RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AppIcon("lock_rounded", contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, size = 20.sp)
                    Spacer(Modifier.width(8.dp))
                    BasicTextField(
                        value = password,
                        onValueChange = { if (it.length <= 20) password = it },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        visualTransformation = if (obscure) PasswordVisualTransformation() else VisualTransformation.None,
                        decorationBox = { innerTextField ->
                            if (password.isEmpty()) Text("请输入房间密码(6-20位)（选填）", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                            innerTextField()
                        }
                    )
                    IconButton(onClick = { obscure = !obscure }, modifier = Modifier.size(28.dp)) {
                        AppIcon(if (obscure) "visibility_off" else "visibility_outlined", contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, size = 20.sp)
                    }
                }
                Box(Modifier.fillMaxWidth().padding(top = 6.dp), contentAlignment = Alignment.CenterEnd) {
                    Text("${password.length}/20", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                if (!message.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(message ?: "", color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
                }

                Spacer(Modifier.height(28.dp))
                Button(
                    onClick = { create() },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8B1E1E), contentColor = Color.White)
                ) {
                    Text(if (busy) "创建中..." else "立即创建", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (showPicker) {
        androidx.compose.ui.window.Dialog(onDismissRequest = { showPicker = false }, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = { Text("选择视频") },
                        navigationIcon = { IconButton(onClick = { showPicker = false }) { AppIcon("arrow_back_rounded", contentDescription = "返回") } }
                    )
                }
            ) { inner ->
                Column(Modifier.fillMaxSize().padding(inner).padding(horizontal = 16.dp)) {
                    OutlinedTextField(
                        value = keyword,
                        onValueChange = { keyword = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("搜索视频") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        trailingIcon = {
                            TextButton(onClick = { doSearch() }, enabled = !searching) { Text(if (searching) "搜索中" else "搜索") }
                        }
                    )
                    Spacer(Modifier.height(10.dp))
                    if (searching && results.isEmpty()) {
                        Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                    }
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                        results.forEach { item ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                tonalElevation = 1.dp,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable {
                                    selectedVodId = item.vodId
                                    selectedVodName = item.vodName
                                    title = item.vodName // 对齐 maccms10-app：选择后填充标题
                                    showPicker = false
                                }
                            ) {
                                Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    if (item.vodPic.isNotBlank()) {
                                        coil.compose.AsyncImage(
                                            model = com.example.myandroidapp.data.api.ApiClient.resolveUrl(item.vodPic),
                                            contentDescription = item.vodName,
                                            modifier = Modifier.size(56.dp, 74.dp).clip(RoundedCornerShape(8.dp)),
                                            contentScale = androidx.compose.ui.layout.ContentScale.Crop
                                        )
                                        Spacer(Modifier.width(10.dp))
                                    }
                                    Column(Modifier.weight(1f)) {
                                        Text(item.vodName, fontWeight = FontWeight.SemiBold, maxLines = 2)
                                        Spacer(Modifier.height(4.dp))
                                        Text(item.vodRemarks.ifBlank { item.vodYear.ifBlank { "视频" } }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    if (selectedVodId == item.vodId) {
                                        AppIcon("check_rounded", contentDescription = "已选", tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                        if (!searching && keyword.isNotBlank() && results.isEmpty()) {
                            Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { Text("暂无结果", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                    }
                }
            }
        }
    }
}

private fun com.google.gson.JsonObject.obj(key: String): com.google.gson.JsonObject =
    runCatching { if (has(key) && get(key).isJsonObject) getAsJsonObject(key) else com.google.gson.JsonObject() }.getOrDefault(com.google.gson.JsonObject())
private fun com.google.gson.JsonObject.str(key: String): String =
    runCatching { if (has(key) && !get(key).isJsonNull) get(key).asString else "" }.getOrDefault("")
private fun com.google.gson.JsonObject.int(key: String): Int =
    runCatching { if (has(key) && !get(key).isJsonNull) get(key).asInt else 0 }.getOrDefault(0)
