package com.example.myandroidapp.ui.drama

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myandroidapp.data.model.VideoDetail
import com.example.myandroidapp.data.repository.DramaRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DramaDetailUiState(
    val loading: Boolean = true,
    val detail: VideoDetail? = null,
    val error: String? = null,
    val sourceIndex: Int = 0,
    val episodeIndex: Int = 0,
)

class DramaDetailViewModel(
    private val repository: DramaRepository = DramaRepository(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(DramaDetailUiState())
    val uiState: StateFlow<DramaDetailUiState> = _uiState.asStateFlow()

    private var loadedId: Int = -1

    fun load(vodId: Int) {
        if (vodId == loadedId && _uiState.value.detail != null) return
        loadedId = vodId
        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, error = null) }
            runCatching { repository.fetchDramaDetail(vodId) }
                .onSuccess { detail ->
                    _uiState.update {
                        it.copy(
                            loading = false,
                            detail = detail,
                            sourceIndex = 0,
                            episodeIndex = 0,
                            error = null,
                        )
                    }
                }
                .onFailure { e ->
                    _uiState.update { it.copy(loading = false, error = e.message ?: "加载失败") }
                }
        }
    }

    fun selectSource(index: Int) {
        val detail = _uiState.value.detail ?: return
        if (index !in detail.playList.indices) return
        val maxEp = (detail.playList[index].episodes.size - 1).coerceAtLeast(0)
        val ep = _uiState.value.episodeIndex.coerceIn(0, maxEp)
        _uiState.update { it.copy(sourceIndex = index, episodeIndex = ep) }
    }

    fun selectEpisode(index: Int) {
        _uiState.update { it.copy(episodeIndex = index) }
    }
}
