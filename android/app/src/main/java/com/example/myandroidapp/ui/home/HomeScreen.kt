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
import com.example.myandroidapp.ads.BannerAdView
import com.example.myandroidapp.data.api.ApiClient
import com.example.myandroidapp.data.model.CategoryItem
import com.example.myandroidapp.data.model.VideoItem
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
) {
    val api = remember { ApiClient.api }
    val gson = remember { Gson() }
    val scope = rememberCoroutineScope()

    var categories by remember { mutableStateOf<List<CategoryItem>>(emptyList()) }
    var selectedTypeId by remember { mutableIntStateOf(0) } // 0 = 推荐
    var hot by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var latest by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var categoryItems by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var banners by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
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
                    banners = parseList(bannerRes).ifEmpty {
                        // banner结构可能是 {data:[{vod_id,vod_pic,vod_name,...}]} 或直接list
                        parseList(bannerRes)
                    }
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
        loadRecommend()
    }

    LaunchedEffect(selectedTypeId) {
        if (selectedTypeId == 0) loadRecommend() else loadCategory(selectedTypeId)
    }

    val tabs = listOf(CategoryItem(typeId = 0, typeName = "推荐")) + categories

    Box(modifier = Modifier.fillMaxSize().background(Color.Transparent).statusBarsPadding()) {
    Column(
        modifier = Modifier
            .fillMaxSize()
    ) {
        // 顶部栏（贴近 maccms10-app 剧集页）
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("剧集", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            IconButton(onClick = onOpenSearch) { AppIcon("search_rounded", contentDescription = "搜索", tint = MaterialTheme.colorScheme.onSurface) }
            IconButton(onClick = onOpenHistory) { AppIcon("history_rounded", contentDescription = "历史", tint = MaterialTheme.colorScheme.onSurface) }
        }

        // 分类Tab（推荐 + 分类）
        ScrollableTabRow(
            selectedTabIndex = tabs.indexOfFirst { it.typeId == selectedTypeId }.coerceAtLeast(0),
            edgePadding = 12.dp,
            containerColor = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.primary,
            divider = {}
        ) {
            tabs.forEach { tab ->
                val selected = tab.typeId == selectedTypeId
                Tab(
                    selected = selected,
                    onClick = { selectedTypeId = tab.typeId },
                    text = {
                        Text(
                            tab.typeName,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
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
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (banners.isNotEmpty()) {
                        item {
                            val pagerState = rememberPagerState(pageCount = { banners.size })
                            Column(modifier = Modifier.padding(top = 8.dp)) {
                                HorizontalPager(
                                    state = pagerState,
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    pageSpacing = 10.dp
                                ) { page ->
                                    val b = banners[page]
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(170.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable { if (b.vodId > 0) onOpenVideo(b.vodId) }
                                    ) {
                                        AsyncImage(
                                            model = ApiClient.resolveUrl(b.vodPic),
                                            contentDescription = b.vodName,
                                            modifier = Modifier.fillMaxSize(),
                                            contentScale = ContentScale.Crop
                                        )
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(androidx.compose.ui.graphics.Color.Transparent, androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.55f))))
                                        )
                                        Text(
                                            text = b.vodName,
                                            color = androidx.compose.ui.graphics.Color.White,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.align(Alignment.BottomStart).padding(12.dp)
                                        )
                                    }
                                }
                                if (banners.size > 1) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        repeat(banners.size) { i ->
                                            val active = pagerState.currentPage == i
                                            Box(
                                                modifier = Modifier
                                                    .padding(horizontal = 3.dp)
                                                    .size(if (active) 8.dp else 6.dp)
                                                    .clip(RoundedCornerShape(50))
                                                    .background(if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f))
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    item {
                        // 推荐页快捷入口（对应 maccms10-app 常用入口）
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            QuickAction("分类", "tune_rounded", onOpenCategories, Modifier.weight(1f))
                            QuickAction("排行", "stars_rounded", onOpenRanking, Modifier.weight(1f))
                            QuickAction("直播", "live_tv_rounded", onOpenLive, Modifier.weight(1f))
                            QuickAction("排期", "task_alt_rounded", onOpenSchedule, Modifier.weight(1f))
                        }
                    }
                    item {
                        BannerAdView(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(60.dp).clip(RoundedCornerShape(10.dp)))
                    }
                    if (hot.isNotEmpty()) {
                        item { SectionTitle("热门推荐") }
                        item {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(hot, key = { "hot-${it.vodId}" }) { item ->
                                    PosterCard(item = item, onClick = { onOpenVideo(item.vodId) })
                                }
                            }
                        }
                    }
                    if (latest.isNotEmpty()) {
                        item { SectionTitle("最新更新") }
                        items(latest.chunked(3)) { row ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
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
            }
            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(categoryItems, key = { it.vodId }) { item ->
                        VideoRow(item = item, onClick = { onOpenVideo(item.vodId) })
                    }
                    if (categoryItems.isEmpty()) {
                        item { Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) { Text("暂无内容", color = MaterialTheme.colorScheme.onSurfaceVariant) } }
                    }
                }
            }
        }
    }

        FloatingActionButton(
            onClick = onOpenWatchTogether,
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        ) {
            AppIcon("group_rounded", contentDescription = "一起看")
        }
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        text = title,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold
    )
}

@Composable
private fun QuickAction(title: String, icon: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AppIcon(icon, contentDescription = title, tint = MaterialTheme.colorScheme.primary, size = 22.sp)
            Spacer(Modifier.height(6.dp))
            Text(title, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun PosterCard(item: VideoItem, onClick: () -> Unit) {
    Column(modifier = Modifier.width(112.dp).clickable(onClick = onClick)) {
        Surface(shape = RoundedCornerShape(10.dp), tonalElevation = 1.dp) {
            AsyncImage(
                model = ApiClient.resolveUrl(item.vodPic),
                contentDescription = item.vodName,
                modifier = Modifier.height(150.dp).fillMaxWidth(),
                contentScale = ContentScale.Crop
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(item.vodName, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        Text(item.vodRemarks.ifBlank { item.vodYear }, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun GridVideoCard(item: VideoItem, onClick: () -> Unit) {
    Column(modifier = Modifier.clickable(onClick = onClick)) {
        Surface(shape = RoundedCornerShape(10.dp), tonalElevation = 1.dp) {
            Box {
                AsyncImage(
                    model = ApiClient.resolveUrl(item.vodPic),
                    contentDescription = item.vodName,
                    modifier = Modifier.height(150.dp).fillMaxWidth(),
                    contentScale = ContentScale.Crop
                )
                if (item.vodRemarks.isNotBlank()) {
                    Text(
                        text = item.vodRemarks,
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontSize = 10.sp,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(6.dp)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.85f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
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
                Text(item.vodRemarks.ifBlank { item.vodYear }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (item.vodSub.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(item.vodSub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
