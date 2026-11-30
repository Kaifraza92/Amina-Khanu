package `in`.alzuhraacademy.portal.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.alZuhraDataStore: DataStore<Preferences> by preferencesDataStore(name = "alzuhra_prefs")

data class UserPreferencesSnapshot(
    val darkTheme: Boolean = true,
    val urduFont: String = PreferencesStore.URDU_FONT_AMIRI,
    val notificationsEnabled: Boolean = true,
    val mutedBatches: Set<String> = emptySet(),
    val fcmToken: String? = null,
    val fcmTokenSynced: Boolean = false
)

class PreferencesStore(private val context: Context) {

    private val dataStore = context.alZuhraDataStore

    val preferencesFlow: Flow<UserPreferencesSnapshot> = dataStore.data.map { prefs ->
        UserPreferencesSnapshot(
            darkTheme = prefs[KEY_DARK_THEME] ?: true,
            urduFont = prefs[KEY_URDU_FONT] ?: URDU_FONT_AMIRI,
            notificationsEnabled = prefs[KEY_NOTIFICATIONS_ENABLED] ?: true,
            mutedBatches = prefs[KEY_MUTED_BATCHES] ?: emptySet(),
            fcmToken = prefs[KEY_FCM_TOKEN],
            fcmTokenSynced = prefs[KEY_FCM_TOKEN_SYNCED] ?: false
        )
    }

    suspend fun getSnapshot(): UserPreferencesSnapshot = preferencesFlow.first()

    suspend fun setDarkTheme(enabled: Boolean) {
        dataStore.edit { it[KEY_DARK_THEME] = enabled }
    }

    suspend fun setUrduFont(fontKey: String) {
        val normalized = if (fontKey.equals(URDU_FONT_MIRZA, ignoreCase = true)) {
            URDU_FONT_MIRZA
        } else {
            URDU_FONT_AMIRI
        }
        dataStore.edit { it[KEY_URDU_FONT] = normalized }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        dataStore.edit { it[KEY_NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun setMutedBatches(batchIds: Set<String>) {
        dataStore.edit { it[KEY_MUTED_BATCHES] = batchIds }
    }

    suspend fun toggleBatchMute(batchId: Int): Set<String> {
        val key = batchId.toString()
        var updated = emptySet<String>()
        dataStore.edit { prefs ->
            val current = prefs[KEY_MUTED_BATCHES] ?: emptySet()
            updated = if (key in current) current - key else current + key
            prefs[KEY_MUTED_BATCHES] = updated
        }
        return updated
    }

    suspend fun saveFcmToken(token: String, synced: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_FCM_TOKEN] = token
            prefs[KEY_FCM_TOKEN_SYNCED] = synced
        }
    }

    suspend fun clearSessionScopedPreferences() {
        dataStore.edit { prefs ->
            prefs.remove(KEY_MUTED_BATCHES)
            prefs.remove(KEY_FCM_TOKEN)
            prefs.remove(KEY_FCM_TOKEN_SYNCED)
            prefs[KEY_NOTIFICATIONS_ENABLED] = true
        }
    }

    companion object {
        const val URDU_FONT_AMIRI = "amiri"
        const val URDU_FONT_MIRZA = "mirza"

        private val KEY_DARK_THEME = booleanPreferencesKey("alzuhra_dark_theme")
        private val KEY_URDU_FONT = stringPreferencesKey("alzuhra_urdu_font")
        private val KEY_NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        private val KEY_MUTED_BATCHES = stringSetPreferencesKey("muted_batches")
        private val KEY_FCM_TOKEN = stringPreferencesKey("fcm_token")
        private val KEY_FCM_TOKEN_SYNCED = booleanPreferencesKey("fcm_token_synced")
    }
}
