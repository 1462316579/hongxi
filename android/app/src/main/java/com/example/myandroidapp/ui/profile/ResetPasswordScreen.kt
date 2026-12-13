package com.example.myandroidapp.ui.profile

import com.example.myandroidapp.ui.icon.AppIcon
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.myandroidapp.data.api.ApiClient
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResetPasswordScreen(onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var account by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var newPwd by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,topBar = { TopAppBar(title = { Text("重置密码") }, navigationIcon = { IconButton(onClick = onBack) { AppIcon("arrow_back_rounded", contentDescription = "返回") } }) }) { inner ->
        Column(Modifier.fillMaxSize().padding(inner).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(account, { account = it }, label = { Text("账号/邮箱/手机号") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(code, { code = it }, label = { Text("验证码（如后端需要）") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(newPwd, { newPwd = it }, label = { Text("新密码") }, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
            if (msg != null) Text(msg ?: "")
            Button(onClick = {
                if (loading) return@Button
                loading = true; msg = null
                scope.launch {
                    runCatching {
                        ApiClient.api.resetPassword(mapOf("account" to account.trim(), "code" to code.trim(), "password" to newPwd, "password2" to newPwd))
                    }.onSuccess { msg = it.get("msg")?.asString ?: "提交成功"; loading = false }
                        .onFailure { msg = it.message ?: "提交失败"; loading = false }
                }
            }, enabled = !loading) { Text(if (loading) "提交中..." else "重置密码") }
        }
    }
}
