package com.example.myandroidapp.ui.profile

import com.example.myandroidapp.ui.icon.AppIcon
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.myandroidapp.data.repository.UserRepository
import com.example.myandroidapp.data.session.SessionManager
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegisterScreen(onBack: () -> Unit, onSuccess: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember { UserRepository() }
    var account by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        topBar = { TopAppBar(title = { Text("注册") }, navigationIcon = { IconButton(onClick = onBack) { AppIcon("arrow_back_rounded", contentDescription = "返回") } }) }
    ) { inner ->
        Column(Modifier.fillMaxSize().padding(inner).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(value = account, onValueChange = { account = it }, label = { Text("账号") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = password, onValueChange = { password = it }, label = { Text("密码") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = confirm, onValueChange = { confirm = it }, label = { Text("确认密码") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
            if (error != null) Text(error!!, color = MaterialTheme.colorScheme.error)
            Button(onClick = {
                val a = account.trim(); val p = password.trim()
                if (a.isBlank() || p.isBlank()) { error = "请输入账号和密码"; return@Button }
                if (p != confirm.trim()) { error = "两次密码不一致"; return@Button }
                loading = true; error = null
                scope.launch {
                    runCatching {
                        repo.register(a, p)
                    }.onSuccess { (token, user) ->
                        SessionManager.saveLogin(context, token, user)
                        loading = false
                        onSuccess()
                    }.onFailure {
                        loading = false
                        error = it.message ?: "注册失败"
                    }
                }
            }, enabled = !loading, modifier = Modifier.fillMaxWidth()) {
                Text(if (loading) "请稍候..." else "注册并登录")
            }
        }
    }
}
