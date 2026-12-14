package com.example.myandroidapp.ui.profile

import com.example.myandroidapp.ui.icon.AppIcon
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.myandroidapp.data.repository.UserRepository
import com.example.myandroidapp.data.session.SessionManager
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import kotlinx.coroutines.launch
import android.app.Activity
import androidx.compose.ui.platform.LocalContext
import com.example.myandroidapp.ads.AdManager
import com.example.myandroidapp.ads.AdIds
import com.yufeng.listener.AdError
import com.yufeng.listener.YFRewardAdListener

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskCenterScreen(onBack: () -> Unit) {
    val repo = remember { UserRepository() }
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var tasks by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
    var message by remember { mutableStateOf<String?>(null) }

    fun load() {
        scope.launch {
            loading = true; error = null
            runCatching { repo.fetchTasks() }
                .onSuccess { res ->
                    val data = if (res.has("data") && res.get("data").isJsonObject) res.getAsJsonObject("data") else res
                    val list = when {
                        data.has("tasks") && data.get("tasks").isJsonArray -> data.getAsJsonArray("tasks")
                        data.has("list") && data.get("list").isJsonArray -> data.getAsJsonArray("list")
                        else -> JsonArray()
                    }
                    tasks = list.mapNotNull { if (it.isJsonObject) it.asJsonObject else null }
                    loading = false
                }
                .onFailure { error = it.message; loading = false }
        }
    }

    LaunchedEffect(Unit) {
        if (!SessionManager.isLoggedIn) { loading = false; error = "请先登录后查看任务"; return@LaunchedEffect }
        load()
    }

    val context = LocalContext.current
    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,topBar = { TopAppBar(title = { Text("任务中心") }, navigationIcon = { IconButton(onClick = onBack) { AppIcon("arrow_back_rounded", contentDescription = "返回") } }) }) { inner ->
        Column(Modifier.fillMaxSize().padding(inner).padding(16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = {
                    scope.launch {
                        runCatching { repo.signIn() }
                            .onSuccess { message = it.get("msg")?.asString ?: "签到成功"; load() }
                            .onFailure { message = it.message ?: "签到失败" }
                    }
                }) { Text("签到") }
                OutlinedButton(onClick = { load() }) { Text("刷新") }
                OutlinedButton(onClick = {
                    val activity = context as? Activity ?: return@OutlinedButton
                    if (!AdManager.isReady(AdIds.REWARD_TASK)) {
                        message = "激励广告未配置"
                        return@OutlinedButton
                    }
                    AdManager.loadReward(activity, AdIds.REWARD_TASK, object : YFRewardAdListener {
                        override fun onLoaded() {}
                        override fun onExposure() {}
                        override fun onError(p0: AdError?) { message = "广告加载失败：${p0?.code}" }
                        override fun onClose() {}
                        override fun onClick() {}
                        override fun onReward(p0: MutableMap<String, Any>?) { message = "奖励已发放（请以服务端为准）" }
                        override fun onVideoComplete() {}
                    })
                }) { Text("看广告") }
            }
            if (message != null) { Spacer(Modifier.height(8.dp)); Text(message ?: "", color = MaterialTheme.colorScheme.primary) }
            Spacer(Modifier.height(12.dp))
            when {
                loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                error != null -> Text(error ?: "", color = MaterialTheme.colorScheme.error)
                tasks.isEmpty() -> Text("暂无任务")
                else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(tasks.size) { i ->
                        val t = tasks[i]
                        val name = t.get("name")?.asString ?: t.get("task_name")?.asString ?: "任务"
                        val desc = t.get("desc")?.asString ?: t.get("description")?.asString ?: ""
                        val id = t.get("id")?.asInt ?: t.get("task_id")?.asInt ?: 0
                        Surface(tonalElevation = 1.dp, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(name, fontWeight = FontWeight.SemiBold)
                                    if (desc.isNotBlank()) Text(desc, style = MaterialTheme.typography.bodySmall)
                                }
                                TextButton(onClick = {
                                    scope.launch {
                                        runCatching { repo.claimTask(id) }
                                            .onSuccess { message = it.get("msg")?.asString ?: "已领取"; load() }
                                            .onFailure { message = it.message ?: "领取失败" }
                                    }
                                }) { Text("领取") }
                            }
                        }
                    }
                }
            }
        }
    }
}
