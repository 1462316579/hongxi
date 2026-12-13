package com.example.myandroidapp.ui.home

import com.example.myandroidapp.ui.icon.AppIcon
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.myandroidapp.data.api.ApiClient
import com.example.myandroidapp.data.model.VideoItem
import com.google.gson.Gson
import com.google.gson.JsonObject
import kotlinx.coroutines.launch
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleScreen(onBack: () -> Unit, onOpenVideo: (Int) -> Unit = {}) {
    val scope = rememberCoroutineScope()
    val gson = remember { Gson() }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var data by remember { mutableStateOf<Map<String, List<VideoItem>>>(emptyMap()) }

    val today = remember { LocalDate.now() }
    val isSunday = today.dayOfWeek.value == 7
    val weekOffset = if (isSunday) 1 else 0
    val mondayBasedIndex = if (isSunday) 0 else (today.dayOfWeek.value - 1) // 0=周一
    val startDate = if (isSunday) today.plusDays(1) else today.minusDays(mondayBasedIndex.toLong())
    val dates = remember { (0..6).map { startDate.plusDays(it.toLong()) } }
    val labels = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
    val keys = listOf("1", "2", "3", "4", "5", "6", "7") // API may use 1..7 or mon..sun

    var selectedTab by remember { mutableIntStateOf(mondayBasedIndex.coerceIn(0, 6)) }

    fun parseList(value: Any?): List<VideoItem> {
        val el = value ?: return emptyList()
        val arr = when (el) {
            is com.google.gson.JsonArray -> el
            is JsonObject -> when {
                el.has("list") && el.get("list").isJsonArray -> el.getAsJsonArray("list")
                else -> com.google.gson.JsonArray()
            }
            else -> com.google.gson.JsonArray()
        }
        return arr.mapNotNull { runCatching { gson.fromJson(it, VideoItem::class.java) }.getOrNull() }.filter { it.vodId > 0 }
    }

    LaunchedEffect(Unit) {
        scope.launch {
            runCatching { ApiClient.api.getSchedule(weekOffset = weekOffset) }
                .onSuccess { res ->
                    val scheduleObj = when {
                        res.has("schedule") && res.get("schedule").isJsonObject -> res.getAsJsonObject("schedule")
                        res.has("data") && res.get("data").isJsonObject -> res.getAsJsonObject("data")
                        else -> res
                    }
                    val map = mutableMapOf<String, List<VideoItem>>()
                    // support both numeric and named keys
                    val nameKeys = mapOf("mon" to "1", "tue" to "2", "wed" to "3", "thu" to "4", "fri" to "5", "sat" to "6", "sun" to "7")
                    for ((k, v) in scheduleObj.entrySet()) {
                        val nk = nameKeys[k.lowercase()] ?: k
                        if (v.isJsonArray) map[nk] = parseList(v.asJsonArray)
                        else if (v.isJsonObject) map[nk] = parseList(v.asJsonObject)
                    }
                    // also allow top-level day keys
                    for ((k, v) in res.entrySet()) {
                        val nk = nameKeys[k.lowercase()] ?: k
                        if (nk in keys && v.isJsonArray) map[nk] = parseList(v.asJsonArray)
                    }
                    data = map
                    loading = false
                }.onFailure { error = it.message; loading = false }
        }
    }

    val selectedKey = keys[selectedTab]
    val items = data[selectedKey].orEmpty()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("更新排期", fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { AppIcon("arrow_back_rounded", contentDescription = "返回") } }
            )
        }
    ) { inner ->
        Column(Modifier.fillMaxSize().padding(inner)) {
            ScrollableTabRow(
                selectedTabIndex = selectedTab,
                edgePadding = 12.dp,
                containerColor = MaterialTheme.colorScheme.background,
                divider = {}
            ) {
                labels.forEachIndexed { i, label ->
                    val d = dates[i]
                    val selected = selectedTab == i
                    Tab(
                        selected = selected,
                        onClick = { selectedTab = i },
                        text = {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(label, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
                                Text("${d.monthValue}-${d.dayOfMonth}", fontSize = 11.sp, color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    )
                }
            }

            when {
                loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                error != null && data.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(error ?: "加载失败") }
                items.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("当天暂无排期", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(items, key = { it.vodId }) { item ->
                        Surface(
                            tonalElevation = 1.dp,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().clickable { if (item.vodId > 0) onOpenVideo(item.vodId) }
                        ) {
                            Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                AsyncImage(
                                    model = ApiClient.resolveUrl(item.vodPic),
                                    contentDescription = item.vodName,
                                    modifier = Modifier.size(72.dp, 96.dp).clip(RoundedCornerShape(8.dp)),
                                    contentScale = ContentScale.Crop
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(item.vodName, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    Spacer(Modifier.height(4.dp))
                                    Text(item.vodRemarks.ifBlank { "更新中" }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.height(2.dp))
                                    Text(listOfNotNull(item.vodArea.takeIf { it.isNotBlank() }, item.vodYear.takeIf { it.isNotBlank() }).joinToString(" / "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                AppIcon("play_arrow_rounded", contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }
    }
}
