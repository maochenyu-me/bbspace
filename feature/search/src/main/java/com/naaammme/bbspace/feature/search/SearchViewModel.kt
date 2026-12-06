package com.naaammme.bbspace.feature.search

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.naaammme.bbspace.core.common.log.Logger
import com.naaammme.bbspace.core.model.HotSearchItem
import com.naaammme.bbspace.core.search.SearchRepository
import com.naaammme.bbspace.core.model.SearchFilter
import com.naaammme.bbspace.core.model.SearchAuthor
import com.naaammme.bbspace.core.model.SearchHistoryOrder
import com.naaammme.bbspace.core.model.SearchOrder
import com.naaammme.bbspace.core.model.SearchReq
import com.naaammme.bbspace.core.model.SearchTime
import com.naaammme.bbspace.core.model.SearchVideo
import com.naaammme.bbspace.core.settings.SearchPrefs
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val repo: SearchRepository,
    private val searchPrefs: SearchPrefs
) : ViewModel() {

    var input by mutableStateOf("")
        private set

    var keyword by mutableStateOf("")
        private set

    var order by mutableStateOf(SearchOrder.DEFAULT)
        private set

    var filters by mutableStateOf<List<SearchFilter>>(emptyList())
        private set

    var time by mutableStateOf(SearchTime())
        private set

    var isLoading by mutableStateOf(false)
        private set

    var isLoadingMore by mutableStateOf(false)
        private set

    var errorMessage by mutableStateOf<String?>(null)
        private set

    val canLoadMore: Boolean
        get() = next.isNotBlank()

    private val _authors = MutableStateFlow<List<SearchAuthor>>(emptyList())
    val authors = _authors.asStateFlow()

    private val _videos = MutableStateFlow<List<SearchVideo>>(emptyList())
    val videos = _videos.asStateFlow()

    private val authorIds = hashSetOf<Long>()
    private val videoIds = hashSetOf<Pair<Long, Long>>()

    private val historyOrder = MutableStateFlow(SearchHistoryOrder.TIME)
    val currentHistoryOrder = historyOrder.asStateFlow()
    val histories = historyOrder
        .flatMapLatest { order ->
            repo.observeHistory(order)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    // 二改新增：热搜状态与偏好开关
    var hotSearchEnabled by mutableStateOf(searchPrefs.hotSearchEnabled.current)
        private set

    var recordSearchHistory by mutableStateOf(searchPrefs.recordSearchHistory.current)
        private set

    var hotSearchLoading by mutableStateOf(false)
        private set

    var hotSearchError by mutableStateOf<String?>(null)
        private set

    private val _hotSearchList = MutableStateFlow<List<HotSearchItem>>(emptyList())
    val hotSearchList = _hotSearchList.asStateFlow()

    private var next = ""
    private var sel by mutableStateOf<Map<String, Set<String>>>(emptyMap())

    fun selectedOf(key: String): Set<String> {
        return sel[key].orEmpty()
    }

    fun updateInput(value: String) {
        input = value
    }

    fun submitSearch(
        value: String = input,
        recordHistory: Boolean = true
    ) {
        val query = value.trim()
        input = query
        if (query.isEmpty() || isLoading) return
        val fresh = query != keyword
        if (fresh) {
            clearSearchState()
        }
        viewModelScope.launch {
            // 二改：仅在开关开启时记录搜索历史
            if (recordHistory && recordSearchHistory) {
                repo.recordHistory(query)
            }
            search(query)
        }
    }

    fun toggleHistoryOrder() {
        historyOrder.value = when (historyOrder.value) {
            SearchHistoryOrder.TIME -> SearchHistoryOrder.HOT
            SearchHistoryOrder.HOT -> SearchHistoryOrder.TIME
        }
    }

    fun deleteHistory(keyword: String) {
        viewModelScope.launch {
            repo.deleteHistory(keyword)
        }
    }

    // 二改新增：清空全部搜索历史
    fun clearHistory() {
        viewModelScope.launch {
            repo.clearHistory()
        }
    }

    // 二改新增：拉取热搜榜单
    fun loadHotSearch() {
        if (!hotSearchEnabled || hotSearchLoading) return
        viewModelScope.launch {
            hotSearchLoading = true
            hotSearchError = null
            try {
                _hotSearchList.value = repo.fetchHotSearch()
            } catch (e: Exception) {
                Logger.e(TAG, e) { "热搜加载失败" }
                hotSearchError = e.message
            } finally {
                hotSearchLoading = false
            }
        }
    }

    // 二改新增：切换热搜开关
    fun toggleHotSearch(enabled: Boolean) {
        hotSearchEnabled = enabled
        searchPrefs.hotSearchEnabled.commit(enabled)
        if (enabled && _hotSearchList.value.isEmpty()) loadHotSearch()
    }

    // 二改新增：切换搜索历史记录开关
    fun toggleRecordHistory(enabled: Boolean) {
        recordSearchHistory = enabled
        searchPrefs.recordSearchHistory.commit(enabled)
    }

    fun applyFilter(key: String, params: Set<String>, nextTime: SearchTime = time) {
        if (filters.none { it.key == key }) return
        val nextSel = sel.toMutableMap().apply {
            if (params.isEmpty()) remove(key) else put(key, params)
        }
        val timeValue = if (key == SINCE_KEY) nextTime else time
        applyFilters(nextSel, timeValue)
    }

    fun applyFilters(nextSel: Map<String, Set<String>>, nextTime: SearchTime = time) {
        val normalizedSel = buildMap {
            filters.forEach { filter ->
                val picked = nextSel[filter.key].orEmpty()
                val valid = filter.ops
                    .asSequence()
                    .filter { !it.isDefault }
                    .map { it.param }
                    .filter { it in picked }
                    .toList()
                if (valid.isEmpty()) return@forEach
                put(filter.key, if (filter.single) setOf(valid.first()) else valid.toSet())
            }
        }
        val timeValue = if (normalizedSel[SINCE_KEY]?.singleOrNull() == CUSTOM_TIME) {
            nextTime
        } else {
            SearchTime()
        }
        val nextOrder = SearchOrder.fromParam(normalizedSel[SORT_KEY]?.firstOrNull())
        if (sel == normalizedSel && time == timeValue && order == nextOrder) return
        sel = normalizedSel
        time = timeValue
        order = nextOrder
        if (keyword.isBlank()) return
        viewModelScope.launch {
            search(keyword)
        }
    }

    fun consumeBack(): Boolean {
        val hasState = keyword.isNotBlank() ||
                _authors.value.isNotEmpty() ||
                _videos.value.isNotEmpty() ||
                isLoading ||
                isLoadingMore ||
                errorMessage != null ||
                filters.isNotEmpty() ||
                sel.isNotEmpty() ||
                time.isActive
        if (!hasState) return false
        clearSearchState()
        return true
    }

    fun loadMore() {
        if (keyword.isBlank() || next.isBlank() || isLoading || isLoadingMore) return
        viewModelScope.launch {
            try {
                isLoadingMore = true
                errorMessage = null
                val page = repo.search(buildReq(keyword, next))
                next = page.next
                val newAuthors = page.authors.filter { authorIds.add(it.mid) }
                val newVideos = page.videos.filter { videoIds.add(it.aid to it.cid) }
                _authors.value += newAuthors
                _videos.value += newVideos
                if (page.filters.isNotEmpty()) {
                    syncFilters(page.filters)
                }
            } catch (e: Exception) {
                Logger.e(TAG, e) { "搜索翻页失败" }
                errorMessage = e.message
            } finally {
                isLoadingMore = false
            }
        }
    }

    private suspend fun search(query: String) {
        try {
            isLoading = true
            next = ""
            authorIds.clear()
            videoIds.clear()
            _authors.value = emptyList()
            _videos.value = emptyList()
            errorMessage = null
            val page = repo.search(buildReq(query, ""))
            keyword = page.keyword
            input = page.keyword
            next = page.next
            syncFilters(page.filters)
            _authors.value = page.authors.filter { authorIds.add(it.mid) }
            _videos.value = page.videos.filter { videoIds.add(it.aid to it.cid) }
        } catch (e: Exception) {
            Logger.e(TAG, e) { "搜索失败" }
            errorMessage = e.message
        } finally {
            isLoading = false
        }
    }

    private fun buildReq(query: String, next: String): SearchReq {
        val filterMap = buildMap {
            filters.forEach { filter ->
                val picked = sel[filter.key].orEmpty()
                if (picked.isEmpty()) return@forEach
                val value = filter.ops
                    .asSequence()
                    .map { it.param }
                    .filter { it in picked }
                    .joinToString(",")
                if (value.isNotBlank()) {
                    put(filter.key, value)
                }
            }
        }
        val timeValue = if (sel[SINCE_KEY]?.singleOrNull() == CUSTOM_TIME && time.isActive) {
            time
        } else {
            SearchTime()
        }
        return SearchReq(
            keyword = query,
            next = next,
            order = order,
            filterMap = filterMap,
            time = timeValue
        )
    }

    private fun syncFilters(nextFilters: List<SearchFilter>) {
        filters = nextFilters
        val nextSel = buildMap {
            nextFilters.forEach { filter ->
                val picked = sel[filter.key].orEmpty()
                val valid = filter.ops
                    .asSequence()
                    .map { it.param }
                    .filter { it in picked }
                    .toCollection(linkedSetOf())
                if (valid.isEmpty()) return@forEach
                if (filter.single) {
                    put(filter.key, setOf(valid.first()))
                } else {
                    put(filter.key, valid)
                }
            }
        }
        sel = nextSel
        if (sel[SINCE_KEY]?.singleOrNull() != CUSTOM_TIME) {
            time = SearchTime()
        }
        order = SearchOrder.fromParam(sel[SORT_KEY]?.firstOrNull())
    }

    private fun clearSearchState() {
        keyword = ""
        next = ""
        order = SearchOrder.DEFAULT
        filters = emptyList()
        time = SearchTime()
        sel = emptyMap()
        errorMessage = null
        authorIds.clear()
        videoIds.clear()
        _authors.value = emptyList()
        _videos.value = emptyList()
    }

    private companion object {
        const val TAG = "SearchViewModel"
        const val SORT_KEY = "sort"
        const val SINCE_KEY = "since"
        const val CUSTOM_TIME = "custom"
    }
}
