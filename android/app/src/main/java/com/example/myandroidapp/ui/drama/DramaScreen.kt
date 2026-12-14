package com.example.myandroidapp.ui.drama

import com.example.myandroidapp.ui.icon.AppIcon
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.shadow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.myandroidapp.data.api.ApiClient
import com.example.myandroidapp.data.model.VideoItem

private val DramaGradient = Brush.linearGradient(
    colors = listOf(Color(0xFF2B1F5C), Color(0xFF1B2F5E), Color(0xFF183B5A))
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DramaScreen(
    onOpenDetail: (Int) -> Unit,
    onOpenWatchTogether: () -> Unit = {},
    viewModel: DramaViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }
    var searching by rememberSaveable { mutableStateOf(false) }
    val gridState = rememberLazyGridState()
    val isFeedMode = state.selectedCategoryId == 0 && state.keyword.isBlank()
    LaunchedEffect(isFeedMode) { DramaTabState.isFeedMode = isFeedMode }

    val shouldLoadMore by remember {
        derivedStateOf {
            val total = gridState.layoutInfo.totalItemsCount
            val lastVisible = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 0 && lastVisible >= total - 4
        }
    }

    LaunchedEffect(shouldLoadMore, state.loading, state.loadingMore, state.refreshing, isFeedMode) {
        if (!isFeedMode && shouldLoadMore) viewModel.loadNextPage()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(if (isFeedMode) Modifier.background(Color.Black) else Modifier)
    ) {
        if (isFeedMode) {
            // 推荐模式：全屏短剧 Feed，顶部叠加搜索/分类
            FeedModeContent(
                state = state,
                query = query,
                onQueryChange = { query = it },
                searching = searching,
                onSearchingChange = { searching = it },
                onSearch = { viewModel.submitSearch(query); searching = false },
                onClearSearch = {
                    query = ""
                    viewModel.submitSearch("")
                    searching = false
                },
                onSelectCategory = { viewModel.selectCategory(it) },
                onOpenDetail = onOpenDetail,
                onLoadMore = { viewModel.loadNextPage() },
                onRefresh = { viewModel.refresh() },
            )
        } else {
            // 分类网格模式
            CategoryModeContent(
                state = state,
                query = query,
                onQueryChange = { query = it },
                searching = searching,
                onSearchingChange = { searching = it },
                onSearch = { viewModel.submitSearch(query); searching = false },
                onClearSearch = {
                    query = ""
                    viewModel.submitSearch("")
                    searching = false
                },
                onSelectCategory = { viewModel.selectCategory(it) },
                onSelectClass = { viewModel.selectClass(it) },
                onSelectSort = { viewModel.selectSort(it) },
                onOpenDetail = onOpenDetail,
                onLoadMore = { viewModel.loadNextPage() },
                onRefresh = { viewModel.refresh() },
                gridState = gridState,
            )
        }
    }
}

@Composable
private fun FeedModeContent(
    state: DramaUiState,
    query: String,
    onQueryChange: (String) -> Unit,
    searching: Boolean,
    onSearchingChange: (Boolean) -> Unit,
    onSearch: () -> Unit,
    onClearSearch: () -> Unit,
    onSelectCategory: (Int) -> Unit,
    onOpenDetail: (Int) -> Unit,
    onLoadMore: () -> Unit,
    onRefresh: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        when {
            state.loading && state.items.isEmpty() -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Color.White)
                }
            }
            state.error != null && state.items.isEmpty() -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(state.error ?: "加载失败", color = Color.White.copy(alpha = 0.85f))
                        Spacer(Modifier.height(12.dp))
                        TextButton(onClick = onRefresh) { Text("重试", color = Color.White) }
                    }
                }
            }
            state.items.isEmpty() -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("暂无短剧", color = Color.White.copy(alpha = 0.75f))
                }
            }
            else -> {
                val pagerState = rememberPagerState(pageCount = { state.items.size })
                LaunchedEffect(pagerState.currentPage, state.items.size, state.loadingMore) {
                    if (state.items.isNotEmpty() && pagerState.currentPage >= state.items.size - 2 && !state.loadingMore) {
                        onLoadMore()
                    }
                }
                VerticalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize(),
                    beyondViewportPageCount = 0,
                    key = { index -> state.items.getOrNull(index)?.vodId ?: index },
                ) { page ->
                    val item = state.items[page]
                    DramaFeedCard(
                        item = item,
                        isActive = pagerState.currentPage == page,
                        onOpenDetail = onOpenDetail,
                    )
                }
            }
        }

        // 顶部覆盖层：搜索 + 分类（与 maccms10-app 一致）
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent)
                    )
                )
                .statusBarsPadding()
                .padding(top = 8.dp)
        ) {
            SearchPill(
                query = query,
                onQueryChange = onQueryChange,
                searching = searching,
                onSearchingChange = onSearchingChange,
                onSearch = onSearch,
                onClearSearch = onClearSearch,
                dark = true,
            )
            CategoryTabs(
                categories = state.categories,
                selectedCategoryId = state.selectedCategoryId,
                onSelect = onSelectCategory,
                dark = true,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategoryModeContent(
    state: DramaUiState,
    query: String,
    onQueryChange: (String) -> Unit,
    searching: Boolean,
    onSearchingChange: (Boolean) -> Unit,
    onSearch: () -> Unit,
    onClearSearch: () -> Unit,
    onSelectCategory: (Int) -> Unit,
    onSelectClass: (String) -> Unit,
    onSelectSort: (String) -> Unit,
    onOpenDetail: (Int) -> Unit,
    onLoadMore: () -> Unit,
    onRefresh: () -> Unit,
    gridState: androidx.compose.foundation.lazy.grid.LazyGridState,
) {
    val shouldLoadMore by remember {
        androidx.compose.runtime.derivedStateOf {
            val last = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            state.items.isNotEmpty() && last >= state.items.size - 6
        }
    }
    LaunchedEffect(shouldLoadMore, state.loading, state.loadingMore, state.page, state.pageCount) {
        if (shouldLoadMore && !state.loading && !state.loadingMore && state.page < state.pageCount) {
            onLoadMore()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        Spacer(Modifier.height(8.dp))
        SearchPill(
            query = query,
            onQueryChange = onQueryChange,
            searching = searching,
            onSearchingChange = onSearchingChange,
            onSearch = onSearch,
            onClearSearch = onClearSearch,
            dark = false,
        )
        CategoryTabs(
            categories = state.categories,
            selectedCategoryId = state.selectedCategoryId,
            onSelect = onSelectCategory,
            dark = false,
        )

        // 扩展筛选（class + sort）- 仅选中具体分类时显示
        if (state.selectedCategoryId > 0) {
            if (state.extendClasses.isNotEmpty()) {
                val classOptions = listOf("全部") + state.extendClasses.filter { it != "全部" }
                LazyRow(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 2.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(classOptions, key = { "class_$it" }) { option ->
                        val selected = state.selectedClass == option
                        FilterPill(
                            text = option,
                            selected = selected && option != "全部",
                            onClick = { onSelectClass(option) },
                            dark = false,
                        )
                    }
                }
            }
            val sortOptions = listOf("最新" to "new", "最热" to "hits", "高分" to "score")
            LazyRow(
                modifier = Modifier.fillMaxWidth().padding(top = 0.dp, bottom = 6.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(sortOptions, key = { "sort_${it.second}" }) { (label, key) ->
                    FilterPill(
                        text = label,
                        selected = state.selectedSort == key,
                        onClick = { onSelectSort(key) },
                        dark = true,
                    )
                }
            }
        }

        Box(modifier = Modifier.fillMaxSize()) {
            when {
                state.loading && state.items.isEmpty() -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                state.error != null && state.items.isEmpty() -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(state.error ?: "加载失败", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(12.dp))
                            TextButton(onClick = onRefresh) { Text("重试") }
                        }
                    }
                }
                state.items.isEmpty() -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            if (state.keyword.isBlank()) "暂无短剧" else "没有找到相关短剧",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                else -> {
                    PullToRefreshBox(
                        isRefreshing = state.refreshing,
                        onRefresh = onRefresh,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(3), // 与 maccms10-app 一致：3列
                            state = gridState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 100.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            itemsIndexed(state.items, key = { _, item -> item.vodId }) { _, item ->
                                DramaGridCard(item = item, onClick = { onOpenDetail(item.vodId) })
                            }

                            item(span = { GridItemSpan(maxLineSpan) }) {
                                LaunchedEffect(state.items.size, state.loadingMore, state.loading, state.page, state.pageCount) {
                                    val last = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                                    if (!state.loading && !state.loadingMore && state.items.isNotEmpty() && state.page < state.pageCount && last >= state.items.size - 6) {
                                        onLoadMore()
                                    }
                                }
                                if (state.loadingMore) {
                                    Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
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
    }
}

@Composable
private fun SearchPill(
    query: String,
    onQueryChange: (String) -> Unit,
    searching: Boolean,
    onSearchingChange: (Boolean) -> Unit,
    onSearch: () -> Unit,
    onClearSearch: () -> Unit,
    dark: Boolean,
) {
    // 对齐 maccms10-app: dark模式下白色半透明，浅色模式#F2F3F5
    val bg = if (dark) Color.White.copy(alpha = 0.10f) else Color(0xFFF2F3F5)
    val fg = MaterialTheme.colorScheme.onSurface
    val hint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
    val iconTint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)

    Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        if (searching) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                singleLine = true,
                placeholder = { Text("搜索短剧", color = hint, fontSize = 14.sp) },
                leadingIcon = { AppIcon("search_rounded", contentDescription = null, tint = iconTint) },
                trailingIcon = {
                    Row {
                        if (query.isNotBlank()) {
                            IconButton(onClick = onClearSearch) {
                                AppIcon("close_rounded", contentDescription = "清除", tint = hint)
                            }
                        }
                        TextButton(onClick = onSearch) { Text("搜索", color = fg) }
                    }
                },
                shape = RoundedCornerShape(20.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = bg,
                    unfocusedContainerColor = bg,
                    focusedBorderColor = Color.Transparent,
                    unfocusedBorderColor = Color.Transparent,
                    focusedTextColor = fg,
                    unfocusedTextColor = fg,
                    cursorColor = fg,
                ),
            )
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .background(bg, RoundedCornerShape(20.dp))
                    .clickable { onSearchingChange(true) }
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppIcon("search_rounded", contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (query.isBlank()) "搜索短剧" else query,
                    color = if (query.isBlank()) hint else fg,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun CategoryTabs(
    categories: List<com.example.myandroidapp.data.model.CategoryItem>,
    selectedCategoryId: Int,
    onSelect: (Int) -> Unit,
    dark: Boolean,
) {
    val fg = if (dark) Color.White else Color(0xFF222222)
    val tabs = remember(categories) { listOf(null) + categories } // null = 推荐
    val listState = rememberLazyListState()

    LazyRow(
        state = listState,
        modifier = Modifier.fillMaxWidth().height(44.dp),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(0.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items(tabs, key = { it?.typeId ?: 0 }) { cat ->
            val id = cat?.typeId ?: 0
            val selected = selectedCategoryId == id
            Box(
                modifier = Modifier
                    .clickable { onSelect(id) }
                    .padding(end = 16.dp),
            ) {
                Text(
                    text = cat?.typeName ?: "推荐",
                    color = if (selected) fg else fg.copy(alpha = 0.65f),
                    fontSize = 16.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun FilterPill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    dark: Boolean,
) {
    val bg = if (dark) {
        if (selected) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.08f)
    } else {
        if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
    }
    val fg = if (dark) {
        if (selected) Color.White else Color.White.copy(alpha = 0.75f)
    } else {
        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    }
    Box(
        modifier = Modifier
            .background(bg, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(text = text, color = fg, fontSize = 13.sp, maxLines = 1, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
    }
}

@Composable
private fun DramaGridCard(item: VideoItem, onClick: () -> Unit) {
    val imageUrl = ApiClient.resolveUrl(item.vodPic)
    val badge = item.vodRemarks.ifBlank { "HD" }
    val score = item.vodScore.toFloatOrNull()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF16203A))
        ) {
            if (imageUrl.isNotBlank()) {
                AsyncImage(
                    model = imageUrl,
                    contentDescription = item.vodName,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            }
            // 渐变遮罩（对齐 PosterCard）
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.42f to Color.Transparent,
                                0.68f to Color(0x0F000000),
                                1f to Color(0xB3000000)
                            )
                        )
                    )
            )
            // 左上角标记
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 7.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppIcon("play_arrow_rounded", contentDescription = null, tint = Color(0xFF3B82F6), size = 12.sp)
                Spacer(Modifier.width(2.dp))
                Text(
                    text = badge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = Color.White,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            // 右上角评分
            if (score != null && score > 0f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .background(
                            Brush.linearGradient(listOf(Color(0xFFFFB84D), Color(0xFFFF7A9E))),
                            RoundedCornerShape(8.dp)
                        )
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = String.format("%.1f", score),
                        color = Color(0xFF2A1200),
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
            // 底部备注
            Text(
                text = item.vodRemarks.ifBlank { item.vodName },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = Color(0xFF1F2430),
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.align(Alignment.BottomStart).padding(8.dp)
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = item.vodName.ifBlank { "未命名短剧" },
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            lineHeight = 15.sp
        )
    }
}
