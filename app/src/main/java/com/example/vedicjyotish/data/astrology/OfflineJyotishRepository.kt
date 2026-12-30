package com.example.vedicjyotish.data.astrology

import android.content.Context
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import uniffi.jyotish_ffi.JyotishEngine
import java.io.File
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

data class PanchangaTimelineSegment(
    val index: Int,
    val name: String,
    val startMin: Double,
    val endMin: Double
)

data class PanchangaTimelineData(
    val sunriseMin: Double,
    val sunsetMin: Double,
    val nextSunriseMin: Double,
    val tithis: List<PanchangaTimelineSegment>,
    val nakshatras: List<PanchangaTimelineSegment>,
    val yogas: List<PanchangaTimelineSegment>,
    val karanas: List<PanchangaTimelineSegment>
)

data class OfflineBirthInput(
    val date: String,
    val time: String,
    val city: String,
    val lat: Double,
    val lon: Double,
    val timezoneOffsetHours: Double
)

data class OfflineProfileConfig(
    val ayanamsa: String = "Lahiri",
    val nodeType: String = "Mean",
    val houseSystem: String = "WholeSign",
    val dashaYear: String = "MeanSidereal365.256364",
    val dashaStart: String = "birth",
    val d2Method: Int = 2,
    val riseSetMode: String = "apparent"
)

/**
 * Single Source of Truth for 100% offline astrological calculations powered by
 * the Rust `jyotish-ffi` (PyJHora-parity) native engine + Swiss Ephemeris `.se1` files.
 */
object OfflineJyotishRepository {
    private val gson = Gson()
    private val engineCache = ConcurrentHashMap<String, JyotishEngine>()

    // Bounded in-memory caches for the heaviest computations. Returning to a
    // previously viewed chart/dasha is instant while keeping RAM usage low.
    private const val CACHE_LIMIT = 4
    private const val CALENDAR_CACHE_LIMIT = 6
    private val chartCache = object : LinkedHashMap<String, JsonObject>(4, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, JsonObject>?): Boolean =
            size > CACHE_LIMIT
    }
    private val dashaCache = object : LinkedHashMap<String, JsonObject>(4, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, JsonObject>?): Boolean =
            size > CACHE_LIMIT
    }
    private val calendarCache = object : LinkedHashMap<String, JsonObject>(6, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, JsonObject>?): Boolean =
            size > CALENDAR_CACHE_LIMIT
    }
    private val cacheLock = Any()

    private fun cacheGet(cache: MutableMap<String, JsonObject>, key: String): JsonObject? =
        synchronized(cacheLock) { cache[key] }

    private fun cachePut(cache: MutableMap<String, JsonObject>, key: String, value: JsonObject) =
        synchronized(cacheLock) {
            cache[key] = value
        }

    fun clearCaches() {
        synchronized(cacheLock) {
            chartCache.clear()
            dashaCache.clear()
            calendarCache.clear()
        }
    }

    suspend fun computeDivisional(
        context: Context,
        birth: OfflineBirthInput,
        profile: OfflineProfileConfig,
        division: String,
        chartMethod: Int? = null
    ): JsonObject = withContext(Dispatchers.Default) {
        val req = mutableMapOf<String, Any>(
            "birth_data" to mapOf(
                "date" to birth.date,
                "time" to birth.time,
                "city" to birth.city,
                "lat" to birth.lat,
                "lon" to birth.lon,
                "timezone_offset_hours" to birth.timezoneOffsetHours
            ),
            "profile" to mapOf(
                "ayanamsa" to profile.ayanamsa,
                "node_type" to profile.nodeType,
                "house_system" to profile.houseSystem
            ),
            "division" to division
        )
        if (chartMethod != null) {
            req["chart_method"] = chartMethod
        }
        val raw = getEngine(context, profile.ayanamsa, profile.nodeType)
            .dispatch("chart/varga", gson.toJson(req))
        JsonParser.parseString(raw).asJsonObject
    }

    private fun birthKey(birth: OfflineBirthInput, profile: OfflineProfileConfig): String =
        "${profile.ayanamsa}|${profile.nodeType}|${profile.houseSystem}|${profile.dashaYear}|" +
            "${profile.dashaStart}|${profile.d2Method}|" +
            "${birth.date}|${birth.time}|${birth.lat}|${birth.lon}|${birth.timezoneOffsetHours}"

    @Volatile
    private var epheDirPath: String? = null

    fun ensureInitialized(context: Context): String {
        epheDirPath?.let { return it }
        synchronized(this) {
            epheDirPath?.let { return it }
            val epheDir = File(context.applicationContext.filesDir, "ephe")
            if (!epheDir.exists()) {
                epheDir.mkdirs()
            }
            val assetFiles = context.applicationContext.assets.list("ephe").orEmpty()
            for (name in assetFiles) {
                val target = File(epheDir, name)
                if (!target.exists() || target.length() == 0L) {
                    context.applicationContext.assets.open("ephe/$name").use { input ->
                        target.outputStream().use { output -> input.copyTo(output) }
                    }
                }
            }
            epheDirPath = epheDir.absolutePath
            return epheDir.absolutePath
        }
    }

    private fun getEngine(
        context: Context,
        ayanamsa: String = "Lahiri",
        nodeType: String = "Mean"
    ): JyotishEngine {
        val dir = ensureInitialized(context)
        val key = "${ayanamsa.lowercase()}|${nodeType.lowercase()}"
        return engineCache.getOrPut(key) {
            JyotishEngine(dir, ayanamsa, nodeType)
        }
    }

    fun engineVersion(context: Context): String =
        runCatching { getEngine(context).version() }.getOrDefault("offline")

    suspend fun computePanchanga(
        context: Context,
        date: String,
        time: String,
        lat: Double,
        lon: Double,
        tz: Double,
        placeName: String,
        riseSetMode: String = "apparent"
    ): JsonObject = withContext(Dispatchers.Default) {
        val req = mapOf(
            "date" to date,
            "time" to time,
            "lat" to lat,
            "lon" to lon,
            "timezone_offset_hours" to tz,
            "place_name" to placeName,
            "rise_set_mode" to riseSetMode
        )
        val raw = getEngine(context).panchanga(gson.toJson(req))
        JsonParser.parseString(raw).asJsonObject
    }

    suspend fun computeMuhurtaPanchanga(
        context: Context,
        date: String,
        time: String,
        lat: Double,
        lon: Double,
        tz: Double,
        placeName: String,
        riseSetMode: String = "apparent"
    ): JsonObject = withContext(Dispatchers.Default) {
        val req = mapOf(
            "date" to date,
            "time" to time,
            "lat" to lat,
            "lon" to lon,
            "timezone_offset_hours" to tz,
            "place_name" to placeName,
            "rise_set_mode" to riseSetMode
        )
        val raw = getEngine(context).dispatch("chart/muhurta", gson.toJson(req))
        JsonParser.parseString(raw).asJsonObject
    }

    suspend fun computeChartComplete(
        context: Context,
        birth: OfflineBirthInput,
        profile: OfflineProfileConfig = OfflineProfileConfig()
    ): JsonObject = withContext(Dispatchers.Default) {
        val key = birthKey(birth, profile)
        cacheGet(chartCache, key)?.let { return@withContext it }
        val req = mapOf(
            "birth_data" to mapOf(
                "date" to birth.date,
                "time" to birth.time,
                "city" to birth.city,
                "lat" to birth.lat,
                "lon" to birth.lon,
                "timezone_offset_hours" to birth.timezoneOffsetHours
            ),
            "profile" to mapOf(
                "ayanamsa" to profile.ayanamsa,
                "node_type" to profile.nodeType,
                "house_system" to profile.houseSystem,
                "dasha_year" to profile.dashaYear,
                "dasha_start" to profile.dashaStart
            )
        )
        val raw = getEngine(context, profile.ayanamsa, profile.nodeType)
            .dispatch("chart/complete", gson.toJson(req))
        val result = JsonParser.parseString(raw).asJsonObject
        cachePut(chartCache, key, result)
        result
    }

    suspend fun computeTransits(
        context: Context,
        birth: OfflineBirthInput,
        profile: OfflineProfileConfig,
        targetDate: String,
        targetTime: String = "12:00"
    ): JsonObject = withContext(Dispatchers.Default) {
        val req = mapOf(
            "birth_data" to mapOf(
                "date" to birth.date,
                "time" to birth.time,
                "city" to birth.city,
                "lat" to birth.lat,
                "lon" to birth.lon,
                "timezone_offset_hours" to birth.timezoneOffsetHours
            ),
            "profile" to mapOf(
                "ayanamsa" to profile.ayanamsa,
                "node_type" to profile.nodeType,
                "house_system" to profile.houseSystem
            ),
            "transit_date" to targetDate,
            "transit_time" to targetTime
        )
        val raw = getEngine(context, profile.ayanamsa, profile.nodeType)
            .transits(gson.toJson(req))
        JsonParser.parseString(raw).asJsonObject
    }

    suspend fun computeCompatibility(
        context: Context,
        boy: OfflineBirthInput,
        girl: OfflineBirthInput
    ): JsonObject = withContext(Dispatchers.Default) {
        val req = mapOf(
            "boy" to mapOf(
                "birth_data" to mapOf(
                    "date" to boy.date,
                    "time" to boy.time,
                    "city" to boy.city,
                    "lat" to boy.lat,
                    "lon" to boy.lon,
                    "timezone_offset_hours" to boy.timezoneOffsetHours
                )
            ),
            "girl" to mapOf(
                "birth_data" to mapOf(
                    "date" to girl.date,
                    "time" to girl.time,
                    "city" to girl.city,
                    "lat" to girl.lat,
                    "lon" to girl.lon,
                    "timezone_offset_hours" to girl.timezoneOffsetHours
                )
            ),
            "method" to "North"
        )
        val raw = getEngine(context).compatibility(gson.toJson(req))
        JsonParser.parseString(raw).asJsonObject
    }

    suspend fun computeTajaka(
        context: Context,
        birth: OfflineBirthInput,
        profile: OfflineProfileConfig,
        targetYear: Int
    ): JsonObject = withContext(Dispatchers.Default) {
        val req = mapOf(
            "birth_data" to mapOf(
                "date" to birth.date,
                "time" to birth.time,
                "city" to birth.city,
                "lat" to birth.lat,
                "lon" to birth.lon,
                "timezone_offset_hours" to birth.timezoneOffsetHours
            ),
            "profile" to mapOf(
                "ayanamsa" to profile.ayanamsa,
                "node_type" to profile.nodeType,
                "house_system" to profile.houseSystem
            ),
            "target_year" to targetYear
        )
        val raw = getEngine(context, profile.ayanamsa, profile.nodeType)
            .dispatch("chart/tajaka", gson.toJson(req))
        JsonParser.parseString(raw).asJsonObject
    }

    suspend fun computeCalendarMonth(
        context: Context,
        year: Int,
        month: Int,
        lat: Double,
        lon: Double,
        tz: Double,
        tradition: String = "amanta",
        riseSetMode: String = "apparent"
    ): JsonObject = withContext(Dispatchers.Default) {
        val latKey = String.format(Locale.US, "%.2f", lat)
        val lonKey = String.format(Locale.US, "%.2f", lon)
        val key = "$year-$month-$tradition-$riseSetMode-$latKey-$lonKey-$tz"
        cacheGet(calendarCache, key)?.let { return@withContext it }

        // Check persistent disk cache first for instant repeat opens
        val cacheFile = File(context.applicationContext.cacheDir, "cal_${key.replace(Regex("[^a-zA-Z0-9_-]"), "_")}.json")
        if (cacheFile.exists()) {
            val cached = runCatching {
                JsonParser.parseString(cacheFile.readText()).asJsonObject
            }.getOrNull()
            if (cached != null) {
                cachePut(calendarCache, key, cached)
                return@withContext cached
            }
        }

        val req = mapOf(
            "year" to year,
            "month" to month,
            "lat" to lat,
            "lon" to lon,
            "timezone_offset_hours" to tz,
            "tradition" to tradition,
            "rise_set_mode" to riseSetMode
        )
        val raw = getEngine(context).dispatch("chart/calendar", gson.toJson(req))
        val parsed = JsonParser.parseString(raw).asJsonObject
        cachePut(calendarCache, key, parsed)
        runCatching { cacheFile.writeText(raw) }
        parsed
    }

    suspend fun computeFestivals(
        context: Context,
        date: String,
        endDate: String,
        lat: Double,
        lon: Double,
        tz: Double,
        placeName: String
    ): JsonObject = withContext(Dispatchers.Default) {
        val req = mapOf(
            "date" to date,
            "start_date" to date,
            "end_date" to endDate,
            "time" to "12:00",
            "lat" to lat,
            "lon" to lon,
            "timezone_offset_hours" to tz,
            "place_name" to placeName
        )
        val raw = getEngine(context).dispatch("ext/vratha/festivals", gson.toJson(req))
        JsonParser.parseString(raw).asJsonObject
    }

    suspend fun computeEclipses(
        context: Context,
        year: Int,
        lat: Double,
        lon: Double,
        tz: Double
    ): JsonObject = withContext(Dispatchers.Default) {
        val req = mapOf(
            "year" to year,
            "lat" to lat,
            "lon" to lon,
            "timezone_offset_hours" to tz
        )
        val raw = getEngine(context).dispatch("chart/eclipses", gson.toJson(req))
        JsonParser.parseString(raw).asJsonObject
    }

    suspend fun computeDashaSystem(
        context: Context,
        birth: OfflineBirthInput,
        profile: OfflineProfileConfig,
        system: String,
        level: Int = 3
    ): JsonObject = withContext(Dispatchers.Default) {
        val key = "${birthKey(birth, profile)}|$system|$level"
        cacheGet(dashaCache, key)?.let { return@withContext it }
        val req = mapOf(
            "birth_data" to mapOf(
                "date" to birth.date,
                "time" to birth.time,
                "city" to birth.city,
                "lat" to birth.lat,
                "lon" to birth.lon,
                "timezone_offset_hours" to birth.timezoneOffsetHours
            ),
            "profile" to mapOf(
                "ayanamsa" to profile.ayanamsa,
                "node_type" to profile.nodeType,
                "house_system" to profile.houseSystem,
                "dasha_year" to profile.dashaYear,
                "dasha_start" to profile.dashaStart
            ),
            "system" to system,
            "level" to level
        )
        val raw = getEngine(context, profile.ayanamsa, profile.nodeType)
            .dasha(gson.toJson(req))
        val result = JsonParser.parseString(raw).asJsonObject
        cachePut(dashaCache, key, result)
        result
    }

    suspend fun computeMuhurtaEvaluate(
        context: Context,
        date: String,
        time: String,
        lat: Double,
        lon: Double,
        tz: Double,
        placeName: String,
        activity: String,
        direction: String,
        birthMoonNakshatra: String?,
        birthMoonSign: String?,
        riseSetMode: String = "apparent"
    ): JsonObject = withContext(Dispatchers.Default) {
        val req = mutableMapOf<String, Any>(
            "date" to date,
            "time" to time,
            "lat" to lat,
            "lon" to lon,
            "timezone_offset_hours" to tz,
            "place_name" to placeName,
            "activity" to activity,
            "direction" to direction,
            "rise_set_mode" to riseSetMode
        )
        if (!birthMoonNakshatra.isNullOrBlank()) req["birth_moon_nakshatra"] = birthMoonNakshatra
        if (!birthMoonSign.isNullOrBlank()) req["birth_moon_sign"] = birthMoonSign
        val raw = getEngine(context).dispatch("muhurta/evaluate", gson.toJson(req))
        JsonParser.parseString(raw).asJsonObject
    }

    suspend fun computePanchaPakshi(
        context: Context,
        birth: OfflineBirthInput,
        profile: OfflineProfileConfig
    ): JsonObject = withContext(Dispatchers.Default) {
        val req = mapOf(
            "date" to birth.date,
            "time" to birth.time,
            "place_name" to birth.city,
            "lat" to birth.lat,
            "lon" to birth.lon,
            "timezone_offset_hours" to birth.timezoneOffsetHours
        )
        val raw = getEngine(context, profile.ayanamsa, profile.nodeType)
            .dispatch("ext/pancha-pakshi", gson.toJson(req))
        JsonParser.parseString(raw).asJsonObject
    }

    suspend fun computeObservances(
        context: Context,
        date: String,
        lat: Double,
        lon: Double,
        tz: Double,
        placeName: String
    ): JsonObject = withContext(Dispatchers.Default) {
        val req = mapOf(
            "date" to date,
            "time" to "12:00",
            "lat" to lat,
            "lon" to lon,
            "timezone_offset_hours" to tz,
            "place_name" to placeName
        )
        val raw = getEngine(context).dispatch("ext/vratha/observances", gson.toJson(req))
        JsonParser.parseString(raw).asJsonObject
    }

    suspend fun computeLongevity(
        context: Context,
        birth: OfflineBirthInput,
        profile: OfflineProfileConfig
    ): JsonObject = withContext(Dispatchers.Default) {
        val req = mapOf(
            "birth_data" to mapOf(
                "date" to birth.date,
                "time" to birth.time,
                "city" to birth.city,
                "lat" to birth.lat,
                "lon" to birth.lon,
                "timezone_offset_hours" to birth.timezoneOffsetHours
            ),
            "profile" to mapOf(
                "ayanamsa" to profile.ayanamsa,
                "node_type" to profile.nodeType,
                "house_system" to profile.houseSystem
            )
        )
        val raw = getEngine(context, profile.ayanamsa, profile.nodeType)
            .dispatch("chart/longevity", gson.toJson(req))
        JsonParser.parseString(raw).asJsonObject
    }

    private fun parseHmsToMinutes(hms: String, defaultMin: Double): Double {
        val parts = hms.trim().split(":")
        if (parts.size < 2) return defaultMin
        val h = parts[0].toIntOrNull() ?: return defaultMin
        val m = parts[1].toIntOrNull() ?: return defaultMin
        val s = parts.getOrNull(2)?.toIntOrNull() ?: 0
        return h * 60.0 + m + s / 60.0
    }

    private fun addDaysToDateStr(dateStr: String, days: Int): String {
        val parts = dateStr.split("/")
        if (parts.size != 3) return dateStr
        val cal = Calendar.getInstance().apply {
            set(parts[2].toInt(), parts[1].toInt() - 1, parts[0].toInt(), 12, 0, 0)
            add(Calendar.DAY_OF_MONTH, days)
        }
        return String.format(
            Locale.US,
            "%02d/%02d/%04d",
            cal.get(Calendar.DAY_OF_MONTH),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.YEAR)
        )
    }

    private fun minutesToDateTime(baseDateStr: String, minSinceMidnight: Double): Pair<String, String> {
        val dayOffset = kotlin.math.floor(minSinceMidnight / 1440.0).toInt()
        val remMin = ((minSinceMidnight % 1440.0) + 1440.0) % 1440.0
        val totalSec = kotlin.math.round(remMin * 60.0).toInt().coerceIn(0, 86399)
        val hh = totalSec / 3600
        val mm = (totalSec % 3600) / 60
        val ss = totalSec % 60
        val dStr = if (dayOffset == 0) baseDateStr else addDaysToDateStr(baseDateStr, dayOffset)
        return dStr to String.format(Locale.US, "%02d:%02d:%02d", hh, mm, ss)
    }

    private fun queryPanchangaLimbSnapshot(
        context: Context,
        baseDateStr: String,
        minSinceMidnight: Double,
        lat: Double,
        lon: Double,
        tz: Double,
        placeName: String,
        riseSetMode: String
    ): JsonObject {
        val (dStr, tStr) = minutesToDateTime(baseDateStr, minSinceMidnight)
        val req = mapOf(
            "date" to dStr,
            "time" to tStr,
            "lat" to lat,
            "lon" to lon,
            "timezone_offset_hours" to tz,
            "place_name" to placeName,
            "rise_set_mode" to riseSetMode
        )
        val raw = getEngine(context).panchanga(gson.toJson(req))
        return JsonParser.parseString(raw).asJsonObject
    }

    suspend fun computePanchangaTimeline(
        context: Context,
        baseDateStr: String,
        todayPanchanga: JsonObject,
        lat: Double,
        lon: Double,
        tz: Double,
        placeName: String,
        riseSetMode: String = "apparent"
    ): PanchangaTimelineData = withContext(Dispatchers.Default) {
        val sunriseMin = parseHmsToMinutes(todayPanchanga.str("sunrise", "06:00:00"), 360.0)
        val sunsetMin = parseHmsToMinutes(todayPanchanga.str("sunset", "18:00:00"), 1080.0).let {
            if (it <= sunriseMin) it + 1440.0 else it
        }
        val tomorrowDateStr = addDaysToDateStr(baseDateStr, 1)
        val tomorrowPanchanga = queryPanchangaLimbSnapshot(
            context, tomorrowDateStr, 720.0, lat, lon, tz, placeName, riseSetMode
        )
        val nextSunriseMin = 1440.0 + parseHmsToMinutes(tomorrowPanchanga.str("sunrise", "06:00:00"), 360.0)

        data class LimbSample(
            val min: Double,
            val tithiIdx: Int,
            val tithiName: String,
            val nakIdx: Int,
            val nakName: String,
            val yogaIdx: Int,
            val yogaName: String,
            val karanaIdx: Int,
            val karanaName: String
        )

        fun extractSample(m: Double, obj: JsonObject): LimbSample {
            val t = obj.obj("tithi")
            val n = obj.obj("nakshatra")
            val y = obj.obj("yoga")
            val k = obj.obj("karana")
            val paksha = t.str("paksha", "").take(1)
            val tName = t.str("name", "Tithi")
            val fullTithi = if (paksha.isNotBlank()) "$tName ($paksha)" else tName
            return LimbSample(
                min = m,
                tithiIdx = t.intVal("index", 1),
                tithiName = fullTithi,
                nakIdx = n.intVal("index", 1),
                nakName = n.str("name", "Nakshatra"),
                yogaIdx = y.intVal("index", 1),
                yogaName = y.str("name", "Yoga"),
                karanaIdx = k.intVal("index", 1),
                karanaName = k.str("name", "Karana")
            )
        }

        val steps = 16
        val dt = (nextSunriseMin - sunriseMin) / steps
        val samples = (0..steps).map { i ->
            val m = sunriseMin + i * dt
            val snap = queryPanchangaLimbSnapshot(context, baseDateStr, m, lat, lon, tz, placeName, riseSetMode)
            extractSample(m, snap)
        }

        fun buildTrack(
            idxOf: (LimbSample) -> Int,
            nameOf: (LimbSample) -> String
        ): List<PanchangaTimelineSegment> {
            val segs = mutableListOf<PanchangaTimelineSegment>()
            var curIdx = idxOf(samples[0])
            var curName = nameOf(samples[0])
            var curStart = sunriseMin

            for (i in 1..steps) {
                val nextIdx = idxOf(samples[i])
                if (nextIdx != curIdx) {
                    var lo = samples[i - 1].min
                    var hi = samples[i].min
                    repeat(10) {
                        val mid = (lo + hi) * 0.5
                        val snap = queryPanchangaLimbSnapshot(
                            context, baseDateStr, mid, lat, lon, tz, placeName, riseSetMode
                        )
                        val mSample = extractSample(mid, snap)
                        if (idxOf(mSample) == curIdx) lo = mid else hi = mid
                    }
                    val transMin = (lo + hi) * 0.5
                    segs.add(PanchangaTimelineSegment(curIdx, curName, curStart, transMin))
                    curIdx = nextIdx
                    curName = nameOf(samples[i])
                    curStart = transMin
                }
            }
            segs.add(PanchangaTimelineSegment(curIdx, curName, curStart, nextSunriseMin))
            return segs
        }

        PanchangaTimelineData(
            sunriseMin = sunriseMin,
            sunsetMin = sunsetMin,
            nextSunriseMin = nextSunriseMin,
            tithis = buildTrack({ it.tithiIdx }, { it.tithiName }),
            nakshatras = buildTrack({ it.nakIdx }, { it.nakName }),
            yogas = buildTrack({ it.yogaIdx }, { it.yogaName }),
            karanas = buildTrack({ it.karanaIdx }, { it.karanaName })
        )
    }
}
