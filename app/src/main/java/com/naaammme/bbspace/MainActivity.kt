package com.naaammme.bbspace

import android.content.Intent
import android.graphics.Color
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Bundle
import android.view.Display
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.core.net.toUri
import androidx.core.view.WindowCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.naaammme.bbspace.core.designsystem.component.AppUpdateDialog
import com.naaammme.bbspace.core.designsystem.component.AppUpdateDialogState
import com.naaammme.bbspace.core.designsystem.component.toDialogState
import com.naaammme.bbspace.core.designsystem.theme.BiliTheme
// 二改新增：选择复制底栏的顶层宿主，提供全局文字选择控制器
import com.naaammme.bbspace.core.designsystem.component.ProvideTextSelectionHost
import com.naaammme.bbspace.core.model.AppUpdateCheckResult
import com.naaammme.bbspace.core.model.FrameRateMode
import com.naaammme.bbspace.core.model.WebLinkParser
import com.naaammme.bbspace.core.model.WebLinkTarget
import com.naaammme.bbspace.core.settings.SystemPrefs
import com.naaammme.bbspace.core.settings.update.AppUpdateChecker
import com.naaammme.bbspace.feature.settings.navigation.SettingsNavigation
import com.naaammme.bbspace.navigation.AppNavHost
import com.naaammme.bbspace.playback.PipPlayback
import com.naaammme.bbspace.playback.PlaybackHostViewModel
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlin.math.abs
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var systemPrefs: SystemPrefs

    @Inject
    lateinit var updateChecker: AppUpdateChecker

    @Inject
    lateinit var settingsNavigation: SettingsNavigation

    // 二改新增：通过 viewModels() 获取播放宿主 VM（Activity scope，与 AppNavHost 内 hiltViewModel 同实例），
    // 避免 @Inject 直接注入 @HiltViewModel（Hilt 禁止），供 PiP 回调读取播放状态
    private val playbackHostViewModel: PlaybackHostViewModel by viewModels()

    private var updateDialog by mutableStateOf<AppUpdateDialogState?>(null)

    private var cachedDisplayModes: Array<Display.Mode>? = null

    private var pendingAppLink by mutableStateOf<WebLinkTarget?>(null)

    /** 二改新增：离开应用时若在播放视频/直播且 PiP 开关已开启，进入原生画中画继续播放 */
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (PipPlayback.isSupported() && playbackHostViewModel.shouldEnterPip()) {
            buildCurrentPipParams()?.let { enterPictureInPictureMode(it) }
        }
    }

    /** 二改新增：PiP 模式状态变化时同步给 PipPlayback 单例，驱动 PlaybackHost 切换渲染分支 */
    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: android.content.res.Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        PipPlayback.updateInPip(isInPictureInPictureMode)
    }

    // 二改新增：直接从 Media3 Player 取 videoSize，避免扩展 sessionState
    private fun buildCurrentPipParams(): android.app.PictureInPictureParams? {
        val player = playbackHostViewModel.player.value
        val w = player?.videoSize?.width ?: 0
        val h = player?.videoSize?.height ?: 0
        return PipPlayback.buildParams(this, w, h)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            autoCheckUpdate()
        }
        pendingAppLink = toAppLink(intent)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(
                lightScrim = Color.TRANSPARENT,
                darkScrim = Color.TRANSPARENT
            )
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        setContent {
            val shellViewModel: AppShellViewModel = hiltViewModel()
            val visualConfig by shellViewModel.themeVisualConfig.collectAsStateWithLifecycle()
            val animationSpeed by shellViewModel.animationSpeed.collectAsStateWithLifecycle()
            val pullRefreshDistanceDp by shellViewModel.pullRefreshDistanceDp.collectAsStateWithLifecycle()
            val preferredFrameRate by shellViewModel.preferredFrameRate.collectAsStateWithLifecycle()

            LaunchedEffect(preferredFrameRate) {
                applyFrameRate(preferredFrameRate)
            }
            BiliTheme(
                config = visualConfig,
                animationSpeed = animationSpeed,
                pullRefreshDistanceDp = pullRefreshDistanceDp
            ) {
                ApplySystemBarAppearance()
                // 二改新增：包一层文字选择宿主，使全局长按复制能呼出「选择复制」底栏
                ProvideTextSelectionHost {
                    AppNavHost(
                        settingsNavigation = settingsNavigation,
                        appLink = pendingAppLink,
                        onAppLinkConsumed = { pendingAppLink = null }
                    )
                }
                updateDialog?.let { release ->
                    AppUpdateDialog(
                        state = release,
                        onDismiss = { updateDialog = null },
                        onOpenUrl = {
                            updateDialog = null
                            startActivity(Intent(Intent.ACTION_VIEW, it.toUri()))
                        }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingAppLink = toAppLink(intent)
    }

    private fun autoCheckUpdate() {
        lifecycleScope.launch {
            if (!systemPrefs.autoCheckUpdate.get()) return@launch
            val result = updateChecker.check().getOrNull() ?: return@launch
            if (result is AppUpdateCheckResult.HasUpdate) {
                updateDialog = result.toDialogState()
            }
        }
    }

    private fun applyFrameRate(mode: FrameRateMode) {
        val attrs = window.attributes
        if (mode == FrameRateMode.AUTO) {
            attrs.preferredDisplayModeId = 0
            attrs.preferredRefreshRate = 0f
        } else {
            val targetMode = findBestDisplayMode(mode.value)
            if (targetMode != null) {
                attrs.preferredDisplayModeId = targetMode.modeId
            }
            attrs.preferredRefreshRate = mode.value
        }
        window.attributes = attrs
    }

    private fun findBestDisplayMode(targetHz: Float): Display.Mode? {
        val display = getSystemService(DisplayManager::class.java)
            ?.getDisplay(Display.DEFAULT_DISPLAY)
            ?: return null
        val currentMode = display.mode
        val w = currentMode.physicalWidth
        val h = currentMode.physicalHeight
        val modes = cachedDisplayModes ?: display.supportedModes
            ?.also { cachedDisplayModes = it }
            ?: return null
        return modes
            .filter { it.physicalWidth == w && it.physicalHeight == h }
            .minByOrNull { abs(it.refreshRate - targetHz) }
            ?.takeIf { abs(it.refreshRate - targetHz) < 5f }
    }

    private fun toAppLink(intent: Intent?): WebLinkTarget? {
        val url = intent?.dataString ?: return null
        return when (val target = WebLinkParser.parse(url)) {
            is WebLinkTarget.ToVideo,
            is WebLinkTarget.ToSpace,
            is WebLinkTarget.ToLive -> target
            is WebLinkTarget.External,
            is WebLinkTarget.Stay -> null
        }
    }

    @Composable
    private fun ApplySystemBarAppearance() {
        val view = LocalView.current
        val useDarkSystemBarContent = MaterialTheme.colorScheme.background.luminance() > 0.5f

        if (!view.isInEditMode) {
            SideEffect {
                val insetsController = WindowCompat.getInsetsController(window, view)
                insetsController.isAppearanceLightStatusBars = useDarkSystemBarContent
                insetsController.isAppearanceLightNavigationBars = useDarkSystemBarContent
            }
        }
    }
}
