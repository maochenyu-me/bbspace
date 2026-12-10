package com.naaammme.bbspace.feature.video

import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import android.content.res.Configuration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import android.widget.Toast
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import com.naaammme.bbspace.core.model.CommentSubject
import com.naaammme.bbspace.core.model.CommentSubjectTool
import com.naaammme.bbspace.feature.video.detail.VideoDetailPage
import com.naaammme.bbspace.feature.comment.CommentPanel
import com.naaammme.bbspace.feature.video.interaction.VideoFavoriteSheet
import com.naaammme.bbspace.feature.video.interaction.VideoInteractionViewModel
import com.naaammme.bbspace.feature.video.player.PlayerCommentSidebar
import com.naaammme.bbspace.feature.video.player.PlayerFavoriteSidebar
import com.naaammme.bbspace.feature.video.player.VideoPlayerPane
import com.naaammme.bbspace.feature.video.player.VideoSharePanel
import com.naaammme.bbspace.feature.video.player.VideoSharePayload
import java.util.Locale

@Suppress("UnsafeOptInUsageError")
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@UnstableApi
@Composable
fun VideoScreen(
    onBack: () -> Unit,
    onGoHome: () -> Unit,
    downloadSheet: @Composable (onDismiss: () -> Unit) -> Unit,
    viewModel: VideoViewModel,
    interactionViewModel: VideoInteractionViewModel,
    hostExpanded: Boolean = true
) {
    val playback = viewModel.videoState.collectAsStateWithLifecycle()
    val autoRotateFullscreen by viewModel.autoRotateFullscreen.collectAsStateWithLifecycle()
    // 二改新增：播放器内操作栏 -> 评论/收藏面板状态
    var playerCommentsOn by rememberSaveable { mutableStateOf(false) }
    var playerFavoriteOn by rememberSaveable { mutableStateOf(false) }
    // 二改新增：分享面板状态（详情页分享 chip + 播放器分享按钮共用）
    var sharePanelOn by rememberSaveable { mutableStateOf(false) }
    val act = LocalActivity.current
    val windowSizeClass = currentWindowAdaptiveInfo().windowSizeClass
    val isExpandedWidth = windowSizeClass.isWidthAtLeastBreakpoint(840)
    val themeUsesDarkSystemBarIcons = MaterialTheme.colorScheme.background.luminance() > 0.5f
    var isFull by rememberSaveable { mutableStateOf(false) }
    val downloadSheetOn = rememberSaveable { mutableStateOf(false) }
    val fullOn = hostExpanded && isFull
    val isPortraitVideo by remember(playback) {
        derivedStateOf(structuralEqualityPolicy()) {
            val stream = playback.value.currentStream
            (stream?.width ?: 0) in 1..<(stream?.height ?: 0)
        }
    }
    val downloadClick = remember { { downloadSheetOn.value = true } }
    val handleBack = {
        if (fullOn) {
            isFull = false
        } else if (!viewModel.popPage()) {
            onBack()
        } else {
            Unit
        }
    }

    if (hostExpanded) {
        BackHandler {
            handleBack()
        }
    }

    // 二改新增：全屏时详情页不挂载，由 VideoScreen 负责 bindDetail，保证操作栏拿到 detail（半屏交给详情页，避免重复绑定）
    val playerDetail = playback.value.detail
    if (fullOn) {
        SideEffect { interactionViewModel.bindDetail(playerDetail) }
    }

    // 二改新增：评论 subject 派生（全屏时详情页 pager 不在，操作栏评论按钮走这里）
    val playerCommentSubject = remember(playback.value.ids.aid, playback.value.src) {
        val aid = playback.value.ids.aid.takeIf { it > 0L }
        val src = playback.value.src
        if (aid != null && src != null) CommentSubjectTool.video(aid, src) else null
    }

    // 二改新增：分享 payload 派生（详情页分享 chip + 播放器分享按钮共用同一数据）
    val sharePayload = remember(playback.value.ids.bvid, playback.value.detail) {
        val bvid = playback.value.ids.bvid
        val detail = playback.value.detail
        if (!bvid.isNullOrBlank() && detail != null) {
            VideoSharePayload(
                title = detail.title,
                bvid = bvid,
                coverUrl = detail.cover.orEmpty(),
                upName = detail.owner?.name.orEmpty(),
                playCountText = detail.stat?.view.orEmpty()
            )
        } else null
    }
    val openSharePanel = { if (sharePayload != null) sharePanelOn = true }

    // 二改新增：全屏时操作反馈 toast（横屏详情页不挂载，toast 由 VideoScreen 收集；fullOn 作为 key，进出全屏切换收集者）
    val playerToastContext = LocalContext.current.applicationContext
    LaunchedEffect(interactionViewModel, playerToastContext, fullOn) {
        if (fullOn) {
            interactionViewModel.messages.collect { message ->
                Toast.makeText(playerToastContext, message, Toast.LENGTH_SHORT).show()
            }
        }
    }

    LaunchedEffect(hostExpanded) {
        if (!hostExpanded) {
            downloadSheetOn.value = false
        }
    }

    if (act != null) {
        val win = act.window
        val ctrl = remember(win) { WindowInsetsControllerCompat(win, win.decorView) }
        val restoreLightSystemBars by rememberUpdatedState(themeUsesDarkSystemBarIcons)

        LaunchedEffect(ctrl, fullOn, isExpandedWidth, themeUsesDarkSystemBarIcons) {
            ctrl.isAppearanceLightStatusBars =
                !fullOn && isExpandedWidth && themeUsesDarkSystemBarIcons
            ctrl.isAppearanceLightNavigationBars = !fullOn && themeUsesDarkSystemBarIcons

            if (fullOn) {
                ctrl.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                ctrl.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                ctrl.show(WindowInsetsCompat.Type.systemBars())
            }
        }

        DisposableEffect(ctrl) {
            onDispose {
                ctrl.isAppearanceLightStatusBars = restoreLightSystemBars
                ctrl.isAppearanceLightNavigationBars = restoreLightSystemBars
                ctrl.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    val lockLandscape = fullOn && autoRotateFullscreen && !isPortraitVideo
    DisposableEffect(act, lockLandscape) {
        act?.requestedOrientation = if (lockLandscape) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        onDispose { }
    }

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize()
    ) {
        val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val playerTopPad = 16.dp
        val playerGap = 16.dp
        val compactVideoH = maxWidth * (9f / 16f)
        val compactPlayerSpaceH = statusTop + compactVideoH
        val expandedContentW = (maxWidth - (playerTopPad * 2) - playerGap).coerceAtLeast(0.dp)
        val expandedPlayerW = expandedContentW * 0.54f
        val expandedDetailW = (expandedContentW - expandedPlayerW).coerceAtLeast(0.dp)
        val expandedPlayerH = (maxHeight - statusTop - (playerTopPad * 2)).coerceAtLeast(0.dp)
        // 二改新增：实际屏幕方向（竖屏全屏 vs 横屏全屏），决定评论/收藏面板从底部还是右侧弹出
        val isPortraitScreen = maxWidth < maxHeight
        // 二改修复：非全屏横屏也走展开式「左视频右详情」布局
        //   手机横屏宽度多落在 medium（<840dp）区间，isExpandedWidth 为 false 会误入竖屏紧凑布局导致错乱。
        //   expandedLayout = 宽屏 或 非全屏横屏（半屏横屏时保持左视频右详情，参照 BiliPai 不旋转回竖屏）
        val expandedLayout = isExpandedWidth || (!fullOn && !isPortraitScreen)

        Box(modifier = Modifier.fillMaxSize()) {
            if (hostExpanded && !fullOn) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                )
            }

            // 二改修复：黑色紧凑背景只在非展开（竖屏紧凑）布局时铺，横屏半屏走展开式不铺这块黑底
            if (hostExpanded && !fullOn && !expandedLayout) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(compactPlayerSpaceH)
                        .background(Color.Black)
                )
            }

            // 播放器宿主只在这里出现一次，进出全屏只改它的尺寸，避免重建 PlayerView 和弹幕会话
            VideoPlayerPane(
                modifier = when {
                    !hostExpanded || fullOn -> Modifier.fillMaxSize()
                    expandedLayout -> Modifier
                        .padding(start = playerTopPad, top = statusTop + playerTopPad)
                        .width(expandedPlayerW)
                        .height(expandedPlayerH)
                        .clip(MaterialTheme.shapes.extraLarge)

                    else -> Modifier
                        .fillMaxWidth()
                        .padding(top = statusTop)
                        .height(compactVideoH)
                },
                viewModel = viewModel,
                playback = playback,
                isFull = fullOn,
                onToggleFull = { isFull = !isFull },
                onBackClick = handleBack,
                onGoHome = onGoHome,
                // 二改新增：注入交互 VM 供播放器内操作栏使用
                interactionViewModel = interactionViewModel,
                onOpenComments = { playerCommentsOn = true },
                onOpenFavoritePanel = { playerFavoriteOn = true },
                // 二改新增：播放器分享按钮 -> 打开分享面板
                onOpenSharePanel = openSharePanel,
                // 二改新增：竖屏全屏标识（决定顶栏/操作栏/锁定截图按钮布局差异）
                isPortraitScreen = isPortraitScreen && fullOn
            )

            // 二改新增：全屏时评论面板——横屏右侧抽屉、竖屏底部弹窗
            if (fullOn && playerCommentsOn) {
                if (isPortraitScreen) {
                    // 竖屏：底部弹窗（参照 BiliPai）
                    ModalBottomSheet(
                        onDismissRequest = { playerCommentsOn = false },
                        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
                    ) {
                        CommentPanel(
                            subject = playerCommentSubject,
                            isActive = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(500.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
                        )
                    }
                } else {
                    // 横屏：右侧抽屉
                    PlayerCommentSidebar(
                        subject = playerCommentSubject,
                        onDismiss = { playerCommentsOn = false },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // 二改新增：全屏时收藏夹面板——横屏右侧浮层、竖屏底部弹窗（复用现有 VideoFavoriteSheet）
            if (fullOn && playerFavoriteOn) {
                if (isPortraitScreen) {
                    // 竖屏：底部弹窗（直接复用现有 VideoFavoriteSheet，就是 image#1 的样式）
                    VideoFavoriteSheet(
                        viewModel = interactionViewModel,
                        detail = playerDetail
                    )
                } else {
                    // 横屏：右侧浮层
                    PlayerFavoriteSidebar(
                        viewModel = interactionViewModel,
                        detail = playerDetail,
                        onDismiss = { playerFavoriteOn = false },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // 二改新增：分享面板（不依赖 fullOn——详情页分享 chip 与播放器分享按钮共用，底部弹窗）
            if (sharePanelOn && sharePayload != null) {
                VideoSharePanel(
                    payload = sharePayload,
                    onDismiss = { sharePanelOn = false }
                )
            }

            if (hostExpanded && !fullOn) {
                VideoDetailPage(
                    modifier = if (expandedLayout) {
                        Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = statusTop + playerTopPad, end = playerTopPad)
                            .width(expandedDetailW)
                            .height(expandedPlayerH)
                    } else {
                        Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .padding(top = compactVideoH)
                    },
                    playback = playback,
                    contentHorizontalPad = if (expandedLayout) 0.dp else 16.dp,
                    onDownloadClick = downloadClick,
                    onSwitchEpisode = viewModel::switchEpisode,
                    onSwitchPage = viewModel::switchPage,
                    onSeekTo = viewModel::seekTo,
                    interactionViewModel = interactionViewModel,
                    onShareClick = openSharePanel
                )
            }
        }
    }
    if (hostExpanded && downloadSheetOn.value) {
        downloadSheet { downloadSheetOn.value = false }
    }
}

internal fun formatDuration(ms: Long): String {
    val sec = (ms + 500L) / 1000L
    val min = sec / 60
    val hour = min / 60
    return if (hour > 0) {
        String.format(Locale.ROOT, "%d:%02d:%02d", hour, min % 60, sec % 60)
    } else {
        String.format(Locale.ROOT, "%d:%02d", min, sec % 60)
    }
}
