package com.naaammme.bbspace.feature.settings.audioVideo

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.naaammme.bbspace.core.designsystem.component.SettingActionCard
import com.naaammme.bbspace.core.designsystem.component.SettingSectionHeader
import com.naaammme.bbspace.core.designsystem.component.SettingsPageScaffold
import com.naaammme.bbspace.core.model.VideoCodec
import com.naaammme.bbspace.core.settings.PlaybackPrefs
import com.naaammme.bbspace.core.settings.Setting
import com.naaammme.bbspace.core.settings.SponsorBlockCategory
import com.naaammme.bbspace.core.settings.SponsorBlockMode
import com.naaammme.bbspace.feature.settings.SettingDialogChoice
import com.naaammme.bbspace.feature.settings.SettingSwitch

@Composable
fun AudioVideoSettingsScreen(
    onBack: () -> Unit,
    prefs: PlaybackPrefs
) {
    val mode by prefs.sponsorBlockMode.flow.collectAsStateWithLifecycle(prefs.sponsorBlockMode.current)
    // 二改新增：中部滑动全屏主开关状态，控制方向反转项是否可用
    val swipeFullscreenEnabled by prefs.centerSwipeFullscreenEnabled.flow.collectAsStateWithLifecycle(
        prefs.centerSwipeFullscreenEnabled.current
    )
    SettingsPageScaffold(title = "音视频设置", onBack = onBack) {
        item(key = "header_quality") {
            SettingSectionHeader("画质")
        }
        item(key = "enable_hdr_8k") {
            SettingSwitch(
                title = "启用 HDR 和 8K",
                subtitle = "允许请求 HDR 和 8K 视频流（如果视频支持）",
                setting = prefs.enableHdrAnd8k
            )
        }
        item(key = "header_local") {
            SettingSectionHeader("本地选择")
        }
        item(key = "default_video_quality") {
            SettingDialogChoice(
                title = "默认视频画质",
                dialogTitle = "选择默认视频画质",
                setting = prefs.defaultVideoQuality,
                options = VIDEO_QUALITIES,
                label = ::videoQualityName
            )
        }
        item(key = "default_audio_quality") {
            SettingDialogChoice(
                title = "默认音频质量",
                dialogTitle = "选择默认音频质量",
                setting = prefs.defaultAudioQuality,
                options = AUDIO_QUALITIES,
                label = ::audioQualityName
            )
        }
        item(key = "header_other") {
            SettingSectionHeader("其他")
        }
        item(key = "sponsor_block") {
            SettingDialogChoice(
                title = "空降助手",
                subtitle = "使用BilibiliSponsorBlock跳过视频内广告",
                dialogTitle = "跳过视频片段",
                setting = prefs.sponsorBlockMode,
                options = SponsorBlockMode.entries,
                label = {
                    when (it) {
                        SponsorBlockMode.Off -> "关闭"
                        SponsorBlockMode.Manual -> "手动跳过"
                        SponsorBlockMode.Automatic -> "自动跳过"
                    }
                },
                keyOf = SponsorBlockMode::name
            )
        }
        if (mode != SponsorBlockMode.Off) {
            item(key = "sponsor_block_categories") {
                SponsorBlockCategorySetting(prefs.sponsorBlockCategories)
            }
        }
        item(key = "preferred_codec") {
            SettingDialogChoice(
                title = "优先编码格式",
                dialogTitle = "选择优先编码格式",
                setting = prefs.preferredCodec,
                options = VideoCodec.entries,
                label = VideoCodec::label,
                keyOf = VideoCodec::name
            )
        }
        item(key = "force_https") {
            SettingSwitch(
                title = "使用https播放",
                subtitle = "强制请求 HTTPS 播放地址",
                setting = prefs.forceHttps
            )
        }
        item(key = "need_trial") {
            SettingSwitch(
                title = "需要4k",
                setting = prefs.needTrial
            )
        }
        item(key = "enable_web_playback") {
            SettingSwitch(
                title = "免登录看1080p",
                subtitle = "打开就算不登录也能看1080p喵",
                setting = prefs.enableWebPlayback
            )
        }
        // 二改新增：中部滑动切换全屏开关 + 方向反转（默认关闭）
        item(key = "header_gesture") {
            SettingSectionHeader("手势")
        }
        item(key = "center_swipe_fullscreen") {
            SettingSwitch(
                title = "中部滑动切换全屏",
                subtitle = "在画面中部竖向滑动进入/退出全屏，适配直播与下载视频",
                setting = prefs.centerSwipeFullscreenEnabled
            )
        }
        item(key = "fullscreen_swipe_reverse") {
            SettingSwitch(
                title = "全屏滑动手势方向反转",
                subtitle = "开启后：下滑进全屏、上滑退全屏（默认上滑进全屏、下滑退全屏）",
                setting = prefs.fullscreenSwipeReverse,
                enabled = swipeFullscreenEnabled
            )
        }
        // 二改新增：竖屏全屏弹幕开关/发送按钮位置（默认顶栏，开启后移到底部控制栏）
        item(key = "danmaku_buttons_at_bottom") {
            SettingSwitch(
                title = "竖屏全屏弹幕按钮放底部",
                subtitle = "开启后：竖屏全屏时弹幕开关和发送按钮移到底部控制栏（默认在顶栏）",
                setting = prefs.danmakuButtonsAtBottom
            )
        }
        // 二改新增：高能进度条开关（弹幕密度山脊，默认关闭）
        item(key = "header_progress") {
            SettingSectionHeader("进度条")
        }
        item(key = "energy_progress_bar") {
            SettingSwitch(
                title = "是否开启高能进度条",
                subtitle = "在进度条上叠加弹幕密度山脊曲线，高亮高能片段（开启后播放时加载弹幕数据）",
                setting = prefs.energyProgressBar
            )
        }
    }
}

@Composable
private fun SponsorBlockCategorySetting(setting: Setting<Int>) {
    val selected by setting.flow.collectAsStateWithLifecycle(setting.current)
    var draft by rememberSaveable { mutableStateOf<Int?>(null) }
    val categories = SponsorBlockCategory.entries
    SettingActionCard(
        title = "跳过类型",
        valueText = "已选 ${categories.count { selected and it.bit != 0 }} 项",
        onClick = { draft = selected }
    )
    val selection = draft ?: return
    AlertDialog(
        onDismissRequest = { draft = null },
        title = { Text("跳过类型") },
        text = {
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 360.dp)) {
                items(categories, key = SponsorBlockCategory::code) { category ->
                    val checked = selection and category.bit != 0
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .toggleable(checked, role = Role.Checkbox) { draft = selection xor category.bit },
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier.size(12.dp)
                                .background(Color(category.color), MaterialTheme.shapes.extraSmall)
                        )
                        Text(category.label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        Checkbox(checked = checked, onCheckedChange = null)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                setting.commit(selection)
                draft = null
            }) { Text("保存") }
        },
        dismissButton = {
            TextButton(onClick = { draft = null }) { Text("取消") }
        }
    )
}

private val VIDEO_QUALITIES = listOf(16, 32, 64, 80, 112, 116, 120, 125, 126, 127)
private val AUDIO_QUALITIES = listOf(0, 30216, 30232, 30280, 30250, 30251)

private fun videoQualityName(quality: Int): String = when (quality) {
    16 -> "360P"
    32 -> "480P"
    64 -> "720P"
    80 -> "1080P"
    112 -> "1080P+"
    116 -> "1080P 60fps"
    120 -> "4K"
    125 -> "HDR"
    126 -> "杜比视界"
    127 -> "8K"
    else -> "未知"
}

private fun audioQualityName(quality: Int): String = when (quality) {
    0 -> "自动"
    30216 -> "64K"
    30232 -> "132K"
    30280 -> "192K"
    30250 -> "杜比全景声"
    30251 -> "Hi-Res 无损"
    else -> "未知"
}
