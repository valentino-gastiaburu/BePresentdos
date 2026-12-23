package com.chiddinos.enfoca.data.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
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

/** Permisos que se explican con un aviso propio antes de abrir la configuración del sistema. */
enum class ConsentKind(val currentVersion: Int) {
    /** Súbelo si cambia lo que hace el servicio de accesibilidad: se vuelve a pedir. */
    ACCESSIBILITY(1),
    USAGE(1),
    OVERLAY(1),
}

/** Consentimientos vigentes (versión aceptada >= versión actual del texto). */
data class Consents(
    val accessibility: Boolean = false,
    val usage: Boolean = false,
    val overlay: Boolean = false,
) {
    fun has(kind: ConsentKind) = when (kind) {
        ConsentKind.ACCESSIBILITY -> accessibility
        ConsentKind.USAGE -> usage
        ConsentKind.OVERLAY -> overlay
    }
}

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
        fun consentVersion(k: ConsentKind) = intPreferencesKey("consent_${k.name.lowercase()}_version")
        fun consentAt(k: ConsentKind) = longPreferencesKey("consent_${k.name.lowercase()}_at")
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

    val consents: Flow<Consents> = context.settingsStore.data.map { p ->
        fun ok(k: ConsentKind) = (p[Keys.consentVersion(k)] ?: 0) >= k.currentVersion
        Consents(ok(ConsentKind.ACCESSIBILITY), ok(ConsentKind.USAGE), ok(ConsentKind.OVERLAY))
    }

    /** Guarda que el usuario aceptó el aviso, con la fecha (epoch ms) y la versión del texto. */
    suspend fun recordConsent(kind: ConsentKind, nowMs: Long) {
        context.settingsStore.edit {
            it[Keys.consentVersion(kind)] = kind.currentVersion
            it[Keys.consentAt(kind)] = nowMs
        }
    }
}
