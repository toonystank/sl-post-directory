package com.toonystank.slpostdirectory.data

import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Unified Bearer-authenticated API client powering Native Android Login, Profile,
 * Synced Bookmarks, Active Sessions, and Role-Based Admin Operations.
 */
class AdminApiClient(
    private val getBaseUrl: () -> String,
    private val getToken: () -> String?,
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private fun baseUrl(): String = getBaseUrl().trim().trimEnd('/')

    private fun authRequestBuilder(path: String): Request.Builder {
        val builder = Request.Builder()
            .url("${baseUrl()}$path")
            .header("Accept", "application/json")
            .header("User-Agent", "LankaPostAndroid/3.0 (Android ${Build.VERSION.RELEASE}; ${Build.MODEL})")
        val token = getToken()
        if (!token.isNullOrBlank()) {
            builder.header("Authorization", "Bearer $token")
        }
        return builder
    }

    private fun encodeParam(v: String): String = URLEncoder.encode(v, "UTF-8")

    private fun parseError(body: String, fallback: String): String {
        return runCatching {
            JSONObject(body).optString("error").takeIf { it.isNotBlank() } ?: fallback
        }.getOrDefault(fallback)
    }

    // ===== Authentication =====

    suspend fun login(
        email: String,
        password: String,
        twoFactorCode: String? = null,
    ): MobileLoginOutcome = withContext(Dispatchers.IO) {
        try {
            val deviceLabel = "${Build.MANUFACTURER} ${Build.MODEL}".trim().take(60)
            val payload = JSONObject().apply {
                put("email", email.trim())
                put("password", password)
                put("platform", "ANDROID")
                put("deviceName", "$deviceLabel · Android ${Build.VERSION.RELEASE}")
                if (!twoFactorCode.isNullOrBlank()) put("token", twoFactorCode.trim())
            }
            val req = authRequestBuilder("/api/auth/mobile/login")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                val obj = runCatching { JSONObject(raw) }.getOrNull()
                if (res.isSuccessful && obj?.optBoolean("requires2FA") == true) {
                    return@withContext MobileLoginOutcome.Requires2FA
                }
                if (!res.isSuccessful) {
                    val code = obj?.optString("code").orEmpty()
                    val msg = obj?.optString("error")?.takeIf { it.isNotBlank() }
                        ?: "Sign in failed (HTTP ${res.code})"
                    if (code == "EMAIL_NOT_VERIFIED") {
                        return@withContext MobileLoginOutcome.EmailNotVerified(msg)
                    }
                    return@withContext MobileLoginOutcome.Error(msg)
                }
                val token = obj?.optString("token").orEmpty()
                val sessionId = obj?.optString("sessionId")
                val expiresAt = obj?.optString("expiresAt")
                val userObj = obj?.optJSONObject("user")
                if (token.isBlank() || userObj == null) {
                    return@withContext MobileLoginOutcome.Error("Unexpected server response")
                }
                val user = json.decodeFromString<UserProfileDto>(userObj.toString())
                MobileLoginOutcome.Success(
                    AuthSessionState(
                        token = token,
                        sessionId = sessionId,
                        expiresAt = expiresAt,
                        user = user,
                    )
                )
            }
        } catch (e: Exception) {
            MobileLoginOutcome.Error(e.message ?: "Cannot reach server")
        }
    }

    suspend fun register(name: String, email: String, password: String): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val payload = JSONObject().apply {
                    put("name", name.trim())
                    put("email", email.trim())
                    put("password", password)
                }
                val req = authRequestBuilder("/api/auth/mobile/register")
                    .post(payload.toString().toRequestBody(jsonMediaType))
                    .build()
                client.newCall(req).execute().use { res ->
                    val raw = res.body?.string().orEmpty()
                    if (!res.isSuccessful) error(parseError(raw, "Registration failed"))
                    JSONObject(raw).optString("message")
                        .ifBlank { "Account created. Check your email to verify." }
                }
            }
        }

    suspend fun forgotPassword(email: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply { put("email", email.trim()) }
            val req = authRequestBuilder("/api/auth/forgot-password")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) error(parseError(raw, "Request failed"))
                JSONObject(raw).optString("message")
                    .ifBlank { "If an active account exists, a reset email has been sent." }
            }
        }
    }

    suspend fun resendVerification(email: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply { put("email", email.trim()) }
            val req = authRequestBuilder("/api/auth/resend-verification")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) error(parseError(raw, "Unable to resend verification"))
                JSONObject(raw).optString("message")
                    .ifBlank { "Verification email sent." }
            }
        }
    }

    suspend fun logout(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val req = authRequestBuilder("/api/auth/mobile/logout")
                .post("{}".toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { Unit }
        }
    }

    // ===== User Profile, Bookmarks, Sessions & Contributions =====

    suspend fun getProfile(): Result<ProfileResponseDto> = withContext(Dispatchers.IO) {
        runCatching {
            val req = authRequestBuilder("/api/user/profile").get().build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) error(parseError(raw, "HTTP ${res.code}"))
                json.decodeFromString<ProfileResponseDto>(raw)
            }
        }
    }

    suspend fun updateProfile(
        name: String? = null,
        bio: String? = null,
        district: String? = null,
        phone: String? = null,
        preferredLocale: String? = null,
        preferredCurrency: String? = null,
    ): Result<UserProfileDto> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply {
                if (name != null) put("name", name.trim())
                if (bio != null) put("bio", bio.trim().ifBlank { JSONObject.NULL })
                if (district != null) put("district", district.trim().ifBlank { JSONObject.NULL })
                if (phone != null) put("phone", phone.trim().ifBlank { JSONObject.NULL })
                if (preferredLocale != null) put("preferredLocale", preferredLocale)
                if (preferredCurrency != null) put("preferredCurrency", preferredCurrency)
            }
            val req = authRequestBuilder("/api/user/profile")
                .patch(payload.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) error(parseError(raw, "Failed to save profile"))
                val obj = JSONObject(raw).getJSONObject("profile")
                json.decodeFromString<UserProfileDto>(obj.toString())
            }
        }
    }

    suspend fun changePassword(currentPassword: String, newPassword: String): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val payload = JSONObject().apply {
                    put("currentPassword", currentPassword)
                    put("newPassword", newPassword)
                }
                val req = authRequestBuilder("/api/user/password")
                    .put(payload.toString().toRequestBody(jsonMediaType))
                    .build()
                client.newCall(req).execute().use { res ->
                    val raw = res.body?.string().orEmpty()
                    if (!res.isSuccessful) error(parseError(raw, "Password change failed"))
                    "Password updated"
                }
            }
        }

    suspend fun toggleBetaFeature(enabled: Boolean): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply { put("mailRoutingBetaEnabled", enabled) }
            val req = authRequestBuilder("/api/user/beta-features")
                .put(payload.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) error(parseError(raw, "Unable to update Beta flag"))
                JSONObject(raw).optBoolean("mailRoutingBetaEnabled", enabled)
            }
        }
    }

    suspend fun getBookmarks(): Result<List<UserBookmarkDto>> = withContext(Dispatchers.IO) {
        runCatching {
            val req = authRequestBuilder("/api/user/bookmarks").get().build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) error(parseError(raw, "HTTP ${res.code}"))
                val arr = JSONObject(raw).optJSONArray("bookmarks")?.toString() ?: "[]"
                json.decodeFromString<List<UserBookmarkDto>>(arr)
            }
        }
    }

    suspend fun saveBookmark(
        targetType: String,
        targetSlug: String,
        label: String,
        subtitle: String?,
        postalCode: String?,
    ): Result<UserBookmarkDto> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply {
                put("targetType", targetType)
                put("targetSlug", targetSlug)
                put("label", label)
                if (!subtitle.isNullOrBlank()) put("subtitle", subtitle)
                if (!postalCode.isNullOrBlank()) put("postalCode", postalCode)
            }
            val req = authRequestBuilder("/api/user/bookmarks")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) error(parseError(raw, "Save failed"))
                json.decodeFromString<UserBookmarkDto>(JSONObject(raw).getJSONObject("bookmark").toString())
            }
        }
    }

    suspend fun deleteBookmark(targetType: String, targetSlug: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val url = "/api/user/bookmarks?targetType=${encodeParam(targetType)}&targetSlug=${encodeParam(targetSlug)}"
                val req = authRequestBuilder(url).delete().build()
                client.newCall(req).execute().use { res ->
                    if (!res.isSuccessful) error("Delete failed")
                }
            }
        }

    suspend fun getSessions(): Result<List<UserSessionDto>> = withContext(Dispatchers.IO) {
        runCatching {
            val req = authRequestBuilder("/api/user/sessions").get().build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) error(parseError(raw, "HTTP ${res.code}"))
                val arr = JSONObject(raw).optJSONArray("sessions")?.toString() ?: "[]"
                json.decodeFromString<List<UserSessionDto>>(arr)
            }
        }
    }

    suspend fun revokeSession(sessionId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val req = authRequestBuilder("/api/user/sessions?id=${encodeParam(sessionId)}")
                .delete().build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) error("Revoke failed")
            }
        }
    }

    suspend fun revokeAllOtherSessions(): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val req = authRequestBuilder("/api/user/sessions?allOthers=1").delete().build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) error(parseError(raw, "Failed"))
                JSONObject(raw).optInt("revokedCount", 0)
            }
        }
    }

    suspend fun getContributions(): Result<List<UserContributionDto>> = withContext(Dispatchers.IO) {
        runCatching {
            val req = authRequestBuilder("/api/user/contributions?limit=40").get().build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) error(parseError(raw, "HTTP ${res.code}"))
                val arr = JSONObject(raw).optJSONArray("contributions")?.toString() ?: "[]"
                json.decodeFromString<List<UserContributionDto>>(arr)
            }
        }
    }

    // ===== Admin Operations Console =====

    suspend fun getAdminSummary(): Result<AdminSummaryStatsDto> = withContext(Dispatchers.IO) {
        runCatching {
            val req = authRequestBuilder("/api/admin/summary").get().build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) error(parseError(raw, "HTTP ${res.code}"))
                val statsObj = JSONObject(raw).getJSONObject("stats").toString()
                json.decodeFromString<AdminSummaryStatsDto>(statsObj)
            }
        }
    }

    suspend fun getAdminQueue(): Result<AdminQueueResponseDto> = withContext(Dispatchers.IO) {
        runCatching {
            val req = authRequestBuilder("/api/admin/queue").get().build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) error(parseError(raw, "HTTP ${res.code}"))
                json.decodeFromString<AdminQueueResponseDto>(raw)
            }
        }
    }

    suspend fun moderateEdit(
        requestId: String,
        action: String,
        moderatorNote: String? = null,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply {
                put("requestId", requestId)
                put("action", action)
                if (!moderatorNote.isNullOrBlank()) put("moderatorNote", moderatorNote.trim())
            }
            val req = authRequestBuilder("/api/admin/moderate")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) error(parseError(raw, "Moderation failed"))
            }
        }
    }

    suspend fun approvePhoto(photoId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply { put("id", photoId) }
            val req = authRequestBuilder("/api/admin/photos")
                .patch(payload.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) error("Photo approval failed")
            }
        }
    }

    suspend fun deletePhoto(photoId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val req = authRequestBuilder("/api/admin/photos?id=${encodeParam(photoId)}").delete().build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) error("Photo deletion failed")
            }
        }
    }

    suspend fun moderateReview(reviewId: String, action: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val payload = JSONObject().apply {
                    put("reviewId", reviewId)
                    put("action", action)
                }
                val req = authRequestBuilder("/api/admin/reviews")
                    .post(payload.toString().toRequestBody(jsonMediaType))
                    .build()
                client.newCall(req).execute().use { res ->
                    if (!res.isSuccessful) error("Review moderation failed")
                }
            }
        }

    suspend fun searchAdminOffices(
        query: String,
        filter: String = "all",
    ): Result<Pair<List<AdminOfficeRowDto>, Int>> = withContext(Dispatchers.IO) {
        runCatching {
            val path = "/api/admin/offices?q=${encodeParam(query)}&filter=${encodeParam(filter)}&limit=30"
            val req = authRequestBuilder(path).get().build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) error(parseError(raw, "HTTP ${res.code}"))
                val obj = JSONObject(raw)
                val list = json.decodeFromString<List<AdminOfficeRowDto>>(
                    obj.optJSONArray("offices")?.toString() ?: "[]"
                )
                list to obj.optInt("total", list.size)
            }
        }
    }

    suspend fun updateOfficeGps(
        officeId: String,
        name: String,
        postalCode: String,
        latitude: Double,
        longitude: Double,
        operatingHours: String? = null,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply {
                put("name", name)
                put("postalCode", postalCode.ifBlank { "00000" })
                put("latitude", latitude)
                put("longitude", longitude)
                if (operatingHours != null) put("operatingHours", operatingHours)
            }
            val req = authRequestBuilder("/api/admin/office/${encodeParam(officeId)}")
                .put(payload.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) error(parseError(raw, "GPS pin update failed"))
            }
        }
    }

    suspend fun searchAdminPlaces(
        query: String,
        indexableOnly: Boolean = false,
    ): Result<Pair<List<AdminPlaceRowDto>, Int>> = withContext(Dispatchers.IO) {
        runCatching {
            val idxPart = if (indexableOnly) "&indexable=1" else ""
            val path = "/api/admin/places?q=${encodeParam(query)}$idxPart&limit=25"
            val req = authRequestBuilder(path).get().build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) error(parseError(raw, "HTTP ${res.code}"))
                val obj = JSONObject(raw)
                val list = json.decodeFromString<List<AdminPlaceRowDto>>(
                    obj.optJSONArray("places")?.toString() ?: "[]"
                )
                list to obj.optInt("total", list.size)
            }
        }
    }

    suspend fun recomputePlaceNearest(slug: String): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val req = authRequestBuilder("/api/admin/places/${encodeParam(slug)}")
                .post("{}".toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) error(parseError(raw, "Recompute failed"))
                JSONObject(raw).optJSONArray("nearestOffices")?.length() ?: 0
            }
        }
    }

    suspend fun getAdminUsers(query: String = ""): Result<List<AdminUserRowDto>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val req = authRequestBuilder("/api/admin/users?q=${encodeParam(query)}").get().build()
                client.newCall(req).execute().use { res ->
                    val raw = res.body?.string().orEmpty()
                    if (!res.isSuccessful) error(parseError(raw, "HTTP ${res.code}"))
                    val arr = JSONObject(raw).optJSONArray("users")?.toString() ?: "[]"
                    json.decodeFromString<List<AdminUserRowDto>>(arr)
                }
            }
        }

    suspend fun updateAdminUser(
        userId: String,
        role: String? = null,
        status: String? = null,
        revokeSessions: Boolean = false,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply {
                if (role != null) put("role", role)
                if (status != null) put("status", status)
                if (revokeSessions) put("revokeSessions", true)
            }
            val req = authRequestBuilder("/api/admin/users/${encodeParam(userId)}")
                .put(payload.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) error(parseError(raw, "User update failed"))
            }
        }
    }

    suspend fun publishAlert(title: String, excerpt: String, bodyHtml: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val slug = title.lowercase()
                    .replace(Regex("[^a-z0-9]+"), "-")
                    .trim('-')
                    .take(60) + "-" + (System.currentTimeMillis() % 10000)
                val payload = JSONObject().apply {
                    put("title", title.trim())
                    put("slug", slug)
                    put("excerpt", excerpt.trim())
                    put("contentHtml", "<p>${bodyHtml.trim().replace("\n", "</p><p>")}</p>")
                    put("category", "ALERT")
                    put("featured", true)
                    put("published", true)
                }
                val req = authRequestBuilder("/api/admin/blog")
                    .post(payload.toString().toRequestBody(jsonMediaType))
                    .build()
                client.newCall(req).execute().use { res ->
                    val raw = res.body?.string().orEmpty()
                    if (!res.isSuccessful) error(parseError(raw, "Publish failed"))
                }
            }
        }

    suspend fun getSiteSettings(): Result<SiteSettingsDto> = withContext(Dispatchers.IO) {
        runCatching {
            val req = authRequestBuilder("/api/admin/settings").get().build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) error(parseError(raw, "HTTP ${res.code}"))
                json.decodeFromString<SiteSettingsDto>(raw)
            }
        }
    }

    suspend fun updateSiteSettings(
        adsEnabled: Boolean? = null,
        mailRoutingBetaAvailable: Boolean? = null,
        mailRoutingSelfOptIn: Boolean? = null,
    ): Result<SiteSettingsDto> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply {
                if (adsEnabled != null) put("adsEnabled", adsEnabled)
                if (mailRoutingBetaAvailable != null) put("mailRoutingBetaAvailable", mailRoutingBetaAvailable)
                if (mailRoutingSelfOptIn != null) put("mailRoutingSelfOptIn", mailRoutingSelfOptIn)
            }
            val req = authRequestBuilder("/api/admin/settings")
                .put(payload.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) error(parseError(raw, "Update failed"))
                json.decodeFromString<SiteSettingsDto>(raw)
            }
        }
    }
}
