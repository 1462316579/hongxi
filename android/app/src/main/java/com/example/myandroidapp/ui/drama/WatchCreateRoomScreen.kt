package com.example.myandroidapp.ui.drama

import com.example.myandroidapp.ui.icon.AppIcon
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.myandroidapp.R
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.myandroidapp.data.model.VideoItem
import com.example.myandroidapp.data.repository.DramaRepository
import com.example.myandroidapp.data.repository.WatchTogetherRepository
import com.example.myandroidapp.data.session.SessionManager
import com.google.gson.JsonObject
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WatchCreateRoomScreen(
    initialVodId: Int = 0,
    initialVodName: String = "",
    onBack: () -> Unit,
    onRoomCreated: (roomId: Int, roomName: String, wsUrl: String, password: String, vodId: Int, vodName: String, playUrl: String, episodeIndex: Int) -> Unit,
) {
    val dramaRepo = remember { DramaRepository() }
    val watchRepo = remember { WatchTogetherRepository() }
    val scope = rememberCoroutineScope()

    val defaultUserName = SessionManager.user?.displayName?.ifBlank { "我" } ?: "我"
    var roomName by remember { mutableStateOf(if (initialVodName.isNotBlank()) "${defaultUserName}的一起看" else "") }
    var password by remember { mutableStateOf("") }
    var keyword by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var selectedVodId by remember { mutableStateOf(initialVodId) }
    var selectedVodName by remember { mutableStateOf(initialVodName) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    fun search() {
        scope.launch {
            runCatching { dramaRepo.fetchDramaList(typeId = 0, keyword = keyword.trim(), page = 1, limit = 20) }
                .onSuccess { (list, _) -> results = list }
                .onFailure { message = it.message ?: "搜索失败" }
        }
    }

    fun create() {
        if (busy) return
        val vodId = selectedVodId
        if (vodId <= 0) { message = "请先选择剧集"; return }
        val userName = SessionManager.user?.displayName?.ifBlank { "我" } ?: "我"
        val name = roomName.trim().ifBlank { "${userName}的一起看" }
        val pwd = password.trim()
        if (pwd.isNotEmpty() && (pwd.length < 6 || pwd.length > 20)) { message = "房间密码需为6-20位"; return }
        busy = true
        message = null
        scope.launch {
            runCatching {
                watchRepo.createRoom(
                    roomName = name,
                    vodId = vodId,
                    vodName = selectedVodName,
                    userName = userName,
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
                    res.str("play_url"),
                    room.int("episode_index"),
                )
            }.onFailure {
                busy = false
                message = it.message ?: "创建失败"
            }
        }
    }

    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text("创建一起看房间") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        AppIcon("arrow_back_rounded", contentDescription = "返回")
                    }
                }
            )
        }
    ) { inner ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(inner).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Spacer(Modifier.height(4.dp))
                Image(
                    painter = painterResource(id = R.drawable.watch_create_cover),
                    contentDescription = "一起看封面",
                    modifier = Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(16.dp)),
                    contentScale = ContentScale.Crop
                )
                Spacer(Modifier.height(12.dp))
                Text("已选剧集：${selectedVodName.ifBlank { "未选择" }}", fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(value = roomName, onValueChange = { roomName = it }, modifier = Modifier.fillMaxWidth(), label = { Text("房间标题") }, singleLine = true)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = password, onValueChange = { password = it }, modifier = Modifier.fillMaxWidth(), label = { Text("房间密码（可选，6-20位）") }, singleLine = true)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = keyword, onValueChange = { keyword = it }, modifier = Modifier.fillMaxWidth(), label = { Text("搜索剧集") }, singleLine = true)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = { search() }) { Text("搜索剧集") }
                    Button(onClick = { create() }, enabled = !busy) { Text(if (busy) "创建中..." else "创建房间") }
                }
                if (message != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(message ?: "", color = MaterialTheme.colorScheme.error)
                }
                Spacer(Modifier.height(8.dp))
                Text("选择剧集（点击选择）", style = MaterialTheme.typography.titleSmall)
            }
            items(results, key = { it.vodId }) { item ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            selectedVodId = item.vodId
                            selectedVodName = item.vodName
                            if (roomName.isBlank()) roomName = "${item.vodName} 一起看"
                        }
                        .padding(vertical = 10.dp)
                ) {
                    Text(item.vodName, fontWeight = if (selectedVodId == item.vodId) FontWeight.Bold else FontWeight.Normal)
                    Text(item.vodRemarks.ifBlank { item.vodYear }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

private fun JsonObject.str(key: String): String = get(key)?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
private fun JsonObject.int(key: String): Int = get(key)?.takeIf { !it.isJsonNull }?.let { runCatching { it.asInt }.getOrNull() ?: runCatching { it.asString.toInt() }.getOrNull() } ?: 0
private fun JsonObject.obj(key: String): JsonObject = get(key)?.takeIf { it.isJsonObject }?.asJsonObject ?: JsonObject()
