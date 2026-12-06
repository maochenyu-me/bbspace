package com.naaammme.bbspace.infra.player

// 二改新增：中部竖向滑动切换全屏的纯判定逻辑，供视频/直播/下载三处播放器复用
// 判定参照 BiliPai 实现：屏幕左侧=亮度、右侧=音量、中间=全屏功能区；
// 竖向拖动累积距离超过阈值后，按当前是否全屏 + 方向反转开关判定是否切换全屏。

/** 播放器竖向滑动落点分区 */
enum class PlayerSwipeZone { Brightness, Volume, Center }

/**
 * 按按下起点 X 判断落点分区。
 * @param sideZoneFraction 两侧分区占宽度比例（本项目亮度/音量手势用 0.2，即左右各 20%）
 */
fun resolveSwipeZone(
    startX: Float,
    width: Float,
    sideZoneFraction: Float = 0.2f,
): PlayerSwipeZone {
    if (width <= 0f) return PlayerSwipeZone.Center
    val zoneX = startX / width
    return when {
        zoneX < sideZoneFraction -> PlayerSwipeZone.Brightness
        zoneX > 1f - sideZoneFraction -> PlayerSwipeZone.Volume
        else -> PlayerSwipeZone.Center
    }
}

/**
 * 判断一次竖向拖动是否达到切换全屏阈值。
 * 约定：totalDragY < 0 为上滑，> 0 为下滑。
 * 默认（reverse=false）：非全屏上滑进全屏，全屏下滑退全屏。
 * 反向（reverse=true）：非全屏下滑进全屏，全屏上滑退全屏。
 */
fun shouldToggleFullscreenBySwipe(
    isFullscreen: Boolean,
    reverseGesture: Boolean,
    totalDragY: Float,
    thresholdPx: Float,
): Boolean {
    if (thresholdPx <= 0f) return false
    val isSwipeUp = totalDragY < -thresholdPx
    val isSwipeDown = totalDragY > thresholdPx
    return if (!isFullscreen) {
        if (reverseGesture) isSwipeDown else isSwipeUp
    } else {
        if (reverseGesture) isSwipeUp else isSwipeDown
    }
}

/**
 * 拖动跟随提示进度 0..1，方向判定与 [shouldToggleFullscreenBySwipe] 一致。
 * 朝触发方向拖动返回 0..1，反向拖动钳为 0（不显示提示）。
 */
fun fullscreenSwipeHintFraction(
    isFullscreen: Boolean,
    reverseGesture: Boolean,
    totalDragY: Float,
    thresholdPx: Float,
): Float {
    if (thresholdPx <= 0f) return 0f
    val effectiveDistance = if (!isFullscreen) {
        if (reverseGesture) totalDragY else -totalDragY
    } else {
        if (reverseGesture) -totalDragY else totalDragY
    }
    return (effectiveDistance / thresholdPx).coerceIn(0f, 1f)
}
