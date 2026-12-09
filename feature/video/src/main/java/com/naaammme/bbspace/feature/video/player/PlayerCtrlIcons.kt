package com.naaammme.bbspace.feature.video.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 二改新增：播放器控制栏圆形图标按钮（参照 BiliPai 横屏控制栏）
 *
 * 播放/暂停、全屏/半屏用半透明圆形底 + 白色 Canvas 图标，替代纯文字按钮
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
    size: Dp = 36.dp,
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
 * 播放图标（右向三角）
 */
@Composable
internal fun PlayIcon(modifier: Modifier = Modifier, tint: Color = Color.White) {
    Canvas(modifier.size(16.dp)) {
        val path = Path().apply {
            moveTo(3f, 2f)
            lineTo(13f, 8f)
            lineTo(3f, 14f)
            close()
        }
        drawPath(path, tint)
    }
}

/**
 * 暂停图标（双竖条）
 */
@Composable
internal fun PauseIcon(modifier: Modifier = Modifier, tint: Color = Color.White) {
    Canvas(modifier.size(16.dp)) {
        val barWidth = 3f
        drawRect(tint, topLeft = Offset(3f, 2f), size = Size(barWidth, 12f))
        drawRect(tint, topLeft = Offset(10f, 2f), size = Size(barWidth, 12f))
    }
}

/**
 * 进入全屏图标（四角朝外）
 */
@Composable
internal fun FullscreenIcon(modifier: Modifier = Modifier, tint: Color = Color.White) {
    Canvas(modifier.size(16.dp)) {
        val s = Stroke(1.8f)
        // 左上角
        drawPath(
            Path().apply { moveTo(1f, 5f); lineTo(1f, 1f); lineTo(5f, 1f) },
            tint, style = s
        )
        // 右上角
        drawPath(
            Path().apply { moveTo(11f, 1f); lineTo(15f, 1f); lineTo(15f, 5f) },
            tint, style = s
        )
        // 右下角
        drawPath(
            Path().apply { moveTo(15f, 11f); lineTo(15f, 15f); lineTo(11f, 15f) },
            tint, style = s
        )
        // 左下角
        drawPath(
            Path().apply { moveTo(5f, 15f); lineTo(1f, 15f); lineTo(1f, 11f) },
            tint, style = s
        )
    }
}

/**
 * 退出全屏图标（四角朝内）
 */
@Composable
internal fun ExitFullscreenIcon(modifier: Modifier = Modifier, tint: Color = Color.White) {
    Canvas(modifier.size(16.dp)) {
        val s = Stroke(1.8f)
        drawPath(
            Path().apply { moveTo(1f, 1f); lineTo(5f, 1f); lineTo(5f, 5f) },
            tint, style = s
        )
        drawPath(
            Path().apply { moveTo(15f, 1f); lineTo(15f, 5f); lineTo(11f, 5f) },
            tint, style = s
        )
        drawPath(
            Path().apply { moveTo(15f, 15f); lineTo(11f, 15f); lineTo(11f, 11f) },
            tint, style = s
        )
        drawPath(
            Path().apply { moveTo(1f, 15f); lineTo(1f, 11f); lineTo(5f, 11f) },
            tint, style = s
        )
    }
}

/**
 * 弹幕开关图标（BiliPai 同款"A"字 + 斜杠表示关闭）
 *
 * @param isOn true=弹幕开启（正常 A 字），false=弹幕关闭（A 字加斜杠）
 */
@Composable
internal fun DanmakuToggleIcon(
    isOn: Boolean,
    modifier: Modifier = Modifier,
    tint: Color = Color.White
) {
    Canvas(modifier.size(18.dp)) {
        val s = Stroke(1.6f)

        // A 字左腿：从底部左到顶点
        drawLine(
            color = tint,
            start = Offset(2f, 14f),
            end = Offset(9f, 3f),
            strokeWidth = 1.6f
        )
        // A 字右腿：从顶点到底部右
        drawLine(
            color = tint,
            start = Offset(9f, 3f),
            end = Offset(16f, 14f),
            strokeWidth = 1.6f
        )
        // A 字横杠
        drawLine(
            color = tint,
            start = Offset(4.5f, 10f),
            end = Offset(13.5f, 10f),
            strokeWidth = 1.6f
        )

        // 关闭时加斜杠（从左上到右下）
        if (!isOn) {
            drawLine(
                color = Color.White,
                start = Offset(1f, 1f),
                end = Offset(17f, 17f),
                strokeWidth = 2f
            )
        }
    }
}
