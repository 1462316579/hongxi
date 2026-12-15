package com.example.myandroidapp.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.myandroidapp.ads.BannerAdView
import com.example.myandroidapp.ads.CustomAdWidget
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

    var categories by remember { mutableStateOf(HomeSectionCache.topCategories) }
    var selectedTypeId by remember { mutableIntStateOf(0) } // 0 = 推荐
    var categoryItems by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var categorySort by remember { mutableStateOf("new") }
    var categoryArea by remember { mutableStateOf("") }
    var categoryYear by remember { mutableStateOf("") }
    var categoryLang by remember { mutableStateOf("") }
    var categoryClass by remember { mutableStateOf("") }
    var categoryExtendOptions by remember { mutableStateOf<Map<String, List<String>>>(emptyMap()) }
    var showCategoryFilterSheet by remember { mutableStateOf(false) }
    var banners by remember { mutableStateOf(HomeSectionCache.banners) }
    var noticeText by remember { mutableStateOf(HomeSectionCache.noticeText) }
    var loading by remember { mutableStateOf(false) }
    var loadingMore by remember { mutableStateOf(false) }
    var categoryPage by remember { mutableIntStateOf(1) }
    var categoryHasMore by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var liveEnabled by remember { mutableStateOf(HomeSectionCache.liveEnabled) }

    fun parseList(obj: com.google.gson.JsonObject): List<VideoItem> {
        val arr = when {
            obj.has("data") && obj.get("data").isJsonArray -> obj.getAsJsonArray("data")
            obj.has("list") && obj.get("list").isJsonArray -> obj.getAsJsonArray("list")
            obj.has("data") && obj.get("data").isJsonObject && obj.getAsJsonObject("data").has("list") -> obj.getAsJsonObject("data").getAsJsonArray("list")
            else -> com.google.gson.JsonArray()
        }
        return arr.mapNotNull { runCatching { gson.fromJson(it, VideoItem::class.java) }.getOrNull() }.filter { it.vodId > 0 }
    }

    fun parseBanners(obj: com.google.gson.JsonObject): List<VideoItem> {
        val arr = when {
            obj.has("data") && obj.get("data").isJsonArray -> obj.getAsJsonArray("data")
            obj.has("list") && obj.get("list").isJsonArray -> obj.getAsJsonArray("list")
            obj.has("data") && obj.get("data").isJsonObject && obj.getAsJsonObject("data").has("list") -> obj.getAsJsonObject("data").getAsJsonArray("list")
            else -> {
                // some backends return array-like payload directly wrapped
                val maybe = obj.entrySet().firstOrNull { it.value.isJsonArray }?.value?.asJsonArray
                maybe ?: com.google.gson.JsonArray()
            }
        }
        return arr.mapNotNull { el ->
            runCatching {
                val o = el.asJsonObject
                val id = o.get("vod_id")?.takeIf { !it.isJsonNull }?.asInt
                    ?: o.get("id")?.takeIf { !it.isJsonNull }?.asInt ?: 0
                val name = o.get("vod_name")?.takeIf { !it.isJsonNull }?.asString
                    ?: o.get("name")?.takeIf { !it.isJsonNull }?.asString ?: "精选推荐"
                val pic = listOf("image_url", "vod_pic", "pic", "image", "img", "vod_pic_slide")
                    .firstNotNullOfOrNull { k -> o.get(k)?.takeIf { !it.isJsonNull }?.asString?.trim()?.takeIf { it.isNotEmpty() } }
                    .orEmpty()
                if (id <= 0 && pic.isBlank()) null else VideoItem(vodId = id, vodName = name, vodPic = pic)
            }.getOrNull()
        }.filter { it.vodPic.isNotBlank() || it.vodId > 0 }
    }

    fun loadCategory(typeId: Int, page: Int = 1, append: Boolean = false, sort: String = categorySort) {
        scope.launch {
            if (append) loadingMore = true else { loading = true; error = null }
            runCatching {
                val hasExtFilter = categoryArea.isNotBlank() || categoryYear.isNotBlank() || categoryLang.isNotBlank() || categoryClass.isNotBlank()
                val res = if (hasExtFilter || sort != "new") {
                    api.getVodExtendListRaw(typeId = typeId, mid = 1, page = page, limit = 30, className = categoryClass, sort = sort.takeIf { it != "new" } ?: "", area = categoryArea, year = categoryYear, lang = categoryLang)
                } else {
                    api.getClassify(typeId = typeId, page = page, limit = 30)
                }
                val list = parseList(res)
                val merged = if (append) (categoryItems + list).distinctBy { it.vodId } else list
                categoryItems = merged
                categoryPage = page
                val pagecount = res.get("pagecount")?.takeIf { !it.isJsonNull }?.asInt ?: if (list.size < 30) page else page + 1
                val hasMore = page < pagecount && list.isNotEmpty()
                categoryHasMore = hasMore
                val cacheKey = "${typeId}|$sort|$categoryClass|$categoryArea|$categoryYear|$categoryLang"
                HomeSectionCache.categories[cacheKey] = CategoryCacheEntry(merged, page, hasMore)
            }.onFailure { if (!append) error = it.message }
            loading = false
            loadingMore = false
        }
    }

    LaunchedEffect(Unit) {
        if (HomeSectionCache.bootstrapped) {
            categories = HomeSectionCache.topCategories
            banners = HomeSectionCache.banners
            noticeText = HomeSectionCache.noticeText
            liveEnabled = HomeSectionCache.liveEnabled
            return@LaunchedEffect
        }
        runCatching { api.getTypes(mid = 1) }.onSuccess { res ->
            val list = res.data.orEmpty().ifEmpty { res.list.orEmpty() }
            categories = list.filter { c -> c.typeId > 0 }
            HomeSectionCache.topCategories = categories
        }
        launch {
            runCatching { api.getModuleConfig() }.onSuccess { obj ->
                val source = when {
                    obj.has("modules") && obj.get("modules").isJsonObject -> obj.getAsJsonObject("modules")
                    obj.has("data") && obj.get("data").isJsonObject -> {
                        val d = obj.getAsJsonObject("data")
                        if (d.has("modules") && d.get("modules").isJsonObject) d.getAsJsonObject("modules") else d
                    }
                    else -> obj
                }
                val v = source.get("live")
                liveEnabled = when {
                    v == null || v.isJsonNull -> false
                    v.isJsonPrimitive && v.asJsonPrimitive.isBoolean -> v.asBoolean
                    v.isJsonPrimitive && v.asJsonPrimitive.isNumber -> v.asInt != 0
                    v.isJsonPrimitive -> v.asString.equals("true", true) || v.asString == "1"
                    else -> false
                }
                HomeSectionCache.liveEnabled = liveEnabled
            }
        }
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
                HomeSectionCache.noticeText = noticeText
            }
        }
        launch {
            val bannerItems = runCatching { api.getBanners(limit = 6) }.map { parseBanners(it) }.getOrDefault(emptyList())
            if (bannerItems.isNotEmpty()) {
                banners = bannerItems
            } else {
                // 兜底：对齐 maccms10-app，从分类列表取推荐位(vod_level==9)
                runCatching { api.getClassify(typeId = 0, page = 1, limit = 50) }.onSuccess { recRes ->
                    val arr = when {
                        recRes.has("data") && recRes.get("data").isJsonArray -> recRes.getAsJsonArray("data")
                        recRes.has("list") && recRes.get("list").isJsonArray -> recRes.getAsJsonArray("list")
                        recRes.has("data") && recRes.get("data").isJsonObject && recRes.getAsJsonObject("data").has("list") -> recRes.getAsJsonObject("data").getAsJsonArray("list")
                        else -> com.google.gson.JsonArray()
                    }
                    val fallback = arr.mapNotNull { el ->
                        runCatching {
                            val o = el.asJsonObject
                            val level = o.get("vod_level")?.takeIf { !it.isJsonNull }?.asString?.toIntOrNull() ?: 0
                            if (level != 9) return@runCatching null
                            val id = o.get("vod_id")?.takeIf { !it.isJsonNull }?.asInt ?: 0
                            val name = o.get("vod_name")?.takeIf { !it.isJsonNull }?.asString ?: ""
                            val pic = listOf("vod_pic_slide", "vod_pic", "image_url", "pic").firstNotNullOfOrNull { k -> o.get(k)?.takeIf { !it.isJsonNull }?.asString?.trim()?.takeIf { it.isNotEmpty() } }.orEmpty()
                            if (id <= 0) null else VideoItem(vodId = id, vodName = name, vodPic = pic)
                        }.getOrNull()
                    }.take(6)
                    if (fallback.isNotEmpty()) banners = fallback
                }
            }
            HomeSectionCache.banners = banners
        }
        HomeSectionCache.bootstrapped = true
    }

    LaunchedEffect(selectedTypeId) {
        if (selectedTypeId != 0) {
            val key = "${selectedTypeId}|new"
            val cached = HomeSectionCache.categories[key]
            if (cached != null && cached.items.isNotEmpty()) {
                categorySort = "new"
                categoryItems = cached.items
                categoryPage = cached.page
                categoryHasMore = cached.hasMore
                loading = false
                error = null
            } else {
                categoryItems = emptyList()
                categoryPage = 1
                categoryHasMore = true
                categorySort = "new"
                loadCategory(selectedTypeId, page = 1, append = false, sort = "new")
            }
        }
    }

    val tabs = listOf(CategoryItem(typeId = 0, typeName = "推荐")) + categories
    val topCategories = categories.filter { it.typePid == 0 }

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
                        AppIcon("info_outline_rounded", contentDescription = null, tint = MaterialTheme.colorScheme.primary, size = 16.sp)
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
                    val avatar = user?.avatar?.trim().orEmpty()
                    if (avatar.isNotBlank()) {
                        AsyncImage(model = ApiClient.resolveUrl(avatar), contentDescription = "头像", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    } else {
                        AppIcon("person_outline_rounded", contentDescription = "我的", tint = MaterialTheme.colorScheme.onSurfaceVariant, size = 18.sp)
                    }
                }

                Surface(
                    modifier = Modifier.weight(1f).clickable { onOpenSearch() },
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp
                ) {
                    Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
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
                if (liveEnabled) {
                    Box(modifier = Modifier.size(34.dp).clickable { onOpenLive() }, contentAlignment = Alignment.Center) {
                        AppIcon("live_tv_rounded", contentDescription = "直播", tint = MaterialTheme.colorScheme.onSurface, size = 26.sp)
                    }
                    Spacer(Modifier.width(12.dp))
                }
                Box(modifier = Modifier.size(34.dp).clickable { onOpenSchedule() }, contentAlignment = Alignment.Center) {
                    AppIcon("calendar_month", contentDescription = "排期", tint = MaterialTheme.colorScheme.onSurface, size = 26.sp)
                }
            }

            // 分类Tab（推荐 + 分类）- 左对齐
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEachIndexed { index, tab ->
                    val selected = tab.typeId == selectedTypeId
                    Column(
                        modifier = Modifier.padding(end = 20.dp).clickable {
                            selectedTypeId = tab.typeId
                            if (tab.typeId != 0) {
                                categorySort = "new"; categoryArea = ""; categoryYear = ""; categoryLang = ""; categoryClass = ""; categoryExtendOptions = emptyMap()
                                scope.launch {
                                    runCatching { api.getVodExtends(typeId = tab.typeId, mid = 1) }.onSuccess { res ->
                                        val data = if (res.has("data") && res.get("data").isJsonObject) res.getAsJsonObject("data") else res
                                        fun arr(key: String): List<String> {
                                            val a = data.get(key)
                                            return when {
                                                a == null || a.isJsonNull -> emptyList()
                                                a.isJsonArray -> a.asJsonArray.mapNotNull { it.takeIf { e -> !e.isJsonNull }?.asString?.trim() }.filter { it.isNotBlank() }
                                                else -> emptyList()
                                            }
                                        }
                                        categoryExtendOptions = mapOf("class" to arr("class"), "area" to arr("area"), "year" to arr("year"), "lang" to arr("lang")).filterValues { it.isNotEmpty() }
                                    }
                                }
                            }
                        },
                        horizontalAlignment = Alignment.Start
                    ) {
                        Text(
                            tab.typeName,
                            fontSize = if (selected) 18.sp else 16.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
                        )
                        Spacer(Modifier.height(6.dp))
                        Box(
                            Modifier.height(3.dp).width(22.dp).clip(RoundedCornerShape(8.dp))
                                .background(if (selected) Color(0xFF00B0F0) else Color.Transparent)
                        )
                    }
                }
            }

            when {
                selectedTypeId != 0 && loading && categoryItems.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                selectedTypeId != 0 && error != null && categoryItems.isEmpty() -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(error ?: "加载失败")
                            Spacer(Modifier.height(8.dp))
                            Button(onClick = { loadCategory(selectedTypeId) }) { Text("重试") }
                        }
                    }
                }
                selectedTypeId == 0 -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 16.dp)
                    ) {
                        // 对齐 maccms10-app: 自定义广告 position=2 (首页轮播上方)
                        item {
                            CustomAdWidget(position = 2, height = 180, marginStart = 8, marginEnd = 8, marginTop = 8, marginBottom = 0)
                        }
                        // Banner（对齐 maccms10-app: padding 8, height 200, radius 8）
                        item {
                            if (banners.isNotEmpty()) {
                                val pagerState = rememberPagerState(pageCount = { banners.size })
                                Box(modifier = Modifier.padding(8.dp)) {
                                    HorizontalPager(
                                        state = pagerState,
                                        beyondViewportPageCount = 0,
                                        key = { index -> "banner_${banners.getOrNull(index)?.vodId ?: index}_${index}" }
                                    ) { page ->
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
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .align(Alignment.BottomStart)
                                                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.35f))))
                                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                                            ) {
                                                Text(
                                                    b.vodName,
                                                    color = Color.White,
                                                    fontSize = 16.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                    if (banners.size > 1) {
                                        Row(
                                            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 12.dp, bottom = 10.dp),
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
                            } else {
                                Box(
                                    modifier = Modifier
                                        .padding(8.dp)
                                        .fillMaxWidth()
                                        .height(200.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (loading) {
                                        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                                    }
                                }
                            }
                        }
                        // 对齐 maccms10-app: 自定义广告 position=0 / position=1
                        item { CustomAdWidget(position = 0, height = 90) }
                        item { CustomAdWidget(position = 1, height = 70) }

                        // 分类模块（对齐 maccms10-app：每个顶级分类一个模块；电影前插入热播）
                        topCategories.forEach { cat ->
                            if (cat.typeName.contains("电影")) {
                                item(key = "hot-section") {
                                    CategorySection(
                                        title = "热播",
                                        typeId = -1,
                                        onItemTap = onOpenVideo,
                                        onMoreTap = { selectedTypeId = cat.typeId }
                                    )
                                }
                                item(key = "hot-ad-${cat.typeId}") {
                                    BannerAdView(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp).height(60.dp).clip(RoundedCornerShape(8.dp)))
                                }
                            }
                            item(key = "section-${cat.typeId}") {
                                CategorySection(
                                    title = cat.typeName,
                                    typeId = cat.typeId,
                                    onItemTap = onOpenVideo,
                                    onMoreTap = { selectedTypeId = cat.typeId }
                                )
                            }
                            item(key = "ad-${cat.typeId}") {
                                BannerAdView(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp).height(60.dp).clip(RoundedCornerShape(8.dp)))
                            }
                        }

                        if (topCategories.isEmpty()) {
                            item {
                                CategorySection(
                                    title = "热门推荐",
                                    typeId = -1,
                                    onItemTap = onOpenVideo,
                                    onMoreTap = onOpenRanking
                                )
                            }
                        }
                    }
                }
                else -> {
                    Column(Modifier.fillMaxSize()) {
                        // 分类排序筛选（对齐 maccms10-app）
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf("最新" to "new", "最热" to "hits", "评分" to "score").forEach { (label, key) ->
                                val sel = categorySort == key
                                Box(
                                    Modifier
                                        .padding(end = 14.dp, bottom = 4.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (sel) Color(0xFFEAF2FF) else Color.Transparent)
                                        .clickable {
                                            if (categorySort != key) {
                                                categorySort = key
                                                val cacheKey = "${selectedTypeId}|$key"
                                                val cached = HomeSectionCache.categories[cacheKey]
                                                if (cached != null && cached.items.isNotEmpty()) {
                                                    categoryItems = cached.items
                                                    categoryPage = cached.page
                                                    categoryHasMore = cached.hasMore
                                                } else {
                                                    categoryItems = emptyList()
                                                    categoryPage = 1
                                                    categoryHasMore = true
                                                    loadCategory(selectedTypeId, page = 1, append = false, sort = key)
                                                }
                                            }
                                        }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text(label, fontSize = 14.sp, color = if (sel) Color(0xFF2F7BFF) else Color(0xFF333333))
                                }
                            }
                        }

                        val catGridState = rememberLazyGridState()
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(3),
                            state = catGridState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 100.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            gridItems(categoryItems, key = { "cat-${it.vodId}" }) { item ->
                                VideoGridCard(item = item, onClick = { onOpenVideo(item.vodId) })
                            }
                            if (categoryItems.isEmpty() && !loading) {
                                item(span = { GridItemSpan(maxLineSpan) }) {
                                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                        Text("该分类暂无内容", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                LaunchedEffect(categoryItems.size, categoryHasMore, loadingMore, loading) {
                                    val last = catGridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                                    if (categoryHasMore && !loadingMore && !loading && categoryItems.isNotEmpty() && last >= categoryItems.size - 6) {
                                        loadCategory(selectedTypeId, page = categoryPage + 1, append = true, sort = categorySort)
                                    }
                                }
                                if (loadingMore) {
                                    Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                                    }
                                } else {
                                    Spacer(Modifier.height(8.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        // 视频页面右下角「一起看」入口（小按钮）
        Surface(
            onClick = onOpenWatchTogether,
            shape = CircleShape,
            color = Color(0xFFFF6A88),
            shadowElevation = 6.dp,
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 20.dp).size(52.dp)
        ) {
            Column(modifier = Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                AppIcon("group_rounded", contentDescription = "一起看", tint = Color.White, size = 18.sp)
                Text("一起看", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

private data class CategoryCacheEntry(val items: List<VideoItem>, val page: Int, val hasMore: Boolean)
private object HomeSectionCache {
    val sections = mutableMapOf<Int, List<VideoItem>>()
    val categories = mutableMapOf<String, CategoryCacheEntry>() // key: typeId|sort
    var banners: List<VideoItem> = emptyList()
    var noticeText: String = ""
    var topCategories: List<CategoryItem> = emptyList()
    var liveEnabled: Boolean = false
    var bootstrapped: Boolean = false
}

@Composable
private fun CategorySection(
    title: String,
    typeId: Int,
    onItemTap: (Int) -> Unit,
    onMoreTap: () -> Unit,
) {
    val api = remember { ApiClient.api }
    val gson = remember { Gson() }
    val cached = HomeSectionCache.sections[typeId]
    var videos by remember(typeId) { mutableStateOf<List<VideoItem>>(cached ?: emptyList()) }
    var loading by remember(typeId) { mutableStateOf(cached.isNullOrEmpty()) }
    var error by remember(typeId) { mutableStateOf<String?>(null) }

    fun parseList(obj: com.google.gson.JsonObject): List<VideoItem> {
        val arr = when {
            obj.has("data") && obj.get("data").isJsonArray -> obj.getAsJsonArray("data")
            obj.has("list") && obj.get("list").isJsonArray -> obj.getAsJsonArray("list")
            obj.has("data") && obj.get("data").isJsonObject && obj.getAsJsonObject("data").has("list") -> obj.getAsJsonObject("data").getAsJsonArray("list")
            else -> com.google.gson.JsonArray()
        }
        return arr.mapNotNull { runCatching { gson.fromJson(it, VideoItem::class.java) }.getOrNull() }.filter { it.vodId > 0 }
    }

    LaunchedEffect(typeId) {
        if (!HomeSectionCache.sections[typeId].isNullOrEmpty()) {
            videos = HomeSectionCache.sections[typeId].orEmpty()
            loading = false
            return@LaunchedEffect
        }
        loading = true; error = null
        runCatching {
            if (typeId == -1) parseList(api.getHot(limit = 12)) else parseList(api.getClassify(typeId = typeId, page = 1, limit = 6))
        }.onSuccess {
            videos = it
            HomeSectionCache.sections[typeId] = it
            loading = false
        }.onFailure { error = it.message; loading = false }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        // 标题栏（对齐 ClassifyModule）
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = TextStyle(
                        brush = Brush.horizontalGradient(
                            listOf(Color(0xFF00B0F0), Color(0xFF4F8CFF), Color(0xFF7A5CFF))
                        ),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
                Box(
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .width(18.dp)
                        .height(2.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xFF00B0F0).copy(alpha = 0.6f), Color(0xFF00B0F0).copy(alpha = 0f))
                            )
                        )
                )
            }
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF00B0F0))
                    .clickable { onMoreTap() },
                contentAlignment = Alignment.Center
            ) {
                AppIcon("chevron_right_rounded", contentDescription = "更多", tint = Color.White, size = 20.sp)
            }
        }

        when {
            loading -> Box(Modifier.fillMaxWidth().height(180.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(strokeWidth = 2.dp, color = Color(0xFF00B0F0)) }
            error != null -> Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) { Text("加载失败", color = MaterialTheme.colorScheme.error) }
            videos.isEmpty() -> Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) { Text("暂无数据") }
            else -> {
                val rows = videos.take(6).chunked(3)
                Column(modifier = Modifier.padding(horizontal = 10.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    rows.forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            row.forEach { item ->
                                Box(modifier = Modifier.weight(1f)) {
                                    CategoryVideoCard(item = item, onClick = { onItemTap(item.vodId) })
                                }
                            }
                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryVideoCard(item: VideoItem, onClick: () -> Unit) {
    Column(modifier = Modifier.clickable(onClick = onClick)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.72f)
                .clip(RoundedCornerShape(8.dp))
        ) {
            AsyncImage(
                model = ApiClient.resolveUrl(item.vodPic),
                contentDescription = item.vodName,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            if (item.vodRemarks.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(6.dp)
                        .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = item.vodRemarks,
                        color = Color.White,
                        fontWeight = FontWeight.Medium,
                        fontSize = 10.sp,
                        maxLines = 1
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = item.vodName,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium
        )
        if (item.vodArea.isNotBlank() || item.vodYear.isNotBlank()) {
            Text(
                text = listOf(item.vodArea, item.vodYear).filter { it.isNotBlank() }.joinToString("·"),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun VideoGridCard(item: VideoItem, onClick: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.72f)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            AsyncImage(
                model = ApiClient.resolveUrl(item.vodPic),
                contentDescription = item.vodName,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            if (item.vodRemarks.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(item.vodRemarks, color = Color.White, fontSize = 10.sp, maxLines = 1)
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(item.vodName, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        val sub = item.vodArea.ifBlank { item.vodYear }.ifBlank { item.vodRemarks }
        if (sub.isNotBlank()) Text(sub, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
