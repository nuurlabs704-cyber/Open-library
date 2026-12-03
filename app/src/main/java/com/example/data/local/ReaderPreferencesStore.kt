package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.readerDataStore by preferencesDataStore(name = "reader_preferences")

enum class ReaderThemeMode {
    IVORY,
    PARCHMENT,
    SEPIA,
    MIDNIGHT
}

data class ReaderPreferences(
    val themeMode: ReaderThemeMode = ReaderThemeMode.MIDNIGHT,
    val fontSizeSp: Float = 18f,
    val lineSpacingMultiplier: Float = 1.6f,
    val useSerifFont: Boolean = true
)

class ReaderPreferencesStore(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val FONT_SIZE_SP = floatPreferencesKey("font_size_sp")
        val LINE_SPACING = floatPreferencesKey("line_spacing")
        val USE_SERIF = booleanPreferencesKey("use_serif")
    }

    val preferences: Flow<ReaderPreferences> = context.readerDataStore.data.map { prefs ->
        val themeName = prefs[Keys.THEME_MODE] ?: ReaderThemeMode.MIDNIGHT.name
        val themeMode = runCatching { ReaderThemeMode.valueOf(themeName) }
            .getOrDefault(ReaderThemeMode.MIDNIGHT)
        ReaderPreferences(
            themeMode = themeMode,
            fontSizeSp = (prefs[Keys.FONT_SIZE_SP] ?: 18f).coerceIn(14f, 26f),
            lineSpacingMultiplier = (prefs[Keys.LINE_SPACING] ?: 1.6f).coerceIn(1.3f, 2.1f),
            useSerifFont = prefs[Keys.USE_SERIF] ?: true
        )
    }

    suspend fun setThemeMode(mode: ReaderThemeMode) {
        context.readerDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setFontSize(sizeSp: Float) {
        context.readerDataStore.edit { it[Keys.FONT_SIZE_SP] = sizeSp.coerceIn(14f, 26f) }
    }

    suspend fun setLineSpacing(multiplier: Float) {
        context.readerDataStore.edit { it[Keys.LINE_SPACING] = multiplier.coerceIn(1.3f, 2.1f) }
    }

    suspend fun setUseSerifFont(useSerif: Boolean) {
        context.readerDataStore.edit { it[Keys.USE_SERIF] = useSerif }
    }
}
