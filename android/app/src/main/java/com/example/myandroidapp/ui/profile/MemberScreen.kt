package com.example.myandroidapp.ui.profile

import com.example.myandroidapp.ui.icon.AppIcon
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.myandroidapp.data.repository.UserRepository
import com.example.myandroidapp.data.session.SessionManager
import com.google.gson.JsonObject

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemberScreen(onBack: () -> Unit) {
    val repo = remember { UserRepository() }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var data by remember { mutableStateOf<JsonObject?>(null) }

    LaunchedEffect(Unit) {
        if (!SessionManager.isLoggedIn) { loading = false; error = "请先登录后查看会员信息"; return@LaunchedEffect }
        runCatching { repo.fetchMemberInfo() }
            .onSuccess {
                data = if (it.has("data") && it.get("data").isJsonObject) it.getAsJsonObject("data") else it
                loading = false
            }
            .onFailure { error = it.message; loading = false }
    }

    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,topBar = { TopAppBar(title = { Text("会员中心") }, navigationIcon = { IconButton(onClick = onBack) { AppIcon("arrow_back_rounded", contentDescription = "返回") } }) }) { inner ->
        when {
            loading -> Box(Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            error != null -> Box(Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.Center) { Text(error ?: "", color = MaterialTheme.colorScheme.error) }
            else -> Column(Modifier.fillMaxSize().padding(inner).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val d = data
                Text("会员信息", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                InfoRow("昵称", SessionManager.user?.displayName.orEmpty())
                InfoRow("用户ID", "${SessionManager.user?.id ?: 0}")
                InfoRow("积分", "${d?.get("user_points")?.asInt ?: SessionManager.user?.points ?: 0}")
                InfoRow("会员组", d?.get("group_name")?.asString ?: "${SessionManager.user?.level ?: 0}")
                InfoRow("到期时间", d?.get("user_end_time")?.asString ?: d?.get("end_time")?.asString ?: "-")
                Spacer(Modifier.height(8.dp))
                Text("充值/开通套餐功能需对接后端支付配置后使用。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value.ifBlank { "-" })
    }
}
