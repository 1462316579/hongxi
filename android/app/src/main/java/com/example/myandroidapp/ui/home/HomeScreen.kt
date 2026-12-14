package com.example.myandroidapp.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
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
import com.example.myandroidapp.ads.BannerAdView
import com.example.myandroidapp.data.api.ApiClient
import com.example.myandroidapp.data.model.CategoryItem
import com.example.myandroidapp.data.model.VideoItem
import com.example.myandroidapp.data.session.SessionManager
import com.example.myandroidapp.ui.icon.AppIcon
import com.google.gson.Gson
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    onOpenVideo: (Int) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenRanking: () -> Unit = {},
    onOpenLive: () -> Unit = {},
    onOpenSchedule: () -> Unit = {},
    onOpenHistory: () -> Unit = {},
    onOpenWatchTogether: () -> Unit = {},
    onOpenCategories: () -> Unit = {},
    onOpenProfile: () -> Unit = {},
    showLive: Boolean = true,
) {
    val api = remember { ApiClient.api }
    val gson = remember { Gson() }
    val scope = rememberCoroutineScope()
    val user = SessionManager.user

    var categories by remember { mutableStateOf<List<CategoryItem>>(emptyList()) }
    var selectedTypeId by remember { mutableIntStateOf(0) } // 0 = 推荐
    var hot by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var latest by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var categoryItems by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var banners by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var noticeText by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    fun parseList(obj: com.google.gson.JsonObject): List<VideoItem> {
        val arr = when {
            obj.has("data") && obj.get("data").isJsonArray -> obj.getAsJsonArray("data")
            obj.has("list") && obj.get("list").isJsonArray -> obj.getAsJsonArray("list")
            obj.has("data") && obj.get("data").isJsonObject && obj.getAsJsonObject("data").has("list") -> obj.getAsJsonObject("data").getAsJsonArray("list")
            else -> com.google.gson.JsonArray()
        }
        return arr.mapNotNull { runCatching { gson.fromJson(it, VideoItem::class.java) }.getOrNull() }.filter { it.vodId > 0 }
    }

    fun loadRecommend() {
        scope.launch {
            loading = true; error = null
            runCatching {
                val hotRes = api.getHot(limit = 12)
                val latestRes = api.getClassify(typeId = 0, page = 1, limit = 18)
                val bannerRes = runCatching { api.getBanners(limit = 6) }.getOrNull()
                hot = parseList(hotRes)
                latest = parseList(latestRes)
                if (bannerRes != null) {
                    banners = parseList(bannerRes).ifEmpty { parseList(bannerRes) }
                }
            }.onFailure { error = it.message }
            loading = false
        }
    }

    fun loadCategory(typeId: Int) {
        scope.launch {
            loading = true; error = null
            runCatching {
                val res = api.getClassify(typeId = typeId, page = 1, limit = 30)
                categoryItems = parseList(res)
            }.onFailure { error = it.message }
            loading = false
        }
    }

    LaunchedEffect(Unit) {
        runCatching { api.getTypes() }.onSuccess { categories = it.data.orEmpty().filter { c -> c.typeId > 0 } }
        launch {
            runCatching { ApiClient.api.getNotices(page = 1, limit = 1) }.onSuccess { res ->
                val list = when {
                    res.has("data") && res.get("data").isJsonArray -> res.getAsJsonArray("data")
                    res.has("data") && res.get("data").isJsonObject && res.getAsJsonObject("data").has("list") -> res.getAsJsonObject("data").getAsJsonArray("list")
                    res.has("list") && res.get("list").isJsonArray -> res.getAsJsonArray("list")
                    else -> com.google.gson.JsonArray()
                }
                val first = list.firstOrNull()?.takeIf { it.isJsonObject }?.asJsonObject
                val title = first?.get("title")?.asString?.trim().orEmpty()
                val intro = first?.get("intro")?.asString?.trim().orEmpty()
                noticeText = title.ifBlank { intro }
            }
        }
        loadRecommend()
    }

    LaunchedEffect(selectedTypeId) {
        if (selectedTypeId == 0) loadRecommend() else loadCategory(selectedTypeId)
    }

    val tabs = listOf(CategoryItem(typeId = 0, typeName = "推荐")) + categories

    Box(modifier = Modifier.fillMaxSize().background(Color.Transparent).statusBarsPadding()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 顶部公告（对齐 maccms10-app：玻璃条）
            if (noticeText.isNotBlank()) {
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 4.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp
                ) {
                    Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        AppIcon("info_rounded", contentDescription = null, tint = MaterialTheme.colorScheme.primary, size = 16.sp)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            noticeText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
                        )
                    }
                }
            }

            // 顶部栏（对齐 maccms10-app：头像左、搜索中、右侧直播/排期）
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .padding(end = 12.dp)
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { onOpenProfile() },
                    contentAlignment = Alignment.Center
                ) {
                    val avatar = user?.userPortrait?.trim().orEmpty()
                    if (avatar.isNotBlank()) {
                        AsyncImage(model = ApiClient.resolveUrl(avatar), contentDescription = "头像", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    } else {
                        AppIcon("person_rounded", contentDescription = "我的", tint = MaterialTheme.colorScheme.onSurfaceVariant, size = 18.sp)
                    }
                }

                Surface(
                    modifier = Modifier.weight(1f).clickable { onOpenSearch() },
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp
                ) {
                    Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        AppIcon("search_rounded", contentDescription = null, tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f), size = 18.sp)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "今天你想看些什么？",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                            fontSize = 13.sp
                        )
                    }
                }

                Spacer(Modifier.width(12.dp))
                if (showLive) {
                    IconButton(onClick = onOpenLive, modifier = Modifier.size(34.dp)) {
                        AppIcon("live_tv_rounded", contentDescription = "直播", tint = MaterialTheme.colorScheme.onSurface, size = 26.sp)
                    }
                    Spacer(Modifier.width(8.dp))
                }
                IconButton(onClick = onOpenSchedule, modifier = Modifier.size(34.dp)) {
                    AppIcon("calendar_month", contentDescription = "排期", tint = MaterialTheme.colorScheme.onSurface, size = 26.sp)
                }
            }

            // 分类Tab（推荐 + 分类）- 对齐 maccms10-app 样式
            ScrollableTabRow(
                selectedTabIndex = tabs.indexOfFirst { it.typeId == selectedTypeId }.coerceAtLeast(0),
                edgePadding = 16.dp,
                containerColor = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.primary,
                divider = {}
            ) {
                tabs.forEach { tab ->
                    val selected = tab.typeId == selectedTypeId
                    Tab(
                        selected = selected,
                        onClick = { selectedTypeId = tab.typeId },
                        selectedContentColor = MaterialTheme.colorScheme.primary,
                        unselectedContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
                        text = {
                            Text(
                                tab.typeName,
                                fontSize = 15.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            )
                        }
                    )
                }
            }

            when {
                loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                error != null && hot.isEmpty() && latest.isEmpty() && categoryItems.isEmpty() -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(error ?: "加载失败")
                            Spacer(Modifier.height(8.dp))
                            Button(onClick = { if (selectedTypeId == 0) loadRecommend() else loadCategory(selectedTypeId) }) { Text("重试") }
                        }
                    }
                }
                selectedTypeId == 0 -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(0.dp)
                    ) {
                        item {
                            BannerAdView(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp).height(60.dp).clip(RoundedCornerShape(10.dp)))
                        }
                        if (banners.isNotEmpty()) {
                            item {
                                val pagerState = rememberPagerState(pageCount = { banners.size })
                                Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
                                    Box {
                                        HorizontalPager(state = pagerState) { page ->
                                            val b = banners[page]
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(200.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .clickable { if (b.vodId > 0) onOpenVideo(b.vodId) }
                                            ) {
                                                AsyncImage(
                                                    model = ApiClient.resolveUrl(b.vodPic),
                                                    contentDescription = b.vodName,
                                                    modifier = Modifier.fillMaxSize(),
                                                    contentScale = ContentScale.Crop
                                                )
                                                Box(modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.45f)))))
                                                Text(
                                                    text = b.vodName,
                                                    color = Color.White,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.align(Alignment.BottomStart).padding(12.dp)
                                                )
                                            }
                                        }
                                        if (banners.size > 1) {
                                            Row(
                                                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp),
                                                horizontalArrangement = Arrangement.Center
                                            ) {
                                                repeat(banners.size) { i ->
                                                    val active = pagerState.currentPage == i
                                                    Box(
                                                        modifier = Modifier
                                                            .padding(horizontal = 3.dp)
                                                            .size(if (active) 8.dp else 6.dp)
                                                            .clip(RoundedCornerShape(50))
                                                            .background(if (active) Color.White else Color.White.copy(alpha = 0.45f))
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        if (hot.isNotEmpty()) {
                            item { SectionTitle("热门推荐", onMore = onOpenRanking) }
                            item {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    items(hot, key = { "hot-${it.vodId}" }) { item ->
                                        PosterCard(item = item, onClick = { onOpenVideo(item.vodId) })
                                    }
                                }
                            }
                        }
                        item { SectionTitle("最新更新", onMore = onOpenCategories) }
                        items(latest.chunked(3)) { row ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                row.forEach { item ->
                                    Box(Modifier.weight(1f)) { GridVideoCard(item = item, onClick = { onOpenVideo(item.vodId) }) }
                                }
                                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(categoryItems, key = { "cat-${it.vodId}" }) { item ->
                            VideoRow(item = item, onClick = { onOpenVideo(item.vodId) })
                        }
                        if (categoryItems.isEmpty()) {
                            item { Text("该分类暂无内容") }
                        }
                    }
                }
            }
        }

        // 一起看（仅剧集首页入口）
        FloatingActionButton(
            onClick = onOpenWatchTogether,
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 16.dp),
            containerColor = MaterialTheme.colorScheme.primary
        ) {
            AppIcon("group_add_rounded", contentDescription = "一起看", tint = MaterialTheme.colorScheme.onPrimary)
        }
    }
}

@Composable
private fun SectionTitle(title: String, onMore: (() -> Unit)? = null) {
    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        if (onMore != null) {
            Text("更多", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.clickable { onMore() })
        }
    }
}

@Composable
private fun PosterCard(item: VideoItem, onClick: () -> Unit) {
    Column(modifier = Modifier.width(112.dp).clickable(onClick = onClick)) {
        Box {
            AsyncImage(
                model = ApiClient.resolveUrl(item.vodPic),
                contentDescription = item.vodName,
                modifier = Modifier.height(150.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp)),
                contentScale = ContentScale.Crop
            )
            if (item.vodRemarks.isNotBlank()) {
                Text(
                    item.vodRemarks,
                    color = Color.White,
                    fontSize = 10.sp,
                    modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(6.dp)).padding(horizontal = 4.dp, vertical = 2.dp)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(item.vodName, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp)
    }
}

@Composable
private fun GridVideoCard(item: VideoItem, onClick: () -> Unit) {
    Column(modifier = Modifier.clickable(onClick = onClick)) {
        Box {
            AsyncImage(
                model = ApiClient.resolveUrl(item.vodPic),
                contentDescription = item.vodName,
                modifier = Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(10.dp)),
                contentScale = ContentScale.Crop
            )
            if (item.vodRemarks.isNotBlank()) {
                Text(
                    item.vodRemarks,
                    color = Color.White,
                    fontSize = 10.sp,
                    modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(6.dp)).padding(horizontal = 4.dp, vertical = 2.dp)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(item.vodName, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp)
    }
}

@Composable
private fun VideoRow(item: VideoItem, onClick: () -> Unit) {
    Surface(tonalElevation = 1.dp, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(model = ApiClient.resolveUrl(item.vodPic), contentDescription = item.vodName, modifier = Modifier.size(72.dp, 96.dp).clip(RoundedCornerShape(8.dp)), contentScale = ContentScale.Crop)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(item.vodName, fontWeight = FontWeight.SemiBold, maxLines = 2)
                Spacer(Modifier.height(4.dp))
                Text(item.vodRemarks.ifBlank { item.vodYear.ifBlank { item.vodArea } }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
