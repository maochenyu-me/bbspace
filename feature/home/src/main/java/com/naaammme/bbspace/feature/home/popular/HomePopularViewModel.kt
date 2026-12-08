package com.naaammme.bbspace.feature.home.popular

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.naaammme.bbspace.core.common.log.Logger
import com.naaammme.bbspace.core.video.PopularRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// 二改新增：热门 tab 页面 ViewModel，调用 PopularRepository 加载 x/web-interface/popular
@HiltViewModel
class HomePopularViewModel @Inject constructor(
    private val repository: PopularRepository
) : ViewModel() {

    companion object {
        private const val TAG = "HomePopularViewModel"
    }

    private val _uiState = MutableStateFlow(HomePopularUiState())
    val uiState = _uiState.asStateFlow()

    private var nextPage = 1
    private var hasLoaded = false

    fun ensureLoaded() {
        if (hasLoaded) return
        refresh()
    }

    fun refresh() {
        if (_uiState.value.isRefreshing) return
        viewModelScope.launch {
            try {
                _uiState.update { it.copy(isRefreshing = true, errorMessage = null) }
                val items = repository.fetchPopularPage(page = 1)
                _uiState.update { it.copy(items = items, hasMore = items.isNotEmpty()) }
                nextPage = 2
                hasLoaded = true
            } catch (e: Exception) {
                Logger.e(TAG, e) { "刷新热门视频失败" }
                _uiState.update { it.copy(errorMessage = e.message) }
            } finally {
                _uiState.update { it.copy(isRefreshing = false) }
            }
        }
    }

    fun loadMore() {
        val state = _uiState.value
        if (state.isRefreshing || state.isLoadingMore || !state.hasMore) return
        viewModelScope.launch {
            try {
                _uiState.update { it.copy(isLoadingMore = true, errorMessage = null) }
                val more = repository.fetchPopularPage(page = nextPage)
                _uiState.update { it.copy(items = it.items + more, hasMore = more.isNotEmpty()) }
                nextPage++
                hasLoaded = true
            } catch (e: Exception) {
                Logger.e(TAG, e) { "加载更多热门视频失败" }
                _uiState.update { it.copy(errorMessage = e.message) }
            } finally {
                _uiState.update { it.copy(isLoadingMore = false) }
            }
        }
    }
}
