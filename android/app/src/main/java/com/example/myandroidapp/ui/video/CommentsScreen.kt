package com.example.myandroidapp.ui.video

import com.example.myandroidapp.ui.icon.AppIcon
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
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
                    items = merged.sortedByDescending { it.timeValue() }
                    page = targetPage
                    hasMore = newItems.size >= 20
                    loading = false
                    loadingMore = false
                }.onFailure { e -> msg = e.message; loading = false; loadingMore = false }
        }
    }

    LaunchedEffect(vodId, mid) { load(reset = true) }

    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,topBar = { TopAppBar(title = { Text("评论") }, navigationIcon = { IconButton(onClick = onBack) { AppIcon("arrow_back_rounded", contentDescription = "返回") } }) }) { inner ->
        Column(Modifier.fillMaxSize().padding(inner).padding(16.dp)) {
            if (replyTo != null) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("回复 @${replyTo?.second}", style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = { replyTo = null }) { Text("取消回复") }
                }
            }
            Row {
                OutlinedTextField(input, { input = it }, modifier = Modifier.weight(1f), placeholder = { Text(if (replyTo != null) "回复评论..." else "写评论...") })
                Spacer(Modifier.width(8.dp))
                Button(onClick = {
                    val text = input.trim()
                    if (text.isBlank()) return@Button
                    scope.launch {
                        val body = mutableMapOf<String, Any>("vod_id" to vodId, "mid" to mid, "content" to text)
                        replyTo?.first?.let { if (it > 0) body["reply_id"] = it }
                        runCatching { ApiClient.api.addComment(body) }
                            .onSuccess { msg = it.get("msg")?.asString ?: "已发布"; input = ""; replyTo = null; load(reset = true) }
                            .onFailure { e -> msg = e.message ?: "发布失败" }
                    }
                }) { Text("发布") }
            }
            if (msg != null) { Spacer(Modifier.height(8.dp)); Text(msg ?: "") }
            Spacer(Modifier.height(8.dp))

            if (loading) {
                CircularProgressIndicator()
            } else {
                val parents = items.filter { it.parentId() == 0 }
                val repliesByParent = items.filter { it.parentId() > 0 }.groupBy { it.parentId() }
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(parents.size) { i ->
                        val o = parents[i]
                        CommentCard(o = o, isReply = false, onReply = { replyTo = it }, onLike = { id ->
                            scope.launch { runCatching { ApiClient.api.likeComment(mapOf("id" to id, "comment_id" to id)) }.onSuccess { msg = it.get("msg")?.asString ?: "已点赞" }.onFailure { e -> msg = e.message ?: "操作失败" } }
                        }, onDelete = { id ->
                            scope.launch { runCatching { ApiClient.api.deleteComment(mapOf("id" to id, "comment_id" to id)) }.onSuccess { msg = it.get("msg")?.asString ?: "已删除"; load(reset = true) }.onFailure { e -> msg = e.message ?: "删除失败（可能无权限）" } }
                        })
                        val children = repliesByParent[o.commentId()].orEmpty().sortedBy { it.timeValue() }
                        children.forEach { child ->
                            Spacer(Modifier.height(6.dp))
                            Row(Modifier.fillMaxWidth()) {
                                Spacer(Modifier.width(20.dp))
                                Box(Modifier.weight(1f)) {
                                    CommentCard(o = child, isReply = true, onReply = { replyTo = it }, onLike = { id ->
                                        scope.launch { runCatching { ApiClient.api.likeComment(mapOf("id" to id, "comment_id" to id)) }.onSuccess { msg = it.get("msg")?.asString ?: "已点赞" }.onFailure { e -> msg = e.message ?: "操作失败" } }
                                    }, onDelete = { id ->
                                        scope.launch { runCatching { ApiClient.api.deleteComment(mapOf("id" to id, "comment_id" to id)) }.onSuccess { msg = it.get("msg")?.asString ?: "已删除"; load(reset = true) }.onFailure { e -> msg = e.message ?: "删除失败（可能无权限）" } }
                                    })
                                }
                            }
                        }
                    }
                    if (hasMore) {
                        items(1) {
                            Button(onClick = { load(reset = false) }, enabled = !loadingMore, modifier = Modifier.fillMaxWidth()) {
                                Text(if (loadingMore) "加载中..." else "加载更多")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CommentCard(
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
    val uid = o.int("user_id")
    val myId = SessionManager.user?.id ?: 0
    val myName = SessionManager.user?.displayName.orEmpty()
    val canDelete = (myId > 0 && uid > 0 && myId == uid) || (myId == 0 && myName.isNotBlank() && myName == user)

    Surface(tonalElevation = if (isReply) 0.dp else 1.dp, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(user, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                if (time.isNotBlank()) Text(time, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(4.dp))
            Text(content)
            Spacer(Modifier.height(6.dp))
            Row {
                TextButton(onClick = { onReply(commentId to user) }) { Text("回复") }
                TextButton(onClick = { onLike(commentId) }) { Text("点赞") }
                if (canDelete) TextButton(onClick = { onDelete(commentId) }) { Text("删除") }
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
    val t = long("time").takeIf { it > 0 } ?: long("create_time") ?: 0L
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
