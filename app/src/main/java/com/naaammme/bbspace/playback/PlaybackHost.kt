package com.naaammme.bbspace.playback

import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition.Companion.None as EnterNone
import androidx.compose.animation.ExitTransition.Companion.None as ExitNone
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import com.naaammme.bbspace.core.model.VideoDownloadRequest
import com.naaammme.bbspace.feature.download.task.DownloadTaskSheet
import com.naaammme.bbspace.feature.live.LiveScreen
import com.naaammme.bbspace.feature.live.LiveViewModel
import com.naaammme.bbspace.feature.video.VideoScreen
import com.naaammme.bbspace.feature.video.VideoViewModel

@OptIn(UnstableApi::class)
@Composable
fun PlaybackHost(
    mode: PlaybackHostMode,
    playbackHostViewModel: PlaybackHostViewModel,
    onExpand: () -> Unit,
    onTogglePlay: () -> Unit,
    onClose: () -> Unit,
    onDismissExpanded: () -> Unit,
    onGoHome: () -> Unit,
    onOpenDownloadCache: () -> Unit,
    onStartDownload: (VideoDownloadRequest) -> Unit,
    videoViewModel: VideoViewModel,
    liveViewModel: LiveViewModel,
    modifier: Modifier = Modifier
) {
    val procOwner = remember { ProcessLifecycleOwner.get() }
    val player by playbackHostViewModel.player.collectAsStateWithLifecycle()
    val sessionState by playbackHostViewModel.sessionState.collectAsStateWithLifecycle()
    val target = sessionState.target
    val backgroundPlaybackEnabled by playbackHostViewModel.backgroundPlaybackEnabled.collectAsStateWithLifecycle()
    val miniPlayerAvailable by playbackHostViewModel.miniPlayerAvailable.collectAsStateWithLifecycle()
    // 二改修复：订阅新小窗开关，Compose 里直接读 .value 不触发重组，导致开关改了 UI 不更新
    val newMiniPlayerEnabled by playbackHostViewModel.newMiniPlayerEnabled.collectAsStateWithLifecycle()

    // 二改新增：原生画中画模式判断
    val isInPip = PipPlayback.isInPip

    DisposableEffect(procOwner, target, backgroundPlaybackEnabled) {
        if (target == null || backgroundPlaybackEnabled) {
            return@DisposableEffect onDispose { }
        }
        val lifecycle = procOwner.lifecycle
        val obs = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> playbackHostViewModel.onEnterBackground()
                Lifecycle.Event.ON_START -> playbackHostViewModel.onReturnForeground()
                else -> Unit
            }
        }
        lifecycle.addObserver(obs)
        onDispose {
            lifecycle.removeObserver(obs)
        }
    }

    // 二改新增：PiP 模式下只渲染播放器（整个窗口作为系统画中画内容）
    if (isInPip) {
        // 画中画内已无播放目标：把任务退到后台，退出画中画窗口
        val pipTarget = target
        if (pipTarget != null) {
            Box(modifier = Modifier.fillMaxSize()) {
                InAppMiniPlayer(
                    player = player,
                    target = pipTarget,
                    sessionState = sessionState,
                    onExpand = onExpand,
                    onTogglePlay = onTogglePlay,
                    onClose = onClose
                )
            }
        } else {
            val act = androidx.activity.compose.LocalActivity.current
            LaunchedEffect(pipTarget) {
                act?.moveTaskToBack(true)
            }
        }
        return
    }

    // 二改新增：从 PiP 退出时跳过进入动画，避免闪烁
    var prevMode by remember { mutableStateOf(mode) }
    LaunchedEffect(mode) { prevMode = mode }
    val skipEnter = mode == PlaybackHostMode.Expanded && prevMode == PlaybackHostMode.Mini
    val enterSpec = if (skipEnter) EnterNone else slideInHorizontally(
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing)
    ) { fullWidth -> fullWidth }

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = target is StreamPlaybackTarget.Video && mode == PlaybackHostMode.Expanded,
            enter = enterSpec,
            exit = ExitNone
        ) {
            VideoScreen(
                onBack = onDismissExpanded,
                onGoHome = onGoHome,
                downloadSheet = { onDismiss ->
                    DownloadTaskSheet(
                        playback = videoViewModel.videoState,
                        onDismiss = onDismiss,
                        onOpenCache = {
                            onDismiss()
                            onOpenDownloadCache()
                        },
                        onStartDownload = onStartDownload
                    )
                },
                viewModel = videoViewModel,
                interactionViewModel = hiltViewModel(),
                hostExpanded = true
            )
        }

        AnimatedVisibility(
            visible = target is StreamPlaybackTarget.Live && mode == PlaybackHostMode.Expanded,
            enter = enterSpec,
            exit = ExitNone
        ) {
            LiveScreen(
                onBack = onDismissExpanded,
                viewModel = liveViewModel,
                hostExpanded = true
            )
        }

        val curTarget = target
        if (mode == PlaybackHostMode.Mini &&
            miniPlayerAvailable &&
            curTarget != null
        ) {
            // 二改修复：按「新版小窗」开关决定渲染新版（捏合缩放+记忆尺寸）还是原版小窗
            if (newMiniPlayerEnabled) {
                // 新版宿主需跟随视频实际画面比例，直接从 Media3 Player.videoSize 取
                val playerInstance = player
                val videoSize = playerInstance?.videoSize
                val videoAspectRatio = if (videoSize != null && videoSize.width > 0 && videoSize.height > 0) {
                    videoSize.width.toFloat() / videoSize.height.toFloat()
                } else {
                    16f / 9f
                }
                DraggableMiniPlayerHostV2(
                    videoAspectRatio = videoAspectRatio,
                    modifier = modifier,
                    controls = {
                        InAppMiniPlayerControlsV2(
                            sessionState = sessionState,
                            onTogglePlay = onTogglePlay,
                            onClose = onClose
                        )
                    }
                ) {
                    InAppMiniPlayerV2(
                        player = player,
                        target = curTarget,
                        sessionState = sessionState,
                        onExpand = onExpand,
                        onTogglePlay = onTogglePlay,
                        onClose = onClose
                    )
                }
            } else {
                DraggableMiniPlayerHost(
                    modifier = modifier,
                    controls = {
                        InAppMiniPlayerControls(
                            sessionState = sessionState,
                            onTogglePlay = onTogglePlay,
                            onClose = onClose
                        )
                    }
                ) {
                    InAppMiniPlayer(
                        player = player,
                        target = curTarget,
                        sessionState = sessionState,
                        onExpand = onExpand,
                        onTogglePlay = onTogglePlay,
                        onClose = onClose
                    )
                }
            }
        }
    }
}
