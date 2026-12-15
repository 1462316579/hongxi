package com.example.myandroidapp.ui.reading

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.statusBarsPadding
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
import com.example.myandroidapp.data.api.MaccmsApi
import com.example.myandroidapp.data.model.CategoryItem
import com.example.myandroidapp.data.model.DramaListResponse
import com.example.myandroidapp.data.repository.BookItem
import com.example.myandroidapp.data.repository.ReadingRepository
import com.example.myandroidapp.ui.icon.AppIcon
import com.google.gson.JsonObject
import kotlinx.coroutines.launch

private fun parseExtends(obj: JsonObject): Map<String, List<String>> {
    val data = if (obj.has("data") && obj.get("data").isJsonObject) obj.getAsJsonObject("data") else obj
    val keys = listOf("area", "lang", "year", "class")
    return keys.associate { k ->
        val v = data.get(k)
        val list = when {
            v == null || v.isJsonNull -> emptyList<String>()
            v.isJsonArray -> v.asJsonArray.mapNotNull { el ->
                if (el.isJsonPrimitive) el.asString else null
            }.filter { it.isNotBlank() }
            v.isJsonPrimitive -> v.asString.split(",").map { it.trim() }.filter { it.isNotBlank() }
            else -> emptyList()
        }
        k to list
    }
}

@Composable
fun ModuleContentList(
    title: String,
    mid: Int,
    onItemTap: (Int, String, String) -> Unit,
    onOpenSearch: () -> Unit,
) {
    val api: MaccmsApi = ApiClient.api
    val repo = remember { ReadingRepository() }
    val scope = rememberCoroutineScope()

    var categories by remember { mutableStateOf<List<CategoryItem>>(emptyList()) }
    var category by remember { mutableIntStateOf(0) }
    var items by remember { mutableStateOf<List<BookItem>>(emptyList()) }
    var page by remember { mutableIntStateOf(1) }
    var total by remember { mutableIntStateOf(0) }
    var hasMore by remember { mutableStateOf(true) }
    var loading by remember { mutableStateOf(true) }
    var loadingMore by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var extendsOptions by remember { mutableStateOf<Map<String, List<String>>>(emptyMap()) }
    var classSelected by remember { mutableStateOf<String?>(null) }
    var areaSelected by remember { mutableStateOf<String?>(null) }
    var yearSelected by remember { mutableStateOf<String?>(null) }
    var langSelected by remember { mutableStateOf<String?>(null) }
    var sortSelected by remember { mutableStateOf("new") }

    val showExtendAreaLangYear = mid != 12 && mid != 2
    val classOptions = extendsOptions["class"].orEmpty()
    val areaOptions = if (showExtendAreaLangYear) extendsOptions["area"].orEmpty() else emptyList()
    val yearOptions = if (showExtendAreaLangYear) extendsOptions["year"].orEmpty() else emptyList()
    val langOptions = if (showExtendAreaLangYear) extendsOptions["lang"].orEmpty() else emptyList()

    // 小说/漫画不需要排序选项（按 maccms10-app 页面要求）
    val sortOptions: List<Pair<String, String>> = emptyList()
    val chipList = listOf(0 to "推荐") + categories.map { it.typeId to it.typeName }

    fun loadExtends(id: Int) {
        if (id <= 0) { extendsOptions = emptyMap(); return }
        scope.launch {
            runCatching { api.getVodExtends(typeId = id, mid = mid) }
                .onSuccess { obj -> extendsOptions = parseExtends(obj) }
                .onFailure { }
        }
    }

    suspend fun fetchPage(target: Int): Pair<List<BookItem>, Int> {
        val cls = classSelected ?: ""
        val area = areaSelected ?: ""
        val year = yearSelected ?: ""
        val lang = langSelected ?: ""
        val useExtend = category > 0 && (cls.isNotBlank() || area.isNotBlank() || year.isNotBlank() || lang.isNotBlank() || sortSelected != "new")
        if (useExtend) {
            val res: DramaListResponse = api.getVodExtendList(
                typeId = category, mid = mid, page = target, limit = 20,
                className = cls, sort = sortSelected
            )
            val list = res.list.map { v ->
                BookItem(id = v.vodId, name = v.vodName, pic = v.vodPic, remarks = v.vodRemarks, score = v.vodScore)
            }
            val pageCount = when {
                res.pagecount > 0 -> res.pagecount
                res.total > 0 -> ((res.total + 19) / 20)
                else -> if (list.size >= 20) target + 1 else target
            }
            return list to pageCount
        }
        return if (mid == 2) {
            val (list, t) = repo.fetchNovelList(typeId = category, keyword = "", page = target)
            list to t
        } else {
            val (list, t) = repo.fetchComicList(typeId = category, keyword = "", page = target)
            list to t
        }
    }

    fun load(refresh: Boolean) {
        if (loadingMore) return
        val target = if (refresh) 1 else page + 1
        if (!refresh && !hasMore) return
        scope.launch {
            if (refresh) { loading = true; error = null } else { loadingMore = true }
            try {
                val (list, t) = fetchPage(target)
                items = if (refresh) list else (items + list).distinctBy { it.id }
                total = t
                page = target
                hasMore = page < t && list.isNotEmpty()
                loading = false
                loadingMore = false
                error = null
            } catch (e: Exception) {
                loading = false
                loadingMore = false
                error = e.message
            }
        }
    }

    fun selectCategory(id: Int) {
        if (category == id) return
        category = id
        classSelected = null
        areaSelected = null
        yearSelected = null
        langSelected = null
        sortSelected = "new"
        extendsOptions = emptyMap()
        page = 1
        hasMore = true
        items = emptyList()
        load(true)
        if (id > 0) loadExtends(id)
    }

    LaunchedEffect(Unit) {
        val cats = runCatching { api.getTypes(mid = mid) }.getOrNull()?.let { res ->
            res.data.orEmpty().ifEmpty { res.list.orEmpty() }
        }.orEmpty().filter { c -> c.typeId > 0 }
        val finalCats = if (cats.isNotEmpty()) cats else runCatching { api.getTypes(mid = 0) }.getOrNull()?.let { res ->
            res.data.orEmpty().ifEmpty { res.list.orEmpty() }
        }.orEmpty().filter { c -> c.typeId > 0 }
        categories = finalCats
        load(true)
    }

    val listState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
    val shouldLoadMore by remember { derivedStateOf {
        val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
        items.isNotEmpty() && last >= items.size - 6
    } }
    LaunchedEffect(shouldLoadMore, loading, loadingMore, hasMore) {
        if (shouldLoadMore && !loading && !loadingMore && hasMore) load(false)
    }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        // 搜索入口（对齐 module_content_list.dart）
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .height(40.dp)
                    .weight(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFFF2F3F5))
                    .clickable { onOpenSearch() }
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppIcon("search_rounded", null, tint = Color(0xFF8A8F98), size = 20.sp)
                    Spacer(Modifier.width(8.dp))
                    Text("搜索${title}", style = MaterialTheme.typography.bodyMedium, color = Color(0xFF9AA0A6), fontSize = 14.sp)
                }
            }
        }

        // 分类 chips
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp)
        ) {
            chipList.forEach { (id, name) ->
                val selected = category == id
                Text(
                    name,
                    fontSize = 16.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                    color = if (selected) Color(0xFF1F1F1F) else Color(0xFF8A8F98),
                    modifier = Modifier.padding(end = 18.dp).clickable { selectCategory(id) }
                )
            }
        }

        // 扩展筛选（对齐 module_content_list.dart）
        if (classOptions.isNotEmpty() || areaOptions.isNotEmpty() || yearOptions.isNotEmpty() || langOptions.isNotEmpty() || true) {
            Column(Modifier.fillMaxWidth().padding(start = 16.dp, top = 2.dp, bottom = 4.dp)) {
                if (classOptions.isNotEmpty()) {
                    FilterRow(options = listOf("全部") + classOptions, selected = classSelected ?: "全部") { t ->
                        classSelected = if (t == "全部") null else t; page = 1; hasMore = true; load(true)
                    }
                }
                if (areaOptions.isNotEmpty()) {
                    FilterRow(options = listOf("全部") + areaOptions, selected = areaSelected ?: "全部") { t ->
                        areaSelected = if (t == "全部") null else t; page = 1; hasMore = true; load(true)
                    }
                }
                if (yearOptions.isNotEmpty()) {
                    FilterRow(options = listOf("全部") + yearOptions, selected = yearSelected ?: "全部") { t ->
                        yearSelected = if (t == "全部") null else t; page = 1; hasMore = true; load(true)
                    }
                }
                if (langOptions.isNotEmpty()) {
                    FilterRow(options = listOf("全部") + langOptions, selected = langSelected ?: "全部") { t ->
                        langSelected = if (t == "全部") null else t; page = 1; hasMore = true; load(true)
                    }
                }
                // 排序行
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 10.dp)
                ) {
                    sortOptions.forEach { (label, key) ->
                        val selected = sortSelected == key
                        FilterTag(text = label, selected = selected) { sortSelected = key; page = 1; hasMore = true; load(true) }
                    }
                }
            }
        }

        when {
            loading && items.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            error != null && items.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(error ?: "加载失败")
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = { load(true) }) { Text("重试") }
                }
            }
            items.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("暂无${title}数据") }
            else -> {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    state = listState,
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(items, key = { it.id }) { item ->
                        BookModuleCard(
                            item = item,
                            onClick = { onItemTap(item.id, item.name, item.pic) }
                        )
                    }
                    item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                        LaunchedEffect(items.size, hasMore, loadingMore, loading) {
                            if (hasMore && !loadingMore && !loading) {
                                // footer visible => load next page
                                val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                                if (last >= items.size - 6) load(false)
                            }
                        }
                        if (loadingMore) {
                            Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(modifier = Modifier.size(24.dp))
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

@Composable
private fun FilterRow(options: List<String>, selected: String, onSelect: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 10.dp)
    ) {
        options.forEach { t ->
            FilterTag(text = t, selected = selected == t) { onSelect(t) }
        }
    }
}

@Composable
private fun FilterTag(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .padding(end = 14.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) Color(0xFFEAF2FF) else Color.Transparent)
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            text = text,
            fontSize = 14.sp,
            lineHeight = 16.sp,
            color = if (selected) Color(0xFF2F7BFF) else Color(0xFF333333),
            fontWeight = FontWeight.Normal
        )
    }
}

@Composable
fun BookModuleCard(
    item: BookItem,
    onClick: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(3f / 4f)
                .clip(RoundedCornerShape(10.dp))
        ) {
            if (item.pic.isNotBlank()) {
                AsyncImage(
                    model = ApiClient.resolveUrl(item.pic),
                    contentDescription = item.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant))
            }
        }
        Spacer(Modifier.height(5.dp))
        Text(
            item.name.ifBlank { "未命名" },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
        if (item.remarks.isNotBlank()) {
            Text(
                item.remarks,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
            )
        }
    }
}
