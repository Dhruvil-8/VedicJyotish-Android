package com.example.vedicjyotish.ui.apple

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Brightness3
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.vedicjyotish.data.astrology.*
import com.example.vedicjyotish.theme.*
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.Locale

private val HINDU_MASA_NAMES = listOf(
    "Chaitra", "Vaishakha", "Jyeshtha", "Ashadha",
    "Shravana", "Bhadrapada", "Ashwin", "Kartika",
    "Margashirsha", "Pausha", "Magha", "Phalguna"
)

private val WEEKDAY_SHORT = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")

private val GREGORIAN_MONTHS = listOf(
    "January", "February", "March", "April", "May", "June",
    "July", "August", "September", "October", "November", "December"
)

data class VrathaItem(
    val name: String,
    val tag: String,
    val paksha: String,
    val tithiIndex: Int,
    val timeSpan: String
)

data class CalendarDaySummary(
    val dayOfMonth: Int,
    val dateStr: String,
    val weekdayShort: String,
    val festivals: List<String>,
    val vrathas: List<VrathaItem>,
    val isPurnima: Boolean,
    val isAmavasya: Boolean
)

@Composable
fun HinduCalendarView(
    profileConfig: OfflineProfileConfig,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val (_, tz, coords) = remember { ProfileStore.getClockLocation(context) }

    val todayCal = remember { Calendar.getInstance() }
    val todayYear = todayCal.get(Calendar.YEAR)
    val todayMonth = todayCal.get(Calendar.MONTH) + 1 // 1..12
    val todayDay = todayCal.get(Calendar.DAY_OF_MONTH)

    var viewYear by remember { mutableIntStateOf(todayYear) }
    var viewMonth by remember { mutableIntStateOf(todayMonth) } // 1..12
    var selectedDay by remember { mutableIntStateOf(todayDay) }
    var listFilter by remember { mutableIntStateOf(0) } // 0=All, 1=Festivals, 2=Vratas

    val monthCache = remember { mutableMapOf<String, Map<Int, CalendarDaySummary>>() }
    var monthSummaryMap by remember { mutableStateOf<Map<Int, CalendarDaySummary>>(emptyMap()) }
    var isMonthLoading by remember { mutableStateOf(true) }

    var dayPanchanga by remember { mutableStateOf<JsonObject?>(null) }
    var isDayLoading by remember { mutableStateOf(true) }

    val daysInMonth = remember(viewYear, viewMonth) {
        Calendar.getInstance().apply {
            set(viewYear, viewMonth - 1, 1)
        }.getActualMaximum(Calendar.DAY_OF_MONTH)
    }
    val firstWeekdayOffset = remember(viewYear, viewMonth) {
        val cal = Calendar.getInstance().apply { set(viewYear, viewMonth - 1, 1) }
        cal.get(Calendar.DAY_OF_WEEK) - 1 // 0=Sun .. 6=Sat
    }

    LaunchedEffect(daysInMonth) {
        if (selectedDay > daysInMonth) selectedDay = daysInMonth
    }

    // Fetch all festivals + vratha observances (Ekadashi, Sankashti, Pradosham, Purnima, Amavasya, etc.) for the month
    LaunchedEffect(viewYear, viewMonth) {
        val cacheKey = "$viewYear-$viewMonth"
        monthCache[cacheKey]?.let {
            monthSummaryMap = it
            isMonthLoading = false
            return@LaunchedEffect
        }

        isMonthLoading = true
        val startStr = String.format(Locale.US, "01/%02d/%04d", viewMonth, viewYear)
        val endStr = String.format(Locale.US, "%02d/%02d/%04d", daysInMonth, viewMonth, viewYear)

        val built = withContext(Dispatchers.Default) {
            val festByDay = mutableMapOf<Int, List<String>>()
            val festRes = runCatching {
                OfflineJyotishRepository.computeFestivals(
                    context = context,
                    date = startStr,
                    endDate = endStr,
                    lat = coords.first,
                    lon = coords.second,
                    tz = tz,
                    placeName = "Local"
                )
            }.getOrNull()
            val daysArr = festRes?.arr("days")
            if (daysArr != null) {
                for (i in 0 until daysArr.size()) {
                    val dayObj = daysArr[i].asJsonObject
                    val dArr = dayObj.get("date")
                    if (dArr != null && dArr.isJsonArray && dArr.asJsonArray.size() >= 3) {
                        val dNum = dArr.asJsonArray[2].asInt
                        val names = dayObj.arr("festivals")?.map { it.asString }?.filter { it.isNotBlank() }.orEmpty()
                        if (dNum in 1..31 && names.isNotEmpty()) {
                            festByDay[dNum] = names
                        }
                    }
                }
            }

            val result = linkedMapOf<Int, CalendarDaySummary>()
            for (d in 1..daysInMonth) {
                val dStr = String.format(Locale.US, "%02d/%02d/%04d", d, viewMonth, viewYear)
                val obsRes = runCatching {
                    OfflineJyotishRepository.computeObservances(
                        context = context,
                        date = dStr,
                        lat = coords.first,
                        lon = coords.second,
                        tz = tz,
                        placeName = "Local"
                    )
                }.getOrNull()

                val vrathas = mutableListOf<VrathaItem>()
                var isPurnima = false
                var isAmavasya = false
                val obsArr = obsRes?.arr("observances")
                if (obsArr != null) {
                    for (i in 0 until obsArr.size()) {
                        val o = obsArr[i].asJsonObject
                        val name = o.str("name", "")
                        val tag = o.str("tag", "")
                        val paksha = o.str("paksha", "")
                        val tIdx = o.intVal("tithi_index", 0)
                        if (name.isNotBlank()) {
                            val sHr = formatLocalHours(o.num("start_local_hours", Double.NaN))
                            val eHr = formatLocalHours(o.num("end_local_hours", Double.NaN))
                            val span = if (sHr != null && eHr != null) "$sHr – $eHr" else paksha
                            vrathas.add(VrathaItem(name, tag, paksha, tIdx, span))
                            if (name.contains("Purnima", ignoreCase = true) ||
                                name.contains("Pournami", ignoreCase = true) ||
                                (tIdx == 15 && paksha.equals("Shukla", ignoreCase = true))
                            ) {
                                isPurnima = true
                            }
                            if (name.contains("Amavasya", ignoreCase = true) ||
                                name.contains("Amavasai", ignoreCase = true) ||
                                (tIdx == 15 && paksha.equals("Krishna", ignoreCase = true))
                            ) {
                                isAmavasya = true
                            }
                        }
                    }
                }
                val fests = festByDay[d].orEmpty()
                if (fests.isNotEmpty() || vrathas.isNotEmpty()) {
                    val wCal = Calendar.getInstance().apply { set(viewYear, viewMonth - 1, d) }
                    val wShort = WEEKDAY_SHORT[(wCal.get(Calendar.DAY_OF_WEEK) - 1).coerceIn(0, 6)]
                    result[d] = CalendarDaySummary(
                        dayOfMonth = d,
                        dateStr = dStr,
                        weekdayShort = wShort,
                        festivals = fests,
                        vrathas = vrathas,
                        isPurnima = isPurnima,
                        isAmavasya = isAmavasya
                    )
                }
            }
            result
        }

        monthCache[cacheKey] = built
        monthSummaryMap = built
        isMonthLoading = false
    }

    // Fetch full Panchang for the selected date
    LaunchedEffect(viewYear, viewMonth, selectedDay, profileConfig.riseSetMode) {
        isDayLoading = true
        val selStr = String.format(Locale.US, "%02d/%02d/%04d", selectedDay, viewMonth, viewYear)
        dayPanchanga = runCatching {
            OfflineJyotishRepository.computeMuhurtaPanchanga(
                context = context,
                date = selStr,
                time = "06:30:00",
                lat = coords.first,
                lon = coords.second,
                tz = tz,
                placeName = "Local",
                riseSetMode = profileConfig.riseSetMode
            )
        }.getOrNull()
        isDayLoading = false
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Month Header + Samvatsara / Masa Banner + Interactive Grid
        AppleGroupedCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    if (viewMonth == 1) {
                        viewMonth = 12
                        viewYear -= 1
                    } else {
                        viewMonth -= 1
                    }
                    selectedDay = 1
                }) {
                    Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous month")
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${GREGORIAN_MONTHS[viewMonth - 1]} $viewYear",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    val lunarMonthObj = dayPanchanga?.obj("lunar_month")
                    val masaIdx = lunarMonthObj?.intVal("index", 0) ?: 0
                    val masaName = if (masaIdx in 1..12) HINDU_MASA_NAMES[masaIdx - 1] else ""
                    val adhika = lunarMonthObj?.bool("adhika_maasa", false) == true
                    val samvat = dayPanchanga?.str("samvatsara", "").orEmpty()
                    val subtitle = buildString {
                        if (samvat.isNotBlank()) append(samvat)
                        if (masaName.isNotBlank()) {
                            if (isNotEmpty()) append(" • ")
                            if (adhika) append("Adhika ")
                            append("$masaName Masa")
                        }
                    }
                    if (subtitle.isNotBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (viewYear != todayYear || viewMonth != todayMonth || selectedDay != todayDay) {
                        IconButton(onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            viewYear = todayYear
                            viewMonth = todayMonth
                            selectedDay = todayDay
                        }) {
                            Icon(
                                Icons.Rounded.Today,
                                contentDescription = "Jump to Today",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    IconButton(onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        if (viewMonth == 12) {
                            viewMonth = 1
                            viewYear += 1
                        } else {
                            viewMonth += 1
                        }
                        selectedDay = 1
                    }) {
                        Icon(Icons.Rounded.ChevronRight, contentDescription = "Next month")
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // Weekday header row
            Row(modifier = Modifier.fillMaxWidth()) {
                WEEKDAY_SHORT.forEachIndexed { idx, label ->
                    Text(
                        text = label,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (idx == 0) AppleRed else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            // Calendar grid rows
            val totalCells = firstWeekdayOffset + daysInMonth
            val rows = (totalCells + 6) / 7
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                for (r in 0 until rows) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        for (c in 0 until 7) {
                            val cellIdx = r * 7 + c
                            val dayNum = cellIdx - firstWeekdayOffset + 1
                            if (dayNum < 1 || dayNum > daysInMonth) {
                                Spacer(modifier = Modifier.weight(1f).height(46.dp))
                            } else {
                                val isToday = viewYear == todayYear && viewMonth == todayMonth && dayNum == todayDay
                                val isSelected = dayNum == selectedDay
                                val summary = monthSummaryMap[dayNum]
                                val hasFestival = summary?.festivals?.isNotEmpty() == true
                                val hasVratha = summary?.vrathas?.isNotEmpty() == true
                                val isPurnima = summary?.isPurnima == true
                                val isAmavasya = summary?.isAmavasya == true

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(46.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            when {
                                                isSelected -> MaterialTheme.colorScheme.primary
                                                isToday -> MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                                isPurnima -> VedicGold.copy(alpha = 0.12f)
                                                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                            }
                                        )
                                        .then(
                                            if (isToday && !isSelected) {
                                                Modifier.border(
                                                    1.dp,
                                                    MaterialTheme.colorScheme.primary,
                                                    RoundedCornerShape(10.dp)
                                                )
                                            } else Modifier
                                        )
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                            selectedDay = dayNum
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = dayNum.toString(),
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
                                                fontFeatureSettings = "tnum"
                                            ),
                                            color = when {
                                                isSelected -> MaterialTheme.colorScheme.onPrimary
                                                c == 0 -> AppleRed
                                                else -> MaterialTheme.colorScheme.onSurface
                                            }
                                        )
                                        if (hasFestival || hasVratha || isPurnima || isAmavasya) {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                if (hasFestival) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(5.dp)
                                                            .clip(CircleShape)
                                                            .background(
                                                                if (isSelected) MaterialTheme.colorScheme.onPrimary
                                                                else AppleVedicAccent
                                                            )
                                                    )
                                                }
                                                if (hasVratha) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(5.dp)
                                                            .clip(CircleShape)
                                                            .background(
                                                                if (isSelected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                                                                else Color(0xFF7B61FF)
                                                            )
                                                    )
                                                }
                                                if (isPurnima) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(6.dp)
                                                            .clip(CircleShape)
                                                            .border(
                                                                1.2.dp,
                                                                if (isSelected) MaterialTheme.colorScheme.onPrimary else VedicGold,
                                                                CircleShape
                                                            )
                                                    )
                                                }
                                                if (isAmavasya) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(5.dp)
                                                            .clip(CircleShape)
                                                            .background(
                                                                if (isSelected) MaterialTheme.colorScheme.onPrimary
                                                                else MaterialTheme.colorScheme.onSurface
                                                            )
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

            Spacer(Modifier.height(10.dp))

            // Compact Legend
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LegendDot(color = AppleVedicAccent, label = "Festival")
                LegendDot(color = Color(0xFF7B61FF), label = "Vrata")
                LegendRing(color = VedicGold, label = "Purnima")
                LegendDot(color = MaterialTheme.colorScheme.onSurface, label = "Amavasya")
            }
        }

        // 2. Selected Day Panchang & Festivals
        val selectedDateLabel = String.format(
            Locale.US,
            "%02d %s %04d",
            selectedDay,
            GREGORIAN_MONTHS[viewMonth - 1].take(3),
            viewYear
        )
        VedicSectionHeader("Panchang • $selectedDateLabel")

        if (isDayLoading) {
            VedicShimmerCard(lineCount = 7)
        } else if (dayPanchanga == null) {
            VedicUnavailableCard("Day Panchang")
        } else {
            val p = dayPanchanga!!
            val tithiObj = p.obj("tithi")
            val nakObj = p.obj("nakshatra")
            val yogaObj = p.obj("yoga")
            val karanaObj = p.obj("karana")
            val lunarObj = p.obj("lunar_month")
            val masaIdx = lunarObj.intVal("index", 0)
            val masaStr = if (masaIdx in 1..12) {
                (if (lunarObj.bool("adhika_maasa", false)) "Adhika " else "") + HINDU_MASA_NAMES[masaIdx - 1]
            } else "—"

            val selSummary = monthSummaryMap[selectedDay]
            val dayFests = selSummary?.festivals.orEmpty()
            val obsList = selSummary?.vrathas.orEmpty()

            if (dayFests.isNotEmpty() || obsList.isNotEmpty()) {
                AppleGroupedCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(bottom = 8.dp)
                    ) {
                        Icon(
                            Icons.Rounded.EventAvailable,
                            contentDescription = null,
                            tint = AppleVedicAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            "Festivals & Vratas",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    dayFests.forEachIndexed { idx, fName ->
                        AppleKeyValueRow(
                            label = fName,
                            value = "Festival",
                            showDivider = idx < dayFests.size - 1 || obsList.isNotEmpty()
                        )
                    }
                    obsList.forEachIndexed { idx, obs ->
                        AppleKeyValueRow(
                            label = obs.name,
                            value = obs.timeSpan.ifBlank { obs.paksha },
                            showDivider = idx < obsList.size - 1 || true
                        )
                    }
                    // Show Chandrodaya (Moonrise) right inside the Vrata card for Sankashti / Chandra Darshan
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Brightness3,
                                contentDescription = null,
                                tint = VedicGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                "Chandrodaya (Moonrise)",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = p.str("moonrise", "—"),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Panchanga Angas & Samvat
            AppleGroupedCard {
                AppleKeyValueRow(label = "Samvatsara", value = p.str("samvatsara", "—"))
                AppleKeyValueRow(label = "Masa (Lunar Month)", value = masaStr)
                AppleKeyValueRow(label = "Vara (Weekday)", value = p.str("vara", "—"))
                AppleKeyValueRow(
                    label = "Tithi",
                    value = "${tithiObj.str("paksha", "")} ${tithiObj.str("name", "—")}".trim()
                )
                AppleKeyValueRow(
                    label = "Nakshatra",
                    value = "${nakObj.str("name", "—")} (Pada ${nakObj.intVal("pada", 1)})"
                )
                AppleKeyValueRow(label = "Yoga", value = yogaObj.str("name", "—"))
                AppleKeyValueRow(
                    label = "Karana",
                    value = karanaObj.str("name", "—"),
                    showDivider = false
                )
            }

            // Sun, Moon & Muhurta / Kaala
            AppleGroupedCard {
                AppleKeyValueRow(
                    label = "Sunrise / Sunset",
                    value = "${p.str("sunrise", "—")} / ${p.str("sunset", "—")}"
                )
                AppleKeyValueRow(
                    label = "Moonrise / Moonset",
                    value = "${p.str("moonrise", "—")} / ${p.str("moonset", "—")}"
                )
                AppleKeyValueRow(
                    label = "Abhijit Muhurta",
                    value = formatPair(p.arr("abhijit_muhurta"))
                )
                val amritArr = p.arr("amrit_kaalam")
                val amritText = if (amritArr != null && amritArr.size() > 0) {
                    (0 until amritArr.size()).mapNotNull { i ->
                        val el = amritArr[i]
                        if (el.isJsonArray) formatPair(el.asJsonArray) else null
                    }.joinToString(", ").ifBlank { "—" }
                } else "—"
                AppleKeyValueRow(label = "Amrit Kaalam", value = amritText)

                val kaala = p.obj("kaala_windows")
                AppleKeyValueRow(label = "Rahu Kaalam", value = formatPair(kaala.arr("rahu_kaalam")))
                AppleKeyValueRow(label = "Yamagandam", value = formatPair(kaala.arr("yamagandam")))
                AppleKeyValueRow(
                    label = "Gulika Kaalam",
                    value = formatPair(kaala.arr("gulikai")),
                    showDivider = false
                )
            }
        }

        // 3. All Festivals & Vratas in This Month
        VedicSectionHeader("Festivals & Vratas in ${GREGORIAN_MONTHS[viewMonth - 1]}")

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("All", "Festivals", "Ekadashi & Vratas").forEachIndexed { idx, label ->
                FilterChip(
                    selected = listFilter == idx,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        listFilter = idx
                    },
                    label = { Text(label) }
                )
            }
        }

        if (isMonthLoading) {
            VedicShimmerCard(lineCount = 5)
        } else {
            val filteredDays = monthSummaryMap.values
                .sortedBy { it.dayOfMonth }
                .mapNotNull { day ->
                    val titles = when (listFilter) {
                        1 -> day.festivals
                        2 -> day.vrathas.map { it.name }
                        else -> day.festivals + day.vrathas.map { it.name }
                    }.distinct()
                    if (titles.isEmpty()) null else day to titles
                }

            if (filteredDays.isEmpty()) {
                AppleGroupedCard {
                    Text(
                        "No entries listed for ${GREGORIAN_MONTHS[viewMonth - 1]} $viewYear.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                AppleGroupedCard {
                    filteredDays.forEachIndexed { idx, (item, titles) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                    selectedDay = item.dayOfMonth
                                }
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Text(
                                    text = titles.joinToString(" • "),
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "${item.dayOfMonth} ${GREGORIAN_MONTHS[viewMonth - 1].take(3)} (${item.weekdayShort})",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFeatureSettings = "tnum",
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = if (item.dayOfMonth == selectedDay) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (idx < filteredDays.size - 1) {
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

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(color))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun LegendRing(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(modifier = Modifier.size(7.dp).clip(CircleShape).border(1.3.dp, color, CircleShape))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun formatPair(arr: JsonArray?): String {
    if (arr == null || arr.size() < 2) return "—"
    return "${arr[0].asString} – ${arr[1].asString}"
}

private fun formatLocalHours(hours: Double): String? {
    if (hours.isNaN() || hours.isInfinite()) return null
    val norm = ((hours % 24.0) + 24.0) % 24.0
    val totalMin = kotlin.math.round(norm * 60.0).toInt()
    val hh = (totalMin / 60) % 24
    val mm = totalMin % 60
    return String.format(Locale.US, "%02d:%02d", hh, mm)
}
