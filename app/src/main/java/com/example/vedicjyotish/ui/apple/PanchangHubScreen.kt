package com.example.vedicjyotish.ui.apple

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.vedicjyotish.data.astrology.*
import com.example.vedicjyotish.theme.*
import com.google.gson.JsonObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PanchangHubScreen(
    activeProfile: SavedBirthProfile,
    profileConfig: OfflineProfileConfig,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0=Today, 1=Calendar, 2=Muhurta
    val tabTitles = remember { listOf("Today", "Calendar", "Muhurta") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        PrimaryTabRow(
            selectedTabIndex = selectedTab,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.primary
        ) {
            tabTitles.forEachIndexed { idx, title ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1
                        )
                    }
                )
            }
        }

        when (selectedTab) {
            0 -> TodayVedicClockScreen(profileConfig = profileConfig)
            1 -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item(key = "calendar_view") {
                    HinduCalendarView(profileConfig = profileConfig)
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
            2 -> MuhurtaAndEclipsesPane(
                activeProfile = activeProfile,
                profileConfig = profileConfig
            )
        }
    }
}

private fun currentHm(): String {
    val c = Calendar.getInstance()
    return String.format(Locale.US, "%02d:%02d", c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE))
}

@Composable
private fun MuhurtaAndEclipsesPane(
    activeProfile: SavedBirthProfile,
    profileConfig: OfflineProfileConfig
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    val cal = remember { Calendar.getInstance() }
    val currentYear = cal.get(Calendar.YEAR)
    val todayStr = remember {
        String.format(
            Locale.US,
            "%02d/%02d/%04d",
            cal.get(Calendar.DAY_OF_MONTH),
            cal.get(Calendar.MONTH) + 1,
            currentYear
        )
    }

    // Default to "General" so opening Muhurta doesn't force a Saturday East-travel Disha Shoola penalty
    var selectedDateStr by remember { mutableStateOf(todayStr) }
    var showDatePicker by remember { mutableStateOf(false) }
    val selectedYear = remember(selectedDateStr) {
        selectedDateStr.split("/").getOrNull(2)?.toIntOrNull() ?: currentYear
    }
    var selectedActivity by remember { mutableStateOf("General") }
    var selectedDirection by remember { mutableStateOf("East") }
    var selectedSlot by remember { mutableStateOf("Now") }
    var liveTimeStr by remember { mutableStateOf(currentHm()) }

    val evalTime = when (selectedSlot) {
        "Morning" -> "08:00"
        "Noon" -> "12:00"
        "Evening" -> "18:00"
        else -> liveTimeStr
    }

    // Separate cached states so tapping chips doesn't recompute everything
    var birthMoonInfo by remember { mutableStateOf<Pair<String?, String?>>(null to null) }
    var muhurtaJson by remember { mutableStateOf<JsonObject?>(null) }
    var bestWindows by remember { mutableStateOf<List<Pair<String, JsonObject>>>(emptyList()) }
    var eclipseJson by remember { mutableStateOf<JsonObject?>(null) }
    var isEvalLoading by remember { mutableStateOf(true) }
    var isWindowsLoading by remember { mutableStateOf(true) }
    var isEclipsesLoading by remember { mutableStateOf(true) }

    // 1. Load natal Moon info once per profile/config
    LaunchedEffect(activeProfile, profileConfig) {
        val natalChart = runCatching {
            OfflineJyotishRepository.computeChartComplete(context, activeProfile.toBirthInput(), profileConfig)
        }.getOrNull()
        val moonIntel = natalChart?.obj("moon_intelligence")
        var nak = moonIntel?.str("nakshatra")?.takeIf { it.isNotBlank() }
        var sign = moonIntel?.str("sign", moonIntel.str("rashi", ""))?.takeIf { it.isNotBlank() }
        if (nak == null || sign == null) {
            val moonRow = natalChart?.arr("planetary_table")?.let { arr ->
                (0 until arr.size()).map { arr[it].asJsonObject }
                    .firstOrNull { it.str("name").equals("Moon", true) || it.str("planet").equals("Moon", true) }
            }
            if (nak == null) nak = moonRow?.str("nakshatra")?.takeIf { it.isNotBlank() }
            if (sign == null) sign = moonRow?.str("sign", moonRow.str("rashi", ""))?.takeIf { it.isNotBlank() }
        }
        birthMoonInfo = nak to sign
    }

    // 2. Evaluate selected moment fast (only re-runs when date, slot, activity, direction, or natal Moon changes)
    LaunchedEffect(activeProfile, profileConfig, selectedDateStr, selectedActivity, selectedDirection, evalTime, birthMoonInfo) {
        isEvalLoading = true
        val birth = activeProfile.toBirthInput()
        muhurtaJson = runCatching {
            OfflineJyotishRepository.computeMuhurtaEvaluate(
                context = context,
                date = selectedDateStr,
                time = evalTime,
                lat = birth.lat,
                lon = birth.lon,
                tz = birth.timezoneOffsetHours,
                placeName = birth.city,
                activity = selectedActivity.lowercase(Locale.US),
                direction = if (selectedActivity == "Travel") selectedDirection else "None",
                birthMoonNakshatra = birthMoonInfo.first,
                birthMoonSign = birthMoonInfo.second,
                riseSetMode = profileConfig.riseSetMode
            )
        }.getOrNull()
        isEvalLoading = false
    }

    // 3. Scan best windows across the selected date sequentially on a background thread
    //    so we never saturate the Rust/Swiss Ephemeris mutex or stutter the UI.
    LaunchedEffect(activeProfile, profileConfig, selectedDateStr, selectedActivity, selectedDirection, birthMoonInfo) {
        isWindowsLoading = true
        val birth = activeProfile.toBirthInput()
        val scanSlots = listOf("06:30", "08:30", "10:30", "12:30", "14:30", "16:30", "18:30", "20:30")
        val scanned = withContext(Dispatchers.Default) {
            scanSlots.mapNotNull { slotTime ->
                runCatching {
                    slotTime to OfflineJyotishRepository.computeMuhurtaEvaluate(
                        context = context,
                        date = selectedDateStr,
                        time = slotTime,
                        lat = birth.lat,
                        lon = birth.lon,
                        tz = birth.timezoneOffsetHours,
                        placeName = birth.city,
                        activity = selectedActivity.lowercase(Locale.US),
                        direction = if (selectedActivity == "Travel") selectedDirection else "None",
                        birthMoonNakshatra = birthMoonInfo.first,
                        birthMoonSign = birthMoonInfo.second,
                        riseSetMode = profileConfig.riseSetMode
                    )
                }.getOrNull()
            }.sortedByDescending { it.second.num("score", 0.0) }
                .take(3)
        }
        bestWindows = scanned
        isWindowsLoading = false
    }

    // 4. Load eclipses once per year/location
    LaunchedEffect(selectedYear, activeProfile.lat, activeProfile.lon, activeProfile.timezoneOffsetHours) {
        isEclipsesLoading = true
        eclipseJson = runCatching {
            OfflineJyotishRepository.computeEclipses(
                context = context,
                year = selectedYear,
                lat = activeProfile.lat,
                lon = activeProfile.lon,
                tz = activeProfile.timezoneOffsetHours
            )
        }.getOrNull()
        isEclipsesLoading = false
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "muhurta_header") {
            VedicSectionHeader("Muhurta • $selectedDateStr ($evalTime)")
            Text(
                text = "${activeProfile.name} • ${activeProfile.city.substringBefore(",")}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            // Any-day date picker row
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = false,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        showDatePicker = true
                    },
                    leadingIcon = {
                        Icon(
                            Icons.Rounded.Event,
                            contentDescription = "Pick date",
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text(if (selectedDateStr == todayStr) "Change Date ($selectedDateStr)" else selectedDateStr) }
                )
                if (selectedDateStr != todayStr) {
                    FilterChip(
                        selected = true,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            selectedDateStr = todayStr
                        },
                        label = { Text("Back to Today") }
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            val slots = listOf("Now", "Morning", "Noon", "Evening")
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                slots.forEach { slot ->
                    FilterChip(
                        selected = selectedSlot == slot,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            if (slot == "Now") liveTimeStr = currentHm()
                            selectedSlot = slot
                        },
                        label = { Text(if (slot == "Now") "Now ($liveTimeStr)" else slot) }
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            val activities = listOf("General", "Travel", "Business", "Marriage", "Education", "Medical", "Property")
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                activities.forEach { act ->
                    FilterChip(
                        selected = selectedActivity == act,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            selectedActivity = act
                        },
                        label = { Text(act) }
                    )
                }
            }
            if (selectedActivity == "Travel") {
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("East", "West", "North", "South").forEach { dir ->
                        FilterChip(
                            selected = selectedDirection == dir,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                selectedDirection = dir
                            },
                            label = { Text("Direction: $dir") }
                        )
                    }
                }
            }
        }

        if (isEvalLoading) {
            item(key = "muhurta_loading") { VedicShimmerCard(lineCount = 6) }
        } else if (muhurtaJson == null) {
            item(key = "muhurta_error") { VedicUnavailableCard("Muhurta Evaluation") }
        } else {
            item(key = "muhurta_card") {
                val m = muhurtaJson!!
                val score = m.num("score", 0.0).toInt()
                val quality = m.str("quality", "—")
                val scoreColor = when {
                    score >= 70 -> AppleGreen
                    score >= 50 -> AppleOrange
                    else -> AppleRed
                }
                val tara = m.obj("tarabala")
                val chandra = m.obj("chandrabala")
                val shoola = m.obj("disha_shoola")
                val slotsObj = m.obj("slots")
                val positives = m.arr("positive_factors")?.mapNotNull { it.asString.takeIf(String::isNotBlank) }.orEmpty()
                val negatives = m.arr("negative_factors")?.mapNotNull { it.asString.takeIf(String::isNotBlank) }.orEmpty()

                AppleGroupedCard {
                    // Top verdict banner: Quality + Score side by side with room to breathe
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = "Quality",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = quality,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = scoreColor
                            )
                        }
                        Surface(
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                            color = scoreColor.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = "$score / 100",
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = scoreColor,
                                maxLines = 1
                            )
                        }
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 10.dp),
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                    )

                    @Composable
                    fun MuhurtaDetailBlock(
                        label: String,
                        value: String,
                        subText: String? = null,
                        valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
                        showDivider: Boolean = true
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = value,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = valueColor
                            )
                            if (!subText.isNullOrBlank()) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = subText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (showDivider) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(vertical = 8.dp),
                                    thickness = 0.5.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                                )
                            }
                        }
                    }

                    if (tara != null) {
                        val tName = tara.str("tara_name", "—")
                        val tNum = tara.intVal("tara_number", 0)
                        val tFav = tara.bool("is_favorable", false)
                        val tDesc = tara.str("description", "")
                        MuhurtaDetailBlock(
                            label = "Tarabala",
                            value = if (tNum > 0) "$tName (#$tNum)" else tName,
                            subText = tDesc,
                            valueColor = if (tFav) AppleGreen else AppleRed
                        )
                    }
                    if (chandra != null) {
                        val cHouse = chandra.intVal("house_from_moon", 0)
                        val cFav = chandra.bool("is_favorable", false)
                        val cDesc = chandra.str("description", "")
                        val cTitle = if (cHouse > 0) {
                            "${if (cFav) "Auspicious" else "Inauspicious"} — House $cHouse from natal Moon"
                        } else {
                            if (cFav) "Auspicious" else "Inauspicious"
                        }
                        MuhurtaDetailBlock(
                            label = "Chandrabala",
                            value = cTitle,
                            subText = cDesc,
                            valueColor = if (cFav) AppleGreen else AppleRed
                        )
                    }
                    if (shoola != null) {
                        val forbidden = shoola.str("forbidden_direction", "—")
                        val conflict = shoola.bool("has_conflict", false)
                        val mitigation = shoola.str("mitigation", "")
                        MuhurtaDetailBlock(
                            label = "Disha Shoola",
                            value = if (conflict) "Conflict — avoid travelling $forbidden" else "Clear (avoid $forbidden)",
                            subText = if (conflict) mitigation else null,
                            valueColor = if (conflict) AppleRed else AppleGreen
                        )
                    }
                    if (slotsObj != null) {
                        val inRahu = slotsObj.bool("is_in_rahu_kaal", false)
                        val inAbhijit = slotsObj.bool("is_in_abhijit", false)
                        val slotTitle = when {
                            inRahu -> "Currently in Rahu Kaal"
                            inAbhijit -> "Currently in Abhijit Muhurta"
                            else -> "Abhijit Muhurta & Rahu Kaal"
                        }
                        val slotValue = "Abhijit: ${slotsObj.str("abhijit_muhurat", "—")}\n" +
                            "Rahu Kaal: ${slotsObj.str("rahu_kaal", "—")}"
                        MuhurtaDetailBlock(
                            label = slotTitle,
                            value = slotValue,
                            valueColor = if (inRahu) AppleRed else if (inAbhijit) AppleGreen else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    MuhurtaDetailBlock(
                        label = "Recommendation",
                        value = m.str("recommendation", "—"),
                        showDivider = false
                    )
                }

                if (positives.isNotEmpty() || negatives.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    AppleGroupedCard {
                        if (positives.isNotEmpty()) {
                            Text(
                                text = "Favorable Factors",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = AppleGreen
                            )
                            Spacer(Modifier.height(4.dp))
                            positives.take(5).forEach { factor ->
                                Text(
                                    text = "• $factor",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        if (negatives.isNotEmpty()) {
                            if (positives.isNotEmpty()) Spacer(Modifier.height(10.dp))
                            Text(
                                text = "Cautions",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = AppleRed
                            )
                            Spacer(Modifier.height(4.dp))
                            negatives.take(5).forEach { factor ->
                                Text(
                                    text = "• $factor",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }

        item(key = "best_windows") {
            val dayLabel = if (selectedDateStr == todayStr) "Today" else selectedDateStr
            VedicSectionHeader("Best Windows • $dayLabel ($selectedActivity)")
            if (isWindowsLoading) {
                VedicShimmerCard(lineCount = 3)
            } else if (bestWindows.isNotEmpty()) {
                AppleGroupedCard {
                    bestWindows.forEachIndexed { idx, (slotTime, obj) ->
                        val sc = obj.num("score", 0.0).toInt()
                        val qual = obj.str("quality", "—")
                        val badgeColor = if (sc >= 70) AppleGreen else if (sc >= 50) AppleOrange else AppleRed
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                    Text(
                                        text = slotTime,
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = qual,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = badgeColor
                                    )
                                }
                                Surface(
                                    shape = androidx.compose.foundation.shape.RoundedCornerShape(10.dp),
                                    color = badgeColor.copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        text = "$sc/100",
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = badgeColor,
                                        maxLines = 1
                                    )
                                }
                            }
                            if (idx < bestWindows.size - 1) {
                                HorizontalDivider(
                                    thickness = 0.5.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                                )
                            }
                        }
                    }
                }
            }
        }

        item(key = "eclipses_header") {
            VedicSectionHeader("Eclipses ($selectedYear)")
            if (isEclipsesLoading) {
                VedicShimmerCard(lineCount = 4)
            } else if (eclipseJson == null) {
                VedicUnavailableCard("Eclipses")
            } else {
                AppleGroupedCard {
                    val list = eclipseJson!!.arr("eclipses")
                    if (list == null || list.size() == 0) {
                        Text(
                            "No eclipses found for $selectedYear.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        for (i in 0 until list.size()) {
                            val e = list[i].asJsonObject
                            val title = "${e.str("kind", "")} • ${e.str("eclipse_type", "")}".trim(' ', '•')
                            val localTime = e.str("maximum_local", e.str("date", "—"))
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = title.ifBlank { "Eclipse" },
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = localTime,
                                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                if (i < list.size() - 1) {
                                    HorizontalDivider(
                                        thickness = 0.5.dp,
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showDatePicker) {
        VedicDatePickerDialog(
            initial = selectedDateStr,
            onConfirm = { picked -> selectedDateStr = picked },
            onDismiss = { showDatePicker = false }
        )
    }
}
