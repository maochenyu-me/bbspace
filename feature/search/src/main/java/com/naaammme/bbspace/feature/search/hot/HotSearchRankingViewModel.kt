package com.naaammme.bbspace.feature.search.hot

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.naaammme.bbspace.core.common.log.Logger
import com.naaammme.bbspace.core.model.HotSearchItem
import com.naaammme.bbspace.core.search.SearchRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * 热搜榜单页 ViewModel
 *
 * 独立页面，不复用搜索页 ViewModel，避免状态串扰
 */
@HiltViewModel
class HotSearchRankingViewModel @Inject constructor(
    private val repo: SearchRepository
) : ViewModel() {

    private val _items = MutableStateFlow<List<HotSearchItem>>(emptyList())
    val items = _items.asStateFlow()

    var isLoading by mutableStateOf(false)
        private set

    var error by mutableStateOf<String?>(null)
        private set

    fun load() {
        if (isLoading || _items.value.isNotEmpty()) return
        fetch()
    }

    fun refresh() {
        if (isLoading) return
        fetch()
    }

    private fun fetch() {
        viewModelScope.launch {
            isLoading = true
            error = null
            try {
                _items.value = repo.fetchHotSearch()
            } catch (e: Exception) {
                Logger.e(TAG, e) { "热搜榜单加载失败" }
                error = e.message
            } finally {
                isLoading = false
            }
        }
    }

    private companion object {
        const val TAG = "HotSearchRankingVM"
    }
}
