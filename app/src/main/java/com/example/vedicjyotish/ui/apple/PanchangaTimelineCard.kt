package com.example.vedicjyotish.ui.apple

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.vedicjyotish.data.astrology.PanchangaTimelineData
import com.example.vedicjyotish.data.astrology.PanchangaTimelineSegment
import com.example.vedicjyotish.data.astrology.arr
import com.example.vedicjyotish.data.astrology.obj
import com.example.vedicjyotish.data.astrology.str
import com.example.vedicjyotish.theme.*
import com.google.gson.JsonObject
import java.util.Locale
import kotlin.math.ceil

private fun formatMinutesTime(minSinceMidnight: Double, use24h: Boolean): String {
    val totalMin = ((kotlin.math.round(minSinceMidnight).toInt() % 1440) + 1440) % 1440
    val hh = totalMin / 60
    val mm = totalMin % 60
    if (use24h) {
        return String.format(Locale.US, "%02d:%02d", hh, mm)
    }
    val period = if (hh >= 12) "PM" else "AM"
    val h12 = if (hh % 12 == 0) 12 else hh % 12
    return String.format(Locale.US, "%d:%02d %s", h12, mm, period)
}

private fun formatHourTick(hour24: Int, use24h: Boolean): String {
    val h = ((hour24 % 24) + 24) % 24
    if (use24h) return String.format(Locale.US, "%02d", h)
    return when {
        h == 0 -> "12a"
        h == 12 -> "12p"
        h > 12 -> "${h - 12}p"
        else -> "${h}a"
    }
}

private fun parseSlotToSolarMinutes(hms: String, sunriseMin: Double): Double? {
    val parts = hms.trim().split(":")
    if (parts.size < 2) return null
    val h = parts[0].toIntOrNull() ?: return null
    val m = parts[1].toIntOrNull() ?: return null
    val s = parts.getOrNull(2)?.toIntOrNull() ?: 0
    var slotMin = h * 60.0 + m + s / 60.0
    if (slotMin < sunriseMin - 120.0) slotMin += 1440.0
    return slotMin
}

@Composable
fun PanchangaTimelineCard(
    timeline: PanchangaTimelineData?,
    panchanga: JsonObject?,
    nowMinSinceMidnight: Double,
    modifier: Modifier = Modifier
) {
    var use24h by remember { mutableStateOf(false) }

    val pulseTransition = rememberInfiniteTransition(label = "live_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )

    AppleGroupedCard(modifier = modifier, contentPadding = 14.dp) {
        // Header Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "24-Hour Solar Day Timeline (सूर्योदय से सूर्योदय)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2
                )
                Spacer(Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WbSunny,
                        contentDescription = null,
                        tint = AppleOrange,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Live Panchangam Transitions",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(AppleGreen.copy(alpha = 0.14f))
                        .border(0.5.dp, AppleGreen.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .alpha(pulseAlpha)
                            .clip(CircleShape)
                            .background(AppleGreen)
                    )
                    Text(
                        text = "LIVE ${formatMinutesTime(nowMinSinceMidnight, use24h)}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = AppleGreen,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum")
                    )
                }
            }

            Spacer(Modifier.width(8.dp))

            VedicSegmentedControl(
                options = listOf("12h", "24h"),
                selectedIndex = if (use24h) 1 else 0,
                onOptionSelected = { use24h = (it == 1) },
                modifier = Modifier.width(104.dp)
            )
        }

        Spacer(Modifier.height(12.dp))

        if (timeline == null) {
            Text(
                text = "Computing 24-hour solar day transitions...",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 16.dp)
            )
            return@AppleGroupedCard
        }

        val sunriseMin = timeline.sunriseMin
        val sunsetMin = timeline.sunsetMin
        val nextSunriseMin = timeline.nextSunriseMin
        val totalSpan = (nextSunriseMin - sunriseMin).coerceAtLeast(60.0)

        fun toFrac(m: Double): Float = ((m - sunriseMin) / totalSpan).toFloat().coerceIn(0f, 1f)

        val sunsetFrac = toFrac(sunsetMin)
        val adjustedNowMin = if (nowMinSinceMidnight < sunriseMin) nowMinSinceMidnight + 1440.0 else nowMinSinceMidnight
        val nowFrac = if (adjustedNowMin in sunriseMin..nextSunriseMin) toFrac(adjustedNowMin) else null

        val labelColW = 78.dp
        val trackW = 640.dp
        val scrollState = rememberScrollState()

        // Hourly ticks
        val firstHour = ceil(sunriseMin / 60.0).toInt()
        val hourTicks = buildList {
            var h = firstHour
            while (h * 60.0 < nextSunriseMin - 20.0) {
                val frac = toFrac(h * 60.0)
                add(frac to formatHourTick(h, use24h))
                h++
            }
        }

        // Choghadiya slots
        val chogSlots = buildList {
            val chogObj = panchanga.obj("choghadiya")
            val combined = buildList {
                chogObj?.arr("day")?.let { d -> for (i in 0 until d.size()) add(d[i].asJsonObject) }
                chogObj?.arr("night")?.let { n -> for (i in 0 until n.size()) add(n[i].asJsonObject) }
            }
            for (slot in combined) {
                val name = slot.str("name", "")
                val sMin = parseSlotToSolarMinutes(slot.str("start", ""), sunriseMin) ?: continue
                var eMin = parseSlotToSolarMinutes(slot.str("end", ""), sunriseMin) ?: continue
                if (eMin < sMin) eMin += 1440.0
                val l = toFrac(sMin)
                val r = toFrac(eMin)
                if (r > l) add(Triple(name, l, r - l))
            }
        }

        val abhijitArr = panchanga.arr("abhijit_muhurta")
        val abhijitSpan = if (abhijitArr != null && abhijitArr.size() >= 2) {
            val s = parseSlotToSolarMinutes(abhijitArr[0].asString, sunriseMin)
            val e = parseSlotToSolarMinutes(abhijitArr[1].asString, sunriseMin)
            if (s != null && e != null) {
                val l = toFrac(s)
                val r = toFrac(if (e < s) e + 1440.0 else e)
                if (r > l) l to (r - l) else null
            } else null
        } else null

        val rahuArr = panchanga.obj("kaala_windows").arr("rahu_kaalam")
        val rahuSpan = if (rahuArr != null && rahuArr.size() >= 2) {
            val s = parseSlotToSolarMinutes(rahuArr[0].asString, sunriseMin)
            val e = parseSlotToSolarMinutes(rahuArr[1].asString, sunriseMin)
            if (s != null && e != null) {
                val l = toFrac(s)
                val r = toFrac(if (e < s) e + 1440.0 else e)
                if (r > l) l to (r - l) else null
            } else null
        } else null

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                .horizontalScroll(scrollState)
        ) {
            Column(modifier = Modifier.width(labelColW + trackW)) {
                // Solar Axis Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .width(labelColW)
                            .fillMaxHeight()
                            .padding(horizontal = 8.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = "SOLAR",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Box(
                        modifier = Modifier
                            .width(trackW)
                            .fillMaxHeight()
                    ) {
                        // Sunrise left
                        Text(
                            text = "☀ ${formatMinutesTime(sunriseMin, use24h)}",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = AppleOrange,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(start = 4.dp, top = 4.dp)
                        )
                        // Sunset marker
                        Row(
                            modifier = Modifier
                                .offset(x = (trackW * sunsetFrac) - 26.dp, y = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                Icons.Rounded.WbTwilight,
                                contentDescription = null,
                                tint = AppleOrange,
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                text = formatMinutesTime(sunsetMin, use24h),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = AppleOrange
                            )
                        }
                        // Next sunrise right
                        Text(
                            text = "☀ ${formatMinutesTime(nextSunriseMin, use24h)}",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = AppleOrange,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(end = 4.dp, top = 4.dp)
                        )
                        // Hour ticks
                        hourTicks.forEach { (frac, label) ->
                            Text(
                                text = label,
                                fontSize = 9.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .offset(x = (trackW * frac) - 8.dp, y = 26.dp)
                            )
                        }
                    }
                }

                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)

                // Tracks with Day/Night background + Live Now Needle
                Box(modifier = Modifier.fillMaxWidth()) {
                    // Backdrop layer
                    Row(modifier = Modifier.matchParentSize()) {
                        Spacer(modifier = Modifier.width(labelColW))
                        Box(modifier = Modifier.width(trackW).fillMaxHeight()) {
                            // Day shading
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .width(trackW * sunsetFrac)
                                    .background(AppleOrange.copy(alpha = 0.04f))
                            )
                            // Night shading
                            Box(
                                modifier = Modifier
                                    .offset(x = trackW * sunsetFrac)
                                    .fillMaxHeight()
                                    .width(trackW * (1f - sunsetFrac))
                                    .background(Color(0xFF5856D6).copy(alpha = 0.08f))
                            )
                            // Live Now Needle
                            if (nowFrac != null) {
                                Box(
                                    modifier = Modifier
                                        .offset(x = trackW * nowFrac)
                                        .fillMaxHeight()
                                        .width(2.dp)
                                        .background(AppleGreen)
                                )
                            }
                        }
                    }

                    // Foreground tracks
                    Column(modifier = Modifier.fillMaxWidth()) {
                        LimbTimelineTrack(
                            label = "Tithi",
                            segments = timeline.tithis,
                            labelColW = labelColW,
                            trackW = trackW,
                            sunriseMin = sunriseMin,
                            totalSpan = totalSpan,
                            use24h = use24h,
                            accentColor = AppleOrange
                        )
                        LimbTimelineTrack(
                            label = "Nakshatra",
                            segments = timeline.nakshatras,
                            labelColW = labelColW,
                            trackW = trackW,
                            sunriseMin = sunriseMin,
                            totalSpan = totalSpan,
                            use24h = use24h,
                            accentColor = AppleGreen
                        )
                        LimbTimelineTrack(
                            label = "Yoga",
                            segments = timeline.yogas,
                            labelColW = labelColW,
                            trackW = trackW,
                            sunriseMin = sunriseMin,
                            totalSpan = totalSpan,
                            use24h = use24h,
                            accentColor = AppleBlue
                        )
                        LimbTimelineTrack(
                            label = "Karana",
                            segments = timeline.karanas,
                            labelColW = labelColW,
                            trackW = trackW,
                            sunriseMin = sunriseMin,
                            totalSpan = totalSpan,
                            use24h = use24h,
                            accentColor = Color(0xFFAF52DE)
                        )

                        if (chogSlots.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(40.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TrackLabelCell("Choghadiya", labelColW)
                                Box(modifier = Modifier.width(trackW).fillMaxHeight()) {
                                    chogSlots.forEach { (name, leftFrac, widthFrac) ->
                                        val isGood = name in setOf("Amrit", "Shubh", "Labh", "Char")
                                        val isBad = name in setOf("Kaal", "Rog", "Udveg")
                                        val col = when {
                                            isGood -> AppleGreen
                                            isBad -> AppleRed
                                            else -> AppleOrange
                                        }
                                        Box(
                                            modifier = Modifier
                                                .offset(x = trackW * leftFrac + 1.dp, y = 4.dp)
                                                .width((trackW * widthFrac - 2.dp).coerceAtLeast(10.dp))
                                                .height(32.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(col.copy(alpha = 0.14f))
                                                .border(0.5.dp, col.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
                                                .padding(horizontal = 3.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = name,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = col,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                        }

                        if (abhijitSpan != null || rahuSpan != null) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(34.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TrackLabelCell("Kaal/Muhurat", labelColW)
                                Box(modifier = Modifier.width(trackW).fillMaxHeight()) {
                                    abhijitSpan?.let { (leftF, widthF) ->
                                        Box(
                                            modifier = Modifier
                                                .offset(x = trackW * leftF, y = 4.dp)
                                                .width((trackW * widthF).coerceAtLeast(24.dp))
                                                .height(26.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(AppleGreen.copy(alpha = 0.18f))
                                                .border(0.5.dp, AppleGreen.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                                                .padding(horizontal = 4.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "Abhijit",
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = AppleGreen,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                    rahuSpan?.let { (leftF, widthF) ->
                                        Box(
                                            modifier = Modifier
                                                .offset(x = trackW * leftF, y = 4.dp)
                                                .width((trackW * widthF).coerceAtLeast(24.dp))
                                                .height(26.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(AppleRed.copy(alpha = 0.18f))
                                                .border(0.5.dp, AppleRed.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                                                .padding(horizontal = 4.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "Rahu Kaal",
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = AppleRed,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                        }

                        // Vara track
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(32.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TrackLabelCell("Vara", labelColW)
                            Box(
                                modifier = Modifier
                                    .width(trackW)
                                    .fillMaxHeight(),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${panchanga.str("vara", "—")} — ${formatMinutesTime(sunriseMin, use24h)} to ${formatMinutesTime(nextSunriseMin, use24h)}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackLabelCell(label: String, width: Dp) {
    Box(
        modifier = Modifier
            .width(width)
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.30f))
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(
            text = label.uppercase(),
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun LimbTimelineTrack(
    label: String,
    segments: List<PanchangaTimelineSegment>,
    labelColW: Dp,
    trackW: Dp,
    sunriseMin: Double,
    totalSpan: Double,
    use24h: Boolean,
    accentColor: Color
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TrackLabelCell(label, labelColW)
        Box(
            modifier = Modifier
                .width(trackW)
                .fillMaxHeight()
        ) {
            segments.forEachIndexed { idx, seg ->
                val leftFrac = ((seg.startMin - sunriseMin) / totalSpan).toFloat().coerceIn(0f, 1f)
                val rightFrac = ((seg.endMin - sunriseMin) / totalSpan).toFloat().coerceIn(0f, 1f)
                val widthFrac = (rightFrac - leftFrac).coerceAtLeast(0.02f)
                val segW = (trackW * widthFrac - 2.dp).coerceAtLeast(16.dp)
                val endLabel = if (idx < segments.size - 1) formatMinutesTime(seg.endMin, use24h) else null

                Box(
                    modifier = Modifier
                        .offset(x = trackW * leftFrac + 1.dp, y = 5.dp)
                        .width(segW)
                        .height(34.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(accentColor.copy(alpha = 0.12f))
                        .border(0.5.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    val text = if (endLabel != null) "${seg.name} • → $endLabel" else seg.name
                    Text(
                        text = text,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
}
