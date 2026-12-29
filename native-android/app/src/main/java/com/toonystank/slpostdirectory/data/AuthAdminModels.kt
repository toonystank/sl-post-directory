package com.toonystank.slpostdirectory.data

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Immutable
@Serializable
data class UserHomeOfficeDto(
    val id: String = "",
    val slug: String = "",
    val name: String = "",
    val postalCode: String = "",
    val rmsc: String? = null,
)

@Immutable
@Serializable
data class UserProfileDto(
    val id: String = "",
    val name: String = "",
    val email: String = "",
    val role: String = "CONTRIBUTOR",
    val status: String = "ACTIVE",
    val avatarUrl: String? = null,
    val bio: String? = null,
    val district: String? = null,
    val phone: String? = null,
    val preferredLocale: String = "en",
    val preferredCurrency: String = "LKR",
    val emailVerified: Boolean = false,
    val twoFactorEnabled: Boolean = false,
    val backupCodeCount: Int = 0,
    val mailRoutingBetaEnabled: Boolean = false,
    val mailRoutingBetaAvailable: Boolean = true,
    val mailRoutingSelfOptIn: Boolean = true,
    val lastLoginAt: String? = null,
    val createdAt: String? = null,
    val postOfficeId: String? = null,
    val homePostOffice: UserHomeOfficeDto? = null,
) {
    val isModeratorPlus: Boolean get() = role in setOf("MODERATOR", "ADMIN", "SUPER_ADMIN")
    val isAdminPlus: Boolean get() = role in setOf("ADMIN", "SUPER_ADMIN")
    val isSuperAdmin: Boolean get() = role == "SUPER_ADMIN"
}

@Immutable
@Serializable
data class TwoFactorSetupDto(
    val qrCodeUrl: String = "",
    val secret: String = "",
    val otpauthUri: String = "",
    val backupCodes: List<String> = emptyList(),
)

@Immutable
@Serializable
data class UserStatsDto(
    val totalEdits: Int = 0,
    val approvedEdits: Int = 0,
    val pendingEdits: Int = 0,
    val rejectedEdits: Int = 0,
    val bookmarksCount: Int = 0,
    val activeSessionsCount: Int = 0,
)

@Immutable
@Serializable
data class ContributorBadgeDto(
    val id: String = "",
    val label: String = "",
    val description: String = "",
    val icon: String = "award",
    val earned: Boolean = false,
)

@Immutable
@Serializable
data class ContributorReputationDto(
    val tier: String = "Newcomer",
    val level: Int = 1,
    val xp: Int = 0,
    val nextTierXp: Int = 50,
    val progressPct: Int = 0,
    val approvalRate: Int = 100,
    val badges: List<ContributorBadgeDto> = emptyList(),
)

@Immutable
@Serializable
data class ProfileResponseDto(
    val profile: UserProfileDto,
    val stats: UserStatsDto = UserStatsDto(),
    val reputation: ContributorReputationDto = ContributorReputationDto(),
    val currentSessionId: String? = null,
)

@Immutable
@Serializable
data class UserBookmarkDto(
    val id: String = "",
    val targetType: String = "OFFICE", // OFFICE | PLACE
    val targetSlug: String = "",
    val label: String = "",
    val subtitle: String? = null,
    val postalCode: String? = null,
    val createdAt: String = "",
)

@Immutable
@Serializable
data class UserSessionDto(
    val id: String = "",
    val platform: String = "ANDROID",
    val deviceName: String = "",
    val ipAddress: String? = null,
    val lastActiveAt: String = "",
    val createdAt: String = "",
    val isCurrent: Boolean = false,
)

@Immutable
@Serializable
data class UserContributionOfficeDto(
    val id: String = "",
    val slug: String = "",
    val name: String = "",
    val postalCode: String = "",
)

@Immutable
@Serializable
data class UserContributionDto(
    val id: String = "",
    val type: String = "EDIT",
    val status: String = "PENDING",
    val reason: String? = null,
    val moderatorNote: String? = null,
    val changes: String = "{}",
    val createdAt: String = "",
    val postOffice: UserContributionOfficeDto? = null,
)

@Immutable
data class AuthSessionState(
    val token: String? = null,
    val sessionId: String? = null,
    val expiresAt: String? = null,
    val user: UserProfileDto? = null,
) {
    val isLoggedIn: Boolean get() = !token.isNullOrBlank() && user != null
    val isStaff: Boolean get() = user?.isModeratorPlus == true
    val isAdmin: Boolean get() = user?.isAdminPlus == true
    val isSuperAdmin: Boolean get() = user?.isSuperAdmin == true
}

sealed class MobileLoginOutcome {
    data class Success(val session: AuthSessionState) : MobileLoginOutcome()
    data object Requires2FA : MobileLoginOutcome()
    data class EmailNotVerified(val message: String) : MobileLoginOutcome()
    data class Error(val message: String) : MobileLoginOutcome()
}

// ===== Admin Console DTOs =====

@Immutable
@Serializable
data class AdminSummaryStatsDto(
    val totalOffices: Int = 0,
    val verifiedGpsCount: Int = 0,
    val needsPinCount: Int = 0,
    val totalPlaces: Int = 0,
    val indexablePlaces: Int = 0,
    val pendingEdits: Int = 0,
    val pendingPhotos: Int = 0,
    val pendingReviews: Int = 0,
    val publishedNews: Int = 0,
    val totalUsers: Int = 0,
    val contributorCount: Int = 0,
    val twoFactorCount: Int = 0,
    val twoFactorAdoptionPct: Int = 0,
    val activeSessionsCount: Int = 0,
) {
    val totalQueue: Int get() = pendingEdits + pendingPhotos + pendingReviews
    val gpsPct: Float get() = if (totalOffices > 0) verifiedGpsCount.toFloat() / totalOffices else 0f
}

@Immutable
@Serializable
data class AdminActivityLogDto(
    val id: String = "",
    val action: String = "",
    val details: String? = null,
    val createdAt: String = "",
    val user: AdminActorRefDto? = null,
)

@Immutable
@Serializable
data class AdminSummaryResponseDto(
    val stats: AdminSummaryStatsDto = AdminSummaryStatsDto(),
    val priorityEdits: List<AdminEditRequestDto> = emptyList(),
    val pendingPhotosList: List<AdminPhotoDto> = emptyList(),
    val recentActivity: List<AdminActivityLogDto> = emptyList(),
)

@Immutable
@Serializable
data class AdminEditFieldDto(
    val name: String = "",
    val value: String = "",
)

@Immutable
@Serializable
data class AdminEditOfficeRefDto(
    val id: String = "",
    val slug: String = "",
    val name: String = "",
    val postalCode: String = "",
    val fields: List<AdminEditFieldDto> = emptyList(),
)

@Immutable
@Serializable
data class AdminActorRefDto(
    val id: String = "",
    val name: String = "",
    val email: String = "",
    val role: String = "",
)

@Immutable
@Serializable
data class AdminEditRequestDto(
    val id: String = "",
    val type: String = "EDIT",
    val status: String = "PENDING",
    val reason: String? = null,
    val moderatorNote: String? = null,
    val changes: String = "{}",
    val createdAt: String = "",
    val postOffice: AdminEditOfficeRefDto? = null,
    val requestedBy: AdminActorRefDto? = null,
)

@Immutable
@Serializable
data class AdminPhotoDto(
    val id: String = "",
    val url: String = "",
    val caption: String? = null,
    val status: String = "PENDING",
    val createdAt: String = "",
    val postOffice: AdminEditOfficeRefDto? = null,
)

@Immutable
@Serializable
data class AdminReviewDto(
    val id: String = "",
    val rating: Int = 5,
    val content: String = "",
    val authorName: String = "",
    val status: String = "PENDING",
    val createdAt: String = "",
    val postOffice: AdminEditOfficeRefDto? = null,
)

@Immutable
@Serializable
data class AdminQueueResponseDto(
    val edits: List<AdminEditRequestDto> = emptyList(),
    val photos: List<AdminPhotoDto> = emptyList(),
    val reviews: List<AdminReviewDto> = emptyList(),
)

@Immutable
@Serializable
data class AdminOfficeRowDto(
    val id: String = "",
    val slug: String = "",
    val name: String = "",
    val postalCode: String = "",
    val operatingHours: String? = null,
    val rmsc: String? = null,
    val services: List<String> = emptyList(),
    val latitude: Double? = null,
    val longitude: Double? = null,
    val coordPrecision: String? = null,
)

@Immutable
@Serializable
data class AdminOfficeDetailDto(
    val id: String = "",
    val slug: String = "",
    val name: String = "",
    val postalCode: String = "",
    val operatingHours: String? = null,
    val rmsc: String? = null,
    val services: List<String> = emptyList(),
    val latitude: Double? = null,
    val longitude: Double? = null,
    val coordPrecision: String? = null,
    val fields: List<AdminEditFieldDto> = emptyList(),
    val controllingOffice: AdminEditOfficeRefDto? = null,
    val controlledOffices: List<AdminEditOfficeRefDto> = emptyList(),
)

@Immutable
@Serializable
data class AdminPlaceNearestDto(
    val slug: String = "",
    val name: String = "",
    val postalCode: String = "",
    val distanceKm: Double = 0.0,
)

@Immutable
@Serializable
data class AdminPlaceRowDto(
    val id: String = "",
    val slug: String = "",
    val name: String = "",
    val nameSi: String? = null,
    val nameTa: String? = null,
    val placeType: String = "VILLAGE",
    val gnCode: String? = null,
    val dsDivision: String = "",
    val district: String = "",
    val province: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val coordPrecision: String = "EXACT_POINT",
    val population: Int = 0,
    val indexable: Boolean = false,
    val nearestOffices: List<AdminPlaceNearestDto> = emptyList(),
)

@Immutable
@Serializable
data class AdminBlogPostDto(
    val id: String = "",
    val slug: String = "",
    val title: String = "",
    val excerpt: String = "",
    val contentHtml: String = "",
    val titleSi: String? = null,
    val excerptSi: String? = null,
    val contentHtmlSi: String? = null,
    val titleTa: String? = null,
    val excerptTa: String? = null,
    val contentHtmlTa: String? = null,
    val category: String = "GUIDE",
    val tags: List<String> = emptyList(),
    val featured: Boolean = false,
    val published: Boolean = true,
    val coverImage: String? = null,
    val coverCaption: String? = null,
    val sourceUrl: String? = null,
    val author: String = "",
    val date: String = "",
    val readingTime: Int = 3,
)

@Immutable
@Serializable
data class SiteVariableDto(
    val id: String = "",
    val key: String = "",
    val value: String = "",
    val description: String? = null,
    val updatedAt: String = "",
)

@Immutable
@Serializable
data class AdminUserCountDto(
    val edits: Int = 0,
    val sessions: Int = 0,
)

@Immutable
@Serializable
data class AdminUserRowDto(
    val id: String = "",
    val name: String = "",
    val email: String = "",
    val role: String = "CONTRIBUTOR",
    val status: String = "ACTIVE",
    val district: String? = null,
    val emailVerified: String? = null,
    val twoFactorEnabled: Boolean = false,
    val mailRoutingBetaEnabled: Boolean = false,
    val lastLoginAt: String? = null,
    val _count: AdminUserCountDto = AdminUserCountDto(),
)

@Immutable
@Serializable
data class SiteSettingsDto(
    val adsEnabled: Boolean = true,
    val mailRoutingBetaAvailable: Boolean = true,
    val mailRoutingSelfOptIn: Boolean = true,
)

// ===== Offline 66,533 Villages & Nearest Offices Models =====

@Immutable
data class VillageNearestOffice(
    val officeSlug: String,
    val office: PostOfficeRecord?,
    val distanceKm: Double,
    val roleMask: Int, // bit0=nearest, bit1=nearest_delivery, bit2=nearest_main
) {
    val isNearest: Boolean get() = (roleMask and 1) != 0
    val isNearestDelivery: Boolean get() = (roleMask and 2) != 0
    val isNearestMain: Boolean get() = (roleMask and 4) != 0
}

@Immutable
data class PlaceRecord(
    val slug: String,
    val name: String,
    val nameSi: String,
    val nameTa: String,
    val placeType: String,
    val dsDivision: String,
    val district: String,
    val province: String,
    val latitude: Double,
    val longitude: Double,
    val indexable: Boolean,
    val population: Int,
    val gnCode: String,
    val nearestOffices: List<VillageNearestOffice>,
) {
    fun resolveEffectivePrimary(): Triple<VillageNearestOffice?, String, String?> {
        val primary = nearestOffices.firstOrNull() ?: return Triple(null, "", null)
        val office = primary.office
        if (office != null) {
            if (office.postalCode.length == 5) {
                return Triple(primary, office.postalCode, null)
            }
            if (office.controllingCode.length == 5) {
                return Triple(primary, office.controllingCode, office.controllingName)
            }
        }
        val codedFallback = nearestOffices.firstOrNull { (it.office?.postalCode?.length ?: 0) == 5 }
        return Triple(codedFallback ?: primary, codedFallback?.office?.postalCode ?: "", null)
    }
}
