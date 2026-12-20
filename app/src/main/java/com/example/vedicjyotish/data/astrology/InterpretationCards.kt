package com.example.vedicjyotish.data.astrology

import com.google.gson.JsonArray
import com.google.gson.JsonObject

/**
 * Card-ready yoga entry derived from the shared Rust `jyotish-interpret`
 * payload (`chart/complete` -> `interpretations.yogas`). The Android UI shows
 * only key classical combinations (Raja / Mahapurusha / notable), with a
 * top-detected fallback when a chart has no key-tier match.
 */
data class YogaCardItem(
    val rawKey: String,
    val title: String,
    val category: String,
    val tier: String,
    val summary: String,
    val rule: String,
    val result: String,
    val strengthNote: String,
    val cancellationNote: String,
    val classicalReference: String,
    val planets: List<String>,
    val isVariant: Boolean,
    val groupKey: String,
    val matchedClassicalReference: Boolean
)

data class ResolvedYogaCards(
    val usingFallback: Boolean,
    val totalDetected: Int,
    val items: List<YogaCardItem>
)

private val YOGA_TIER_ORDER = mapOf(
    "raja" to 0,
    "major" to 1,
    "notable" to 2,
    "pattern" to 3,
    "minor" to 4,
    "affliction" to 5,
    "variant" to 6
)

private val REQUIRED_YOGA_TIERS = setOf("raja", "major", "notable")

private fun yogaBaseGroupKey(key: String): String =
    key.replace(Regex("_\\d+$"), "").replace(Regex("_variation$"), "")

fun prettifyYogaKey(key: String): String =
    key.replace("_", " ")
        .split(" ")
        .filter { it.isNotBlank() }
        .joinToString(" ") { word -> word.replaceFirstChar { it.uppercase() } }
        .ifBlank { "Yoga" }

private fun jsonStringList(array: JsonArray?): List<String> {
    if (array == null) return emptyList()
    val out = ArrayList<String>(array.size())
    for (el in array) {
        if (el != null && el.isJsonPrimitive) out.add(el.asString)
    }
    return out
}

fun resolveKeyYogas(chart: JsonObject): ResolvedYogaCards {
    val wrapper = chart.obj("yogas")
    val raw = wrapper?.obj("yogas_engine_raw")
    val rawItems = ArrayList<JsonObject>()

    fun addArray(array: JsonArray?) {
        if (array == null) return
        for (el in array) {
            if (el != null && el.isJsonObject) rawItems.add(el.asJsonObject)
        }
    }

    val classical = raw?.arr("classical_yogas")
    val raja = raw?.arr("raja_yogas")
    if (classical != null || raja != null) {
        addArray(classical)
        addArray(raja)
    } else {
        val direct = chart.arr("yogas") ?: wrapper?.arr("classical") ?: wrapper?.arr("yogas")
        if (direct != null) {
            addArray(direct)
        } else {
            addArray(wrapper?.arr("classical_yogas"))
            addArray(wrapper?.arr("raja_yogas"))
        }
    }

    val interpMap = chart.obj("interpretations")?.obj("yogas")
    val seen = HashSet<String>()
    val all = ArrayList<YogaCardItem>(rawItems.size)
    for (y in rawItems) {
        val rawKey = y.str("name", y.str("yoga", "")).trim()
        if (rawKey.isEmpty() || !seen.add(rawKey)) continue
        val interp = interpMap?.obj(rawKey)
        val card = interp?.obj("card")
        val baseKey = yogaBaseGroupKey(rawKey)
        val fallbackVariant = baseKey != rawKey
        val planets = y.arr("planets")?.let { jsonStringList(it) }
            ?: interp?.arr("planets")?.let { jsonStringList(it) }
            ?: emptyList()
        val summary = card?.str("summary_short", "").orEmpty()
            .ifBlank { interp?.str("result", "").orEmpty() }
            .ifBlank { y.str("description", "") }
        val result = interp?.str("result", "").orEmpty()
        val rule = interp?.str("rule", "").orEmpty()
        val category = interp?.str("category", "").orEmpty().ifBlank { "Classical Yoga" }
        val tier = interp?.str("tier", "").orEmpty()
            .ifBlank { if (fallbackVariant) "variant" else "minor" }
        val isVariant = interp?.bool("is_variant", fallbackVariant) ?: fallbackVariant
        val groupKey = interp?.str("group_key", "").orEmpty().ifBlank { baseKey }
        val strengthNote = interp?.str("strength_note", "").orEmpty()
        val cancellationNote = interp?.str("cancellation_note", "").orEmpty()
        val reference = card?.str("classical_reference", "").orEmpty()
        val matched = interp?.bool("matched_classical_reference", false) ?: false
        all.add(
            YogaCardItem(
                rawKey = rawKey,
                title = prettifyYogaKey(rawKey),
                category = category,
                tier = tier,
                summary = summary,
                rule = rule,
                result = result,
                strengthNote = strengthNote,
                cancellationNote = cancellationNote,
                classicalReference = reference,
                planets = planets,
                isVariant = isVariant,
                groupKey = groupKey,
                matchedClassicalReference = matched
            )
        )
    }

    fun sortByTier(items: List<YogaCardItem>): List<YogaCardItem> =
        items.sortedBy { YOGA_TIER_ORDER[it.tier] ?: 99 }

    val required = sortByTier(
        all.filter { it.tier in REQUIRED_YOGA_TIERS && !it.isVariant }
    )
    val nonAfflictionFallback = sortByTier(
        all.filter { !it.isVariant && it.tier != "affliction" }
    )
    val nonVariantFallback = sortByTier(all.filter { !it.isVariant })
    val fallbackPool = when {
        nonAfflictionFallback.isNotEmpty() -> nonAfflictionFallback
        nonVariantFallback.isNotEmpty() -> nonVariantFallback
        else -> sortByTier(all)
    }
    val usingFallback = required.isEmpty()
    val items = if (usingFallback) fallbackPool.take(4) else required
    return ResolvedYogaCards(
        usingFallback = usingFallback,
        totalDetected = all.size,
        items = items
    )
}
