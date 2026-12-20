package com.example.vedicjyotish.ui.apple

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.vedicjyotish.data.astrology.*
import com.example.vedicjyotish.theme.*
import com.google.gson.JsonObject
import java.util.Calendar
import java.util.Locale

private val SHORT_MONTHS = arrayOf(
    "Jan", "Feb", "Mar", "Apr", "May", "Jun",
    "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
)

private fun fmtCompactDashaDate(iso: String): String {
    val clean = iso.take(10)
    val parts = clean.split("-")
    if (parts.size != 3) return clean
    val y = parts[0].takeLast(2)
    val mIdx = (parts[1].toIntOrNull() ?: 1) - 1
    val d = parts[2].toIntOrNull() ?: 1
    val mName = SHORT_MONTHS.getOrElse(mIdx) { parts[1] }
    return "$d $mName $y"
}

private fun isDateInRange(todayIso: String, start: String, end: String): Boolean {
    val s = start.take(10)
    val e = end.take(10)
    if (s.length < 10 || e.length < 10) return false
    return todayIso >= s && todayIso <= e
}

private fun birthIsoOf(ddMmYyyy: String): String {
    val parts = ddMmYyyy.trim().split("/")
    if (parts.size != 3) return ""
    return "${parts[2].padStart(4, '0')}-${parts[1].padStart(2, '0')}-${parts[0].padStart(2, '0')}"
}

private fun clampDateStr(raw: String, birthIso: String, clamp: Boolean): String {
    if (!clamp || birthIso.isBlank() || raw.length < 10) return raw
    return if (raw.take(10) < birthIso) birthIso else raw
}

@Composable
fun DashasAndYogasScreen(
    activeProfile: SavedBirthProfile,
    profileConfig: OfflineProfileConfig,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var chartJson by remember { mutableStateOf<JsonObject?>(null) }
    var extraDashaJson by remember { mutableStateOf<JsonObject?>(null) }
    var selectedTab by remember { mutableIntStateOf(0) } // 0=Vimshottari, 1=Other Dashas
    var selectedSystem by remember { mutableStateOf("Yogini") }
    var expandedMahaIndex by remember { mutableIntStateOf(-1) }
    var expandedAdKey by remember { mutableStateOf<String?>(null) }
    var clampToBirth by remember(profileConfig.dashaStart) {
        mutableStateOf(!profileConfig.dashaStart.equals("pre_birth", true))
    }
    var isLoading by remember { mutableStateOf(true) }
    val birthIso = remember(activeProfile.date) { birthIsoOf(activeProfile.date) }
    val todayIso = remember {
        val now = Calendar.getInstance()
        String.format(
            Locale.US,
            "%04d-%02d-%02d",
            now.get(Calendar.YEAR),
            now.get(Calendar.MONTH) + 1,
            now.get(Calendar.DAY_OF_MONTH)
        )
    }

    LaunchedEffect(activeProfile, profileConfig, clampToBirth) {
        isLoading = true
        val effectiveConfig = profileConfig.copy(dashaStart = if (clampToBirth) "birth" else "pre_birth")
        chartJson = runCatching {
            OfflineJyotishRepository.computeChartComplete(
                context,
                activeProfile.toBirthInput(),
                effectiveConfig
            )
        }.getOrNull()
        isLoading = false
    }

    LaunchedEffect(activeProfile, profileConfig, selectedSystem, selectedTab) {
        if (selectedTab == 1) {
            extraDashaJson = null
            extraDashaJson = runCatching {
                OfflineJyotishRepository.computeDashaSystem(
                    context = context,
                    birth = activeProfile.toBirthInput(),
                    profile = profileConfig,
                    system = selectedSystem,
                    level = 2
                )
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
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Dashas",
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${activeProfile.name} • ${activeProfile.date}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (selectedTab == 0) {
                    FilterChip(
                        selected = clampToBirth,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            clampToBirth = !clampToBirth
                        },
                        label = { Text(if (clampToBirth) "From Birth" else "Pre-Birth") }
                    )
                }
            }
        }

        item {
            VedicSegmentedControl(
                options = listOf("Vimshottari", "Other Dashas"),
                selectedIndex = selectedTab,
                onOptionSelected = { selectedTab = it },
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (isLoading) {
            item(key = "loading_header") { VedicShimmerCard(lineCount = 2) }
            item(key = "loading_list_1") { VedicShimmerCard(lineCount = 6) }
            item(key = "loading_list_2") { VedicShimmerCard(lineCount = 6) }
        } else if (chartJson != null) {
            val chart = chartJson!!
            when (selectedTab) {
                0 -> {
                    val timeline = chart.arr("vimshottari_timeline")
                    if (timeline != null) {
                        var activeMdLord = ""
                        var activeAdLord = ""
                        var activeMdEnd = ""
                        var activeAdEnd = ""
                        for (i in 0 until timeline.size()) {
                            val md = timeline[i].asJsonObject
                            val ms = clampDateStr(md.str("start", md.str("start_date", "")), birthIso, clampToBirth)
                            val me = md.str("end", md.str("end_date", ""))
                            if (md.bool("is_current") || isDateInRange(todayIso, ms, me)) {
                                activeMdLord = md.str("lord")
                                activeMdEnd = me.take(10)
                                val ads = md.arr("antardashas")
                                if (ads != null) {
                                    for (j in 0 until ads.size()) {
                                        val ad = ads[j].asJsonObject
                                        val as0 = clampDateStr(ad.str("start", ad.str("start_date", "")), birthIso, clampToBirth)
                                        val ae0 = ad.str("end", ad.str("end_date", ""))
                                        if (ad.bool("is_current") || isDateInRange(todayIso, as0, ae0)) {
                                            activeAdLord = ad.str("lord")
                                            activeAdEnd = ae0.take(10)
                                            break
                                        }
                                    }
                                }
                                break
                            }
                        }
                        if (activeMdLord.isNotBlank()) {
                            item(key = "active_dasha_hero") {
                                AppleGroupedCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "CURRENT PERIOD",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        VedicBadge("Running Now", accentColor = AppleGreen)
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = if (activeAdLord.isNotBlank()) "$activeMdLord / $activeAdLord" else "$activeMdLord Mahadasha",
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = buildString {
                                            append("MD ends $activeMdEnd")
                                            if (activeAdEnd.isNotBlank()) append(" • AD ends $activeAdEnd")
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    val activeDashaSummary = chart.obj("interpretations")
                                        ?.obj("dasha_cards")
                                        ?.obj(activeMdLord)
                                        ?.str("summary_short", "")
                                        .orEmpty()
                                    if (activeDashaSummary.isNotBlank()) {
                                        Spacer(Modifier.height(8.dp))
                                        Text(
                                            text = activeDashaSummary,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                    item {
                        VedicSectionHeader("Mahadasha & Antardasha Timeline")
                    }
                    if (timeline != null) {
                        items(timeline.size()) { idx ->
                            val md = timeline[idx].asJsonObject
                            val lord = md.str("lord")
                            val rawStart = md.str("start", md.str("start_date", ""))
                            val start = clampDateStr(rawStart, birthIso, clampToBirth).take(10)
                            val end = md.str("end", md.str("end_date", "")).take(10)
                            val isCurrent = md.bool("is_current") || isDateInRange(todayIso, start, end)
                            val isExpanded = expandedMahaIndex == idx

                            AppleGroupedCard(contentPadding = 14.dp) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                            expandedMahaIndex = if (isExpanded) -1 else idx
                                        },
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = "$lord Mahadasha",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                            )
                                            if (isCurrent) {
                                                VedicBadge("Active", accentColor = AppleGreen)
                                            }
                                        }
                                        Text(
                                            text = "$start  →  $end",
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontFeatureSettings = "tnum"
                                            ),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        val dashaInterp = chart.obj("interpretations")?.obj("dasha_cards")?.obj(lord)?.str("summary_short", "").orEmpty()
                                            .ifBlank { chart.obj("interpretations")?.obj("dashas")?.str(lord, "").orEmpty() }
                                        if (dashaInterp.isNotBlank()) {
                                            Text(
                                                text = dashaInterp,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
                                            )
                                        }
                                    }
                                    Icon(
                                        imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                AnimatedVisibility(
                                    visible = isExpanded,
                                    enter = expandVertically(
                                        animationSpec = spring(
                                            dampingRatio = 0.82f,
                                            stiffness = Spring.StiffnessMediumLow
                                        )
                                    ) + fadeIn(),
                                    exit = shrinkVertically(
                                        animationSpec = spring(
                                            dampingRatio = 0.82f,
                                            stiffness = Spring.StiffnessMediumLow
                                        )
                                    ) + fadeOut()
                                ) {
                                    val ads = md.arr("antardashas")
                                    Column(modifier = Modifier.padding(top = 10.dp)) {
                                        HorizontalDivider(thickness = 0.5.dp)
                                        if (ads != null) {
                                            for (aIdx in 0 until ads.size()) {
                                                val ad = ads[aIdx].asJsonObject
                                                val adStart = clampDateStr(ad.str("start", ad.str("start_date", "")), birthIso, clampToBirth)
                                                val adEnd = ad.str("end", ad.str("end_date", ""))
                                                if (clampToBirth && birthIso.isNotBlank() && adEnd.take(10) <= birthIso) continue
                                                val adCurrent = ad.bool("is_current") || isDateInRange(todayIso, adStart, adEnd)
                                                val pds = ad.arr("pratyantardashas")
                                                val adKey = "$idx:$aIdx"
                                                val isAdExpanded = expandedAdKey == adKey
                                                Column(modifier = Modifier.fillMaxWidth()) {
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .then(
                                                                if (pds != null && pds.size() > 0) {
                                                                    Modifier.clickable {
                                                                        haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                                                        expandedAdKey = if (isAdExpanded) null else adKey
                                                                    }
                                                                } else Modifier
                                                            )
                                                            .padding(vertical = 10.dp),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        val arrow = if (pds != null && pds.size() > 0) {
                                                            if (isAdExpanded) "▾ " else "▸ "
                                                        } else ""
                                                        Text(
                                                            text = "$arrow$lord / ${ad.str("lord")}${if (adCurrent) " ★" else ""}",
                                                            modifier = Modifier.weight(1f),
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                        Spacer(Modifier.width(8.dp))
                                                        Text(
                                                            text = "${fmtCompactDashaDate(adStart)} – ${fmtCompactDashaDate(adEnd)}",
                                                            maxLines = 1,
                                                            softWrap = false,
                                                            style = MaterialTheme.typography.bodySmall.copy(
                                                                fontSize = 12.sp,
                                                                fontWeight = FontWeight.SemiBold,
                                                                fontFeatureSettings = "tnum"
                                                            ),
                                                            color = if (adCurrent) AppleGreen else MaterialTheme.colorScheme.onSurface
                                                        )
                                                    }
                                                    if (isAdExpanded && pds != null) {
                                                        Column(modifier = Modifier.padding(start = 12.dp, bottom = 6.dp)) {
                                                            for (pIdx in 0 until pds.size()) {
                                                                val pd = pds[pIdx].asJsonObject
                                                                val pdStart = clampDateStr(pd.str("start", pd.str("start_date", "")), birthIso, clampToBirth)
                                                                val pdEnd = pd.str("end", pd.str("end_date", ""))
                                                                if (clampToBirth && birthIso.isNotBlank() && pdEnd.take(10) <= birthIso) continue
                                                                val pdCurrent = pd.bool("is_current") || isDateInRange(todayIso, pdStart, pdEnd)
                                                                Row(
                                                                    modifier = Modifier
                                                                        .fillMaxWidth()
                                                                        .padding(vertical = 4.dp),
                                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                                    verticalAlignment = Alignment.CenterVertically
                                                                ) {
                                                                    Text(
                                                                        text = "${ad.str("lord")} / ${pd.str("lord")}${if (pdCurrent) " ★" else ""}",
                                                                        modifier = Modifier.weight(1f),
                                                                        maxLines = 1,
                                                                        overflow = TextOverflow.Ellipsis,
                                                                        style = MaterialTheme.typography.labelMedium,
                                                                        color = if (pdCurrent) AppleGreen else MaterialTheme.colorScheme.onSurfaceVariant
                                                                    )
                                                                    Spacer(Modifier.width(8.dp))
                                                                    Text(
                                                                        text = "${fmtCompactDashaDate(pdStart)} – ${fmtCompactDashaDate(pdEnd)}",
                                                                        maxLines = 1,
                                                                        softWrap = false,
                                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                                            fontFeatureSettings = "tnum"
                                                                        ),
                                                                        color = if (pdCurrent) AppleGreen else MaterialTheme.colorScheme.onSurfaceVariant
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                    if (aIdx < ads.size() - 1) {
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
                        }
                    }
                }

                1 -> {
                    item {
                        val systems = listOf("Yogini", "Ashtottari", "Chara", "Kalachakra", "Narayana")
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            systems.forEach { sys ->
                                FilterChip(
                                    selected = selectedSystem == sys,
                                    onClick = {
                                        if (selectedSystem != sys) {
                                            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                            selectedSystem = sys
                                        }
                                    },
                                    label = { Text(sys) },
                                    shape = RoundedCornerShape(14.dp)
                                )
                            }
                        }
                    }

                    item {
                        VedicSectionHeader("$selectedSystem Dasha")
                        AppleGroupedCard {
                            val periods = extraDashaJson.arr("periods")
                                ?: if (selectedSystem == "Chara") chart.obj("chara_dasha").arr("periods") else null
                            if (periods == null || periods.size() == 0) {
                                Text(
                                    "Computing $selectedSystem Dasha...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                val limit = minOf(periods.size(), 24)
                                for (i in 0 until limit) {
                                    val p = periods[i].asJsonObject
                                    val pStart = p.str("start_date", p.str("start", ""))
                                    val pEnd = p.str("end_date", p.str("end", ""))
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = p.str("lord", p.str("sign", "Period ${i + 1}")),
                                                modifier = Modifier.weight(1f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = "${fmtCompactDashaDate(pStart)} – ${fmtCompactDashaDate(pEnd)}",
                                                maxLines = 1,
                                                softWrap = false,
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontFeatureSettings = "tnum"
                                                ),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                        if (i < limit - 1) {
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

            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
