package com.naaammme.bbspace.core.model

import androidx.compose.runtime.Immutable

/**
 * 热搜词条
 *
 * [rank] 仅在完整榜单页使用，搜索页网格不显示排名
 */
@Immutable
data class HotSearchItem(
    val keyword: String,
    val showName: String,
    val icon: String,
    val showLiveIcon: Boolean,
    val recommendReason: String,
    val rank: Int = 0
) {
    val displayText: String
        get() = showName.ifBlank { keyword }
}

/**
 * 热搜响应解析结果
 */
@Immutable
data class HotSearchResult(
    val items: List<HotSearchItem>
)
