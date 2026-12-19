package com.example.vedicjyotish.ui.apple

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.vedicjyotish.data.astrology.*
import com.example.vedicjyotish.theme.*
import com.google.gson.JsonObject
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PanchangHubScreen(
    activeProfile: SavedBirthProfile,
    profileConfig: OfflineProfileConfig,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0=Today, 1=Calendar, 2=Muhurta & Eclipses
    val tabTitles = listOf("Today", "Calendar", "Muhurta")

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
                            style = MaterialTheme.typography.titleMedium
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

@Composable
private fun MuhurtaAndEclipsesPane(
    activeProfile: SavedBirthProfile,
    profileConfig: OfflineProfileConfig
) {
    val context = LocalContext.current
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
    var selectedActivity by remember { mutableStateOf("Travel") }
    val liveTimeStr = remember {
        val cal = Calendar.getInstance()
        String.format(Locale.US, "%02d:%02d", cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))
    }
    var selectedSlot by remember { mutableStateOf("Now") }
    val evalTime = when (selectedSlot) {
        "Morning" -> "08:00"
        "Noon" -> "12:00"
        "Evening" -> "18:00"
        else -> liveTimeStr
    }
    var muhurtaJson by remember { mutableStateOf<JsonObject?>(null) }
    var bestWindows by remember { mutableStateOf<List<Pair<String, JsonObject>>>(emptyList()) }
    var eclipseJson by remember { mutableStateOf<JsonObject?>(null) }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(activeProfile, profileConfig, selectedActivity, selectedSlot) {
        isLoading = true
        val birth = activeProfile.toBirthInput()
        val natalChart = runCatching {
            OfflineJyotishRepository.computeChartComplete(context, birth, profileConfig)
        }.getOrNull()
        val natalMoon = natalChart?.obj("moon") ?: natalChart?.arr("planetary_table")?.let { arr ->
            (0 until arr.size()).map { arr[it].asJsonObject }
                .firstOrNull { it.str("name").equals("Moon", true) }
        }
        val birthMoonNak = natalMoon?.str("nakshatra")?.takeIf { it.isNotBlank() }
        val birthMoonSign = natalMoon?.str("sign")?.takeIf { it.isNotBlank() }

        muhurtaJson = runCatching {
            OfflineJyotishRepository.computeMuhurtaEvaluate(
                context = context,
                date = todayStr,
                time = evalTime,
                lat = birth.lat,
                lon = birth.lon,
                tz = birth.timezoneOffsetHours,
                placeName = birth.city,
                activity = selectedActivity.lowercase(),
                direction = "East",
                birthMoonNakshatra = birthMoonNak,
                birthMoonSign = birthMoonSign,
                riseSetMode = profileConfig.riseSetMode
            )
        }.getOrNull()
        val scanSlots = listOf("06:30", "08:30", "10:30", "12:30", "14:30", "16:30", "18:30", "20:30")
        bestWindows = scanSlots.mapNotNull { slotTime ->
            runCatching {
                slotTime to OfflineJyotishRepository.computeMuhurtaEvaluate(
                    context = context,
                    date = todayStr,
                    time = slotTime,
                    lat = birth.lat,
                    lon = birth.lon,
                    tz = birth.timezoneOffsetHours,
                    placeName = birth.city,
                    activity = selectedActivity.lowercase(),
                    direction = "East",
                    birthMoonNakshatra = birthMoonNak,
                    birthMoonSign = birthMoonSign,
                    riseSetMode = profileConfig.riseSetMode
                )
            }.getOrNull()
        }.sortedByDescending { it.second.num("score", 0.0) }.take(3)
        eclipseJson = runCatching {
            OfflineJyotishRepository.computeEclipses(
                context = context,
                year = currentYear,
                lat = birth.lat,
                lon = birth.lon,
                tz = birth.timezoneOffsetHours
            )
        }.getOrNull()
        isLoading = false
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "muhurta_header") {
            VedicSectionHeader("Live Muhurta • $todayStr ($evalTime)")
            Text(
                text = "Evaluated at $evalTime for ${activeProfile.name}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            val slots = listOf("Now", "Morning", "Noon", "Evening")
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                slots.forEach { slot ->
                    FilterChip(
                        selected = selectedSlot == slot,
                        onClick = { selectedSlot = slot },
                        label = { Text(if (slot == "Now") "Live ($liveTimeStr)" else slot) }
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            val activities = listOf("Travel", "Business", "Marriage", "Education", "Medical", "Property")
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                activities.forEach { act ->
                    FilterChip(
                        selected = selectedActivity == act,
                        onClick = { selectedActivity = act },
                        label = { Text(act) }
                    )
                }
            }
        }

        if (isLoading) {
            item(key = "muhurta_loading") { VedicShimmerCard(lineCount = 5) }
        } else if (muhurtaJson == null) {
            item(key = "muhurta_error") { VedicUnavailableCard("Muhurta Evaluation") }
        } else {
            item(key = "muhurta_card") {
                val m = muhurtaJson!!
                val tara = m.obj("tarabala")
                val chandra = m.obj("chandrabala")
                val shoola = m.obj("disha_shoola")
                AppleGroupedCard {
                    AppleKeyValueRow(
                        label = "Quality",
                        value = m.str("quality", m.str("verdict", "—")),
                        valueColor = MaterialTheme.colorScheme.primary
                    )
                    AppleKeyValueRow(
                        label = "Score",
                        value = "${m.num("score", 0.0).toInt()} / 100"
                    )
                    AppleKeyValueRow(
                        label = "Tarabala",
                        value = tara.str("name", m.str("tarabala", "—"))
                    )
                    if (chandra != null) {
                        AppleKeyValueRow(
                            label = "Chandrabala",
                            value = chandra.str("status", chandra.str("description", "—"))
                        )
                    }
                    if (shoola != null) {
                        AppleKeyValueRow(
                            label = "Disha Shoola",
                            value = "Avoid ${shoola.str("forbidden_direction", "—")}"
                        )
                    }
                    AppleKeyValueRow(
                        label = "Recommendation",
                        value = m.str("recommendation", "—"),
                        showDivider = false
                    )
                }
            }

            if (bestWindows.isNotEmpty()) {
                item(key = "best_windows") {
                    VedicSectionHeader("Best $selectedActivity Windows Today")
                    AppleGroupedCard {
                        bestWindows.forEachIndexed { idx, (slotTime, obj) ->
                            val sc = obj.num("score", 0.0).toInt()
                            val qual = obj.str("quality", obj.str("verdict", "—"))
                            AppleKeyValueRow(
                                label = slotTime,
                                value = "$qual • $sc/100",
                                valueColor = if (sc >= 70) AppleGreen else if (sc >= 50) AppleOrange else AppleRed,
                                showDivider = idx < bestWindows.size - 1,
                                singleLineValue = true
                            )
                        }
                    }
                }
            }
        }

        item(key = "eclipses_header") {
            VedicSectionHeader("Eclipses ($currentYear)")
            if (isLoading) {
                VedicShimmerCard(lineCount = 4)
            } else if (eclipseJson == null) {
                VedicUnavailableCard("Eclipses")
            } else {
                AppleGroupedCard {
                    val list = eclipseJson!!.arr("eclipses")
                    if (list == null || list.size() == 0) {
                        Text(
                            "No eclipses found for $currentYear.",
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

        item { Spacer(Modifier.height(16.dp)) }
    }
}
