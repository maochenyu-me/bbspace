package com.naaammme.bbspace.feature.home.popular

import androidx.compose.runtime.Immutable
import com.naaammme.bbspace.core.model.PopularVideo

// 二改新增：热门 tab 页面状态
@Immutable
data class HomePopularUiState(
    val items: List<PopularVideo> = emptyList(),
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = true,
    val errorMessage: String? = null
)
