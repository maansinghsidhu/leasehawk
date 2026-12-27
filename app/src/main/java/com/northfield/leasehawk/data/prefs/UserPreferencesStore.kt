package com.northfield.leasehawk.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

private val Context.leaseHawkPrefs: DataStore<Preferences> by preferencesDataStore(name = "leasehawk_prefs")

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

data class UserPrefsSnapshot(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val useDynamicColor: Boolean = false,
    val defaultStateCode: String = "CA",
    val proPreviewEnabled: Boolean = false,
    val activeLeaseId: String? = null,
    val lastSyncEpochMs: Long? = null,
)

interface PreferencesRepository {
    fun observePreferences(): Flow<UserPrefsSnapshot>
    suspend fun readSnapshot(): UserPrefsSnapshot
    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setDynamicColor(enabled: Boolean)
    suspend fun setDefaultStateCode(code: String)
    suspend fun setProPreviewEnabled(enabled: Boolean)
    suspend fun setActiveLeaseId(leaseId: String?)
    suspend fun setLastSyncEpoch(epochMs: Long)
}

class DataStorePreferencesRepository(private val context: Context) : PreferencesRepository {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val DEFAULT_STATE = stringPreferencesKey("default_state")
        val PRO_PREVIEW = booleanPreferencesKey("pro_preview")
        val ACTIVE_LEASE_ID = stringPreferencesKey("active_lease_id")
        val LAST_SYNC_EPOCH = stringPreferencesKey("last_sync_epoch")
    }

    override fun observePreferences(): Flow<UserPrefsSnapshot> {
        return context.leaseHawkPrefs.data
            .map { it.toSnapshot() }
            .flowOn(Dispatchers.IO)
    }

    override suspend fun readSnapshot(): UserPrefsSnapshot = withContext(Dispatchers.IO) {
        context.leaseHawkPrefs.data.first().toSnapshot()
    }

    override suspend fun setThemeMode(mode: ThemeMode) {
        withContext(Dispatchers.IO) {
            context.leaseHawkPrefs.edit { it[Keys.THEME_MODE] = mode.name }
        }
    }

    override suspend fun setDynamicColor(enabled: Boolean) {
        withContext(Dispatchers.IO) {
            context.leaseHawkPrefs.edit { it[Keys.DYNAMIC_COLOR] = enabled }
        }
    }

    override suspend fun setDefaultStateCode(code: String) {
        withContext(Dispatchers.IO) {
            context.leaseHawkPrefs.edit { it[Keys.DEFAULT_STATE] = code.uppercase() }
        }
    }

    override suspend fun setProPreviewEnabled(enabled: Boolean) {
        withContext(Dispatchers.IO) {
            context.leaseHawkPrefs.edit { it[Keys.PRO_PREVIEW] = enabled }
        }
    }

    override suspend fun setActiveLeaseId(leaseId: String?) {
        withContext(Dispatchers.IO) {
            context.leaseHawkPrefs.edit { prefs ->
                if (leaseId == null) prefs.remove(Keys.ACTIVE_LEASE_ID) else prefs[Keys.ACTIVE_LEASE_ID] = leaseId
            }
        }
    }

    override suspend fun setLastSyncEpoch(epochMs: Long) {
        withContext(Dispatchers.IO) {
            context.leaseHawkPrefs.edit { it[Keys.LAST_SYNC_EPOCH] = epochMs.toString() }
        }
    }

    private fun Preferences.toSnapshot(): UserPrefsSnapshot {
        val modeName = this[Keys.THEME_MODE]
        val mode = runCatching {
            if (modeName != null) ThemeMode.valueOf(modeName) else ThemeMode.SYSTEM
        }.getOrDefault(ThemeMode.SYSTEM)
        return UserPrefsSnapshot(
            themeMode = mode,
            useDynamicColor = this[Keys.DYNAMIC_COLOR] ?: false,
            defaultStateCode = this[Keys.DEFAULT_STATE] ?: "CA",
            proPreviewEnabled = this[Keys.PRO_PREVIEW] ?: false,
            activeLeaseId = this[Keys.ACTIVE_LEASE_ID],
            lastSyncEpochMs = this[Keys.LAST_SYNC_EPOCH]?.toLongOrNull(),
        )
    }
}
