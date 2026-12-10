package com.example.core.database

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.apexDataStore: DataStore<Preferences> by preferencesDataStore(name = "apex_preferences")

data class AppPreferences(
    val onboardingCompleted: Boolean = false,
    val activeThemeId: String = "cyberpunk_blue",
    val defaultViewMode: String = "DETAILED_LIST",
    val showHiddenFiles: Boolean = false,
    val recycleBinEnabled: Boolean = true,
    val recycleBinRetentionDays: Int = 30,
    val foldersFirst: Boolean = true,
    val historyEnabled: Boolean = true,
    val privateBrowsingMode: Boolean = false,
    val vaultPinHash: String = "",
    val vaultPinSalt: String = "",
    val wallpaperStyle: String = "CIRCUIT_GRID", // NONE, CIRCUIT_GRID, RADIAL_GLOW, MATRIX_RAIN, TERMINAL_SCAN
    val wallpaperOpacity: Float = 0.22f,
    val compactDensity: Boolean = false,
    val performanceMode: String = "BALANCED", // MAX, BALANCED, BATTERY_SAVER, LOW_MEMORY
    val editorTheme: String = "VS_CODE_DARK",
    val confirmBeforeOverwrite: Boolean = true
)

class AppPreferencesStore(private val context: Context) {

    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val ACTIVE_THEME_ID = stringPreferencesKey("active_theme_id")
        val DEFAULT_VIEW_MODE = stringPreferencesKey("default_view_mode")
        val SHOW_HIDDEN_FILES = booleanPreferencesKey("show_hidden_files")
        val RECYCLE_BIN_ENABLED = booleanPreferencesKey("recycle_bin_enabled")
        val RECYCLE_BIN_RETENTION = intPreferencesKey("recycle_bin_retention")
        val FOLDERS_FIRST = booleanPreferencesKey("folders_first")
        val HISTORY_ENABLED = booleanPreferencesKey("history_enabled")
        val PRIVATE_BROWSING = booleanPreferencesKey("private_browsing")
        val VAULT_PIN_HASH = stringPreferencesKey("vault_pin_hash")
        val VAULT_PIN_SALT = stringPreferencesKey("vault_pin_salt")
        val WALLPAPER_STYLE = stringPreferencesKey("wallpaper_style")
        val WALLPAPER_OPACITY = floatPreferencesKey("wallpaper_opacity")
        val COMPACT_DENSITY = booleanPreferencesKey("compact_density")
        val PERFORMANCE_MODE = stringPreferencesKey("performance_mode")
        val EDITOR_THEME = stringPreferencesKey("editor_theme")
        val CONFIRM_OVERWRITE = booleanPreferencesKey("confirm_overwrite")
    }

    val preferencesFlow: Flow<AppPreferences> = context.apexDataStore.data.map { p ->
        AppPreferences(
            onboardingCompleted = p[Keys.ONBOARDING_COMPLETED] ?: false,
            activeThemeId = p[Keys.ACTIVE_THEME_ID] ?: "cyberpunk_blue",
            defaultViewMode = p[Keys.DEFAULT_VIEW_MODE] ?: "DETAILED_LIST",
            showHiddenFiles = p[Keys.SHOW_HIDDEN_FILES] ?: false,
            recycleBinEnabled = p[Keys.RECYCLE_BIN_ENABLED] ?: true,
            recycleBinRetentionDays = p[Keys.RECYCLE_BIN_RETENTION] ?: 30,
            foldersFirst = p[Keys.FOLDERS_FIRST] ?: true,
            historyEnabled = p[Keys.HISTORY_ENABLED] ?: true,
            privateBrowsingMode = p[Keys.PRIVATE_BROWSING] ?: false,
            vaultPinHash = p[Keys.VAULT_PIN_HASH] ?: "",
            vaultPinSalt = p[Keys.VAULT_PIN_SALT] ?: "",
            wallpaperStyle = p[Keys.WALLPAPER_STYLE] ?: "CIRCUIT_GRID",
            wallpaperOpacity = p[Keys.WALLPAPER_OPACITY] ?: 0.22f,
            compactDensity = p[Keys.COMPACT_DENSITY] ?: false,
            performanceMode = p[Keys.PERFORMANCE_MODE] ?: "BALANCED",
            editorTheme = p[Keys.EDITOR_THEME] ?: "VS_CODE_DARK",
            confirmBeforeOverwrite = p[Keys.CONFIRM_OVERWRITE] ?: true
        )
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.apexDataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setThemeId(themeId: String) {
        context.apexDataStore.edit { it[Keys.ACTIVE_THEME_ID] = themeId }
    }

    suspend fun setDefaultViewMode(mode: String) {
        context.apexDataStore.edit { it[Keys.DEFAULT_VIEW_MODE] = mode }
    }

    suspend fun setShowHiddenFiles(show: Boolean) {
        context.apexDataStore.edit { it[Keys.SHOW_HIDDEN_FILES] = show }
    }

    suspend fun setRecycleBinEnabled(enabled: Boolean) {
        context.apexDataStore.edit { it[Keys.RECYCLE_BIN_ENABLED] = enabled }
    }

    suspend fun setRecycleBinRetentionDays(days: Int) {
        context.apexDataStore.edit { it[Keys.RECYCLE_BIN_RETENTION] = days }
    }

    suspend fun setFoldersFirst(foldersFirst: Boolean) {
        context.apexDataStore.edit { it[Keys.FOLDERS_FIRST] = foldersFirst }
    }

    suspend fun setHistoryEnabled(enabled: Boolean) {
        context.apexDataStore.edit { it[Keys.HISTORY_ENABLED] = enabled }
    }

    suspend fun setPrivateBrowsingMode(enabled: Boolean) {
        context.apexDataStore.edit { it[Keys.PRIVATE_BROWSING] = enabled }
    }

    suspend fun setVaultCredentials(hash: String, salt: String) {
        context.apexDataStore.edit {
            it[Keys.VAULT_PIN_HASH] = hash
            it[Keys.VAULT_PIN_SALT] = salt
        }
    }

    suspend fun setWallpaper(style: String, opacity: Float) {
        context.apexDataStore.edit {
            it[Keys.WALLPAPER_STYLE] = style
            it[Keys.WALLPAPER_OPACITY] = opacity.coerceIn(0f, 0.7f)
        }
    }

    suspend fun setCompactDensity(compact: Boolean) {
        context.apexDataStore.edit { it[Keys.COMPACT_DENSITY] = compact }
    }

    suspend fun setPerformanceMode(mode: String) {
        context.apexDataStore.edit { it[Keys.PERFORMANCE_MODE] = mode }
    }

    suspend fun setEditorTheme(theme: String) {
        context.apexDataStore.edit { it[Keys.EDITOR_THEME] = theme }
    }
}
