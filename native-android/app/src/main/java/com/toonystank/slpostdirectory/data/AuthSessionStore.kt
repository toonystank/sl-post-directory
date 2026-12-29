package com.toonystank.slpostdirectory.data

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Hardware-backed Android Keystore (AES-256-GCM) persistence for authenticated Bearer tokens,
 * plus cached UserProfile and offline Bookmarks.
 */
class AuthSessionStore(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("lanka_post_auth_v1", Context.MODE_PRIVATE)

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private fun getOrCreateKey(): SecretKey? = runCatching {
        val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        (ks.getKey(KEY_ALIAS, null) as? SecretKey) ?: run {
            val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
            val spec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            gen.init(spec)
            gen.generateKey()
        }
    }.getOrNull()

    private fun encryptToken(plain: String): String {
        val key = getOrCreateKey() ?: return plain
        return runCatching {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val iv = cipher.iv
            val ct = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
            val combined = ByteArray(1 + iv.size + ct.size)
            combined[0] = iv.size.toByte()
            System.arraycopy(iv, 0, combined, 1, iv.size)
            System.arraycopy(ct, 0, combined, 1 + iv.size, ct.size)
            ENC_PREFIX + Base64.encodeToString(combined, Base64.NO_WRAP)
        }.getOrDefault(plain)
    }

    private fun decryptToken(stored: String): String? {
        if (!stored.startsWith(ENC_PREFIX)) {
            // Migrate legacy plaintext token seamlessly on first read
            if (stored.startsWith("lpd_")) {
                prefs.edit().putString(KEY_TOKEN, encryptToken(stored)).apply()
                return stored
            }
            return stored.takeIf { it.isNotBlank() }
        }
        val key = getOrCreateKey() ?: return null
        return runCatching {
            val raw = Base64.decode(stored.removePrefix(ENC_PREFIX), Base64.NO_WRAP)
            val ivLen = raw[0].toInt() and 0xFF
            val iv = raw.copyOfRange(1, 1 + ivLen)
            val ct = raw.copyOfRange(1 + ivLen, raw.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
            String(cipher.doFinal(ct), Charsets.UTF_8)
        }.getOrNull()
    }

    fun loadSession(): AuthSessionState {
        val token = getBearerToken()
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

    fun getBearerToken(): String? {
        val stored = prefs.getString(KEY_TOKEN, null)?.trim() ?: return null
        if (stored.isEmpty()) return null
        return decryptToken(stored)?.trim()?.takeIf { it.isNotEmpty() }
    }

    fun saveSession(state: AuthSessionState) {
        val userJson = state.user?.let { runCatching { json.encodeToString(it) }.getOrNull() }
        val encodedToken = state.token?.let { encryptToken(it) }
        prefs.edit()
            .putString(KEY_TOKEN, encodedToken)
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
        private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        private const val KEY_ALIAS = "lanka_post_auth_key_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val ENC_PREFIX = "enc_v1:"
        private const val KEY_TOKEN = "bearer_token"
        private const val KEY_SESSION_ID = "session_id"
        private const val KEY_EXPIRES_AT = "expires_at"
        private const val KEY_USER_JSON = "user_profile_json"
        private const val KEY_BOOKMARKS_JSON = "user_bookmarks_json"
    }
}
