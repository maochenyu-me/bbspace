package com.naaammme.bbspace.feature.video.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 二改新增：播放器控制栏图标（参照 BiliPai）
 *
 * 播放/暂停、全屏/半屏用 Material Icons（与 BiliPai 一致）
 * 弹幕开关用 Canvas 复刻 PiliPlus dm_on/dm_off 弹幕气泡字形
 */

/**
 * 圆形图标按钮容器
 *
 * 半透明白底（alpha 0.16）+ 居中 [content] 图标
 */
@Composable
internal fun CircleIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.16f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

/**
 * 播放图标（BiliPai 用 Material Icons.PlayArrow）
 */
@Composable
internal fun PlayIcon(modifier: Modifier = Modifier, tint: Color = Color.White) {
    Icon(
        imageVector = Icons.Filled.PlayArrow,
        contentDescription = null,
        tint = tint,
        modifier = modifier.size(24.dp)
    )
}

/**
 * 暂停图标（BiliPai 用 Material Icons.Pause）
 */
@Composable
internal fun PauseIcon(modifier: Modifier = Modifier, tint: Color = Color.White) {
    Icon(
        imageVector = Icons.Filled.Pause,
        contentDescription = null,
        tint = tint,
        modifier = modifier.size(24.dp)
    )
}

/**
 * 进入全屏图标（BiliPai 用 Material Icons.Outlined.Fullscreen）
 */
@Composable
internal fun FullscreenIcon(modifier: Modifier = Modifier, tint: Color = Color.White) {
    Icon(
        imageVector = Icons.Outlined.Fullscreen,
        contentDescription = null,
        tint = tint,
        modifier = modifier.size(22.dp)
    )
}

/**
 * 退出全屏图标（BiliPai 用 Material Icons.Outlined.FullscreenExit）
 */
@Composable
internal fun ExitFullscreenIcon(modifier: Modifier = Modifier, tint: Color = Color.White) {
    Icon(
        imageVector = Icons.Outlined.FullscreenExit,
        contentDescription = null,
        tint = tint,
        modifier = modifier.size(22.dp)
    )
}

/**
 * 弹幕开关图标——手绘复刻 PiliPlus dm_on (\uE803) / dm_off (\uE802) 字形
 *
 * 弹幕气泡样式：圆角矩形 + 右下角小指针 + 内部两条短竖线
 * 关闭状态：气泡 + 斜杠贯穿
 *
 * @param isOn true=弹幕开启，false=弹幕关闭（加斜杠）
 */
@Composable
internal fun DanmakuToggleIcon(
    isOn: Boolean,
    modifier: Modifier = Modifier,
    tint: Color = Color.White
) {
    Canvas(modifier.size(24.dp)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = w * 0.075f
        val cornerRadius = CornerRadius(w * 0.15f, w * 0.15f)

        // 气泡主体（圆角矩形，留出下方指针空间）
        val bubbleRect = androidx.compose.ui.geometry.Rect(
            left = w * 0.08f,
            top = h * 0.08f,
            right = w * 0.92f,
            bottom = h * 0.7f
        )
        drawRoundRect(
            color = tint,
            topLeft = Offset(bubbleRect.left, bubbleRect.top),
            size = androidx.compose.ui.geometry.Size(bubbleRect.width, bubbleRect.height),
            cornerRadius = cornerRadius,
            style = Stroke(width = stroke)
        )

        // 气泡右下角小指针（小三角）
        val tailPath = Path().apply {
            moveTo(w * 0.65f, h * 0.7f)
            lineTo(w * 0.72f, h * 0.88f)
            lineTo(w * 0.8f, h * 0.7f)
        }
        drawPath(tailPath, tint, style = Stroke(width = stroke))

        // 气泡内两条短竖线（代表弹幕文字）
        val lineTop = h * 0.28f
        val lineBottom = h * 0.5f
        drawLine(
            color = tint,
            start = Offset(w * 0.35f, lineTop),
            end = Offset(w * 0.35f, lineBottom),
            strokeWidth = stroke * 0.9f
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.65f, lineTop),
            end = Offset(w * 0.65f, lineBottom),
            strokeWidth = stroke * 0.9f
        )

        // 关闭状态：斜杠贯穿
        if (!isOn) {
            drawLine(
                color = Color.White,
                start = Offset(w * 0.05f, h * 0.05f),
                end = Offset(w * 0.95f, h * 0.95f),
                strokeWidth = stroke * 1.6f
            )
        }
    }
}
