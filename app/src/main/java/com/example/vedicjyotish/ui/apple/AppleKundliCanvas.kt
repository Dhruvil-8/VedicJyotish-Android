package com.example.vedicjyotish.ui.apple

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.vedicjyotish.data.astrology.arr
import com.example.vedicjyotish.data.astrology.bool
import com.example.vedicjyotish.data.astrology.intVal
import com.example.vedicjyotish.data.astrology.num
import com.example.vedicjyotish.data.astrology.obj
import com.example.vedicjyotish.data.astrology.str
import com.google.gson.JsonObject

data class ChartPlanetEntry(
    val name: String,
    val shortName: String,
    val signDegree: Double? = null,
    val isRetrograde: Boolean = false,
    val isTransit: Boolean = false
)

data class ChartHouseData(
    val houseNumber: Int,
    val sign: String,
    val signNumber: Int,
    val lord: String = "",
    val planets: List<ChartPlanetEntry> = emptyList(),
    val transitPlanets: List<ChartPlanetEntry> = emptyList()
)

private val SIGN_NAMES = listOf(
    "Aries", "Taurus", "Gemini", "Cancer", "Leo", "Virgo",
    "Libra", "Scorpio", "Sagittarius", "Capricorn", "Aquarius", "Pisces"
)

private val SIGN_ABBR = listOf(
    "ar", "ta", "ge", "cn", "le", "vi",
    "li", "sc", "sg", "cp", "aq", "pi"
)

fun signNumber(sign: String): Int {
    val clean = sign.trim().lowercase()
    val fullIdx = SIGN_NAMES.indexOfFirst { it.equals(clean, ignoreCase = true) }
    if (fullIdx >= 0) return fullIdx + 1
    val abbrIdx = SIGN_ABBR.indexOf(clean)
    return if (abbrIdx >= 0) abbrIdx + 1 else 1
}

fun fullSignName(sign: String): String {
    if (sign.isBlank()) return ""
    val idx = signNumber(sign) - 1
    return SIGN_NAMES.getOrElse(idx) { sign }
}

private fun shortPlanet(name: String): String = when (name.trim().lowercase()) {
    "sun" -> "Su"
    "moon" -> "Mo"
    "mars" -> "Ma"
    "mercury" -> "Me"
    "jupiter" -> "Ju"
    "venus" -> "Ve"
    "saturn" -> "Sa"
    "rahu" -> "Ra"
    "ketu" -> "Ke"
    "ascendant", "lagna" -> "Asc"
    else -> name.take(2)
}

/**
 * Normalizes both D1 (`houses` array with `occupants`) and divisional charts
 * (`divisional_charts.<Varga>` with `lagna` + `planets`) into 12 [ChartHouseData] entries.
 */
fun buildChartHouses(
    chart: JsonObject?,
    varga: String,
    transitBySign: Map<Int, List<ChartPlanetEntry>> = emptyMap(),
    overrideVargaObj: JsonObject? = null
): List<ChartHouseData> {
    if (chart == null) return emptyList()

    val planetMeta = mutableMapOf<String, Pair<Double?, Boolean>>()
    val table = chart.arr("planetary_table")
    if (table != null) {
        for (i in 0 until table.size()) {
            val p = table[i].asJsonObject
            val pName = p.str("name", "")
            if (pName.isNotBlank()) {
                val deg = if (p.has("sign_degree")) p.num("sign_degree") else (p.num("full_degree") % 30.0)
                planetMeta[pName.lowercase()] = deg to p.bool("retrograde")
            }
        }
    }

    if (varga.equals("D1", ignoreCase = true)) {
        val housesArr = chart.arr("houses")
        if (housesArr != null && housesArr.size() > 0) {
            return (0 until housesArr.size()).map { idx ->
                val h = housesArr[idx].asJsonObject
                val hNum = h.intVal("number", idx + 1)
                val sign = h.str("sign", "")
                val lord = h.str("lord", "")
                val occ = h.arr("occupants") ?: h.arr("planets")
                val planets = buildList {
                    if (occ != null) {
                        for (j in 0 until occ.size()) {
                            val el = occ[j]
                            val pName = if (el.isJsonObject) el.asJsonObject.str("name", "") else el.asString
                            if (pName.isNotBlank()) {
                                val meta = planetMeta[pName.lowercase()]
                                add(
                                    ChartPlanetEntry(
                                        name = pName,
                                        shortName = shortPlanet(pName),
                                        signDegree = meta?.first,
                                        isRetrograde = meta?.second ?: false
                                    )
                                )
                            }
                        }
                    }
                }
                val sNum = signNumber(sign)
                ChartHouseData(
                    houseNumber = hNum,
                    sign = fullSignName(sign),
                    signNumber = sNum,
                    lord = lord,
                    planets = planets,
                    transitPlanets = transitBySign[sNum - 1].orEmpty()
                )
            }
        }
    }

    val vargaObj = overrideVargaObj
        ?: chart.obj("divisional_charts").obj(varga)
        ?: if (varga.equals("D9", ignoreCase = true)) chart.obj("navamsa_chart") else null
    if (vargaObj != null) {
        val lagnaObj = vargaObj.obj("lagna")
        val lagnaSign = lagnaObj.str("sign", "")
        if (lagnaSign.isNotBlank()) {
            val lagnaSignIdx = signNumber(lagnaSign) - 1
            val buckets = Array(12) { mutableListOf<ChartPlanetEntry>() }
            val pArr = vargaObj.arr("planets")
            if (pArr != null) {
                for (i in 0 until pArr.size()) {
                    val p = pArr[i].asJsonObject
                    val pName = p.str("name", "")
                    if (pName.isBlank()) continue
                    val houseIdx = p.intVal("house", 0).let { h ->
                        if (h in 1..12) h - 1
                        else {
                            val pSign = p.str("sign", "")
                            if (pSign.isNotBlank()) ((signNumber(pSign) - 1 - lagnaSignIdx + 12) % 12) else 0
                        }
                    }
                    val deg = if (p.has("sign_degree")) p.num("sign_degree") else p.num("deg_in_sign", 0.0)
                    val isRetro = planetMeta[pName.lowercase()]?.second ?: false
                    buckets[houseIdx].add(
                        ChartPlanetEntry(
                            name = pName,
                            shortName = shortPlanet(pName),
                            signDegree = deg,
                            isRetrograde = isRetro
                        )
                    )
                }
            }
            return (0 until 12).map { i ->
                val sIdx = (lagnaSignIdx + i) % 12
                ChartHouseData(
                    houseNumber = i + 1,
                    sign = SIGN_NAMES[sIdx],
                    signNumber = sIdx + 1,
                    planets = buckets[i],
                    transitPlanets = transitBySign[sIdx].orEmpty()
                )
            }
        }
    }

    return emptyList()
}

@Composable
fun AppleKundliChart(
    houses: List<ChartHouseData>,
    style: String, // "North" or "South"
    vargaLabel: String = "D1",
    onHouseClick: (ChartHouseData) -> Unit,
    modifier: Modifier = Modifier
) {
    when {
        style.equals("South", ignoreCase = true) -> SouthIndianGridChart(
            houses = houses,
            vargaLabel = vargaLabel,
            onHouseClick = onHouseClick,
            modifier = modifier
        )
        style.equals("East", ignoreCase = true) -> EastIndianBengaliChart(
            houses = houses,
            vargaLabel = vargaLabel,
            onHouseClick = onHouseClick,
            modifier = modifier
        )
        else -> NorthIndianDiamondChart(
            houses = houses,
            onHouseClick = onHouseClick,
            modifier = modifier
        )
    }
}

@Composable
private fun NorthIndianDiamondChart(
    houses: List<ChartHouseData>,
    onHouseClick: (ChartHouseData) -> Unit,
    modifier: Modifier = Modifier
) {
    val lineColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
    val surfaceColor = MaterialTheme.colorScheme.surface
    val houseByNum = houses.associateBy { it.houseNumber }

    // Normalized (x, y) centers in [0..1] for planet groups in Houses 1..12
    val centers = listOf(
        0.50f to 0.30f, // H1 (top center diamond)
        0.25f to 0.14f, // H2 (top left triangle)
        0.14f to 0.25f, // H3 (upper left triangle)
        0.30f to 0.50f, // H4 (mid left diamond)
        0.14f to 0.75f, // H5 (lower left triangle)
        0.25f to 0.86f, // H6 (bottom left triangle)
        0.50f to 0.70f, // H7 (bottom center diamond)
        0.75f to 0.86f, // H8 (bottom right triangle)
        0.86f to 0.75f, // H9 (lower right triangle)
        0.70f to 0.50f, // H10 (mid right diamond)
        0.86f to 0.25f, // H11 (upper right triangle)
        0.75f to 0.14f  // H12 (top right triangle)
    )

    // Sign number corner positions (matching NorthIndianChart.tsx)
    val signPositions = listOf(
        0.50f to 0.16f, // H1
        0.25f to 0.05f, // H2
        0.05f to 0.25f, // H3
        0.16f to 0.50f, // H4
        0.05f to 0.75f, // H5
        0.25f to 0.95f, // H6
        0.50f to 0.84f, // H7
        0.75f to 0.95f, // H8
        0.95f to 0.75f, // H9
        0.84f to 0.50f, // H10
        0.95f to 0.25f, // H11
        0.75f to 0.05f  // H12
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(RoundedCornerShape(18.dp))
            .background(surfaceColor)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
    ) {
        val w = maxWidth
        val h = maxHeight

        Canvas(modifier = Modifier.fillMaxSize()) {
            val sw = size.width
            val sh = size.height
            val stroke = 1.3.dp.toPx()

            // Outer diagonals
            drawLine(lineColor, Offset(0f, 0f), Offset(sw, sh), stroke)
            drawLine(lineColor, Offset(sw, 0f), Offset(0f, sh), stroke)
            // Inner diamond
            drawLine(lineColor, Offset(sw / 2f, 0f), Offset(sw, sh / 2f), stroke)
            drawLine(lineColor, Offset(sw, sh / 2f), Offset(sw / 2f, sh), stroke)
            drawLine(lineColor, Offset(sw / 2f, sh), Offset(0f, sh / 2f), stroke)
            drawLine(lineColor, Offset(0f, sh / 2f), Offset(sw / 2f, 0f), stroke)
        }

        for (houseNum in 1..12) {
            val hd = houseByNum[houseNum] ?: ChartHouseData(
                houseNumber = houseNum,
                sign = "",
                signNumber = houseNum
            )
            val signNo = hd.signNumber.toString()
            val planetLabels = hd.planets.map { p ->
                if (p.isRetrograde) "${p.shortName}*" else p.shortName
            }
            val (sx, sy) = signPositions[houseNum - 1]
            val (cx, cy) = centers[houseNum - 1]
            val isDiamond = houseNum in listOf(1, 4, 7, 10)
            val boxW = if (isDiamond) w * 0.28f else w * 0.21f
            val boxH = if (isDiamond) h * 0.20f else h * 0.16f

            // Sign number badge at corner
            Text(
                text = if (houseNum == 1) "$signNo Asc" else signNo,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (houseNum == 1) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .offset(x = (w * sx) - 14.dp, y = (h * sy) - 7.dp)
                    .width(28.dp),
                textAlign = TextAlign.Center,
                maxLines = 1
            )

            // Planets in house center
            Box(
                modifier = Modifier
                    .offset(x = (w * cx) - (boxW / 2), y = (h * cy) - (boxH / 2))
                    .size(boxW, boxH)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onHouseClick(hd) }
                    .padding(2.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (planetLabels.isNotEmpty()) {
                        Text(
                            text = planetLabels.joinToString(" "),
                            fontSize = 11.5.sp,
                            lineHeight = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (hd.transitPlanets.isNotEmpty()) {
                        val trLabels = hd.transitPlanets.joinToString(" ") { p ->
                            if (p.isRetrograde) "·${p.shortName}*" else "·${p.shortName}"
                        }
                        Text(
                            text = trLabels,
                            fontSize = 9.5.sp,
                            lineHeight = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF007AFF),
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SouthIndianGridChart(
    houses: List<ChartHouseData>,
    vargaLabel: String,
    onHouseClick: (ChartHouseData) -> Unit,
    modifier: Modifier = Modifier
) {
    // South Indian fixed sign grid: (row, col) -> signIndex 0..11
    val gridSigns = arrayOf(
        intArrayOf(11, 0, 1, 2),   // Pisces, Aries, Taurus, Gemini
        intArrayOf(10, -1, -1, 3), // Aquarius, ..., Cancer
        intArrayOf(9, -1, -1, 4),  // Capricorn, ..., Leo
        intArrayOf(8, 7, 6, 5)     // Sagittarius, Scorpio, Libra, Virgo
    )

    val signToHouse = houses.associateBy { it.signNumber - 1 }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(0.8.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
    ) {
        for (r in 0..3) {
            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                for (c in 0..3) {
                    val sIdx = gridSigns[r][c]
                    if (sIdx == -1) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (r == 1 && c == 1) {
                                Text(
                                    text = vargaLabel,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    } else {
                        val hd = signToHouse[sIdx]
                        val hNum = hd?.houseNumber ?: 0
                        val planetLabels = buildList {
                            if (hNum == 1) add("Asc")
                            hd?.planets?.forEach { p ->
                                add(if (p.isRetrograde) "${p.shortName}*" else p.shortName)
                            }
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .background(
                                    if (hNum == 1) MaterialTheme.colorScheme.primary.copy(alpha = 0.07f)
                                    else Color.Transparent
                                )
                                .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
                                .clickable { if (hd != null) onHouseClick(hd) }
                                .padding(5.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = SIGN_NAMES[sIdx].take(3) + if (hNum > 0) " · H$hNum" else "",
                                fontSize = 9.sp,
                                color = if (hNum == 1) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (hNum == 1) FontWeight.Bold else FontWeight.Normal,
                                maxLines = 1
                            )
                            Column {
                                Text(
                                    text = planetLabels.joinToString(" "),
                                    fontSize = 11.sp,
                                    lineHeight = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (hNum == 1) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (hd != null && hd.transitPlanets.isNotEmpty()) {
                                    val trLabels = hd.transitPlanets.joinToString(" ") { p ->
                                        if (p.isRetrograde) "·${p.shortName}*" else "·${p.shortName}"
                                    }
                                    Text(
                                        text = trLabels,
                                        fontSize = 9.5.sp,
                                        lineHeight = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Color(0xFF007AFF),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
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

/**
 * Traditional East Indian (Bengali) 3×3 Kundli chart with fixed signs
 * (Aries at top-center, moving counter-clockwise around the outer 8 cells).
 */
@Composable
private fun EastIndianBengaliChart(
    houses: List<ChartHouseData>,
    vargaLabel: String,
    onHouseClick: (ChartHouseData) -> Unit,
    modifier: Modifier = Modifier
) {
    val lineColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
    val surfaceColor = MaterialTheme.colorScheme.surface
    val bySign = houses.associateBy { it.signNumber }

    // 3x3 cells: (row, col) -> sign numbers (corners hold two triangular signs)
    val grid: List<List<List<Int>>> = listOf(
        listOf(listOf(2, 3), listOf(1), listOf(12, 11)),
        listOf(listOf(4), emptyList(), listOf(10)),
        listOf(listOf(5, 6), listOf(7), listOf(8, 9))
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(RoundedCornerShape(18.dp))
            .background(surfaceColor)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
    ) {
        for (r in 0..2) {
            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                for (c in 0..2) {
                    val signs = grid[r][c]
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .border(0.5.dp, lineColor)
                            .padding(4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (signs.isEmpty()) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = vargaLabel,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "East",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else if (signs.size == 1) {
                            val hd = bySign[signs[0]] ?: ChartHouseData(signs[0], SIGN_NAMES[signs[0] - 1], signs[0])
                            EastSignCell(hd = hd, onClick = { onHouseClick(hd) }, modifier = Modifier.fillMaxSize())
                        } else {
                            Column(modifier = Modifier.fillMaxSize()) {
                                signs.forEachIndexed { idx, sNo ->
                                    val hd = bySign[sNo] ?: ChartHouseData(sNo, SIGN_NAMES[sNo - 1], sNo)
                                    EastSignCell(
                                        hd = hd,
                                        onClick = { onHouseClick(hd) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth()
                                            .then(
                                                if (idx == 0) Modifier.border(0.4.dp, lineColor.copy(alpha = 0.5f)) else Modifier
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

@Composable
private fun EastSignCell(
    hd: ChartHouseData,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clickable(onClick = onClick)
            .padding(horizontal = 3.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "${SIGN_ABBR.getOrElse(hd.signNumber - 1) { "" }.uppercase()}${if (hd.houseNumber == 1) " • Asc" else ""}",
            fontSize = 8.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (hd.houseNumber == 1) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
        if (hd.planets.isNotEmpty()) {
            Text(
                text = hd.planets.joinToString(" ") { if (it.isRetrograde) "${it.shortName}*" else it.shortName },
                fontSize = 10.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (hd.transitPlanets.isNotEmpty()) {
            Text(
                text = hd.transitPlanets.joinToString(" ") { if (it.isRetrograde) "·${it.shortName}*" else "·${it.shortName}" },
                fontSize = 8.5.sp,
                lineHeight = 10.sp,
                color = Color(0xFF007AFF),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
