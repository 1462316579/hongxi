package com.example.myandroidapp.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleScreen(onBack: () -> Unit, onOpenVideo: (Int) -> Unit) {
    val api = remember { ApiClient.api }
    val gson = remember { Gson() }
    val scope = rememberCoroutineScope()
    val today = remember { LocalDate.now() }
    val weekOffset = remember(today) { if (today.dayOfWeek.value == 7) 1 else 0 }
    val baseDate = remember(today, weekOffset) { today.plusDays(weekOffset.toLong()) }
    val start = remember(baseDate) { baseDate.minusDays((baseDate.dayOfWeek.value - 1).toLong()) } // Monday
    val dates = remember(start) { (0..6).map { start.plusDays(it.toLong()) } }
    val labels = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
    var selectedTab by remember { mutableIntStateOf((if (weekOffset == 1) 0 else (today.dayOfWeek.value - 1)).coerceIn(0, 6)) }
    var data by remember { mutableStateOf<Map<String, List<VideoItem>>>(emptyMap()) }
    var loading by remember { mutableStateOf(true) }
    var refreshing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun parseItems(raw: Any?): List<VideoItem> {
        val arr = when (raw) {
            is List<*> -> raw
            else -> return emptyList()
        }
        return arr.mapNotNull { el ->
            runCatching {
                val obj = el as? JsonObject ?: gson.toJsonTree(el).asJsonObject
                gson.fromJson(obj, VideoItem::class.java)
            }.getOrNull()
        }.filter { it.vodId > 0 || it.vodName.isNotBlank() }
    }

    fun load(isRefresh: Boolean = false) {
        scope.launch {
            if (isRefresh) refreshing = true else loading = true
            error = null
            runCatching { api.getSchedule(weekOffset = weekOffset) }.onSuccess { res ->
                val root: JsonObject = when {
                    res.has("data") && res.get("data").isJsonObject -> res.getAsJsonObject("data")
                    else -> res
                }
                // maccms10-app: schedule may be under root.schedule, or root itself
                val scheduleObj: JsonObject = when {
                    root.has("schedule") && root.get("schedule").isJsonObject -> root.getAsJsonObject("schedule")
                    else -> root
                }
                val map = mutableMapOf<String, List<VideoItem>>()
                for ((k, v) in scheduleObj.entrySet()) {
                    if (v != null && v.isJsonArray) {
                        map[k] = parseItems(v.asJsonArray.map { it })
                    } else if (v != null && v.isJsonObject) {
                        val obj = v.asJsonObject
                        if (obj.has("list") && obj.get("list").isJsonArray) {
                            map[k] = parseItems(obj.getAsJsonArray("list").map { it })
                        }
                    }
                }
                // banner may be at root level
                val bannerVal = root.get("banner") ?: res.get("banner")
                if (bannerVal != null && bannerVal.isJsonArray) {
                    map["banner"] = parseItems(bannerVal.asJsonArray.map { it })
                }
                data = map
                loading = false
                refreshing = false
            }.onFailure {
                error = it.message ?: "加载失败"
                loading = false
                refreshing = false
            }
        }
    }

    LaunchedEffect(Unit) { load() }

    val selectedKey = ((selectedTab + 1) + 7 * weekOffset).toString()
    val dayIndex = (selectedKey.toInt() - 1) % 7
    val candidates = listOf(
        selectedKey,
        "weekday$selectedKey",
        "week_$selectedKey",
        listOf("monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday")[dayIndex],
        labels[dayIndex],
    )
    val items = candidates.firstNotNullOfOrNull { data[it] } ?: emptyList()
    val accent = Color(0xFF2F7DF6)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0.dp)
    ) { inner ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner)
                .statusBarsPadding()
        ) {
            // Header (对齐 maccms10-app: back + title)
            Row(
                modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onBack,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        AppIcon("arrow_back_rounded", contentDescription = "返回", tint = MaterialTheme.colorScheme.onSurface, size = 18.sp)
                    }
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    "更新排期",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            // Tabs (对齐 maccms10-app: 周几 + 日期，两行，指示线)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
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
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (selected) accent else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "${d.monthValue}/${d.dayOfMonth}",
                            fontSize = 10.sp,
                            color = if (selected) accent else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
                        )
                        Spacer(Modifier.height(6.dp))
                        Box(
                            Modifier
                                .width(if (selected) 28.dp else 0.dp)
                                .height(2.dp)
                                .background(if (selected) accent else Color.Transparent, RoundedCornerShape(1.dp))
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
                        TextButton(onClick = { load() }) { Text("重试") }
                    }
                }
                else -> PullToRefreshBox(
                    isRefreshing = refreshing,
                    onRefresh = { load(isRefresh = true) },
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (items.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                            Column(
                                modifier = Modifier.padding(top = 120.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                AppIcon("calendar_today_outlined", contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f), size = 48.sp)
                                Spacer(Modifier.height(12.dp))
                                Text("当日暂无更新", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(3),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 18.dp, top = 10.dp, end = 18.dp, bottom = 100.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(items, key = { it.vodId }) { item ->
                                SchedulePosterCard(
                                    item = item,
                                    badge = item.vodRemarks.takeIf { it.isNotBlank() },
                                    onClick = { if (item.vodId > 0) onOpenVideo(item.vodId) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SchedulePosterCard(item: VideoItem, badge: String?, onClick: () -> Unit) {
    val imageUrl = ApiClient.resolveUrl(item.vodPic)
    Column(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.72f)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFFE9EDF2))
        ) {
            if (imageUrl.isNotBlank()) {
                AsyncImage(
                    model = imageUrl,
                    contentDescription = item.vodName,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.45f to Color.Transparent,
                                1f to Color.Black.copy(alpha = 0.18f)
                            )
                        )
                    )
            )
            if (!badge.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(badge, color = Color.White, fontSize = 10.sp, maxLines = 1)
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = item.vodName,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
        val sub = item.vodArea.ifBlank { item.vodYear }.ifBlank { item.vodRemarks }
        if (sub.isNotBlank()) {
            Text(
                text = sub,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
