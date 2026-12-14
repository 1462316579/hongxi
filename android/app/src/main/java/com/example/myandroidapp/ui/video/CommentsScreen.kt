package com.example.myandroidapp.ui.video

import com.example.myandroidapp.ui.icon.AppIcon
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myandroidapp.data.api.ApiClient
import com.example.myandroidapp.data.session.SessionManager
import com.google.gson.JsonObject
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommentsScreen(vodId: Int, mid: Int = 13, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var loadingMore by remember { mutableStateOf(false) }
    var page by remember { mutableIntStateOf(1) }
    var hasMore by remember { mutableStateOf(true) }
    var input by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf<String?>(null) }
    var replyTo by remember { mutableStateOf<Pair<Int, String>?>(null) }
    var sort by remember { mutableStateOf("最新") }

    fun sortList(list: List<JsonObject>): List<JsonObject> {
        return if (sort == "最热") list.sortedByDescending { it.int("comment_up").takeIf { v -> v > 0 } ?: it.int("up") }
        else list.sortedByDescending { it.timeValue() }
    }

    fun load(reset: Boolean = true) {
        scope.launch {
            if (reset) { loading = true; page = 1; hasMore = true } else { loadingMore = true }
            val targetPage = if (reset) 1 else page + 1
            runCatching { ApiClient.api.getComments(vodId = vodId, mid = mid, page = targetPage, limit = 20) }
                .onSuccess { res ->
                    val arr = when {
                        res.has("list") && res.get("list").isJsonArray -> res.getAsJsonArray("list")
                        res.has("data") && res.get("data").isJsonObject && res.getAsJsonObject("data").has("list") -> res.getAsJsonObject("data").getAsJsonArray("list")
                        res.has("data") && res.get("data").isJsonArray -> res.getAsJsonArray("data")
                        else -> com.google.gson.JsonArray()
                    }
                    val newItems = arr.mapNotNull { if (it.isJsonObject) it.asJsonObject else null }
                    val merged = if (reset) newItems else items + newItems
                    items = sortList(merged)
                    page = targetPage
                    hasMore = newItems.size >= 20
                    loading = false
                    loadingMore = false
                }.onFailure { e -> msg = e.message; loading = false; loadingMore = false }
        }
    }

    LaunchedEffect(vodId, mid) { load(reset = true) }
    LaunchedEffect(sort) { if (items.isNotEmpty()) items = sortList(items) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("全部评论", fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { AppIcon("arrow_back_rounded", contentDescription = "返回") } }
            )
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp, shadowElevation = 6.dp) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp).navigationBarsPadding().imePadding()) {
                    if (replyTo != null) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 8.dp)) {
                            Text("回复 @${replyTo?.second}", color = MaterialTheme.colorScheme.primary, fontSize = 12.sp)
                            Spacer(Modifier.weight(1f))
                            Text("取消", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.clickable { replyTo = null })
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(34.dp).background(Color(0xFFE8EEF7), RoundedCornerShape(17.dp)), contentAlignment = Alignment.Center) {
                            Text((SessionManager.user?.displayName?.firstOrNull()?.toString() ?: "我"), fontSize = 12.sp, color = Color(0xFF5B6B82), fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.width(8.dp))
                        OutlinedTextField(
                            value = input,
                            onValueChange = { input = it },
                            modifier = Modifier.weight(1f),
                            placeholder = { Text(if (replyTo != null) "回复 ${replyTo?.second}..." else "说点什么...") },
                            maxLines = 3,
                            shape = RoundedCornerShape(12.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = {
                                val text = input.trim()
                                if (text.isBlank()) return@Button
                                scope.launch {
                                    val body = mutableMapOf<String, Any>("vod_id" to vodId, "mid" to mid, "content" to text)
                                    replyTo?.first?.let { if (it > 0) body["reply_id"] = it }
                                    runCatching { ApiClient.api.addComment(body) }
                                        .onSuccess { msg = it.get("msg")?.asString ?: "已发布"; input = ""; replyTo = null; load(reset = true) }
                                        .onFailure { e -> msg = e.message ?: "发布失败" }
                                }
                            },
                            shape = RoundedCornerShape(10.dp)
                        ) { Text("发送") }
                    }
                    if (msg != null) Text(msg ?: "", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
                }
            }
        }
    ) { inner ->
        Column(Modifier.fillMaxSize().padding(inner)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("全部评论", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.width(6.dp))
                Text("${items.size}", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.weight(1f))
                listOf("最新", "最热").forEach { opt ->
                    val selected = sort == opt
                    Text(
                        opt,
                        fontSize = 13.sp,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier.clickable { sort = opt }.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.08f))

            if (loading) {
                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            } else {
                val parents = items.filter { it.parentId() == 0 }
                val repliesByParent = items.filter { it.parentId() > 0 }.groupBy { it.parentId() }
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(parents, key = { "p-${it.commentId()}-${it.timeValue()}" }) { o ->
                        CommentItem(
                            o = o,
                            isReply = false,
                            onReply = { replyTo = it },
                            onLike = { id -> scope.launch { runCatching { ApiClient.api.likeComment(mapOf("id" to id, "comment_id" to id)) }.onSuccess { load(reset = true) } } },
                            onDelete = { id -> scope.launch { runCatching { ApiClient.api.deleteComment(mapOf("id" to id, "comment_id" to id)) }.onSuccess { load(reset = true) } } }
                        )
                        val children = repliesByParent[o.commentId()].orEmpty().sortedBy { it.timeValue() }
                        if (children.isNotEmpty()) {
                            Column(Modifier.fillMaxWidth().padding(start = 62.dp, end = 16.dp, bottom = 8.dp).background(Color(0xFFF7F8FA), RoundedCornerShape(10.dp)).padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                children.forEach { child ->
                                    val rName = child.str("user_name").ifBlank { child.str("name").ifBlank { "用户" } }
                                    val rContent = child.str("content").ifBlank { child.str("comment_content") }
                                    val rTo = child.str("reply_name").ifBlank { child.str("to_name") }
                                    Text(
                                        text = if (rTo.isNotBlank()) "$rName 回复 $rTo：$rContent" else "$rName：$rContent",
                                        fontSize = 13.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        lineHeight = 18.sp,
                                        modifier = Modifier.clickable { replyTo = child.commentId() to rName }
                                    )
                                }
                            }
                        }
                        HorizontalDivider(modifier = Modifier.padding(start = 62.dp, end = 16.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))
                    }
                    if (hasMore) {
                        item {
                            Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
                                TextButton(onClick = { load(reset = false) }, enabled = !loadingMore) { Text(if (loadingMore) "加载中..." else "加载更多") }
                            }
                        }
                    }
                    if (parents.isEmpty()) {
                        item { Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { Text("暂无评论", color = MaterialTheme.colorScheme.onSurfaceVariant) } }
                    }
                }
            }
        }
    }
}

@Composable
private fun CommentItem(
    o: JsonObject,
    isReply: Boolean,
    onReply: (Pair<Int, String>) -> Unit,
    onLike: (Int) -> Unit,
    onDelete: (Int) -> Unit,
) {
    val commentId = o.commentId()
    val user = o.str("user_name").ifBlank { o.str("name").ifBlank { "用户" } }
    val content = o.str("content").ifBlank { o.str("comment_content") }
    val time = o.timeText()
    val likes = o.int("comment_up").takeIf { it > 0 } ?: o.int("up")
    val uid = o.int("user_id")
    val myId = SessionManager.user?.id ?: 0
    val myName = SessionManager.user?.displayName.orEmpty()
    val canDelete = (myId > 0 && uid > 0 && myId == uid) || (myId == 0 && myName.isNotBlank() && myName == user)
    val initial = user.trim().firstOrNull()?.toString() ?: "用"

    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            Box(Modifier.size(36.dp).background(Color(0xFFE8EEF7), RoundedCornerShape(18.dp)), contentAlignment = Alignment.Center) {
                Text(initial, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color(0xFF5B6B82))
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(user, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.weight(1f))
                    if (time.isNotBlank()) Text(time, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.height(6.dp))
                Text(content, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface, lineHeight = 20.sp)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(modifier = Modifier.clickable { onLike(commentId) }, verticalAlignment = Alignment.CenterVertically) {
                        AppIcon("thumb_up_alt_outlined", contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, size = 14.sp)
                        Spacer(Modifier.width(4.dp))
                        Text(if (likes > 0) "$likes" else "赞", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text("回复", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.clickable { onReply(commentId to user) })
                    if (canDelete) Text("删除", fontSize = 12.sp, color = MaterialTheme.colorScheme.error, modifier = Modifier.clickable { onDelete(commentId) })
                }
            }
        }
    }
}

private fun JsonObject.commentId(): Int = int("id").takeIf { it > 0 } ?: int("comment_id")
private fun JsonObject.parentId(): Int = int("reply_id").takeIf { it > 0 } ?: int("parent_id")
private fun JsonObject.str(key: String): String = get(key)?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
private fun JsonObject.int(key: String): Int = get(key)?.takeIf { !it.isJsonNull }?.let { runCatching { it.asInt }.getOrNull() ?: runCatching { it.asString.toInt() }.getOrNull() } ?: 0
private fun JsonObject.long(key: String): Long = get(key)?.takeIf { !it.isJsonNull }?.let { runCatching { it.asLong }.getOrNull() ?: runCatching { it.asString.toLong() }.getOrNull() } ?: 0L
private fun JsonObject.timeValue(): Long {
    val t = long("time").takeIf { it > 0 } ?: long("create_time").takeIf { it > 0 } ?: 0L
    if (t > 0) return t
    val s = str("time").ifBlank { str("create_time") }
    return runCatching {
        if (s.isBlank()) 0L else SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).parse(s)?.time ?: 0L
    }.getOrDefault(0L)
}
private fun JsonObject.timeText(): String {
    val s = str("time_text").ifBlank { str("create_time_text") }
    if (s.isNotBlank()) return s
    val raw = str("time").ifBlank { str("create_time") }
    if (raw.isNotBlank() && raw.contains("-")) return raw
    val t = long("time").takeIf { it > 0 } ?: long("create_time")
    if (t <= 0) return ""
    val ms = if (t < 10_000_000_000L) t * 1000 else t
    return runCatching { SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(ms)) }.getOrDefault("")
}
