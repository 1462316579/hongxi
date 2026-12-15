package com.example.myandroidapp.ui.profile

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myandroidapp.ads.AdIds
import com.example.myandroidapp.ads.AdManager
import com.example.myandroidapp.data.repository.UserRepository
import com.example.myandroidapp.data.session.SessionManager
import com.example.myandroidapp.ui.icon.AppIcon
import com.google.gson.JsonObject
import com.yufeng.listener.AdError
import com.yufeng.listener.YFRewardAdListener
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskCenterScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val repo = remember { UserRepository() }
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(true) }
    var signing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var msg by remember { mutableStateOf<String?>(null) }
    var points by remember { mutableIntStateOf(0) }
    var todayEarned by remember { mutableIntStateOf(0) }
    var sign by remember { mutableStateOf<JsonObject?>(null) }
    var tasks by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
    var milestones by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
    val claiming = remember { mutableStateMapOf<Int, Boolean>() }

    fun asInt(o: JsonObject?, k: String, def: Int = 0) = runCatching { o?.get(k)?.takeIf { !it.isJsonNull }?.asInt ?: def }.getOrDefault(def)
    fun asStr(o: JsonObject?, k: String, def: String = "") = runCatching { o?.get(k)?.takeIf { !it.isJsonNull }?.asString ?: def }.getOrDefault(def)
    fun asBool(o: JsonObject?, k: String) = runCatching { val e=o?.get(k)?:return@runCatching false; if(e.isJsonPrimitive && e.asJsonPrimitive.isBoolean) e.asBoolean else e.asInt!=0 }.getOrDefault(false)

    fun load() {
        if (!SessionManager.isLoggedIn) { loading = false; error = "请先登录后查看任务"; return }
        loading = true; error = null
        scope.launch {
            runCatching { repo.fetchTasks() }
                .onSuccess { res ->
                    val root = res
                    val data = if (res.has("data") && res.get("data").isJsonObject) res.getAsJsonObject("data") else res
                    points = asInt(data, "points", asInt(root, "points", asInt(data, "user_points", asInt(root, "score", 0))))
                    todayEarned = asInt(data, "today_earned", asInt(root, "today_earned", asInt(data, "today_points", 0)))
                    sign = when {
                        data.has("sign") && data.get("sign").isJsonObject -> data.getAsJsonObject("sign")
                        data.has("sign_info") && data.get("sign_info").isJsonObject -> data.getAsJsonObject("sign_info")
                        else -> JsonObject()
                    }
                    val taskArr = when {
                        data.get("tasks")?.isJsonArray == true -> data.getAsJsonArray("tasks")
                        root.get("tasks")?.isJsonArray == true -> root.getAsJsonArray("tasks")
                        data.get("list")?.isJsonArray == true -> data.getAsJsonArray("list")
                        data.get("task_list")?.isJsonArray == true -> data.getAsJsonArray("task_list")
                        else -> com.google.gson.JsonArray()
                    }
                    tasks = taskArr.mapNotNull { it.takeIf { e -> e.isJsonObject }?.asJsonObject }
                    val milestoneArr = when {
                        data.get("milestones")?.isJsonArray == true -> data.getAsJsonArray("milestones")
                        root.get("milestones")?.isJsonArray == true -> root.getAsJsonArray("milestones")
                        sign?.get("milestones")?.isJsonArray == true -> sign!!.getAsJsonArray("milestones")
                        data.get("sign_milestones")?.isJsonArray == true -> data.getAsJsonArray("sign_milestones")
                        else -> com.google.gson.JsonArray()
                    }
                    milestones = milestoneArr.mapNotNull { it.takeIf { e -> e.isJsonObject }?.asJsonObject }
                    loading = false
                }.onFailure { error = it.message; loading = false }
        }
    }
    LaunchedEffect(Unit) { load() }

    val signed = asBool(sign, "signed") || asBool(sign, "is_signed") || asBool(sign, "signed_today") || asBool(sign, "is_sign")
    val continuous = asInt(sign, "continuous")
    val totalDays = asInt(sign, "days")
    val monthDays = asInt(sign, "month")
    val signReward = asInt(sign, "reward", asInt(sign, "points", 0))

    Scaffold(containerColor = Color.Transparent, topBar = {
        TopAppBar(
            title = { Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { Text("任务中心", fontWeight = FontWeight.Bold) } },
            navigationIcon = { IconButton(onClick = onBack) { AppIcon("arrow_back_rounded", contentDescription = "返回") } },
            actions = { IconButton(onClick = { load() }) { AppIcon("refresh_rounded", contentDescription = "刷新") } },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
        )
    }) { inner ->
        when {
            loading -> Box(Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            error != null -> Box(Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.Center) { Column(horizontalAlignment = Alignment.CenterHorizontally) { Text(error ?: "加载失败", color = MaterialTheme.colorScheme.error); Spacer(Modifier.height(8.dp)); Button(onClick = { load() }) { Text("重试") } } }
            else -> LazyColumn(Modifier.fillMaxSize().padding(inner), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                item {
                    // 我的积分
                    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f), tonalElevation = 1.dp) {
                        Row(Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(54.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Color(0xFF00B0F0), Color(0xFF4F8CFF)))), contentAlignment = Alignment.Center) {
                                AppIcon("stars_rounded", contentDescription = null, tint = Color(0xFF00131A), size = 29.sp)
                            }
                            Spacer(Modifier.width(16.dp))
                            Column {
                                Text("我的积分", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.height(2.dp))
                                Text("$points", fontSize = 32.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                }
                item {
                    // 每日签到
                    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f), tonalElevation = 1.dp) {
                        Column(Modifier.fillMaxWidth().padding(18.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                AppIcon("calendar_month", contentDescription = null, tint = Color(0xFF2F7DF6), size = 22.sp)
                                Spacer(Modifier.width(9.dp))
                                Text("每日签到", fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                Text("本月 $monthDays 天", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Spacer(Modifier.height(8.dp))
                            Text("连续 $continuous 天 · 累计 $totalDays 天", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(14.dp))
                            Button(onClick = {
                                if (signed || signing) return@Button
                                signing = true
                                scope.launch {
                                    runCatching { repo.signIn() }
                                        .onSuccess { res -> val d = if (res.has("data") && res.get("data").isJsonObject) res.getAsJsonObject("data") else res; val reward = asInt(d, "reward", asInt(d, "points")); msg = "签到成功，获得 $reward 积分"; load() }
                                        .onFailure { msg = "签到失败：${it.message}" }
                                    signing = false
                                }
                            }, enabled = !signed && !signing, modifier = Modifier.fillMaxWidth().height(44.dp), shape = RoundedCornerShape(12.dp)) {
                                Text(if (signed) "今日已签到" else "签到 +$signReward 积分")
                            }

                            if (milestones.isNotEmpty()) {
                                Spacer(Modifier.height(20.dp))
                                Text("连续签到里程碑", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.height(12.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    items(milestones) { item ->
                                        val status = asInt(item, "status")
                                        val days = asInt(item, "days")
                                        val mPoints = asInt(item, "points")
                                        val mId = asInt(item, "milestone_id", asInt(item, "id"))
                                        val color = when (status) { 2 -> Color(0xFF2FA36B); 1 -> Color(0xFFF2A93B); else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f) }
                                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(62.dp).clickable(enabled = status == 1 && claiming[-mId] != true) {
                                            if (status != 1) return@clickable
                                            claiming[-mId] = true
                                            scope.launch {
                                                runCatching { repo.claimMilestone(mId) }
                                                    .onSuccess { r -> msg = "领取成功，获得 ${asInt(r, "points")} 积分"; load() }
                                                    .onFailure { msg = "领取失败：${it.message}" }
                                                claiming.remove(-mId)
                                            }
                                        }) {
                                            Box(Modifier.size(42.dp).clip(CircleShape).background(color.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
                                                if (status == 2) AppIcon("check_rounded", contentDescription = null, tint = color, size = 20.sp)
                                                else Text("$days", color = color, fontWeight = FontWeight.Bold)
                                            }
                                            Spacer(Modifier.height(5.dp))
                                            Text("$days 天", fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(if (status == 1) "领取 +$mPoints" else "+$mPoints", fontSize = 10.sp, color = color)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    // 观看激励视频领积分（对齐参考入口）
                    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f), tonalElevation = 1.dp) {
                        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("观看激励视频领积分", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(6.dp))
                                Text("观看激励视频后领取积分奖励", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            FilledTonalButton(onClick = {
                                val activity = context as? Activity ?: return@FilledTonalButton
                                if (!AdManager.isReady(AdIds.REWARD_TASK)) { msg = "激励视频暂未就绪"; return@FilledTonalButton }
                                runCatching {
                                    AdManager.loadReward(activity, AdIds.REWARD_TASK, object : YFRewardAdListener {
                                        override fun onLoaded() {}
                                        override fun onExposure() {}
                                        override fun onError(p0: AdError?) { msg = "广告加载失败：${p0?.code ?: ""}" }
                                        override fun onClose() {}
                                        override fun onClick() {}
                                        override fun onReward(p0: MutableMap<String, Any>?) {
                                            scope.launch {
                                                val transId = "watch_${SessionManager.user?.id ?: 0}_${System.currentTimeMillis()}"
                                                runCatching { repo.reportAdWatchReward(transId) }
                                                    .onSuccess { r -> msg = asStr(r, "msg", "奖励已提交"); load() }
                                                    .onFailure { msg = "奖励领取失败：${it.message}" }
                                            }
                                        }
                                        override fun onVideoComplete() {}
                                    })
                                }.onFailure { msg = "拉起广告失败：${it.message}" }
                            }) { Text("去观看") }
                        }
                    }
                }

                item {
                    Spacer(Modifier.height(4.dp))
                    Text("任务列表", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text("今日已额外获得 $todayEarned 积分", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                if (tasks.isEmpty()) {
                    item { Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f), modifier = Modifier.fillMaxWidth()) { Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { Text("暂无任务", color = MaterialTheme.colorScheme.onSurfaceVariant) } } }
                } else {
                    items(tasks) { task ->
                        val id = asInt(task, "id", asInt(task, "task_id"))
                        val status = asInt(task, "status")
                        val target = asInt(task, "target")
                        val progress = asInt(task, "progress")
                        val title = asStr(task, "title", asStr(task, "name", "积分任务"))
                        val desc = asStr(task, "description", asStr(task, "desc"))
                        val prob = asStr(task, "probability")
                        val tPoints = asInt(task, "points")
                        val isClaiming = claiming[id] == true
                        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f), tonalElevation = 1.dp) {
                            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(title, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                    if (prob.isNotBlank()) { Text("几率 $prob", fontSize = 10.sp, color = Color(0xFF7A5CFF), modifier = Modifier.padding(end = 8.dp)) }
                                    Text("+$tPoints 积分", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFFF2A93B))
                                }
                                if (desc.isNotBlank()) { Spacer(Modifier.height(6.dp)); Text(desc, fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 17.sp) }
                                if (target > 0) {
                                    Spacer(Modifier.height(12.dp))
                                    LinearProgressIndicator(progress = { (progress.toFloat() / target.toFloat()).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)))
                                    Spacer(Modifier.height(6.dp))
                                    Text("$progress / $target", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Spacer(Modifier.height(10.dp))
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    when {
                                        status == 2 -> Text("已完成", color = Color(0xFF2FA36B), fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                        status == 1 -> Button(onClick = {
                                            claiming[id] = true
                                            scope.launch {
                                                runCatching { repo.claimTask(id) }
                                                    .onSuccess { r -> val d = if (r.has("data") && r.get("data").isJsonObject) r.getAsJsonObject("data") else r; msg = "领取成功，获得 ${asInt(d, "points", asInt(d, "reward"))} 积分"; load() }
                                                    .onFailure { msg = "领取失败：${it.message}" }
                                                claiming.remove(id)
                                            }
                                        }, enabled = !isClaiming, shape = RoundedCornerShape(10.dp), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)) { Text(if (isClaiming) "领取中" else "领取") }
                                        else -> Text("进行中", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    msg?.let { m -> AlertDialog(onDismissRequest = { msg = null }, confirmButton = { TextButton(onClick = { msg = null }) { Text("知道了") } }, text = { Text(m) }) }
}
