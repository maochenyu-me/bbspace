package com.naaammme.bbspace.feature.video.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.naaammme.bbspace.core.designsystem.icon.AppIcons

/**
 * 二改新增：播放器内悬浮操作栏（全屏显示，顶栏下方横排，参照 BiliPai）
 *
 * 按钮自左而右：评论 / 点赞 / 投币 / 收藏 / 分享。图标走图标库（AppIcons），不手绘。
 * 逻辑复用 [com.naaammme.bbspace.feature.video.interaction.VideoInteractionViewModel]。
 */
@Composable
internal fun PlayerActionBar(
    replyCount: String?,
    likeCount: String?,
    isLiked: Boolean,
    canLike: Boolean,
    coinCount: String?,
    hasCoin: Boolean,
    canCoin: Boolean,
    favCount: String?,
    isFavorite: Boolean,
    canFavorite: Boolean,
    shareCount: String?,
    onCommentClick: () -> Unit,
    onLikeClick: () -> Unit,
    onCoinClick: () -> Unit,
    onFavoriteClick: () -> Unit,
    onShareClick: () -> Unit,
    modifier: Modifier = Modifier,
    // 二改新增：竖屏全屏=true（右侧竖排），横屏全屏=false（顶栏下方横排）
    vertical: Boolean = false
) {
    val arrangement = if (vertical) {
        Arrangement.spacedBy(14.dp)
    } else {
        Arrangement.spacedBy(14.dp)
    }

    if (vertical) {
        Column(
            modifier = modifier,
            verticalArrangement = arrangement,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ActionBarItems(
                replyCount = replyCount,
                likeCount = likeCount,
                isLiked = isLiked,
                canLike = canLike,
                coinCount = coinCount,
                hasCoin = hasCoin,
                canCoin = canCoin,
                favCount = favCount,
                isFavorite = isFavorite,
                canFavorite = canFavorite,
                shareCount = shareCount,
                onCommentClick = onCommentClick,
                onLikeClick = onLikeClick,
                onCoinClick = onCoinClick,
                onFavoriteClick = onFavoriteClick,
                onShareClick = onShareClick
            )
        }
    } else {
        Row(
            modifier = modifier,
            horizontalArrangement = arrangement,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ActionBarItems(
                replyCount = replyCount,
                likeCount = likeCount,
                isLiked = isLiked,
                canLike = canLike,
                coinCount = coinCount,
                hasCoin = hasCoin,
                canCoin = canCoin,
                favCount = favCount,
                isFavorite = isFavorite,
                canFavorite = canFavorite,
                shareCount = shareCount,
                onCommentClick = onCommentClick,
                onLikeClick = onLikeClick,
                onCoinClick = onCoinClick,
                onFavoriteClick = onFavoriteClick,
                onShareClick = onShareClick
            )
        }
    }
}

@Composable
private fun ActionBarItems(
    replyCount: String?,
    likeCount: String?,
    isLiked: Boolean,
    canLike: Boolean,
    coinCount: String?,
    hasCoin: Boolean,
    canCoin: Boolean,
    favCount: String?,
    isFavorite: Boolean,
    canFavorite: Boolean,
    shareCount: String?,
    onCommentClick: () -> Unit,
    onLikeClick: () -> Unit,
    onCoinClick: () -> Unit,
    onFavoriteClick: () -> Unit,
    onShareClick: () -> Unit
) {
    PlayerActionItem(
        icon = AppIcons.Comment,
        count = replyCount,
        selected = false,
        contentDescription = "评论",
        onClick = onCommentClick
    )
    if (canLike) {
        PlayerActionItem(
            icon = if (isLiked) AppIcons.ThumbUpFilled else AppIcons.ThumbUpOutline,
            count = likeCount,
            selected = isLiked,
            contentDescription = if (isLiked) "已点赞" else "点赞",
            onClick = onLikeClick
        )
    }
    if (canCoin) {
        PlayerActionItem(
            icon = AppIcons.Coin,
            count = coinCount,
            selected = hasCoin,
            contentDescription = if (hasCoin) "已投币" else "投币",
            onClick = onCoinClick
        )
    }
    if (canFavorite) {
        PlayerActionItem(
            icon = if (isFavorite) AppIcons.StarFilled else AppIcons.StarOutline,
            count = favCount,
            selected = isFavorite,
            contentDescription = if (isFavorite) "已收藏" else "收藏",
            onClick = onFavoriteClick
        )
    }
    PlayerActionItem(
        icon = AppIcons.Share,
        count = shareCount,
        selected = false,
        contentDescription = "分享",
        onClick = onShareClick
    )
}

/**
 * 单个操作项：圆形半透明底 + 居中图标，下方数字角标（无数字时不显示）
 */
@Composable
private fun PlayerActionItem(
    icon: ImageVector,
    count: String?,
    selected: Boolean,
    contentDescription: String,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.35f))
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    onClick = onClick
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (selected) MaterialTheme.colorScheme.primary else Color.White,
                modifier = Modifier.size(22.dp)
            )
        }
        if (!count.isNullOrBlank()) {
            Text(
                text = count,
                color = Color.White,
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}

/**
 * 二改新增：投币对话框（复用 VideoActions 的逻辑：投 1 枚 / 投 2 枚）
 */
@Composable
internal fun PlayerCoinDialog(
    onDismiss: () -> Unit,
    onCoin: (Int) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("投币") },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (count in 1..2) {
                    TextButton(onClick = { onCoin(count) }) { Text("投 $count 枚") }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}
