package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.earnIraqDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "earn_iraq_session_prefs"
)

/**
 * Client-side key-value session and theme preference store backed by Jetpack DataStore.
 * Never persists passwords, admin passcodes, or private service keys.
 */
class SessionManager(private val context: Context) {

    private object Keys {
        val ACTIVE_USER_ID = stringPreferencesKey("active_user_id")
        val THEME_MODE = stringPreferencesKey("theme_mode")
    }

    val activeUserIdFlow: Flow<String?> = context.earnIraqDataStore.data.map { prefs ->
        prefs[Keys.ACTIVE_USER_ID]?.takeIf { it.isNotBlank() }
    }

    val themeModeFlow: Flow<ThemeMode> = context.earnIraqDataStore.data.map { prefs ->
        ThemeMode.fromRaw(prefs[Keys.THEME_MODE])
    }

    suspend fun setActiveUserId(userId: String?) {
        context.earnIraqDataStore.edit { prefs ->
            if (userId.isNullOrBlank()) {
                prefs.remove(Keys.ACTIVE_USER_ID)
            } else {
                prefs[Keys.ACTIVE_USER_ID] = userId
            }
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.earnIraqDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.raw
        }
    }
}
