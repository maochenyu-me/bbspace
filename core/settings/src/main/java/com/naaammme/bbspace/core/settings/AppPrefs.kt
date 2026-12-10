package com.naaammme.bbspace.core.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.naaammme.bbspace.core.common.log.Logger
import com.naaammme.bbspace.core.model.AnimationSpeed
import com.naaammme.bbspace.core.model.CornerStyle
import com.naaammme.bbspace.core.model.DEFAULT_PULL_REFRESH_DISTANCE_DP
import com.naaammme.bbspace.core.model.DEFAULT_ROUND_SCREEN_SAFE_PADDING_SCALE
import com.naaammme.bbspace.core.model.DEFAULT_SEED_COLOR_ARGB
import com.naaammme.bbspace.core.model.DanmakuConfig
import com.naaammme.bbspace.core.model.DecoderMode
import com.naaammme.bbspace.core.model.FrameRateMode
import com.naaammme.bbspace.core.model.NavTransitionConfig
import com.naaammme.bbspace.core.model.PaletteStyle
import com.naaammme.bbspace.core.model.PlayerBufferProfile
import com.naaammme.bbspace.core.model.PlayerConfig
import com.naaammme.bbspace.core.model.ThemeMode
import com.naaammme.bbspace.core.model.ThemeVisualConfig
import com.naaammme.bbspace.core.model.TransitionStyle
import com.naaammme.bbspace.core.model.VideoCdnMode
import com.naaammme.bbspace.core.model.VideoCodec
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.enums.enumEntries
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val INTEREST_DONE_KEY = "interest_done"
private val Context.appSettingsDataStore by preferencesDataStore("app_settings")

fun <T> Flow<T>.stateInWhileSubscribed(
    scope: CoroutineScope,
    initialValue: T
): StateFlow<T> = stateIn(
    scope = scope,
    started = SharingStarted.WhileSubscribed(5_000),
    initialValue = initialValue
)

class Setting<T> internal constructor(
    val key: String,
    val defaultValue: T,
    private val dataStore: DataStore<Preferences>,
    private val prefsState: StateFlow<Preferences?>,
    private val writeScope: CoroutineScope,
    internal val read: (Preferences) -> T,
    internal val write: (MutablePreferences, T) -> Unit
) {
    val current: T
        get() = prefsState.value?.let(read) ?: defaultValue

    val flow: Flow<T> = prefsState.filterNotNull().map(read).distinctUntilChanged()

    fun stateIn(scope: CoroutineScope): StateFlow<T> =
        flow.stateInWhileSubscribed(scope, current)

    suspend fun get(): T = read(dataStore.data.first())

    suspend fun set(value: T) {
        withContext(NonCancellable) {
            dataStore.edit { write(it, value) }
        }
    }

    fun commit(value: T) {
        writeScope.launch {
            dataStore.edit { write(it, value) }
        }
    }

    suspend fun update(transform: (T) -> T) {
        withContext(NonCancellable) {
            dataStore.edit { prefs -> write(prefs, transform(read(prefs))) }
        }
    }
}

@Singleton
class SettingStore @Inject constructor(
    @param:ApplicationContext context: Context
) {
    // 直接使用 DataStore 的缓存和数据流
    private val dataStore = context.appSettingsDataStore
    private val readScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val writeErrorHandler = CoroutineExceptionHandler { _, throwable ->
        Logger.e("SettingStore", throwable) { "写入设置失败" }
    }
    private val writeScope = CoroutineScope(
        SupervisorJob() + Dispatchers.IO.limitedParallelism(1) + writeErrorHandler
    )
    private val prefsState: StateFlow<Preferences?> = dataStore.data.stateIn(
        scope = readScope,
        started = SharingStarted.Eagerly,
        initialValue = null
    )

    internal fun boolean(key: String, default: Boolean): Setting<Boolean> =
        createSetting(booleanPreferencesKey(key), default)

    internal fun int(key: String, default: Int, range: IntRange? = null): Setting<Int> =
        createSetting(intPreferencesKey(key), default) { value ->
            range?.let { value.coerceIn(it) } ?: value
        }

    internal fun float(
        key: String,
        default: Float,
        range: ClosedFloatingPointRange<Float>
    ): Setting<Float> =
        createSetting(floatPreferencesKey(key), default) { value ->
            value.takeUnless(Float::isNaN)?.coerceIn(range) ?: default
        }

    // 二改新增：String 类型设置，用于存储逗号分隔的首页 tab 顺序
    internal fun string(key: String, default: String): Setting<String> =
        createSetting(stringPreferencesKey(key), default)

    internal inline fun <reified E : Enum<E>> enum(key: String, default: E): Setting<E> =
        enum(key, default, enumEntries<E>())

    internal fun <E : Enum<E>> enum(key: String, default: E, entries: List<E>): Setting<E> {
        val prefKey = stringPreferencesKey(key)
        return Setting(
            key = key,
            defaultValue = default,
            dataStore = dataStore,
            prefsState = prefsState,
            writeScope = writeScope,
            read = { prefs ->
                val name = prefs[prefKey]
                entries.firstOrNull { it.name == name } ?: default
            },
            write = { prefs, value -> prefs[prefKey] = value.name }
        )
    }

    internal fun <R> observe(transform: (Reader) -> R): Flow<R> =
        prefsState.filterNotNull().map { transform(Reader(it)) }.distinctUntilChanged()

    internal fun <R> current(transform: (Reader) -> R, default: R): R =
        prefsState.value?.let { transform(Reader(it)) } ?: default

    internal suspend fun <R> read(transform: (Reader) -> R): R =
        transform(Reader(dataStore.data.first()))

    internal suspend fun editBatch(block: (Editor) -> Unit) {
        withContext(NonCancellable) {
            dataStore.edit { block(Editor(it)) }
        }
    }

    suspend fun resetAllSettings() {
        withContext(NonCancellable) {
            dataStore.edit { prefs ->
                prefs.asMap().keys.filter { it.name != INTEREST_DONE_KEY }.forEach { prefs.remove(it) }
            }
        }
    }

    // 二改新增：读取全部原始键值对（供备份导出用），返回 键名 -> (类型, 值字符串)
    internal suspend fun readAllRaw(): Map<String, Pair<String, String>> =
        dataStore.data.first().asMap().mapNotNull { (key, value) ->
            val type = when (value) {
                is Boolean -> "boolean"
                is Int -> "int"
                is Long -> "long"
                is Float -> "float"
                is String -> "string"
                else -> return@mapNotNull null // Set 等类型暂不支持备份
            }
            key.name to (type to value.toString())
        }.toMap()

    // 二改新增：按 (类型, 值字符串) 批量写入原始键值对（供备份导入用）
    internal suspend fun writeAllRaw(entries: Map<String, Pair<String, String>>): Int {
        var count = 0
        withContext(NonCancellable) {
            dataStore.edit { prefs ->
                entries.forEach { (name, typeValue) ->
                    val (type, raw) = typeValue
                    try {
                        when (type) {
                            "boolean" -> prefs[booleanPreferencesKey(name)] = raw.toBooleanStrict()
                            "int" -> prefs[intPreferencesKey(name)] = raw.toInt()
                            "long" -> prefs[longPreferencesKey(name)] = raw.toLong()
                            "float" -> prefs[floatPreferencesKey(name)] = raw.toFloat()
                            "string" -> prefs[stringPreferencesKey(name)] = raw
                            else -> return@forEach
                        }
                        count++
                    } catch (e: Exception) {
                        Logger.w("SettingStore") { "备份恢复单项失败 key=$name: ${e.message}" }
                    }
                }
            }
        }
        return count
    }

    private fun <T> createSetting(
        key: Preferences.Key<T>,
        default: T,
        normalize: (T) -> T = { it }
    ): Setting<T> = Setting(
        key = key.name,
        defaultValue = normalize(default),
        dataStore = dataStore,
        prefsState = prefsState,
        writeScope = writeScope,
        read = { prefs -> normalize(prefs[key] ?: default) },
        write = { prefs, value -> prefs[key] = normalize(value) }
    )

    internal class Reader(private val prefs: Preferences) {
        operator fun <T> get(setting: Setting<T>): T = setting.read(prefs)
    }

    internal class Editor(private val prefs: MutablePreferences) {
        val reader = Reader(prefs)

        operator fun <T> set(setting: Setting<T>, value: T) {
            setting.write(prefs, value)
        }
    }
}

@Singleton
class AppearancePrefs @Inject constructor(
    private val store: SettingStore
) {
    val themeMode = store.enum("theme_mode", ThemeMode.SYSTEM)
    val seedColorArgb = store.int("seed_color", DEFAULT_SEED_COLOR_ARGB)
    val useDynamicColor = store.boolean("use_dynamic_color", true)
    val paletteStyle = store.enum("palette_style", PaletteStyle.TONAL_SPOT)
    val swapBaseColors = store.boolean("swap_base_colors", false)
    val fontScale = store.float("font_scale", 1.0f, range = 0.6f..1.4f)
    val uiScale = store.float("ui_scale", 1.0f, range = 0.5f..1.1f)
    val roundScreenSafePaddingScale = store.float(
        "round_screen_safe_padding_scale",
        DEFAULT_ROUND_SCREEN_SAFE_PADDING_SCALE,
        range = 0f..1.5f
    )
    val pullRefreshDistanceDp = store.float(
        "pull_refresh_distance",
        DEFAULT_PULL_REFRESH_DISTANCE_DP,
        range = 16f..160f
    )
    val animationSpeed = store.enum("animation_speed", AnimationSpeed.NORMAL)
    val transitionStyle = store.enum("transition_style", TransitionStyle.SHARED_AXIS_Z)
    val isPureBlack = store.boolean("is_pure_black", false)
    val preferredFrameRate = store.enum("frame_rate_mode", FrameRateMode.AUTO)
    val cornerStyle = store.enum("corner_style", CornerStyle.STANDARD)
    val fixBottomBar = store.boolean("fix_bottom_bar", true)
    // 二改新增：交互栏图标化开关，开启后视频交互栏和动态页统计改为图标+数字展示
    val useInteractionIcon = store.boolean("use_interaction_icon", false)

    val themeVisualConfig: Flow<ThemeVisualConfig> = store.observe(::readThemeVisual)

    val navTransitionConfig: Flow<NavTransitionConfig> = store.observe(::readNavTransition)

    fun currentThemeVisual(): ThemeVisualConfig =
        store.current(::readThemeVisual, ThemeVisualConfig())

    fun currentNavTransition(): NavTransitionConfig =
        store.current(::readNavTransition, NavTransitionConfig())

    private fun readThemeVisual(reader: SettingStore.Reader): ThemeVisualConfig {
        return ThemeVisualConfig(
            themeMode = reader[themeMode],
            seedColorArgb = reader[seedColorArgb],
            useDynamicColor = reader[useDynamicColor],
            paletteStyle = reader[paletteStyle],
            swapBaseColors = reader[swapBaseColors],
            fontScale = reader[fontScale],
            uiScale = reader[uiScale],
            isPureBlack = reader[isPureBlack],
            cornerStyle = reader[cornerStyle]
        )
    }

    private fun readNavTransition(reader: SettingStore.Reader): NavTransitionConfig {
        return NavTransitionConfig(
            transitionStyle = reader[transitionStyle],
            animationSpeed = reader[animationSpeed]
        )
    }
}

enum class SponsorBlockMode {
    Off,
    Manual,
    Automatic
}

enum class VideoPlaybackMode(val label: String) {
    AutoNext("自动联播"),
    Loop("单曲循环"),
    PauseAtEnd("播完暂停")
}

enum class SponsorBlockCategory(val code: String, val label: String, val color: Long, val bit: Int) {
    Sponsor("sponsor", "赞助广告", 0xFF00D400, 1 shl 0),
    Intro("intro", "片头 / 动画", 0xFF00FFFF, 1 shl 1),
    Outro("outro", "片尾 / 鸣谢", 0xFF6565FF, 1 shl 2),
    Interaction("interaction", "互动提醒", 0xFFCC00FF, 1 shl 3),
    SelfPromo("selfpromo", "自我推广", 0xFFFFFF00, 1 shl 4),
    MusicOffTopic("music_offtopic", "音乐 / 非主题", 0xFFFF9900, 1 shl 5),
    Preview("preview", "下集预告", 0xFF008FD6, 1 shl 6),
    Filler("filler", "无意义填充", 0xFFAA66FF, 1 shl 7)
}

@Singleton
class PlaybackPrefs @Inject constructor(
    private val store: SettingStore
) {
    val enableHdrAnd8k = store.boolean("enable_hdr_8k", false)
    val defaultVideoQuality = store.int("default_video_quality", 64)
    val defaultAudioQuality = store.int("default_audio_quality", 0)
    val forceHttps = store.boolean("force_https", false)
    val needTrial = store.boolean("need_trial", false)
    val preferredCodec = store.enum("preferred_codec", VideoCodec.HEVC)
    val enableWebPlayback = store.boolean("enable_web_playback", false)
    val bufferProfile = store.enum("buffer_profile", PlayerBufferProfile.FastStart)
    val backgroundPlayback = store.boolean("bg_play", true)
    val inAppMiniPlayer = store.boolean("in_app_mini_player", true)
    // 二改新增：新版小窗开关（点按呼出控件+捏合缩放+记忆尺寸），默认关闭走原版
    val newMiniPlayer = store.boolean("new_mini_player", false)
    val reportPlayback = store.boolean("report_playback", true)
    val preferSoftwareDecode = store.boolean("prefer_soft_dec", false)
    val decoderFallback = store.boolean("dec_fallback", true)
    val autoRotateFullscreen = store.boolean("auto_rotate_fullscreen", false)
    val autoPlay = store.boolean("auto_play", true)
    val gestureSpeed = store.float("gesture_speed", 2f, range = 0.25f..3f)
    // 二改：双击侧边跳转秒数范围扩展至 1-600 秒，并新增独立启用开关
    val doubleTapSeekSec = store.int("double_tap_seek_sec", 20, range = 1..600)
    val doubleTapSideSeekEnabled = store.boolean("double_tap_side_seek_enabled", true)
    // 二改新增：原生画中画（PiP）开关（默认关闭）
    val pipEnabled = store.boolean("pip_enabled", false)
    // 二改新增：画面中部竖向滑动切换全屏开关（默认关闭）
    val centerSwipeFullscreenEnabled = store.boolean("center_swipe_fullscreen_enabled", false)
    // 二改新增：全屏滑动手势方向反转（默认非全屏上滑进全屏/全屏下滑退出，开启后反过来）
    val fullscreenSwipeReverse = store.boolean("fullscreen_swipe_reverse", false)
    // 二改新增：竖屏全屏弹幕开关/发送按钮放底部（默认 false=在顶栏，开启后移到底部控制栏）
    val danmakuButtonsAtBottom = store.boolean("danmaku_buttons_at_bottom", false)
    // 二改新增：高能进度条开关（弹幕密度山脊，默认关闭）
    val energyProgressBar = store.boolean("energy_progress_bar", false)
    val videoCdnMode = store.enum("video_cdn_mode", VideoCdnMode.Backup2)
    val videoPlaybackMode = store.enum("video_playback_mode", VideoPlaybackMode.PauseAtEnd)
    val sponsorBlockMode = store.enum("sponsor_block_mode", SponsorBlockMode.Off)
    val sponsorBlockCategories = store.int(
        "sponsor_block_categories",
        SponsorBlockCategory.Sponsor.bit or SponsorBlockCategory.Intro.bit or SponsorBlockCategory.Outro.bit
    )

    suspend fun readPlayerConfig(): PlayerConfig = store.read {
        val buffer = it[bufferProfile]
        PlayerConfig(
            minBufferMs = buffer.minBufferMs,
            maxBufferMs = buffer.maxBufferMs,
            playBufferMs = buffer.playBufferMs,
            rebufferMs = buffer.rebufferMs,
            backBufferMs = buffer.backBufferMs,
            decoderMode = if (it[preferSoftwareDecode]) DecoderMode.Soft else DecoderMode.Hard,
            decoderFallback = it[decoderFallback]
        )
    }

    suspend fun readRequestSettings(): RequestSettings = store.read {
        RequestSettings(
            enableHdrAnd8k = it[enableHdrAnd8k],
            needTrial = it[needTrial],
            preferredCodec = it[preferredCodec],
            forceHttps = it[forceHttps]
        )
    }

    suspend fun readOpenVideoSettings(): OpenVideoSettings = store.read {
        OpenVideoSettings(
            defaultVideoQuality = it[defaultVideoQuality],
            defaultAudioQuality = it[defaultAudioQuality],
            videoCdnMode = it[videoCdnMode],
            // 跳过广告设置在下次打开视频时生效
            sponsorBlockMode = it[sponsorBlockMode],
            sponsorBlockCategories = it[sponsorBlockCategories]
        )
    }

    data class RequestSettings(
        val enableHdrAnd8k: Boolean,
        val needTrial: Boolean,
        val preferredCodec: VideoCodec,
        val forceHttps: Boolean
    )

    data class OpenVideoSettings(
        val defaultVideoQuality: Int,
        val defaultAudioQuality: Int,
        val videoCdnMode: VideoCdnMode,
        val sponsorBlockMode: SponsorBlockMode,
        val sponsorBlockCategories: Int
    )
}

@Singleton
class DanmakuPrefs @Inject constructor(
    private val store: SettingStore
) {
    val enabled = store.boolean("danmaku_enabled", false)
    val areaPercent = store.int("danmaku_area_percent", 100, range = 25..100)
    val opacity = store.float("danmaku_opacity", 1f, range = 0.1f..1f)
    val textScale = store.float("danmaku_text_scale", 1f, range = 0.5f..2f)
    val speed = store.float("danmaku_speed", 1f, range = 0.5f..2f)
    val densityLevel = store.int("danmaku_density", 1, range = 0..2)
    val weightFilterLevel = store.int("danmaku_weight_filter_level", 2, range = 0..10)
    val mergeDuplicates = store.boolean("danmaku_merge_duplicates", true)
    val showTop = store.boolean("danmaku_show_top", true)
    val showBottom = store.boolean("danmaku_show_bottom", true)
    val showScrollRl = store.boolean("danmaku_show_scroll_rl", true)

    val config: Flow<DanmakuConfig> = store.observe(::readConfig)

    fun currentConfig(): DanmakuConfig = store.current(::readConfig, DanmakuConfig())

    suspend fun update(transform: (DanmakuConfig) -> DanmakuConfig) {
        store.editBatch { editor ->
            val current = readConfig(editor.reader)
            val next = transform(current)
            if (next == current) return@editBatch
            if (next.enabled != current.enabled) editor[enabled] = next.enabled
            if (next.areaPercent != current.areaPercent) editor[areaPercent] = next.areaPercent
            if (next.opacity != current.opacity) editor[opacity] = next.opacity
            if (next.textScale != current.textScale) editor[textScale] = next.textScale
            if (next.speed != current.speed) editor[speed] = next.speed
            if (next.densityLevel != current.densityLevel) editor[densityLevel] = next.densityLevel
            if (next.weightFilterLevel != current.weightFilterLevel) {
                editor[weightFilterLevel] = next.weightFilterLevel
            }
            if (next.mergeDuplicates != current.mergeDuplicates) {
                editor[mergeDuplicates] = next.mergeDuplicates
            }
            if (next.showTop != current.showTop) editor[showTop] = next.showTop
            if (next.showBottom != current.showBottom) editor[showBottom] = next.showBottom
            if (next.showScrollRl != current.showScrollRl) editor[showScrollRl] = next.showScrollRl
        }
    }

    private fun readConfig(reader: SettingStore.Reader): DanmakuConfig {
        return DanmakuConfig(
            enabled = reader[enabled],
            areaPercent = reader[areaPercent],
            opacity = reader[opacity],
            textScale = reader[textScale],
            speed = reader[speed],
            densityLevel = reader[densityLevel],
            weightFilterLevel = reader[weightFilterLevel],
            mergeDuplicates = reader[mergeDuplicates],
            showTop = reader[showTop],
            showBottom = reader[showBottom],
            showScrollRl = reader[showScrollRl]
        )
    }
}

@Singleton
class FeedPrefs @Inject constructor(
    private val store: SettingStore
) {
    val hdFeed = store.boolean("hd_feed", false)
    val personalizedRcmd = store.boolean("personalized_rcmd", true)
    val lessonsMode = store.boolean("lessons_mode", false)
    val teenagersMode = store.boolean("teenagers_mode", false)
    val teenagersAge = store.int("teenagers_age", DEFAULT_TEENAGERS_AGE, range = MIN_TEENAGERS_AGE..MAX_TEENAGERS_AGE)
    val interestDone = store.boolean(INTEREST_DONE_KEY, false)
    // 二改新增：首页推荐网格列数（竖屏/横屏独立，范围 1-5）
    val feedGridColumnsPortrait = store.int("feed_grid_columns_portrait", DEFAULT_FEED_GRID_COLUMNS_PORTRAIT, range = MIN_FEED_GRID_COLUMNS..MAX_FEED_GRID_COLUMNS)
    val feedGridColumnsLandscape = store.int("feed_grid_columns_landscape", DEFAULT_FEED_GRID_COLUMNS_LANDSCAPE, range = MIN_FEED_GRID_COLUMNS..MAX_FEED_GRID_COLUMNS)

    // 二改新增：首页 tab 展示开关（FM/推荐/热门/直播/专栏），推荐固定开启
    val homeTabListen = store.boolean("home_tab_show_listen", true)
    val homeTabRecommend = store.boolean("home_tab_show_recommend", true)
    val homeTabPopular = store.boolean("home_tab_show_popular", true)
    val homeTabLive = store.boolean("home_tab_show_live", true)
    val homeTabArticle = store.boolean("home_tab_show_article", true)

    // 二改新增：首页 tab 顺序，逗号分隔的 tab 名称列表（推荐可移动但不可隐藏）
    val homeTabOrder = store.string("home_tab_order", "LISTEN,RECOMMEND,POPULAR,LIVE,ARTICLE")

    suspend fun readRequestSettings(): RequestSettings = store.read {
        RequestSettings(
            hdFeed = it[hdFeed],
            personalizedRcmd = it[personalizedRcmd],
            lessonsMode = it[lessonsMode],
            teenagersMode = it[teenagersMode],
            teenagersAge = it[teenagersAge]
        )
    }

    data class RequestSettings(
        val hdFeed: Boolean,
        val personalizedRcmd: Boolean,
        val lessonsMode: Boolean,
        val teenagersMode: Boolean,
        val teenagersAge: Int
    )

    private companion object {
        const val DEFAULT_TEENAGERS_AGE = 16
        const val MIN_TEENAGERS_AGE = 1
        const val MAX_TEENAGERS_AGE = 17
        // 二改新增：首页推荐网格列数范围与默认值
        const val MIN_FEED_GRID_COLUMNS = 1
        const val MAX_FEED_GRID_COLUMNS = 5
        const val DEFAULT_FEED_GRID_COLUMNS_PORTRAIT = 2
        const val DEFAULT_FEED_GRID_COLUMNS_LANDSCAPE = 4
    }
}

@Singleton
class SystemPrefs @Inject constructor(
    store: SettingStore
) {
    val autoCheckUpdate = store.boolean("auto_check_update", true)
    val useSystemDns = store.boolean("use_system_dns", false)
    val blockGaia = store.boolean("block_gaia", false)
}

// 二改新增：搜索页偏好设置（热搜开关、搜索历史记录开关）
@Singleton
class SearchPrefs @Inject constructor(
    private val store: SettingStore
) {
    // 热搜功能总开关，关闭后搜索页不显示热搜区域
    val hotSearchEnabled = store.boolean("hot_search_enabled", true)

    // 搜索历史记录开关，关闭后新搜索不写入历史（已有记录保留）
    val recordSearchHistory = store.boolean("record_search_history", true)
}
