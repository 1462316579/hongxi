package com.example.myandroidapp.ui.profile

import com.example.myandroidapp.ui.icon.AppIcon
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myandroidapp.data.api.ApiClient
import com.example.myandroidapp.data.session.SessionManager
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChangePasswordScreen(onBack: () -> Unit, onForgotPassword: () -> Unit = {}) {
    val scope = rememberCoroutineScope()
    var oldPwd by remember { mutableStateOf("") }
    var newPwd by remember { mutableStateOf("") }
    var confirmPwd by remember { mutableStateOf("") }
    var obscureOld by remember { mutableStateOf(true) }
    var obscureNew by remember { mutableStateOf(true) }
    var obscureConfirm by remember { mutableStateOf(true) }
    var msg by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { Text("修改密码", fontWeight = FontWeight.Bold, fontSize = 18.sp) } },
                navigationIcon = { IconButton(onClick = onBack) { AppIcon("arrow_back_rounded", contentDescription = "返回") } },
                actions = { Spacer(Modifier.width(48.dp)) }
            )
        }
    ) { inner ->
        Column(
            Modifier.fillMaxSize().padding(inner).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!SessionManager.isLoggedIn) {
                Text("请先登录")
                return@Column
            }

            PasswordField(value = oldPwd, onValueChange = { oldPwd = it }, hint = "输入原密码", obscure = obscureOld, onToggle = { obscureOld = !obscureOld })
            PasswordField(value = newPwd, onValueChange = { newPwd = it }, hint = "输入新密码", obscure = obscureNew, onToggle = { obscureNew = !obscureNew })
            PasswordField(value = confirmPwd, onValueChange = { confirmPwd = it }, hint = "再次输入新密码", obscure = obscureConfirm, onToggle = { obscureConfirm = !obscureConfirm })

            if (msg != null) Text(msg ?: "", color = MaterialTheme.colorScheme.error, fontSize = 13.sp)

            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    if (loading) return@Button
                    when {
                        oldPwd.isEmpty() || newPwd.isEmpty() || confirmPwd.isEmpty() -> { msg = "请填写完整信息"; return@Button }
                        newPwd.length < 6 || newPwd.length > 32 -> { msg = "新密码长度应为6-32位"; return@Button }
                        newPwd != confirmPwd -> { msg = "两次输入的新密码不一致"; return@Button }
                    }
                    loading = true; msg = null
                    scope.launch {
                        runCatching {
                            ApiClient.api.changePassword(mapOf("old_pwd" to oldPwd, "new_pwd" to newPwd, "new_pwd2" to confirmPwd, "confirm_pwd" to confirmPwd))
                        }.onSuccess { res ->
                            val ok = res.get("code")?.asInt == 1 || res.get("msg")?.asString?.contains("成功") == true
                            if (ok) {
                                msg = res.get("msg")?.asString ?: "密码修改成功"
                                onBack()
                            } else {
                                msg = res.get("msg")?.asString ?: "修改失败"
                            }
                            loading = false
                        }.onFailure { e -> msg = e.message ?: "修改失败"; loading = false }
                    }
                },
                enabled = !loading,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                if (loading) CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                else Text("确认修改")
            }

            TextButton(onClick = onForgotPassword, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text("忘记密码")
            }
        }
    }
}

@Composable
private fun PasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    hint: String,
    obscure: Boolean,
    onToggle: () -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        placeholder = { Text(hint) },
        singleLine = true,
        visualTransformation = if (obscure) PasswordVisualTransformation() else VisualTransformation.None,
        trailingIcon = {
            IconButton(onClick = onToggle) {
                AppIcon(if (obscure) "visibility_off_rounded" else "visibility_rounded", contentDescription = null)
            }
        },
        shape = RoundedCornerShape(12.dp)
    )
}
