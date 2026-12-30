package com.example.vedicjyotish.ui.apple

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.vedicjyotish.data.astrology.*
import com.example.vedicjyotish.theme.*
import com.google.gson.JsonObject
import java.util.Locale

private val VARGA_OPTIONS = listOf(
    "D1", "D2", "D3", "D4", "D7", "D9", "D10", "D12",
    "D16", "D20", "D24", "D27", "D30", "D40", "D45", "D60"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KundliScreen(
    activeProfile: SavedBirthProfile,
    profileConfig: OfflineProfileConfig,
    onProfileSelected: (SavedBirthProfile) -> Unit,
    onProfileSaved: (SavedBirthProfile) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var chartJson by remember { mutableStateOf<JsonObject?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    var selectedSubTab by remember { mutableIntStateOf(0) } // 0=Charts, 1=Planets, 2=Strength, 3=Yogas, 4=Special
    var chartStyle by remember { mutableStateOf(ProfileStore.getDefaultChartStyle(context)) }
    var selectedVarga by remember { mutableStateOf("D1") }
    var showTransitsOnChart by remember { mutableStateOf(false) }
    var transitsJson by remember { mutableStateOf<JsonObject?>(null) }
    var d2OverrideJson by remember { mutableStateOf<JsonObject?>(null) }
    var inspectedHouse by remember { mutableStateOf<ChartHouseData?>(null) }
    var inspectedPlanet by remember { mutableStateOf<JsonObject?>(null) }
    var showProfileSheet by remember { mutableStateOf(false) }
    var showAddProfileDialog by remember { mutableStateOf(false) }
    var editingProfile by remember { mutableStateOf<SavedBirthProfile?>(null) }
    var showStoryWalkthrough by remember { mutableStateOf(false) }
    val todayStr = remember {
        val cal = java.util.Calendar.getInstance()
        String.format(
            Locale.US, "%02d/%02d/%04d",
            cal.get(java.util.Calendar.DAY_OF_MONTH),
            cal.get(java.util.Calendar.MONTH) + 1,
            cal.get(java.util.Calendar.YEAR)
        )
    }

    LaunchedEffect(activeProfile, profileConfig) {
        val cacheKey = "chart_${activeProfile.id}_${profileConfig.hashCode()}.json"
        val cacheFile = java.io.File(context.cacheDir, cacheKey)
        // Instant launch: read & parse cached chart on Dispatchers.IO so UI stays smooth
        val cachedObj = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                if (cacheFile.exists()) {
                    com.google.gson.JsonParser.parseString(cacheFile.readText()).asJsonObject
                } else null
            }.getOrNull()
        }
        if (cachedObj != null) {
            chartJson = cachedObj
            isLoading = false
        } else {
            isLoading = true
        }
        errorMsg = null
        d2OverrideJson = null
        runCatching {
            val birth = activeProfile.toBirthInput()
            val c = OfflineJyotishRepository.computeChartComplete(context, birth, profileConfig)
            chartJson = c
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching { cacheFile.writeText(c.toString()) }
            }
            val prefs = context.getSharedPreferences("vedic_story_prefs", android.content.Context.MODE_PRIVATE)
            val seenKey = "seen_${activeProfile.id}"
            if (!prefs.getBoolean(seenKey, false)) {
                prefs.edit().putBoolean(seenKey, true).apply()
                showStoryWalkthrough = true
            }
        }.onFailure {
            if (chartJson == null) {
                errorMsg = it.message ?: "Calculation failed"
            }
        }
        isLoading = false
    }

    LaunchedEffect(showTransitsOnChart, activeProfile, profileConfig) {
        if (showTransitsOnChart && transitsJson == null) {
            transitsJson = runCatching {
                OfflineJyotishRepository.computeTransits(
                    context, activeProfile.toBirthInput(), profileConfig, todayStr
                )
            }.getOrNull()
        }
    }

    LaunchedEffect(selectedVarga, profileConfig.d2Method, activeProfile, profileConfig) {
        if (selectedVarga == "D2") {
            d2OverrideJson = runCatching {
                OfflineJyotishRepository.computeDivisional(
                    context, activeProfile.toBirthInput(), profileConfig, "D2", profileConfig.d2Method
                ).obj("chart")
            }.getOrNull()
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header + Profile Switcher Pill
        item(key = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Kundli",
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${activeProfile.name} • ${activeProfile.date} ${activeProfile.time}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                FilledTonalButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        showProfileSheet = true
                    },
                    shape = RoundedCornerShape(20.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Rounded.Person, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Profiles", fontSize = 13.sp)
                }
            }
        }

        // Sub-navigation segmented control
        item(key = "sub_tabs") {
            VedicSegmentedControl(
                options = listOf("Charts", "Planets", "Strength", "Yogas", "Special"),
                selectedIndex = selectedSubTab,
                onOptionSelected = { selectedSubTab = it },
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (isLoading) {
            // Skeleton mirroring the real layout — no spinner, no layout jump
            item(key = "loading_summary") { VedicShimmerCard(lineCount = 2) }
            item(key = "loading_chart") { VedicShimmerCard(lineCount = 9) }
        } else if (errorMsg != null) {
            item(key = "error") {
                AppleGroupedCard {
                    Text(
                        text = errorMsg ?: "",
                        color = AppleRed,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        } else if (chartJson != null) {
            val chart = chartJson!!
            when (selectedSubTab) {
                0 -> {
                    // Ascendant & Moon Quick Summary
                    item(key = "asc_moon") {
                        val asc = chart.obj("ascendant")
                        val moonRow = chart.obj("moon") ?: chart.arr("planetary_table")?.let { arr ->
                            (0 until arr.size()).map { arr[it].asJsonObject }
                                .firstOrNull { it.str("name").equals("Moon", true) }
                        }
                        val ascSignFull = fullSignName(asc.str("sign"))
                        val ascDeg = asc.num("sign_degree", asc.num("degree") % 30.0)
                        val moonSignFull = fullSignName(moonRow.str("sign"))
                        val moonNak = moonRow.str("nakshatra").ifBlank { "—" }
                        AppleGroupedCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "ASCENDANT (LAGNA)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        "$ascSignFull ${String.format(Locale.US, "%.2f°", ascDeg)}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 2
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    horizontalAlignment = Alignment.End
                                ) {
                                    Text(
                                        "JANMA RASHI",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        "$moonSignFull • $moonNak",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        textAlign = TextAlign.End,
                                        maxLines = 2
                                    )
                                }
                            }
                        }
                    }

                    // North / South + Varga Selector + Inline Gochar Toggle
                    item(key = "varga_chart") {
                        val transitBySign = remember(showTransitsOnChart, transitsJson) {
                            if (!showTransitsOnChart || transitsJson == null) {
                                emptyMap()
                            } else {
                                val tPlanets = transitsJson!!.arr("transit_planets")
                                    ?: transitsJson!!.arr("planets")
                                val map = mutableMapOf<Int, MutableList<ChartPlanetEntry>>()
                                if (tPlanets != null) {
                                    for (i in 0 until tPlanets.size()) {
                                        val tp = tPlanets[i].asJsonObject
                                        val name = tp.str("name", "")
                                        val sign = tp.str("sign", "")
                                        if (name.isNotBlank() && sign.isNotBlank()) {
                                            val sIdx = signNumber(sign) - 1
                                            val short = when (name.lowercase()) {
                                                "sun" -> "Su"
                                                "moon" -> "Mo"
                                                "mars" -> "Ma"
                                                "mercury" -> "Me"
                                                "jupiter" -> "Ju"
                                                "venus" -> "Ve"
                                                "saturn" -> "Sa"
                                                "rahu" -> "Ra"
                                                "ketu" -> "Ke"
                                                else -> name.take(2)
                                            }
                                            val deg = if (tp.has("sign_degree")) tp.num("sign_degree") else (tp.num("degree") % 30.0)
                                            map.getOrPut(sIdx) { mutableListOf() }.add(
                                                ChartPlanetEntry(
                                                    name = name,
                                                    shortName = short,
                                                    signDegree = deg,
                                                    isRetrograde = tp.bool("retrograde"),
                                                    isTransit = true
                                                )
                                            )
                                        }
                                    }
                                }
                                map
                            }
                        }
                        val activeD2Override = if (selectedVarga == "D2") d2OverrideJson else null
                        val houses = remember(chart, selectedVarga, transitBySign, activeD2Override) {
                            buildChartHouses(
                                chart = chart,
                                varga = selectedVarga,
                                transitBySign = transitBySign,
                                overrideVargaObj = activeD2Override
                            )
                        }
                        val vargaLagna = remember(chart, selectedVarga, activeD2Override) {
                            if (selectedVarga == "D1") {
                                val asc = chart.obj("ascendant")
                                val s = fullSignName(asc.str("sign"))
                                val d = if (asc?.has("sign_degree") == true) asc.num("sign_degree") else (asc.num("degree") % 30.0)
                                "$s ${String.format(Locale.US, "%.2f°", d)}"
                            } else {
                                val l = (activeD2Override ?: chart.obj("divisional_charts").obj(selectedVarga)).obj("lagna")
                                val s = fullSignName(l.str("sign"))
                                val d = l.num("sign_degree", 0.0)
                                if (s.isNotBlank()) "$s ${String.format(Locale.US, "%.2f°", d)}" else ""
                            }
                        }
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "$selectedVarga Chart",
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1
                                )
                                if (vargaLagna.isNotBlank()) {
                                    Text(
                                        "Lagna: $vargaLagna",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = showTransitsOnChart,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                        showTransitsOnChart = !showTransitsOnChart
                                    },
                                    label = { Text("Gochar", fontSize = 12.sp, maxLines = 1) },
                                    shape = RoundedCornerShape(12.dp)
                                )
                                VedicSegmentedControl(
                                    options = listOf("North", "South", "East"),
                                    selectedIndex = when {
                                        chartStyle.equals("South", true) -> 1
                                        chartStyle.equals("East", true) -> 2
                                        else -> 0
                                    },
                                    onOptionSelected = { idx ->
                                        val s = when (idx) {
                                            1 -> "South"
                                            2 -> "East"
                                            else -> "North"
                                        }
                                        chartStyle = s
                                        ProfileStore.setDefaultChartStyle(context, s)
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            VARGA_OPTIONS.forEach { v ->
                                val selected = v == selectedVarga
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        if (!selected) {
                                            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                            selectedVarga = v
                                        }
                                    },
                                    label = { Text(v, fontWeight = FontWeight.SemiBold) },
                                    shape = RoundedCornerShape(14.dp)
                                )
                            }
                        }

                        Spacer(Modifier.height(12.dp))

                        AppleKundliChart(
                            houses = houses,
                            style = chartStyle,
                            vargaLabel = selectedVarga,
                            onHouseClick = { hd ->
                                haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                inspectedHouse = hd
                            }
                        )

                        Spacer(Modifier.height(8.dp))

                        val interp = chart.obj("interpretations")
                        val vargaDesc = interp?.obj("varga_principles")?.str(selectedVarga).orEmpty()
                        if (vargaDesc.isNotBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.06f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = vargaDesc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AssistChip(
                                onClick = { showStoryWalkthrough = true },
                                label = { Text("Story", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                            )
                            AssistChip(
                                onClick = { ChartExportHelper.copyForAi(context, chart, activeProfile) },
                                label = { Text("Copy AI", fontSize = 12.sp) }
                            )
                            AssistChip(
                                onClick = { ChartExportHelper.shareTxt(context, chart, activeProfile) },
                                label = { Text("TXT", fontSize = 12.sp) }
                            )
                            AssistChip(
                                onClick = { ChartExportHelper.printPdf(context, chart, activeProfile) },
                                label = { Text("PDF", fontSize = 12.sp) }
                            )
                        }

                        // Sade Sati Status Card (compact, beginner-friendly)
                        val sadeObj = chart.obj("sade_sati")
                        if (sadeObj != null) {
                            val active = sadeObj.bool("active")
                            val phase = sadeObj.str("phase", "")
                            Spacer(Modifier.height(10.dp))
                            Surface(
                                color = if (active) AppleOrange.copy(alpha = 0.12f) else AppleGreen.copy(alpha = 0.10f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (active) {
                                            "Sade Sati Active${if (phase.isNotBlank()) " ($phase)" else ""}"
                                        } else {
                                            "Sade Sati: Not Active"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (active) AppleOrange else AppleGreen
                                    )
                                    Text(
                                        text = "Saturn vs Moon",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                1 -> {
                    // Planetary Table
                    item(key = "planetary_table") {
                        VedicSectionHeader("Planetary Positions (D1)")
                        AppleGroupedCard {
                            val rows = chart.arr("planetary_table")
                            if (rows != null) {
                                for (i in 0 until rows.size()) {
                                    val p = rows[i].asJsonObject
                                    val flags = buildList {
                                        if (p.bool("retrograde")) add("R")
                                        if (p.bool("combust")) add("C")
                                    }.joinToString(",")
                                    val flagSuffix = if (flags.isNotBlank()) " [$flags]" else ""
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                                inspectedPlanet = p
                                            }
                                    ) {
                                        AppleKeyValueRow(
                                            label = "${p.str("name")}$flagSuffix • H${p.intVal("house")}",
                                            value = "${p.str("sign")} • ${p.str("nakshatra")} P${p.intVal("nakshatra_pada", p.intVal("pada", 1))}",
                                            valueColor = when {
                                                p.str("dignity").contains("Exalted", true) -> AppleGreen
                                                p.str("dignity").contains("Debilitated", true) -> AppleRed
                                                else -> MaterialTheme.colorScheme.onSurface
                                            },
                                            showDivider = i < rows.size() - 1
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Bhava Chalit
                    item(key = "bhava_chalit") {
                        val bhava = chart.obj("bhava_chalit")
                        val spans = bhava.arr("houses") ?: bhava.arr("bhavas")
                        if (spans != null && spans.size() > 0) {
                            VedicSectionHeader("Bhava Chalit Cusps")
                            AppleGroupedCard {
                                for (i in 0 until spans.size()) {
                                    val b = spans[i].asJsonObject
                                    val planets = b.arr("planets")?.let { arr ->
                                        (0 until arr.size()).joinToString(", ") { arr[it].asString }
                                    } ?: "Empty"
                                    val madhyaSign = b.obj("madhya").str("sign", b.str("sign"))
                                    AppleKeyValueRow(
                                        label = "Bhava ${b.intVal("house", i + 1)}${if (madhyaSign.isNotBlank()) " (${fullSignName(madhyaSign)})" else ""}",
                                        value = planets.ifBlank { "Empty" },
                                        showDivider = i < spans.size() - 1
                                    )
                                }
                            }
                        }
                    }
                }

                2 -> {
                    // Strength: Shadbala + Bhava Bala + Ashtakavarga + Vimshopaka
                    item(key = "shadbala") {
                        val strength = chart.obj("strength")
                        val shadbala = strength.obj("shadbala")
                        val planetBalas = shadbala.obj("planet_balas") ?: shadbala

                        VedicSectionHeader("Shadbala (Planetary Strength)")
                        AppleGroupedCard {
                            if (planetBalas != null) {
                                val keys = planetBalas.keySet().toList()
                                keys.forEachIndexed { idx, pName ->
                                    val info = planetBalas.obj(pName)
                                    val rupas = info.num("total_rupas", info.num("rupas", 0.0))
                                    val ratio = info.num("strength_ratio_raw", info.num("strength_ratio", 1.0))
                                    val barColor = if (ratio >= 1.0) AppleGreen else AppleOrange
                                    val frac = (ratio / 1.8).toFloat().coerceIn(0.05f, 1f)
                                    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(pName, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
                                            Text(
                                                text = String.format(Locale.US, "%.2f Rupas (%.2fx)", rupas, ratio),
                                                maxLines = 1,
                                                softWrap = false,
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontFeatureSettings = "tnum"
                                                ),
                                                color = barColor
                                            )
                                        }
                                        Spacer(Modifier.height(5.dp))
                                        LinearProgressIndicator(
                                            progress = { frac },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(6.dp)
                                                .clip(RoundedCornerShape(3.dp)),
                                            color = barColor,
                                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                                        )
                                    }
                                    if (idx < keys.size - 1) {
                                        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                                    }
                                }
                            }
                        }
                    }

                    item(key = "sav") {
                        val av = chart.obj("ashtakavarga")
                        val savObj = av.obj("sav")
                        val savArr = av.arr("sarvashtakavarga")
                        val signCodes = listOf("Ar", "Ta", "Ge", "Cn", "Le", "Vi", "Li", "Sc", "Sg", "Cp", "Aq", "Pi")
                        if (savObj != null || (savArr != null && savArr.size() == 12)) {
                            val bindusList = (0 until 12).map { i ->
                                savObj?.intVal(signCodes[i], 0) ?: savArr!![i].asInt
                            }
                            val maxB = (bindusList.maxOrNull() ?: 40).coerceAtLeast(35)
                            VedicSectionHeader("Sarvashtakavarga (SAV Bindus)")
                            AppleGroupedCard {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(148.dp)
                                        .padding(top = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.Bottom
                                ) {
                                    for (i in 0 until 12) {
                                        val b = bindusList[i]
                                        val barColor = when {
                                            b >= 30 -> AppleGreen
                                            b >= 25 -> AppleVedicAccent
                                            else -> AppleRed
                                        }
                                        val barFrac = (b.toFloat() / maxB.toFloat()).coerceIn(0.12f, 1f)
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Bottom
                                        ) {
                                            Text(
                                                text = "$b",
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                color = barColor,
                                                maxLines = 1
                                            )
                                            Spacer(Modifier.height(4.dp))
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth(0.75f)
                                                    .height((96f * barFrac).dp)
                                                    .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                                    .background(barColor)
                                            )
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                text = signCodes[i],
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                3 -> {
                    // Key classical yogas + Dosha checks (card-ready Rust interpretations)
                    item(key = "yogas_list") {
                        val yogaCards = resolveKeyYogas(chart)
                        VedicSectionHeader(
                            if (yogaCards.usingFallback) "Top Detected Yogas" else "Key Classical Yogas"
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (yogaCards.items.isEmpty()) {
                                AppleGroupedCard {
                                    Text(
                                        "No classical yoga combination is highlighted for this chart.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            } else {
                                yogaCards.items.forEach { yc ->
                                    AppleGroupedCard {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = yc.title,
                                                modifier = Modifier.weight(1f),
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            VedicBadge(
                                                text = if (yogaCards.usingFallback) "Top ${yogaCards.items.size}" else "Key Yoga",
                                                accentColor = AppleVedicAccent
                                            )
                                        }
                                        Spacer(Modifier.height(3.dp))
                                        Text(
                                            text = yc.category,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (yc.summary.isNotBlank()) {
                                            Spacer(Modifier.height(6.dp))
                                            Text(
                                                text = yc.summary,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                        if (yc.planets.isNotEmpty()) {
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                text = "Planets: ${yc.planets.joinToString(", ")}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (yc.strengthNote.isNotBlank() || yc.cancellationNote.isNotBlank()) {
                                            Spacer(Modifier.height(8.dp))
                                            Surface(
                                                color = AppleOrange.copy(alpha = 0.08f),
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Column(modifier = Modifier.padding(10.dp)) {
                                                    Text(
                                                        text = "Chart Strength Check (our analysis)",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = AppleOrange
                                                    )
                                                    if (yc.strengthNote.isNotBlank()) {
                                                        Spacer(Modifier.height(2.dp))
                                                        Text(
                                                            text = yc.strengthNote,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurface
                                                        )
                                                    }
                                                    if (yc.cancellationNote.isNotBlank()) {
                                                        Spacer(Modifier.height(2.dp))
                                                        Text(
                                                            text = yc.cancellationNote,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        if (yc.rule.isNotBlank()) {
                                            Spacer(Modifier.height(6.dp))
                                            Text(
                                                text = "Rule: ${yc.rule}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                    }

                    item(key = "doshas_list") {
                        val doshasOuter = chart.obj("doshas")
                        val doshas = doshasOuter.obj("doshas") ?: doshasOuter
                        val doshaCards = chart.obj("interpretations")?.obj("dosha_cards")
                        VedicSectionHeader("Dosha Checks")
                        AppleGroupedCard {
                            if (doshas != null) {
                                val keys = doshas.keySet().filter { it !in setOf("note", "moon_nakshatra", "moon_pada") }
                                keys.forEachIndexed { idx, k ->
                                    val el = doshas.get(k)
                                    val present = when {
                                        el == null || el.isJsonNull -> false
                                        el.isJsonPrimitive && el.asJsonPrimitive.isBoolean -> el.asBoolean
                                        el.isJsonArray && el.asJsonArray.size() > 0 -> el.asJsonArray[0].asBoolean
                                        el.isJsonObject -> el.asJsonObject.bool("present")
                                        else -> false
                                    }
                                    val doshaCard = doshaCards?.obj(k)
                                    val cardStatus = doshaCard?.str("status", "").orEmpty()
                                    val statusLabel = doshaCard?.str("status_label", "").orEmpty()
                                        .ifBlank { if (present) "Present" else "Absent" }
                                    val statusColor = when (cardStatus) {
                                        "not_present" -> AppleGreen
                                        "present_with_exceptions" -> AppleOrange
                                        "present" -> AppleRed
                                        else -> if (present) AppleRed else AppleGreen
                                    }
                                    val cleanDoshaLabel = k
                                        .replace("_", " ")
                                        .split(" ")
                                        .filter { it.isNotBlank() }
                                        .joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } }
                                    Column {
                                        AppleKeyValueRow(
                                            label = cleanDoshaLabel,
                                            value = statusLabel,
                                            valueColor = statusColor,
                                            showDivider = false
                                        )
                                        val cardSummary = doshaCard?.str("summary_short", "").orEmpty()
                                            .ifBlank { chart.obj("interpretations")?.obj("doshas")?.str(k, "").orEmpty() }
                                        if (cardSummary.isNotBlank()) {
                                            Text(
                                                text = cardSummary,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(bottom = 8.dp)
                                            )
                                        }
                                        if (idx < keys.size - 1) {
                                            HorizontalDivider(thickness = 0.5.dp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                4 -> {
                    // Ayurvedic Prakriti (derived from Lagna, Lagna Lord, Moon, Sun)
                    item(key = "ayurveda_prakriti") {
                        val ascSign = fullSignName(chart.obj("ascendant").str("sign"))
                        val moonSign = fullSignName(chart.obj("moon").str("sign"))
                        val sunRow = chart.arr("planetary_table")?.let { arr ->
                            (0 until arr.size()).map { arr[it].asJsonObject }
                                .firstOrNull { it.str("name").equals("Sun", true) }
                        }
                        val sunSign = fullSignName(sunRow?.str("sign") ?: "")
                        if (ascSign.isNotBlank() && moonSign.isNotBlank() && sunSign.isNotBlank()) {
                            val prakriti = remember(ascSign, moonSign, sunSign) {
                                AyurvedaEngine.calculate(ascSign, moonSign, sunSign)
                            }
                            VedicSectionHeader("Ayurvedic Constitution (Prakriti)")
                            AppleGroupedCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = prakriti.prakritiName,
                                            style = MaterialTheme.typography.titleLarge,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = prakriti.subtitle,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    VedicBadge(prakriti.primaryDosha, accentColor = MaterialTheme.colorScheme.primary)
                                }
                                Spacer(Modifier.height(12.dp))
                                listOf(
                                    Triple("Vata (Air & Ether)", prakriti.distribution.vata, AppleBlue),
                                    Triple("Pitta (Fire & Water)", prakriti.distribution.pitta, AppleOrange),
                                    Triple("Kapha (Earth & Water)", prakriti.distribution.kapha, AppleGreen)
                                ).forEach { (label, pct, color) ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(label, style = MaterialTheme.typography.labelMedium)
                                        Text("$pct%", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = color)
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    LinearProgressIndicator(
                                        progress = { (pct / 100f).coerceIn(0f, 1f) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(7.dp)
                                            .clip(RoundedCornerShape(4.dp)),
                                        color = color,
                                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                                    )
                                    Spacer(Modifier.height(8.dp))
                                }
                                HorizontalDivider(thickness = 0.5.dp)
                                Spacer(Modifier.height(8.dp))
                                AppleKeyValueRow(label = "Digestive Fire (Agni)", value = prakriti.agniTitle)
                                Text(
                                    text = "${prakriti.agniDescription}\n\n${prakriti.dailyGuidance}\n\nBasis: ${prakriti.summary}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    // Jaimini Special Lagnas, Arudhas, Sphutas, Upagrahas & Longevity
                    item(key = "jaimini") {
                        val jaimini = chart.obj("jaimini")
                        val specialLagnas = jaimini.obj("special_lagnas")
                        val arudhas = jaimini.obj("arudhas")
                        val karakamsa = jaimini.obj("karakamsa")
                        val rows = buildList {
                            if (karakamsa != null && karakamsa.str("sign").isNotBlank()) {
                                add("Karakamsa" to fullSignName(karakamsa.str("sign")))
                            }
                            if (specialLagnas != null) {
                                val labels = mapOf(
                                    "AL" to "Arudha Lagna (AL)",
                                    "UL" to "Upapada Lagna (UL)",
                                    "HL" to "Hora Lagna (HL)",
                                    "GL" to "Ghati Lagna (GL)",
                                    "SL" to "Sree Lagna (SL)",
                                    "IL" to "Indu Lagna (IL)",
                                    "BL" to "Bhava Lagna (BL)",
                                    "VL" to "Vighati Lagna (VL)",
                                    "PP" to "Pranapada (PP)",
                                    "BBL" to "Bhrigu Bindu (BBL)",
                                    "VaL" to "Varnada Lagna (VaL)"
                                )
                                specialLagnas.keySet().forEach { k ->
                                    val entry = specialLagnas.obj(k)
                                    val sign = entry.str("sign", "")
                                    if (sign.isNotBlank()) {
                                        val degStr = if (entry?.has("sign_degree") == true) {
                                            " ${String.format(Locale.US, "%.2f°", entry.num("sign_degree"))}"
                                        } else ""
                                        add((labels[k] ?: k) to "${fullSignName(sign)}$degStr")
                                    }
                                }
                            } else if (arudhas != null) {
                                val a1 = arudhas.obj("A1").str("sign", "")
                                val a12 = arudhas.obj("A12").str("sign", "")
                                if (a1.isNotBlank()) add("Arudha Lagna (AL)" to fullSignName(a1))
                                if (a12.isNotBlank()) add("Upapada Lagna (UL)" to fullSignName(a12))
                            }
                        }
                        if (rows.isNotEmpty()) {
                            VedicSectionHeader("Jaimini Special Lagnas & Arudhas")
                            AppleGroupedCard {
                                rows.forEachIndexed { idx, (label, value) ->
                                    AppleKeyValueRow(
                                        label = label,
                                        value = value,
                                        showDivider = idx < rows.size - 1
                                    )
                                }
                            }
                        }
                    }

                    item(key = "sphutas") {
                        val sphutasWrapper = chart.obj("sphutas")
                        val sphutas = sphutasWrapper.obj("sphutas") ?: sphutasWrapper
                        val upagrahas = chart.obj("upagrahas")
                        val entries = buildList {
                            if (sphutas != null) {
                                val skipKeys = setOf("note", "skipped", "gulika_source", "sphutas")
                                sphutas.keySet().filter { it !in skipKeys && !it.endsWith("source") }.forEach { k ->
                                    val entry = sphutas.obj(k)
                                    if (entry != null && entry.str("sign").isNotBlank()) {
                                        val deg = if (entry.has("sign_degree")) entry.num("sign_degree") else (entry.num("longitude_deg", entry.num("degree")) % 30.0)
                                        val label = k.replace("_", " ").replaceFirstChar { it.uppercase() }
                                        add(label to "${fullSignName(entry.str("sign"))} ${String.format(Locale.US, "%.2f°", deg)}")
                                    }
                                }
                            }
                            if (upagrahas != null) {
                                upagrahas.keySet().forEach { k ->
                                    val entry = upagrahas.obj(k)
                                    if (entry != null && entry.str("sign").isNotBlank()) {
                                        val deg = if (entry.has("sign_degree")) entry.num("sign_degree") else (entry.num("longitude_deg") % 30.0)
                                        add("$k (H${entry.intVal("house", 1)})" to "${fullSignName(entry.str("sign"))} ${String.format(Locale.US, "%.2f°", deg)}")
                                    }
                                }
                            }
                        }
                        if (entries.isNotEmpty()) {
                            VedicSectionHeader("Sphutas & Upagrahas")
                            AppleGroupedCard {
                                entries.forEachIndexed { idx, (label, value) ->
                                    AppleKeyValueRow(
                                        label = label,
                                        value = value,
                                        showDivider = idx < entries.size - 1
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

    // House Inspector Dialog
    inspectedHouse?.let { hd ->
        val interpretations = chartJson?.obj("interpretations")
        val selectedHouseKey = hd.houseNumber.toString()
        val houseCard = if (selectedVarga == "D1") interpretations?.obj("houses")?.obj(selectedHouseKey) else null
        val houseCardSummary = houseCard?.obj("card")?.str("summary_short", "").orEmpty()
        val houseLord = if (selectedVarga == "D1") interpretations?.obj("house_lords")?.obj(selectedHouseKey) else null
        val lordSummary = houseLord?.obj("card")?.str("summary_short", "").orEmpty()
            .ifBlank { houseLord?.str("summary", "").orEmpty() }
        AlertDialog(
            onDismissRequest = { inspectedHouse = null },
            title = { Text("House ${hd.houseNumber} • ${hd.sign}") },
            text = {
                val natalList = if (hd.planets.isNotEmpty()) {
                    hd.planets.joinToString("\n") { p ->
                        val retro = if (p.isRetrograde) " [R]" else ""
                        val deg = p.signDegree?.let { " (${String.format(Locale.US, "%.2f°", it)})" } ?: ""
                        "• ${p.name}$retro$deg"
                    }
                } else {
                    "No natal planets placed in this house."
                }
                val transitList = if (hd.transitPlanets.isNotEmpty()) {
                    "\n\nLive Gochar (Transits):\n" + hd.transitPlanets.joinToString("\n") { p ->
                        val retro = if (p.isRetrograde) " [R]" else ""
                        val deg = p.signDegree?.let { " (${String.format(Locale.US, "%.2f°", it)})" } ?: ""
                        "• ${p.name}$retro$deg"
                    }
                } else ""
                val vargaHouseMeaning = interpretations
                    ?.obj("house_meanings")
                    ?.obj(selectedVarga)
                    ?.str(selectedHouseKey, "")
                    ?.takeIf { it.isNotBlank() }
                    ?: interpretations?.obj("house_meanings")?.obj("D1")?.str(selectedHouseKey, "").orEmpty()
                val plainWords = buildString {
                    if (houseCardSummary.isNotBlank()) {
                        append("\n\n$houseCardSummary")
                    } else if (vargaHouseMeaning.isNotBlank()) {
                        append("\n\nIn $selectedVarga:\nHouse ${hd.houseNumber} (${hd.sign}) governs $vargaHouseMeaning")
                    }
                    if (selectedVarga == "D1" && lordSummary.isNotBlank()) {
                        append("\n\nHouse Lord in D1: ")
                        val headline = houseLord?.str("headline", "").orEmpty()
                        if (headline.isNotBlank()) append("$headline\n")
                        append(lordSummary)
                    }
                }
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(natalList + transitList + plainWords, style = MaterialTheme.typography.bodyMedium)
                }
            },
            confirmButton = {
                TextButton(onClick = { inspectedHouse = null }) { Text("Done") }
            }
        )
    }

    // Planet Details Bottom Sheet
    inspectedPlanet?.let { p ->
        val pName = p.str("name", "Planet")
        val dignity = p.str("dignity", "Neutral").ifBlank { "Neutral" }
        val signFull = fullSignName(p.str("sign"))
        val deg = p.num("sign_degree", p.num("degree") % 30.0)
        val nak = p.str("nakshatra", "—")
        val pada = p.intVal("nakshatra_pada", p.intVal("pada", 1))
        val nakLord = p.str("nakshatra_lord", "")
        val house = p.intVal("house", 1)
        val statusFlags = buildList {
            if (p.bool("retrograde")) add("Retrograde")
            if (p.bool("combust")) add("Combust")
        }.joinToString(" • ").ifBlank { "Direct" }

        val plInterp = chartJson?.obj("interpretations")?.obj("planets")?.obj(pName)
        val card = plInterp?.obj("card")
        val summary = card?.str("summary_short", "").orEmpty()
            .ifBlank { plInterp?.str("summary", "").orEmpty() }
        val statusLabel = card?.str("status_label", "").orEmpty()
        val themes = card?.arr("themes")?.let { a ->
            (0 until a.size()).mapNotNull { i -> a[i]?.takeIf { it.isJsonPrimitive }?.asString }
        }.orEmpty()
        val factors = card?.arr("factors")
        val classicalRef = card?.str("classical_reference", "").orEmpty()
            .ifBlank { plInterp?.str("classical_house_reference", "").orEmpty() }
        val houseLord = chartJson?.obj("interpretations")?.obj("house_lords")?.obj(house.toString())
        val lordHeadline = houseLord?.str("headline", "").orEmpty()
        val lordSummary = houseLord?.obj("card")?.str("summary_short", "").orEmpty()
            .ifBlank { houseLord?.str("summary", "").orEmpty() }
        var showClassicalRef by remember(pName) { mutableStateOf(false) }

        ModalBottomSheet(
            onDismissRequest = { inspectedPlanet = null },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
            ) {
                Text(
                    text = pName,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "$signFull ${String.format(Locale.US, "%.2f°", deg)} • House $house",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                AppleGroupedCard {
                    AppleKeyValueRow(
                        label = "Dignity",
                        value = dignity,
                        valueColor = when {
                            dignity.contains("Exalted", true) || dignity.contains("Own", true) -> AppleGreen
                            dignity.contains("Debilitated", true) -> AppleRed
                            else -> MaterialTheme.colorScheme.onSurface
                        }
                    )
                    AppleKeyValueRow(
                        label = "Nakshatra",
                        value = "$nak (Pada $pada)${if (nakLord.isNotBlank()) " • $nakLord" else ""}"
                    )
                    AppleKeyValueRow(
                        label = "Motion / State",
                        value = statusFlags,
                        showDivider = false
                    )
                }
                if (summary.isNotBlank() || themes.isNotEmpty() || factors != null || lordSummary.isNotBlank() || classicalRef.isNotBlank()) {
                    Spacer(Modifier.height(12.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = plInterp?.str("headline", "In Plain Words").orEmpty(),
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                if (statusLabel.isNotBlank()) {
                                    Spacer(Modifier.width(8.dp))
                                    VedicBadge(text = statusLabel, accentColor = AppleVedicAccent)
                                }
                            }
                            if (summary.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = summary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (themes.isNotEmpty()) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = themes.joinToString(" • "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (factors != null && factors.size() > 0) {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = "Chart factors",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                for (fi in 0 until factors.size()) {
                                    val fEl = factors[fi]
                                    if (fEl == null || !fEl.isJsonObject) continue
                                    val f = fEl.asJsonObject
                                    val fLabel = f.str("label", "")
                                    val fValue = f.str("value", "")
                                    if (fValue.isNotBlank()) {
                                        Text(
                                            text = if (fLabel.isNotBlank()) "$fLabel: $fValue" else fValue,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.86f)
                                        )
                                    }
                                }
                            }
                            if (lordSummary.isNotBlank()) {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = "House Lord in D1",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (lordHeadline.isNotBlank()) {
                                    Text(
                                        text = lordHeadline,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Text(
                                    text = lordSummary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (classicalRef.isNotBlank()) {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = if (showClassicalRef) "Hide classical placement reference" else "View classical placement reference",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.clickable { showClassicalRef = !showClassicalRef }
                                )
                                if (showClassicalRef) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = classicalRef,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (card == null) {
                                val mods = plInterp?.arr("modifiers")
                                if (mods != null && mods.size() > 0) {
                                    Spacer(Modifier.height(6.dp))
                                    for (mi in 0 until mods.size()) {
                                        Text(
                                            text = "• ${mods[mi].asString}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // 80/20 Interactive Story Walkthrough
    if (showStoryWalkthrough && chartJson != null) {
        ChartStoryWalkthrough(
            chart = chartJson!!,
            profile = activeProfile,
            onDismiss = { showStoryWalkthrough = false }
        )
    }

    // Saved Profiles Bottom Sheet
    if (showProfileSheet) {
        var profilesVersion by remember { mutableIntStateOf(0) }
        var profileToDelete by remember { mutableStateOf<SavedBirthProfile?>(null) }
        val profiles = remember(profilesVersion) { ProfileStore.loadProfiles(context) }

        ModalBottomSheet(
            onDismissRequest = { showProfileSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Birth Profiles", style = MaterialTheme.typography.titleLarge)
                    TextButton(onClick = { showAddProfileDialog = true }) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New Profile")
                    }
                }
                Spacer(Modifier.height(8.dp))
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.heightIn(max = 420.dp)
                ) {
                    items(profiles, key = { it.id }) { p ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    if (p.id != activeProfile.id) {
                                        haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                        ProfileStore.setActiveProfileId(context, p.id)
                                        onProfileSelected(p)
                                    }
                                    showProfileSheet = false
                                }
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            VedicAvatarPill(
                                initials = p.name.split(" ").take(2)
                                    .joinToString("") { word -> word.firstOrNull()?.toString() ?: "" }
                                    .uppercase().ifBlank { "?" }
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    p.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (p.id == activeProfile.id) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    "${p.date} ${p.time} • ${p.city.substringBefore(",")}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (p.id == activeProfile.id) {
                                Icon(
                                    Icons.Rounded.CheckCircle,
                                    contentDescription = "Active profile",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                    editingProfile = p
                                },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Edit,
                                    contentDescription = "Edit profile",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (profiles.size > 1) {
                                IconButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        profileToDelete = p
                                    },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete profile",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Delete confirmation
        profileToDelete?.let { target ->
            AlertDialog(
                onDismissRequest = { profileToDelete = null },
                title = { Text("Delete Profile") },
                text = { Text("Remove \"${target.name}\" and its saved birth data? This cannot be undone.") },
                confirmButton = {
                    TextButton(
                        onClick = {
                            val remaining = profiles.filter { it.id != target.id }
                            ProfileStore.saveProfiles(context, remaining)
                            if (activeProfile.id == target.id && remaining.isNotEmpty()) {
                                ProfileStore.setActiveProfileId(context, remaining.first().id)
                                onProfileSelected(remaining.first())
                            }
                            profileToDelete = null
                            profilesVersion++
                        }
                    ) { Text("Delete", color = AppleRed) }
                },
                dismissButton = {
                    TextButton(onClick = { profileToDelete = null }) { Text("Cancel") }
                }
            )
        }
    }

    if (showAddProfileDialog || editingProfile != null) {
        val editing = editingProfile
        AddBirthProfileDialog(
            initialProfile = editing,
            onDismiss = {
                showAddProfileDialog = false
                editingProfile = null
            },
            onSave = { savedProfile ->
                val list = ProfileStore.loadProfiles(context).toMutableList()
                val existingIdx = list.indexOfFirst { it.id == savedProfile.id }
                if (existingIdx >= 0) {
                    list[existingIdx] = savedProfile
                } else {
                    list.add(0, savedProfile)
                }
                ProfileStore.saveProfiles(context, list)
                ProfileStore.setActiveProfileId(context, savedProfile.id)
                onProfileSaved(savedProfile)
                showAddProfileDialog = false
                editingProfile = null
                showProfileSheet = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddBirthProfileDialog(
    initialProfile: SavedBirthProfile? = null,
    onDismiss: () -> Unit,
    onSave: (SavedBirthProfile) -> Unit
) {
    var name by remember(initialProfile) { mutableStateOf(initialProfile?.name ?: "") }
    var date by remember(initialProfile) { mutableStateOf(initialProfile?.date ?: "01/01/1995") }
    var time by remember(initialProfile) { mutableStateOf(initialProfile?.time ?: "10:30") }
    var selectedCity by remember(initialProfile) {
        mutableStateOf(
            if (initialProfile != null) {
                com.example.vedicjyotish.data.models.CityResult(
                    name = initialProfile.city,
                    lat = initialProfile.lat,
                    lon = initialProfile.lon,
                    tz = initialProfile.timezoneOffsetHours
                )
            } else {
                OfflineLocationHelper.searchOffline("New Delhi").first()
            }
        )
    }
    var showCityPicker by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialProfile != null) "Edit Birth Profile" else "New Birth Profile") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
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
                    Text(selectedCity.name.substringBefore(","))
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val tz = if (selectedCity.tz != 0.0 || selectedCity.lon in -7.5..7.5) {
                        selectedCity.tz
                    } else {
                        OfflineLocationHelper.resolveTimezone(selectedCity.name, selectedCity.lat, selectedCity.lon)
                    }
                    onSave(
                        SavedBirthProfile(
                            id = initialProfile?.id ?: java.util.UUID.randomUUID().toString(),
                            name = name.ifBlank { "Chart ${date}" },
                            date = date.trim(),
                            time = time.trim(),
                            city = selectedCity.name,
                            lat = selectedCity.lat,
                            lon = selectedCity.lon,
                            timezoneOffsetHours = tz
                        )
                    )
                }
            ) { Text("Save") }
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
            currentCity = selectedCity.name,
            onDismiss = { showCityPicker = false },
            onSelect = {
                selectedCity = it
                showCityPicker = false
            }
        )
    }
}
