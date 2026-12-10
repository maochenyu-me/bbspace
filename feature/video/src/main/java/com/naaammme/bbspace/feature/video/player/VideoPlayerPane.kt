package com.naaammme.bbspace.feature.video.player

import android.media.AudioManager
import android.os.BatteryManager
import android.widget.Toast
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding

import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Home
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
// 二改：Stroke 属于 drawscope 包，不是 graphics 根包
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
// 二改新增：高能进度条 Canvas 视觉层（弹幕密度山脊 + 磨砂轨道 + 圆点滑块）
import androidx.compose.foundation.layout.height
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.naaammme.bbspace.infra.player.PlayerViewTargetBinder
import com.naaammme.bbspace.infra.player.VideoZoomState
import com.naaammme.bbspace.infra.player.danmaku.DanmakuLayer
import com.naaammme.bbspace.infra.player.danmaku.DanmakuOverlayState
import com.naaammme.bbspace.infra.player.danmaku.rememberDanmakuOverlayState
import com.naaammme.bbspace.infra.player.rememberVideoContentFrame
import com.naaammme.bbspace.infra.player.rememberVideoZoomState
import com.naaammme.bbspace.infra.player.resetVideoZoomOnSizeChanged
import com.naaammme.bbspace.core.model.DanmakuConfig
import com.naaammme.bbspace.core.model.VideoPlaybackState
import com.naaammme.bbspace.feature.video.VideoViewModel
import com.naaammme.bbspace.feature.video.formatDuration
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

internal enum class PlayerVideoResizeMode {
    Fit,
    Zoom,
    Fill
}

private enum class PlayerDialog {
    Quality,
    Audio,
    Speed
}

@Suppress("UnsafeOptInUsageError")
@UnstableApi
@Composable
internal fun VideoPlayerPane(
    modifier: Modifier,
    viewModel: VideoViewModel,
    playback: State<VideoPlaybackState>,
    isFull: Boolean,
    onToggleFull: () -> Unit,
    onBackClick: () -> Unit,
    onGoHome: () -> Unit,
    // 二改新增：播放器内悬浮操作栏（评论/点赞/投币/收藏/分享），仅全屏显示
    interactionViewModel: com.naaammme.bbspace.feature.video.interaction.VideoInteractionViewModel? = null,
    onOpenComments: () -> Unit = {},
    onOpenFavoritePanel: () -> Unit = {},
    // 二改新增：分享面板回调（由 VideoScreen 挂面板）
    onOpenSharePanel: () -> Unit = {},
    // 二改新增：竖屏全屏标识（决定顶栏/操作栏/锁定截图按钮的布局差异）
    isPortraitScreen: Boolean = false
) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val timeFmt = remember { android.text.format.DateFormat.getTimeFormat(context) }
    val state by playback
    val player by viewModel.player.collectAsStateWithLifecycle()
    val danmakuConfig by viewModel.danmakuConfig.collectAsStateWithLifecycle()
    val gestureSpeed by viewModel.gestureSpeed.collectAsStateWithLifecycle()
    val doubleTapSeekSec by viewModel.doubleTapSeekSec.collectAsStateWithLifecycle()
    // 二改新增：双击侧边跳转启用开关
    val doubleTapSideSeekEnabled by viewModel.doubleTapSideSeekEnabled.collectAsStateWithLifecycle()
    // 二改新增：收集中部滑动切换全屏开关与方向反转
    val centerSwipeFullscreenEnabled by viewModel.centerSwipeFullscreenEnabled.collectAsStateWithLifecycle()
    val fullscreenSwipeReverse by viewModel.fullscreenSwipeReverse.collectAsStateWithLifecycle()
    // 二改新增：竖屏全屏弹幕开关/发送按钮放底部（默认 false=在顶栏，开启后移到底部控制栏）
    val danmakuButtonsAtBottom by viewModel.danmakuButtonsAtBottom.collectAsStateWithLifecycle()
    // 二改新增：弹幕发送面板状态
    val danmakuSendVisible by viewModel.danmakuSendVisible.collectAsStateWithLifecycle()
    val isSendingDanmaku by viewModel.isSendingDanmaku.collectAsStateWithLifecycle()
    val danmakuSendToast by viewModel.toast.collectAsStateWithLifecycle()
    // 二改新增：高能进度条采样点（弹幕密度山脊）
    val energyRidgeSamples by viewModel.energyRidgeSamples.collectAsStateWithLifecycle()
    var activeDialog by remember { mutableStateOf<PlayerDialog?>(null) }
    var showPlaybackSheet by remember { mutableStateOf(false) }
    var showCtrl by remember { mutableStateOf(false) }
    // 二改新增：播放器锁定状态与锁定按钮显示控制
    var locked by rememberSaveable { mutableStateOf(false) }
    var showLocks by rememberSaveable { mutableStateOf(false) }
    var videoResizeMode by rememberSaveable { mutableStateOf(PlayerVideoResizeMode.Fit) }
    val topMetaText = remember(showCtrl, isFull) {
        if (showCtrl && isFull) {
            readPlayerTopMetaText(context, timeFmt)
        } else {
            null
        }
    }
    val danmakuOn = danmakuConfig.enabled
    val danmakuOverlayState = if (danmakuOn) {
        rememberDanmakuOverlayState(
            initialConfig = danmakuConfig,
            initialPositionMs = { viewModel.playbackProgress.value.positionMs },
            initialIsPlaying = state.isPlaying,
            initialSpeed = state.speed
        )
    } else {
        null
    }
    val videoAspect = remember(state.currentStream) {
        val width = state.currentStream?.width?.takeIf { it > 0 } ?: return@remember null
        val height = state.currentStream?.height?.takeIf { it > 0 } ?: return@remember null
        width.toFloat() / height.toFloat()
    }
    val resizeMode = remember(isFull, videoResizeMode) {
        if (!isFull) {
            AspectRatioFrameLayout.RESIZE_MODE_FIT
        } else {
            when (videoResizeMode) {
                PlayerVideoResizeMode.Fit -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                PlayerVideoResizeMode.Zoom -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                PlayerVideoResizeMode.Fill -> AspectRatioFrameLayout.RESIZE_MODE_FILL
            }
        }
    }
    val playerView = remember(context) {
        PlayerView(context).apply {
            useController = false
            setEnableComposeSurfaceSyncWorkaround(true)
            setKeepContentOnPlayerReset(true)
        }
    }
    val videoFrame = playerView.rememberVideoContentFrame()
    var lastWarmAspect by remember(playerView) { mutableStateOf<Float?>(null) }
    val zoomState = rememberVideoZoomState(videoFrame, isFull, player, state.ids, resizeMode)
    LaunchedEffect(state.playWhenReady) {
        playerView.keepScreenOn = state.playWhenReady
    }

    // 二改新增：退出全屏时自动解锁
    LaunchedEffect(isFull, locked) {
        if (!isFull && locked) {
            locked = false
            showLocks = false
        }
    }

    // 二改新增：锁定状态下显示按钮 2 秒后自动隐藏
    LaunchedEffect(isFull, locked, showLocks) {
        if (isFull && locked && showLocks) {
            delay(2_000)
            showLocks = false
        }
    }

    DisposableEffect(owner, playerView, player) {
        val lifecycle = owner.lifecycle
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            PlayerViewTargetBinder.bind(playerView, player)
        }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> PlayerViewTargetBinder.bind(playerView, player)
                Lifecycle.Event.ON_STOP -> PlayerViewTargetBinder.unbind(playerView)
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            PlayerViewTargetBinder.unbind(playerView)
        }
    }

    Box(
        modifier = modifier
            .background(Color.Black)
    ) {
        AndroidView(
            factory = { playerView },
            update = {
                if (videoFrame != null) {
                    videoFrame.resizeMode = resizeMode
                    if (lastWarmAspect != videoAspect) {
                        videoFrame.setAspectRatio(videoAspect ?: 0f)
                        lastWarmAspect = videoAspect
                    }
                }
            },
            modifier = Modifier.fillMaxSize().resetVideoZoomOnSizeChanged(zoomState)
        )

        if (danmakuOverlayState != null) {
            VideoDanmakuLayer(
                viewModel = viewModel,
                state = state,
                danmakuConfig = danmakuConfig,
                danmakuOverlayState = danmakuOverlayState,
                playerView = playerView
            )

            // 二改新增：收集自己发送成功的弹幕，本地即时上屏（带『』标记区分是自己发的）
            LaunchedEffect(viewModel) {
                viewModel.danmakuSentEvent.collect { sent ->
                    danmakuOverlayState.appendSentDanmaku(
                        text = sent.text,
                        color = sent.color,
                        mode = sent.mode,
                        fontSize = sent.fontSize
                    )
                }
            }
        }

        VideoPlayerOverlay(
            viewModel = viewModel,
            state = state,
            player = player,
            gestureSpeed = gestureSpeed,
            doubleTapSeekSec = doubleTapSeekSec,
            doubleTapSideSeekEnabled = doubleTapSideSeekEnabled,
            isFull = isFull,
            // 二改新增：截图需要从 PlayerView 抓帧
            playerView = playerView,
            // 二改新增：中部滑动切换全屏开关与方向反转
            centerSwipeFullscreenEnabled = centerSwipeFullscreenEnabled,
            fullscreenSwipeReverse = fullscreenSwipeReverse,
            zoomState = zoomState,
            showCtrl = showCtrl,
            // 二改新增：高能进度条采样点
            energyRidgeSamples = energyRidgeSamples,
            locked = locked,
            showLockButtons = isFull && ((!locked && showCtrl) || (locked && showLocks)),
            activeDialog = activeDialog,
            showPlaybackSheet = showPlaybackSheet,
            onShowCtrlChange = { showCtrl = it },
            onLockButtonClick = {
                locked = !locked
                showLocks = locked
                showCtrl = !locked
            },
            onToggleLocks = { showLocks = !showLocks },
            onShowA = {
                showCtrl = true
                activeDialog = PlayerDialog.Audio
            },
            onShowQ = {
                showCtrl = true
                activeDialog = PlayerDialog.Quality
            },
            onShowSp = {
                showCtrl = true
                activeDialog = PlayerDialog.Speed
            },
            onToggleFull = {
                showCtrl = true
                onToggleFull()
            },
            // 二改新增：竖屏全屏标识（决定是否隐藏截图/锁定按钮）
            isPortraitScreen = isPortraitScreen,
            // 二改新增：竖屏全屏底部弹幕控制（弹幕开关 + 发送按钮，参照 BiliPai 竖屏底部栏）
            danmakuOn = danmakuOn,
            onDanmakuToggle = { showCtrl = true; viewModel.toggleDanmaku() },
            onDanmakuSendClick = { showCtrl = true; viewModel.showDanmakuSendPanel() },
            // 二改新增：弹幕开关/发送按钮在竖屏全屏时放底部（偏好开关控制）
            danmakuButtonsAtBottom = danmakuButtonsAtBottom
        )

        if (showCtrl) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = 0.54f),
                                Color.Transparent
                            )
                        )
                    )
                    .padding(horizontal = 10.dp, vertical = 1.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "返回",
                            tint = Color.White
                        )
                    }
                    // 二改：竖屏全屏只显示首页按钮（参照 BiliPai），不显示标题；横屏全屏显示标题；半屏显示首页按钮
                    if (isFull && !isPortraitScreen) {
                        Column(modifier = Modifier.weight(1f)) {
                            state.detail?.title?.takeIf(String::isNotBlank)?.let {
                                Text(
                                    text = it,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            topMetaText?.let {
                                Text(
                                    text = it,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White.copy(alpha = 0.8f),
                                    maxLines = 1
                                )
                            }
                        }
                    } else {
                        IconButton(onClick = onGoHome) {
                            Icon(
                                imageVector = Icons.Default.Home,
                                contentDescription = "首页",
                                tint = Color.White
                            )
                        }
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // 二改：竖屏全屏 + 弹幕按钮在底部开关开启时，顶栏隐藏弹幕发送/开关（避免底部被挤占倍速/全屏）
                    // 默认（开关关闭）仍在顶栏显示，保持原布局
                    if (!(isFull && isPortraitScreen && danmakuButtonsAtBottom)) {
                        // 弹幕发送按钮（弹幕开关左侧），图标沿用 BiliPai 方框+弹字+发送箭头
                        IconButton(onClick = { showCtrl = true; viewModel.showDanmakuSendPanel() }) {
                            DanmakuSendIcon(size = 24.dp, tint = Color.White)
                        }
                        // 弹幕开关改为图标（BiliPai 同款 A 字，关闭时加斜杠）
                        IconButton(
                            onClick = {
                                showCtrl = true
                                viewModel.toggleDanmaku()
                            }
                        ) {
                            DanmakuToggleIcon(
                                isOn = danmakuOn,
                                modifier = Modifier.size(24.dp),
                                tint = if (danmakuOn) Color.White else Color.White.copy(alpha = 0.5f)
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            showCtrl = true
                            showPlaybackSheet = true
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "更多信息",
                            tint = Color.White
                        )
                    }
                }
            }
        }

        if (isFull && showPlaybackSheet) {
            VideoPlaybackSidebar(
                state = state,
                viewModel = viewModel,
                videoResizeMode = videoResizeMode,
                onVideoResizeModeChange = { videoResizeMode = it },
                onDismiss = { showPlaybackSheet = false },
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxSize()
            )
        }

        // 二改新增：播放器内悬浮操作栏（评论/点赞/投币/收藏/分享）——仅全屏显示、横排在顶栏下方（参照 BiliPai）
        // 二改修复：更多设置面板（VideoPlaybackSidebar）打开时隐藏操作栏，避免操作栏层级高于面板盖住内容
        val interactionDetail = interactionViewModel?.detail
        // 局部变量规避委托属性无法智能转换非空的问题
        val playerSrc = state.src
        val playerBiz = state.biz
        val playerAid = state.ids.aid
        val playerActionId = state.pageActionId
        val reactionTarget = if (interactionDetail != null && playerAid > 0L && playerSrc != null) {
            com.naaammme.bbspace.core.video.VideoInteractionTarget(playerAid, playerSrc, playerActionId)
        } else null
        val isUgc = playerBiz == com.naaammme.bbspace.core.model.PlayBiz.UGC
        val isPugv = playerBiz == com.naaammme.bbspace.core.model.PlayBiz.PUGV
        if (isFull && showCtrl && interactionDetail != null && !showPlaybackSheet) {
            var showCoinDialog by remember { mutableStateOf(false) }
            val context = LocalContext.current
            PlayerActionBar(
                replyCount = interactionDetail.stat?.reply,
                likeCount = interactionDetail.stat?.like,
                isLiked = interactionDetail.isLiked,
                canLike = reactionTarget != null && isUgc,
                coinCount = interactionDetail.stat?.coin,
                hasCoin = interactionDetail.hasCoin,
                canCoin = reactionTarget != null && isUgc,
                favCount = interactionDetail.stat?.fav,
                isFavorite = interactionDetail.isFavorite,
                canFavorite = reactionTarget != null && playerActionId != null && !isPugv,
                shareCount = interactionDetail.stat?.share,
                onCommentClick = onOpenComments,
                onLikeClick = { reactionTarget?.let { interactionViewModel.toggleLike(it) } },
                onCoinClick = { if (reactionTarget != null) showCoinDialog = true },
                // 收藏：先加载收藏夹数据再打开面板
                onFavoriteClick = {
                    if (reactionTarget != null && playerActionId != null) {
                        interactionViewModel.openFavorites(playerBiz, reactionTarget)
                        onOpenFavoritePanel()
                    }
                },
                // 分享：由 VideoScreen 打开分享面板（复用同一 payload 数据流）
                onShareClick = onOpenSharePanel,
                modifier = if (isPortraitScreen) {
                    // 竖屏全屏：右侧竖排，垂直居中
                    Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 12.dp)
                } else {
                    // 横屏全屏：顶栏下方横排
                    // 二改修复：去掉 statusBarsPadding——分享面板弹出时状态栏 insets 变化会跟着推下操作栏，
                    //   全屏时系统栏已隐藏，位置靠固定 padding(top=44) 即可，不再响应 insets 变化
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 44.dp, end = 12.dp)
                },
                vertical = isPortraitScreen
            )
            if (showCoinDialog && reactionTarget != null) {
                PlayerCoinDialog(
                    onDismiss = { showCoinDialog = false },
                    onCoin = { count ->
                        showCoinDialog = false
                        interactionViewModel.addCoins(reactionTarget, count)
                    }
                )
            }
        }
    }

    if (activeDialog == PlayerDialog.Quality) {
        val src = state.playbackSource
        if (src != null) {
            QualitySelectionDialog(
                options = src.qualityOptions,
                curQuality = state.currentStream?.quality,
                onDismiss = { activeDialog = null },
                onSelect = { quality ->
                    viewModel.switchQuality(quality)
                    activeDialog = null
                }
            )
        }
    }

    if (activeDialog == PlayerDialog.Audio) {
        val src = state.playbackSource
        if (src != null) {
            AudioSelectionDialog(
                audios = src.audios,
                curAudioId = state.currentAudio?.id,
                onDismiss = { activeDialog = null },
                onSelect = { audioId ->
                    viewModel.switchAudio(audioId)
                    activeDialog = null
                }
            )
        }
    }

    if (activeDialog == PlayerDialog.Speed) {
        SpeedSelectionDialog(
            curSpeed = state.speed,
            onDismiss = { activeDialog = null },
            onSelect = { speed ->
                viewModel.setSpeed(speed)
                activeDialog = null
            }
        )
    }

    if (!isFull && showPlaybackSheet) {
        VideoPlaybackSheet(
            state = state,
            viewModel = viewModel,
            videoResizeMode = videoResizeMode,
            onVideoResizeModeChange = { videoResizeMode = it },
            limitUnderPlayer = true,
            onDismiss = { showPlaybackSheet = false }
        )
    }

    // 二改新增：弹幕发送底部面板（放在播放器层级外，横竖屏均全宽，不遮挡不裁切现有 UI）
    DanmakuSendPanel(
        isVisible = danmakuSendVisible,
        isSending = isSendingDanmaku,
        isLoggedIn = viewModel.isLoggedIn(),
        onDismiss = { viewModel.hideDanmakuSendPanel() },
        onSend = { message, color, mode, fontSize, attentionCommand ->
            viewModel.sendDanmaku(message, color, mode, fontSize, attentionCommand)
        }
    )

    // 二改新增：发送结果 toast（LaunchedEffect 只在 message 变化时弹一次，避免重组重复弹）
    val danmakuToastMessage = danmakuSendToast
    LaunchedEffect(danmakuToastMessage) {
        danmakuToastMessage?.let { message ->
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            delay(2000)
            viewModel.clearToast()
        }
    }
}

@UnstableApi
@Composable
private fun VideoDanmakuLayer(
    viewModel: VideoViewModel,
    state: VideoPlaybackState,
    danmakuConfig: DanmakuConfig,
    danmakuOverlayState: DanmakuOverlayState,
    playerView: PlayerView
) {
    val danmakuState by viewModel.danmakuState.collectAsStateWithLifecycle()

    DanmakuLayer(
        host = playerView.overlayFrameLayout ?: playerView,
        overlayState = danmakuOverlayState,
        danmakuState = danmakuState,
        danmakuConfig = danmakuConfig,
        positionMs = { viewModel.playbackProgress.value.positionMs },
        isPlaying = state.isPlaying,
        speed = state.speed,
        seekEventId = state.seekEventId,
        hasSource = state.playbackSource != null
    )
}

@Composable
private fun VideoPlayerOverlay(
    viewModel: VideoViewModel,
    state: VideoPlaybackState,
    player: Player?,
    gestureSpeed: Float,
    doubleTapSeekSec: Int,
    doubleTapSideSeekEnabled: Boolean,
    locked: Boolean,
    showLockButtons: Boolean,
    isFull: Boolean,
    // 二改新增：截图需要从 PlayerView 抓帧
    playerView: PlayerView,
    // 二改新增：中部滑动切换全屏开关与方向反转
    centerSwipeFullscreenEnabled: Boolean,
    fullscreenSwipeReverse: Boolean,
    zoomState: VideoZoomState?,
    showCtrl: Boolean,
    // 二改新增：高能进度条采样点（弹幕密度山脊）
    energyRidgeSamples: List<EnergyRidgeSample>,
    activeDialog: PlayerDialog?,
    showPlaybackSheet: Boolean,
    onShowCtrlChange: (Boolean) -> Unit,
    onLockButtonClick: () -> Unit,
    onToggleLocks: () -> Unit,
    onShowA: () -> Unit,
    onShowQ: () -> Unit,
    onShowSp: () -> Unit,
    onToggleFull: () -> Unit,
    // 二改新增：竖屏全屏标识（决定是否隐藏截图/锁定按钮）
    isPortraitScreen: Boolean = false,
    // 二改新增：竖屏全屏底部弹幕控制（弹幕开关 + 发送按钮，参照 BiliPai 竖屏底部栏）
    danmakuOn: Boolean = true,
    onDanmakuToggle: () -> Unit = {},
    onDanmakuSendClick: () -> Unit = {},
    // 二改新增：弹幕开关/发送按钮在竖屏全屏时放底部（偏好开关控制，默认 false=顶栏）
    danmakuButtonsAtBottom: Boolean = false
) {
    val context = LocalContext.current
    val gestureState = remember { VideoGestureState() }
    var dragMs by remember { mutableStateOf<Long?>(null) }
    var dragStartBrightness by remember { mutableFloatStateOf(0.5f) }
    var dragStartVolumeFrac by remember { mutableFloatStateOf(0f) }
    // 二改：长按倍速改由 ViewModel 管理（startGestureSpeed/stopGestureSpeed），移除局部 speedBeforeGesture
    var lastGestureBrightness by remember { mutableFloatStateOf(Float.NaN) }
    var lastGestureVolumeFrac by remember { mutableFloatStateOf(Float.NaN) }
    val audioManager = remember(context) { context.getSystemService(AudioManager::class.java) }
    val act = LocalActivity.current

    LaunchedEffect(
        showCtrl,
        state.isPlaying,
        dragMs,
        gestureState.dragType,
        gestureState.showSpeedBadge,
        activeDialog,
        showPlaybackSheet
    ) {
        if (
            showCtrl &&
            state.isPlaying &&
            dragMs == null &&
            gestureState.dragType == DragType.None &&
            !gestureState.showSpeedBadge &&
            activeDialog == null &&
            !showPlaybackSheet
        ) {
            delay(2_000)
            onShowCtrlChange(false)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .videoGestures(
                    state = gestureState,
                    zoomState = zoomState,
                    doubleTapSeekSec = doubleTapSeekSec,
                    sideSeekEnabled = doubleTapSideSeekEnabled,
                    locked = locked,
                    onToggleControls = {
                        // 二改新增：锁定时单击改为切换解锁按钮显示，不呼出控件
                        if (locked) {
                            onToggleLocks()
                        } else {
                            onShowCtrlChange(!showCtrl)
                        }
                    },
                    onTogglePlay = viewModel::togglePlayPause,
                    onSeekTo = viewModel::seekTo,
                    onStartSpeedUp = {
                        // 二改：改用 ViewModel 方法读播放器实时倍速，修复卡倍速；角标文案在 Pane 格式化
                        viewModel.startGestureSpeed(gestureSpeed)
                        formatSpeed(gestureSpeed)
                    },
                    onStopSpeedUp = { viewModel.stopGestureSpeed() },
                    onBrightnessDelta = { deltaFrac ->
                        val next = (dragStartBrightness + deltaFrac).coerceIn(0.01f, 1f)
                        if (abs(next - lastGestureBrightness) >= 0.02f || lastGestureBrightness.isNaN()) {
                            adjustWindowBrightness(act, next)
                            lastGestureBrightness = next
                        }
                        next
                    },
                    onVolumeDelta = { deltaFrac ->
                        val maxVol = audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 0
                        if (maxVol <= 0) {
                            0f
                        } else {
                            val next = (dragStartVolumeFrac + deltaFrac).coerceIn(0f, 1f)
                            if (abs(next - lastGestureVolumeFrac) >= (1f / maxVol.toFloat()) || lastGestureVolumeFrac.isNaN()) {
                                val newVol = (next * maxVol).roundToInt()
                                adjustStreamVolume(audioManager, newVol)
                                lastGestureVolumeFrac = next
                            }
                            next
                        }
                    },
                    onDragStart = { dragType ->
                        when (dragType) {
                            DragType.Brightness -> {
                                dragStartBrightness = act?.window?.attributes?.screenBrightness
                                    ?.takeIf { it in 0f..1f }
                                    ?.coerceIn(0.01f, 1f)
                                    ?: 0.5f
                                lastGestureBrightness = Float.NaN
                            }
                            DragType.Volume -> {
                                val maxVol = audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 0
                                val curVol = audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 0
                                dragStartVolumeFrac = if (maxVol > 0) {
                                    curVol.toFloat() / maxVol.toFloat()
                                } else {
                                    0f
                                }
                                lastGestureVolumeFrac = Float.NaN
                            }
                            else -> Unit
                        }
                    },
                    isPlaying = { state.isPlaying },
                    positionMs = {
                        val progress = viewModel.playbackProgress.value
                        dragMs
                            ?: gestureState.dragSeekPosMs
                            ?: progress.positionMs
                    },
                    durationMs = {
                        val progress = viewModel.playbackProgress.value
                        player?.duration
                            ?.takeIf { it > 0L }
                            ?: progress.durationMs.takeIf { it > 0L }
                            ?: state.playbackSource?.durationMs?.coerceAtLeast(0L)
                            ?: 0L
                    },
                    // 二改新增：接入中部滑动切换全屏
                    centerSwipeFullscreenEnabled = centerSwipeFullscreenEnabled,
                    fullscreenSwipeReverse = fullscreenSwipeReverse,
                    isFullscreen = isFull,
                    onToggleFullscreen = onToggleFull
                )
        )

        VideoGestureFeedback(gestureState)

        SponsorBlockButton(
            stateFlow = viewModel.sponsorBlockState,
            onAction = viewModel::performSponsorBlockAction,
            modifier = Modifier.align(Alignment.CenterEnd).padding(end = 12.dp)
        )

        // 二改新增：锁定时隐藏控制栏
        if (showCtrl && !locked) {
            PlayerCtrlBarHost(
                viewModel = viewModel,
                state = state,
                player = player,
                isFull = isFull,
                dragMs = { dragMs },
                gestureSeekMs = gestureState.dragSeekPosMs,
                onDragMsChange = { dragMs = it },
                onShowCtrlChange = onShowCtrlChange,
                onShowA = onShowA,
                onShowQ = onShowQ,
                onShowSp = onShowSp,
                onToggleFull = onToggleFull,
                // 二改新增：高能进度条采样点
                energyRidgeSamples = energyRidgeSamples,
                // 二改新增：竖屏全屏底部弹幕控制
                showDanmakuControls = isFull && isPortraitScreen && danmakuButtonsAtBottom,
                danmakuOn = danmakuOn,
                onDanmakuToggle = onDanmakuToggle,
                onDanmakuSendClick = onDanmakuSendClick,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            )
        }

        // 二改新增：左侧锁定按钮 + 右侧截图按钮（横屏全屏且需显示时展示），竖屏全屏隐藏
        if (showLockButtons && !isPortraitScreen) {
            PlayerLockButton(
                locked = locked,
                onClick = onLockButtonClick,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 16.dp)
            )
            PlayerScreenshotButton(
                playerView = playerView,
                title = state.detail?.title.orEmpty().ifBlank { "video" },
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 16.dp)
            )
        }
    }
}

// 二改新增：播放器锁定/解锁按钮，用 material icons 避免跨模块资源依赖
@Composable
private fun PlayerLockButton(
    locked: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.4f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Filled.Lock,
            contentDescription = if (locked) "解锁" else "锁定",
            // 用透明度区分锁定状态：锁定时更醒目，未锁定稍暗
            tint = Color.White.copy(alpha = if (locked) 1f else 0.6f),
            modifier = Modifier.size(24.dp)
        )
    }
}

// 二改新增：播放器截图按钮，参考 BiliPai 右侧中部相机图标
@Composable
private fun PlayerScreenshotButton(
    playerView: PlayerView,
    title: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var capturing by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.4f))
            .clickable(enabled = !capturing) {
                capturing = true
                scope.launch {
                    try {
                        val bitmap = captureVideoScreenshot(playerView)
                        if (bitmap != null) {
                            val fileName = buildScreenshotFileName(title)
                            saveScreenshotToGallery(context, bitmap, fileName)
                            bitmap.recycle()
                            Toast.makeText(context, "截图已保存到相册", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, "截图失败，请稍后重试", Toast.LENGTH_SHORT).show()
                        }
                    } catch (e: Exception) {
                        Toast.makeText(context, "截图失败，请稍后重试", Toast.LENGTH_SHORT).show()
                    } finally {
                        capturing = false
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = CameraIcon,
            contentDescription = "截图",
            tint = Color.White.copy(alpha = if (capturing) 0.4f else 1f),
            modifier = Modifier.size(24.dp)
        )
    }
}

// 二改新增：相机图标（自定义矢量，feature/video 无 icons-extended 依赖）
private val CameraIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "Camera",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        // 相机机身
        path(
            stroke = SolidColor(Color.White),
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(9f, 6f)
            lineTo(10.5f, 4f)
            lineTo(13.5f, 4f)
            lineTo(15f, 6f)
            lineTo(20f, 6f)
            arcTo(
                horizontalEllipseRadius = 2f,
                verticalEllipseRadius = 2f,
                theta = 0f,
                isMoreThanHalf = false,
                isPositiveArc = true,
                x1 = 22f,
                y1 = 8f
            )
            lineTo(22f, 18f)
            arcTo(
                horizontalEllipseRadius = 2f,
                verticalEllipseRadius = 2f,
                theta = 0f,
                isMoreThanHalf = false,
                isPositiveArc = true,
                x1 = 20f,
                y1 = 20f
            )
            lineTo(4f, 20f)
            arcTo(
                horizontalEllipseRadius = 2f,
                verticalEllipseRadius = 2f,
                theta = 0f,
                isMoreThanHalf = false,
                isPositiveArc = true,
                x1 = 2f,
                y1 = 18f
            )
            lineTo(2f, 8f)
            arcTo(
                horizontalEllipseRadius = 2f,
                verticalEllipseRadius = 2f,
                theta = 0f,
                isMoreThanHalf = false,
                isPositiveArc = true,
                x1 = 4f,
                y1 = 6f
            )
            close()
        }
        // 镜头圆圈
        path(
            stroke = SolidColor(Color.White),
            strokeLineWidth = 1.8f
        ) {
            moveTo(12f, 17f)
            arcTo(
                horizontalEllipseRadius = 3.5f,
                verticalEllipseRadius = 3.5f,
                theta = 0f,
                isMoreThanHalf = true,
                isPositiveArc = true,
                x1 = 12f,
                y1 = 10f
            )
            arcTo(
                horizontalEllipseRadius = 3.5f,
                verticalEllipseRadius = 3.5f,
                theta = 0f,
                isMoreThanHalf = true,
                isPositiveArc = true,
                x1 = 12f,
                y1 = 17f
            )
        }
    }.build()
}

@Composable
private fun PlayerCtrlBarHost(
    viewModel: VideoViewModel,
    state: VideoPlaybackState,
    player: Player?,
    isFull: Boolean,
    dragMs: () -> Long?,
    gestureSeekMs: Long?,
    onDragMsChange: (Long?) -> Unit,
    onShowCtrlChange: (Boolean) -> Unit,
    onShowA: () -> Unit,
    onShowQ: () -> Unit,
    onShowSp: () -> Unit,
    onToggleFull: () -> Unit,
    // 二改新增：高能进度条采样点
    energyRidgeSamples: List<EnergyRidgeSample>,
    modifier: Modifier = Modifier,
    // 二改新增：竖屏全屏底部弹幕控制
    showDanmakuControls: Boolean = false,
    danmakuOn: Boolean = true,
    onDanmakuToggle: () -> Unit = {},
    onDanmakuSendClick: () -> Unit = {}
) {
    val progress by viewModel.playbackProgress.collectAsStateWithLifecycle()
    val durationMs = player?.duration
        ?.takeIf { it > 0L }
        ?: progress.durationMs.takeIf { it > 0L }
        ?: state.playbackSource?.durationMs?.coerceAtLeast(0L)
        ?: 0L
    val dragSeekMs = dragMs()
    val barMs = dragSeekMs ?: gestureSeekMs ?: progress.positionMs
    val sliderVal = if (durationMs > 0L) {
        (barMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    // 二改新增：缓冲进度比例，供高能进度条 Canvas 绘制缓冲条
    val bufferedFraction = if (durationMs > 0L) {
        (progress.bufferedPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    PlayerCtrlBar(
        // 二改：播放/全屏改图标，参数由文本换为状态布尔；时间拆竖排两行
        isPlaying = state.isPlaying,
        positionText = formatDuration(barMs),
        durationText = formatDuration(durationMs),
        audioText = state.currentAudio?.let { getAudioName(it.id, short = true) } ?: "音频",
        qualityText = getQualityName(state.playbackSource, state.currentStream),
        speedText = formatSpeed(state.speed),
        isFull = isFull,
        sliderVal = sliderVal,
        sliderOn = durationMs > 0L,
        audioOn = (state.playbackSource?.audios?.size ?: 0) > 1,
        qualityOn = (state.playbackSource?.qualityOptions?.size ?: 0) > 1,
        onTogglePlay = viewModel::togglePlayPause,
        onAudioClick = onShowA,
        onQualityClick = onShowQ,
        onSpeedClick = onShowSp,
        onFullClick = onToggleFull,
        onSeekChange = { frac ->
            onShowCtrlChange(true)
            onDragMsChange((durationMs * frac).toLong())
        },
        onSeekDone = {
            val next = dragMs() ?: return@PlayerCtrlBar
            viewModel.seekTo(next)
            onDragMsChange(null)
        },
        trackMarkers = { sponsorBlockTrackMarkers(viewModel.sponsorBlockState, durationMs) },
        // 二改新增：缓冲进度比例，供高能进度条 Canvas 绘制缓冲条
        bufferedFraction = bufferedFraction,
        // 二改新增：高能进度条采样点
        energyRidgeSamples = energyRidgeSamples,
        // 二改新增：竖屏全屏底部弹幕控制
        showDanmakuControls = showDanmakuControls,
        danmakuOn = danmakuOn,
        onDanmakuToggle = onDanmakuToggle,
        onDanmakuSendClick = onDanmakuSendClick,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlayerCtrlBar(
    // 二改：播放/全屏改图标，参数由文本换为状态布尔
    isPlaying: Boolean,
    positionText: String,
    durationText: String,
    audioText: String,
    qualityText: String,
    speedText: String,
    isFull: Boolean,
    sliderVal: Float,
    sliderOn: Boolean,
    audioOn: Boolean,
    qualityOn: Boolean,
    // 二改新增：竖屏全屏底部栏弹幕控制（弹幕开关 + 发送按钮，参照 BiliPai 竖屏底部栏）
    showDanmakuControls: Boolean = false,
    danmakuOn: Boolean = true,
    onTogglePlay: () -> Unit,
    onAudioClick: () -> Unit,
    onQualityClick: () -> Unit,
    onSpeedClick: () -> Unit,
    onFullClick: () -> Unit,
    onDanmakuToggle: () -> Unit = {},
    onDanmakuSendClick: () -> Unit = {},
    onSeekChange: (Float) -> Unit,
    onSeekDone: () -> Unit,
    trackMarkers: @Composable () -> Modifier,
    // 二改新增：缓冲进度比例（0..1），供高能进度条 Canvas 绘制缓冲条
    bufferedFraction: Float = 0f,
    // 二改新增：高能进度条采样点（弹幕密度山脊），空列表时回退为纯进度条
    energyRidgeSamples: List<EnergyRidgeSample> = emptyList(),
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color.Transparent,
                        Color.Black.copy(alpha = 0.54f)
                    )
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            val sliderColors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = Color.White,
                inactiveTrackColor = Color.White.copy(alpha = 0.24f),
                disabledThumbColor = Color.White.copy(alpha = 0.24f),
                disabledActiveTrackColor = Color.White.copy(alpha = 0.16f),
                disabledInactiveTrackColor = Color.White.copy(alpha = 0.1f)
            )
            // 二改新增：高能进度条 = Box 同区域叠两层。下层 Spacer 画视觉（山脊/底轨/滑块），
            // 上层 Slider 承载点击/拖动手势（颜色透明）。两层同占一块 20dp 区域，Slider 手势完整。
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(20.dp)
            ) {
                // 下层：视觉层，Spacer 天然不接收触摸，drawBehind 在内容之下绘制
                Spacer(
                    modifier = Modifier
                        .matchParentSize()
                        .drawBehind {
                            val w = size.width
                            val trackHeightPx = 4.dp.toPx()
                            val centerY = size.height / 2f
                            val trackTop = centerY - trackHeightPx / 2f
                            val thumbR = 6.dp.toPx()
                            val progressX = w * sliderVal
                            // 山脊几何：密度分档加权，高能段更高
                            val ridgeHeight = 11.dp.toPx()
                            val ridgePoints = energyRidgeSamples.map { sample ->
                                val intensity = when (sample.density) {
                                    EnergyDensity.QUIET -> sample.intensity * 0.78f
                                    EnergyDensity.NORMAL -> sample.intensity
                                    EnergyDensity.HOT -> sample.intensity * 1.14f
                                }.coerceIn(0f, 1f)
                                Offset(w * sample.fraction.coerceIn(0f, 1f), centerY - ridgeHeight * intensity)
                            }
                            val ridgePath = Path().apply {
                                moveTo(0f, centerY)
                                ridgePoints.forEach { lineTo(it.x, it.y) }
                                lineTo(w, centerY)
                                close()
                            }
                            val ridgeLinePath = Path().apply {
                                ridgePoints.forEachIndexed { i, p ->
                                    if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
                                }
                            }
                            // 高能段单独描亮线
                            val hotSegments = (0 until (ridgePoints.size - 1).coerceAtLeast(0)).filter { i ->
                                energyRidgeSamples[i].density == EnergyDensity.HOT ||
                                    energyRidgeSamples[i + 1].density == EnergyDensity.HOT
                            }
                            val ridgeBrush = Brush.verticalGradient(
                                listOf(Color.White.copy(alpha = 0.30f), Color.White.copy(alpha = 0.05f)),
                                startY = centerY - ridgeHeight, endY = centerY
                            )
                            val ridgeGlow = Stroke(trackHeightPx * 2.6f, cap = StrokeCap.Round)
                            val ridgeStroke = Stroke(trackHeightPx * 0.85f, cap = StrokeCap.Round)
                            // 磨砂底轨
                            drawRoundRect(
                                color = Color.White.copy(alpha = 0.22f),
                                topLeft = Offset(0f, trackTop),
                                size = Size(w, trackHeightPx),
                                cornerRadius = CornerRadius(trackHeightPx / 2f)
                            )
                            // 高能山脊（弹幕密度）
                            if (ridgePoints.size >= 2 && w > 0f) {
                                drawPath(ridgePath, ridgeBrush)
                                drawPath(ridgeLinePath, Color.White.copy(alpha = 0.40f), style = ridgeStroke)
                                drawPath(ridgeLinePath, Color.White.copy(alpha = 0.12f), style = ridgeGlow)
                                hotSegments.forEach { i ->
                                    drawLine(
                                        Color.White.copy(alpha = 0.62f),
                                        ridgePoints[i], ridgePoints[i + 1],
                                        trackHeightPx * 1.2f, StrokeCap.Round
                                    )
                                }
                            }
                            // 缓冲进度（bufferedFraction 由 PlayerCtrlBarHost 计算后传入）
                            if (bufferedFraction > sliderVal) {
                                drawRoundRect(
                                    color = Color.White.copy(alpha = 0.34f),
                                    topLeft = Offset(progressX, trackTop),
                                    size = Size(w * bufferedFraction - progressX, trackHeightPx),
                                    cornerRadius = CornerRadius(trackHeightPx / 2f)
                                )
                            }
                            // 已播放进度
                            drawRoundRect(
                                color = Color.White,
                                topLeft = Offset(0f, trackTop),
                                size = Size(progressX.coerceAtLeast(0f), trackHeightPx),
                                cornerRadius = CornerRadius(trackHeightPx / 2f)
                            )
                            // 滑块圆点
                            drawCircle(
                                color = Color.White,
                                radius = thumbR,
                                center = Offset(progressX, centerY)
                            )
                        }
                )
                // 上层：透明 Slider 承载手势（点击跳转 + 拖动 seek），赞助片段标记挂在 track 上
                Slider(
                    value = sliderVal,
                    onValueChange = onSeekChange,
                    onValueChangeFinished = onSeekDone,
                    enabled = sliderOn,
                    colors = sliderColors,
                    thumb = { Spacer(Modifier.size(1.dp)) },
                    track = { sliderState ->
                        SliderDefaults.Track(
                            sliderState = sliderState,
                            modifier = trackMarkers(),
                            colors = SliderDefaults.colors(
                                activeTrackColor = Color.Transparent,
                                inactiveTrackColor = Color.Transparent,
                                disabledActiveTrackColor = Color.Transparent,
                                disabledInactiveTrackColor = Color.Transparent
                            ),
                            enabled = sliderOn
                        )
                    },
                    modifier = Modifier.matchParentSize()
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 二改：左固定区——播放/暂停 + 时间竖排（参照 BiliPai 始终固定最左，不随中间滚动）
                CircleIconButton(onClick = onTogglePlay) {
                    if (isPlaying) PauseIcon() else PlayIcon()
                }
                // 时间竖排（当前位置 / 总时长），参照 BiliPai 两行样式
                Column(
                    modifier = Modifier.widthIn(min = 52.dp),
                    verticalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                    Text(text = positionText, color = Color.White,
                        style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    Text(text = durationText, color = Color.White.copy(alpha = 0.6f),
                        style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
                // 二改：中间可滚动功能区——弹幕开关/发送 + 音频/画质/倍速
                //   参照 BiliPai：窄屏放不下时中间按钮组可水平滚动，滑动即可看到全部按钮
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // 弹幕开关/发送（仅竖屏全屏 + 偏好开启时展示）
                    if (showDanmakuControls) {
                        CircleIconButton(onClick = onDanmakuToggle) {
                            DanmakuToggleIcon(
                                isOn = danmakuOn,
                                modifier = Modifier.size(24.dp),
                                tint = if (danmakuOn) Color.White else Color.White.copy(alpha = 0.5f)
                            )
                        }
                        CircleIconButton(onClick = onDanmakuSendClick) {
                            DanmakuSendIcon(size = 24.dp, tint = Color.White)
                        }
                    }
                    // 音频胶囊
                    if (audioOn) {
                        CtrlPill(text = audioText, onClick = onAudioClick)
                    }
                    // 画质胶囊
                    CtrlPill(text = qualityText, onClick = onQualityClick)
                    // 倍速胶囊
                    CtrlPill(text = speedText, onClick = onSpeedClick)
                }
                // 二改：右固定区——全屏/半屏（参照 BiliPai 始终固定最右，不被中间滚动挤出）
                CircleIconButton(onClick = onFullClick) {
                    if (isFull) ExitFullscreenIcon() else FullscreenIcon()
                }
            }
        }
    }
}

// 二改：紧凑胶囊按钮（画质/倍速/音频），自适应内容宽度，不再均分占满
@Composable
private fun CtrlPill(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .heightIn(min = 28.dp)
            .clip(MaterialTheme.shapes.small)
            .background(Color.White.copy(alpha = 0.14f))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = Color.White,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun readPlayerTopMetaText(
    context: android.content.Context,
    timeFmt: java.text.DateFormat
): String {
    val time = timeFmt.format(System.currentTimeMillis())
    val battery = context.getSystemService(BatteryManager::class.java)
        ?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        ?.takeIf { it in 0..100 }
    return if (battery != null) "$time  ${battery}%" else time
}
