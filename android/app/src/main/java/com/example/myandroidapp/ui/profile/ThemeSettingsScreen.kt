package com.example.myandroidapp.ui.profile

import com.example.myandroidapp.ui.icon.AppIcon
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.myandroidapp.data.settings.ThemeStore

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemeSettingsScreen(onBack: () -> Unit, onThemeChanged: (Boolean) -> Unit = {}) {
    var dark by remember { mutableStateOf(ThemeStore.isDark()) }
    Scaffold(topBar = { TopAppBar(title = { Text("主题设置") }, navigationIcon = { IconButton(onClick = onBack) { AppIcon("arrow_back_rounded", contentDescription = "返回") } }) }) { inner ->
        Column(Modifier.fillMaxSize().padding(inner).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("深色模式")
                Switch(checked = dark, onCheckedChange = {
                    dark = it
                    ThemeStore.setDark(it)
                    onThemeChanged(it)
                })
            }
            Text("当前为简化主题设置（可切换深色模式）。", style = MaterialTheme.typography.bodySmall)
        }
    }
}
