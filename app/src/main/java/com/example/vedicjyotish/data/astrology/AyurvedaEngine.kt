package com.example.vedicjyotish.data.astrology

import kotlin.math.abs
import kotlin.math.roundToInt

data class DoshaDistribution(
    val vata: Int,
    val pitta: Int,
    val kapha: Int
)

data class AyurvedicPrakriti(
    val prakritiName: String,
    val subtitle: String,
    val distribution: DoshaDistribution,
    val primaryDosha: String,
    val agniTitle: String,
    val agniDescription: String,
    val summary: String,
    val favorDiet: List<String>,
    val dailyGuidance: String
)

/**
 * Classical Vedic Medical Astrology (BPHS Ch. 3 & Charaka Samhita):
 * derives Vata / Pitta / Kapha Prakriti from the natal chart's four pillars:
 * Lagna sign (35%), Lagna lord (25%), Moon sign (20%), and Sun sign (20%).
 */
object AyurvedaEngine {

    private data class Weights(val vata: Int, val pitta: Int, val kapha: Int)

    private val signWeights = mapOf(
        "Aries" to Weights(15, 75, 10),
        "Taurus" to Weights(15, 15, 70),
        "Gemini" to Weights(75, 15, 10),
        "Cancer" to Weights(10, 15, 75),
        "Leo" to Weights(10, 80, 10),
        "Virgo" to Weights(50, 35, 15),
        "Libra" to Weights(70, 20, 10),
        "Scorpio" to Weights(15, 65, 20),
        "Sagittarius" to Weights(20, 65, 15),
        "Capricorn" to Weights(65, 15, 20),
        "Aquarius" to Weights(75, 15, 10),
        "Pisces" to Weights(15, 15, 70)
    )

    private val planetWeights = mapOf(
        "Sun" to Weights(10, 85, 5),
        "Moon" to Weights(20, 10, 70),
        "Mars" to Weights(10, 85, 5),
        "Mercury" to Weights(60, 20, 20),
        "Jupiter" to Weights(15, 15, 70),
        "Venus" to Weights(25, 15, 60),
        "Saturn" to Weights(85, 5, 10)
    )

    private val signLords = mapOf(
        "Aries" to "Mars",
        "Taurus" to "Venus",
        "Gemini" to "Mercury",
        "Cancer" to "Moon",
        "Leo" to "Sun",
        "Virgo" to "Mercury",
        "Libra" to "Venus",
        "Scorpio" to "Mars",
        "Sagittarius" to "Jupiter",
        "Capricorn" to "Saturn",
        "Aquarius" to "Saturn",
        "Pisces" to "Jupiter"
    )

    fun calculate(ascSign: String, moonSign: String, sunSign: String): AyurvedicPrakriti {
        val lord = signLords[ascSign] ?: "Mars"
        val lw = signWeights[ascSign] ?: Weights(33, 33, 34)
        val pw = planetWeights[lord] ?: Weights(33, 33, 34)
        val mw = signWeights[moonSign] ?: Weights(33, 33, 34)
        val sw = signWeights[sunSign] ?: Weights(33, 33, 34)

        val rawV = lw.vata * 0.35 + pw.vata * 0.25 + mw.vata * 0.20 + sw.vata * 0.20
        val rawP = lw.pitta * 0.35 + pw.pitta * 0.25 + mw.pitta * 0.20 + sw.pitta * 0.20
        val rawK = lw.kapha * 0.35 + pw.kapha * 0.25 + mw.kapha * 0.20 + sw.kapha * 0.20
        val sum = (rawV + rawP + rawK).coerceAtLeast(1.0)

        val vata = ((rawV / sum) * 100.0).roundToInt()
        val pitta = ((rawP / sum) * 100.0).roundToInt()
        val kapha = (100 - (vata + pitta)).coerceAtLeast(0)

        val sorted = listOf("Vata" to vata, "Pitta" to pitta, "Kapha" to kapha)
            .sortedByDescending { it.second }

        val isTridoshic = abs(vata - pitta) <= 8 && abs(pitta - kapha) <= 8 && abs(vata - kapha) <= 8
        val primary = if (isTridoshic) "Tridoshic" else sorted[0].first
        val secondary = if (isTridoshic || (sorted[0].second >= 55 && sorted[0].second - sorted[1].second >= 25)) {
            null
        } else {
            sorted[1].first
        }

        val name = when {
            isTridoshic -> "Tridoshic (Sama Prakriti)"
            secondary == null -> "$primary Dominant"
            else -> "$primary-$secondary"
        }

        val subtitle = when (primary) {
            "Tridoshic" -> "Balanced Air, Fire & Earth-Water equilibrium"
            "Vata" -> "Creative, quick-minded, adaptable & intuitive"
            "Pitta" -> "Sharp intellect, decisive, energetic & goal-driven"
            else -> "Steady, grounded, enduring & compassionate"
        }

        val (agniTitle, agniDesc) = when (primary) {
            "Pitta" -> "Tikshnagni (Sharp Fire)" to "Strong, fast digestion; benefits from regular meal times and cooling foods."
            "Vata" -> "Vishamagni (Variable Fire)" to "Variable appetite; thrives on warm, cooked, grounding meals and steady routine."
            "Kapha" -> "Mandagni (Steady Slow Fire)" to "Slow, enduring digestion; benefits from light, warm, gently spiced foods."
            else -> "Samagni (Balanced Fire)" to "Even, adaptable digestion supported by seasonal moderation."
        }

        val summary = "Calculated from $ascSign Lagna (lord $lord), $moonSign Moon, and $sunSign Sun."

        val favor = when (primary) {
            "Vata" -> listOf("Warm soups", "Ghee & sesame", "Sweet & cooked grains", "Root vegetables")
            "Pitta" -> listOf("Cooling greens", "Sweet fruits", "Coconut & coriander", "Moderate grains")
            "Kapha" -> listOf("Light warm meals", "Ginger & turmeric", "Steamed greens", "Light legumes")
            else -> listOf("Fresh seasonal food", "Balanced spices", "Whole grains", "Warm water")
        }

        val daily = when (primary) {
            "Vata" -> "Keep consistent sleep/meal times; favor grounding walks and calming breathwork."
            "Pitta" -> "Avoid overheating or skipping meals; balance intense focus with cooling evening walks."
            "Kapha" -> "Wake early before sunrise; favor brisk movement and stimulating morning routines."
            else -> "Follow seasonal rhythms (Ritucharya) with moderate daily exercise and rest."
        }

        return AyurvedicPrakriti(
            prakritiName = name,
            subtitle = subtitle,
            distribution = DoshaDistribution(vata, pitta, kapha),
            primaryDosha = primary,
            agniTitle = agniTitle,
            agniDescription = agniDesc,
            summary = summary,
            favorDiet = favor,
            dailyGuidance = daily
        )
    }
}
