package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.studioDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "khalf_mashhad_prefs"
)

data class StudioSettings(
    val defaultAspectMode: AspectMode = AspectMode.PORTRAIT_9_16,
    val exportQuality: ExportQuality = ExportQuality.FAST_M8,
    val showWatermark: Boolean = true,
    val showCaptions: Boolean = true,
    val speechRate: Float = 0.96f,
    val speechPitch: Float = 0.95f
)

class UserPreferences(private val context: Context) {
    private object Keys {
        val ASPECT_MODE = stringPreferencesKey("aspect_mode")
        val EXPORT_QUALITY = stringPreferencesKey("export_quality")
        val SHOW_WATERMARK = booleanPreferencesKey("show_watermark")
        val SHOW_CAPTIONS = booleanPreferencesKey("show_captions")
        val SPEECH_RATE = floatPreferencesKey("speech_rate")
        val SPEECH_PITCH = floatPreferencesKey("speech_pitch")
    }

    val settingsFlow: Flow<StudioSettings> = context.studioDataStore.data.map { prefs ->
        StudioSettings(
            defaultAspectMode = prefs[Keys.ASPECT_MODE]
                ?.let { name -> AspectMode.entries.firstOrNull { it.name == name } }
                ?: AspectMode.PORTRAIT_9_16,
            exportQuality = prefs[Keys.EXPORT_QUALITY]
                ?.let { name -> ExportQuality.entries.firstOrNull { it.name == name } }
                ?: ExportQuality.FAST_M8,
            showWatermark = prefs[Keys.SHOW_WATERMARK] ?: true,
            showCaptions = prefs[Keys.SHOW_CAPTIONS] ?: true,
            speechRate = prefs[Keys.SPEECH_RATE] ?: 0.96f,
            speechPitch = prefs[Keys.SPEECH_PITCH] ?: 0.95f
        )
    }

    suspend fun updateExportQuality(quality: ExportQuality) {
        context.studioDataStore.edit { it[Keys.EXPORT_QUALITY] = quality.name }
    }

    suspend fun updateAspectMode(mode: AspectMode) {
        context.studioDataStore.edit { it[Keys.ASPECT_MODE] = mode.name }
    }

    suspend fun updateWatermark(show: Boolean) {
        context.studioDataStore.edit { it[Keys.SHOW_WATERMARK] = show }
    }

    suspend fun updateCaptions(show: Boolean) {
        context.studioDataStore.edit { it[Keys.SHOW_CAPTIONS] = show }
    }

    suspend fun updateVoice(rate: Float, pitch: Float) {
        context.studioDataStore.edit {
            it[Keys.SPEECH_RATE] = rate.coerceIn(0.6f, 1.5f)
            it[Keys.SPEECH_PITCH] = pitch.coerceIn(0.7f, 1.4f)
        }
    }
}
