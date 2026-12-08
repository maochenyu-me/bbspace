package com.naaammme.bbspace.feature.settings.navigation

import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import com.naaammme.bbspace.core.settings.AppearancePrefs
import com.naaammme.bbspace.core.settings.PlaybackPrefs
import com.naaammme.bbspace.core.settings.SystemPrefs
import com.naaammme.bbspace.feature.settings.SettingsScreen
import com.naaammme.bbspace.feature.settings.about.AboutScreen
import com.naaammme.bbspace.feature.settings.appearance.AppearanceSettingsScreen
import com.naaammme.bbspace.feature.settings.audioVideo.AudioVideoSettingsScreen
import com.naaammme.bbspace.feature.settings.errorlog.ErrorLogScreen
import com.naaammme.bbspace.feature.settings.feed.FeedSettingsScreen
// 二改新增：首页 Tab 设置页（控制首页 tab 显隐）
import com.naaammme.bbspace.feature.settings.homeTab.HomeTabSettingsScreen
import com.naaammme.bbspace.feature.settings.performance.PerformanceSettingsScreen
import com.naaammme.bbspace.feature.settings.privacy.PrivacySettingsScreen
import javax.inject.Inject

const val SETTINGS_ROUTE = "settings"
const val APPEARANCE_ROUTE = "settings/appearance"
const val PERFORMANCE_ROUTE = "settings/performance"
const val PRIVACY_ROUTE = "settings/privacy"
const val FEED_SETTINGS_ROUTE = "settings/feed"
const val AUDIO_VIDEO_ROUTE = "settings/audio_video"
const val ERROR_LOG_ROUTE = "settings/error_log"
const val ABOUT_ROUTE = "settings/about"
const val HOME_INTEREST_ROUTE = "home/interest"
// 二改新增：首页 Tab 设置页路由
const val HOME_TAB_ROUTE = "settings/home_tab"

class SettingsNavigation @Inject constructor(
    private val appearancePrefs: AppearancePrefs,
    private val playbackPrefs: PlaybackPrefs,
    private val systemPrefs: SystemPrefs
) {
    fun register(graph: NavGraphBuilder, navController: NavHostController) = with(graph) {
        composable(SETTINGS_ROUTE) {
            SettingsScreen(
                onBack = { navController.popBackStack() },
                onNavigateToAppearance = { navController.navigate(APPEARANCE_ROUTE) },
                onNavigateToPerformance = { navController.navigate(PERFORMANCE_ROUTE) },
                onNavigateToFeed = { navController.navigate(FEED_SETTINGS_ROUTE) },
                onNavigateToAudioVideo = { navController.navigate(AUDIO_VIDEO_ROUTE) },
                onNavigateToPrivacy = { navController.navigate(PRIVACY_ROUTE) },
                onNavigateToErrorLog = { navController.navigate(ERROR_LOG_ROUTE) },
                onNavigateToAbout = { navController.navigate(ABOUT_ROUTE) }
            )
        }

        composable(APPEARANCE_ROUTE) {
            AppearanceSettingsScreen(
                onBack = { navController.popBackStack() },
                prefs = appearancePrefs,
                // 二改新增：跳转首页 Tab 设置页
                onNavigateToHomeTab = { navController.navigate(HOME_TAB_ROUTE) }
            )
        }

        composable(PERFORMANCE_ROUTE) {
            PerformanceSettingsScreen(
                onBack = { navController.popBackStack() },
                useSystemDns = systemPrefs.useSystemDns,
                preferredFrameRate = appearancePrefs.preferredFrameRate
            )
        }

        composable(AUDIO_VIDEO_ROUTE) {
            AudioVideoSettingsScreen(onBack = { navController.popBackStack() }, prefs = playbackPrefs)
        }

        composable(PRIVACY_ROUTE) {
            PrivacySettingsScreen(onBack = { navController.popBackStack() })
        }

        composable(FEED_SETTINGS_ROUTE) {
            FeedSettingsScreen(
                onBack = { navController.popBackStack() },
                onNavigateToInterest = { navController.navigate(HOME_INTEREST_ROUTE) }
            )
        }

        // 二改新增：首页 Tab 设置页路由注册
        composable(HOME_TAB_ROUTE) {
            HomeTabSettingsScreen(onBack = { navController.popBackStack() })
        }

        composable(ERROR_LOG_ROUTE) {
            ErrorLogScreen(onBack = { navController.popBackStack() })
        }

        composable(ABOUT_ROUTE) {
            val context = LocalContext.current
            val pm = context.packageManager
            val info = pm.getPackageInfo(context.packageName, 0)
            @Suppress("DEPRECATION")
            val versionCode = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P)
                info.longVersionCode else info.versionCode.toLong()
            AboutScreen(
                onBack = { navController.popBackStack() },
                versionName = info.versionName ?: "unknown",
                versionCode = versionCode
            )
        }
    }
}
