package com.naaammme.bbspace.feature.search.history

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.naaammme.bbspace.core.model.SearchHistoryOrder

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchHistoryPanel(
    histories: List<String>,
    order: SearchHistoryOrder,
    onToggleOrder: () -> Unit,
    onSearch: (String) -> Unit,
    onDelete: (String) -> Unit,
    onClear: () -> Unit,
    recordEnabled: Boolean,
    onToggleRecord: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var displayCap by remember { mutableStateOf(DISPLAY_STEP) }
    var showClearDialog by remember { mutableStateOf(false) }
    val visible = remember(histories, displayCap) {
        histories.take(displayCap)
    }
    val hasMore = histories.size > displayCap

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("清空搜索历史") },
            text = { Text("确定要清空全部搜索历史吗？此操作不可撤销。") },
            confirmButton = {
                TextButton(onClick = {
                    onClear()
                    showClearDialog = false
                }) {
                    Text("清空")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text("取消")
                }
            }
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(
            key = "header",
            contentType = "header"
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "搜索历史",
                    style = MaterialTheme.typography.titleMedium
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // 搜索历史记录开关（Check=记录中，Close=已关闭）
                    IconButton(onClick = { onToggleRecord(!recordEnabled) }) {
                        Icon(
                            imageVector = if (recordEnabled) Icons.Filled.Check else Icons.Filled.Close,
                            contentDescription = if (recordEnabled) "关闭搜索记录" else "开启搜索记录",
                            tint = if (recordEnabled) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    // 排序切换（Refresh 图标，文字展示当前排序）
                    IconButton(onClick = onToggleOrder) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "切换排序方式"
                        )
                    }
                    // 清空全部历史
                    if (histories.isNotEmpty()) {
                        IconButton(onClick = { showClearDialog = true }) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = "清空历史"
                            )
                        }
                    }
                    Text(
                        text = when (order) {
                            SearchHistoryOrder.TIME -> "最新"
                            SearchHistoryOrder.HOT -> "最热"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(end = 4.dp)
                    )
                }
            }
        }

        if (!recordEnabled) {
            item(
                key = "record_off_tip",
                contentType = "tip"
            ) {
                Text(
                    text = "搜索记录已关闭，新搜索不会保存",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            }
        }

        item(
            key = "chips",
            contentType = "chips"
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.Start),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                visible.forEachIndexed { index, item ->
                    SearchHistoryChip(
                        text = item,
                        featured = index == 0,
                        onClick = { onSearch(item) },
                        onLongClick = { onDelete(item) }
                    )
                }

                if (hasMore) {
                    val remaining = histories.size - displayCap
                    Surface(
                        onClick = { displayCap += DISPLAY_STEP },
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        Text(
                            text = "展开更多 ($remaining)",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SearchHistoryChip(
    text: String,
    featured: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .widthIn(max = 160.dp)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            ),
        shape = MaterialTheme.shapes.large,
        color = if (featured) {
            MaterialTheme.colorScheme.tertiaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        }
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = if (featured) {
                MaterialTheme.colorScheme.onTertiaryContainer
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private const val DISPLAY_STEP = 100
