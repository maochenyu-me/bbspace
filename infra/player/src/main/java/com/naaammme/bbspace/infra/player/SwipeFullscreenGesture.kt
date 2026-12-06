package com.naaammme.bbspace.infra.player

// 二改新增：中部竖向滑动切换全屏的可复用手势检测器
// 供直播（LivePlayerPane）、下载（DownloadPlayerPane）等没有既有手势基础设施的播放器叠加使用；
// 视频播放器（VideoPlayerPane）走 videoGestures 内部集成，不叠加本检测器（避免事件竞争）。
// 只识别画面中部竖向拖动，达到阈值后按是否全屏 + 方向反转回调切换。

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.unit.dp

/** 中部竖向滑动切换全屏的拖动阈值，参照 BiliPai 用 50dp。跨模块（feature/video 手势）需要访问，保持 public */
val SwipeFullscreenThresholdDp = 50.dp

/**
 * 在画面中部竖向滑动切换全屏。
 * @param enabled 总开关（关闭时不响应）
 * @param isFullscreen 当前是否全屏，决定触发方向
 * @param reverse 方向反转：false=非全屏上滑进全屏/全屏下滑退出，true=反之
 * @param onToggleFullscreen 达到阈值后回调，调用方负责执行实际的全屏切换
 * @param sideZoneFraction 两侧分区占宽度比例，仅中间区域响应（与亮度/音量手势分区一致）
 */
fun Modifier.centerSwipeFullscreenGesture(
    enabled: Boolean,
    isFullscreen: Boolean,
    reverse: Boolean,
    onToggleFullscreen: () -> Unit,
    sideZoneFraction: Float = 0.2f,
): Modifier = this.pointerInput(enabled, isFullscreen, reverse, sideZoneFraction) {
    if (!enabled) return@pointerInput
    val thresholdPx = SwipeFullscreenThresholdDp.toPx()
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        // 起点不在中部区域则不响应（两侧留给亮度/音量，保持分区一致）
        if (resolveSwipeZone(down.position.x, size.width.toFloat(), sideZoneFraction) != PlayerSwipeZone.Center) {
            return@awaitEachGesture
        }
        var totalDragY = 0f
        var drag: PointerInputChange?
        var overSlop = 0f
        // 累积到竖向 touch slop 才认定为竖向拖动
        do {
            drag = awaitVerticalTouchSlopOrCancellation(down.id) { change, over ->
                change.consume()
                overSlop = over
            }
        } while (drag != null && !drag.isConsumed)
        if (drag == null) return@awaitEachGesture
        totalDragY += overSlop
        // 持续跟踪拖动直到手指抬起或取消；isFullscreen 作为 pointerInput key，切换后自动重启
        val completed = verticalDrag(drag.id) { change ->
            totalDragY += change.positionChange().y
            change.consume()
        }
        if (completed && shouldToggleFullscreenBySwipe(
                isFullscreen = isFullscreen,
                reverseGesture = reverse,
                totalDragY = totalDragY,
                thresholdPx = thresholdPx
            )
        ) {
            onToggleFullscreen()
        }
    }
}
