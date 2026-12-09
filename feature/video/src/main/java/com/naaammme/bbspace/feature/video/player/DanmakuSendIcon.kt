package com.naaammme.bbspace.feature.video.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 二改新增：弹幕发送按钮图标
 *
 * 照搬 BiliPai PiliPlusDanmakuSendIcon：圆角方框 + 两条"天线" + 中间"弹"字 +
 * 右下角发送箭头，纯 Canvas 绘制，不依赖自定义字体
 */
@Composable
internal fun DanmakuSendIcon(
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    tint: Color = Color.White
) {
    Box(
        modifier = modifier
            .size(size)
            .clearAndSetSemantics { contentDescription = "发弹幕" }
    ) {
        Canvas(Modifier.matchParentSize()) {
            scale(this.size.width / 24f, this.size.height / 24f, pivot = Offset.Zero) {
                translate(left = 0.75f, top = -0.5f) {
                    // 圆角方框（弹幕窗口）
                    val frame = Path().apply {
                        moveTo(19f, 13f)
                        lineTo(19f, 10f)
                        quadraticBezierTo(19f, 6f, 15f, 6f)
                        lineTo(6f, 6f)
                        quadraticBezierTo(2f, 6f, 2f, 10f)
                        lineTo(2f, 17f)
                        quadraticBezierTo(2f, 21f, 6f, 21f)
                        lineTo(12f, 21f)
                    }
                    drawPath(frame, tint, style = Stroke(1.8f))
                    // 两条天线
                    drawLine(tint, Offset(7f, 2f), Offset(10f, 6f), 1.8f)
                    drawLine(tint, Offset(15f, 2f), Offset(12f, 6f), 1.8f)
                    // 右下角发送箭头
                    val arrow = Path().apply {
                        moveTo(18f, 15f)
                        lineTo(23f, 19f)
                        lineTo(18f, 23f)
                        lineTo(18f, 20f)
                        lineTo(15f, 20f)
                        lineTo(15f, 18f)
                        lineTo(18f, 18f)
                        close()
                    }
                    drawPath(arrow, tint)
                }
            }
        }
        // 方框内的"弹"字
        Box(
            modifier = Modifier
                .offset(x = size * (2.75f / 24f), y = size * (5.5f / 24f))
                .size(width = size * (17f / 24f), height = size * (15f / 24f)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "弹",
                color = tint,
                fontSize = (size.value * 0.48f).sp,
                lineHeight = (size.value * 0.54f).sp,
                fontWeight = FontWeight.Medium,
                style = MaterialTheme.typography.labelSmall.copy(
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                )
            )
        }
    }
}
