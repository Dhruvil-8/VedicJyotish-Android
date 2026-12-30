package com.example.vedicjyotish.ui.apple

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Nightlight
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.vedicjyotish.data.astrology.SavedBirthProfile
import com.example.vedicjyotish.data.astrology.resolveKeyYogas
import com.example.vedicjyotish.data.astrology.arr
import com.example.vedicjyotish.data.astrology.bool
import com.example.vedicjyotish.data.astrology.intVal
import com.example.vedicjyotish.data.astrology.num
import com.example.vedicjyotish.data.astrology.obj
import com.example.vedicjyotish.data.astrology.str
import com.google.gson.JsonObject
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun planetSimpleText(name: String): String = when (name.trim()) {
    "Sun" -> "your core confidence, willpower, leadership, and vitality."
    "Moon" -> "your emotions, mind, daily mood, intuition, and inner comfort."
    "Mars" -> "your energy, courage, drive, ambition, and how you face challenges."
    "Mercury" -> "your thinking style, communication, learning, and analytical skills."
    "Jupiter" -> "your wisdom, luck, growth, beliefs, teachers, and expansion."
    "Venus" -> "your love, relationships, comfort, beauty, and creative joy."
    "Saturn" -> "your discipline, patience, hard work, responsibility, and lasting results."
    "Rahu" -> "strong desires, ambition, unconventional paths, and bold new experiences."
    "Ketu" -> "detachment, intuition, spiritual insight, and natural past-life strengths."
    else -> "an important thread in your chart."
}

fun houseSimpleText(house: Int): String = when (house) {
    1 -> "how you naturally come across, your energy, health, and overall life direction."
    2 -> "your savings, family environment, values, and how you speak."
    3 -> "your everyday effort, courage, siblings, writing, and short trips."
    4 -> "your home, emotional comfort, property, vehicles, and mother."
    5 -> "your creativity, education, romance, children, and joy."
    6 -> "your daily routine, work habits, health care, debts, and overcoming obstacles."
    7 -> "your marriage, close partnerships, business partners, and one-on-one bonds."
    8 -> "deep personal change, shared finances, resilience, and hidden strengths."
    9 -> "higher learning, beliefs, luck, long journeys, mentors, and father."
    10 -> "your career, reputation, achievements, and role in the outside world."
    11 -> "your income, friendships, community, and big goals coming true."
    12 -> "rest, solitude, expenses, foreign connections, imagination, and inner peace."
    else -> "a key area of your life."
}

private fun signSimpleFlavor(sign: String): String = when (fullSignName(sign)) {
    "Aries" -> "bold, fast-moving, and naturally pioneering"
    "Taurus" -> "steady, patient, and grounded in lasting comfort"
    "Gemini" -> "curious, expressive, and quick to connect ideas"
    "Cancer" -> "caring, intuitive, and deeply protective of loved ones"
    "Leo" -> "warm, confident, and drawn to creative self-expression"
    "Virgo" -> "thoughtful, observant, and focused on practical improvement"
    "Libra" -> "balanced, diplomatic, and appreciative of harmony and beauty"
    "Scorpio" -> "intense, perceptive, and resilient through deep change"
    "Sagittarius" -> "optimistic, truth-seeking, and inspired by big horizons"
    "Capricorn" -> "disciplined, ambitious, and built for long-term mastery"
    "Aquarius" -> "independent, inventive, and focused on future ideas"
    "Pisces" -> "imaginative, empathetic, and guided by deep intuition"
    else -> "unique and multifaceted"
}

private data class StorySlide(
    val eyebrow: String,
    val title: String,
    val highlight: String,
    val body: String,
    val tip: String,
    val icon: ImageVector,
    val colors: List<Color>
)

@Composable
fun ChartStoryWalkthrough(
    chart: JsonObject,
    profile: SavedBirthProfile,
    onDismiss: () -> Unit
) {
    val ascSign = fullSignName(chart.obj("ascendant").str("sign", ""))
    val moonObj = chart.obj("moon_intelligence")
    val moonSign = fullSignName(moonObj.str("sign", moonObj.str("rashi", "")))
    val moonNak = moonObj.str("nakshatra", "")
    val moonPada = moonObj.intVal("pada", 1)

    // Find strongest planet from Shadbala (or fallback to Sun)
    val shadbala = chart.obj("strength")?.obj("shadbala")?.takeIf { it.keySet().isNotEmpty() } ?: chart.obj("shadbala")
    var strongestPlanet = "Sun"
    var strongestRatio = -1.0
    if (shadbala != null) {
        for (pl in shadbala.keySet()) {
            val r = shadbala.obj(pl)?.num("strength_ratio_raw", 0.0) ?: 0.0
            if (r > strongestRatio) {
                strongestRatio = r
                strongestPlanet = pl
            }
        }
    }

    // Current Mahadasha & Antardasha matched against TODAY's real date
    val todayIso = remember {
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }
    val vim = chart.arr("vimshottari_timeline")
    var curMd = ""
    var curAd = ""
    var curMdRange = ""
    if (vim != null) {
        fun matchesToday(obj: JsonObject): Boolean {
            if (obj.bool("is_current")) return true
            val st = obj.str("start", obj.str("start_date")).take(10)
            val en = obj.str("end", obj.str("end_date")).take(10)
            return st.length == 10 && en.length == 10 && todayIso >= st && todayIso <= en
        }
        var activeMd: JsonObject? = null
        for (i in 0 until vim.size()) {
            val md = vim[i].asJsonObject
            if (matchesToday(md)) {
                activeMd = md
                break
            }
        }
        if (activeMd != null) {
            curMd = activeMd.str("lord")
            val st = activeMd.str("start", activeMd.str("start_date")).take(10)
            val en = activeMd.str("end", activeMd.str("end_date")).take(10)
            curMdRange = "${st.take(4)} – ${en.take(4)}"
            val ads = activeMd.arr("antardashas")
            if (ads != null) {
                for (j in 0 until ads.size()) {
                    val ad = ads[j].asJsonObject
                    if (matchesToday(ad)) {
                        curAd = ad.str("lord")
                        break
                    }
                }
            }
        }
    }

    val houses = remember(chart) { buildChartHouses(chart, varga = "D1") }
    val h10 = houses.find { it.houseNumber == 10 }
    val h7 = houses.find { it.houseNumber == 7 }
    val h2 = houses.find { it.houseNumber == 2 }
    val h11 = houses.find { it.houseNumber == 11 }
    val h6 = houses.find { it.houseNumber == 6 }
    val h8 = houses.find { it.houseNumber == 8 }
    val d9Lagna = remember(chart) {
        fullSignName(chart.obj("divisional_charts")?.obj("D9")?.obj("lagna").str("sign", ""))
    }

    // Key yogas from shared Rust interpretation cards (Raja/Mahapurusha/notable, with fallback)
    val resolvedYogas = remember(chart) { resolveKeyYogas(chart) }
    val topYogas = remember(resolvedYogas) { resolvedYogas.items.take(3).map { it.title } }

    // Index D1 planetary_table rows by planet name
    val planetByName = remember(chart) {
        val map = mutableMapOf<String, JsonObject>()
        val pRows = chart.arr("planetary_table")
        if (pRows != null) {
            for (i in 0 until pRows.size()) {
                val po = pRows[i].asJsonObject
                map[po.str("name").trim()] = po
            }
        }
        map
    }

    fun planetCard(
        step: Int,
        planetName: String,
        eyebrowLabel: String,
        fallbackTitle: String,
        bodyPrefix: String,
        tip: String,
        icon: ImageVector,
        colors: List<Color>
    ): StorySlide {
        val po = planetByName[planetName]
        val sign = po?.let { fullSignName(it.str("sign")) }.orEmpty()
        val house = po?.intVal("house", 0) ?: 0
        val dignity = po?.str("dignity", "").orEmpty()
        return StorySlide(
            eyebrow = "$step / 15 • $eyebrowLabel",
            title = if (sign.isNotBlank()) "$planetName in $sign" else fallbackTitle,
            highlight = buildString {
                if (house > 0) append("House $house")
                if (dignity.isNotBlank()) {
                    if (isNotEmpty()) append(" • ")
                    append(dignity)
                }
            }.ifBlank { "Key planet in your chart" },
            body = if (sign.isNotBlank() && house > 0) {
                "$bodyPrefix carries ${signSimpleFlavor(sign)} energy, focusing on ${houseSimpleText(house)}"
            } else {
                "$bodyPrefix shapes ${planetSimpleText(planetName)}"
            },
            tip = tip,
            icon = icon,
            colors = colors
        )
    }

    val sadeSatiActive = chart.obj("sade_sati")?.bool("active") == true
    val sadePhase = chart.obj("sade_sati")?.str("phase", "").orEmpty()

    val slides = listOf(
        StorySlide(
            eyebrow = "1 / 15 • YOUR RISING SIGN",
            title = if (ascSign.isNotBlank()) "$ascSign Rising" else "Welcome, ${profile.name}",
            highlight = if (ascSign.isNotBlank()) "Your outer vibe & path" else "Your 80/20 Chart Guide",
            body = if (ascSign.isNotBlank()) {
                "You naturally come across as ${signSimpleFlavor(ascSign)}. Your Rising Sign sets the rhythm for how you start new chapters and approach life."
            } else {
                "Let's walk through the 12 biggest pieces of your chart in plain English — no astrology jargon needed."
            },
            tip = "Swipe through all 15 cards for a complete beginner-friendly tour of your chart.",
            icon = Icons.Rounded.SelfImprovement,
            colors = listOf(Color(0xFF4A2511), Color(0xFF8C4A1C))
        ),
        StorySlide(
            eyebrow = "2 / 15 • YOUR INNER MIND",
            title = if (moonSign.isNotBlank()) "$moonSign Moon" else "Your Emotional Core",
            highlight = if (moonNak.isNotBlank()) "$moonNak Nakshatra (Pada $moonPada)" else "How you feel & recharge",
            body = if (moonSign.isNotBlank()) {
                "Deep down, your mind is ${signSimpleFlavor(moonSign)}. In Vedic astrology, the Moon is often the most relatable part of your everyday life."
            } else {
                "Your Moon shows what gives you peace of mind, emotional comfort, and instinctual reactions."
            },
            tip = "Tap the Moon in your chart anytime for its house, dignity, and nakshatra.",
            icon = Icons.Rounded.Nightlight,
            colors = listOf(Color(0xFF1F2D4A), Color(0xFF3E5680))
        ),
        planetCard(
            step = 3,
            planetName = "Sun",
            eyebrowLabel = "CORE IDENTITY",
            fallbackTitle = "Your Sun & Vitality",
            bodyPrefix = "Your confidence and leadership style",
            tip = "Your Sun highlights where you naturally want to shine and take initiative.",
            icon = Icons.Rounded.AutoAwesome,
            colors = listOf(Color(0xFF5C3308), Color(0xFFAD6112))
        ),
        planetCard(
            step = 4,
            planetName = "Mercury",
            eyebrowLabel = "MIND & VOICE",
            fallbackTitle = "How You Think & Speak",
            bodyPrefix = "Your thinking, learning, and communication",
            tip = "Mercury governs studies, writing, humor, and everyday decision-making.",
            icon = Icons.Rounded.AutoAwesome,
            colors = listOf(Color(0xFF174540), Color(0xFF2B7A72))
        ),
        planetCard(
            step = 5,
            planetName = "Mars",
            eyebrowLabel = "ENERGY & COURAGE",
            fallbackTitle = "Your Drive & Action",
            bodyPrefix = "Your drive, courage, and how you handle pressure",
            tip = "Channel Mars energy into goals, fitness, and decisive action.",
            icon = Icons.Rounded.AutoAwesome,
            colors = listOf(Color(0xFF5A1E1E), Color(0xFF9E3434))
        ),
        planetCard(
            step = 6,
            planetName = "Jupiter",
            eyebrowLabel = "WISDOM & LUCK",
            fallbackTitle = "Where You Grow",
            bodyPrefix = "Your natural optimism, mentors, and growth",
            tip = "Jupiter shows where patience and generosity bring long-term expansion.",
            icon = Icons.Rounded.AutoAwesome,
            colors = listOf(Color(0xFF4B3D11), Color(0xFF8F7624))
        ),
        planetCard(
            step = 7,
            planetName = "Venus",
            eyebrowLabel = "LOVE & COMFORT",
            fallbackTitle = "What Brings You Joy",
            bodyPrefix = "Your sense of harmony, love, and comfort",
            tip = "Venus reflects creativity, appreciation for beauty, and relationship warmth.",
            icon = Icons.Rounded.Favorite,
            colors = listOf(Color(0xFF5A2237), Color(0xFF9E3C60))
        ),
        planetCard(
            step = 8,
            planetName = "Saturn",
            eyebrowLabel = "DISCIPLINE & MASTERY",
            fallbackTitle = "Your Life Lessons",
            bodyPrefix = "Your patience, responsibility, and steady mastery",
            tip = "Saturn rewards consistency — slow progress here builds things that last.",
            icon = Icons.Rounded.Schedule,
            colors = listOf(Color(0xFF23283B), Color(0xFF455075))
        ),
        run {
            val rahu = planetByName["Rahu"]
            val ketu = planetByName["Ketu"]
            val rH = rahu?.intVal("house", 0) ?: 0
            val kH = ketu?.intVal("house", 0) ?: 0
            StorySlide(
                eyebrow = "9 / 15 • GROWTH & GIFTS",
                title = "Rahu & Ketu Axis",
                highlight = if (rH > 0 && kH > 0) "Rahu H$rH  ↔  Ketu H$kH" else "Ambition vs Intuition",
                body = if (rH > 0 && kH > 0) {
                    "Rahu pushes you to explore bold new ground in House $rH (${houseSimpleText(rH)}). Ketu brings natural intuition and detachment to House $kH (${houseSimpleText(kH)})."
                } else {
                    "Rahu highlights where you feel drawn to grow, while Ketu shows natural instincts you already carry."
                },
                tip = "Balance Rahu's hunger for new experiences with Ketu's quiet inner clarity.",
                icon = Icons.Rounded.AutoAwesome,
                colors = listOf(Color(0xFF2B204A), Color(0xFF553F8F))
            )
        },
        StorySlide(
            eyebrow = "10 / 15 • STANDOUT STRENGTH",
            title = "$strongestPlanet Leads",
            highlight = if (strongestRatio > 0) "Shadbala ratio ${String.format("%.2f", strongestRatio)}×" else "Natural superpower",
            body = "$strongestPlanet is currently your strongest planet by Shadbala — giving extra support to ${planetSimpleText(strongestPlanet)}",
            tip = "Stronger planets act like reliable allies throughout life.",
            icon = Icons.Rounded.AutoAwesome,
            colors = listOf(Color(0xFF1D4432), Color(0xFF357555))
        ),
        StorySlide(
            eyebrow = "11 / 15 • WORK & BONDS",
            title = if (h10?.sign?.isNotBlank() == true) "${h10.sign} Career • ${h7?.sign ?: ""} Bonds" else "Career & Relationships",
            highlight = if (d9Lagna.isNotBlank()) "Navamsa (D9) Lagna: $d9Lagna" else "10th & 7th House themes",
            body = buildString {
                if (h10?.sign?.isNotBlank() == true) {
                    append("Your career (10th) has ${signSimpleFlavor(h10.sign)} energy. ")
                }
                if (h7?.sign?.isNotBlank() == true) {
                    append("In close partnerships (7th), you lean toward ${signSimpleFlavor(h7.sign)} qualities.")
                }
                if (isEmpty()) append("Your 10th house guides career while your 7th house and D9 chart guide partnerships.")
            },
            tip = "Explore D10 for career details and the Match tab for compatibility.",
            icon = Icons.Rounded.Work,
            colors = listOf(Color(0xFF3B2C5A), Color(0xFF6B5299))
        ),
        StorySlide(
            eyebrow = "12 / 15 • WEALTH & INCOME",
            title = if (h2?.sign?.isNotBlank() == true) "${h2.sign} Savings • ${h11?.sign ?: ""} Gains" else "Wealth & Resources",
            highlight = buildString {
                if (h2?.planets?.isNotEmpty() == true) append("H2: ${h2.planets.joinToString(", ") { it.name }}")
                if (h11?.planets?.isNotEmpty() == true) {
                    if (isNotEmpty()) append(" • ")
                    append("H11: ${h11.planets.joinToString(", ") { it.name }}")
                }
            }.ifBlank { "2nd & 11th House patterns" },
            body = buildString {
                if (h2?.sign?.isNotBlank() == true) {
                    append("Your savings & values (2nd) carry ${signSimpleFlavor(h2.sign)} energy. ")
                }
                if (h11?.sign?.isNotBlank() == true) {
                    append("Your income & network (11th) thrive through ${signSimpleFlavor(h11.sign)} qualities.")
                }
                if (isEmpty()) append("Houses 2 and 11 describe how you save, earn, and grow resources over time.")
            },
            tip = "Check your D2 (Hora) divisional chart for deeper wealth patterns.",
            icon = Icons.Rounded.AutoAwesome,
            colors = listOf(Color(0xFF1F4229), Color(0xFF3A7A4C))
        ),
        StorySlide(
            eyebrow = "13 / 15 • HEALTH & HABITS",
            title = if (h6?.sign?.isNotBlank() == true) "${h6.sign} Daily Rhythm" else "Routine & Resilience",
            highlight = if (h8?.sign?.isNotBlank() == true) "6th House ${h6?.sign ?: ""} • 8th House ${h8.sign}" else "Daily balance & recovery",
            body = buildString {
                if (h6?.sign?.isNotBlank() == true) {
                    append("Your day-to-day habits and problem-solving (6th) reflect ${signSimpleFlavor(h6.sign)} traits. ")
                }
                if (h8?.sign?.isNotBlank() == true) {
                    append("Through big changes (8th), ${h8.sign} gives you quiet resilience.")
                }
                if (isEmpty()) append("Houses 6 and 8 highlight daily habits, energy balance, and resilience.")
            },
            tip = "Check the Ayurveda tab for lifestyle habits tuned to your chart.",
            icon = Icons.Rounded.SelfImprovement,
            colors = listOf(Color(0xFF1E3E4A), Color(0xFF376E82))
        ),
        StorySlide(
            eyebrow = "14 / 15 • SPECIAL YOGAS",
            title = if (resolvedYogas.items.isNotEmpty()) {
                if (resolvedYogas.usingFallback) "${resolvedYogas.items.size} Top Detected Yogas" else "${resolvedYogas.items.size} Key Yogas"
            } else "Your Chart Patterns",
            highlight = if (topYogas.isNotEmpty()) topYogas.first() else "Planetary combinations",
            body = if (topYogas.isNotEmpty()) {
                "Key combinations detected in your chart include: ${topYogas.joinToString(", ")}. Yogas show where planets team up to amplify specific talents or themes."
            } else {
                "Open the Yogas tab to see how planets connect and support each other in your chart."
            },
            tip = "Even a single well-placed Yoga becomes most noticeable during its planet's Dasha.",
            icon = Icons.Rounded.AutoAwesome,
            colors = listOf(Color(0xFF42214A), Color(0xFF7B418A))
        ),
        StorySlide(
            eyebrow = "15 / 15 • RIGHT NOW",
            title = if (curMd.isNotBlank()) "$curMd Chapter" else "Timing & Dashas",
            highlight = buildString {
                if (curAd.isNotBlank()) append("Sub-period: $curAd")
                if (curMdRange.isNotBlank()) {
                    if (isNotEmpty()) append(" • ")
                    append(curMdRange)
                }
                if (sadeSatiActive) {
                    if (isNotEmpty()) append(" • ")
                    append("Sade Sati${if (sadePhase.isNotBlank()) " ($sadePhase)" else ""}")
                }
            }.ifBlank { "Active life timeline" },
            body = if (curMd.isNotBlank()) {
                "Right now, life highlights ${planetSimpleText(curMd)}${if (curAd.isNotBlank()) " With $curAd adding focus on ${planetSimpleText(curAd)}" else ""}"
            } else {
                "Open the Dashas tab to see which planetary chapter is guiding your current year."
            },
            tip = "Replay this 15-card story anytime from the Story chip below your chart.",
            icon = Icons.Rounded.Schedule,
            colors = listOf(Color(0xFF4F3210), Color(0xFFA06B1F))
        )
    )

    val pagerState = rememberPagerState(pageCount = { slides.size })
    val scope = rememberCoroutineScope()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(slides[pagerState.currentPage].colors))
                .padding(horizontal = 20.dp, vertical = 28.dp)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Story progress bars
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    repeat(slides.size) { idx ->
                        val active = idx <= pagerState.currentPage
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(
                                    if (active) Color.White else Color.White.copy(alpha = 0.28f)
                                )
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = profile.name,
                        color = Color.White.copy(alpha = 0.85f),
                        style = MaterialTheme.typography.labelLarge
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Close story",
                            tint = Color.White
                        )
                    }
                }

                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .pointerInput(slides.size) {
                            detectTapGestures { offset ->
                                val isLeft = offset.x < size.width * 0.35f
                                scope.launch {
                                    if (isLeft) {
                                        if (pagerState.currentPage > 0) {
                                            pagerState.animateScrollToPage(pagerState.currentPage - 1)
                                        }
                                    } else {
                                        if (pagerState.currentPage < slides.lastIndex) {
                                            pagerState.animateScrollToPage(pagerState.currentPage + 1)
                                        } else {
                                            onDismiss()
                                        }
                                    }
                                }
                            }
                        }
                ) { page ->
                    val s = slides[page]
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 8.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                s.icon,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                        Spacer(Modifier.height(24.dp))
                        Text(
                            text = s.eyebrow,
                            color = Color.White.copy(alpha = 0.78f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.4.sp
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = s.title,
                            color = Color.White,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = s.highlight,
                            color = Color(0xFFFFE5B4),
                            style = MaterialTheme.typography.titleSmall,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(22.dp))
                        Text(
                            text = s.body,
                            color = Color.White.copy(alpha = 0.94f),
                            style = MaterialTheme.typography.bodyLarge,
                            lineHeight = 26.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(24.dp))
                        Surface(
                            color = Color.Black.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(
                                text = s.tip,
                                color = Color.White.copy(alpha = 0.85f),
                                style = MaterialTheme.typography.bodySmall,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                            )
                        }
                    }
                }

                // Bottom navigation buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (pagerState.currentPage > 0) {
                        OutlinedButton(
                            onClick = {
                                scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                        ) {
                            Text("Back")
                        }
                    }
                    Button(
                        onClick = {
                            if (pagerState.currentPage < slides.lastIndex) {
                                scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                            } else {
                                onDismiss()
                            }
                        },
                        modifier = Modifier.weight(1.4f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = Color(0xFF2B1B0F)
                        )
                    ) {
                        Text(
                            if (pagerState.currentPage < slides.lastIndex) "Next" else "Explore Full Chart",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
