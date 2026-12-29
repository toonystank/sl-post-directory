package com.toonystank.slpostdirectory.data

import android.content.Context
import android.content.SharedPreferences
import com.toonystank.slpostdirectory.BuildConfig
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class AppPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("lanka_post_native_prefs", Context.MODE_PRIVATE)

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun getThemeMode(): String = prefs.getString(KEY_THEME, "system") ?: "system"
    fun setThemeMode(mode: String) = prefs.edit().putString(KEY_THEME, mode).apply()

    fun getLocale(): String = prefs.getString(KEY_LOCALE, "en") ?: "en"
    fun setLocale(locale: String) = prefs.edit().putString(KEY_LOCALE, locale).apply()

    fun getCurrency(): String = prefs.getString(KEY_CURRENCY, "LKR") ?: "LKR"
    fun setCurrency(currency: String) = prefs.edit().putString(KEY_CURRENCY, currency).apply()

    fun getLkrPerUsd(): Double =
        prefs.getFloat(KEY_LKR_PER_USD, DEFAULT_LKR_PER_USD).toDouble().coerceIn(100.0, 2000.0)

    fun setLkrPerUsd(rate: Double) {
        prefs.edit()
            .putFloat(KEY_LKR_PER_USD, rate.toFloat())
            .putLong(KEY_LKR_PER_USD_TS, System.currentTimeMillis())
            .apply()
    }

    fun isExchangeRateFresh(ttlMs: Long = 6 * 60 * 60_000L): Boolean {
        val ts = prefs.getLong(KEY_LKR_PER_USD_TS, 0L)
        return ts > 0L && (System.currentTimeMillis() - ts) < ttlMs
    }

    fun getDefaultApiBaseUrl(): String = BuildConfig.API_BASE_URL.trim().trimEnd('/')

    fun getApiBaseUrl(): String {
        val saved = prefs.getString(KEY_API_BASE_URL, null)?.trim()?.trimEnd('/')
        return if (!saved.isNullOrBlank() && (saved.startsWith("https://") || saved.startsWith("http://"))) {
            saved
        } else {
            getDefaultApiBaseUrl()
        }
    }

    fun setApiBaseUrl(rawUrl: String): String {
        val cleaned = rawUrl.trim().trimEnd('/')
        val valid = when {
            cleaned.isBlank() -> getDefaultApiBaseUrl()
            cleaned.startsWith("https://") || cleaned.startsWith("http://") -> cleaned
            else -> "https://$cleaned"
        }
        prefs.edit().putString(KEY_API_BASE_URL, valid).apply()
        return valid
    }

    fun resetApiBaseUrl(): String {
        prefs.edit().remove(KEY_API_BASE_URL).apply()
        return getDefaultApiBaseUrl()
    }

    fun getOfficeIndexEtag(): String? = prefs.getString(KEY_OFFICE_ETAG, null)
    fun setOfficeIndexSync(etag: String?, count: Int) {
        prefs.edit()
            .putString(KEY_OFFICE_ETAG, etag)
            .putInt(KEY_OFFICE_SYNC_COUNT, count)
            .putLong(KEY_OFFICE_SYNC_TS, System.currentTimeMillis())
            .apply()
    }
    fun getLastOfficeSyncTime(): Long = prefs.getLong(KEY_OFFICE_SYNC_TS, 0L)

    fun getCachedRateConfigJson(): String? = prefs.getString(KEY_RATE_CONFIG_JSON, null)
    fun setCachedRateConfigJson(raw: String) {
        prefs.edit()
            .putString(KEY_RATE_CONFIG_JSON, raw)
            .putLong(KEY_RATE_CONFIG_TS, System.currentTimeMillis())
            .apply()
    }

    fun getCachedNewsJson(locale: String): String? = prefs.getString("${KEY_NEWS_JSON_PREFIX}_$locale", null)
    fun setCachedNewsJson(locale: String, raw: String) {
        prefs.edit()
            .putString("${KEY_NEWS_JSON_PREFIX}_$locale", raw)
            .apply()
    }

    fun getStaffStation(): StaffStationDto? {
        val raw = prefs.getString(KEY_STAFF_STATION, null) ?: return null
        return runCatching { json.decodeFromString<StaffStationDto>(raw) }.getOrNull()
    }

    fun setStaffStation(station: StaffStationDto?) {
        if (station == null) {
            prefs.edit().remove(KEY_STAFF_STATION).apply()
        } else {
            runCatching {
                prefs.edit().putString(KEY_STAFF_STATION, json.encodeToString(station)).apply()
            }
        }
    }

    fun getTrackingHistory(): List<TrackingHistoryEntry> {
        val raw = prefs.getString(KEY_TRACKING_HISTORY, null) ?: return emptyList()
        return runCatching {
            json.decodeFromString<List<TrackingHistoryEntry>>(raw)
        }.getOrDefault(emptyList())
    }

    fun saveTrackingHistory(entries: List<TrackingHistoryEntry>) {
        val trimmed = entries.take(10)
        runCatching {
            prefs.edit().putString(KEY_TRACKING_HISTORY, json.encodeToString(trimmed)).apply()
        }
    }

    fun getSearchHistory(): List<String> {
        val raw = prefs.getString(KEY_SEARCH_HISTORY, null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<String>>(raw) }.getOrDefault(emptyList())
    }

    fun addSearchHistory(term: String): List<String> {
        val clean = term.trim()
        if (clean.isEmpty()) return getSearchHistory()
        val updated = (listOf(clean) + getSearchHistory().filterNot { it.equals(clean, ignoreCase = true) }).take(6)
        runCatching { prefs.edit().putString(KEY_SEARCH_HISTORY, json.encodeToString(updated)).apply() }
        return updated
    }

    fun removeSearchHistory(term: String): List<String> {
        val updated = getSearchHistory().filterNot { it.equals(term, ignoreCase = true) }
        runCatching { prefs.edit().putString(KEY_SEARCH_HISTORY, json.encodeToString(updated)).apply() }
        return updated
    }

    companion object {
        const val DEFAULT_LKR_PER_USD = 333.0f
        private const val KEY_THEME = "theme_mode"
        private const val KEY_LOCALE = "locale"
        private const val KEY_CURRENCY = "currency"
        private const val KEY_LKR_PER_USD = "lkr_per_usd"
        private const val KEY_LKR_PER_USD_TS = "lkr_per_usd_ts"
        private const val KEY_API_BASE_URL = "api_base_url"
        private const val KEY_OFFICE_ETAG = "office_index_etag"
        private const val KEY_OFFICE_SYNC_COUNT = "office_sync_count"
        private const val KEY_OFFICE_SYNC_TS = "office_sync_ts"
        private const val KEY_RATE_CONFIG_JSON = "rate_config_vars_v1"
        private const val KEY_RATE_CONFIG_TS = "rate_config_ts_v1"
        private const val KEY_NEWS_JSON_PREFIX = "news_cache_v1"
        private const val KEY_STAFF_STATION = "staff_station_v1"
        private const val KEY_TRACKING_HISTORY = "tracking_history_v1"
        private const val KEY_SEARCH_HISTORY = "search_history_v1"
    }
}
