package com.toonystank.slpostdirectory.data

import androidx.compose.runtime.Immutable
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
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

@Immutable
data class TimeWindow(
    val openMinutes: Int,
    val closeMinutes: Int,
)

@Immutable
data class ParsedOperatingHours(
    val is24Hour: Boolean,
    val weekday: TimeWindow?,
    val saturday: TimeWindow?,
    val sunday: TimeWindow?,
    val saturdayCounterOnly: Boolean,
    val summary: String,
)

/**
 * Exact parity port of src/lib/holidays.ts — evaluates Sri Lanka Public Holidays & per-office
 * operating hours strictly in Asia/Colombo (UTC+05:30) with holiday-first precedence,
 * dynamic time-range parsing, and accurate Sub Post Office defaults.
 */
object HolidaysEngine {
    private val colomboTz: TimeZone = TimeZone.getTimeZone("Asia/Colombo")
    private val timeTokenRegex = Regex("""^(\d{1,2})(?::(\d{2}))?\s*(AM|PM)?$""", RegexOption.IGNORE_CASE)
    private val rangeRegex = Regex("""(\d{1,2}(?::\d{2})?\s*(?:AM|PM)?)\s*[–\-to]+\s*(\d{1,2}(?::\d{2})?\s*(?:AM|PM)?)""", RegexOption.IGNORE_CASE)
    private val regex24h = Regex("""\b24\s*hours?\b""", RegexOption.IGNORE_CASE)
    private val regexMonSun = Regex("""mon\s*[–\-]\s*sun|daily|everyday""", RegexOption.IGNORE_CASE)
    private val regexMonSat = Regex("""mon\s*[–\-]\s*sat""", RegexOption.IGNORE_CASE)
    private val regexSatSun = Regex("""sat\s*[–\-]\s*sun|weekend""", RegexOption.IGNORE_CASE)
    private val regexWeekday = Regex("""\bmon|weekday|tue|wed|thu|fri""", RegexOption.IGNORE_CASE)
    private val regexWeekdaysOnly = Regex("""weekdays?\s*only""", RegexOption.IGNORE_CASE)

    private val holidays2026 = listOf(
        HolidayEntry("01-14", "Tamil Thai Pongal", "තමිල් තෛපොංගල්", "தமிழ் தைப்பொங்கல்"),
        HolidayEntry("01-15", "Duruthu Full Moon Poya", "දුරුතු පුර පෝය", "துருத்து முழு நிலா பொய"),
        HolidayEntry("02-04", "Independence Day", "නිදහස් දිනය", "சுதந்திர தினம்"),
        HolidayEntry("02-14", "Navam Full Moon Poya", "නවම් පුර පෝය", "நவம் முழு நிலா பொய"),
        HolidayEntry("03-14", "Maha Shivaratri", "මහා ශිවරාත්‍රී", "மகா சிவராத்திரி"),
        HolidayEntry("03-15", "Medin Full Moon Poya", "මැදින් පුර පෝය", "மேதின் முழு நிலா பொய"),
        HolidayEntry("03-31", "Id-Ul-Fitr (Ramazan)", "ඊද්-උල්-ෆිත්ර්", "ரமலான் பெருநாள்"),
        HolidayEntry("04-02", "Good Friday", "මහ සිකුරාදා", "புனித வெள்ளி"),
        HolidayEntry("04-13", "Day prior to Sinhala & Tamil New Year", "සිංහල හා දෙමළ අලුත් අවුරුදු පෙර දිනය", "சிங்கள, தமிழ் புத்தாண்டு முன்தினம்"),
        HolidayEntry("04-14", "Sinhala & Tamil New Year", "සිංහල හා දෙමළ අලුත් අවුරුද්ද", "சிங்கள, தமிழ் புத்தாண்டு"),
        HolidayEntry("04-14", "Bak Full Moon Poya", "බක් පුර පෝය", "பக் முழு நிலா பொய"),
        HolidayEntry("05-01", "May Day", "මැයි දිනය", "மே தினம்"),
        HolidayEntry("05-12", "Vesak Full Moon Poya", "වෙසක් පුර පෝය", "வெசாக் முழு நிலா பொய"),
        HolidayEntry("05-13", "Day after Vesak", "වෙසක් පුර පෝයට පසු දිනය", "வெசாக் அடுத்த நாள்"),
        HolidayEntry("06-07", "Id-Ul-Alha (Hajj)", "ඊද්-උල්-අල්හා", "ஹஜ் பெருநாள்"),
        HolidayEntry("06-11", "Poson Full Moon Poya", "පොසොන් පුර පෝය", "போசன் முழு நிலா பொய"),
        HolidayEntry("07-07", "Milad-Un-Nabi (Prophet's Birthday)", "මිලාද්-උන්-නබි", "நபிகள் நாயகம் பிறந்த நாள்"),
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
        val year: Int,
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
            year = cal.get(Calendar.YEAR),
            dateKey = key,
            dayOfWeek = cal.get(Calendar.DAY_OF_WEEK),
            minutesOfDay = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE),
            todayHoliday = holidays2026.firstOrNull { it.dateKey == key },
        )
        clockCache = snap
        return snap
    }

    private fun formatDateKey(dateKey: String, locale: String): String {
        val parts = dateKey.split("-")
        val month = parts.getOrNull(0)?.toIntOrNull() ?: return dateKey
        val day = parts.getOrNull(1)?.toIntOrNull() ?: return dateKey
        val cal = Calendar.getInstance(colomboTz).apply {
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, day)
        }
        val loc = when (locale) {
            "si" -> Locale("si", "LK")
            "ta" -> Locale("ta", "LK")
            else -> Locale.US
        }
        return runCatching {
            SimpleDateFormat("MMM d", loc).apply { timeZone = colomboTz }.format(cal.time)
        }.getOrDefault(dateKey)
    }

    fun getUpcomingHoliday(locale: String): HolidaySummary {
        val snap = currentSnapshot()
        val next = holidays2026.firstOrNull { it.dateKey > snap.dateKey } ?: holidays2026.firstOrNull()
        return HolidaySummary(
            isTodayHoliday = snap.todayHoliday != null,
            todayName = snap.todayHoliday?.localizedName(locale),
            nextHolidayName = next?.localizedName(locale),
            nextHolidayDate = next?.let { formatDateKey(it.dateKey, locale) },
        )
    }

    private fun parseTimeToken(raw: String): Int? {
        val m = timeTokenRegex.matchEntire(raw.trim()) ?: return null
        var hour = m.groupValues[1].toIntOrNull() ?: return null
        val minute = m.groupValues[2].toIntOrNull() ?: 0
        val ampm = m.groupValues[3].uppercase(Locale.US)
        if (ampm == "PM" && hour < 12) hour += 12
        if (ampm == "AM" && hour == 12) hour = 0
        if (hour !in 0..23 || minute !in 0..59) return null
        return hour * 60 + minute
    }

    private fun parseRangeSegment(segment: String): TimeWindow? {
        val m = rangeRegex.find(segment) ?: return null
        val start = parseTimeToken(m.groupValues[1]) ?: return null
        val end = parseTimeToken(m.groupValues[2]) ?: return null
        if (end <= start) return null
        return TimeWindow(start, end)
    }

    fun parseOperatingHours(
        hoursStr: String?,
        is24Hour: Boolean = false,
        officeType: String? = null,
    ): ParsedOperatingHours {
        val raw = hoursStr?.trim().orEmpty()
        if (is24Hour || regex24h.containsMatchIn(raw)) {
            val w = TimeWindow(0, 24 * 60 - 1)
            return ParsedOperatingHours(true, w, w, w, false, raw.ifBlank { "Open 24 Hours" })
        }

        val isSub = officeType?.contains("sub", ignoreCase = true) == true
        val defaultWeekday = if (isSub) TimeWindow(8 * 60 + 30, 16 * 60) else TimeWindow(8 * 60 + 30, 16 * 60 + 30)
        val defaultSaturday = if (isSub) TimeWindow(8 * 60 + 30, 12 * 60 + 30) else TimeWindow(8 * 60 + 30, 13 * 60)

        if (raw.isBlank()) {
            return ParsedOperatingHours(
                is24Hour = false,
                weekday = defaultWeekday,
                saturday = defaultSaturday,
                sunday = null,
                saturdayCounterOnly = true,
                summary = if (isSub) {
                    "Mon–Fri 8:30 AM – 4:00 PM · Sat 8:30 AM – 12:30 PM"
                } else {
                    "Mon–Fri 8:30 AM – 4:30 PM · Sat 8:30 AM – 1:00 PM"
                },
            )
        }

        var weekday: TimeWindow? = null
        var saturday: TimeWindow? = null
        var sunday: TimeWindow? = null
        var saturdayCounterOnly = true

        val segments = raw.split('·', '|', ';').map { it.trim() }.filter { it.isNotEmpty() }
        for (seg in segments) {
            val win = parseRangeSegment(seg) ?: continue
            when {
                regexMonSun.containsMatchIn(seg) -> {
                    weekday = win; saturday = win; sunday = win; saturdayCounterOnly = false
                }
                regexMonSat.containsMatchIn(seg) -> {
                    weekday = win; saturday = win; saturdayCounterOnly = false
                }
                regexSatSun.containsMatchIn(seg) -> {
                    saturday = win; sunday = win; saturdayCounterOnly = false
                }
                regexWeekday.containsMatchIn(seg) -> weekday = win
                seg.contains("sat", ignoreCase = true) -> saturday = win
                seg.contains("sun", ignoreCase = true) -> sunday = win
                weekday == null -> weekday = win
            }
        }

        if (weekday == null) weekday = parseRangeSegment(raw) ?: defaultWeekday
        if (saturday == null && !regexWeekdaysOnly.containsMatchIn(raw)) saturday = defaultSaturday

        return ParsedOperatingHours(
            is24Hour = false,
            weekday = weekday,
            saturday = saturday,
            sunday = sunday,
            saturdayCounterOnly = saturdayCounterOnly,
            summary = raw,
        )
    }

    fun formatDefaultSchedule(office: PostOfficeRecord): String =
        parseOperatingHours(office.operatingHours, office.is24Hour, office.type).summary

    fun getOfficeStatus(office: PostOfficeRecord, locale: String): OfficeStatusResult {
        val snap = currentSnapshot()

        // Match Web holidays.ts precedence: public holidays apply first
        snap.todayHoliday?.let { holiday ->
            return OfficeStatusResult(status = "holiday", holidayName = holiday.localizedName(locale))
        }

        val parsed = parseOperatingHours(office.operatingHours, office.is24Hour, office.type)
        if (parsed.is24Hour) {
            return OfficeStatusResult(status = "open")
        }

        val mins = snap.minutesOfDay
        return when (snap.dayOfWeek) {
            Calendar.SUNDAY -> {
                val sun = parsed.sunday
                if (sun != null && mins >= sun.openMinutes && mins < sun.closeMinutes) {
                    OfficeStatusResult("open")
                } else OfficeStatusResult("closed")
            }
            Calendar.SATURDAY -> {
                val sat = parsed.saturday
                if (sat != null && mins >= sat.openMinutes && mins < sat.closeMinutes) {
                    OfficeStatusResult(if (parsed.saturdayCounterOnly) "counter-only" else "open")
                } else OfficeStatusResult("closed")
            }
            else -> {
                val wk = parsed.weekday
                if (wk != null && mins >= wk.openMinutes && mins < wk.closeMinutes) {
                    OfficeStatusResult("open")
                } else OfficeStatusResult("closed")
            }
        }
    }
}
