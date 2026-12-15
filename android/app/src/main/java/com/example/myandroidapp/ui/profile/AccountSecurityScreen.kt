package com.example.myandroidapp.ui.profile

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.myandroidapp.data.api.ApiClient
import com.example.myandroidapp.data.repository.UserRepository
import com.example.myandroidapp.data.session.SessionManager
import com.example.myandroidapp.ui.icon.AppIcon
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountSecurityScreen(
    onBack: () -> Unit,
    onChangePassword: () -> Unit = {},
    onDeviceManagement: () -> Unit = {},
) {
    val context = LocalContext.current
    val repo = remember { UserRepository() }
    val scope = rememberCoroutineScope()
    var user by remember { mutableStateOf(SessionManager.user) }
    var msg by remember { mutableStateOf<String?>(null) }
    var uploading by remember { mutableStateOf(false) }
    var showNicknameDialog by remember { mutableStateOf(false) }
    var showGenderDialog by remember { mutableStateOf(false) }
    var nicknameInput by remember { mutableStateOf("") }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        uploading = true
        scope.launch {
            runCatching { repo.uploadAvatar(context, uri) }
                .onSuccess { url ->
                    val updated = repo.updateProfile(user?.nickName.orEmpty(), "", user?.email.orEmpty(), user?.phone.orEmpty(), url)
                    val finalUser = updated.copy(avatar = url)
                    SessionManager.token?.let { SessionManager.saveLogin(context, it, finalUser) }
                    user = finalUser
                    msg = "头像上传成功"
                }
                .onFailure { msg = "头像上传失败：${it.message}" }
            uploading = false
        }
    }

    fun saveNickname(value: String) {
        scope.launch {
            runCatching { repo.updateProfile(value.trim(), "", user?.email.orEmpty(), user?.phone.orEmpty(), user?.avatar.orEmpty()) }
                .onSuccess { updated ->
                    SessionManager.token?.let { SessionManager.saveLogin(context, it, updated) }
                    user = updated
                    msg = "保存成功"
                }
                .onFailure { msg = "保存失败：${it.message}" }
        }
    }

    LaunchedEffect(Unit) {
        runCatching { repo.fetchUserInfo() }.onSuccess {
            SessionManager.token?.let { token -> SessionManager.saveLogin(context, token, it) }
            user = it
        }
    }

    Scaffold(containerColor = Color.Transparent, topBar = {
        TopAppBar(
            title = { Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { Text("账户与安全", fontWeight = FontWeight.Bold) } },
            navigationIcon = { IconButton(onClick = onBack) { AppIcon("arrow_back_rounded", contentDescription = "返回") } },
            actions = { Spacer(Modifier.width(48.dp)) },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
        )
    }) { inner ->
        Column(Modifier.fillMaxSize().padding(inner).verticalScroll(rememberScrollState()).padding(16.dp)) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Box(contentAlignment = Alignment.Center) {
                    val avatar = user?.avatar.orEmpty()
                    if (avatar.isNotBlank()) {
                        AsyncImage(model = ApiClient.resolveUrl(avatar), contentDescription = "头像", modifier = Modifier.size(72.dp).clip(CircleShape).clickable { picker.launch("image/*") }, contentScale = ContentScale.Crop)
                    } else {
                        Box(Modifier.size(72.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant).clickable { picker.launch("image/*") }, contentAlignment = Alignment.Center) {
                            AppIcon("person_rounded", contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, size = 32.sp)
                        }
                    }
                    if (uploading) CircularProgressIndicator(modifier = Modifier.size(72.dp), strokeWidth = 2.dp)
                }
            }
            Spacer(Modifier.height(18.dp))
            DividerLine()
            InfoRow("昵称", user?.nickName?.ifBlank { "未设置" } ?: "未设置") { nicknameInput = user?.nickName.orEmpty(); showNicknameDialog = true }
            DividerLine()
            InfoRow("手机号", user?.phone?.ifBlank { "未绑定" } ?: "未绑定") { msg = "请在个人资料中绑定手机号" }
            DividerLine()
            InfoRow("邮箱", user?.email?.ifBlank { "未绑定" } ?: "未绑定") { msg = "请在个人资料中绑定邮箱" }
            DividerLine()
            InfoRow("用户名", user?.userName?.ifBlank { "-" } ?: "-", showArrow = false)
            DividerLine()
            InfoRow("用户ID", user?.id?.toString() ?: "-", showArrow = false)
            DividerLine()
            Spacer(Modifier.height(12.dp))
            InfoRow("修改密码", "") { onChangePassword() }
            DividerLine()
            InfoRow("登录设备管理", "") { onDeviceManagement() }
            DividerLine()
        }
    }

    if (showNicknameDialog) {
        AlertDialog(
            onDismissRequest = { showNicknameDialog = false },
            title = { Text("修改昵称") },
            text = { OutlinedTextField(value = nicknameInput, onValueChange = { nicknameInput = it }, singleLine = true, placeholder = { Text("请输入昵称") }) },
            confirmButton = { TextButton(onClick = { showNicknameDialog = false; saveNickname(nicknameInput) }) { Text("保存") } },
            dismissButton = { TextButton(onClick = { showNicknameDialog = false }) { Text("取消") } }
        )
    }

    msg?.let { m -> AlertDialog(onDismissRequest = { msg = null }, confirmButton = { TextButton(onClick = { msg = null }) { Text("知道了") } }, text = { Text(m) }) }
}

@Composable
private fun DividerLine() {
    HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
}

@Composable
private fun InfoRow(title: String, value: String, showArrow: Boolean = true, onClick: (() -> Unit)? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(horizontal = 4.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
        if (value.isNotBlank()) {
            Text(value, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(6.dp))
        }
        if (showArrow && onClick != null) {
            AppIcon("chevron_right_rounded", contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, size = 20.sp)
        }
    }
}
