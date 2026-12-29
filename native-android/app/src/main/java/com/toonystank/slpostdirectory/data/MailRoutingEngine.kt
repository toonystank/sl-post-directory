package com.toonystank.slpostdirectory.data

import androidx.compose.runtime.Immutable

@Immutable
data class SortingHubSpec(
    val id: String,
    val name: String,
    val code: String,
    val region: String,
    val kind: String, // CME | RMSC | TPO
)

@Immutable
data class PostalPrefixZone(
    val prefix: String,
    val region: String,
    val hub: String,
)

@Immutable
data class RouteHop(
    val label: String,
    val code: String,
    val role: String,
    val slug: String? = null,
)

@Immutable
data class MailRoutePlan(
    val scope: String, // SAME_OFFICE | SAME_CONTROLLING | SAME_HUB | CROSS_REGION | INBOUND_ONLY
    val scopeLabel: String,
    val origin: PostOfficeRecord?,
    val destination: PostOfficeRecord,
    val bagLabel: String,
    val destinationCode: String,
    val hops: List<RouteHop>,
    val warning: String? = null,
    val duplicateNote: String? = null,
)

@Immutable
data class SortingQuizQuestion(
    val prompt: String,
    val badge: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String,
)

/**
 * Native Kotlin port of Sri Lanka Post Mail Routing Hub (src/lib/mail-routing.ts):
 * 14 CME/RMSC/TPO Sorting Hubs, 27 Prefix Zones (00xxx–91xxx), Bag Label & Hop Planner,
 * and Staff Sorting Practice Quiz.
 */
object MailRoutingEngine {
    val SORTING_HUBS = listOf(
        SortingHubSpec("cme", "Central Mail Exchange (Colombo)", "01000", "National & Western", "CME"),
        SortingHubSpec("kandy", "Kandy RMSC", "20000", "Central Province", "RMSC"),
        SortingHubSpec("galle", "Galle RMSC", "80000", "Southern Province", "RMSC"),
        SortingHubSpec("matara", "Matara RMSC", "81000", "Deep South", "RMSC"),
        SortingHubSpec("kurunegala", "Kurunegala RMSC", "60000", "North Western", "RMSC"),
        SortingHubSpec("anuradhapura", "Anuradhapura RMSC", "50000", "North Central", "RMSC"),
        SortingHubSpec("jaffna", "Jaffna RMSC", "40000", "Northern Province", "RMSC"),
        SortingHubSpec("vavuniya", "Vavuniya RMSC", "43000", "Vanni / North", "RMSC"),
        SortingHubSpec("batticaloa", "Batticaloa RMSC", "30000", "Eastern Province", "RMSC"),
        SortingHubSpec("trincomalee", "Trincomalee RMSC", "31000", "Trincomalee / East", "RMSC"),
        SortingHubSpec("badulla", "Badulla RMSC", "90000", "Uva Province", "RMSC"),
        SortingHubSpec("ratnapura", "Ratnapura RMSC", "70000", "Sabaragamuwa", "RMSC"),
        SortingHubSpec("gampaha", "Gampaha / Negombo Hub", "11000", "Gampaha District", "RMSC"),
        SortingHubSpec("kalutara", "Kalutara Hub", "12000", "Kalutara District", "TPO"),
    )

    val POSTAL_PREFIX_ZONES = listOf(
        PostalPrefixZone("00", "Colombo 01–09 (City Core)", "Central Mail Exchange (01000)"),
        PostalPrefixZone("01", "Colombo 10–15 & CME", "Central Mail Exchange (01000)"),
        PostalPrefixZone("10", "Colombo Suburbs (Dehiwala–Homagama)", "Central Mail Exchange (01000)"),
        PostalPrefixZone("11", "Gampaha & Negombo", "Gampaha / CME"),
        PostalPrefixZone("12", "Kalutara District", "Kalutara / CME"),
        PostalPrefixZone("20", "Kandy District", "Kandy RMSC (20000)"),
        PostalPrefixZone("21", "Matale District", "Kandy RMSC (20000)"),
        PostalPrefixZone("22", "Nuwara Eliya District", "Kandy RMSC (20000)"),
        PostalPrefixZone("30", "Batticaloa District", "Batticaloa RMSC (30000)"),
        PostalPrefixZone("31", "Trincomalee District", "Trincomalee RMSC (31000)"),
        PostalPrefixZone("32", "Ampara District", "Batticaloa RMSC (30000)"),
        PostalPrefixZone("40", "Jaffna District", "Jaffna RMSC (40000)"),
        PostalPrefixZone("41", "Mannar District", "Vavuniya / Jaffna RMSC"),
        PostalPrefixZone("42", "Mullaitivu & Kilinochchi", "Vavuniya / Jaffna RMSC"),
        PostalPrefixZone("43", "Vavuniya District", "Vavuniya RMSC (43000)"),
        PostalPrefixZone("50", "Anuradhapura District", "Anuradhapura RMSC (50000)"),
        PostalPrefixZone("51", "Polonnaruwa District", "Anuradhapura RMSC (50000)"),
        PostalPrefixZone("60", "Kurunegala District", "Kurunegala RMSC (60000)"),
        PostalPrefixZone("61", "Puttalam & Chilaw", "Kurunegala RMSC (60000)"),
        PostalPrefixZone("70", "Ratnapura District", "Ratnapura RMSC (70000)"),
        PostalPrefixZone("71", "Kegalle District", "Ratnapura / Kandy RMSC"),
        PostalPrefixZone("80", "Galle District", "Galle RMSC (80000)"),
        PostalPrefixZone("81", "Matara District", "Matara RMSC (81000)"),
        PostalPrefixZone("82", "Hambantota District", "Matara RMSC (81000)"),
        PostalPrefixZone("90", "Badulla District", "Badulla RMSC (90000)"),
        PostalPrefixZone("91", "Monaragala District", "Badulla RMSC (90000)"),
    )

    fun lookupPrefixZone(code: String): PostalPrefixZone? {
        val digits = code.filter { it.isDigit() }
        if (digits.length < 2) return null
        val p = digits.take(2)
        return POSTAL_PREFIX_ZONES.firstOrNull { it.prefix == p }
    }

    fun resolveHubName(office: PostOfficeRecord): String {
        if (office.rmsc.isNotBlank()) return office.rmsc
        val code = office.postalCode.ifBlank { office.controllingCode }
        return lookupPrefixZone(code)?.hub ?: "Central Mail Exchange (01000)"
    }

    fun computeMailRoute(
        origin: PostOfficeRecord?,
        destination: PostOfficeRecord,
        allOffices: List<PostOfficeRecord> = emptyList(),
    ): MailRoutePlan {
        val destCode = destination.postalCode.ifBlank { destination.controllingCode }.ifBlank { "—" }
        val destHub = resolveHubName(destination)
        val isNonDelivery = destination.delivery.contains("non", ignoreCase = true) ||
            destination.delivery.equals("no", ignoreCase = true)
        val warning = if (isNonDelivery && destination.controllingName.isNotBlank()) {
            "Non-Delivery office — door delivery is handled via ${destination.controllingName} (${destination.controllingCode.ifBlank { "Main PO" }})."
        } else null

        val duplicates = if (allOffices.isNotEmpty()) {
            allOffices.count { it.name.equals(destination.name, ignoreCase = true) && it.slug != destination.slug }
        } else 0
        val dupNote = if (duplicates > 0) {
            "Caution: $duplicates other office(s) share the name \"${destination.name}\". Verify postcode $destCode (${destination.division})."
        } else null

        if (origin == null) {
            val hops = buildList {
                add(RouteHop("Central Mail Exchange", "01000", "National Hub"))
                if (!destHub.contains("Central Mail Exchange", ignoreCase = true)) {
                    add(RouteHop(destHub, "", "Regional Sorting Hub"))
                }
                if (destination.controllingName.isNotBlank() && destination.controllingSlug != destination.slug) {
                    add(RouteHop(destination.controllingName, destination.controllingCode, "Controlling Office", destination.controllingSlug))
                }
                add(RouteHop(destination.name, destCode, "Destination", destination.slug))
            }
            val bag = buildBagLabel(destination, destCode, destHub)
            return MailRoutePlan("INBOUND_ONLY", "Inbound Mail Chain", null, destination, bag, destCode, hops, warning, dupNote)
        }

        if (origin.slug == destination.slug) {
            val hops = listOf(RouteHop(destination.name, destCode, "Local Counter / Delivery Beat", destination.slug))
            return MailRoutePlan("SAME_OFFICE", "Local Delivery (Same Office)", origin, destination, "LOCAL BEAT · ${destination.name.uppercase()} ($destCode)", destCode, hops, warning, dupNote)
        }

        val originCtrl = origin.controllingSlug.ifBlank { origin.slug }
        val destCtrl = destination.controllingSlug.ifBlank { destination.slug }
        if (originCtrl == destCtrl) {
            val hops = buildList {
                add(RouteHop(origin.name, origin.postalCode.ifBlank { origin.controllingCode }, "Origin", origin.slug))
                if (origin.slug != originCtrl && destination.slug != destCtrl) {
                    add(RouteHop(origin.controllingName.ifBlank { destination.controllingName }, origin.controllingCode.ifBlank { destination.controllingCode }, "Controlling Office", originCtrl))
                }
                add(RouteHop(destination.name, destCode, "Destination", destination.slug))
            }
            return MailRoutePlan(
                "SAME_CONTROLLING",
                "Same Controlling Beat (Direct Local Bag)",
                origin,
                destination,
                "DIRECT BAG · ${destination.name.uppercase()} ($destCode)",
                destCode,
                hops,
                warning,
                dupNote,
            )
        }

        val originHub = resolveHubName(origin)
        if (originHub.equals(destHub, ignoreCase = true)) {
            val hops = buildList {
                add(RouteHop(origin.name, origin.postalCode.ifBlank { origin.controllingCode }, "Origin", origin.slug))
                add(RouteHop(originHub, "", "Regional Sorting Hub (Direct)"))
                if (destination.controllingName.isNotBlank() && destination.controllingSlug != destination.slug) {
                    add(RouteHop(destination.controllingName, destination.controllingCode, "Controlling Office", destination.controllingSlug))
                }
                add(RouteHop(destination.name, destCode, "Destination", destination.slug))
            }
            return MailRoutePlan(
                "SAME_HUB",
                "Same RMSC Hub (Regional Shortcut)",
                origin,
                destination,
                "RMSC BAG · ${originHub.uppercase()} → ${destination.name.uppercase()} ($destCode)",
                destCode,
                hops,
                warning,
                dupNote,
            )
        }

        val hops = buildList {
            add(RouteHop(origin.name, origin.postalCode.ifBlank { origin.controllingCode }, "Origin", origin.slug))
            if (!originHub.contains("Central Mail Exchange", ignoreCase = true)) {
                add(RouteHop(originHub, "", "Origin RMSC"))
            }
            add(RouteHop("Central Mail Exchange (Colombo)", "01000", "National Transit Hub"))
            if (!destHub.contains("Central Mail Exchange", ignoreCase = true)) {
                add(RouteHop(destHub, "", "Destination RMSC"))
            }
            if (destination.controllingName.isNotBlank() && destination.controllingSlug != destination.slug) {
                add(RouteHop(destination.controllingName, destination.controllingCode, "Controlling Office", destination.controllingSlug))
            }
            add(RouteHop(destination.name, destCode, "Destination", destination.slug))
        }
        return MailRoutePlan(
            "CROSS_REGION",
            "Cross-Region Trunk Route (via CME)",
            origin,
            destination,
            buildBagLabel(destination, destCode, destHub),
            destCode,
            hops,
            warning,
            dupNote,
        )
    }

    private fun buildBagLabel(dest: PostOfficeRecord, destCode: String, destHub: String): String {
        val shortTag = if (dest.shortCode.isNotBlank()) " [${dest.shortCode}]" else ""
        val viaPart = if (dest.controllingName.isNotBlank() && dest.controllingSlug != dest.slug) {
            " VIA ${dest.controllingName.uppercase()}"
        } else ""
        return "BAG TO: ${dest.name.uppercase()}$shortTag ($destCode)$viaPart · HUB: ${destHub.uppercase()}"
    }

    fun generateSortingQuiz(offices: List<PostOfficeRecord>, count: Int = 5): List<SortingQuizQuestion> {
        val coded = offices.filter { it.postalCode.length == 5 && it.division.isNotBlank() }.shuffled()
        if (coded.size < 8) return emptyList()
        val questions = mutableListOf<SortingQuizQuestion>()
        for (i in 0 until minOf(count, coded.size / 4)) {
            val target = coded[i]
            val distractors = coded.filter { it.slug != target.slug && it.postalCode != target.postalCode }.take(3)
            if (distractors.size < 3) break
            if (i % 2 == 0) {
                val opts = (listOf(target.postalCode) + distractors.map { it.postalCode }).shuffled()
                questions.add(
                    SortingQuizQuestion(
                        prompt = "What is the 5-digit postal code for ${target.name} (${target.division})?",
                        badge = "POSTCODE SORT",
                        options = opts,
                        correctIndex = opts.indexOf(target.postalCode),
                        explanation = "${target.name} uses postcode ${target.postalCode} under ${resolveHubName(target)}.",
                    )
                )
            } else {
                val correctHub = resolveHubName(target)
                val otherHubs = POSTAL_PREFIX_ZONES.map { it.hub }.distinct().filterNot { it == correctHub }.shuffled().take(3)
                val opts = (listOf(correctHub) + otherHubs).shuffled()
                questions.add(
                    SortingQuizQuestion(
                        prompt = "Which sorting hub handles mail bound for ${target.name} (${target.postalCode})?",
                        badge = "RMSC HUB",
                        options = opts,
                        correctIndex = opts.indexOf(correctHub),
                        explanation = "Prefix ${target.postalCode.take(2)}xxx routes via $correctHub.",
                    )
                )
            }
        }
        return questions
    }
}
