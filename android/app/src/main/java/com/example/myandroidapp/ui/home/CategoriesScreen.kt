package com.example.myandroidapp.ui.home

import com.example.myandroidapp.ui.icon.AppIcon
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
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
import com.example.myandroidapp.data.model.CategoryItem
import com.example.myandroidapp.data.model.VideoItem
import com.google.gson.Gson
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoriesScreen(
    onBack: () -> Unit,
    onOpenVideo: (Int) -> Unit,
    onOpenDrama: (Int) -> Unit = onOpenVideo,
) {
    val api = remember { ApiClient.api }
    val gson = remember { Gson() }
    val scope = rememberCoroutineScope()

    var types by remember { mutableStateOf<List<CategoryItem>>(emptyList()) }
    var selected by remember { mutableStateOf<CategoryItem?>(null) }
    var items by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var page by remember { mutableIntStateOf(1) }
    var pages by remember { mutableIntStateOf(1) }
    var loadingTypes by remember { mutableStateOf(true) }
    var loading by remember { mutableStateOf(false) }
    var loadingMore by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    var extendOptions by remember { mutableStateOf<Map<String, List<String>>>(emptyMap()) }
    var selectedArea by remember { mutableStateOf("全部") }
    var selectedLang by remember { mutableStateOf("全部") }
    var selectedYear by remember { mutableStateOf("全部") }
    var selectedClass by remember { mutableStateOf("全部") }
    var selectedSort by remember { mutableStateOf("new") }

    val gridState = rememberLazyGridState()

    fun parseList(obj: com.google.gson.JsonObject): Pair<List<VideoItem>, Int> {
        val arr = when {
            obj.has("list") && obj.get("list").isJsonArray -> obj.getAsJsonArray("list")
            obj.has("data") && obj.get("data").isJsonArray -> obj.getAsJsonArray("data")
            obj.has("data") && obj.get("data").isJsonObject && obj.getAsJsonObject("data").has("list") -> obj.getAsJsonObject("data").getAsJsonArray("list")
            else -> com.google.gson.JsonArray()
        }
        val list = arr.mapNotNull { runCatching { gson.fromJson(it, VideoItem::class.java) }.getOrNull() }.filter { it.vodId > 0 }
        val pc = obj.get("pagecount")?.takeIf { !it.isJsonNull }?.asInt
            ?: obj.get("data")?.takeIf { it.isJsonObject }?.asJsonObject?.get("pagecount")?.takeIf { !it.isJsonNull }?.asInt
            ?: 1
        return list to pc
    }

    fun fetchExtends(typeId: Int, isDrama: Boolean) {
        if (isDrama) { extendOptions = emptyMap(); return }
        scope.launch {
            runCatching { api.getVodExtends(typeId = typeId, mid = 1) }
                .onSuccess { obj ->
                    val data = if (obj.has("data") && obj.get("data").isJsonObject) obj.getAsJsonObject("data") else obj
                    val keys = listOf("area", "lang", "year", "class")
                    extendOptions = keys.associateWith { k ->
                        val v = data.get(k)
                        when {
                            v == null || v.isJsonNull -> emptyList()
                            v.isJsonArray -> v.asJsonArray.mapNotNull { el -> if (el.isJsonPrimitive) el.asString else null }.filter { it.isNotBlank() }
                            v.isJsonPrimitive -> v.asString.split(",").map { it.trim() }.filter { it.isNotBlank() }
                            else -> emptyList()
                        }
                    }.filterValues { it.isNotEmpty() }
                }
                .onFailure { extendOptions = emptyMap() }
        }
    }

    fun fetch(typeId: Int, targetPage: Int, isDrama: Boolean, reset: Boolean) {
        scope.launch {
            if (reset) { loading = true; error = null } else { loadingMore = true }
            runCatching {
                if (isDrama) {
                    val res = api.getDramaList(typeId = typeId, page = targetPage, limit = 18)
                    val list = res.list
                    val pc = if (res.pagecount > 0) res.pagecount else 1
                    list to pc
                } else {
                    val res = api.getVodExtendList(
                        typeId = typeId,
                        mid = 1,
                        page = targetPage,
                        limit = 18,
                        className = selectedClass.takeIf { it != "全部" } ?: "",
                        sort = selectedSort.takeIf { it != "new" } ?: "",
                        area = selectedArea.takeIf { it != "全部" } ?: "",
                        year = selectedYear.takeIf { it != "全部" } ?: "",
                        lang = selectedLang.takeIf { it != "全部" } ?: "",
                    )
                    // getVodExtendList returns DramaListResponse (list/total/pagecount)
                    res.list to (if (res.pagecount > 0) res.pagecount else 1)
                }
            }.onSuccess { (list, pc) ->
                items = if (reset) list else (items + list).distinctBy { it.vodId }
                page = targetPage
                pages = pc
                loading = false
                loadingMore = false
                error = null
            }.onFailure {
                error = it.message
                loading = false
                loadingMore = false
            }
        }
    }

    fun selectType(type: CategoryItem) {
        if (selected?.typeId == type.typeId && selected?.typeMid == type.typeMid) return
        selected = type
        selectedArea = "全部"; selectedLang = "全部"; selectedYear = "全部"; selectedClass = "全部"; selectedSort = "new"
        extendOptions = emptyMap()
        items = emptyList(); page = 1; pages = 1
        val isDrama = type.typeMid == 13
        scope.launch {
            loading = true; error = null
            runCatching {
                if (isDrama) {
                    val res = api.getDramaList(typeId = type.typeId, page = 1, limit = 18)
                    res.list to (if (res.pagecount > 0) res.pagecount else 1)
                } else {
                    val res = api.getVodExtendList(typeId = type.typeId, mid = 1, page = 1, limit = 18)
                    res.list to (if (res.pagecount > 0) res.pagecount else 1)
                }
            }.onSuccess { (list, pc) ->
                items = list; page = 1; pages = pc; loading = false; error = null
            }.onFailure { error = it.message; loading = false }
        }
        fetchExtends(type.typeId, isDrama)
    }

    fun reload(reset: Boolean = true) {
        val t = selected ?: return
        val isDrama = t.typeMid == 13
        val target = if (reset) 1 else page + 1
        if (!reset && target > pages) return
        fetch(t.typeId, target, isDrama, reset)
    }

    LaunchedEffect(Unit) {
        runCatching {
            val t1 = api.getTypes(mid = 1).data.orEmpty()
            val t13 = api.getTypes(mid = 13).data.orEmpty()
            (t1 + t13).filter { it.typeId > 0 }
        }.onSuccess { list ->
            types = list
            loadingTypes = false
            list.firstOrNull()?.let { selectType(it) }
            if (list.isEmpty()) { loading = false }
        }.onFailure {
            error = it.message
            loadingTypes = false
            loading = false
        }
    }

    val shouldLoadMore by remember { derivedStateOf {
        val last = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
        items.isNotEmpty() && last >= items.size - 6
    } }
    LaunchedEffect(shouldLoadMore, loading, loadingMore) {
        val t = selected ?: return@LaunchedEffect
        if (shouldLoadMore && !loading && !loadingMore && page < pages) {
            fetch(t.typeId, page + 1, t.typeMid == 13, false)
        }
    }

    val isDramaSelected = selected?.typeMid == 13

    Scaffold(
        containerColor = Color.Transparent,
        topBar = { TopAppBar(title = { Text("分类") }, navigationIcon = { IconButton(onClick = onBack) { AppIcon("arrow_back_rounded", contentDescription = "返回") } }) }
    ) { inner ->
        Column(Modifier.fillMaxSize().padding(inner)) {
            if (loadingTypes) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                return@Column
            }
            if (error != null && items.isEmpty() && types.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(error ?: "加载失败") }
                return@Column
            }

            // 类型选择（对齐 maccms10-app：横向可选分类）
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp)) {
                types.forEach { t ->
                    val sel = selected?.typeId == t.typeId && selected?.typeMid == t.typeMid
                    Box(
                        Modifier.padding(end = 8.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (sel) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surface.copy(alpha = 0.7f))
                            .clickable { selectType(t) }
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                    ) {
                        Text(
                            t.typeName,
                            fontSize = 14.sp,
                            fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
                        )
                    }
                }
            }

            // 筛选
            if (extendOptions["class"].orEmpty().isNotEmpty()) {
                FilterRowCats(options = listOf("全部") + extendOptions["class"].orEmpty(), selected = selectedClass) { selectedClass = it; reload(true) }
            }
            if (extendOptions["area"].orEmpty().isNotEmpty()) {
                FilterRowCats(options = listOf("全部") + extendOptions["area"].orEmpty(), selected = selectedArea) { selectedArea = it; reload(true) }
            }
            if (extendOptions["year"].orEmpty().isNotEmpty()) {
                FilterRowCats(options = listOf("全部") + extendOptions["year"].orEmpty(), selected = selectedYear) { selectedYear = it; reload(true) }
            }
            if (extendOptions["lang"].orEmpty().isNotEmpty()) {
                FilterRowCats(options = listOf("全部") + extendOptions["lang"].orEmpty(), selected = selectedLang) { selectedLang = it; reload(true) }
            }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                listOf("最新" to "new", "最热" to "hits", "评分" to "score").forEach { (label, key) ->
                    val sel = selectedSort == key
                    FilterChipCat(label = label, selected = sel) { selectedSort = key; reload(true) }
                }
            }

            when {
                loading && items.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                error != null && items.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) { Text(error ?: "加载失败"); Spacer(Modifier.height(8.dp)); Button(onClick = { reload(true) }) { Text("重试") } }
                }
                items.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("暂无内容") }
                else -> {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        state = gridState,
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(items, key = { "${selected?.typeMid}-${it.vodId}" }) { item ->
                            CategoryGridCard(item = item, onClick = {
                                if (isDramaSelected) onOpenDrama(item.vodId) else onOpenVideo(item.vodId)
                            })
                        }
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            LaunchedEffect(items.size, page, pages, loadingMore, loading) {
                                val last = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                                if (!loading && !loadingMore && page < pages && items.isNotEmpty() && last >= items.size - 6) {
                                    val t = selected ?: return@LaunchedEffect
                                    fetch(t.typeId, page + 1, t.typeMid == 13, false)
                                }
                            }
                            if (loadingMore) {
                                Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(modifier = Modifier.size(24.dp)) }
                            } else {
                                Spacer(Modifier.height(8.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterRowCats(options: List<String>, selected: String, onSelect: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 2.dp)) {
        options.forEach { t -> FilterChipCat(label = t, selected = selected == t) { onSelect(t) } }
    }
}

@Composable
private fun FilterChipCat(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.padding(end = 14.dp, bottom = 8.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) Color(0xFFEAF2FF) else Color.Transparent)
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(label, fontSize = 14.sp, color = if (selected) Color(0xFF2F7BFF) else Color(0xFF333333))
    }
}

@Composable
private fun CategoryGridCard(item: VideoItem, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Box(Modifier.fillMaxWidth().aspectRatio(0.72f).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
            AsyncImage(model = ApiClient.resolveUrl(item.vodPic), contentDescription = item.vodName, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            if (item.vodRemarks.isNotBlank()) {
                Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f))))) {
                    Text(item.vodRemarks, color = Color.White, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp), maxLines = 1)
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(item.vodName, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        val sub = item.vodArea.ifBlank { item.vodYear }
        if (sub.isNotBlank()) Text(sub, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
