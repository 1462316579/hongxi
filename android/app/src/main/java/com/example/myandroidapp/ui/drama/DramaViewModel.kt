package com.example.myandroidapp.ui.drama

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myandroidapp.data.model.CategoryItem
import com.example.myandroidapp.data.model.VideoItem
import com.example.myandroidapp.data.repository.DramaRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DramaUiState(
    val categories: List<CategoryItem> = emptyList(),
    val items: List<VideoItem> = emptyList(),
    val selectedCategoryId: Int = 0,
    val keyword: String = "",
    val page: Int = 1,
    val pageCount: Int = 1,
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val refreshing: Boolean = false,
    val error: String? = null,
    // 分类筛选（扩展）
    val extendClasses: List<String> = emptyList(),
    val selectedClass: String = "全部",
    val selectedSort: String = "new",
)

private data class DramaListCache(
    val items: List<VideoItem>,
    val page: Int,
    val pageCount: Int,
)

class DramaViewModel(
    private val repository: DramaRepository = DramaRepository(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(DramaUiState())
    val uiState: StateFlow<DramaUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private val listCache = mutableMapOf<String, DramaListCache>()
    private val extendCache = mutableMapOf<Int, List<String>>()

    init {
        loadCategories()
        restoreOrLoad()
    }

    private fun cacheKey(s: DramaUiState = _uiState.value): String {
        return "cat=${s.selectedCategoryId}|kw=${s.keyword}|class=${s.selectedClass}|sort=${s.selectedSort}"
    }

    fun loadCategories() {
        viewModelScope.launch {
            if (_uiState.value.categories.isNotEmpty()) return@launch
            val cats = runCatching { repository.fetchCategories(mid = 13) }.getOrDefault(emptyList())
            val finalCats = if (cats.isNotEmpty()) cats else runCatching { repository.fetchCategories(mid = 0) }.getOrDefault(emptyList())
            if (finalCats.isNotEmpty()) {
                _uiState.update { it.copy(categories = finalCats) }
            }
        }
    }

    private fun restoreOrLoad() {
        val key = cacheKey()
        val cached = listCache[key]
        if (cached != null && cached.items.isNotEmpty()) {
            _uiState.update { it.copy(items = cached.items, page = cached.page, pageCount = cached.pageCount, loading = false, loadingMore = false, refreshing = false, error = null) }
            return
        }
        _uiState.update { it.copy(page = 1, items = emptyList(), error = null) }
        loadList(refresh = true)
    }

    fun selectCategory(typeId: Int) {
        if (typeId == _uiState.value.selectedCategoryId) return
        _uiState.update {
            it.copy(
                selectedCategoryId = typeId,
                page = 1,
                items = emptyList(),
                error = null,
                extendClasses = extendCache[typeId].orEmpty(),
                selectedClass = "全部",
                selectedSort = "new",
            )
        }
        loadExtendOptions(typeId)
        restoreOrLoad()
    }

    fun selectClass(className: String) {
        if (className == _uiState.value.selectedClass) return
        _uiState.update { it.copy(selectedClass = className, page = 1, items = emptyList(), error = null) }
        restoreOrLoad()
    }

    fun selectSort(sort: String) {
        if (sort == _uiState.value.selectedSort) return
        _uiState.update { it.copy(selectedSort = sort, page = 1, items = emptyList(), error = null) }
        restoreOrLoad()
    }

    private fun loadExtendOptions(typeId: Int) {
        if (typeId <= 0) {
            _uiState.update { it.copy(extendClasses = emptyList()) }
            return
        }
        extendCache[typeId]?.let { cached ->
            _uiState.update { cur -> if (cur.selectedCategoryId != typeId) cur else cur.copy(extendClasses = cached) }
            return
        }
        viewModelScope.launch {
            val options = runCatching { repository.fetchExtendOptions(typeId = typeId, mid = 13) }
                .getOrDefault(com.example.myandroidapp.data.model.ExtendOptions())
            extendCache[typeId] = options.classes
            _uiState.update { cur ->
                if (cur.selectedCategoryId != typeId) cur else cur.copy(extendClasses = options.classes)
            }
        }
    }

    fun submitSearch(keyword: String) {
        val k = keyword.trim()
        _uiState.update { it.copy(keyword = k, page = 1, items = emptyList(), error = null) }
        restoreOrLoad()
    }

    fun refresh() {
        val typeId = _uiState.value.selectedCategoryId
        listCache.remove(cacheKey())
        _uiState.update { it.copy(refreshing = true, page = 1) }
        extendCache.remove(typeId)
        loadExtendOptions(typeId)
        loadList(refresh = true)
    }

    fun loadNextPage() {
        val s = _uiState.value
        if (s.loading || s.loadingMore || s.refreshing) return
        if (s.page >= s.pageCount && s.pageCount > 0) return
        _uiState.update { it.copy(page = s.page + 1) }
        loadList(refresh = false)
    }

    private fun loadList(refresh: Boolean) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val s = _uiState.value
            val targetPage = if (refresh) 1 else s.page
            _uiState.update {
                it.copy(
                    loading = refresh && !it.refreshing,
                    loadingMore = !refresh,
                    error = null,
                )
            }
            runCatching {
                val hasExtendFilter = s.selectedCategoryId > 0 &&
                    (s.selectedClass != "全部" || s.selectedSort != "new")
                if (hasExtendFilter) {
                    repository.fetchDramaExtendList(
                        typeId = s.selectedCategoryId,
                        page = targetPage,
                        limit = 20,
                        className = s.selectedClass.takeIf { it != "全部" }.orEmpty(),
                        sort = s.selectedSort,
                        mid = 13,
                    )
                } else {
                    repository.fetchDramaList(
                        typeId = s.selectedCategoryId,
                        keyword = s.keyword,
                        page = targetPage,
                        limit = 20,
                    )
                }
            }.onSuccess { (list, pageCount) ->
                _uiState.update { cur ->
                    val merged = if (refresh) list else (cur.items + list).distinctBy { it.vodId }
                    val nextPageCount = pageCount.coerceAtLeast(1)
                    listCache[cacheKey(cur)] = DramaListCache(items = merged, page = targetPage, pageCount = nextPageCount)
                    cur.copy(
                        items = merged,
                        page = targetPage,
                        pageCount = nextPageCount,
                        loading = false,
                        loadingMore = false,
                        refreshing = false,
                        error = null,
                    )
                }
            }.onFailure { e ->
                _uiState.update {
                    it.copy(
                        loading = false,
                        loadingMore = false,
                        refreshing = false,
                        error = e.message ?: "加载失败",
                    )
                }
            }
        }
    }
}
