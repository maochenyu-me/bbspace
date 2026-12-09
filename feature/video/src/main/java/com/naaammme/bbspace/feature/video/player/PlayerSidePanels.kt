package com.naaammme.bbspace.feature.video.player

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.naaammme.bbspace.core.model.CommentSubject
import com.naaammme.bbspace.core.model.VideoDetail
import com.naaammme.bbspace.feature.comment.CommentPanel
import com.naaammme.bbspace.feature.video.interaction.VideoInteractionViewModel

/**
 * 二改新增：播放器横屏评论面板（右侧抽屉）
 *
 * 左侧半透明遮罩点击关闭，右侧 Surface 承载 [CommentPanel]，复用评论模块逻辑。
 */
@Composable
internal fun PlayerCommentSidebar(
    subject: CommentSubject?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onDismiss)
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val panelWidth = (maxWidth * 0.42f).coerceIn(280.dp, 420.dp)
        Row(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(Color.Black.copy(alpha = 0.4f))
                    .clickable(onClick = onDismiss)
            )
            Surface(
                modifier = Modifier
                    .width(panelWidth)
                    .fillMaxHeight(),
                color = MaterialTheme.colorScheme.background
            ) {
                CommentPanel(
                    subject = subject,
                    isActive = true,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp)
                )
            }
        }
    }
}

/**
 * 二改新增：播放器横屏收藏夹面板（右侧浮层）
 *
 * 全屏时 VideoDetailPage 不挂载，收藏夹改在 VideoScreen 层用右侧浮层承载，
 * 数据与保存逻辑复用 [VideoInteractionViewModel]（与竖屏底部 VideoFavoriteSheet 共享同一 editor 状态）。
 */
@Composable
internal fun PlayerFavoriteSidebar(
    viewModel: VideoInteractionViewModel,
    detail: VideoDetail?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val editor = viewModel.favoriteEditor?.takeIf { it.detail === detail } ?: return
    BackHandler(onBack = onDismiss)
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val panelWidth = (maxWidth * 0.42f).coerceIn(280.dp, 380.dp)
        Row(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(Color.Black.copy(alpha = 0.4f))
                    .clickable(onClick = onDismiss)
            )
            Surface(
                modifier = Modifier
                    .width(panelWidth)
                    .fillMaxHeight(),
                color = MaterialTheme.colorScheme.background
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding()
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "选择收藏夹",
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.titleMedium
                        )
                        TextButton(
                            onClick = viewModel::saveFavorites,
                            enabled = !viewModel.savingFavorite && editor.toggledIds.isNotEmpty()
                        ) {
                            Text("保存")
                        }
                    }
                    editor.error?.let {
                        Text(it, color = MaterialTheme.colorScheme.error)
                    }
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val folders = editor.folders ?: return@LazyColumn
                        if (folders.isEmpty()) {
                            item { Text("还没有收藏夹") }
                        }
                        items(folders, key = { it.id }) { folder ->
                            val checked = folder.isSelected != (folder.id in editor.toggledIds)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .toggleable(
                                        checked,
                                        enabled = !viewModel.savingFavorite,
                                        role = Role.Checkbox
                                    ) {
                                        viewModel.toggleFavoriteFolder(folder.id)
                                    },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = folder.title,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = null,
                                    enabled = !viewModel.savingFavorite
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
