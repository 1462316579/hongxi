package com.example.myandroidapp.ui.profile

import com.example.myandroidapp.ui.icon.AppIcon
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.myandroidapp.data.settings.ThemeModePref
import com.example.myandroidapp.data.settings.ThemeStore

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemeSettingsScreen(onBack: () -> Unit, onThemeChanged: (Boolean) -> Unit = {}) {
    val mode = ThemeStore.modePref
    fun setMode(m: ThemeModePref) {
        ThemeStore.setMode(m)
        onThemeChanged(m == ThemeModePref.DARK)
    }

    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,topBar = { TopAppBar(title = { Text("主题设置") }, navigationIcon = { IconButton(onClick = onBack) { AppIcon("arrow_back_rounded", contentDescription = "返回") } }) }) { inner ->
        Column(Modifier.fillMaxSize().padding(inner).padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("外观模式", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            ModeRow("跟随系统", "手机切换深色模式时自动跟随", mode == ThemeModePref.SYSTEM) { setMode(ThemeModePref.SYSTEM) }
            ModeRow("浅色模式", "始终使用浅色", mode == ThemeModePref.LIGHT) { setMode(ThemeModePref.LIGHT) }
            ModeRow("深色模式", "始终使用深色", mode == ThemeModePref.DARK) { setMode(ThemeModePref.DARK) }
        }
    }
}

@Composable
private fun ModeRow(title: String, desc: String, selected: Boolean, onClick: () -> Unit) {
    Surface(tonalElevation = if (selected) 2.dp else 0.dp, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title)
                Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            RadioButton(selected = selected, onClick = onClick)
        }
    }
}
