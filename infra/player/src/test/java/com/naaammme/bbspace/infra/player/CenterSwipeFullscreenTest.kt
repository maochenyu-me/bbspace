package com.naaammme.bbspace.infra.player

// 二改新增：中部滑动切换全屏判定逻辑的单元测试
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CenterSwipeFullscreenTest {

    // ---- resolveSwipeZone：按按下起点 X 判断分区 ----
    @Test
    fun `左侧区域归为亮度区`() {
        // 宽度 1000，起点 x=150 => 15% => 亮度
        assertEquals(PlayerSwipeZone.Brightness, resolveSwipeZone(150f, 1000f))
    }

    @Test
    fun `右侧区域归为音量区`() {
        // 起点 x=850 => 85% => 音量
        assertEquals(PlayerSwipeZone.Volume, resolveSwipeZone(850f, 1000f))
    }

    @Test
    fun `中间归为全屏功能区`() {
        assertEquals(PlayerSwipeZone.Center, resolveSwipeZone(500f, 1000f))
        assertEquals(PlayerSwipeZone.Center, resolveSwipeZone(250f, 1000f))
        assertEquals(PlayerSwipeZone.Center, resolveSwipeZone(750f, 1000f))
    }

    @Test
    fun `宽度非法时归为中央不误触两侧`() {
        assertEquals(PlayerSwipeZone.Center, resolveSwipeZone(0f, 0f))
    }

    // ---- shouldToggleFullscreenBySwipe：阈值触发判定 ----
    private val threshold = 50f

    @Test
    fun `非全屏上滑超阈值进全屏`() {
        // 上滑 totalDragY 为负
        assertTrue(shouldToggleFullscreenBySwipe(false, false, -60f, threshold))
    }

    @Test
    fun `非全屏上滑未达阈值不触发`() {
        assertFalse(shouldToggleFullscreenBySwipe(false, false, -40f, threshold))
    }

    @Test
    fun `全屏下滑超阈值退全屏`() {
        // 下滑 totalDragY 为正
        assertTrue(shouldToggleFullscreenBySwipe(true, false, 60f, threshold))
    }

    @Test
    fun `全屏下滑未达阈值不触发`() {
        assertFalse(shouldToggleFullscreenBySwipe(true, false, 40f, threshold))
    }

    @Test
    fun `反向时非全屏下滑进全屏`() {
        assertTrue(shouldToggleFullscreenBySwipe(false, true, 60f, threshold))
        // 反向时非全屏上滑不触发
        assertFalse(shouldToggleFullscreenBySwipe(false, true, -60f, threshold))
    }

    @Test
    fun `反向时全屏上滑退全屏`() {
        assertTrue(shouldToggleFullscreenBySwipe(true, true, -60f, threshold))
        // 反向时全屏下滑不触发
        assertFalse(shouldToggleFullscreenBySwipe(true, true, 60f, threshold))
    }

    @Test
    fun `阈值非法时不触发`() {
        assertFalse(shouldToggleFullscreenBySwipe(false, false, -100f, 0f))
    }

    // ---- fullscreenSwipeHintFraction：跟随提示进度 ----
    @Test
    fun `非全屏上滑提示进度随距离增长并封顶`() {
        assertEquals(0.5f, fullscreenSwipeHintFraction(false, false, -25f, threshold), 0.01f)
        assertEquals(1f, fullscreenSwipeHintFraction(false, false, -60f, threshold), 0.01f)
    }

    @Test
    fun `非全屏反方向拖动提示为0`() {
        assertEquals(0f, fullscreenSwipeHintFraction(false, false, 30f, threshold), 0.01f)
    }

    @Test
    fun `全屏下滑提示进度为正`() {
        assertEquals(0.6f, fullscreenSwipeHintFraction(true, false, 30f, threshold), 0.01f)
    }

    @Test
    fun `反向时方向语义跟随反转`() {
        // 反向非全屏：下滑触发，下滑提示为正
        assertEquals(0.6f, fullscreenSwipeHintFraction(false, true, 30f, threshold), 0.01f)
        // 反向非全屏：上滑提示为0
        assertEquals(0f, fullscreenSwipeHintFraction(false, true, -30f, threshold), 0.01f)
    }
}
