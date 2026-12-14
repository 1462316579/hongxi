package com.example.myandroidapp.ui.profile

import com.example.myandroidapp.ui.icon.AppIcon
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import androidx.compose.ui.layout.ContentScale
import com.example.myandroidapp.data.api.ApiClient
import com.example.myandroidapp.data.history.HistoryStore
import com.example.myandroidapp.data.history.LocalHistoryItem
import com.example.myandroidapp.data.repository.UserRepository
import com.example.myandroidapp.data.session.SessionManager

private data class MenuEntry(val title: String, val icon: String, val onClick: () -> Unit)

@Composable
fun ProfileScreen(
    onLogin: () -> Unit,
    onHistory: () -> Unit,
    onFavorites: () -> Unit,
    onMessages: () -> Unit,
    onTasks: () -> Unit,
    onMember: () -> Unit,
    onSettings: () -> Unit,
    onDownloads: () -> Unit = {},
    onScanTv: () -> Unit = {},
    onEditProfile: () -> Unit = {},
    onLikes: () -> Unit = {},
    onNotices: () -> Unit = {},
    onChangePassword: () -> Unit = {},
    onResetPassword: () -> Unit = {},
    onDevices: () -> Unit = {},
    onTheme: () -> Unit = {},
    onAbout: () -> Unit = {},
) {
    val context = LocalContext.current
    val user = SessionManager.user
    val loggedIn = SessionManager.isLoggedIn
    val repo = remember { UserRepository() }
    var customMenus by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var history by remember { mutableStateOf<List<LocalHistoryItem>>(emptyList()) }

    LaunchedEffect(Unit) {
        runCatching { repo.fetchCustomMenus() }.onSuccess { customMenus = it }
    }
    LaunchedEffect(loggedIn) {
        runCatching { HistoryStore.getAll(context) }.onSuccess { history = it.take(10) }
    }

    val quickActions = listOf(
        MenuEntry("收藏", "favorite_rounded", onFavorites),
        MenuEntry("任务", "task_alt_rounded", onTasks),
        MenuEntry("下载", "download_rounded", onDownloads),
        MenuEntry("设置", "settings_rounded", onSettings),
    )

    val menuList = listOf(
        MenuEntry("观看历史", "history_rounded", onHistory),
        MenuEntry("我的点赞", "thumb_up_rounded", onLikes),
        MenuEntry("消息中心", "chat_bubble_outline_rounded", onMessages),
        MenuEntry("公告", "notifications_rounded", onNotices),
        MenuEntry("会员中心", "badge_outlined", onMember),
        MenuEntry("扫码登录TV", "photo_camera_outlined", onScanTv),
        MenuEntry("个人资料", "edit_outlined", onEditProfile),
        MenuEntry("修改密码", "lock_rounded", onChangePassword),
        MenuEntry("重置密码", "key_rounded", onResetPassword),
        MenuEntry("设备管理", "devices_rounded", onDevices),
        MenuEntry("主题设置", "brightness_6_rounded", onTheme),
        MenuEntry("关于版本", "info_outline_rounded", onAbout),
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
    ) {
        // 顶部栏
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("我的", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            IconButton(onClick = onScanTv) { AppIcon("photo_camera_outlined", contentDescription = "扫码", tint = MaterialTheme.colorScheme.onSurface) }
            IconButton(onClick = onTheme) { AppIcon("brightness_6_rounded", contentDescription = "主题", tint = MaterialTheme.colorScheme.onSurface) }
            IconButton(onClick = onMessages) { AppIcon("notifications_rounded", contentDescription = "消息", tint = MaterialTheme.colorScheme.onSurface) }
        }

        // 用户卡片
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            shadowElevation = 0.dp,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
        ) {
            Row(modifier = Modifier.padding(16.dp).clickable { if (!loggedIn) onLogin() }, verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(60.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    val avatar = user?.avatar?.trim().orEmpty()
                    if (avatar.isNotBlank()) {
                        AsyncImage(model = ApiClient.resolveUrl(avatar), contentDescription = "头像", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    } else {
                        AppIcon("person_outline_rounded", contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, size = 30.sp)
                    }
                }
                Spacer(Modifier.size(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (loggedIn) user?.displayName.orEmpty() else "点击登录",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (loggedIn) "ID: ${user?.id ?: 0}" else "登录后可同步历史、收藏、消息等",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (!loggedIn) {
                    Button(onClick = onLogin, shape = RoundedCornerShape(20.dp), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)) { Text("登录") }
                } else {
                    TextButton(onClick = onEditProfile) { Text("编辑") }
                    TextButton(onClick = { SessionManager.logout(context) }) { Text("退出") }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // 快捷入口（类似 maccms10-app 我的页四宫格）
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp)) {
                quickActions.forEach { item ->
                    Column(
                        modifier = Modifier.weight(1f).clickable { item.onClick() },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)),
                            contentAlignment = Alignment.Center
                        ) {
                            AppIcon(item.icon, contentDescription = item.title, tint = MaterialTheme.colorScheme.primary, size = 22.sp)
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(item.title, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // 最近观看（懒加载横向列表）
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
        ) {
            Column(modifier = Modifier.padding(vertical = 12.dp)) {
                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("最近观看", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Text("全部", color = MaterialTheme.colorScheme.primary, fontSize = 13.sp, modifier = Modifier.clickable { onHistory() })
                }
                Spacer(Modifier.height(10.dp))
                if (history.isEmpty()) {
                    Text("暂无观看记录", modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                } else {
                    LazyRow(contentPadding = PaddingValues(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(history, key = { "${it.mid}-${it.vodId}-${it.time}" }) { item ->
                            Column(modifier = Modifier.width(96.dp).clickable { onHistory() }) {
                                AsyncImage(
                                    model = ApiClient.resolveUrl(item.pic),
                                    contentDescription = item.name,
                                    modifier = Modifier.height(128.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
                                    contentScale = ContentScale.Crop
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(item.name, maxLines = 1, style = MaterialTheme.typography.bodySmall)
                                Text(if (item.episodeIndex > 0) "看到第${item.episodeIndex + 1}集" else "已观看", maxLines = 1, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // 功能列表
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
        ) {
            Column(modifier = Modifier.padding(vertical = 6.dp)) {
                menuList.forEachIndexed { index, item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if ((item.title == "个人资料" || item.title == "扫码登录TV") && !SessionManager.isLoggedIn) onLogin() else item.onClick()
                            }
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AppIcon(item.icon, contentDescription = item.title, tint = MaterialTheme.colorScheme.primary, size = 20.sp)
                        Spacer(Modifier.width(12.dp))
                        Text(item.title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        AppIcon("chevron_right_rounded", contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, size = 18.sp)
                    }
                    if (index != menuList.lastIndex) {
                        HorizontalDivider(modifier = Modifier.padding(start = 46.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                    }
                }
            }
        }

        if (customMenus.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
            ) {
                Column(modifier = Modifier.padding(vertical = 6.dp)) {
                    customMenus.forEachIndexed { idx, (name, url) ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable {
                                if (url.isNotBlank()) runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                            }.padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AppIcon("link_rounded", contentDescription = null, tint = MaterialTheme.colorScheme.primary, size = 20.sp)
                            Spacer(Modifier.width(12.dp))
                            Text(name, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        }
                        if (idx != customMenus.lastIndex) HorizontalDivider(modifier = Modifier.padding(start = 46.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                    }
                }
            }
        }

        Spacer(Modifier.height(20.dp))
    }
}
