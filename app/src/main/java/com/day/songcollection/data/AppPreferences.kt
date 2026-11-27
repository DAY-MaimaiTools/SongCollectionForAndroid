package com.day.songcollection.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import com.day.songcollection.data.model.Credentials
import com.day.songcollection.data.model.LxnsOAuth
import com.day.songcollection.data.model.LxnsPendingAuthorization
import kotlinx.coroutines.flow.first
import org.json.JSONObject
import java.io.File

class AppPreferences(
    private val dataStore: DataStore<Preferences>
) {
    @Volatile var userName: String = ""
        private set
    @Volatile var showFitLevel: Boolean = false
        private set
    @Volatile var selectedDatasource: String = "empty"
        private set
    @Volatile var lastSongUpdate: Long = -1
        private set
    @Volatile var credentials: Credentials = Credentials()
        private set
    @Volatile var lxnsOAuth: LxnsOAuth = LxnsOAuth()
        private set
    @Volatile var pendingLxnsAuthorization: LxnsPendingAuthorization? = null
        private set
    @Volatile var themeMode: String = "system"
        private set

    suspend fun load() {
        apply(dataStore.data.first())
        val pending = pendingLxnsAuthorization
        if (pending != null && System.currentTimeMillis() - pending.createdAt !in 0 until 30 * 60 * 1000L) {
            setPendingLxnsAuthorization(null)
        }
    }

    suspend fun setUserName(value: String) {
        userName = value
        dataStore.edit { it[USER_NAME] = value }
    }

    suspend fun setShowFitLevel(value: Boolean) {
        showFitLevel = value
        dataStore.edit { it[SHOW_FIT_LEVEL] = value }
    }

    suspend fun setSelectedDatasource(value: String) {
        selectedDatasource = value
        dataStore.edit { it[SELECTED_DATASOURCE] = value }
    }

    suspend fun setLastSongUpdate(value: Long) {
        lastSongUpdate = value
        dataStore.edit { it[LAST_SONG_UPDATE] = value }
    }

    suspend fun setCredentials(value: Credentials) {
        dataStore.edit {
            it[CREDENTIALS] = JSONObject()
                .put("divingfish", value.divingfish)
                .put("lxns", value.lxns)
                .put("usagi", value.usagi)
                .toString()
        }
        credentials = value
    }

    suspend fun setLxnsOAuth(value: LxnsOAuth) {
        dataStore.edit {
            it[LXNS_OAUTH] = JSONObject()
                .put("access_token", value.accessToken)
                .put("access_token_expired", value.accessTokenExpired)
                .put("refresh_token", value.refreshToken)
                .put("refresh_token_expired", value.refreshTokenExpired)
                .put("version", value.version)
                .toString()
        }
        lxnsOAuth = value
    }

    suspend fun setPendingLxnsAuthorization(value: LxnsPendingAuthorization?) {
        dataStore.edit {
            if (value == null) it.remove(LXNS_PENDING)
            else it[LXNS_PENDING] = JSONObject()
                .put("verifier", value.verifier).put("state", value.state).put("created_at", value.createdAt).toString()
        }
        pendingLxnsAuthorization = value
    }

    suspend fun setThemeMode(value: String) {
        themeMode = value
        dataStore.edit { it[THEME_MODE] = value }
    }

    private fun apply(prefs: Preferences) {
        userName = prefs[USER_NAME] ?: ""
        showFitLevel = prefs[SHOW_FIT_LEVEL] ?: false
        selectedDatasource = prefs[SELECTED_DATASOURCE] ?: "empty"
        lastSongUpdate = prefs[LAST_SONG_UPDATE] ?: -1L
        themeMode = prefs[THEME_MODE] ?: "system"
        credentials = parseCredentials(prefs[CREDENTIALS])
        lxnsOAuth = parseOAuth(prefs[LXNS_OAUTH])
        pendingLxnsAuthorization = parsePending(prefs[LXNS_PENDING])
    }

    private fun parseCredentials(raw: String?): Credentials {
        if (raw.isNullOrEmpty()) return Credentials()
        return try {
            val obj = JSONObject(raw)
            Credentials(
                divingfish = obj.optString("divingfish"),
                lxns = obj.optString("lxns"),
                usagi = obj.optString("usagi")
            )
        } catch (_: Exception) {
            Credentials()
        }
    }

    private fun parseOAuth(raw: String?): LxnsOAuth {
        if (raw.isNullOrEmpty()) return LxnsOAuth()
        return try {
            val obj = JSONObject(raw)
            LxnsOAuth(
                accessToken = obj.optString("access_token"),
                accessTokenExpired = obj.optLong("access_token_expired"),
                refreshToken = obj.optString("refresh_token"),
                refreshTokenExpired = obj.optLong("refresh_token_expired"),
                version = obj.optInt("version")
            )
        } catch (_: Exception) {
            LxnsOAuth()
        }
    }

    private fun parsePending(raw: String?): LxnsPendingAuthorization? = runCatching {
        if (raw.isNullOrEmpty()) null else JSONObject(raw).let {
            LxnsPendingAuthorization(it.optString("verifier"), it.optString("state"), it.optLong("created_at"))
        }
    }.getOrNull()

    companion object {
        private val USER_NAME = stringPreferencesKey("user_name")
        private val SHOW_FIT_LEVEL = booleanPreferencesKey("show_fit_level")
        private val SELECTED_DATASOURCE = stringPreferencesKey("selected_datasource")
        private val LAST_SONG_UPDATE = longPreferencesKey("last_song_update")
        private val CREDENTIALS = stringPreferencesKey("credentials")
        private val LXNS_OAUTH = stringPreferencesKey("lxns_oauth")
        private val LXNS_PENDING = stringPreferencesKey("lxns_oauth_pending")
        private val THEME_MODE = stringPreferencesKey("theme_mode")

        fun create(context: Context): AppPreferences =
            AppPreferences(
                PreferenceDataStoreFactory.create {
                    context.preferencesDataStoreFile("app_prefs")
                }
            )

        fun create(file: File): AppPreferences =
            AppPreferences(PreferenceDataStoreFactory.create { file })
    }
}
