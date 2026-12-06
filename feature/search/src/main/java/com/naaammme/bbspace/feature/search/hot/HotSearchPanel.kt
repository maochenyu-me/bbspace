package com.naaammme.bbspace.feature.search.hot

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.naaammme.bbspace.core.model.HotSearchItem

/**
 * 搜索页「大家都在搜」热搜面板
 *
 * 标题行提供：完整榜单入口、刷新、显示/隐藏开关
 * 词条双列网格展示，点击词条直接发起搜索
 */
@Composable
fun HotSearchPanel(
    items: List<HotSearchItem>,
    isLoading: Boolean,
    error: String?,
    onRefresh: () -> Unit,
    onOpenRanking: () -> Unit,
    onToggle: () -> Unit,
    onSearch: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showAll by rememberSaveable { mutableStateOf(false) }
    // 二改：默认显示 HOT_PREVIEW_COUNT 个词条，点击展开后显示全部
    val displayItems = if (showAll) items else items.take(HOT_PREVIEW_COUNT)
    val hasMore = items.size > HOT_PREVIEW_COUNT

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "大家都在搜",
                style = MaterialTheme.typography.titleMedium
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                // 完整榜单入口
                IconButton(onClick = onOpenRanking) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "完整榜单"
                    )
                }
                // 刷新
                IconButton(onClick = onRefresh, enabled = !isLoading) {
                    if (isLoading) {
                        CircularProgressIndicator(modifier = Modifier.padding(6.dp))
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "刷新热搜"
                        )
                    }
                }
                // 关闭热搜开关
                IconButton(onClick = onToggle) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "关闭热搜"
                    )
                }
            }
        }

        when {
            error != null && items.isEmpty() -> {
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }
            items.isEmpty() -> {
                Text(
                    text = if (isLoading) "正在加载热搜..." else "暂无热搜",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }
            else -> {
                // 二改：按折叠状态显示词条，双列网格
                displayItems.chunked(HOT_COLUMNS).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowItems.forEach { item ->
                            HotSearchCell(
                                item = item,
                                onClick = { onSearch(item.keyword) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        // 补齐空位，保证双列对齐
                        repeat(HOT_COLUMNS - rowItems.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }

                // 二改：超过默认数量时展示展开/收起按钮
                if (hasMore) {
                    val remaining = items.size - HOT_PREVIEW_COUNT
                    Surface(
                        onClick = { showAll = !showAll },
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.padding(top = 8.dp)
                    ) {
                        Text(
                            text = if (showAll) "收起" else "展开全部 ($remaining)",
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HotSearchCell(
    item: HotSearchItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .widthIn(max = 200.dp)
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = item.displayText,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        // 徽标：直播标记 / 推荐理由 / 前三名"热"
        val badge = when {
            item.showLiveIcon -> "直播"
            item.recommendReason.isNotBlank() -> item.recommendReason.take(2)
            item.rank <= HOT_TOP_BADGE -> "热"
            else -> null
        }
        if (badge != null) {
            Spacer(modifier = Modifier.width(4.dp))
            HotBadge(
                text = badge,
                containerColor = if (item.rank <= HOT_TOP_BADGE || item.showLiveIcon) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.secondaryContainer
                },
                contentColor = if (item.rank <= HOT_TOP_BADGE || item.showLiveIcon) {
                    Color.White
                } else {
                    MaterialTheme.colorScheme.onSecondaryContainer
                }
            )
        }
    }
}

@Composable
private fun HotBadge(
    text: String,
    containerColor: Color,
    contentColor: Color
) {
    Surface(
        shape = MaterialTheme.shapes.extraSmall,
        color = containerColor
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
        )
    }
}

private const val HOT_COLUMNS = 2
private const val HOT_TOP_BADGE = 3
private const val HOT_PREVIEW_COUNT = 10
