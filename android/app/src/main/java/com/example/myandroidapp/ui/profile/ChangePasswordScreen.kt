package com.example.myandroidapp.ui.profile

import com.example.myandroidapp.ui.icon.AppIcon
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.myandroidapp.data.api.ApiClient
import com.example.myandroidapp.data.session.SessionManager
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChangePasswordScreen(onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var oldPwd by remember { mutableStateOf("") }
    var newPwd by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,topBar = { TopAppBar(title = { Text("修改密码") }, navigationIcon = { IconButton(onClick = onBack) { AppIcon("arrow_back_rounded", contentDescription = "返回") } }) }) { inner ->
        Column(Modifier.fillMaxSize().padding(inner).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (!SessionManager.isLoggedIn) { Text("请先登录"); return@Column }
            OutlinedTextField(oldPwd, { oldPwd = it }, label = { Text("旧密码") }, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
            OutlinedTextField(newPwd, { newPwd = it }, label = { Text("新密码") }, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
            if (msg != null) Text(msg ?: "")
            Button(onClick = {
                if (loading) return@Button
                loading = true; msg = null
                scope.launch {
                    runCatching { ApiClient.api.changePassword(mapOf("old_pwd" to oldPwd, "new_pwd" to newPwd, "new_pwd2" to newPwd)) }
                        .onSuccess { msg = it.get("msg")?.asString ?: "修改成功"; loading = false }
                        .onFailure { msg = it.message ?: "修改失败"; loading = false }
                }
            }, enabled = !loading) { Text(if (loading) "提交中..." else "提交") }
        }
    }
}
