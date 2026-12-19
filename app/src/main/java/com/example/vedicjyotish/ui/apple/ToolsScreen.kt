package com.example.vedicjyotish.ui.apple

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.vedicjyotish.data.astrology.*
import com.example.vedicjyotish.theme.*
import com.google.gson.JsonObject
import java.util.Calendar
import java.util.Locale

@Composable
fun ToolsScreen(
    activeProfile: SavedBirthProfile,
    profileConfig: OfflineProfileConfig,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    val tools = listOf("Transits", "Guna Milan", "Muhurtha", "Varshaphal", "Calendar", "Eclipses")
    var selectedTool by remember { mutableIntStateOf(0) }
    var isComputing by remember { mutableStateOf(true) }

    var transitJson by remember { mutableStateOf<JsonObject?>(null) }
    var matchJson by remember { mutableStateOf<JsonObject?>(null) }
    var muhurtaJson by remember { mutableStateOf<JsonObject?>(null) }
    var tajakaJson by remember { mutableStateOf<JsonObject?>(null) }
    var festivalJson by remember { mutableStateOf<JsonObject?>(null) }
    var eclipseJson by remember { mutableStateOf<JsonObject?>(null) }
    var showAddPartnerDialog by remember { mutableStateOf(false) }

    val now = remember { Calendar.getInstance() }
    val todayStr = remember {
        String.format(
            Locale.US,
            "%02d/%02d/%04d",
            now.get(Calendar.DAY_OF_MONTH),
            now.get(Calendar.MONTH) + 1,
            now.get(Calendar.YEAR)
        )
    }
    val currentYear = remember { now.get(Calendar.YEAR) }
    var tajakaYear by remember { mutableIntStateOf(currentYear) }
    var partnerProfile by remember {
        mutableStateOf(
            ProfileStore.loadProfiles(context).lastOrNull() ?: activeProfile
        )
    }
    var selectedActivity by remember { mutableStateOf("Travel") }

    LaunchedEffect(selectedTool, activeProfile, profileConfig, tajakaYear, partnerProfile, selectedActivity) {
        isComputing = true
        val (_, tz, coords) = ProfileStore.getClockLocation(context)
        when (selectedTool) {
            0 -> {
                transitJson = runCatching {
                    OfflineJyotishRepository.computeTransits(
                        context,
                        activeProfile.toBirthInput(),
                        profileConfig,
                        todayStr
                    )
                }.getOrNull()
            }
            1 -> {
                matchJson = runCatching {
                    OfflineJyotishRepository.computeCompatibility(
                        context,
                        activeProfile.toBirthInput(),
                        partnerProfile.toBirthInput()
                    )
                }.getOrNull()
            }
            2 -> {
                muhurtaJson = runCatching {
                    OfflineJyotishRepository.computeMuhurtaEvaluate(
                        context = context,
                        date = todayStr,
                        time = String.format(Locale.US, "%02d:%02d", now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE)),
                        lat = coords.first,
                        lon = coords.second,
                        tz = tz,
                        placeName = "Local",
                        activity = selectedActivity,
                        direction = "North",
                        birthMoonNakshatra = null,
                        birthMoonSign = null,
                        riseSetMode = profileConfig.riseSetMode
                    )
                }.getOrNull()
            }
            3 -> {
                tajakaJson = runCatching {
                    OfflineJyotishRepository.computeTajaka(
                        context,
                        activeProfile.toBirthInput(),
                        profileConfig,
                        tajakaYear
                    )
                }.getOrNull()
            }
            4 -> {
                // Managed inside HinduCalendarView
            }
            5 -> {
                eclipseJson = runCatching {
                    OfflineJyotishRepository.computeEclipses(
                        context,
                        currentYear,
                        coords.first,
                        coords.second,
                        tz
                    )
                }.getOrNull()
            }
        }
        isComputing = false
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column {
                Text(
                    text = "Tools",
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "100% Offline • ${activeProfile.name}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item(key = "tool_chips") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                tools.forEachIndexed { idx, label ->
                    FilterChip(
                        selected = selectedTool == idx,
                        onClick = {
                            if (selectedTool != idx) {
                                haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                selectedTool = idx
                            }
                        },
                        label = { Text(label, fontWeight = FontWeight.SemiBold) },
                        shape = RoundedCornerShape(14.dp)
                    )
                }
            }
        }

        when (selectedTool) {
            0 -> {
                if (isComputing) {
                    item(key = "transits_loading") { VedicShimmerCard(lineCount = 8) }
                } else if (transitJson == null) {
                    item(key = "transits_error") { VedicUnavailableCard("Live Gochar Transits") }
                } else {
                // Live Gochar Transits
                item(key = "transits") {
                    VedicSectionHeader("Live Gochar Transits ($todayStr)")
                    AppleGroupedCard {
                        val planets = transitJson.arr("planets") ?: transitJson.arr("transit_planets")
                        val sadeSati = transitJson.obj("sade_sati")
                        if (transitJson != null) {
                            val active = sadeSati != null && (sadeSati.bool("is_active") || sadeSati.bool("active"))
                            AppleKeyValueRow(
                                label = "Sade Sati",
                                value = if (active) "Active (${sadeSati!!.str("phase", "")})" else "Not Active",
                                valueColor = if (active) AppleOrange else AppleGreen,
                                showDivider = planets != null && planets.size() > 0
                            )
                        }
                        if (planets != null) {
                            for (i in 0 until planets.size()) {
                                val p = planets[i].asJsonObject
                                val hLagna = p.intVal("house_from_lagna", p.intVal("house"))
                                val hMoon = p.intVal("house_from_moon")
                                AppleKeyValueRow(
                                    label = "${p.str("name")}${if (p.bool("is_retrograde") || p.bool("retrograde")) " [R]" else ""}",
                                    value = "${fullSignName(p.str("sign"))} • L-H$hLagna / M-H$hMoon",
                                    showDivider = i < planets.size() - 1
                                )
                            }
                        }
                    }
                }
                }
            }

            1 -> {
                // Guna Milan Compatibility
                item(key = "guna_partner") {
                    val profiles = remember(showAddPartnerDialog, partnerProfile) {
                        ProfileStore.loadProfiles(context)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        VedicSectionHeader("Ashtakoota Guna Milan")
                        FilledTonalButton(
                            onClick = { showAddPartnerDialog = true },
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add Partner", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    AppleGroupedCard {
                        AppleKeyValueRow(
                            label = "Person 1",
                            value = "${activeProfile.name} (${activeProfile.date})"
                        )
                        AppleKeyValueRow(
                            label = "Person 2",
                            value = "${partnerProfile.name} (${partnerProfile.date})",
                            showDivider = profiles.isNotEmpty()
                        )
                        if (profiles.isNotEmpty()) {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "Select Partner Profile",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                profiles.forEach { p ->
                                    FilterChip(
                                        selected = p.id == partnerProfile.id,
                                        onClick = {
                                            if (p.id != partnerProfile.id) {
                                                haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                                partnerProfile = p
                                            }
                                        },
                                        label = { Text(p.name) },
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                if (isComputing) {
                    item(key = "guna_loading") { VedicShimmerCard(lineCount = 6) }
                } else if (matchJson == null) {
                    item(key = "guna_error") { VedicUnavailableCard("Guna Milan") }
                } else if (matchJson != null) {
                    item {
                        val score = matchJson.num("total_score", matchJson.num("score", 0.0))
                        val maxScore = matchJson.num("max_score", 36.0).coerceAtLeast(1.0)
                        val progress = (score / maxScore).toFloat().coerceIn(0f, 1f)
                        val verdictText = matchJson.str("verdict", matchJson.str("recommendation", "")).ifBlank {
                            when {
                                score >= 25.0 -> "Excellent Match"
                                score >= 18.0 -> "Good / Recommended"
                                else -> "Low Ashtakoota Score"
                            }
                        }
                        val scoreColor = when {
                            score >= 25.0 -> AppleGreen
                            score >= 18.0 -> AppleOrange
                            else -> AppleRed
                        }
                        AppleGroupedCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("TOTAL COMPATIBILITY", style = MaterialTheme.typography.labelSmall)
                                VedicBadge(text = verdictText, accentColor = scoreColor)
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = String.format(Locale.US, "%.1f / %.0f", score, maxScore),
                                style = MaterialTheme.typography.displaySmall,
                                color = scoreColor
                            )
                            Spacer(Modifier.height(8.dp))
                            val animatedProgress by animateFloatAsState(
                                targetValue = progress,
                                animationSpec = tween(durationMillis = 700),
                                label = "guna_score_progress"
                            )
                            LinearProgressIndicator(
                                progress = { animatedProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = scoreColor,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                            val kootasObj = matchJson.obj("kootas")
                            val kootasArr = matchJson.arr("kootas")
                            if (kootasObj != null) {
                                Spacer(Modifier.height(12.dp))
                                val keys = kootasObj.keySet().toList()
                                keys.forEachIndexed { idx, name ->
                                    val k = kootasObj.obj(name)
                                    val kScore = k.num("score")
                                    val kMax = k.num("max", k.num("max_score"))
                                    AppleKeyValueRow(
                                        label = name.replaceFirstChar { it.uppercase() },
                                        value = "$kScore / $kMax",
                                        valueColor = if (kScore >= kMax * 0.5) MaterialTheme.colorScheme.onSurface else AppleOrange,
                                        showDivider = idx < keys.size - 1
                                    )
                                }
                            } else if (kootasArr != null) {
                                Spacer(Modifier.height(12.dp))
                                for (i in 0 until kootasArr.size()) {
                                    val k = kootasArr[i].asJsonObject
                                    AppleKeyValueRow(
                                        label = k.str("name"),
                                        value = "${k.num("score")} / ${k.num("max_score", k.num("max"))}",
                                        showDivider = i < kootasArr.size() - 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                // Muhurtha Evaluator
                if (isComputing) {
                    item(key = "muhurtha_loading") { VedicShimmerCard(lineCount = 6) }
                } else if (muhurtaJson == null) {
                    item(key = "muhurtha_error") { VedicUnavailableCard("Muhurtha Evaluation") }
                } else {
                item(key = "muhurtha") {
                    val activities = listOf("Travel", "Business", "Marriage", "Education", "Medical", "Property")
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        activities.forEach { act ->
                            FilterChip(
                                selected = selectedActivity == act,
                                onClick = {
                                    if (selectedActivity != act) {
                                        haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                        selectedActivity = act
                                    }
                                },
                                label = { Text(act) }
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    AppleGroupedCard {
                        AppleKeyValueRow(
                            label = "Quality",
                            value = muhurtaJson.str("quality", muhurtaJson.str("verdict", "—")),
                            valueColor = MaterialTheme.colorScheme.primary
                        )
                        AppleKeyValueRow(
                            label = "Score",
                            value = muhurtaJson.num("score", 0.0).toString()
                        )
                        AppleKeyValueRow(
                            label = "Tarabala",
                            value = muhurtaJson.obj("tarabala").str("name", muhurtaJson.str("tarabala", "—"))
                        )
                        AppleKeyValueRow(
                            label = "Recommendation",
                            value = muhurtaJson.str("recommendation", "—"),
                            showDivider = false
                        )
                    }
                }
                }
            }

            3 -> {
                // Tajaka Annual Varshaphal
                item(key = "tajaka_header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        VedicSectionHeader("Varshaphal ($tajakaYear)")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                    tajakaYear--
                                }
                            ) { Text("-1Y") }
                            OutlinedButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                    tajakaYear++
                                }
                            ) { Text("+1Y") }
                        }
                    }
                }
                if (isComputing) {
                    item(key = "tajaka_loading") { VedicShimmerCard(lineCount = 5) }
                } else if (tajakaJson == null) {
                    item(key = "tajaka_error") { VedicUnavailableCard("Varshaphal") }
                } else {
                item(key = "tajaka") {
                    AppleGroupedCard {
                        val praveshArr = tajakaJson.arr("varsha_pravesh_local")
                        val praveshStr = if (praveshArr != null && praveshArr.size() >= 2) {
                            val d = praveshArr[0]
                            val datePart = if (d.isJsonArray && d.asJsonArray.size() >= 3) {
                                val a = d.asJsonArray
                                String.format(Locale.US, "%04d-%02d-%02d", a[0].asInt, a[1].asInt, a[2].asInt)
                            } else d.asString
                            "$datePart ${praveshArr[1].asString}"
                        } else {
                            tajakaJson.str("pravesh_time", tajakaJson.str("pravesh", "—"))
                        }
                        AppleKeyValueRow(label = "Varsha Pravesh", value = praveshStr)
                        AppleKeyValueRow(label = "Annual Lagna", value = fullSignName(tajakaJson.obj("annual_lagna").str("sign", tajakaJson.str("lagna", "—"))))
                        AppleKeyValueRow(label = "Muntha", value = fullSignName(tajakaJson.obj("muntha").str("sign", "—")))
                        AppleKeyValueRow(
                            label = "Lord of Year",
                            value = tajakaJson.str("lord_of_the_year_raw", tajakaJson.str("lord_of_the_year", tajakaJson.str("varshesha", "—"))),
                            showDivider = false
                        )
                    }
                }
                }
            }

            4 -> {
                item(key = "hindu_calendar") {
                    HinduCalendarView(profileConfig = profileConfig)
                }
            }

            5 -> {
                // Eclipses
                if (isComputing) {
                    item(key = "eclipses_loading") { VedicShimmerCard(lineCount = 4) }
                } else if (eclipseJson == null) {
                    item(key = "eclipses_error") { VedicUnavailableCard("Eclipses") }
                } else {
                item(key = "eclipses") {
                    VedicSectionHeader("Eclipses ($currentYear)")
                    AppleGroupedCard {
                        val list = eclipseJson.arr("eclipses")
                        if (list == null || list.size() == 0) {
                            Text(
                                "No eclipses visible or found for $currentYear.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            for (i in 0 until list.size()) {
                                val e = list[i].asJsonObject
                                AppleKeyValueRow(
                                    label = "${e.str("kind", "")} • ${e.str("eclipse_type", "")}".trim(),
                                    value = e.str("maximum_local", e.str("date", "")),
                                    showDivider = i < list.size() - 1
                                )
                            }
                        }
                    }
                }
                }
            }
        }

        item(key = "bottom_space") { Spacer(Modifier.height(16.dp)) }
    }

    if (showAddPartnerDialog) {
        AddPartnerChartDialog(
            onDismiss = { showAddPartnerDialog = false },
            onConfirm = { newPartner ->
                val list = ProfileStore.loadProfiles(context).toMutableList()
                list.add(newPartner)
                ProfileStore.saveProfiles(context, list)
                partnerProfile = newPartner
                showAddPartnerDialog = false
            }
        )
    }
}

@Composable
private fun AddPartnerChartDialog(
    onDismiss: () -> Unit,
    onConfirm: (SavedBirthProfile) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var date by remember { mutableStateOf("15/08/1995") }
    var time by remember { mutableStateOf("09:30") }
    var city by remember { mutableStateOf("New Delhi, Delhi, India") }
    var lat by remember { mutableDoubleStateOf(28.6139) }
    var lon by remember { mutableDoubleStateOf(77.2090) }
    var tz by remember { mutableDoubleStateOf(5.5) }
    var showCityPicker by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Partner Birth Chart") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Partner Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                PickerFieldRow(
                    label = "Birth Date",
                    value = date,
                    icon = Icons.Rounded.Event,
                    onClick = { showDatePicker = true }
                )
                PickerFieldRow(
                    label = "Birth Time (24h)",
                    value = time,
                    icon = Icons.Rounded.Schedule,
                    onClick = { showTimePicker = true }
                )
                OutlinedButton(
                    onClick = { showCityPicker = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(city.substringBefore(","), maxLines = 1)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val finalName = name.trim().ifBlank { "Partner" }
                    onConfirm(
                        SavedBirthProfile(
                            name = finalName,
                            date = date.trim(),
                            time = time.trim(),
                            city = city,
                            lat = lat,
                            lon = lon,
                            timezoneOffsetHours = tz
                        )
                    )
                }
            ) {
                Text("Match & Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )

    if (showDatePicker) {
        VedicDatePickerDialog(
            initial = date,
            onConfirm = { date = it },
            onDismiss = { showDatePicker = false }
        )
    }

    if (showTimePicker) {
        VedicTimePickerDialog(
            initial = time,
            onConfirm = { time = it },
            onDismiss = { showTimePicker = false }
        )
    }

    if (showCityPicker) {
        OfflineCityPickerSheet(
            currentCity = city,
            onDismiss = { showCityPicker = false },
            onSelect = { selected ->
                city = selected.name
                lat = selected.lat
                lon = selected.lon
                tz = selected.tz
                showCityPicker = false
            }
        )
    }
}
