package com.example.myandroidapp.ui.profile

import com.example.myandroidapp.ui.icon.AppIcon
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    var showSponsor by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        runCatching { repo.fetchCustomMenus() }.onSuccess { customMenus = it }
    }

    val menus = listOf(
        MenuEntry("观看历史", "history_rounded", onHistory),
        MenuEntry("我的收藏", "favorite_rounded", onFavorites),
        MenuEntry("我的点赞", "thumb_up_rounded", onLikes),
        MenuEntry("下载管理", "download_rounded", onDownloads),
        MenuEntry("消息中心", "chat_bubble_outline_rounded", onMessages),
        MenuEntry("公告", "notifications_rounded", onNotices),
        MenuEntry("任务中心", "task_alt_rounded", onTasks),
        MenuEntry("会员中心", "badge_outlined", onMember),
        MenuEntry("扫码登录TV", "photo_camera_outlined", onScanTv),
        MenuEntry("个人资料", "edit_outlined", onEditProfile),
        MenuEntry("修改密码", "lock_rounded", onChangePassword),
        MenuEntry("重置密码", "key_rounded", onResetPassword),
        MenuEntry("设备管理", "devices_rounded", onDevices),
        MenuEntry("主题设置", "brightness_6_rounded", onTheme),
        MenuEntry("关于版本", "info_outline_rounded", onAbout),
        MenuEntry("设置", "settings_rounded", onSettings),
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(16.dp)
    ) {
        Text("我的", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(16.dp))

        Surface(shape = RoundedCornerShape(16.dp), tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
            Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(56.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                    AppIcon("person_outline_rounded", contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                }
                Spacer(Modifier.size(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = if (loggedIn) user?.displayName.orEmpty() else "未登录", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    Text(text = if (loggedIn) "ID: ${user?.id ?: 0}  积分: ${user?.points ?: 0}" else "登录后可同步历史、收藏、消息等", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (!loggedIn) Button(onClick = onLogin) { Text("登录") } else TextButton(onClick = { SessionManager.logout(context) }) { Text("退出") }
            }
        }

        Spacer(Modifier.height(20.dp))
        Text("常用功能", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(12.dp))

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            menus.chunked(3).forEach { rowItems ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    rowItems.forEach { item ->
                        Surface(shape = RoundedCornerShape(14.dp), tonalElevation = 1.dp, modifier = Modifier.weight(1f).clickable {
                            if ((item.title == "个人资料" || item.title == "扫码登录TV") && !SessionManager.isLoggedIn) onLogin() else item.onClick()
                        }) {
                            Column(modifier = Modifier.padding(vertical = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                AppIcon(item.icon, contentDescription = item.title, tint = MaterialTheme.colorScheme.primary, size = 24.sp)
                                Spacer(Modifier.height(8.dp))
                                Text(item.title, fontSize = 13.sp)
                            }
                        }
                    }
                    repeat(3 - rowItems.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }

        if (customMenus.isNotEmpty()) {
            Spacer(Modifier.height(20.dp))
            Text("自定义菜单", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(10.dp))
            customMenus.forEach { (name, url) ->
                Surface(shape = RoundedCornerShape(12.dp), tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp).clickable {
                    if (url.isNotBlank()) runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                }) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        AppIcon("link_rounded", contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Text(name, modifier = Modifier.weight(1f))
                        Text(url.take(30), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        Spacer(Modifier.height(20.dp))
        Text("赞助支持", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(10.dp))
        Surface(shape = RoundedCornerShape(12.dp), tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth().clickable { showSponsor = true }) {
            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                AppIcon("card_giftcard_rounded", contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("广告赞助")
                    Text("观看激励广告支持应用（需接入广告SDK后生效）", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        Spacer(Modifier.height(24.dp))
    }

    if (showSponsor) {
        AlertDialog(
            onDismissRequest = { showSponsor = false },
            title = { Text("赞助支持") },
            text = { Text("当前已提供赞助入口与触发流程。若需真实激励广告播放，请接入广告 SDK（如 AdMob/Pangle）并配置广告位 ID。") },
            confirmButton = { TextButton(onClick = { showSponsor = false }) { Text("知道了") } }
        )
    }
}
