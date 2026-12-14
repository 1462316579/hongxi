package com.example.myandroidapp.ui.profile

import com.example.myandroidapp.ui.icon.AppIcon
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.myandroidapp.data.api.ApiClient
import com.example.myandroidapp.data.history.HistoryStore
import com.example.myandroidapp.data.history.LocalHistoryItem
import com.example.myandroidapp.data.model.VideoItem
import com.example.myandroidapp.data.session.SessionManager
import com.example.myandroidapp.ads.AdManager
import com.example.myandroidapp.ads.AdIds
import com.yufeng.listener.AdError
import com.yufeng.listener.YFRewardAdListener

@Composable
fun ProfileScreen(
    onLogin: () -> Unit,
    onHistory: () -> Unit,
    onFavorites: () -> Unit,
    onMessages: () -> Unit,
    onTasks: () -> Unit,
    onMember: () -> Unit,
    onSettings: () -> Unit,
    onDownloads: () -> Unit,
    onScanTv: () -> Unit,
    onEditProfile: () -> Unit = {},
    onLikes: () -> Unit = {},
    onNotices: () -> Unit = {},
    onChangePassword: () -> Unit = {},
    onResetPassword: () -> Unit = {},
    onDevices: () -> Unit = {},
    onTheme: () -> Unit = {},
    onAbout: () -> Unit = {},
    onToggleTheme: () -> Unit = onTheme,
    onOpenHistoryItem: (LocalHistoryItem) -> Unit = { _ -> onHistory() },
    onOpenVideo: (Int) -> Unit = {},
) {
    val context = LocalContext.current
    val user = SessionManager.user
    val loggedIn = SessionManager.isLoggedIn
    val history = remember { mutableStateListOf<LocalHistoryItem>() }
    val continueItems = remember { mutableStateListOf<VideoItem>() }
    val customMenus = remember { mutableStateListOf<Triple<String, String, String>>() } // name, url, icon
    var showSponsorInfo by remember { mutableStateOf(false) }
    var sponsorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        runCatching { ApiClient.api.getCustomMenus() }.onSuccess { el ->
            val arr = when {
                el.isJsonArray -> el.asJsonArray
                el.isJsonObject && el.asJsonObject.has("data") && el.asJsonObject.get("data").isJsonArray -> el.asJsonObject.getAsJsonArray("data")
                el.isJsonObject && el.asJsonObject.has("list") && el.asJsonObject.get("list").isJsonArray -> el.asJsonObject.getAsJsonArray("list")
                else -> com.google.gson.JsonArray()
            }
            customMenus.clear()
            arr.forEach { item ->
                runCatching {
                    val o = item.asJsonObject
                    val name = o.get("name")?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
                    val url = o.get("url")?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
                    val icon = o.get("icon")?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
                    if (name.isNotBlank() && url.isNotBlank()) customMenus.add(Triple(name, url, icon))
                }
            }
        }
    }

    LaunchedEffect(loggedIn, user?.id) {
        history.clear(); history.addAll(HistoryStore.getAll(context))
        continueItems.clear()
        if (loggedIn) {
            // 云端历史合并（最佳努力）
            runCatching {
                val merged = HistoryStore.getAll(context).toMutableList()
                for (mid in listOf(1, 2, 12, 13)) {
                    val res = ApiClient.api.getHistory(page = 1, limit = 30, mid = mid)
                    val arr = when {
                        res.has("list") && res.get("list").isJsonArray -> res.getAsJsonArray("list")
                        res.has("data") && res.get("data").isJsonObject && res.getAsJsonObject("data").has("list") -> res.getAsJsonObject("data").getAsJsonArray("list")
                        res.has("data") && res.get("data").isJsonArray -> res.getAsJsonArray("data")
                        else -> com.google.gson.JsonArray()
                    }
                    arr.forEach { el ->
                        runCatching {
                            val o = el.asJsonObject
                            val vodId = o.get("vod_id")?.takeIf { !it.isJsonNull }?.asInt ?: 0
                            if (vodId <= 0) return@forEach
                            val name = o.get("name")?.takeIf { !it.isJsonNull }?.asString ?: o.get("vod_name")?.takeIf { !it.isJsonNull }?.asString ?: ""
                            val pic = o.get("pic")?.takeIf { !it.isJsonNull }?.asString ?: o.get("vod_pic")?.takeIf { !it.isJsonNull }?.asString ?: ""
                            val ep = o.get("episode_index")?.takeIf { !it.isJsonNull }?.asInt ?: 0
                            val ts = o.get("time")?.takeIf { !it.isJsonNull }?.asLong ?: 0L
                            val item = LocalHistoryItem(vodId = vodId, name = name, pic = pic, mid = mid, episodeIndex = ep, time = if (ts > 0) ts * 1000 else System.currentTimeMillis())
                            val idx = merged.indexOfFirst { it.vodId == vodId && it.mid == mid }
                            if (idx >= 0) merged[idx] = item else merged.add(item)
                        }
                    }
                }
                merged.sortByDescending { it.time }
                // 写回 store（简单覆盖）
                context.getSharedPreferences("history_store", android.content.Context.MODE_PRIVATE)
                    .edit().putString("items", com.google.gson.Gson().toJson(merged.take(100))).apply()
                merged.take(100)
            }.onSuccess { merged ->
                history.clear(); history.addAll(merged)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
    ) {
        // 顶部操作栏（对齐 Flutter：消息/扫码/主题）
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onMessages) { AppIcon("notifications_rounded", contentDescription = "消息中心", tint = Color(0xFF666666)) }
            IconButton(onClick = onScanTv) { AppIcon("photo_camera_outlined", contentDescription = "扫一扫", tint = Color(0xFF666666)) }
            IconButton(onClick = onToggleTheme) { AppIcon("brightness_6_rounded", contentDescription = "切换主题", tint = Color(0xFF666666)) }
        }

        // 用户信息块
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).clickable { if (loggedIn) onEditProfile() else onLogin() },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(56.dp).clip(CircleShape).background(Color(0xFF4A4A4A)),
                contentAlignment = Alignment.Center
            ) {
                val avatar = user?.avatar?.trim().orEmpty()
                if (avatar.isNotBlank()) {
                    AsyncImage(model = ApiClient.resolveUrl(avatar), contentDescription = "头像", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                } else {
                    AppIcon("person_outline_rounded", contentDescription = null, tint = Color.White.copy(alpha = 0.9f), size = 28.sp)
                }
            }
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (loggedIn) user?.displayName.orEmpty().ifBlank { "用户" } else "登录",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(Modifier.height(4.dp))
                val sub = if (loggedIn) {
                    val group = user?.groupName?.ifBlank { "普通用户" } ?: "普通用户"
                    "$group · ID ${user?.id ?: 0}"
                } else "登录后可同步历史、收藏、消息等"
                Text(
                    text = sub,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = { if (loggedIn) onEditProfile() else onLogin() }) {
                AppIcon("chevron_right_rounded", contentDescription = "进入", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        // 账户资产卡
        Card(
            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 10.dp),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("积分 ${user?.points ?: 0}", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(4.dp))
                    Row(modifier = Modifier.clickable(onClick = onMember), verticalAlignment = Alignment.CenterVertically) {
                        val vipText = if (!loggedIn) "未登录"
                        else if (user?.isVip == true) {
                            val t = (user.vipEndTime * 1000L)
                            val d = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date(t))
                            "VIP 至 $d"
                        } else "未开通 VIP"
                        Text(vipText, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        AppIcon("chevron_right_rounded", contentDescription = null, size = 16.sp, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Surface(
                    onClick = onMember,
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xFFDCEBFF)
                ) {
                    Row(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        AppIcon("workspace_premium_outlined", contentDescription = null, size = 18.sp, tint = Color(0xFF2F7DF6))
                        Spacer(Modifier.width(4.dp))
                        Text("会员中心", fontSize = 14.sp, color = Color(0xFF2F7DF6), fontWeight = FontWeight.Medium)
                    }
                }
            }
        }

        // 快捷功能（5个）
        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            val actions = listOf(
                Triple("favorite_rounded", "喜欢") { if (loggedIn) onLikes() else onLogin() },
                Triple("favorite_border", "收藏") { if (loggedIn) onFavorites() else onLogin() },
                Triple("card_giftcard_rounded", "任务中心") { if (loggedIn) onTasks() else onLogin() },
                Triple("download_rounded", "我的下载") { onDownloads() },
                Triple("settings_rounded", "设置中心") { onSettings() },
            )
            actions.forEach { (icon, label, action) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f).clickable { action() }) {
                    AppIcon(icon, contentDescription = label, size = 30.sp, tint = Color(0xFF2F7DF6))
                    Spacer(Modifier.height(6.dp))
                    Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }

        // 自定义菜单（后端配置）
        if (customMenus.isNotEmpty()) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)) {
                customMenus.chunked(4).forEach { row ->
                    Row(modifier = Modifier.fillMaxWidth()) {
                        row.forEach { (name, url, icon) ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.weight(1f).clickable {
                                    runCatching {
                                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                        context.startActivity(intent)
                                    }
                                }.padding(vertical = 8.dp)
                            ) {
                                if (icon.startsWith("http")) {
                                    AsyncImage(model = icon, contentDescription = name, modifier = Modifier.size(28.dp).clip(RoundedCornerShape(6.dp)), contentScale = ContentScale.Crop)
                                } else {
                                    AppIcon("info_outline_rounded", contentDescription = name, size = 28.sp, tint = MaterialTheme.colorScheme.primary)
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(name, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }

        // 赞助卡片（对齐 Flutter）
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 2.dp)
                .height(56.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Brush.horizontalGradient(listOf(Color(0xFFFA8BFF), Color(0xFF2BD2FF), Color(0xFF2BFF88))))
                .padding(horizontal = 18.dp),
        ) {
            Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                Text("支持我们，帮助平台持续运营", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                Surface(color = Color.Black, shape = RoundedCornerShape(20.dp), modifier = Modifier.clickable {
                    val activity = context as? android.app.Activity
                    if (activity == null) { showSponsorInfo = true; return@clickable }
                    if (!AdManager.isReady(AdIds.REWARD_TASK)) { showSponsorInfo = true; return@clickable }
                    runCatching {
                        AdManager.loadReward(activity, AdIds.REWARD_TASK, object : YFRewardAdListener {
                            override fun onLoaded() {}
                            override fun onExposure() {}
                            override fun onError(p0: AdError?) { sponsorMsg = "广告加载失败：${p0?.code ?: ""}" }
                            override fun onClose() {}
                            override fun onClick() {}
                            override fun onReward(p0: MutableMap<String, Any>?) { sponsorMsg = "感谢赞助支持！" }
                            override fun onVideoComplete() {}
                        })
                    }.onFailure { showSponsorInfo = true }
                }) {
                    Text("赞助", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp))
                }
            }
        }

        // 观看历史（对齐 Flutter）
        Row(modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 18.dp, bottom = 0.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("观看历史", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f).clickable(onClick = onHistory))
            IconButton(onClick = onHistory) { AppIcon("chevron_right_rounded", contentDescription = "更多", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        if (history.isEmpty()) {
            Box(Modifier.fillMaxWidth().height(108.dp), contentAlignment = Alignment.Center) {
                Text("暂无历史记录", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), modifier = Modifier.height(118.dp)) {
                items(history.take(20), key = { "${it.mid}-${it.vodId}-${it.episodeIndex}" }) { item ->
                    ProfileHistoryCard(item = item, onClick = { onOpenHistoryItem(item) })
                }
            }
        }

        // 登录后继续观看（保留原有实用功能）
        if (continueItems.isNotEmpty()) {
            SectionHeader(title = "继续观看")
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(continueItems, key = { it.vodId }) { item -> ContinueCard(item) { onOpenVideo(item.vodId) } }
            }
            Spacer(Modifier.height(12.dp))
        }

        // 更多服务（保留 Android 现有功能入口）
        SectionHeader(title = "更多服务")
        ServiceGrid(
            listOf(
                ServiceItem("smartphone_rounded", "设备管理") { if (loggedIn) onDevices() else onLogin() },
                ServiceItem("notifications_none_rounded", "系统公告") { onNotices() },
                ServiceItem("info_outline_rounded", "关于我们") { onAbout() },
                ServiceItem("brightness_4_rounded", "主题设置") { onTheme() },
            )
        )

        if (loggedIn) {
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = { SessionManager.logout(context) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                shape = RoundedCornerShape(12.dp)
            ) { Text("退出登录") }
        }

        Spacer(Modifier.height(32.dp))
    }

    if (showSponsorInfo) {
        AlertDialog(
            onDismissRequest = { showSponsorInfo = false },
            title = { Text("赞助") },
            text = { Text("当前暂未配置激励广告，感谢您的支持。") },
            confirmButton = { TextButton(onClick = { showSponsorInfo = false }) { Text("知道了") } }
        )
    }
    if (sponsorMsg != null) {
        AlertDialog(
            onDismissRequest = { sponsorMsg = null },
            title = { Text("赞助") },
            text = { Text(sponsorMsg ?: "") },
            confirmButton = { TextButton(onClick = { sponsorMsg = null }) { Text("知道了") } }
        )
    }
}

@Composable
private fun ProfileHistoryCard(item: LocalHistoryItem, onClick: () -> Unit) {
    val typeLabel = when (item.mid) { 13 -> "短剧"; 2 -> "小说"; 12 -> "漫画"; else -> "剧集" }
    val progress = if (item.mid == 2 || item.mid == 12) "已读第${item.episodeIndex + 1}章" else "第${item.episodeIndex + 1}集"
    Column(modifier = Modifier.width(108.dp).padding(end = 8.dp).clickable(onClick = onClick)) {
        Box(modifier = Modifier.fillMaxWidth().height(72.dp).clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
            val cover = ApiClient.resolveUrl(item.pic)
            if (cover.isNotBlank()) {
                AsyncImage(model = cover, contentDescription = item.name, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
            Box(
                modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).background(Color.Black.copy(alpha = 0.58f), RoundedCornerShape(6.dp)).padding(horizontal = 5.dp, vertical = 2.dp)
            ) { Text(typeLabel, fontSize = 9.sp, color = Color.White, fontWeight = FontWeight.SemiBold) }
            Box(
                modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f)))).padding(start = 4.dp, end = 4.dp, bottom = 3.dp, top = 10.dp)
            ) { Text(progress, fontSize = 9.sp, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
        Spacer(Modifier.height(2.dp))
        Text(item.name.ifBlank { "未命名" }, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("第${item.episodeIndex + 1}${if (item.mid == 2 || item.mid == 12) "章" else "集"}", fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(title, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 10.dp), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
}

@Composable
private fun ContinueCard(item: VideoItem, onClick: () -> Unit = {}) {
    Card(modifier = Modifier.width(140.dp).clickable(onClick = onClick), shape = RoundedCornerShape(10.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column {
            AsyncImage(model = ApiClient.resolveUrl(item.vodPic), contentDescription = item.vodName, modifier = Modifier.fillMaxWidth().height(84.dp), contentScale = ContentScale.Crop)
            Text(item.vodName, modifier = Modifier.padding(8.dp), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
        }
    }
}

private data class ServiceItem(val icon: String, val label: String, val onClick: () -> Unit)

@Composable
private fun ServiceGrid(items: List<ServiceItem>) {
    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
        items.chunked(4).forEach { row ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                row.forEach { item ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(72.dp).clickable { item.onClick() }.padding(vertical = 8.dp)) {
                        Box(modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)), contentAlignment = Alignment.Center) {
                            AppIcon(item.icon, contentDescription = item.label, size = 22.sp, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(item.label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    }
                }
                repeat(4 - row.size) { Spacer(Modifier.width(72.dp)) }
            }
        }
    }
}
