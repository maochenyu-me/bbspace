package com.naaammme.bbspace.core.designsystem.icon

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

object AppIcons {
    private val blackFill = SolidColor(Color.Black)

    private fun icon(name: String, vw: Float = 24f, vh: Float = 24f, build: ImageVector.Builder.() -> Unit): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, vw, vh).apply(build).build()

    val Pause: ImageVector by lazy {
        icon("Pause", 256f, 256f) {
            path(fill = blackFill) {
                moveTo(168f, 40f)
                horizontalLineTo(192f)
                arcTo(16f, 16f, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 208f, y1 = 56f)
                verticalLineTo(200f)
                arcTo(16f, 16f, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 192f, y1 = 216f)
                horizontalLineTo(168f)
                arcTo(16f, 16f, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 152f, y1 = 200f)
                verticalLineTo(56f)
                arcTo(16f, 16f, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 168f, y1 = 40f)
                close()
            }
            path(fill = blackFill) {
                moveTo(64f, 40f)
                horizontalLineTo(88f)
                arcTo(16f, 16f, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 104f, y1 = 56f)
                verticalLineTo(200f)
                arcTo(16f, 16f, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 88f, y1 = 216f)
                horizontalLineTo(64f)
                arcTo(16f, 16f, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 48f, y1 = 200f)
                verticalLineTo(56f)
                arcTo(16f, 16f, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 64f, y1 = 40f)
                close()
            }
        }
    }

    val ThumbUpFilled: ImageVector by lazy { thumbUpIcon("ThumbUpFilled", filled = true) }
    val ThumbUpOutline: ImageVector by lazy { thumbUpIcon("ThumbUpOutline", filled = false) }

    // 二改新增：ThumbDown 通过垂直翻转 ThumbUp 的 y 坐标实现 (y' = 24 - y)
    val ThumbDownFilled: ImageVector by lazy { thumbDownIcon("ThumbDownFilled", filled = true) }
    val ThumbDownOutline: ImageVector by lazy { thumbDownIcon("ThumbDownOutline", filled = false) }

    // 二改新增：收藏星形图标
    val StarFilled: ImageVector by lazy { starIcon("StarFilled", filled = true) }
    val StarOutline: ImageVector by lazy { starIcon("StarOutline", filled = false) }

    // 二改新增：投币图标（圆形硬币 + B 字）
    val Coin: ImageVector by lazy { coinIcon("Coin") }

    // 二改新增：分享图标（向上箭头）
    val Share: ImageVector by lazy { shareIcon("Share") }

    // 二改新增：下载图标（向下箭头 + 底部托盘）
    val Download: ImageVector by lazy { downloadIcon("Download") }

    // 二改新增：评论图标（气泡）
    val Comment: ImageVector by lazy { commentIcon("Comment") }

    private fun thumbUpIcon(name: String, filled: Boolean): ImageVector = icon(name) {
        path(
            fill = if (filled) blackFill else null,
            stroke = blackFill,
            strokeLineWidth = 1.6f,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(2.75f, 10.5f)
            horizontalLineTo(6f)
            verticalLineTo(20f)
            horizontalLineTo(2.75f)
            close()
            moveTo(8.5f, 10.5f)
            lineTo(13.1f, 4.65f)
            curveTo(13.55f, 4.07f, 14.5f, 4.4f, 14.5f, 5.15f)
            verticalLineTo(9f)
            horizontalLineTo(19.5f)
            curveTo(20.7f, 9f, 21.6f, 10.15f, 21.3f, 11.3f)
            lineTo(19.5f, 18.5f)
            curveTo(19.28f, 19.38f, 18.5f, 20f, 17.6f, 20f)
            horizontalLineTo(8.5f)
            close()
        }
    }

    // 二改新增：ThumbDown 路径（垂直翻转 ThumbUp，y'=24-y）
    private fun thumbDownIcon(name: String, filled: Boolean): ImageVector = icon(name) {
        path(
            fill = if (filled) blackFill else null,
            stroke = blackFill,
            strokeLineWidth = 1.6f,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(2.75f, 13.5f)
            horizontalLineTo(6f)
            verticalLineTo(4f)
            horizontalLineTo(2.75f)
            close()
            moveTo(8.5f, 13.5f)
            lineTo(13.1f, 19.35f)
            curveTo(13.55f, 19.93f, 14.5f, 19.6f, 14.5f, 18.85f)
            verticalLineTo(15f)
            horizontalLineTo(19.5f)
            curveTo(20.7f, 15f, 21.6f, 13.85f, 21.3f, 12.7f)
            lineTo(19.5f, 5.5f)
            curveTo(19.28f, 4.62f, 18.5f, 4f, 17.6f, 4f)
            horizontalLineTo(8.5f)
            close()
        }
    }

    // 二改新增：五角星图标
    private fun starIcon(name: String, filled: Boolean): ImageVector = icon(name) {
        path(
            fill = if (filled) blackFill else null,
            stroke = blackFill,
            strokeLineWidth = 1.6f,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(12f, 2.5f)
            lineTo(14.9f, 8.4f)
            lineTo(21.4f, 9.3f)
            lineTo(16.7f, 13.9f)
            lineTo(17.8f, 20.4f)
            lineTo(12f, 17.3f)
            lineTo(6.2f, 20.4f)
            lineTo(7.3f, 13.9f)
            lineTo(2.6f, 9.3f)
            lineTo(9.1f, 8.4f)
            close()
        }
    }

    // 二改新增：硬币图标（圆 + 竖线代表 B 站投币）
    private fun coinIcon(name: String): ImageVector = icon(name) {
        path(
            fill = null,
            stroke = blackFill,
            strokeLineWidth = 1.6f,
            strokeLineJoin = StrokeJoin.Round
        ) {
            // 外圆
            arcTo(
                horizontalEllipseRadius = 8f,
                verticalEllipseRadius = 8f,
                theta = 0f,
                isMoreThanHalf = false,
                isPositiveArc = true,
                x1 = 12f, y1 = 20f
            )
            arcTo(
                horizontalEllipseRadius = 8f,
                verticalEllipseRadius = 8f,
                theta = 0f,
                isMoreThanHalf = false,
                isPositiveArc = true,
                x1 = 12f, y1 = 4f
            )
            close()
            // 中间竖线（硬币纹理）
            moveTo(12f, 8f)
            lineTo(12f, 16f)
        }
    }

    // 二改新增：分享图标（向上箭头 + 底部托盘）
    private fun shareIcon(name: String): ImageVector = icon(name) {
        path(
            fill = null,
            stroke = blackFill,
            strokeLineWidth = 1.6f,
            strokeLineJoin = StrokeJoin.Round,
            strokeLineCap = StrokeCap.Round
        ) {
            // 底部托盘
            moveTo(6f, 14f)
            lineTo(6f, 20f)
            lineTo(18f, 20f)
            lineTo(18f, 14f)
            // 向上箭头
            moveTo(12f, 16f)
            lineTo(12f, 4f)
            moveTo(8f, 8f)
            lineTo(12f, 4f)
            lineTo(16f, 8f)
        }
    }

    // 二改新增：下载图标（向下箭头 + 底部托盘）
    private fun downloadIcon(name: String): ImageVector = icon(name) {
        path(
            fill = null,
            stroke = blackFill,
            strokeLineWidth = 1.6f,
            strokeLineJoin = StrokeJoin.Round,
            strokeLineCap = StrokeCap.Round
        ) {
            // 底部托盘
            moveTo(6f, 14f)
            lineTo(6f, 20f)
            lineTo(18f, 20f)
            lineTo(18f, 14f)
            // 向下箭头
            moveTo(12f, 4f)
            lineTo(12f, 16f)
            moveTo(8f, 12f)
            lineTo(12f, 16f)
            lineTo(16f, 12f)
        }
    }

    // 二改新增：评论图标（对话气泡）
    private fun commentIcon(name: String): ImageVector = icon(name) {
        path(
            fill = null,
            stroke = blackFill,
            strokeLineWidth = 1.6f,
            strokeLineJoin = StrokeJoin.Round
        ) {
            // 气泡主体（圆角矩形 + 左下尖角）
            moveTo(4f, 5f)
            lineTo(20f, 5f)
            arcTo(1.5f, 1.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 21f, y1 = 6.5f)
            lineTo(21f, 15.5f)
            arcTo(1.5f, 1.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 19.5f, y1 = 17f)
            lineTo(10f, 17f)
            lineTo(6f, 20f)
            lineTo(6f, 17f)
            lineTo(4.5f, 17f)
            arcTo(1.5f, 1.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 3f, y1 = 15.5f)
            lineTo(3f, 6.5f)
            arcTo(1.5f, 1.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 4f, y1 = 5f)
            close()
        }
    }

}
