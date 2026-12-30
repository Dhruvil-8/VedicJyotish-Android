package com.example.vedicjyotish.ui.apple

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.vedicjyotish.data.astrology.*
import com.example.vedicjyotish.theme.*
import com.google.gson.JsonObject
import java.util.Calendar
import java.util.Locale

private val WEEKDAYS_SHORT = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
private val MONTHS_LONG = listOf(
    "January", "February", "March", "April", "May", "June",
    "July", "August", "September", "October", "November", "December"
)

data class CalendarDayRecord(
    val dayOfMonth: Int,
    val dateStr: String,
    val weekdayName: String,
    val varaSanskrit: String,
    val tithiName: String,
    val tithiIndex: Int,
    val paksha: String,
    val nakshatraName: String,
    val yogaName: String,
    val karanaName: String,
    val masaAmanta: String,
    val masaPurnimanta: String,
    val isAdhika: Boolean,
    val ritu: String,
    val ayana: String,
    val vikramSamvat: Int,
    val shakaSamvat: Int,
    val sunrise: String,
    val sunset: String,
    val rahuKaal: String,
    val abhijitMuhurat: String,
    val vrats: List<String>,
    val isEkadashi: Boolean,
    val isPradosh: Boolean,
    val isPurnima: Boolean,
    val isAmavasya: Boolean,
    val isSankranti: Boolean
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HinduCalendarView(
    profileConfig: OfflineProfileConfig,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val (cityName, tz, coords) = remember { ProfileStore.getClockLocation(context) }

    val todayCal = remember { Calendar.getInstance() }
    val todayYear = todayCal.get(Calendar.YEAR)
    val todayMonth = todayCal.get(Calendar.MONTH) + 1 // 1..12
    val todayDay = todayCal.get(Calendar.DAY_OF_MONTH)

    var viewYear by remember { mutableIntStateOf(todayYear) }
    var viewMonth by remember { mutableIntStateOf(todayMonth) }
    var selectedDay by remember { mutableIntStateOf(todayDay) }
    var showDaySheet by remember { mutableStateOf(false) }
    var tradition by remember { mutableStateOf(ProfileStore.getCalendarTradition(context)) } // "amanta" | "purnimanta"
    var listFilter by remember { mutableIntStateOf(0) } // 0=All, 1=Festivals/Sankranti, 2=Vratas

    var monthResponse by remember { mutableStateOf<JsonObject?>(null) }
    var dayRecords by remember { mutableStateOf<Map<Int, CalendarDayRecord>>(emptyMap()) }
    var isMonthLoading by remember { mutableStateOf(true) }

    val daysInMonth = remember(viewYear, viewMonth) {
        Calendar.getInstance().apply {
            set(viewYear, viewMonth - 1, 1)
        }.getActualMaximum(Calendar.DAY_OF_MONTH)
    }
    val firstWeekdayOffset = remember(viewYear, viewMonth) {
        Calendar.getInstance().apply { set(viewYear, viewMonth - 1, 1) }
            .get(Calendar.DAY_OF_WEEK) - 1 // 0=Sun .. 6=Sat
    }

    LaunchedEffect(daysInMonth) {
        if (selectedDay > daysInMonth) selectedDay = daysInMonth
    }

    fun stepMonth(delta: Int) {
        haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
        val cal = Calendar.getInstance().apply {
            set(viewYear, viewMonth - 1, 1)
            add(Calendar.MONTH, delta)
        }
        viewYear = cal.get(Calendar.YEAR)
        viewMonth = cal.get(Calendar.MONTH) + 1
        selectedDay = if (viewYear == todayYear && viewMonth == todayMonth) todayDay else 1
    }

    // Single fast call to Rust `chart/calendar` (backed by LRU + disk cache)
    LaunchedEffect(viewYear, viewMonth, tradition, profileConfig.riseSetMode, coords, tz) {
        isMonthLoading = true
        val res = runCatching {
            OfflineJyotishRepository.computeCalendarMonth(
                context = context,
                year = viewYear,
                month = viewMonth,
                lat = coords.first,
                lon = coords.second,
                tz = tz,
                tradition = tradition,
                riseSetMode = profileConfig.riseSetMode
            )
        }.getOrNull()
        monthResponse = res

        val map = linkedMapOf<Int, CalendarDayRecord>()
        val daysArr = res?.arr("days")
        if (daysArr != null) {
            for (i in 0 until daysArr.size()) {
                val o = daysArr[i].asJsonObject
                val dNum = o.intVal("day_of_month", 0)
                if (dNum !in 1..31) continue
                val vrats = o.arr("vrats")?.mapNotNull { it.asString.takeIf(String::isNotBlank) }.orEmpty()
                map[dNum] = CalendarDayRecord(
                    dayOfMonth = dNum,
                    dateStr = o.str("date", ""),
                    weekdayName = o.str("day_of_week", ""),
                    varaSanskrit = o.str("vara_sanskrit", ""),
                    tithiName = o.str("tithi_name", "—"),
                    tithiIndex = o.intVal("tithi_index", 1),
                    paksha = o.str("paksha", ""),
                    nakshatraName = o.str("nakshatra_name", "—"),
                    yogaName = o.str("yoga_name", "—"),
                    karanaName = o.str("karana_name", "—"),
                    masaAmanta = o.str("masa_amanta", ""),
                    masaPurnimanta = o.str("masa_purnimanta", ""),
                    isAdhika = o.bool("is_adhika", false),
                    ritu = o.str("ritu", ""),
                    ayana = o.str("ayana", ""),
                    vikramSamvat = o.intVal("vikram_samvat", viewYear + 57),
                    shakaSamvat = o.intVal("shaka_samvat", viewYear - 78),
                    sunrise = o.str("sunrise", "—"),
                    sunset = o.str("sunset", "—"),
                    rahuKaal = o.str("rahu_kaal", "—"),
                    abhijitMuhurat = o.str("abhijit_muhurat", "—"),
                    vrats = vrats,
                    isEkadashi = o.bool("is_ekadashi", false),
                    isPradosh = o.bool("is_pradosh", false),
                    isPurnima = o.bool("is_purnima", false),
                    isAmavasya = o.bool("is_amavasya", false),
                    isSankranti = o.bool("is_sankranti", false)
                )
            }
        }
        dayRecords = map
        isMonthLoading = false
    }

    val selectedRec = dayRecords[selectedDay]
    val headerMasa = remember(selectedRec, monthResponse, tradition) {
        val m = if (tradition == "purnimanta") selectedRec?.masaPurnimanta else selectedRec?.masaAmanta
        when {
            !m.isNullOrBlank() -> if (selectedRec?.isAdhika == true) "Adhik Masa • $m" else "$m Masa"
            else -> monthResponse?.str("primary_masa", "").orEmpty()
        }
    }
    val headerSamvat = remember(selectedRec, monthResponse) {
        val v = selectedRec?.vikramSamvat ?: monthResponse?.intVal("vikram_samvat", viewYear + 57) ?: (viewYear + 57)
        val s = selectedRec?.shakaSamvat ?: monthResponse?.intVal("shaka_samvat", viewYear - 78) ?: (viewYear - 78)
        "Vikram $v • Shaka $s"
    }

    fun shareDayPanchang(rec: CalendarDayRecord) {
        val cityShort = cityName.substringBefore(",")
        val masaLabel = if (tradition == "purnimanta") rec.masaPurnimanta else rec.masaAmanta
        val summary = buildString {
            append("🕉️ Panchang — ${rec.dateStr} (${rec.weekdayName}) • $cityShort\n")
            append("Tithi: ${rec.paksha} ${rec.tithiName} | Nakshatra: ${rec.nakshatraName}\n")
            append("Sunrise: ${rec.sunrise} | Sunset: ${rec.sunset}\n")
            append("Rahu Kaal: ${rec.rahuKaal} | Abhijit: ${rec.abhijitMuhurat}")
            if (masaLabel.isNotBlank()) {
                append("\n$masaLabel • Vikram ${rec.vikramSamvat} • Shaka ${rec.shakaSamvat}")
            }
            if (rec.vrats.isNotEmpty()) {
                append("\nFestivals: ${rec.vrats.joinToString(", ")}")
            }
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, summary)
        }
        runCatching { context.startActivity(Intent.createChooser(intent, "Share Today's Panchang")) }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Amanta / Purnimanta Tradition Toggle
        VedicSegmentedControl(
            options = listOf("Amanta", "Purnimanta"),
            selectedIndex = if (tradition == "purnimanta") 1 else 0,
            onOptionSelected = { idx ->
                val next = if (idx == 1) "purnimanta" else "amanta"
                if (next != tradition) {
                    haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    tradition = next
                    ProfileStore.setCalendarTradition(context, next)
                }
            },
            modifier = Modifier.fillMaxWidth()
        )

        // 1. Month Header + Samvat/Masa Banner + Calendar Grid (swipe placed on header only so vertical scroll stays silky smooth)
        AppleGroupedCard {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(viewYear, viewMonth) {
                        var totalDrag = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { totalDrag = 0f },
                            onDragEnd = {
                                if (totalDrag < -90f) stepMonth(1)
                                else if (totalDrag > 90f) stepMonth(-1)
                            },
                            onHorizontalDrag = { _, dragAmount -> totalDrag += dragAmount }
                        )
                    },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { stepMonth(-1) }) {
                    Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous month")
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${MONTHS_LONG[viewMonth - 1]} $viewYear",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (headerMasa.isNotBlank()) {
                        Text(
                            text = headerMasa,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = headerSamvat,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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
                                contentDescription = "Today",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    IconButton(onClick = { stepMonth(1) }) {
                        Icon(Icons.Rounded.ChevronRight, contentDescription = "Next month")
                    }
                }
            }

            // Weekday header row
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                WEEKDAYS_SHORT.forEachIndexed { idx, label ->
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

            if (isMonthLoading && dayRecords.isEmpty()) {
                VedicShimmerCard(lineCount = 5)
            } else {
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
                                    Spacer(modifier = Modifier.weight(1f).height(48.dp))
                                } else {
                                    val isToday = viewYear == todayYear && viewMonth == todayMonth && dayNum == todayDay
                                    val isSelected = dayNum == selectedDay
                                    val rec = dayRecords[dayNum]
                                    val hasFestival = rec?.vrats?.any { !it.contains("Vrat", true) && !it.contains("Ekadashi", true) && !it.contains("Pradosh", true) } == true
                                    val hasVrata = rec != null && (rec.isEkadashi || rec.isPradosh)
                                    val isSankranti = rec?.isSankranti == true
                                    val isPurnima = rec?.isPurnima == true
                                    val isAmavasya = rec?.isAmavasya == true

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(
                                                when {
                                                    isSelected -> MaterialTheme.colorScheme.primary
                                                    isToday -> MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                                    isPurnima -> VedicGold.copy(alpha = 0.14f)
                                                    isSankranti -> AppleOrange.copy(alpha = 0.12f)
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
                                                showDaySheet = true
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
                                            if (hasFestival || hasVrata || isPurnima || isAmavasya || isSankranti) {
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    if (hasFestival) {
                                                        Box(
                                                            modifier = Modifier.size(5.dp).clip(CircleShape).background(
                                                                if (isSelected) MaterialTheme.colorScheme.onPrimary else AppleVedicAccent
                                                            )
                                                        )
                                                    }
                                                    if (hasVrata) {
                                                        Box(
                                                            modifier = Modifier.size(5.dp).clip(CircleShape).background(
                                                                if (isSelected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f) else Color(0xFF7B61FF)
                                                            )
                                                        )
                                                    }
                                                    if (isSankranti) {
                                                        Box(
                                                            modifier = Modifier.size(5.dp).clip(CircleShape).background(
                                                                if (isSelected) MaterialTheme.colorScheme.onPrimary else AppleOrange
                                                            )
                                                        )
                                                    }
                                                    if (isPurnima) {
                                                        Box(
                                                            modifier = Modifier.size(6.dp).clip(CircleShape).border(
                                                                1.2.dp,
                                                                if (isSelected) MaterialTheme.colorScheme.onPrimary else VedicGold,
                                                                CircleShape
                                                            )
                                                        )
                                                    }
                                                    if (isAmavasya) {
                                                        Box(
                                                            modifier = Modifier.size(5.dp).clip(CircleShape).background(
                                                                if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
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
            }

            Spacer(Modifier.height(10.dp))

            // Compact Legend
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LegendDot(color = AppleVedicAccent, label = "Festival")
                LegendDot(color = Color(0xFF7B61FF), label = "Vrata")
                LegendDot(color = AppleOrange, label = "Sankranti")
                LegendRing(color = VedicGold, label = "Purnima")
                LegendDot(color = MaterialTheme.colorScheme.onSurface, label = "Amavasya")
            }
        }

        // 2. Monthly Festivals & Vratas List (tapping any day or entry opens the modern bottom sheet)
        VedicSectionHeader("Festivals • ${MONTHS_LONG[viewMonth - 1]}")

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

        val filteredDays = remember(dayRecords, listFilter) {
            dayRecords.values
                .sortedBy { it.dayOfMonth }
                .mapNotNull { rec ->
                    val titles = when (listFilter) {
                        1 -> rec.vrats.filter {
                            !it.contains("Ekadashi", true) && !it.contains("Pradosh", true) &&
                                !it.contains("Purnima", true) && !it.contains("Amavasya", true)
                        }
                        2 -> rec.vrats.filter {
                            it.contains("Ekadashi", true) || it.contains("Pradosh", true) ||
                                it.contains("Vrat", true) || it.contains("Chaturthi", true) ||
                                it.contains("Purnima", true) || it.contains("Amavasya", true)
                        }
                        else -> rec.vrats
                    }.distinct()
                    if (titles.isEmpty()) null else rec to titles
                }
        }

        if (filteredDays.isEmpty()) {
            AppleGroupedCard {
                Text(
                    "No entries listed for ${MONTHS_LONG[viewMonth - 1]} $viewYear.",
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
                                showDaySheet = true
                            }
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = titles.joinToString(" • "),
                            modifier = Modifier.weight(1f).padding(end = 12.dp),
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${item.dayOfMonth} ${MONTHS_LONG[viewMonth - 1].take(3)}",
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

    // Modern pull-up drawer showing full Panchanga, Moonrise/Moonset, Muhurta & Festivals for any tapped date
    if (showDaySheet) {
        val rec = dayRecords[selectedDay]
        val sheetDateStr = String.format(Locale.US, "%02d/%02d/%04d", selectedDay, viewMonth, viewYear)
        var extraPanchanga by remember(sheetDateStr, profileConfig.riseSetMode) { mutableStateOf<JsonObject?>(null) }
        var isExtraLoading by remember(sheetDateStr, profileConfig.riseSetMode) { mutableStateOf(true) }

        LaunchedEffect(sheetDateStr, profileConfig.riseSetMode) {
            isExtraLoading = true
            extraPanchanga = runCatching {
                OfflineJyotishRepository.computeMuhurtaPanchanga(
                    context = context,
                    date = sheetDateStr,
                    time = "06:30:00",
                    lat = coords.first,
                    lon = coords.second,
                    tz = tz,
                    placeName = cityName.substringBefore(","),
                    riseSetMode = profileConfig.riseSetMode
                )
            }.getOrNull()
            isExtraLoading = false
        }

        ModalBottomSheet(
            onDismissRequest = { showDaySheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "$selectedDay ${MONTHS_LONG[viewMonth - 1]} $viewYear",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val sub = when {
                            rec != null -> "${rec.weekdayName} (${rec.varaSanskrit}) • Vikram ${rec.vikramSamvat}"
                            extraPanchanga != null -> "${extraPanchanga.str("vara", "")} • ${extraPanchanga.str("samvatsara", "")}".trim(' ', '•')
                            else -> sheetDateStr
                        }
                        Text(
                            text = sub,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (rec != null) {
                        FilledTonalIconButton(onClick = { shareDayPanchang(rec) }) {
                            Icon(Icons.Rounded.Share, contentDescription = "Share Panchang")
                        }
                    }
                }

                if (rec != null && (rec.isAdhika || rec.isSankranti || rec.isEkadashi || rec.isPurnima || rec.isAmavasya)) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (rec.isAdhika) VedicBadge(text = "Adhik Masa", accentColor = AppleOrange)
                        if (rec.isSankranti) VedicBadge(text = "Sankranti", accentColor = AppleOrange)
                        if (rec.isEkadashi) VedicBadge(text = "Ekadashi", accentColor = Color(0xFF7B61FF))
                        if (rec.isPurnima) VedicBadge(text = "Purnima", accentColor = VedicGold)
                        if (rec.isAmavasya) VedicBadge(text = "Amavasya", accentColor = MaterialTheme.colorScheme.onSurface)
                    }
                }

                if (rec != null && rec.vrats.isNotEmpty()) {
                    AppleGroupedCard {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(bottom = 6.dp)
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
                        rec.vrats.forEachIndexed { idx, name ->
                            AppleKeyValueRow(
                                label = name,
                                value = rec.weekdayName,
                                showDivider = idx < rec.vrats.size - 1
                            )
                        }
                    }
                }

                val ep = extraPanchanga
                if (rec == null && ep == null && isExtraLoading) {
                    VedicShimmerCard(lineCount = 6)
                } else {
                    val activeMasa = if (rec != null) {
                        val m = if (tradition == "purnimanta") rec.masaPurnimanta else rec.masaAmanta
                        (if (rec.isAdhika) "Adhik " else "") + m
                    } else "—"
                    val tithiText = rec?.let { "${it.paksha} ${it.tithiName}".trim() }
                        ?: ep?.obj("tithi")?.let { "${it.str("paksha", "")} ${it.str("name", "—")}".trim() }
                        ?: "—"
                    val nakObj = ep?.obj("nakshatra")
                    val nakPada = nakObj?.intVal("pada", 0) ?: 0
                    val nakName = rec?.nakshatraName ?: nakObj?.str("name", "—") ?: "—"
                    val nakText = if (nakPada > 0) "$nakName (Pada $nakPada)" else nakName
                    val yogaText = rec?.yogaName ?: ep?.obj("yoga")?.str("name", "—") ?: "—"
                    val karanaText = rec?.karanaName ?: ep?.obj("karana")?.str("name", "—") ?: "—"

                    AppleGroupedCard {
                        if (activeMasa != "—") AppleKeyValueRow(label = "Lunar Month", value = activeMasa)
                        val samvatsara = ep?.str("samvatsara", "").orEmpty()
                        if (samvatsara.isNotBlank()) AppleKeyValueRow(label = "Samvatsara", value = samvatsara)
                        if (rec != null && (rec.ritu.isNotBlank() || rec.ayana.isNotBlank())) {
                            AppleKeyValueRow(
                                label = "Ritu / Ayana",
                                value = "${rec.ritu} • ${rec.ayana}".trim(' ', '•')
                            )
                        }
                        AppleKeyValueRow(label = "Tithi", value = tithiText)
                        AppleKeyValueRow(label = "Nakshatra", value = nakText)
                        AppleKeyValueRow(label = "Yoga", value = yogaText)
                        AppleKeyValueRow(label = "Karana", value = karanaText, showDivider = false)
                    }

                    val kaala = ep?.obj("kaala_windows")
                    fun fmtArr(a: com.google.gson.JsonArray?): String =
                        if (a != null && a.size() >= 2) "${a[0].asString} – ${a[1].asString}" else "—"
                    val amritArr = ep?.arr("amrit_kaalam")
                    val amritText = if (amritArr != null && amritArr.size() > 0) {
                        (0 until amritArr.size()).mapNotNull { i ->
                            val el = amritArr[i]
                            if (el.isJsonArray) fmtArr(el.asJsonArray) else null
                        }.joinToString(", ").ifBlank { "—" }
                    } else "—"

                    AppleGroupedCard {
                        AppleKeyValueRow(
                            label = "Sunrise / Sunset",
                            value = "${rec?.sunrise ?: ep?.str("sunrise", "—") ?: "—"} / ${rec?.sunset ?: ep?.str("sunset", "—") ?: "—"}"
                        )
                        val mr = ep?.str("moonrise", "—") ?: "—"
                        val ms = ep?.str("moonset", "—") ?: "—"
                        if (mr != "—" || ms != "—") {
                            AppleKeyValueRow(label = "Moonrise / Moonset", value = "$mr / $ms")
                        }
                        AppleKeyValueRow(
                            label = "Abhijit Muhurta",
                            value = rec?.abhijitMuhurat ?: fmtArr(ep?.arr("abhijit_muhurta")),
                            valueColor = AppleGreen
                        )
                        if (amritText != "—") {
                            AppleKeyValueRow(label = "Amrit Kaalam", value = amritText, valueColor = AppleGreen)
                        }
                        AppleKeyValueRow(
                            label = "Rahu Kaalam",
                            value = rec?.rahuKaal ?: fmtArr(kaala?.arr("rahu_kaalam")),
                            valueColor = AppleRed
                        )
                        val yama = fmtArr(kaala?.arr("yamagandam"))
                        val gulika = fmtArr(kaala?.arr("gulikai"))
                        if (yama != "—") AppleKeyValueRow(label = "Yamagandam", value = yama)
                        if (gulika != "—") {
                            AppleKeyValueRow(label = "Gulika Kaalam", value = gulika, showDivider = false)
                        } else if (yama == "—") {
                            AppleKeyValueRow(
                                label = "Vikram / Shaka",
                                value = "${rec?.vikramSamvat ?: (viewYear + 57)} / ${rec?.shakaSamvat ?: (viewYear - 78)}",
                                showDivider = false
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
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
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
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}
