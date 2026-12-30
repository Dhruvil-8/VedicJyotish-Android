package com.example.vedicjyotish.ui.apple

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.vedicjyotish.data.astrology.*
import com.example.vedicjyotish.theme.*
import com.example.vedicjyotish.widget.VedicClockWidgetProvider
import com.google.gson.JsonObject
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayVedicClockScreen(
    profileConfig: OfflineProfileConfig? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    var locationState by remember { mutableStateOf(ProfileStore.getClockLocation(context)) }
    val riseSetMode = profileConfig?.riseSetMode ?: remember { ProfileStore.loadProfileConfig(context).riseSetMode }
    var panchanga by remember { mutableStateOf<JsonObject?>(null) }
    var observances by remember { mutableStateOf<JsonObject?>(null) }
    var timeline by remember { mutableStateOf<PanchangaTimelineData?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var showLocationSheet by remember { mutableStateOf(false) }
    var selectedWindowTab by remember { mutableIntStateOf(0) } // 0=Choghadiya, 1=Hora
    var minuteBucket by remember { mutableLongStateOf(System.currentTimeMillis() / 60000L) }

    // Slow ticker — advances once per minute. Drives the (comparatively heavy)
    // panchanga recomputation and every minute-grained element on this screen,
    // so the rest of the UI only recomposes 1x/min instead of 2.5x/second.
    // The live 400ms Vipal ticker lives isolated inside VedicClockHeroCard.
    LaunchedEffect(Unit) {
        while (true) {
            delay(400L)
            val bucket = System.currentTimeMillis() / 60000L
            if (bucket != minuteBucket) minuteBucket = bucket
        }
    }

    LaunchedEffect(locationState, riseSetMode, minuteBucket) {
        val (city, tz, coords) = locationState
        val now = Calendar.getInstance()
        val dateStr = String.format(
            Locale.US,
            "%02d/%02d/%04d",
            now.get(Calendar.DAY_OF_MONTH),
            now.get(Calendar.MONTH) + 1,
            now.get(Calendar.YEAR)
        )
        val timeStr = String.format(
            Locale.US,
            "%02d:%02d:%02d",
            now.get(Calendar.HOUR_OF_DAY),
            now.get(Calendar.MINUTE),
            now.get(Calendar.SECOND)
        )
        runCatching {
            val p = OfflineJyotishRepository.computePanchanga(
                context = context,
                date = dateStr,
                time = timeStr,
                lat = coords.first,
                lon = coords.second,
                tz = tz,
                placeName = city.substringBefore(","),
                riseSetMode = riseSetMode
            )
            panchanga = p
            errorText = null
            observances = runCatching {
                OfflineJyotishRepository.computeObservances(
                    context = context,
                    date = dateStr,
                    lat = coords.first,
                    lon = coords.second,
                    tz = tz,
                    placeName = city.substringBefore(",")
                )
            }.getOrNull()
            timeline = runCatching {
                OfflineJyotishRepository.computePanchangaTimeline(
                    context = context,
                    baseDateStr = dateStr,
                    todayPanchanga = p,
                    lat = coords.first,
                    lon = coords.second,
                    tz = tz,
                    placeName = city.substringBefore(","),
                    riseSetMode = riseSetMode
                )
            }.getOrNull()
        }.onFailure {
            errorText = it.message ?: "Failed to compute Panchanga"
        }
    }

    val (cityName, tz, coords) = locationState
    val isComputing = panchanga == null && errorText == null

    // Minute-precision "now" for the 24h timeline needle (updates 1x/min).
    val nowMinSinceMidnight = remember(minuteBucket) {
        val cal = Calendar.getInstance()
        cal.timeInMillis = minuteBucket * 60000L
        cal.get(Calendar.HOUR_OF_DAY) * 60.0 + cal.get(Calendar.MINUTE)
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Apple Large Header + Location Pill
        item(key = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Today",
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = if (isComputing) "Retrieving ephemeris…"
                        else "${panchanga.str("vara", "")} • ${panchanga.str("date", "")}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        showLocationSheet = true
                    },
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocationOn,
                            contentDescription = "Location",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = cityName.substringBefore(","),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        if (errorText != null) {
            item(key = "error") {
                AppleGroupedCard {
                    Text(
                        text = errorText ?: "",
                        color = AppleRed,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }

        if (isComputing) {
            // Skeleton placeholders that mirror the real layout — no jarring
            // jump when data lands a moment later.
            item(key = "hero_shimmer") {
                VedicShimmerCard(lineCount = 4)
            }
            item(key = "grid_shimmer") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    VedicShimmerCard(modifier = Modifier.weight(1f), lineCount = 2, contentPadding = 14.dp)
                    VedicShimmerCard(modifier = Modifier.weight(1f), lineCount = 2, contentPadding = 14.dp)
                }
            }
            item(key = "body_shimmer") {
                VedicShimmerCard(lineCount = 6)
            }
        } else {
            val p = panchanga!!

            // Live Vedic Clock Hero Card (owns its own 400ms Vipal ticker)
            item(key = "hero") {
                VedicClockHeroCard(
                    panchanga = p,
                    timeline = timeline,
                    riseSetMode = riseSetMode
                )
            }

            // Solar & Lunar Rise/Set Grid
            item(key = "rise_set_grid") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AppleGroupedCard(
                        modifier = Modifier.weight(1f),
                        contentPadding = 14.dp
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.WbSunny,
                                contentDescription = null,
                                tint = AppleOrange,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "Sun",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Rise  ${p.str("sunrise")}",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            )
                        )
                        Text(
                            "Set   ${p.str("sunset")}",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    AppleGroupedCard(
                        modifier = Modifier.weight(1f),
                        contentPadding = 14.dp
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.NightsStay,
                                contentDescription = null,
                                tint = AppleBlue,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "Moon",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Rise  ${p.str("moonrise")}",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            )
                        )
                        Text(
                            "Set   ${p.str("moonset")}",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 24-Hour Solar Day Timeline (Live Panchangam Transitions)
            item(key = "timeline") {
                PanchangaTimelineCard(
                    timeline = timeline,
                    panchanga = p,
                    nowMinSinceMidnight = nowMinSinceMidnight
                )
            }

            // 5-Limb Panchanga
            item(key = "panchanga") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VedicSectionHeader("Panchanga", modifier = Modifier.weight(1f))
                    TextButton(
                        onClick = {
                            val tithiObj = p.obj("tithi")
                            val nakObj = p.obj("nakshatra")
                            val kaala = p.obj("kaala_windows")
                            fun fmtArr(a: com.google.gson.JsonArray?): String =
                                if (a != null && a.size() >= 2) "${a[0].asString.take(5)} – ${a[1].asString.take(5)}" else "—"
                            val msg = buildString {
                                append("🕉️ Panchanga — ${p.str("date", "")} (${p.str("vara", "")}) • ${cityName.substringBefore(",")}\n")
                                append("Tithi: ${tithiObj.str("paksha", "")} ${tithiObj.str("name", "—")} | Nakshatra: ${nakObj.str("name", "—")}\n")
                                append("Sunrise: ${p.str("sunrise", "—").take(5)} | Sunset: ${p.str("sunset", "—").take(5)}\n")
                                append("Rahu Kaal: ${fmtArr(kaala.arr("rahu_kaalam"))} | Abhijit: ${fmtArr(p.arr("abhijit_muhurta"))}")
                            }
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, msg)
                            }
                            runCatching { context.startActivity(Intent.createChooser(sendIntent, "Share Today's Panchang")) }
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Share", fontSize = 12.sp)
                    }
                }
                AppleGroupedCard {
                    val tithiObj = p.obj("tithi")
                    val nakObj = p.obj("nakshatra")
                    val yogaObj = p.obj("yoga")
                    val karanaObj = p.obj("karana")
                    val monthObj = p.obj("lunar_month")
                    val monthNames = listOf(
                        "Chaitra", "Vaishakha", "Jyeshtha", "Ashadha",
                        "Shravana", "Bhadrapada", "Ashwin", "Kartika",
                        "Margashirsha", "Pausha", "Magha", "Phalguna"
                    )
                    val mIdx = monthObj.intVal("index", 1)
                    val monthName = monthNames.getOrElse(mIdx - 1) { "Month #$mIdx" }

                    fun fmtSolarMin(m: Double): String {
                        val total = ((kotlin.math.round(m).toInt() % 1440) + 1440) % 1440
                        val hh = total / 60
                        val mm = total % 60
                        val suffix = if (m >= 1440.0) "+" else ""
                        return String.format(Locale.US, "%02d:%02d%s", hh, mm, suffix)
                    }

                    @Composable
                    fun PanchangaLimbRow(
                        label: String,
                        fallbackName: String,
                        segs: List<com.example.vedicjyotish.data.astrology.PanchangaTimelineSegment>?,
                        showDivider: Boolean = true
                    ) {
                        val primary = segs?.firstOrNull()
                        val next = segs?.getOrNull(1)
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = primary?.name ?: fallbackName,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (primary != null) {
                                    Text(
                                        text = "${fmtSolarMin(primary.startMin)} – ${fmtSolarMin(primary.endMin)}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1
                                    )
                                }
                                if (next != null) {
                                    Text(
                                        text = "Next: ${next.name} (${fmtSolarMin(next.startMin)} – ${fmtSolarMin(next.endMin)})",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (showDivider) {
                                HorizontalDivider(
                                    thickness = 0.5.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                                )
                            }
                        }
                    }

                    val tithiFallback = "${tithiObj.str("paksha", "")} ${tithiObj.str("name")}".trim()
                    val nakFallback = "${nakObj.str("name")} (Pada ${nakObj.intVal("pada", 1)})"

                    PanchangaLimbRow(
                        label = "Tithi",
                        fallbackName = tithiFallback,
                        segs = timeline?.tithis
                    )
                    PanchangaLimbRow(
                        label = "Nakshatra",
                        fallbackName = nakFallback,
                        segs = timeline?.nakshatras
                    )
                    PanchangaLimbRow(
                        label = "Yoga",
                        fallbackName = yogaObj.str("name"),
                        segs = timeline?.yogas
                    )
                    PanchangaLimbRow(
                        label = "Karana",
                        fallbackName = karanaObj.str("name"),
                        segs = timeline?.karanas
                    )
                    AppleKeyValueRow(label = "Samvatsara", value = p.str("samvatsara"))
                    AppleKeyValueRow(
                        label = "Lunar Month",
                        value = "$monthName${if (monthObj.bool("adhika_maasa")) " (Adhika)" else ""}",
                        showDivider = false
                    )
                }
            }

            // Muhurta & Kaala Windows
            item(key = "kaala_windows") {
                VedicSectionHeader("Muhurta & Kaala Windows")
                AppleGroupedCard {
                    fun fmtHmRange(arr: com.google.gson.JsonArray?): String {
                        if (arr == null || arr.size() < 2) return "—"
                        return "${arr[0].asString.take(5)} – ${arr[1].asString.take(5)}"
                    }
                    val abhijit = p.arr("abhijit_muhurta")
                    val abhijitText = fmtHmRange(abhijit)

                    val kaala = p.obj("kaala_windows")
                    val rahu = kaala.arr("rahu_kaalam")
                    val yama = kaala.arr("yamagandam")
                    val gulika = kaala.arr("gulikai")

                    AppleKeyValueRow(
                        label = "Abhijit Muhurta",
                        value = abhijitText,
                        valueColor = AppleGreen,
                        singleLineValue = true
                    )
                    AppleKeyValueRow(
                        label = "Rahu Kaalam",
                        value = fmtHmRange(rahu),
                        valueColor = AppleRed,
                        singleLineValue = true
                    )
                    AppleKeyValueRow(
                        label = "Yamagandam",
                        value = fmtHmRange(yama),
                        singleLineValue = true
                    )
                    AppleKeyValueRow(
                        label = "Gulika Kaal",
                        value = fmtHmRange(gulika),
                        showDivider = false,
                        singleLineValue = true
                    )
                }
            }

            // Choghadiya & Shubha Hora (animated crossfade between the two)
            item(key = "choghadiya_hora") {
                VedicSectionHeader("Choghadiya & Hora")
                VedicSegmentedControl(
                    options = listOf("Choghadiya", "Hora"),
                    selectedIndex = selectedWindowTab.coerceIn(0, 1),
                    onOptionSelected = { selectedWindowTab = it },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                AnimatedContent(
                    targetState = selectedWindowTab,
                    transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(200)) },
                    label = "window_tab_content"
                ) { tabIdx ->
                    AppleGroupedCard {
                        val rows: List<Pair<String, JsonObject>> = when (tabIdx) {
                            0 -> {
                                val chogObj = p.obj("choghadiya")
                                if (chogObj != null) {
                                    buildList {
                                        chogObj.arr("day")?.let { d -> for (i in 0 until d.size()) add("Day" to d[i].asJsonObject) }
                                        chogObj.arr("night")?.let { n -> for (i in 0 until n.size()) add("Night" to n[i].asJsonObject) }
                                    }
                                } else {
                                    p.arr("choghadiya")?.let { a -> (0 until a.size()).map { "" to a[it].asJsonObject } } ?: emptyList()
                                }
                            }
                            else -> {
                                p.arr("shubha_hora")?.let { a -> (0 until a.size()).map { "" to a[it].asJsonObject } } ?: emptyList()
                            }
                        }
                        if (rows.isEmpty()) {
                            Text(
                                "No segments available for this polar/location date.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            fun parseHmToMin(hm: String): Double? {
                                val parts = hm.trim().split(":")
                                val h = parts.getOrNull(0)?.toIntOrNull() ?: return null
                                val m = parts.getOrNull(1)?.toIntOrNull() ?: return null
                                return h * 60.0 + m
                            }
                            fun isSlotLive(sHm: String, eHm: String): Boolean {
                                val s = parseHmToMin(sHm) ?: return false
                                val e = parseHmToMin(eHm) ?: return false
                                return if (s <= e) nowMinSinceMidnight >= s && nowMinSinceMidnight < e
                                else nowMinSinceMidnight >= s || nowMinSinceMidnight < e
                            }
                            val maxShow = minOf(rows.size, 16)
                            for (i in 0 until maxShow) {
                                val (periodTag, row) = rows[i]
                                val name = row.str("name", row.str("planet", "—"))
                                val quality = row.str("quality", "")
                                val sTime = row.str("start", "").take(5)
                                val eTime = row.str("end", "").take(5)
                                val timeRange = "$sTime – $eTime"
                                val isNow = isSlotLive(sTime, eTime)
                                val isGood = quality.contains("good", true) ||
                                    quality.contains("shubha", true) ||
                                    quality.contains("amrit", true) ||
                                    quality.contains("auspicious", true) ||
                                    name in setOf("Amrit", "Shubh", "Labh", "Char")
                                val isBad = !isGood && (
                                    quality.contains("bad", true) ||
                                    quality.contains("inauspicious", true) ||
                                    quality.contains("ashubha", true) ||
                                    name in setOf("Rog", "Kaal", "Udveg")
                                )
                                val badgeColor = when {
                                    isGood -> AppleGreen
                                    isBad -> AppleRed
                                    else -> AppleOrange
                                }
                                val badgeLabel = when {
                                    isGood -> "Auspicious"
                                    isBad -> "Inauspicious"
                                    quality.isNotBlank() -> quality
                                    else -> ""
                                }
                                val prefix = if (periodTag.isNotBlank()) "$periodTag • " else ""
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .then(
                                                if (isNow) {
                                                    Modifier
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                                                        .padding(horizontal = 8.dp, vertical = 10.dp)
                                                } else {
                                                    Modifier.padding(vertical = 10.dp)
                                                }
                                            ),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = "$prefix$name",
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    fontWeight = if (isNow) FontWeight.Bold else FontWeight.Medium
                                                ),
                                                color = if (isNow) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (badgeLabel.isNotBlank()) {
                                                VedicBadge(text = badgeLabel, accentColor = badgeColor)
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = timeRange,
                                            maxLines = 1,
                                            softWrap = false,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontWeight = if (isNow) FontWeight.Bold else FontWeight.SemiBold,
                                                fontFeatureSettings = "tnum"
                                            ),
                                            color = if (isNow) MaterialTheme.colorScheme.primary else badgeColor
                                        )
                                    }
                                    if (i < maxShow - 1) {
                                        HorizontalDivider(
                                            thickness = 0.5.dp,
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Observances / Vratha
            val obsList = observances.arr("observances")
            if (obsList != null && obsList.size() > 0) {
                item(key = "observances") {
                    VedicSectionHeader("Today's Vratha & Observances")
                    AppleGroupedCard {
                        for (i in 0 until obsList.size()) {
                            val o = obsList[i].asJsonObject
                            AppleKeyValueRow(
                                label = o.str("name", "Observance"),
                                value = o.str("category", o.str("rule", "")),
                                showDivider = i < obsList.size() - 1
                            )
                        }
                    }
                }
            }
        }

        item(key = "bottom_space") { Spacer(modifier = Modifier.height(16.dp)) }
    }

    if (showLocationSheet) {
        OfflineCityPickerSheet(
            currentCity = cityName,
            onDismiss = { showLocationSheet = false },
            onSelect = { selected ->
                val estTz = selected.tz
                ProfileStore.saveClockLocation(
                    context = context,
                    city = selected.name,
                    lat = selected.lat,
                    lon = selected.lon,
                    tz = estTz
                )
                ProfileStore.addRecentCity(
                    context = context,
                    name = selected.name,
                    lat = selected.lat,
                    lon = selected.lon,
                    tz = estTz
                )
                locationState = Triple(selected.name, estTz, selected.lat to selected.lon)
                showLocationSheet = false
                // Refresh Home Screen Widget immediately
                scope.launch {
                    val mgr = AppWidgetManager.getInstance(context)
                    val ids = mgr.getAppWidgetIds(ComponentName(context, VedicClockWidgetProvider::class.java))
                    if (ids.isNotEmpty()) {
                        val intent = Intent(context, VedicClockWidgetProvider::class.java).apply {
                            action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                            putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                        }
                        context.sendBroadcast(intent)
                    }
                }
            }
        )
    }
}

/**
 * Live Vedic Clock hero card. Owns the 400ms (1 Vipal) ticker locally so the
 * 2.5x/second recomposition is scoped to just this card — the rest of the
 * Today screen stays calm and only refreshes once per minute.
 */
@Composable
private fun VedicClockHeroCard(
    panchanga: JsonObject,
    timeline: PanchangaTimelineData?,
    riseSetMode: String
) {
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    // Live 400ms ticker (1 Vipal = 0.4s) for real-time Ghati:Vighati:Vipal
    LaunchedEffect(Unit) {
        while (true) {
            delay(400L)
            nowMillis = System.currentTimeMillis()
        }
    }

    val vt = panchanga.obj("vedic_time")
    val localOffsetMs = remember { java.util.TimeZone.getDefault().getOffset(System.currentTimeMillis()).toLong() }
    val nowMinSinceMidnight = ((nowMillis + localOffsetMs) % 86400000L) / 60000.0
    val sunriseMin = remember(panchanga, timeline) {
        timeline?.sunriseMin ?: run {
            val parts = panchanga.str("sunrise", "06:00:00").split(":")
            val h = parts.getOrNull(0)?.toIntOrNull() ?: 6
            val m = parts.getOrNull(1)?.toIntOrNull() ?: 0
            val s = parts.getOrNull(2)?.toIntOrNull() ?: 0
            h * 60.0 + m + s / 60.0
        }
    }
    val nextSunriseMin = timeline?.nextSunriseMin ?: (sunriseMin + 1440.0)
    val elapsedMin = if (nowMinSinceMidnight >= sunriseMin) {
        nowMinSinceMidnight - sunriseMin
    } else {
        nowMinSinceMidnight + 1440.0 - sunriseMin
    }
    val totalSolarMin = (nextSunriseMin - sunriseMin).coerceAtLeast(1.0)
    val dayFraction = (elapsedMin / totalSolarMin).coerceIn(0.0, 1.0)
    val totalVipals = (dayFraction * 216000.0).toLong()
    val ghati = ((totalVipals / 3600L) % 60L).toInt()
    val vighati = ((totalVipals / 60L) % 60L).toInt()
    val vipal = (totalVipals % 60L).toInt()
    val praharName = vt.str("prahar_name", "Computing...")
    val praharSanskrit = vt.str("prahar_sanskrit", "")
    val muhurtaName = vt.str("muhurta_name", "—")
    val muhurtaNum = vt.intVal("muhurta_num", 0)

    AppleGroupedCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "VEDIC CLOCK (ISHTA KALA)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "Sunrise ${panchanga.str("sunrise", "06:00").take(5)} • Sunset ${panchanga.str("sunset", "18:00").take(5)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = String.format(Locale.US, "%02d : %02d : %02d", ghati, vighati, vipal),
            style = MaterialTheme.typography.displaySmall.copy(
                fontSize = 40.sp,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            ),
            color = MaterialTheme.colorScheme.onSurface
        )

        Text(
            text = "Ghati  •  Vighati  •  Vipal",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(14.dp))

        // 60-Ghati Day Progress Bar — eased so it flows instead of stepping
        val dayProgressTarget = ((ghati + vighati / 60f) / 60f).coerceIn(0f, 1f)
        val dayProgress by animateFloatAsState(
            targetValue = dayProgressTarget,
            animationSpec = tween(durationMillis = 400, easing = LinearEasing),
            label = "day_progress"
        )
        LinearProgressIndicator(
            progress = { dayProgress },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant
        )

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "PRAHAR",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = praharSanskrit.ifBlank { praharName },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (praharSanskrit.isNotBlank()) {
                    Text(
                        text = praharName,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.End
            ) {
                Text(
                    text = "MUHURTA ($muhurtaNum/30)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = muhurtaName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OfflineCityPickerSheet(
    currentCity: String,
    onDismiss: () -> Unit,
    onSelect: (com.example.vedicjyotish.data.models.CityResult) -> Unit
) {
    val context = LocalContext.current
    val recentCities = remember { ProfileStore.getRecentCities(context) }
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf(OfflineLocationHelper.searchOffline("")) }
    var showManual by remember { mutableStateOf(false) }
    var manualLat by remember { mutableStateOf("28.6139") }
    var manualLon by remember { mutableStateOf("77.2090") }
    var manualTz by remember { mutableStateOf("5.5") }
    var gpsStatus by remember { mutableStateOf<String?>(null) }

    val gpsPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val gpsCity = OfflineLocationHelper.getCurrentLocationAosp(context)
            if (gpsCity != null) {
                onSelect(gpsCity)
            } else {
                gpsStatus = "GPS unavailable or disabled on device. Search or enter coordinates."
            }
        } else {
            gpsStatus = "Location permission denied. Search or enter coordinates."
        }
    }

    LaunchedEffect(query) {
        if (query.trim().length >= 3) {
            delay(250L)
        }
        results = OfflineLocationHelper.searchCitiesHybrid(context, query)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = "Select Location",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Offline cities • Photon OSM search • AOSP GPS",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val direct = OfflineLocationHelper.getCurrentLocationAosp(context)
                        if (direct != null) {
                            onSelect(direct)
                        } else {
                            gpsPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                        }
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Use GPS", fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = { showManual = !showManual },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.EditLocationAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Manual Lat/Lon", fontSize = 12.sp)
                }
            }

            if (gpsStatus != null) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = gpsStatus ?: "",
                    style = MaterialTheme.typography.labelMedium,
                    color = AppleOrange
                )
            }

            if (showManual) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = manualLat,
                        onValueChange = { manualLat = it },
                        label = { Text("Lat") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = manualLon,
                        onValueChange = { manualLon = it },
                        label = { Text("Lon") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = manualTz,
                        onValueChange = { manualTz = it },
                        label = { Text("UTC+h") },
                        singleLine = true,
                        modifier = Modifier.weight(0.8f)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = {
                        val la = manualLat.toDoubleOrNull() ?: 28.6139
                        val lo = manualLon.toDoubleOrNull() ?: 77.2090
                        val tzVal = manualTz.toDoubleOrNull() ?: OfflineLocationHelper.resolveTimezone("", la, lo)
                        onSelect(
                            com.example.vedicjyotish.data.models.CityResult(
                                name = String.format(Locale.US, "Custom (%.2f°, %.2f°)", la, lo),
                                lat = la,
                                lon = lo,
                                tz = tzVal
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Apply Coordinates")
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            if (recentCities.isNotEmpty() && query.isBlank()) {
                Text(
                    text = "Recent Cities",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                androidx.compose.foundation.lazy.LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(recentCities, key = { it.name }) { rc ->
                        AssistChip(
                            onClick = {
                                onSelect(
                                    com.example.vedicjyotish.data.models.CityResult(
                                        name = rc.name,
                                        lat = rc.lat,
                                        lon = rc.lon,
                                        tz = rc.tz
                                    )
                                )
                            },
                            label = { Text(rc.name.substringBefore(","), maxLines = 1) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search any city or town...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(12.dp))
            LazyColumn(
                modifier = Modifier.heightIn(max = 320.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(results) { city ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelect(city) }
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = city.name,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
                            )
                            Text(
                                text = String.format(Locale.US, "%.2f°, %.2f°", city.lat, city.lon),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (city.name == currentCity) {
                            Icon(
                                Icons.Rounded.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}
