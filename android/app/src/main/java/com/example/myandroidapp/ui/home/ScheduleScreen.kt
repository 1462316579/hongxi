package com.example.myandroidapp.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.myandroidapp.data.api.ApiClient
import com.example.myandroidapp.data.model.VideoItem
import com.example.myandroidapp.ui.icon.AppIcon
import com.google.gson.Gson
import com.google.gson.JsonObject
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun ScheduleScreen(onBack: () -> Unit, onOpenVideo: (Int) -> Unit = {}) {
    val scope = rememberCoroutineScope()
    val gson = remember { Gson() }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var data by remember { mutableStateOf<Map<String, List<VideoItem>>>(emptyMap()) }
    var reloadKey by remember { mutableIntStateOf(0) }

    val today = remember { LocalDate.now() }
    val isSunday = today.dayOfWeek.value == 7
    val weekOffset = if (isSunday) 1 else 0
    val mondayBasedIndex = if (isSunday) 0 else (today.dayOfWeek.value - 1) // 0=周一
    val startDate = if (isSunday) today.plusDays(1) else today.minusDays(mondayBasedIndex.toLong())
    val dates = remember { (0..6).map { startDate.plusDays(it.toLong()) } }
    val labels = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
    val keys = listOf("1", "2", "3", "4", "5", "6", "7") // API may use 1..7 or mon..sun

    var selectedTab by remember { mutableIntStateOf(mondayBasedIndex.coerceIn(0, 6)) }

    fun parseList(el: com.google.gson.JsonElement?): List<VideoItem> {
        if (el == null || el.isJsonNull) return emptyList()
        val arr = when {
            el.isJsonArray -> el.asJsonArray
            el.isJsonObject -> {
                val o = el.asJsonObject
                when {
                    o.has("list") && o.get("list").isJsonArray -> o.getAsJsonArray("list")
                    o.has("data") && o.get("data").isJsonArray -> o.getAsJsonArray("data")
                    else -> com.google.gson.JsonArray()
                }
            }
            else -> com.google.gson.JsonArray()
        }
        return arr.mapNotNull { runCatching { gson.fromJson(it, VideoItem::class.java) }.getOrNull() }.filter { it.vodId > 0 }
    }

    LaunchedEffect(reloadKey) {
        scope.launch {
            loading = true; error = null
            runCatching { ApiClient.api.getSchedule(weekOffset = weekOffset) }
                .onSuccess { res ->
                    // 对齐 maccms10-app：data.schedule 或 data 本身是按天分组的 map
                    val root = when {
                        res.has("data") && res.get("data").isJsonObject -> res.getAsJsonObject("data")
                        else -> res
                    }
                    val scheduleObj = when {
                        root.has("schedule") && root.get("schedule").isJsonObject -> root.getAsJsonObject("schedule")
                        else -> root
                    }
                    val map = mutableMapOf<String, List<VideoItem>>()
                    val nameKeys = mapOf("mon" to "1", "tue" to "2", "wed" to "3", "thu" to "4", "fri" to "5", "sat" to "6", "sun" to "7",
                        "monday" to "1", "tuesday" to "2", "wednesday" to "3", "thursday" to "4", "friday" to "5", "saturday" to "6", "sunday" to "7")
                    for ((k, v) in scheduleObj.entrySet()) {
                        val nk = nameKeys[k.lowercase()] ?: k
                        map[nk] = parseList(v)
                    }
                    // 兼容部分后端直接把天数据放在根层
                    for ((k, v) in res.entrySet()) {
                        val nk = nameKeys[k.lowercase()] ?: k
                        if (nk in keys && !map.containsKey(nk)) map[nk] = parseList(v)
                    }
                    data = map
                    loading = false
                }.onFailure { error = it.message; loading = false }
        }
    }

    val selectedKey = keys[selectedTab]
    val items = data[selectedKey].orEmpty()

    Scaffold(containerColor = Color.Transparent, contentWindowInsets = WindowInsets(0.dp)) { inner ->
        Column(Modifier.fillMaxSize().padding(inner).statusBarsPadding().navigationBarsPadding()) {
            // 顶部栏
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onBack,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                    modifier = Modifier.size(40.dp).border(1.dp, Color(0xFFE5E7EB), CircleShape)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        AppIcon("arrow_back_rounded", contentDescription = "返回", tint = MaterialTheme.colorScheme.onSurface, size = 20.sp)
                    }
                }
                Spacer(Modifier.width(14.dp))
                Text("更新排期", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
            }

            // 日期选择器
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                labels.forEachIndexed { i, label ->
                    val d = dates[i]
                    val selected = selectedTab == i
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { selectedTab = i }
                            .padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            label,
                            fontSize = 14.sp,
                            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                            color = if (selected) Color(0xFF2F7DF6) else Color(0xFF8A8F98)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "${d.monthValue}/${d.dayOfMonth}",
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                            color = if (selected) Color(0xFF2F7DF6) else Color(0xFF8A8F98)
                        )
                        Spacer(Modifier.height(8.dp))
                        Box(
                            Modifier
                                .width(28.dp)
                                .height(3.dp)
                                .background(if (selected) Color(0xFF2F7DF6) else Color.Transparent, RoundedCornerShape(2.dp))
                        )
                    }
                }
            }

            when {
                loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                error != null && data.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(error ?: "加载失败", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(8.dp))
                        TextButton(onClick = { reloadKey++ }) { Text("重试") }
                    }
                }
                items.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                    Column(
                        modifier = Modifier.padding(top = 120.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(120.dp)
                                .background(Color.White.copy(alpha = 0.35f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(84.dp)
                                    .background(Color.White.copy(alpha = 0.55f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                AppIcon("calendar_month", contentDescription = null, tint = Color(0xFFB8C2CC), size = 44.sp)
                            }
                        }
                        Spacer(Modifier.height(18.dp))
                        Text("当日暂无更新", fontSize = 15.sp, color = Color(0xFF9AA0A6))
                    }
                }
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(items, key = { it.vodId }) { item ->
                        Surface(
                            tonalElevation = 0.dp,
                            shadowElevation = 0.dp,
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                            modifier = Modifier.fillMaxWidth().clickable { if (item.vodId > 0) onOpenVideo(item.vodId) }
                        ) {
                            Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                AsyncImage(
                                    model = ApiClient.resolveUrl(item.vodPic),
                                    contentDescription = item.vodName,
                                    modifier = Modifier.size(72.dp, 96.dp).clip(RoundedCornerShape(10.dp)),
                                    contentScale = ContentScale.Crop
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(item.vodName, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurface)
                                    Spacer(Modifier.height(4.dp))
                                    Text(item.vodRemarks.ifBlank { "更新中" }, style = MaterialTheme.typography.bodySmall, color = Color(0xFF2F7DF6))
                                    Spacer(Modifier.height(2.dp))
                                    Text(listOfNotNull(item.vodArea.takeIf { it.isNotBlank() }, item.vodYear.takeIf { it.isNotBlank() }).joinToString(" / "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                AppIcon("play_arrow_rounded", contentDescription = null, tint = Color(0xFF2F7DF6))
                            }
                        }
                    }
                }
            }
        }
    }
}
