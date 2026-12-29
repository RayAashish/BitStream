package app.veyra.player.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.veyra.player.data.model.AudioSortOrder
import app.veyra.player.data.model.ScreenOrientationMode
import app.veyra.player.data.model.SortOrder
import app.veyra.player.engine.DecoderMode
import app.veyra.player.engine.VideoOutputMode
import app.veyra.player.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.veyraDataStore: DataStore<Preferences> by preferencesDataStore(name = "veyra_prefs")

data class UserPreferences(
    val defaultDecoder: DecoderMode = DecoderMode.HW,
    val videoOutputMode: VideoOutputMode = VideoOutputMode.GPU_NEXT,
    val autoDecoderFallback: Boolean = true,
    val seekStepSeconds: Int = 10,
    val doubleTapSeekEnabled: Boolean = true,
    val defaultPlaybackSpeed: Float = 1.0f,
    val allowVolumeBoost: Boolean = true,
    val backgroundAudioEnabled: Boolean = false,
    val autoResumeEnabled: Boolean = true,
    val defaultSubtitleScale: Float = 1.0f,
    val defaultSubtitlePosY: Int = 95,
    val rememberBrightness: Boolean = true,
    val lastBrightness: Float = -1f,
    val sortOrder: SortOrder = SortOrder.NAME_ASC,
    val audioSortOrder: AudioSortOrder = AudioSortOrder.RECENT,
    val gridView: Boolean = false,
    val folderGridView: Boolean = false,
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val pureBlackOled: Boolean = true,
    val showAudioTab: Boolean = true,
    val showChannelsTab: Boolean = false,
    val showRadioTab: Boolean = false,
    val showSportsTab: Boolean = false,
    val scanHiddenFolders: Boolean = false,
    val playerOrientationMode: ScreenOrientationMode = ScreenOrientationMode.AUTO_ROTATION,
    val preferredAudioLanguage: String = "auto",
    val lastLibraryScanMs: Long = 0L,
)

class UserPreferencesRepository(private val context: Context) {
    private object Keys {
        val SCHEMA_VERSION = intPreferencesKey("prefs_schema_version")
        val DEFAULT_DECODER = stringPreferencesKey("default_decoder")
        val VIDEO_OUTPUT = stringPreferencesKey("video_output_mode")
        val AUTO_FALLBACK = booleanPreferencesKey("auto_fallback")
        val SEEK_STEP = intPreferencesKey("seek_step_sec")
        val DOUBLE_TAP_SEEK = booleanPreferencesKey("double_tap_seek")
        val DEFAULT_SPEED = floatPreferencesKey("default_speed")
        val ALLOW_BOOST = booleanPreferencesKey("allow_volume_boost")
        val BG_AUDIO = booleanPreferencesKey("background_audio")
        val AUTO_RESUME = booleanPreferencesKey("auto_resume")
        val SUB_SCALE = floatPreferencesKey("sub_scale")
        val SUB_POS_Y = intPreferencesKey("sub_pos_y")
        val REMEMBER_BRIGHTNESS = booleanPreferencesKey("remember_brightness")
        val LAST_BRIGHTNESS = floatPreferencesKey("last_brightness")
        val SORT_ORDER = stringPreferencesKey("sort_order")
        val AUDIO_SORT_ORDER = stringPreferencesKey("audio_sort_order")
        val GRID_VIEW = booleanPreferencesKey("grid_view")
        val FOLDER_GRID_VIEW = booleanPreferencesKey("folder_grid_view")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val PURE_BLACK = booleanPreferencesKey("pure_black_oled")
        val SHOW_AUDIO_TAB = booleanPreferencesKey("show_audio_tab")
        val SHOW_CHANNELS_TAB = booleanPreferencesKey("show_channels_tab")
        val SHOW_RADIO_TAB = booleanPreferencesKey("show_radio_tab")
        val SHOW_SPORTS_TAB = booleanPreferencesKey("show_sports_tab")
        val SCAN_HIDDEN = booleanPreferencesKey("scan_hidden_folders")
        val ORIENTATION_MODE = stringPreferencesKey("player_orientation_mode")
        val PREFERRED_AUDIO_LANG = stringPreferencesKey("preferred_audio_lang")
        val LAST_SCAN = stringPreferencesKey("last_scan_ms")
    }

    val preferences: Flow<UserPreferences> = context.veyraDataStore.data.map { p ->
        UserPreferences(
            defaultDecoder = p[Keys.DEFAULT_DECODER]?.let { runCatching { DecoderMode.valueOf(it) }.getOrNull() } ?: DecoderMode.HW,
            videoOutputMode = VideoOutputMode.fromStored(p[Keys.VIDEO_OUTPUT]),
            autoDecoderFallback = p[Keys.AUTO_FALLBACK] ?: true,
            seekStepSeconds = p[Keys.SEEK_STEP] ?: 10,
            doubleTapSeekEnabled = p[Keys.DOUBLE_TAP_SEEK] ?: true,
            defaultPlaybackSpeed = p[Keys.DEFAULT_SPEED] ?: 1.0f,
            allowVolumeBoost = p[Keys.ALLOW_BOOST] ?: true,
            backgroundAudioEnabled = p[Keys.BG_AUDIO] ?: false,
            autoResumeEnabled = p[Keys.AUTO_RESUME] ?: true,
            defaultSubtitleScale = p[Keys.SUB_SCALE] ?: 1.0f,
            defaultSubtitlePosY = p[Keys.SUB_POS_Y] ?: 95,
            rememberBrightness = p[Keys.REMEMBER_BRIGHTNESS] ?: true,
            lastBrightness = p[Keys.LAST_BRIGHTNESS] ?: -1f,
            sortOrder = p[Keys.SORT_ORDER]?.let { runCatching { SortOrder.valueOf(it) }.getOrNull() } ?: SortOrder.NAME_ASC,
            audioSortOrder = p[Keys.AUDIO_SORT_ORDER]?.let { runCatching { AudioSortOrder.valueOf(it) }.getOrNull() } ?: AudioSortOrder.RECENT,
            gridView = p[Keys.GRID_VIEW] ?: false,
            folderGridView = p[Keys.FOLDER_GRID_VIEW] ?: false,
            themeMode = AppThemeMode.fromStored(p[Keys.THEME_MODE]),
            pureBlackOled = p[Keys.PURE_BLACK] ?: true,
            showAudioTab = p[Keys.SHOW_AUDIO_TAB] ?: true,
            showChannelsTab = p[Keys.SHOW_CHANNELS_TAB] ?: false,
            showRadioTab = p[Keys.SHOW_RADIO_TAB] ?: false,
            showSportsTab = p[Keys.SHOW_SPORTS_TAB] ?: false,
            scanHiddenFolders = p[Keys.SCAN_HIDDEN] ?: false,
            playerOrientationMode = ScreenOrientationMode.fromStored(p[Keys.ORIENTATION_MODE]),
            preferredAudioLanguage = p[Keys.PREFERRED_AUDIO_LANG] ?: "auto",
            lastLibraryScanMs = p[Keys.LAST_SCAN]?.toLongOrNull() ?: 0L,
        )
    }

    /**
     * One-time migration on v1.3.0 upgrade so background audio, TV channels, radio,
     * and sports default to OFF cleanly while remaining user-toggleable afterwards.
     */
    suspend fun ensureDefaultsMigrated() {
        context.veyraDataStore.edit { p ->
            if ((p[Keys.SCHEMA_VERSION] ?: 0) < 13000) {
                p[Keys.BG_AUDIO] = false
                p[Keys.SHOW_CHANNELS_TAB] = false
                p[Keys.SHOW_RADIO_TAB] = false
                p[Keys.SHOW_SPORTS_TAB] = false
                p[Keys.SCHEMA_VERSION] = 13000
            }
        }
    }

    suspend fun setDefaultDecoder(mode: DecoderMode) { context.veyraDataStore.edit { it[Keys.DEFAULT_DECODER] = mode.name } }
    suspend fun setVideoOutputMode(mode: VideoOutputMode) { context.veyraDataStore.edit { it[Keys.VIDEO_OUTPUT] = mode.name } }
    suspend fun setAutoDecoderFallback(enabled: Boolean) { context.veyraDataStore.edit { it[Keys.AUTO_FALLBACK] = enabled } }
    suspend fun setSeekStepSeconds(seconds: Int) { context.veyraDataStore.edit { it[Keys.SEEK_STEP] = seconds.coerceIn(5, 60) } }
    suspend fun setDoubleTapSeekEnabled(enabled: Boolean) { context.veyraDataStore.edit { it[Keys.DOUBLE_TAP_SEEK] = enabled } }
    suspend fun setDefaultPlaybackSpeed(speed: Float) { context.veyraDataStore.edit { it[Keys.DEFAULT_SPEED] = speed.coerceIn(0.25f, 4.0f) } }
    suspend fun setAllowVolumeBoost(enabled: Boolean) { context.veyraDataStore.edit { it[Keys.ALLOW_BOOST] = enabled } }
    suspend fun setBackgroundAudioEnabled(enabled: Boolean) { context.veyraDataStore.edit { it[Keys.BG_AUDIO] = enabled } }
    suspend fun setAutoResumeEnabled(enabled: Boolean) { context.veyraDataStore.edit { it[Keys.AUTO_RESUME] = enabled } }
    suspend fun setDefaultSubtitleScale(scale: Float) { context.veyraDataStore.edit { it[Keys.SUB_SCALE] = scale.coerceIn(0.4f, 3.0f) } }
    suspend fun setDefaultSubtitlePosY(posY: Int) { context.veyraDataStore.edit { it[Keys.SUB_POS_Y] = posY.coerceIn(10, 100) } }
    suspend fun setRememberBrightness(enabled: Boolean) { context.veyraDataStore.edit { it[Keys.REMEMBER_BRIGHTNESS] = enabled } }
    suspend fun setLastBrightness(brightness: Float) { context.veyraDataStore.edit { it[Keys.LAST_BRIGHTNESS] = brightness } }
    suspend fun setSortOrder(order: SortOrder) { context.veyraDataStore.edit { it[Keys.SORT_ORDER] = order.name } }
    suspend fun setAudioSortOrder(order: AudioSortOrder) { context.veyraDataStore.edit { it[Keys.AUDIO_SORT_ORDER] = order.name } }
    suspend fun setGridView(grid: Boolean) { context.veyraDataStore.edit { it[Keys.GRID_VIEW] = grid } }
    suspend fun setFolderGridView(grid: Boolean) { context.veyraDataStore.edit { it[Keys.FOLDER_GRID_VIEW] = grid } }
    suspend fun setThemeMode(mode: AppThemeMode) { context.veyraDataStore.edit { it[Keys.THEME_MODE] = mode.name } }
    suspend fun setPureBlackOled(enabled: Boolean) { context.veyraDataStore.edit { it[Keys.PURE_BLACK] = enabled } }
    suspend fun setShowAudioTab(enabled: Boolean) { context.veyraDataStore.edit { it[Keys.SHOW_AUDIO_TAB] = enabled } }
    suspend fun setShowChannelsTab(enabled: Boolean) { context.veyraDataStore.edit { it[Keys.SHOW_CHANNELS_TAB] = enabled } }
    suspend fun setShowRadioTab(enabled: Boolean) { context.veyraDataStore.edit { it[Keys.SHOW_RADIO_TAB] = enabled } }
    suspend fun setShowSportsTab(enabled: Boolean) { context.veyraDataStore.edit { it[Keys.SHOW_SPORTS_TAB] = enabled } }
    suspend fun setScanHiddenFolders(enabled: Boolean) { context.veyraDataStore.edit { it[Keys.SCAN_HIDDEN] = enabled } }
    suspend fun setPlayerOrientationMode(mode: ScreenOrientationMode) { context.veyraDataStore.edit { it[Keys.ORIENTATION_MODE] = mode.name } }
    suspend fun setPreferredAudioLanguage(code: String) { context.veyraDataStore.edit { it[Keys.PREFERRED_AUDIO_LANG] = code } }
    suspend fun setLastLibraryScanMs(timeMs: Long) { context.veyraDataStore.edit { it[Keys.LAST_SCAN] = timeMs.toString() } }
}
