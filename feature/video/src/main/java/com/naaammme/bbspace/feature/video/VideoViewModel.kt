package com.naaammme.bbspace.feature.video

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.Player
import com.naaammme.bbspace.core.settings.DanmakuPrefs
import com.naaammme.bbspace.core.settings.PlaybackPrefs
import com.naaammme.bbspace.core.settings.VideoPlaybackMode
import com.naaammme.bbspace.core.settings.stateInWhileSubscribed
import com.naaammme.bbspace.core.video.DanmakuSendRepository
import com.naaammme.bbspace.core.video.playback.VideoPlaybackController
import com.naaammme.bbspace.core.video.playback.sponsorblock.SponsorBlockAction
import com.naaammme.bbspace.core.model.DanmakuConfig
import com.naaammme.bbspace.core.model.PlaybackProgress
import com.naaammme.bbspace.core.model.VideoPlaybackState
import com.naaammme.bbspace.core.model.VideoTarget
import com.naaammme.bbspace.core.model.isSameEntry
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import com.naaammme.bbspace.feature.video.player.EnergyRidgeSample
import com.naaammme.bbspace.feature.video.player.buildDanmakuDensityCounts
import com.naaammme.bbspace.feature.video.player.normalizeDensityCounts
import com.naaammme.bbspace.feature.video.player.buildEnergyRidgeSamples

@HiltViewModel
class VideoViewModel @Inject constructor(
    private val playbackController: VideoPlaybackController,
    internal val playbackPrefs: PlaybackPrefs,
    private val danmakuPrefs: DanmakuPrefs,
    // 二改新增：弹幕发送
    private val danmakuSendRepository: DanmakuSendRepository
) : ViewModel() {

    private val _targetStack = MutableStateFlow<List<VideoTarget>>(emptyList())

    val player: StateFlow<Player?> = playbackController.player
    val videoState: StateFlow<VideoPlaybackState> = playbackController.videoState
    val playbackProgress: StateFlow<PlaybackProgress> = playbackController.playbackProgress
    val sleepTimer = playbackController.sleepTimer

    val autoRotateFullscreen: StateFlow<Boolean> =
        playbackPrefs.autoRotateFullscreen.stateIn(viewModelScope)

    val gestureSpeed: StateFlow<Float> =
        playbackPrefs.gestureSpeed.stateIn(viewModelScope)

    val doubleTapSeekSec: StateFlow<Int> =
        playbackPrefs.doubleTapSeekSec.stateIn(viewModelScope)

    // 二改新增：双击侧边跳转启用开关
    val doubleTapSideSeekEnabled: StateFlow<Boolean> =
        playbackPrefs.doubleTapSideSeekEnabled.stateIn(viewModelScope)

    // 二改新增：长按临时倍速状态（松手恢复用）
    private var gestureSpeedActive = false
    private var speedBeforeGesture = 1f

    // 二改新增：中部滑动切换全屏开关 + 方向反转
    val centerSwipeFullscreenEnabled: StateFlow<Boolean> =
        playbackPrefs.centerSwipeFullscreenEnabled.stateIn(viewModelScope)
    val fullscreenSwipeReverse: StateFlow<Boolean> =
        playbackPrefs.fullscreenSwipeReverse.stateIn(viewModelScope)

    // 二改新增：竖屏全屏弹幕开关/发送按钮放底部（默认 false=在顶栏，开启后移到底部控制栏）
    val danmakuButtonsAtBottom: StateFlow<Boolean> =
        playbackPrefs.danmakuButtonsAtBottom.stateIn(viewModelScope)

    // 二改新增：高能进度条开关（弹幕密度山脊）
    val energyProgressBarEnabled: StateFlow<Boolean> =
        playbackPrefs.energyProgressBar.stateIn(viewModelScope)

    // 二改新增：高能进度条采样点列表（开关开启时加载，视频切换时重新拉取）
    private val _energyRidgeSamples = MutableStateFlow<List<EnergyRidgeSample>>(emptyList())
    val energyRidgeSamples: StateFlow<List<EnergyRidgeSample>> = _energyRidgeSamples.asStateFlow()

    val danmakuConfig: StateFlow<DanmakuConfig> = danmakuPrefs.config
        .stateInWhileSubscribed(viewModelScope, danmakuPrefs.currentConfig())

    internal val danmakuState = playbackController.danmakuState
    internal val sponsorBlockState = playbackController.sponsorBlockState

    init {
        viewModelScope.launch {
            playbackController.playbackEnded.collect { handlePlaybackEnded() }
        }
        // 二改新增：监听开关与视频切换，自动拉取弹幕密度数据
        viewModelScope.launch { observeEnergyProgressBar() }
    }

    // 二改新增：组合开关与视频ID，开关开启且视频就绪时拉取弹幕密度
    private suspend fun observeEnergyProgressBar() {
        combine(
            energyProgressBarEnabled,
            videoState,
            playbackProgress
        ) { enabled, state, progress ->
            Triple(enabled, state.ids, progress.durationMs)
        }.collect { (enabled, ids, durationMs) ->
            if (!enabled || !ids.danmakuReady || durationMs <= 0L) {
                _energyRidgeSamples.value = emptyList()
                return@collect
            }
            val cid = ids.cid
            // 视频切换时重置缓存，允许重新拉取
            if (cid != lastEnergyCid) {
                lastEnergyCid = cid
                _energyRidgeSamples.value = emptyList()
            }
            // 同一视频已加载或正在加载时跳过，避免 playbackProgress 每帧重复拉取
            if (_energyRidgeSamples.value.isNotEmpty() || loadingEnergy) return@collect
            loadingEnergy = true
            try {
                loadEnergyRidgeSamples(durationMs)
            } finally {
                loadingEnergy = false
            }
        }
    }

    // 二改新增：拉取全量弹幕时间戳，聚合为密度采样点
    private suspend fun loadEnergyRidgeSamples(durationMs: Long) {
        val progressMsList = playbackController.fetchAllDanmakuProgressMs()
        if (progressMsList.isEmpty()) {
            _energyRidgeSamples.value = emptyList()
            return
        }
        val stepSeconds = ((durationMs / 1000L / 240).coerceIn(2L, 10L)).toInt()
        val counts = buildDanmakuDensityCounts(progressMsList, durationMs, stepSeconds)
        val normalized = normalizeDensityCounts(counts)
        _energyRidgeSamples.value = buildEnergyRidgeSamples(normalized, durationMs, stepSeconds)
    }

    private var lastEnergyCid: Long = 0L
    // 二改新增：加载中标志，防止 playbackProgress 每帧触发时重复并发拉取弹幕
    private var loadingEnergy = false

    fun performSponsorBlockAction(action: SponsorBlockAction) {
        playbackController.performSponsorBlockAction(action)
    }

    fun openRoot(target: VideoTarget) {
        _targetStack.value = listOf(target)
        playbackController.openVideo(target)
    }

    fun openTarget(target: VideoTarget) {
        val current = currentTarget()
        if (current == target) return
        _targetStack.value = when {
            current == null -> listOf(target)
            current.isSameEntry(target) -> _targetStack.value.dropLast(1) + target
            else -> _targetStack.value + target
        }
        playbackController.openVideo(target)
    }

    fun popPage(): Boolean {
        val stack = _targetStack.value
        if (stack.size <= 1) return false
        val nextStack = stack.dropLast(1)
        val nextTarget = nextStack.last()
        _targetStack.value = nextStack
        playbackController.openVideo(nextTarget)
        return true
    }

    fun togglePlayPause() {
        if (videoState.value.isPlaying) {
            playbackController.pause()
        } else {
            playbackController.play()
        }
    }

    fun switchQuality(quality: Int) {
        playbackController.switchVideoQuality(quality)
    }

    fun switchAudio(audioId: Int) {
        playbackController.switchVideoAudio(audioId)
    }

    fun seekTo(positionMs: Long) {
        playbackController.seekTo(positionMs)
    }

    fun setSpeed(speed: Float) {
        // 二改：手动选倍速优先于长按临时倍速，选中后松手不再恢复旧值
        gestureSpeedActive = false
        playbackController.setSpeed(speed)
    }

    // 二改新增：长按临时倍速开始，直接读播放器实时倍速作为恢复基准，
    // 避免 state.speed 经重组链路滞后导致连续快速长按时松手倍速卡住
    fun startGestureSpeed(gestureSpeed: Float) {
        if (!gestureSpeedActive) {
            gestureSpeedActive = true
            speedBeforeGesture = playbackController.player.value
                ?.playbackParameters?.speed ?: 1f
        }
        playbackController.setSpeed(gestureSpeed)
    }

    // 二改新增：长按临时倍速结束，恢复到长按前的实时倍速
    fun stopGestureSpeed() {
        if (!gestureSpeedActive) return
        gestureSpeedActive = false
        playbackController.setSpeed(speedBeforeGesture)
    }

    fun setSleepTimer(durationMs: Long?) {
        playbackController.setSleepTimer(durationMs)
    }

    fun toggleDanmaku() {
        viewModelScope.launch {
            danmakuPrefs.enabled.update { !it }
        }
    }

    // 二改新增：弹幕发送
    private val _danmakuSendVisible = MutableStateFlow(false)
    val danmakuSendVisible: StateFlow<Boolean> = _danmakuSendVisible.asStateFlow()

    private val _isSendingDanmaku = MutableStateFlow(false)
    val isSendingDanmaku: StateFlow<Boolean> = _isSendingDanmaku.asStateFlow()

    fun isLoggedIn(): Boolean = danmakuSendRepository.canSend()

    fun showDanmakuSendPanel() {
        _danmakuSendVisible.value = true
    }

    fun hideDanmakuSendPanel() {
        _danmakuSendVisible.value = false
    }

    fun sendDanmaku(
        message: String,
        color: Int = DanmakuSendRepository.DEFAULT_COLOR,
        mode: Int = DanmakuSendRepository.MODE_ROLLING,
        fontSize: Int = DanmakuSendRepository.DEFAULT_FONT_SIZE,
        attentionCommand: Boolean = false
    ) {
        if (_isSendingDanmaku.value) return

        val ids = videoState.value.ids
        if (!ids.danmakuReady) {
            showToast("视频未加载")
            return
        }

        val progress = player.value?.currentPosition ?: 0L

        _isSendingDanmaku.value = true
        viewModelScope.launch {
            val result = if (attentionCommand) {
                danmakuSendRepository.sendAttentionCommand(
                    aid = ids.aid,
                    cid = ids.cid,
                    progressMs = progress
                )
            } else {
                danmakuSendRepository.send(
                    aid = ids.aid,
                    cid = ids.cid,
                    message = message,
                    progressMs = progress,
                    color = color,
                    fontSize = fontSize,
                    mode = mode
                )
            }

            result.onSuccess {
                showToast("发送成功")
                _danmakuSendVisible.value = false
                // 二改新增：普通弹幕发送成功后通知 UI 本地即时上屏（带『』标记）
                if (!attentionCommand) {
                    _danmakuSentEvent.tryEmit(
                        DanmakuSentData(
                            text = message,
                            color = color,
                            mode = mode,
                            fontSize = fontSize
                        )
                    )
                }
            }.onFailure { error ->
                showToast(error.message ?: "发送失败")
            }

            _isSendingDanmaku.value = false
        }
    }

    // 二改新增：自己发送的弹幕数据（用于本地即时上屏）
    data class DanmakuSentData(
        val text: String,
        val color: Int,
        val mode: Int,
        val fontSize: Int
    )

    private val _danmakuSentEvent = MutableSharedFlow<DanmakuSentData>(extraBufferCapacity = 1)
    val danmakuSentEvent: SharedFlow<DanmakuSentData> = _danmakuSentEvent

    private val _toast = MutableStateFlow<String?>(null)
    val toast: MutableStateFlow<String?> = _toast

    // 二改新增：弹出提示，先清空再赋值保证连续相同消息也能触发
    fun showToast(message: String) {
        _toast.value = null
        viewModelScope.launch {
            kotlinx.coroutines.delay(50)
            _toast.value = message
        }
    }

    fun clearToast() {
        _toast.value = null
    }

    fun updateDanmaku(transform: (DanmakuConfig) -> DanmakuConfig) {
        viewModelScope.launch {
            danmakuPrefs.update(transform)
        }
    }

    fun switchPage(cid: Long) {
        val pageTarget = currentTarget() as? VideoTarget.Ugc ?: return
        val ids = videoState.value.ids
        if (ids.cid == cid) return
        if (ids.aid <= 0L || cid <= 0L) return
        val nextTarget = VideoTarget.Ugc(
            aid = ids.aid,
            cid = cid,
            bvid = ids.bvid,
            src = pageTarget.src
        )
        _targetStack.value = _targetStack.value.dropLast(1) + nextTarget
        playbackController.openVideo(nextTarget)
    }

    fun switchEpisode(target: VideoTarget) {
        val cur = currentTarget() ?: return
        if (cur == target) return
        _targetStack.value = _targetStack.value.dropLast(1) + target
        playbackController.openVideo(target)
    }

    private fun handlePlaybackEnded() {
        when (playbackPrefs.videoPlaybackMode.current) {
            VideoPlaybackMode.PauseAtEnd -> Unit
            VideoPlaybackMode.Loop -> {
                playbackController.seekTo(0L)
                playbackController.play()
            }
            VideoPlaybackMode.AutoNext -> {
                val target = currentTarget() ?: return
                val state = videoState.value
                val pages = state.detail?.pages.orEmpty()
                val pageIndex = pages.indexOfFirst { it.cid == state.ids.cid }
                val nextPage = pages.getOrNull(pageIndex + 1).takeIf { pageIndex >= 0 }
                if (target is VideoTarget.Ugc && nextPage != null) {
                    switchEpisode(target.copy(cid = nextPage.cid))
                    return
                }

                val episodes = state.detail?.season?.sections.orEmpty().asSequence()
                    .flatMap { it.eps.asSequence() }
                val nextEpisode = episodes
                    .dropWhile { episode ->
                        when (val episodeTarget = episode.target) {
                            is VideoTarget.Pgc -> target !is VideoTarget.Pgc || episodeTarget.epId != target.epId
                            is VideoTarget.Pugv -> target !is VideoTarget.Pugv || episodeTarget.epId != target.epId
                            is VideoTarget.Ugc -> target !is VideoTarget.Ugc || episodeTarget.aid != target.aid
                        }
                    }
                    .drop(1)
                    .firstOrNull()
                nextEpisode?.target?.let(::switchEpisode)
            }
        }
    }

    private fun currentTarget(): VideoTarget? {
        return _targetStack.value.lastOrNull()
    }
}
