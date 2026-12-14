package com.example.myandroidapp.ui.drama

import com.example.myandroidapp.ui.icon.AppIcon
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.myandroidapp.data.repository.WatchRoomItem
import com.example.myandroidapp.data.repository.WatchTogetherRepository
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WatchTogetherScreen(
    vodId: Int = 0,
    vodName: String = "",
    onBack: () -> Unit,
    onCreateRoom: () -> Unit,
    onJoinRoom: (roomId: Int, roomName: String, password: String, vodId: Int, vodName: String, playUrl: String, episodeIndex: Int) -> Unit,
) {
    val repo = remember { WatchTogetherRepository() }
    val scope = rememberCoroutineScope()
    var rooms by remember { mutableStateOf<List<WatchRoomItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var keyword by remember { mutableStateOf("") }
    var showSearch by remember { mutableStateOf(false) }
    var joining by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var passwordRoom by remember { mutableStateOf<WatchRoomItem?>(null) }
    var passwordInput by remember { mutableStateOf("") }

    fun load() {
        scope.launch {
            loading = true
            error = null
            runCatching { repo.fetchRooms(vodId = vodId.takeIf { it > 0 }, keyword = keyword.trim()) }
                .onSuccess {
                    rooms = it
                    loading = false
                }
                .onFailure {
                    error = it.message ?: "加载失败"
                    loading = false
                }
        }
    }

    fun doJoin(room: WatchRoomItem, password: String = "") {
        if (joining) return
        joining = true
        message = null
        scope.launch {
            runCatching { repo.joinRoom(room.roomId, password) }
                .onSuccess { res ->
                    joining = false
                    val r = res.getAsJsonObject("room") ?: com.google.gson.JsonObject()
                    fun str(key: String): String = r.get(key)?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty().ifBlank {
                        res.get(key)?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
                    }
                    fun int(key: String): Int = runCatching { (r.get(key) ?: res.get(key))?.asInt ?: 0 }.getOrDefault(0)
                    onJoinRoom(
                        room.roomId,
                        str("room_name").ifBlank { room.roomName },
                        password,
                        int("vod_id").takeIf { it > 0 } ?: room.vodId,
                        str("vod_name").ifBlank { room.vodName },
                        str("play_url"),
                        int("episode_index"),
                    )
                }
                .onFailure {
                    joining = false
                    message = it.message ?: "加入失败"
                }
        }
    }

    LaunchedEffect(Unit) { load() }

    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text("一起看", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        AppIcon("arrow_back_rounded", contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(onClick = { showSearch = !showSearch }) {
                        AppIcon("search_rounded", contentDescription = "搜索")
                    }
                    IconButton(onClick = { load() }) {
                        AppIcon("refresh_rounded", contentDescription = "刷新")
                    }
                    IconButton(onClick = onCreateRoom) {
                        AppIcon("add_rounded", contentDescription = "创建房间")
                    }
                }
            )
        }
    ) { inner ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner)
                .padding(horizontal = 16.dp)
        ) {
            if (showSearch) {
                OutlinedTextField(
                    value = keyword,
                    onValueChange = { keyword = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("搜索房间/片名") },
                    trailingIcon = {
                        Button(onClick = { load() }, enabled = !loading) { Text("搜索") }
                    }
                )
                Spacer(Modifier.height(8.dp))
            }
            if (message != null) {
                Text(message ?: "", color = MaterialTheme.colorScheme.error)
                Spacer(Modifier.height(8.dp))
            }

            when {
                loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                error != null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(error ?: "加载失败", color = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = { load() }) { Text("重试") }
                    }
                }
                rooms.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        AppIcon("group_rounded", contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(12.dp))
                        Text("暂无房间，点击右下角创建一起看房间", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(rooms, key = { it.roomId }) { room ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            tonalElevation = 2.dp,
                            modifier = Modifier.fillMaxWidth().clickable(enabled = !joining) {
                                if (room.hasPassword) {
                                    passwordInput = ""
                                    passwordRoom = room
                                } else {
                                    doJoin(room)
                                }
                            }
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(room.roomName, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                    if (room.hasPassword) {
                                        AppIcon("lock_rounded", contentDescription = "需密码", tint = MaterialTheme.colorScheme.onSurfaceVariant, size = 16.sp)
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Text("片名：${room.vodName.ifBlank { "-" }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.height(2.dp))
                                Text("房主：${room.userName.ifBlank { "-" }}  ·  在线 ${room.onlineCount} 人", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.height(8.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(if (room.hasPassword) "需要密码" else "公开房间", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(Modifier.weight(1f))
                                    Text("点击加入", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(80.dp)) }
                }
            }
        }
    }

    // 简单密码弹窗（当前接口若需要密码会报错，用户可重试时输入）
    if (passwordRoom != null) {
        AlertDialog(
            onDismissRequest = { passwordRoom = null },
            title = { Text("输入房间密码") },
            text = { OutlinedTextField(value = passwordInput, onValueChange = { passwordInput = it }, singleLine = true, label = { Text("密码") }) },
            confirmButton = {
                TextButton(onClick = {
                    val room = passwordRoom ?: return@TextButton
                    passwordRoom = null
                    doJoin(room, passwordInput)
                }) { Text("加入") }
            },
            dismissButton = { TextButton(onClick = { passwordRoom = null }) { Text("取消") } }
        )
    }
}
