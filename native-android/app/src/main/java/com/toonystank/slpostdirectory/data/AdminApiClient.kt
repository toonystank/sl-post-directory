package com.toonystank.slpostdirectory.data

import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Full Bearer-authenticated API client powering Native Android Auth, Profile, 2FA,
 * Community Contributions (Photos, Reviews, Suggest Edit / Add Office), and the complete
 * Mission Control Admin Desk.
 */
class AdminApiClient(
    private val getBaseUrl: () -> String,
    private val getToken: () -> String?,
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(24, TimeUnit.SECONDS)
        .writeTimeout(24, TimeUnit.SECONDS)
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

    private fun friendlyNetworkError(e: Exception): String {
        val msg = e.message.orEmpty()
        return when {
            msg.contains("Unable to resolve host", ignoreCase = true) -> "No internet connection. Check your network and try again."
            msg.contains("timed out", ignoreCase = true) -> "Server took too long to respond. Try again."
            msg.contains("Failed to connect", ignoreCase = true) -> "Cannot reach server. Check your network or Server URL."
            else -> msg.ifBlank { "Network error occurred" }
        }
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
            MobileLoginOutcome.Error(friendlyNetworkError(e))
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

    // ===== User Profile, 2FA, Bookmarks, Sessions & Contributions =====

    suspend fun getProfile(): Result<ProfileResponseDto> = withContext(Dispatchers.IO) {
        runCatching {
            val req = authRequestBuilder("/api/user/profile").get().build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (res.code == 401) error("SESSION_EXPIRED")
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
        postOfficeId: String? = null,
        includePostOfficeId: Boolean = false,
        preferredLocale: String? = null,
        preferredCurrency: String? = null,
    ): Result<UserProfileDto> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply {
                if (name != null) put("name", name.trim())
                if (bio != null) put("bio", bio.trim().ifBlank { JSONObject.NULL })
                if (district != null) put("district", district.trim().ifBlank { JSONObject.NULL })
                if (phone != null) put("phone", phone.trim().ifBlank { JSONObject.NULL })
                if (includePostOfficeId) put("postOfficeId", postOfficeId?.takeIf { it.isNotBlank() } ?: JSONObject.NULL)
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

    suspend fun setup2FA(): Result<TwoFactorSetupDto> = withContext(Dispatchers.IO) {
        runCatching {
            val req = authRequestBuilder("/api/user/2fa/setup")
                .post("{}".toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) error(parseError(raw, "Failed to start 2FA setup"))
                json.decodeFromString<TwoFactorSetupDto>(raw)
            }
        }
    }

    suspend fun verify2FA(token: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().put("token", token.trim()).toString()
            val req = authRequestBuilder("/api/user/2fa/verify")
                .post(payload.toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) error(parseError(raw, "Invalid 6-digit code"))
            }
        }
    }

    suspend fun disable2FA(password: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().put("password", password).toString()
            val req = authRequestBuilder("/api/user/2fa/disable")
                .post(payload.toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) error(parseError(raw, "Incorrect password"))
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

    // ===== Public & Authenticated Community Features (Photos, Reviews, Suggest Edit / Add) =====

    suspend fun getOfficePhotos(officeId: String): Result<List<CommunityPhotoDto>> = withContext(Dispatchers.IO) {
        runCatching {
            val req = authRequestBuilder("/api/offices/${encodeParam(officeId)}/photos").get().build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) return@runCatching emptyList()
                val arr = JSONObject(raw).optJSONArray("photos")?.toString() ?: "[]"
                json.decodeFromString<List<CommunityPhotoDto>>(arr)
            }
        }
    }

    suspend fun getOfficeReviews(officeId: String): Result<List<OfficeReviewDto>> = withContext(Dispatchers.IO) {
        runCatching {
            val req = authRequestBuilder("/api/reviews?postOfficeId=${encodeParam(officeId)}").get().build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) return@runCatching emptyList()
                json.decodeFromString<List<OfficeReviewDto>>(raw)
            }
        }
    }

    suspend fun submitReview(
        postOfficeId: String,
        rating: Int,
        authorName: String,
        content: String,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply {
                put("postOfficeId", postOfficeId)
                put("rating", rating.coerceIn(1, 5))
                put("authorName", authorName.trim())
                put("content", content.trim())
            }
            val req = authRequestBuilder("/api/reviews")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) error(parseError(raw, "Could not submit review"))
            }
        }
    }

    suspend fun submitSuggestion(
        type: String, // EDIT | REMOVAL | ADD
        officeId: String? = null,
        name: String? = null,
        postalCode: String? = null,
        reason: String? = null,
        extraFields: Map<String, String> = emptyMap(),
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply {
                put("type", type)
                if (!officeId.isNullOrBlank()) put("officeId", officeId)
                if (!name.isNullOrBlank()) put("name", name.trim())
                if (!postalCode.isNullOrBlank()) put("postalCode", postalCode.trim())
                if (!reason.isNullOrBlank()) put("reason", reason.trim())
                extraFields.forEach { (k, v) ->
                    if (v.isNotBlank()) put("field_$k", v.trim())
                }
            }
            val req = authRequestBuilder("/api/suggest")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) error(parseError(raw, "Submission failed"))
                JSONObject(raw).optString("message").ifBlank { "Submitted for moderation review!" }
            }
        }
    }

    /** Uploads an image via Uploadcare signed endpoint and attaches it to an office or returns the CDN URL. */
    suspend fun uploadImageToUploadcare(
        scope: String, // "admin" | "community"
        imageBytes: ByteArray,
        officeId: String? = null,
        fileName: String = "photo.jpg",
    ): Result<Pair<String, String?>> = withContext(Dispatchers.IO) {
        runCatching {
            val signPayload = JSONObject().apply {
                put("scope", scope)
                if (!officeId.isNullOrBlank()) put("officeId", officeId)
            }
            val signReq = authRequestBuilder("/api/uploadcare/sign")
                .post(signPayload.toString().toRequestBody(jsonMediaType))
                .build()
            val signObj = client.newCall(signReq).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) error(parseError(raw, "Unable to authorize upload"))
                JSONObject(raw)
            }

            val publicKey = signObj.optString("publicKey")
            val cdnBase = signObj.optString("cdnBase", "https://ucarecdn.com").trimEnd('/')
            val store = signObj.optString("store", "1")
            val signature = signObj.optString("signature")
            val expire = signObj.optLong("expire", 0L)
            val uploadTicket = signObj.optString("uploadTicket").takeIf { it.isNotBlank() }

            val multipart = MultipartBody.Builder().setType(MultipartBody.FORM)
                .addFormDataPart("UPLOADCARE_PUB_KEY", publicKey)
                .addFormDataPart("UPLOADCARE_STORE", store)
                .apply {
                    if (signature.isNotBlank() && expire > 0L) {
                        addFormDataPart("signature", signature)
                        addFormDataPart("expire", expire.toString())
                    }
                }
                .addFormDataPart(
                    "file",
                    fileName,
                    imageBytes.toRequestBody("image/jpeg".toMediaType()),
                )
                .build()

            val ucReq = Request.Builder()
                .url("https://upload.uploadcare.com/base/")
                .post(multipart)
                .build()
            val fileUuid = client.newCall(ucReq).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) error("Photo upload failed (HTTP ${res.code})")
                JSONObject(raw).optString("file").takeIf { it.isNotBlank() } ?: error("Missing uploaded file ID")
            }

            "$cdnBase/$fileUuid/" to uploadTicket
        }
    }

    suspend fun attachCommunityPhoto(
        officeId: String,
        url: String,
        caption: String?,
        uploadTicket: String?,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply {
                put("url", url)
                if (!caption.isNullOrBlank()) put("caption", caption.trim())
                if (!uploadTicket.isNullOrBlank()) put("uploadTicket", uploadTicket)
            }
            val req = authRequestBuilder("/api/offices/${encodeParam(officeId)}/photos")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) error(parseError(raw, "Could not save photo"))
            }
        }
    }

    // ===== Admin Operations Console (Mission Control) =====

    suspend fun getAdminSummary(): Result<AdminSummaryStatsDto> =
        getAdminSummaryFull().map { it.stats }

    suspend fun getAdminSummaryFull(): Result<AdminSummaryResponseDto> = withContext(Dispatchers.IO) {
        runCatching {
            val req = authRequestBuilder("/api/admin/summary").get().build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) error(parseError(raw, "HTTP ${res.code}"))
                json.decodeFromString<AdminSummaryResponseDto>(raw)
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

    suspend fun getAdminPhotos(status: String? = null): Result<List<AdminPhotoDto>> = withContext(Dispatchers.IO) {
        runCatching {
            val q = if (!status.isNullOrBlank()) "?status=${encodeParam(status)}&limit=80" else "?limit=80"
            val req = authRequestBuilder("/api/admin/photos$q").get().build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) error(parseError(raw, "HTTP ${res.code}"))
                val arr = JSONObject(raw).optJSONArray("photos")?.toString() ?: "[]"
                json.decodeFromString<List<AdminPhotoDto>>(arr)
            }
        }
    }

    suspend fun moderateEdit(
        requestId: String,
        action: String, // APPROVE | REJECT | MORE_INFO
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
        page: Int = 1,
        limit: Int = 30,
    ): Result<Pair<List<AdminOfficeRowDto>, Int>> = withContext(Dispatchers.IO) {
        runCatching {
            val path = "/api/admin/offices?q=${encodeParam(query)}&filter=${encodeParam(filter)}&page=$page&limit=$limit"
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

    suspend fun getAdminOffice(officeId: String): Result<AdminOfficeDetailDto> = withContext(Dispatchers.IO) {
        runCatching {
            val req = authRequestBuilder("/api/admin/office/${encodeParam(officeId)}").get().build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) error(parseError(raw, "HTTP ${res.code}"))
                json.decodeFromString<AdminOfficeDetailDto>(JSONObject(raw).getJSONObject("office").toString())
            }
        }
    }

    suspend fun createAdminOffice(
        name: String,
        postalCode: String,
        operatingHours: String?,
        rmsc: String?,
        latitude: Double?,
        longitude: Double?,
        services: List<String>,
        customFields: List<AdminEditFieldDto>,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply {
                put("name", name.trim())
                put("postalCode", postalCode.trim())
                if (!operatingHours.isNullOrBlank()) put("operatingHours", operatingHours.trim())
                if (!rmsc.isNullOrBlank()) put("rmsc", rmsc.trim())
                if (latitude != null) put("latitude", latitude)
                if (longitude != null) put("longitude", longitude)
                if (services.isNotEmpty()) put("services", JSONArray(services))
                if (customFields.isNotEmpty()) {
                    val arr = JSONArray()
                    customFields.filter { it.name.isNotBlank() && it.value.isNotBlank() }.forEach { f ->
                        arr.put(JSONObject().put("name", f.name.trim()).put("value", f.value.trim()))
                    }
                    put("customFields", arr)
                }
            }
            val req = authRequestBuilder("/api/admin/office")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) error(parseError(raw, "Could not create office"))
            }
        }
    }

    suspend fun updateAdminOfficeFull(
        officeId: String,
        name: String,
        postalCode: String,
        operatingHours: String?,
        rmsc: String?,
        latitude: Double?,
        longitude: Double?,
        services: List<String>,
        customFields: List<AdminEditFieldDto>,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val arr = JSONArray()
            customFields.filter { it.name.isNotBlank() && it.value.isNotBlank() }.forEach { f ->
                arr.put(JSONObject().put("name", f.name.trim()).put("value", f.value.trim()))
            }
            val payload = JSONObject().apply {
                put("name", name.trim())
                put("postalCode", postalCode.trim())
                put("operatingHours", operatingHours?.trim()?.takeIf { it.isNotBlank() } ?: JSONObject.NULL)
                put("rmsc", rmsc?.trim()?.takeIf { it.isNotBlank() } ?: JSONObject.NULL)
                put("latitude", latitude ?: JSONObject.NULL)
                put("longitude", longitude ?: JSONObject.NULL)
                put("services", JSONArray(services))
                put("customFields", arr)
            }
            val req = authRequestBuilder("/api/admin/office/${encodeParam(officeId)}")
                .put(payload.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) error(parseError(raw, "Office update failed"))
            }
        }
    }

    /** Safe partial GPS pin update (server preserves all existing PostOfficeFields when customFields is omitted). */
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
                put("postalCode", postalCode)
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

    suspend fun deleteAdminOffice(officeId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val req = authRequestBuilder("/api/admin/office/${encodeParam(officeId)}").delete().build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) error(parseError(raw, "Office deletion failed"))
            }
        }
    }

    suspend fun searchAdminPlaces(
        query: String,
        indexableOnly: Boolean = false,
        missingScript: Boolean = false,
        district: String? = null,
        placeType: String? = null,
        page: Int = 1,
    ): Result<Pair<List<AdminPlaceRowDto>, Int>> = withContext(Dispatchers.IO) {
        runCatching {
            val sb = StringBuilder("/api/admin/places?q=${encodeParam(query)}&page=$page&limit=25")
            if (indexableOnly) sb.append("&indexable=1")
            if (missingScript) sb.append("&missingScript=1")
            if (!district.isNullOrBlank()) sb.append("&district=${encodeParam(district)}")
            if (!placeType.isNullOrBlank()) sb.append("&placeType=${encodeParam(placeType)}")
            val req = authRequestBuilder(sb.toString()).get().build()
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

    suspend fun updateAdminPlace(
        slug: String,
        name: String,
        nameSi: String?,
        nameTa: String?,
        dsDivision: String,
        district: String,
        province: String,
        latitude: Double,
        longitude: Double,
        placeType: String,
        indexable: Boolean,
        recomputeNearest: Boolean,
    ): Result<AdminPlaceRowDto> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply {
                put("name", name.trim())
                put("nameSi", nameSi?.trim()?.takeIf { it.isNotBlank() } ?: JSONObject.NULL)
                put("nameTa", nameTa?.trim()?.takeIf { it.isNotBlank() } ?: JSONObject.NULL)
                put("dsDivision", dsDivision.trim())
                put("district", district.trim())
                put("province", province.trim())
                put("latitude", latitude)
                put("longitude", longitude)
                put("placeType", placeType)
                put("indexable", indexable)
                put("recomputeNearest", recomputeNearest)
            }
            val req = authRequestBuilder("/api/admin/places/${encodeParam(slug)}")
                .patch(payload.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) error(parseError(raw, "Place update failed"))
                json.decodeFromString<AdminPlaceRowDto>(JSONObject(raw).getJSONObject("place").toString())
            }
        }
    }

    suspend fun recomputePlaceNearest(slug: String): Result<List<AdminPlaceNearestDto>> = withContext(Dispatchers.IO) {
        runCatching {
            val req = authRequestBuilder("/api/admin/places/${encodeParam(slug)}")
                .post("{}".toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) error(parseError(raw, "Recompute failed"))
                val arr = JSONObject(raw).optJSONArray("nearestOffices")?.toString() ?: "[]"
                json.decodeFromString<List<AdminPlaceNearestDto>>(arr)
            }
        }
    }

    // ===== Admin Newsroom =====

    suspend fun getAdminPosts(): Result<List<AdminBlogPostDto>> = withContext(Dispatchers.IO) {
        runCatching {
            val req = authRequestBuilder("/api/admin/blog").get().build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) error(parseError(raw, "HTTP ${res.code}"))
                val arr = if (raw.trim().startsWith("[")) raw else (JSONObject(raw).optJSONArray("posts")?.toString() ?: "[]")
                json.decodeFromString<List<AdminBlogPostDto>>(arr)
            }
        }
    }

    suspend fun saveAdminPost(
        id: String? = null,
        title: String,
        slug: String,
        excerpt: String,
        contentHtml: String,
        category: String,
        featured: Boolean,
        published: Boolean,
        tags: List<String> = emptyList(),
        titleSi: String? = null,
        excerptSi: String? = null,
        contentHtmlSi: String? = null,
        titleTa: String? = null,
        excerptTa: String? = null,
        contentHtmlTa: String? = null,
        coverImage: String? = null,
        sourceUrl: String? = null,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanSlug = slug.trim().ifBlank {
                title.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').take(60) + "-" + (System.currentTimeMillis() % 10000)
            }
            val html = if (contentHtml.contains("<")) contentHtml else "<p>${contentHtml.trim().replace("\n\n", "</p><p>").replace("\n", "<br/>")}</p>"
            val payload = JSONObject().apply {
                put("title", title.trim())
                put("slug", cleanSlug)
                put("excerpt", excerpt.trim())
                put("contentHtml", html)
                put("category", category)
                put("featured", featured)
                put("published", published)
                put("tags", JSONArray(tags))
                if (!titleSi.isNullOrBlank()) put("titleSi", titleSi.trim())
                if (!excerptSi.isNullOrBlank()) put("excerptSi", excerptSi.trim())
                if (!contentHtmlSi.isNullOrBlank()) put("contentHtmlSi", contentHtmlSi.trim())
                if (!titleTa.isNullOrBlank()) put("titleTa", titleTa.trim())
                if (!excerptTa.isNullOrBlank()) put("excerptTa", excerptTa.trim())
                if (!contentHtmlTa.isNullOrBlank()) put("contentHtmlTa", contentHtmlTa.trim())
                if (!coverImage.isNullOrBlank()) put("coverImage", coverImage.trim())
                if (!sourceUrl.isNullOrBlank()) put("sourceUrl", sourceUrl.trim())
            }
            val builder = if (id.isNullOrBlank()) {
                authRequestBuilder("/api/admin/blog").post(payload.toString().toRequestBody(jsonMediaType))
            } else {
                authRequestBuilder("/api/admin/blog/${encodeParam(id)}").put(payload.toString().toRequestBody(jsonMediaType))
            }
            client.newCall(builder.build()).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) error(parseError(raw, "Save dispatch failed"))
            }
        }
    }

    suspend fun deleteAdminPost(id: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val req = authRequestBuilder("/api/admin/blog/${encodeParam(id)}").delete().build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) error(parseError(raw, "Delete dispatch failed"))
            }
        }
    }

    suspend fun publishAlert(title: String, excerpt: String, bodyHtml: String): Result<Unit> =
        saveAdminPost(
            title = title,
            slug = "",
            excerpt = excerpt,
            contentHtml = bodyHtml,
            category = "ALERT",
            featured = true,
            published = true,
        )

    // ===== Admin Users, Variables, Activity & System =====

    suspend fun getAdminUsers(
        query: String = "",
        role: String? = null,
        status: String? = null,
    ): Result<List<AdminUserRowDto>> = withContext(Dispatchers.IO) {
        runCatching {
            val sb = StringBuilder("/api/admin/users?q=${encodeParam(query)}")
            if (!role.isNullOrBlank() && role != "ALL") sb.append("&role=${encodeParam(role)}")
            if (!status.isNullOrBlank() && status != "ALL") sb.append("&status=${encodeParam(status)}")
            val req = authRequestBuilder(sb.toString()).get().build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) error(parseError(raw, "HTTP ${res.code}"))
                val arr = JSONObject(raw).optJSONArray("users")?.toString() ?: "[]"
                json.decodeFromString<List<AdminUserRowDto>>(arr)
            }
        }
    }

    suspend fun createAdminUser(
        name: String,
        email: String,
        password: String,
        role: String,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply {
                put("name", name.trim())
                put("email", email.trim())
                put("password", password)
                put("role", role)
            }
            val req = authRequestBuilder("/api/admin/users")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) error(parseError(raw, "Could not create user"))
            }
        }
    }

    suspend fun updateAdminUser(
        userId: String,
        role: String? = null,
        status: String? = null,
        mailRoutingBetaEnabled: Boolean? = null,
        revokeSessions: Boolean = false,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply {
                if (role != null) put("role", role)
                if (status != null) put("status", status)
                if (mailRoutingBetaEnabled != null) put("mailRoutingBetaEnabled", mailRoutingBetaEnabled)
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

    suspend fun resetUserPassword(userId: String, newPassword: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().put("newPassword", newPassword).toString()
            val req = authRequestBuilder("/api/admin/users/${encodeParam(userId)}/reset-password")
                .post(payload.toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) error(parseError(raw, "Password reset failed"))
            }
        }
    }

    suspend fun resetUser2FA(userId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val req = authRequestBuilder("/api/admin/users/${encodeParam(userId)}/reset-2fa")
                .post("{}".toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) error(parseError(raw, "2FA reset failed"))
            }
        }
    }

    suspend fun verifyUserEmail(userId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val req = authRequestBuilder("/api/admin/users/${encodeParam(userId)}/verify-email")
                .post("{}".toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) error(parseError(raw, "Verification failed"))
            }
        }
    }

    suspend fun deleteAdminUser(userId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val req = authRequestBuilder("/api/admin/users/${encodeParam(userId)}").delete().build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) error(parseError(raw, "Delete user failed"))
            }
        }
    }

    suspend fun getSiteVariables(): Result<List<SiteVariableDto>> = withContext(Dispatchers.IO) {
        runCatching {
            val req = authRequestBuilder("/api/admin/variables").get().build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) error(parseError(raw, "HTTP ${res.code}"))
                val arr = if (raw.trim().startsWith("[")) raw else (JSONObject(raw).optJSONArray("variables")?.toString() ?: "[]")
                json.decodeFromString<List<SiteVariableDto>>(arr)
            }
        }
    }

    suspend fun saveSiteVariable(key: String, value: String, description: String? = null): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val payload = JSONObject().apply {
                    put("key", key.trim())
                    put("value", value)
                    if (!description.isNullOrBlank()) put("description", description.trim())
                }
                val req = authRequestBuilder("/api/admin/variables")
                    .post(payload.toString().toRequestBody(jsonMediaType))
                    .build()
                client.newCall(req).execute().use { res ->
                    val raw = res.body?.string().orEmpty()
                    if (!res.isSuccessful) error(parseError(raw, "Save variable failed"))
                }
            }
        }

    suspend fun deleteSiteVariable(key: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val req = authRequestBuilder("/api/admin/variables?key=${encodeParam(key)}").delete().build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) error(parseError(raw, "Delete variable failed"))
            }
        }
    }

    suspend fun getActivityLogs(
        query: String = "",
        action: String = "",
        cursor: String? = null,
    ): Result<Pair<List<AdminActivityLogDto>, String?>> = withContext(Dispatchers.IO) {
        runCatching {
            val sb = StringBuilder("/api/admin/activity?limit=40")
            if (query.isNotBlank()) sb.append("&q=${encodeParam(query)}")
            if (action.isNotBlank() && action != "ALL") sb.append("&action=${encodeParam(action)}")
            if (!cursor.isNullOrBlank()) sb.append("&cursor=${encodeParam(cursor)}")
            val req = authRequestBuilder(sb.toString()).get().build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) error(parseError(raw, "HTTP ${res.code}"))
                val obj = JSONObject(raw)
                val list = json.decodeFromString<List<AdminActivityLogDto>>(
                    obj.optJSONArray("logs")?.toString() ?: "[]"
                )
                val next = obj.optString("nextCursor").takeIf { it.isNotBlank() && it != "null" }
                list to next
            }
        }
    }

    suspend fun migrateMarkdownBlogs(): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val req = authRequestBuilder("/api/admin/blog/migrate")
                .post("{}".toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) error(parseError(raw, "Migration failed"))
                JSONObject(raw).optInt("migratedCount", 0)
            }
        }
    }

    suspend fun downloadBackupSummary(): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val req = authRequestBuilder("/api/admin/backup").get().build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) error(parseError(raw, "Backup export failed"))
                raw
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
