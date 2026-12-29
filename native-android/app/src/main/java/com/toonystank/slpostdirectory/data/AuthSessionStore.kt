package com.toonystank.slpostdirectory.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Local persistence for authenticated Bearer sessions, cached UserProfile, and offline Bookmarks.
 */
class AuthSessionStore(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("lanka_post_auth_v1", Context.MODE_PRIVATE)

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun loadSession(): AuthSessionState {
        val token = prefs.getString(KEY_TOKEN, null)?.trim()
        val sessionId = prefs.getString(KEY_SESSION_ID, null)
        val expiresAt = prefs.getString(KEY_EXPIRES_AT, null)
        val userRaw = prefs.getString(KEY_USER_JSON, null)
        val user = if (!userRaw.isNullOrBlank()) {
            runCatching { json.decodeFromString<UserProfileDto>(userRaw) }.getOrNull()
        } else null
        return if (!token.isNullOrBlank() && user != null) {
            AuthSessionState(token = token, sessionId = sessionId, expiresAt = expiresAt, user = user)
        } else {
            AuthSessionState()
        }
    }

    fun getBearerToken(): String? = prefs.getString(KEY_TOKEN, null)?.trim()?.takeIf { it.isNotEmpty() }

    fun saveSession(state: AuthSessionState) {
        val userJson = state.user?.let { runCatching { json.encodeToString(it) }.getOrNull() }
        prefs.edit()
            .putString(KEY_TOKEN, state.token)
            .putString(KEY_SESSION_ID, state.sessionId)
            .putString(KEY_EXPIRES_AT, state.expiresAt)
            .putString(KEY_USER_JSON, userJson)
            .apply()
    }

    fun updateCachedUser(user: UserProfileDto) {
        val userJson = runCatching { json.encodeToString(user) }.getOrNull() ?: return
        prefs.edit().putString(KEY_USER_JSON, userJson).apply()
    }

    fun loadCachedBookmarks(): List<UserBookmarkDto> {
        val raw = prefs.getString(KEY_BOOKMARKS_JSON, null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<UserBookmarkDto>>(raw) }.getOrDefault(emptyList())
    }

    fun saveCachedBookmarks(bookmarks: List<UserBookmarkDto>) {
        runCatching {
            prefs.edit().putString(KEY_BOOKMARKS_JSON, json.encodeToString(bookmarks)).apply()
        }
    }

    fun clearSession() {
        prefs.edit()
            .remove(KEY_TOKEN)
            .remove(KEY_SESSION_ID)
            .remove(KEY_EXPIRES_AT)
            .remove(KEY_USER_JSON)
            .remove(KEY_BOOKMARKS_JSON)
            .apply()
    }

    companion object {
        private const val KEY_TOKEN = "bearer_token"
        private const val KEY_SESSION_ID = "session_id"
        private const val KEY_EXPIRES_AT = "expires_at"
        private const val KEY_USER_JSON = "user_profile_json"
        private const val KEY_BOOKMARKS_JSON = "user_bookmarks_json"
    }
}
