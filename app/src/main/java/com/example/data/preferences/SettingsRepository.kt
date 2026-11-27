package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.ai.AiModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "minh_tri_settings"
)

enum class ThemeMode(val labelVi: String) {
    SYSTEM("Theo hệ thống"),
    LIGHT("Sáng"),
    DARK("Tối");

    companion object {
        fun fromName(name: String?): ThemeMode =
            entries.firstOrNull { it.name == name } ?: SYSTEM
    }
}

data class ChatSettings(
    val systemInstruction: String = DEFAULT_SYSTEM_INSTRUCTION,
    val selectedModel: AiModel = AiModel.GEMINI_3_8_FLASH,
    val highThinkingEnabled: Boolean = false,
    val temperature: Float = 0.7f,
    val historyLimit: Int = 20,
    val themeMode: ThemeMode = ThemeMode.SYSTEM
) {
    companion object {
        const val DEFAULT_SYSTEM_INSTRUCTION =
            "Bạn là trợ lý AI thân thiện, trả lời bằng tiếng Việt, rõ ràng và ngắn gọn."
    }
}

class SettingsRepository(private val context: Context) {

    private object Keys {
        val SYSTEM_INSTRUCTION = stringPreferencesKey("system_instruction")
        val SELECTED_MODEL = stringPreferencesKey("selected_model")
        val HIGH_THINKING_ENABLED = booleanPreferencesKey("high_thinking_enabled")
        val TEMPERATURE = floatPreferencesKey("temperature")
        val HISTORY_LIMIT = intPreferencesKey("history_limit")
        val THEME_MODE = stringPreferencesKey("theme_mode")
    }

    val settingsFlow: Flow<ChatSettings> = context.settingsDataStore.data.map { prefs ->
        ChatSettings(
            systemInstruction = prefs[Keys.SYSTEM_INSTRUCTION]
                ?: ChatSettings.DEFAULT_SYSTEM_INSTRUCTION,
            selectedModel = AiModel.fromId(prefs[Keys.SELECTED_MODEL]),
            highThinkingEnabled = prefs[Keys.HIGH_THINKING_ENABLED] ?: false,
            temperature = (prefs[Keys.TEMPERATURE] ?: 0.7f).coerceIn(0f, 2f),
            historyLimit = (prefs[Keys.HISTORY_LIMIT] ?: 20).coerceIn(2, 50),
            themeMode = ThemeMode.fromName(prefs[Keys.THEME_MODE])
        )
    }

    suspend fun updateSystemInstruction(value: String) {
        context.settingsDataStore.edit { it[Keys.SYSTEM_INSTRUCTION] = value }
    }

    suspend fun updateSelectedModel(model: AiModel) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.SELECTED_MODEL] = model.modelId
            if (model == AiModel.GEMINI_4_CARBON) {
                prefs[Keys.HIGH_THINKING_ENABLED] = true
            }
        }
    }

    suspend fun updateHighThinkingEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.HIGH_THINKING_ENABLED] = enabled
        }
    }

    suspend fun updateTemperature(value: Float) {
        context.settingsDataStore.edit { it[Keys.TEMPERATURE] = value.coerceIn(0f, 2f) }
    }

    suspend fun updateHistoryLimit(limit: Int) {
        context.settingsDataStore.edit { it[Keys.HISTORY_LIMIT] = limit.coerceIn(2, 50) }
    }

    suspend fun updateThemeMode(mode: ThemeMode) {
        context.settingsDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }
}
