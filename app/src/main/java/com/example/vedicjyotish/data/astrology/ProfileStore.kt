package com.example.vedicjyotish.data.astrology

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.util.UUID

data class SavedBirthProfile(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val date: String, // DD/MM/YYYY
    val time: String, // HH:MM
    val city: String,
    val lat: Double,
    val lon: Double,
    val timezoneOffsetHours: Double
) {
    fun toBirthInput(): OfflineBirthInput = OfflineBirthInput(
        date = date,
        time = time,
        city = city,
        lat = lat,
        lon = lon,
        timezoneOffsetHours = timezoneOffsetHours
    )
}

object ProfileStore {
    private const val PREFS_NAME = "vedic_offline_prefs"
    private const val KEY_PROFILES = "saved_profiles"
    private const val KEY_ACTIVE_PROFILE_ID = "active_profile_id"
    private const val KEY_AYANAMSA = "pref_ayanamsa"
    private const val KEY_NODE_TYPE = "pref_node_type"
    private const val KEY_DASHA_YEAR = "pref_dasha_year"
    private const val KEY_DASHA_START = "pref_dasha_start"
    private const val KEY_D2_METHOD = "pref_d2_method"
    private const val KEY_RISE_SET_MODE = "pref_rise_set_mode"
    private const val KEY_CHART_STYLE = "pref_chart_style"
    private const val KEY_CLOCK_CITY = "birth_city"
    private const val KEY_CLOCK_LAT = "birth_lat"
    private const val KEY_CLOCK_LON = "birth_lon"
    private const val KEY_CLOCK_TZ = "birth_tz"
    private const val KEY_ONBOARDING_DONE = "pref_onboarding_done"
    private const val KEY_FONT_SCALE_MODE = "pref_font_scale_mode"
    private const val KEY_CALENDAR_TRADITION = "pref_calendar_tradition"
    private const val KEY_RECENT_CITIES = "pref_recent_cities"
    private const val KEY_LAST_VERSION_CODE = "pref_last_version_code"

    data class RecentCity(
        val name: String,
        val lat: Double,
        val lon: Double,
        val tz: Double
    )

    private val gson = Gson()

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadProfiles(context: Context): List<SavedBirthProfile> {
        val raw = prefs(context).getString(KEY_PROFILES, null)
        if (raw.isNullOrBlank()) {
            val defaultProfile = SavedBirthProfile(
                id = "default-ujjain",
                name = "Sample Chart (Ujjain)",
                date = "01/01/1990",
                time = "12:34",
                city = "Ujjain, Madhya Pradesh, India",
                lat = 23.1765,
                lon = 75.7885,
                timezoneOffsetHours = 5.5
            )
            saveProfiles(context, listOf(defaultProfile))
            setActiveProfileId(context, defaultProfile.id)
            return listOf(defaultProfile)
        }
        return runCatching {
            val type = object : TypeToken<List<SavedBirthProfile>>() {}.type
            gson.fromJson<List<SavedBirthProfile>>(raw, type) ?: emptyList()
        }.getOrDefault(emptyList())
    }

    fun saveProfiles(context: Context, profiles: List<SavedBirthProfile>) {
        prefs(context).edit().putString(KEY_PROFILES, gson.toJson(profiles)).apply()
    }

    fun getActiveProfileId(context: Context): String? =
        prefs(context).getString(KEY_ACTIVE_PROFILE_ID, null)

    fun setActiveProfileId(context: Context, id: String) {
        prefs(context).edit().putString(KEY_ACTIVE_PROFILE_ID, id).apply()
    }

    fun getActiveProfile(context: Context): SavedBirthProfile {
        val list = loadProfiles(context)
        val activeId = getActiveProfileId(context)
        return list.firstOrNull { it.id == activeId } ?: list.first()
    }

    fun loadProfileConfig(context: Context): OfflineProfileConfig {
        val p = prefs(context)
        return OfflineProfileConfig(
            ayanamsa = p.getString(KEY_AYANAMSA, "Lahiri") ?: "Lahiri",
            nodeType = p.getString(KEY_NODE_TYPE, "Mean") ?: "Mean",
            dashaYear = p.getString(KEY_DASHA_YEAR, "MeanSidereal365.256364") ?: "MeanSidereal365.256364",
            dashaStart = p.getString(KEY_DASHA_START, "birth") ?: "birth",
            d2Method = p.getInt(KEY_D2_METHOD, 2),
            riseSetMode = p.getString(KEY_RISE_SET_MODE, "apparent") ?: "apparent"
        )
    }

    fun saveProfileConfig(context: Context, config: OfflineProfileConfig) {
        prefs(context).edit()
            .putString(KEY_AYANAMSA, config.ayanamsa)
            .putString(KEY_NODE_TYPE, config.nodeType)
            .putString(KEY_DASHA_YEAR, config.dashaYear)
            .putString(KEY_DASHA_START, config.dashaStart)
            .putInt(KEY_D2_METHOD, config.d2Method)
            .putString(KEY_RISE_SET_MODE, config.riseSetMode)
            .apply()
    }

    fun getDefaultChartStyle(context: Context): String =
        prefs(context).getString(KEY_CHART_STYLE, "North") ?: "North"

    fun setDefaultChartStyle(context: Context, style: String) {
        prefs(context).edit().putString(KEY_CHART_STYLE, style).apply()
    }

    fun getClockLocation(context: Context): Triple<String, Double, Pair<Double, Double>> {
        val p = prefs(context)
        val city = p.getString(KEY_CLOCK_CITY, "New Delhi, Delhi, India") ?: "New Delhi, Delhi, India"
        val lat = p.getFloat(KEY_CLOCK_LAT, 28.6139f).toDouble()
        val lon = p.getFloat(KEY_CLOCK_LON, 77.2090f).toDouble()
        val tz = p.getFloat(KEY_CLOCK_TZ, 5.5f).toDouble()
        return Triple(city, tz, lat to lon)
    }

    fun saveClockLocation(context: Context, city: String, lat: Double, lon: Double, tz: Double) {
        prefs(context).edit()
            .putString(KEY_CLOCK_CITY, city)
            .putFloat(KEY_CLOCK_LAT, lat.toFloat())
            .putFloat(KEY_CLOCK_LON, lon.toFloat())
            .putFloat(KEY_CLOCK_TZ, tz.toFloat())
            .apply()
        context.applicationContext.getSharedPreferences("vedic_prefs", Context.MODE_PRIVATE)
            .edit()
            .putString("birth_city", city)
            .putFloat("birth_lat", lat.toFloat())
            .putFloat("birth_lon", lon.toFloat())
            .putFloat("birth_tz", tz.toFloat())
            .apply()
    }

    fun hasCompletedOnboarding(context: Context): Boolean =
        prefs(context).getBoolean(KEY_ONBOARDING_DONE, false)

    fun setOnboardingCompleted(context: Context, done: Boolean = true) {
        prefs(context).edit().putBoolean(KEY_ONBOARDING_DONE, done).apply()
    }

    fun getFontScaleMode(context: Context): String =
        prefs(context).getString(KEY_FONT_SCALE_MODE, "normal") ?: "normal"

    fun setFontScaleMode(context: Context, mode: String) {
        prefs(context).edit().putString(KEY_FONT_SCALE_MODE, mode).apply()
    }

    fun getCalendarTradition(context: Context): String =
        prefs(context).getString(KEY_CALENDAR_TRADITION, "amanta") ?: "amanta"

    fun setCalendarTradition(context: Context, tradition: String) {
        prefs(context).edit().putString(KEY_CALENDAR_TRADITION, tradition).apply()
    }

    fun getRecentCities(context: Context): List<RecentCity> {
        val raw = prefs(context).getString(KEY_RECENT_CITIES, null) ?: return emptyList()
        return runCatching {
            val type = object : TypeToken<List<RecentCity>>() {}.type
            gson.fromJson<List<RecentCity>>(raw, type) ?: emptyList()
        }.getOrDefault(emptyList())
    }

    fun addRecentCity(context: Context, name: String, lat: Double, lon: Double, tz: Double) {
        val existing = getRecentCities(context).filterNot { it.name.equals(name, ignoreCase = true) }
        val updated = (listOf(RecentCity(name, lat, lon, tz)) + existing).take(6)
        prefs(context).edit().putString(KEY_RECENT_CITIES, gson.toJson(updated)).apply()
    }

    /**
     * Runs once after an in-place APK upgrade: wipes only disposable calculation
     * caches (`chart_*.json`, `cal_*.json`) so old serialized JSON never crashes
     * a newer app version. Saved profiles, language, and preferences are preserved.
     */
    fun runUpgradeMigrationIfNeeded(context: Context, currentVersionCode: Long) {
        val p = prefs(context)
        val lastCode = p.getLong(KEY_LAST_VERSION_CODE, -1L)
        if (lastCode != currentVersionCode) {
            runCatching {
                OfflineJyotishRepository.clearCaches()
                context.applicationContext.cacheDir.listFiles { f ->
                    (f.name.startsWith("chart_") || f.name.startsWith("cal_")) && f.name.endsWith(".json")
                }?.forEach { it.delete() }
            }
            p.edit().putLong(KEY_LAST_VERSION_CODE, currentVersionCode).apply()
        }
    }
}
