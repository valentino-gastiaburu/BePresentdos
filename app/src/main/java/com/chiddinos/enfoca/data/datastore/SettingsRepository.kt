package com.chiddinos.enfoca.data.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Última selección usada en "Bloquear ahora". */
data class BlockSelection(
    val allApps: Boolean = true,
    val packages: Set<String> = emptySet(),
    val minutes: Int = 30,
)

@Singleton
class SettingsRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private object Keys {
        val onboardingDone = booleanPreferencesKey("onboarding_done")
        val blockAll = booleanPreferencesKey("block_all_apps")
        val blockPackages = stringSetPreferencesKey("block_packages")
        val blockMinutes = intPreferencesKey("block_minutes")
        val theme = stringPreferencesKey("theme_mode")
        val trackingSince = stringPreferencesKey("tracking_since")
    }

    val onboardingDone: Flow<Boolean> =
        context.settingsStore.data.map { it[Keys.onboardingDone] ?: false }

    suspend fun setOnboardingDone(done: Boolean) {
        context.settingsStore.edit { it[Keys.onboardingDone] = done }
    }

    val blockSelection: Flow<BlockSelection> = context.settingsStore.data.map {
        BlockSelection(
            allApps = it[Keys.blockAll] ?: true,
            packages = it[Keys.blockPackages] ?: emptySet(),
            minutes = it[Keys.blockMinutes] ?: 30,
        )
    }

    suspend fun setBlockSelection(selection: BlockSelection) {
        context.settingsStore.edit {
            it[Keys.blockAll] = selection.allApps
            it[Keys.blockPackages] = selection.packages
            it[Keys.blockMinutes] = selection.minutes
        }
    }

    val themeMode: Flow<ThemeMode> = context.settingsStore.data.map {
        runCatching { ThemeMode.valueOf(it[Keys.theme] ?: "") }.getOrDefault(ThemeMode.SYSTEM)
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.settingsStore.edit { it[Keys.theme] = mode.name }
    }

    /** Primer día (yyyy-MM-dd) desde el que se cuenta la racha. Se fija una sola vez. */
    val trackingSince: Flow<String?> = context.settingsStore.data.map { it[Keys.trackingSince] }

    suspend fun ensureTrackingSince(today: String) {
        context.settingsStore.edit { if (it[Keys.trackingSince] == null) it[Keys.trackingSince] = today }
    }
}
