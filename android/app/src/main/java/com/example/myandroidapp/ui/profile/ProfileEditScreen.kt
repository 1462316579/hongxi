package com.example.myandroidapp.ui.profile

import com.example.myandroidapp.ui.icon.AppIcon
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.myandroidapp.data.api.ApiClient
import com.example.myandroidapp.data.repository.UserRepository
import com.example.myandroidapp.data.session.SessionManager
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileEditScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val repo = remember { UserRepository() }
    val scope = rememberCoroutineScope()
    val user = SessionManager.user
    var nickname by remember { mutableStateOf(user?.nickName.orEmpty()) }
    var qq by remember { mutableStateOf("") }
    var email by remember { mutableStateOf(user?.email.orEmpty()) }
    var phone by remember { mutableStateOf(user?.phone.orEmpty()) }
    var avatar by remember { mutableStateOf(user?.avatar.orEmpty()) }
    var msg by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    var uploading by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        uploading = true
        msg = "上传中..."
        scope.launch {
            runCatching { repo.uploadAvatar(context, uri) }
                .onSuccess { url ->
                    avatar = url
                    msg = "头像上传成功，请保存资料"
                    uploading = false
                }
                .onFailure {
                    msg = "头像上传失败：${it.message}（可手动填写头像URL）"
                    uploading = false
                }
        }
    }

    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,topBar = { TopAppBar(title = { Text("个人资料") }, navigationIcon = { IconButton(onClick = onBack) { AppIcon("arrow_back_rounded", contentDescription = "返回") } }) }) { inner ->
        Column(Modifier.fillMaxSize().padding(inner).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (avatar.isNotBlank()) {
                AsyncImage(model = ApiClient.resolveUrl(avatar), contentDescription = "头像", modifier = Modifier.size(72.dp).clip(CircleShape))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { picker.launch("image/*") }, enabled = !uploading) { Text(if (uploading) "上传中..." else "上传头像") }
            }
            OutlinedTextField(avatar, { avatar = it }, label = { Text("头像URL（可手动填）") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(nickname, { nickname = it }, label = { Text("昵称") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(qq, { qq = it }, label = { Text("QQ") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(email, { email = it }, label = { Text("邮箱") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(phone, { phone = it }, label = { Text("手机号") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            if (msg != null) Text(msg ?: "", color = MaterialTheme.colorScheme.primary)
            Button(onClick = {
                if (loading) return@Button
                loading = true; msg = null
                scope.launch {
                    runCatching {
                        val updated = repo.updateProfile(nickname.trim(), qq.trim(), email.trim(), phone.trim(), avatar.trim())
                        updated.copy(avatar = avatar.ifBlank { updated.avatar })
                    }.onSuccess { updated ->
                        val token = SessionManager.token
                        if (token != null) SessionManager.saveLogin(context, token, updated)
                        msg = "保存成功"
                        loading = false
                    }.onFailure { msg = it.message ?: "保存失败"; loading = false }
                }
            }, enabled = !loading, modifier = Modifier.fillMaxWidth()) { Text(if (loading) "保存中..." else "保存") }
        }
    }
}
