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
    var keyword by remember { mutableStateOf("") }
    var items by remember { mutableStateOf<List<BookItem>>(emptyList()) }
    var total by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var extendsOptions by remember { mutableStateOf<Map<String, List<String>>>(emptyMap()) }
    var classSelected by remember { mutableStateOf<String?>(null) }
    var sortSelected by remember { mutableStateOf<String?>(null) }

    fun loadExtends(id: Int) {
        scope.launch {
            runCatching { api.getVodExtends(typeId = id, mid = mid) }
                .onSuccess { obj -> extendsOptions = parseExtends(obj) }
                .onFailure { }
        }
    }

    suspend fun fetchPage(target: Int): Pair<List<BookItem>, Int> {
        val useClassFilter = category > 0 && classSelected != null
        if (useClassFilter) {
            val cls = classSelected!!
            val res: DramaListResponse = api.getVodExtendList(typeId = category, mid = mid, page = target, limit = 20, className = cls)
            val list = res.list.map { v ->
                BookItem(id = v.vodId, name = v.vodName, pic = v.vodPic, remarks = v.vodRemarks, score = v.vodScore)
            }
            val t = if (res.total > 0) res.total else res.pagecount
            return list to t
        }
        return if (mid == 2) {
            repo.fetchNovelList(typeId = category, keyword = keyword, page = target)
        } else {
            repo.fetchComicList(typeId = category, keyword = keyword, page = target)
        }
    }

    fun load(refresh: Boolean) {
        if (refresh) {
            items = emptyList()
            total = 0
            loading = true
            error = null
        }
        scope.launch {
            try {
                val all = mutableListOf<BookItem>()
                var p = 1
                var t = 0
                while (true) {
                    val (list, tp) = fetchPage(p)
                    t = tp
                    if (list.isEmpty()) break
                    all.addAll(list)
                    if (all.size >= t) break
                    p++
                }
                total = t
                items = all
                loading = false
                error = null
            } catch (e: Exception) {
                loading = false
                error = e.message
            }
        }
    }

    fun selectCategory(id: Int) {
        if (category == id && keyword.isEmpty()) return
        category = id
        keyword = ""
        classSelected = null
        sortSelected = null
        load(true)
        if (id > 0) loadExtends(id)
    }

    fun selectClass(cls: String) {
        classSelected = cls
        load(true)
    }

    fun selectSort(s: String) {
        sortSelected = s
        load(true)
    }

    LaunchedEffect(Unit) {
        runCatching { api.getTypes(mid = mid) }
            .onSuccess { res ->
                categories = res.data.orEmpty().filter { c -> c.typeId > 0 }
            }
            .onFailure { }
        load(true)
    }

    val classOptions = extendsOptions["class"].orEmpty()
    val sortOptions: List<Pair<String, String>> = if (mid == 12) {
        listOf("最新" to "new", "最热" to "hot", "高分" to "score", "评论最多" to "comments")
    } else {
        listOf("最新" to "new", "最热" to "hot", "高分" to "score")
    }
    val chipList = listOf(0 to "推荐") + categories.map { it.typeId to it.typeName }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        // 搜索入口
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .height(40.dp)
                    .width(240.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable { onOpenSearch() }
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Row {
                    AppIcon("search_rounded", null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(8.dp))
                    Text("搜索${title}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        // 分类 chips
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            chipList.forEach { (id, name) ->
                val selected = category == id
                Text(
                    name,
                    fontSize = 16.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                    color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                    modifier = Modifier.padding(end = 18.dp).clickable { selectCategory(id) }
                )
            }
        }

        // 扩展筛选 tags
        if (classOptions.isNotEmpty() || sortOptions.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            if (classOptions.isNotEmpty()) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp)
                ) {
                    (listOf("全部") + classOptions).forEach { t ->
                        val selected = (t == "全部" && classSelected == null) || classSelected == t
                        Box(
                            Modifier
                                .padding(end = 14.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (selected) Color(0xFFEAF2FF) else Color.Transparent)
                                .clickable { if (t == "全部") { classSelected = null; load(true) } else selectClass(t) }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                t,
                                fontSize = 14.sp,
                                color = if (selected) Color(0xFF2F7BFF) else Color(0xFF333333),
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
            ) {
                sortOptions.forEach { (label, key) ->
                    val selected = sortSelected == key
                    Box(
                        Modifier
                            .padding(end = 14.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (selected) Color(0xFFEAF2FF) else Color.Transparent)
                            .clickable { selectSort(key) }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            label,
                            fontSize = 14.sp,
                            color = if (selected) Color(0xFF2F7BFF) else Color(0xFF333333),
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }
        }

        // 内容列表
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
                }
            }
        }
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
