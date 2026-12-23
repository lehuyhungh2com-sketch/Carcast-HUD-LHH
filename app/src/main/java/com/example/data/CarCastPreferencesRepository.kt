package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppSettings
import com.example.model.CockpitTheme
import com.example.model.DEFAULT_MEDIA_CHANNELS
import com.example.model.MirrorQuality
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "carcast_hud_prefs")

class CarCastPreferencesRepository(private val context: Context) {

    private object Keys {
        val MIRROR_QUALITY = stringPreferencesKey("mirror_quality")
        val AUTO_LANDSCAPE_VIDEO = booleanPreferencesKey("auto_landscape_video")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val SELECTED_MEDIA_URL = stringPreferencesKey("selected_media_url")
        val LICENSE_PLATE = stringPreferencesKey("license_plate")
        val COCKPIT_THEME = stringPreferencesKey("cockpit_theme")
        val DUO_SCREEN_ENABLED = booleanPreferencesKey("duo_screen_enabled")
        val SHOW_VIETMAP_HUD_OVERLAY = booleanPreferencesKey("show_vietmap_hud_overlay")
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            mirrorQuality = prefs[Keys.MIRROR_QUALITY]?.let {
                runCatching { MirrorQuality.valueOf(it) }.getOrNull()
            } ?: MirrorQuality.SMOOTH_720P,
            autoLandscapeVideo = prefs[Keys.AUTO_LANDSCAPE_VIDEO] ?: true,
            keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: true,
            darkTheme = prefs[Keys.DARK_THEME] ?: true,
            selectedMediaUrl = prefs[Keys.SELECTED_MEDIA_URL] ?: DEFAULT_MEDIA_CHANNELS.first().url,
            licensePlate = prefs[Keys.LICENSE_PLATE]?.takeIf { it.isNotBlank() } ?: "30K-888.88",
            cockpitTheme = prefs[Keys.COCKPIT_THEME]?.let {
                runCatching { CockpitTheme.valueOf(it) }.getOrNull()
            } ?: CockpitTheme.EMERALD_NIGHT,
            duoScreenEnabled = prefs[Keys.DUO_SCREEN_ENABLED] ?: true,
            showVietMapHudOverlay = prefs[Keys.SHOW_VIETMAP_HUD_OVERLAY] ?: true
        )
    }

    suspend fun updateMirrorQuality(quality: MirrorQuality) {
        context.dataStore.edit { it[Keys.MIRROR_QUALITY] = quality.name }
    }

    suspend fun updateAutoLandscapeVideo(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_LANDSCAPE_VIDEO] = enabled }
    }

    suspend fun updateKeepScreenOn(enabled: Boolean) {
        context.dataStore.edit { it[Keys.KEEP_SCREEN_ON] = enabled }
    }

    suspend fun updateDarkTheme(dark: Boolean) {
        context.dataStore.edit { it[Keys.DARK_THEME] = dark }
    }

    suspend fun updateSelectedMediaUrl(url: String) {
        context.dataStore.edit { it[Keys.SELECTED_MEDIA_URL] = url }
    }

    suspend fun updateLicensePlate(plate: String) {
        val cleaned = plate.trim().uppercase().take(16)
        context.dataStore.edit { it[Keys.LICENSE_PLATE] = cleaned.ifBlank { "30K-888.88" } }
    }

    suspend fun updateCockpitTheme(theme: CockpitTheme) {
        context.dataStore.edit { it[Keys.COCKPIT_THEME] = theme.name }
    }

    suspend fun updateDuoScreenEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DUO_SCREEN_ENABLED] = enabled }
    }

    suspend fun updateShowVietMapHudOverlay(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_VIETMAP_HUD_OVERLAY] = enabled }
    }
}
