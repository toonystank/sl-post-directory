package com.toonystank.slpostdirectory.data

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Immutable
@Serializable
data class SubOfficeRecord(
    val slug: String = "",
    val name: String = "",
    val postalCode: String = "",
    val shortCode: String = "",
    val delivery: String = "",
    val type: String = "",
)

@Immutable
@Serializable
data class PostOfficeRecord(
    val id: String = "",
    val slug: String = "",
    val name: String = "",
    val postalCode: String = "",
    val shortCode: String = "",
    val type: String = "Post Office",
    val grade: String = "",
    val division: String = "",
    val dpmg: String = "",
    val rmsc: String = "",
    val delivery: String = "",
    val phone: String = "",
    val fax: String = "",
    val operatingHours: String = "",
    val is24Hour: Boolean = false,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val coordPrecision: String = "",
    val controllingSlug: String = "",
    val controllingName: String = "",
    val controllingCode: String = "",
    val controllingShortCode: String = "",
    val controlledOffices: List<SubOfficeRecord> = emptyList(),
)

@Immutable
@Serializable
data class WeightTier(
    val maxWeight: Int,
    val price: Int,
)

@Immutable
@Serializable
data class PostalService(
    val id: String,
    val name: String,
    val shortName: String = "",
    val description: String = "",
    val supportsRegistration: Boolean = false,
    val supportsAr: Boolean = false,
    val supportsInsurance: Boolean = false,
    val flatRate: Boolean = false,
    val tiers: List<WeightTier> = emptyList(),
)

@Immutable
@Serializable
data class EmsZone(
    val id: String,
    val name: String,
    val tiers: List<WeightTier> = emptyList(),
)

@Immutable
@Serializable
data class AirParcelRate(
    val first500g: Int,
    val additional500g: Int,
    val maxWeight: Int? = null,
)

@Immutable
@Serializable
data class SeaParcelRate(
    val first1000g: Int,
    val additional1000g: Int,
    val maxWeight: Int? = null,
)

@Immutable
@Serializable
data class EmsCountry(
    val code: String,
    val name: String,
    val zoneId: String,
    val group: String? = null,
    val emsMaxWeight: Int? = null,
    val maxParcelWeight: Int? = null,
    val emsTiers: List<WeightTier>? = null,
    val airParcelRate: AirParcelRate? = null,
    val seaParcelRate: SeaParcelRate? = null,
    val seaMailAvailable: Boolean? = null,
    val seaMailNote: String? = null,
    val uPacketAvailable: Boolean? = null,
    val uPacketNote: String? = null,
    val tdsAvailable: Boolean? = null,
    val tdsNote: String? = null,
    val suspensionStatus: String? = null,
    val restrictionNote: String? = null,
    val unavailableServices: Map<String, String>? = null,
)

@Immutable
@Serializable
data class ExtraFees(
    val registeredPost: Int = 60,
    val arReceipt: Int = 100,
    val cod: Int = 50,
    val foreignRegisteredPost: Int = 870,
)

@Immutable
@Serializable
data class InternationalServiceMeta(
    val id: String,
    val name: String,
    val shortName: String,
    val transport: String, // "air" | "sea"
    val maxWeight: Int,
    val supportsRegistration: Boolean = false,
    val description: String = "",
)

@Immutable
@Serializable
data class RatesAssetBundle(
    val domesticServices: List<PostalService> = emptyList(),
    val emsZones: List<EmsZone> = emptyList(),
    val emsCountries: List<EmsCountry> = emptyList(),
    val extraFees: ExtraFees = ExtraFees(),
    val internationalServices: List<InternationalServiceMeta> = emptyList(),
)

@Immutable
@Serializable
data class GuideArticle(
    val slug: String = "",
    val title: String = "",
    val excerpt: String = "",
    val date: String = "",
    val readingTime: Int = 3,
    val category: String = "GUIDE",
    val tags: List<String> = emptyList(),
    val featured: Boolean = false,
    val bodyMarkdown: String = "",
    val sourceDomain: String = "lankapost",
    val externalUrl: String = "",
)

@Immutable
@Serializable
data class TrackingStep(
    val label: String = "",
    val detail: String? = null,
    val state: String = "upcoming", // completed | active | upcoming | error
)

@Immutable
@Serializable
data class TrackingEventItem(
    val dateTime: String = "",
    val title: String = "",
    val location: String = "",
    val remarks: String = "",
)

@Immutable
@Serializable
data class TrackingExtraField(
    val key: String = "",
    val label: String = "",
    val value: String = "",
)

@Immutable
@Serializable
data class UnifiedTrackingResult(
    val service: String = "cod", // cod | slp | upu
    val barcode: String = "",
    val statusLabel: String = "",
    val statusCategory: String = "in_transit",
    val acceptingOffice: String? = null,
    val dateAccepted: String? = null,
    val deliveryOffice: String? = null,
    val receivedDate: String? = null,
    val deliveredDate: String? = null,
    val settledOffice: String? = null,
    val settledDate: String? = null,
    val originCountry: String? = null,
    val destinationCountry: String? = null,
    val mailClass: String? = null,
    val deliveryEstimate: String? = null,
    val extraFields: List<TrackingExtraField> = emptyList(),
    val events: List<TrackingEventItem> = emptyList(),
    val steps: List<TrackingStep> = emptyList(),
    val checkedAt: String = "",
)

@Immutable
@Serializable
data class TrackingHistoryEntry(
    val barcode: String,
    val service: String,
    val statusLabel: String,
    val statusCategory: String,
    val checkedAt: String,
    val result: UnifiedTrackingResult,
)

@Immutable
@Serializable
data class UpstreamHealthStatus(
    val codOk: Boolean = true,
    val codSlow: Boolean = false,
    val slpOk: Boolean = true,
    val slpSlow: Boolean = false,
    val upuOk: Boolean = true,
    val upuSlow: Boolean = false,
)
