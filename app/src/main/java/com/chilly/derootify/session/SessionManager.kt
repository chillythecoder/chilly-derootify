package com.chilly.derootify.session

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.chilly.derootify.model.CleanupSession
import com.google.gson.Gson
import kotlinx.coroutines.flow.first

private val Context.sessionDataStore by preferencesDataStore(name = "chilly_derootify_session")

/**
 * Persists the in-progress cleanup session locally (on-device only — no backend, no
 * cloud account, matching the "operates locally on the headset" requirement) so it can
 * survive the normal reboot that root removal may require, and so BootCompletedReceiver
 * can offer to resume verification afterward.
 */
class SessionManager(private val context: Context) {

    private val gson = Gson()
    private val key = stringPreferencesKey("active_cleanup_session")

    suspend fun save(session: CleanupSession) {
        context.sessionDataStore.edit { prefs ->
            prefs[key] = gson.toJson(session)
        }
    }

    suspend fun load(): CleanupSession? {
        val json = context.sessionDataStore.data.first()[key] ?: return null
        return try {
            gson.fromJson(json, CleanupSession::class.java)
        } catch (e: Exception) {
            // Corrupt/old-format session data: do not crash, do not pretend one exists.
            null
        }
    }

    suspend fun clear() {
        context.sessionDataStore.edit { prefs -> prefs.remove(key) }
    }
}
