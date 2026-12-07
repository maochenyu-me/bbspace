package com.naaammme.bbspace.playback

import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import com.naaammme.bbspace.core.designsystem.component.BiliAsyncImage
import com.naaammme.bbspace.core.designsystem.component.BiliImageVariant
import com.naaammme.bbspace.core.designsystem.icon.AppIcons
import com.naaammme.bbspace.infra.player.PlayerViewTargetBinder

@OptIn(UnstableApi::class)
@Composable
internal fun InAppMiniPlayer(
    player: Player?,
    target: StreamPlaybackTarget,
    sessionState: StreamPlaybackSessionState,
    onExpand: () -> Unit,
    onTogglePlay: () -> Unit,
    onClose: () -> Unit,
    // 二改新增：PiP 模式下按钮常驻显示（PiP 不经过 controls 槽位，需内嵌按钮且首次点按即可点）
    showControls: Boolean = false
) {
    val context = LocalContext.current
    val playerView = remember(context) {
        PlayerView(context).apply {
            useController = false
            setEnableComposeSurfaceSyncWorkaround(true)
            setKeepContentOnPlayerReset(true)
        }
    }
    val liveCover = (target as? StreamPlaybackTarget.Live)?.route?.cover

    DisposableEffect(playerView) {
        onDispose {
            PlayerViewTargetBinder.unbind(playerView)
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        shape = MaterialTheme.shapes.large,
        color = Color.Black
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // 二改修复：点击扩大绑在视频层本身，按钮放上层不再被拦截
            AndroidView(
                factory = { playerView },
                update = { view ->
                    PlayerViewTargetBinder.bind(view, player)
                    view.keepScreenOn = sessionState.playWhenReady
                },
                modifier = Modifier
                    .fillMaxSize()
                    .clickable { onExpand() }
            )
            if (!sessionState.hasRenderedFirstFrame && !liveCover.isNullOrBlank()) {
                BiliAsyncImage(
                    url = liveCover,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable { onExpand() },
                    variant = BiliImageVariant.Banner
                )
            }
            // 二改新增：PiP 模式按钮常驻显示，首次点按即可点展开/暂停/关闭
            if (showControls) {
                InAppMiniPlayerControls(
                    sessionState = sessionState,
                    onExpand = onExpand,
                    onTogglePlay = onTogglePlay,
                    onClose = onClose,
                    showExpand = true
                )
            }
        }
    }
}

// 二改新增：小窗/PiP 控制按钮（暂停 + 关闭 + 展开回全屏），由 DraggableMiniPlayerHost 的
// controls 槽位或 PiP 模式内嵌渲染，放在 draggable 层之外避免拖动手势拦截按钮点击
@Composable
internal fun InAppMiniPlayerControls(
    sessionState: StreamPlaybackSessionState,
    onExpand: () -> Unit,
    onTogglePlay: () -> Unit,
    onClose: () -> Unit,
    // PiP 模式点展开回全屏；应用内小窗已有独立全屏逻辑，默认隐藏此按钮
    showExpand: Boolean = false
) {
    // 二改修复：Row 不占满整层，只让按钮区域可点，空白处仍可点扩大
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.Bottom
    ) {
        if (showExpand) {
            IconButton(onClick = onExpand) {
                Icon(
                    imageVector = ExpandToFullscreenIcon,
                    contentDescription = "展开回全屏",
                    tint = Color.White
                )
            }
        }
        IconButton(onClick = onTogglePlay) {
            Icon(
                imageVector = if (sessionState.isPlaying) AppIcons.Pause else Icons.Default.PlayArrow,
                contentDescription = if (sessionState.isPlaying) "暂停" else "播放",
                tint = Color.White
            )
        }
        IconButton(onClick = onClose) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "关闭",
                tint = Color.White
            )
        }
    }
}

// 二改新增：PiP 展开回全屏图标（icons-core 无 Launch，用自定义矢量）
private val ExpandToFullscreenIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "ExpandToFullscreen",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        // 四角向外箭头：左上、右上、左下、右下
        path(
            stroke = SolidColor(Color.White),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            // 左上
            moveTo(3f, 9f); lineTo(3f, 3f); lineTo(9f, 3f)
            // 右上
            moveTo(15f, 3f); lineTo(21f, 3f); lineTo(21f, 9f)
            // 右下
            moveTo(21f, 15f); lineTo(21f, 21f); lineTo(15f, 21f)
            // 左下
            moveTo(9f, 21f); lineTo(3f, 21f); lineTo(3f, 15f)
        }
    }.build()
}
