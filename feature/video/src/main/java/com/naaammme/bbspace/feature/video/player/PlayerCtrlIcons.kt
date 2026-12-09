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
        Box(
            modifier = Modifier.size(size * 0.55f),
            contentAlignment = Alignment.Center
        ) {
            content()
        }
    }
}

/**
 * 播放图标（右向三角）——撑满给定的方形区域
 */
@Composable
internal fun PlayIcon(modifier: Modifier = Modifier, tint: Color = Color.White) {
    Canvas(modifier.size(18.dp)) {
        val w = this.size.width
        val h = this.size.height
        val path = Path().apply {
            moveTo(w * 0.2f, h * 0.1f)
            lineTo(w * 0.85f, h * 0.5f)
            lineTo(w * 0.2f, h * 0.9f)
            close()
        }
        drawPath(path, tint)
    }
}

/**
 * 暂停图标（双竖条）——撑满给定的方形区域
 */
@Composable
internal fun PauseIcon(modifier: Modifier = Modifier, tint: Color = Color.White) {
    Canvas(modifier.size(18.dp)) {
        val w = this.size.width
        val h = this.size.height
        val barWidth = w * 0.22f
        drawRect(tint, topLeft = Offset(w * 0.2f, h * 0.1f), size = Size(barWidth, h * 0.8f))
        drawRect(tint, topLeft = Offset(w * 0.58f, h * 0.1f), size = Size(barWidth, h * 0.8f))
    }
}

/**
 * 进入全屏图标（四角朝外）
 */
@Composable
internal fun FullscreenIcon(modifier: Modifier = Modifier, tint: Color = Color.White) {
    Canvas(modifier.size(18.dp)) {
        val w = this.size.width
        val h = this.size.height
        val arm = w * 0.28f
        val s = Stroke(width = w * 0.1f)
        // 左上角
        drawPath(
            Path().apply { moveTo(0f, arm); lineTo(0f, 0f); lineTo(arm, 0f) },
            tint, style = s
        )
        // 右上角
        drawPath(
            Path().apply { moveTo(w - arm, 0f); lineTo(w, 0f); lineTo(w, arm) },
            tint, style = s
        )
        // 右下角
        drawPath(
            Path().apply { moveTo(w, h - arm); lineTo(w, h); lineTo(w - arm, h) },
            tint, style = s
        )
        // 左下角
        drawPath(
            Path().apply { moveTo(arm, h); lineTo(0f, h); lineTo(0f, h - arm) },
            tint, style = s
        )
    }
}

/**
 * 退出全屏图标（四角朝内）
 */
@Composable
internal fun ExitFullscreenIcon(modifier: Modifier = Modifier, tint: Color = Color.White) {
    Canvas(modifier.size(18.dp)) {
        val w = this.size.width
        val h = this.size.height
        val arm = w * 0.28f
        val s = Stroke(width = w * 0.1f)
        drawPath(
            Path().apply { moveTo(0f, 0f); lineTo(arm, 0f); lineTo(arm, arm) },
            tint, style = s
        )
        drawPath(
            Path().apply { moveTo(w, 0f); lineTo(w, arm); lineTo(w - arm, arm) },
            tint, style = s
        )
        drawPath(
            Path().apply { moveTo(w, h); lineTo(w - arm, h); lineTo(w - arm, h - arm) },
            tint, style = s
        )
        drawPath(
            Path().apply { moveTo(0f, h); lineTo(0f, h - arm); lineTo(arm, h - arm) },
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
    Canvas(modifier.size(22.dp)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = w * 0.09f

        // A 字左腿
        drawLine(
            color = tint,
            start = Offset(w * 0.08f, h * 0.9f),
            end = Offset(w * 0.5f, h * 0.12f),
            strokeWidth = stroke
        )
        // A 字右腿
        drawLine(
            color = tint,
            start = Offset(w * 0.5f, h * 0.12f),
            end = Offset(w * 0.92f, h * 0.9f),
            strokeWidth = stroke
        )
        // A 字横杠
        drawLine(
            color = tint,
            start = Offset(w * 0.22f, h * 0.62f),
            end = Offset(w * 0.78f, h * 0.62f),
            strokeWidth = stroke
        )

        // 关闭时加斜杠
        if (!isOn) {
            drawLine(
                color = Color.White,
                start = Offset(w * 0.05f, h * 0.05f),
                end = Offset(w * 0.95f, h * 0.95f),
                strokeWidth = stroke * 1.3f
            )
        }
    }
}
