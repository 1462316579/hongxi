package com.example.myandroidapp.ui.profile

import com.example.myandroidapp.ui.icon.AppIcon
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.myandroidapp.data.api.ApiClient
import com.example.myandroidapp.data.session.SessionManager

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var baseUrl by remember { mutableStateOf(ApiClient.baseUrl) }
    var msg by remember { mutableStateOf<String?>(null) }

    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,topBar = { TopAppBar(title = { Text("设置") }, navigationIcon = { IconButton(onClick = onBack) { AppIcon("arrow_back_rounded", contentDescription = "返回") } }) }) { inner ->
        Column(Modifier.fillMaxSize().padding(inner).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("接口地址", style = MaterialTheme.typography.titleSmall)
            OutlinedTextField(value = baseUrl, onValueChange = { baseUrl = it }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Button(onClick = {
                ApiClient.baseUrl = baseUrl
                msg = "已保存接口地址"
            }) { Text("保存接口地址") }

            if (msg != null) Text(msg ?: "", color = MaterialTheme.colorScheme.primary)

            HorizontalDivider()
            Text("账号", style = MaterialTheme.typography.titleSmall)
            if (SessionManager.isLoggedIn) {
                Text("当前用户：${SessionManager.user?.displayName.orEmpty()}")
                OutlinedButton(onClick = {
                    SessionManager.logout(context)
                    msg = "已退出登录"
                }) { Text("退出登录") }
            } else {
                Text("当前未登录")
            }

            HorizontalDivider()
            Text("关于", style = MaterialTheme.typography.titleSmall)
            Text("宏曦影视 Android（原生）", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("当前版本：1.0.0", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
