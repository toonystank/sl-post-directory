package com.toonystank.slpostdirectory.data

import androidx.compose.runtime.Immutable
import java.util.Calendar
import java.util.TimeZone

@Immutable
data class HolidayEntry(
    val dateKey: String, // MM-DD
    val en: String,
    val si: String,
    val ta: String,
) {
    fun localizedName(locale: String): String = when (locale) {
        "si" -> si
        "ta" -> ta
        else -> en
    }
}

@Immutable
data class OfficeStatusResult(
    val status: String, // "open" | "closed" | "counter-only" | "holiday"
    val holidayName: String? = null,
)

@Immutable
data class HolidaySummary(
    val isTodayHoliday: Boolean,
    val todayName: String?,
    val nextHolidayName: String?,
    val nextHolidayDate: String?,
)

/**
 * Sri Lanka Public Holidays & Asia/Colombo (UTC+05:30) operating hours engine
 * ported from src/lib/holidays.ts. Uses a 30-second cached clock snapshot so
 * scrolling 4,036 offices performs zero Calendar/String allocations per row.
 */
object HolidaysEngine {
    private val colomboTz: TimeZone = TimeZone.getTimeZone("Asia/Colombo")

    private val holidays2026 = listOf(
        HolidayEntry("01-14", "Tamil Thai Pongal", "තමිල් තෛපොංගල්", "தமிழ் தைப்பொங்கல்"),
        HolidayEntry("01-15", "Duruthu Full Moon Poya", "දුරුතු පුර පෝය", "துருத்து முழு நிலா பொய"),
        HolidayEntry("02-04", "Independence Day", "නිදහස් දිනය", "சுதந்திர தினம்"),
        HolidayEntry("02-14", "Navam Full Moon Poya", "නවම් පුර පෝය", "நவம் முழு நிலா பொய"),
        HolidayEntry("03-14", "Maha Shivaratri", "මහා ශිවරාත්‍රී", "மகா சிவராத்திரி"),
        HolidayEntry("03-15", "Medin Full Moon Poya", "මැදින් පුර පෝය", "மேதின் முழு நிலா பொய"),
        HolidayEntry("03-31", "Id-Ul-Fitr (Ramazan)", "ඊද්-උල්-ෆිත්ර්", "ரமலான் பெருநாள்"),
        HolidayEntry("04-02", "Good Friday", "මහ සිකුරාදා", "புனித வெள்ளி"),
        HolidayEntry("04-13", "Day prior to Sinhala & Tamil New Year", "අලුත් අවුරුදු පෙර දිනය", "புத்தாண்டு முன்தினம்"),
        HolidayEntry("04-14", "Sinhala & Tamil New Year", "සිංහල හා දෙමළ අලුත් අවුරුද්ද", "சிங்கள, தமிழ் புத்தாண்டு"),
        HolidayEntry("05-01", "May Day", "මැයි දිනය", "மே தினம்"),
        HolidayEntry("05-12", "Vesak Full Moon Poya", "වෙසක් පුර පෝය", "வெசாக் முழு நிலா பொய"),
        HolidayEntry("05-13", "Day after Vesak", "වෙසක් පසු දිනය", "வெசாக் அடுத்த நாள்"),
        HolidayEntry("06-07", "Id-Ul-Alha (Hajj)", "ඊද්-උල්-අල්හා", "ஹஜ் பெருநாள்"),
        HolidayEntry("06-11", "Poson Full Moon Poya", "පොසොන් පුර පෝය", "போசன் முழு நிலா பொய"),
        HolidayEntry("07-07", "Milad-Un-Nabi", "මිලාද්-උන්-නබි", "நபிகள் நாயகம் பிறந்த நாள்"),
        HolidayEntry("07-10", "Esala Full Moon Poya", "ඇසල පුර පෝය", "ஏசல முழு நிலா பொய"),
        HolidayEntry("08-09", "Nikini Full Moon Poya", "නිකිණි පුර පෝය", "நிக்கினி முழு நிலா பொய"),
        HolidayEntry("09-07", "Binara Full Moon Poya", "බිනර පුර පෝය", "பினர முழு நிலா பொய"),
        HolidayEntry("10-07", "Vap Full Moon Poya", "වප් පුර පෝය", "வப் முழு நிலா பொய"),
        HolidayEntry("10-20", "Deepavali", "දීපාවලී", "தீபாவளி"),
        HolidayEntry("11-05", "Il Full Moon Poya", "ඉල් පුර පෝය", "இல் முழு நிலா பொய"),
        HolidayEntry("12-05", "Unduvap Full Moon Poya", "උන්දුවප් පුර පෝය", "உந்துவப் முழு நிலா பொய"),
        HolidayEntry("12-25", "Christmas Day", "නත්තල් දිනය", "கிறிஸ்துமஸ் தினம்"),
    )

    private data class ColomboClockSnapshot(
        val capturedAtMs: Long,
        val dateKey: String,
        val dayOfWeek: Int,
        val minutesOfDay: Int,
        val todayHoliday: HolidayEntry?,
    )

    @Volatile
    private var clockCache: ColomboClockSnapshot? = null

    private fun currentSnapshot(): ColomboClockSnapshot {
        val now = System.currentTimeMillis()
        val cached = clockCache
        if (cached != null && now - cached.capturedAtMs < 30_000L) {
            return cached
        }
        val cal = Calendar.getInstance(colomboTz)
        val m = cal.get(Calendar.MONTH) + 1
        val d = cal.get(Calendar.DAY_OF_MONTH)
        val key = "${if (m < 10) "0" else ""}$m-${if (d < 10) "0" else ""}$d"
        val snap = ColomboClockSnapshot(
            capturedAtMs = now,
            dateKey = key,
            dayOfWeek = cal.get(Calendar.DAY_OF_WEEK),
            minutesOfDay = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE),
            todayHoliday = holidays2026.firstOrNull { it.dateKey == key },
        )
        clockCache = snap
        return snap
    }

    fun getUpcomingHoliday(locale: String): HolidaySummary {
        val snap = currentSnapshot()
        val next = holidays2026.firstOrNull { it.dateKey > snap.dateKey } ?: holidays2026.firstOrNull()
        return HolidaySummary(
            isTodayHoliday = snap.todayHoliday != null,
            todayName = snap.todayHoliday?.localizedName(locale),
            nextHolidayName = next?.localizedName(locale),
            nextHolidayDate = next?.dateKey,
        )
    }

    fun getOfficeStatus(office: PostOfficeRecord, locale: String): OfficeStatusResult {
        if (office.is24Hour || office.operatingHours.contains("24 hour", ignoreCase = true)) {
            return OfficeStatusResult(status = "open")
        }

        val snap = currentSnapshot()
        snap.todayHoliday?.let { holiday ->
            return OfficeStatusResult(status = "holiday", holidayName = holiday.localizedName(locale))
        }

        val dow = snap.dayOfWeek
        val mins = snap.minutesOfDay
        val isSub = office.type.contains("sub", ignoreCase = true)

        if (dow == Calendar.SUNDAY) {
            val openSun = office.operatingHours.contains("sun", ignoreCase = true) ||
                office.operatingHours.contains("daily", ignoreCase = true)
            return if (openSun && mins in (8 * 60 + 30)..(16 * 60)) {
                OfficeStatusResult("open")
            } else {
                OfficeStatusResult("closed")
            }
        }

        if (dow == Calendar.SATURDAY) {
            val isExtended = office.operatingHours.contains("7:00 AM", ignoreCase = true) &&
                office.operatingHours.contains("8:00 PM", ignoreCase = true)
            if (isExtended) {
                return if (mins in (7 * 60)..(20 * 60)) OfficeStatusResult("open") else OfficeStatusResult("closed")
            }
            val closeMin = if (isSub) 12 * 60 + 30 else 13 * 60
            return if (mins in (8 * 60 + 30)..closeMin) {
                OfficeStatusResult("counter-only")
            } else {
                OfficeStatusResult("closed")
            }
        }

        // Weekdays Mon-Fri
        val isExtended = office.operatingHours.contains("7:00 AM", ignoreCase = true) &&
            office.operatingHours.contains("8:00 PM", ignoreCase = true)
        val openMin = if (isExtended) 7 * 60 else 8 * 60 + 30
        val closeMin = when {
            isExtended -> 20 * 60
            isSub -> 16 * 60
            else -> 16 * 60 + 30
        }
        return if (mins in openMin..closeMin) OfficeStatusResult("open") else OfficeStatusResult("closed")
    }
}
