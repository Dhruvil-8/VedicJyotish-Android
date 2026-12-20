package com.example.vedicjyotish.data.astrology

import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InterpretationCardsTest {

    @Test
    fun resolveKeyYogas_prefersRajaAndHidesMinor() {
        val json = """
            {
              "yogas": {
                "yogas_engine_raw": {
                  "classical_yogas": [
                    {"name": "vesi_yoga", "planets": ["Mercury"]},
                    {"name": "amala_yoga", "planets": ["Mercury"]}
                  ],
                  "raja_yogas": [
                    {"name": "vipareetha_raja_yoga", "planets": ["Mars", "Harsha Raja Yoga"]}
                  ]
                }
              },
              "interpretations": {
                "yogas": {
                  "vesi_yoga": {
                    "key": "vesi_yoga",
                    "category": "Chandra / Moon Yoga",
                    "tier": "minor",
                    "is_variant": false,
                    "group_key": "vesi_yoga",
                    "matched_classical_reference": true,
                    "result": "Balanced outlook",
                    "rule": "Planet other than Moon in 2nd from Sun",
                    "card": {"summary_short": "Balanced outlook summary"}
                  },
                  "amala_yoga": {
                    "key": "amala_yoga",
                    "category": "Notable Classical Yoga",
                    "tier": "major",
                    "is_variant": false,
                    "group_key": "amala_yoga",
                    "matched_classical_reference": true,
                    "result": "Ever-lasting fame",
                    "rule": "Only natural benefics in 10th",
                    "strength_note": "Chart strength check (our analysis): strong dignity/Shadbala: Mercury.",
                    "card": {"summary_short": "Ever-lasting fame summary"}
                  },
                  "vipareetha_raja_yoga": {
                    "key": "vipareetha_raja_yoga",
                    "category": "Raja Yoga",
                    "tier": "raja",
                    "is_variant": false,
                    "group_key": "vipareetha_raja_yoga",
                    "matched_classical_reference": true,
                    "result": "Success after initial struggle",
                    "rule": "Dusthana lords in dusthanas",
                    "card": {"summary_short": "Raja summary"}
                  }
                }
              }
            }
        """.trimIndent()
        val chart = JsonParser.parseString(json).asJsonObject
        val cards = resolveKeyYogas(chart)
        assertFalse(cards.usingFallback)
        assertEquals(3, cards.totalDetected)
        assertEquals(2, cards.items.size)
        assertEquals("vipareetha_raja_yoga", cards.items[0].rawKey)
        assertEquals("Raja Yoga", cards.items[0].category)
        assertEquals("amala_yoga", cards.items[1].rawKey)
        assertTrue(cards.items[1].strengthNote.contains("strong dignity/Shadbala"))
        assertTrue(cards.items.none { it.rawKey == "vesi_yoga" })
    }

    @Test
    fun resolveKeyYogas_fallsBackToTopDetectedInsteadOfZero() {
        val json = """
            {
              "yogas": {
                "yogas_engine_raw": {
                  "classical_yogas": [
                    {"name": "vesi_yoga", "planets": ["Mercury"]},
                    {"name": "anaphaa_yoga", "planets": ["Moon"]},
                    {"name": "paasa_yoga", "planets": ["Sun"]},
                    {"name": "dharidhra_yoga_144", "planets": ["Venus"]}
                  ],
                  "raja_yogas": []
                }
              },
              "interpretations": {
                "yogas": {
                  "vesi_yoga": {
                    "key": "vesi_yoga",
                    "category": "Chandra / Moon Yoga",
                    "tier": "minor",
                    "is_variant": false,
                    "card": {"summary_short": "Vesi summary"}
                  },
                  "anaphaa_yoga": {
                    "key": "anaphaa_yoga",
                    "category": "Chandra / Moon Yoga",
                    "tier": "minor",
                    "is_variant": false,
                    "card": {"summary_short": "Anaphaa summary"}
                  },
                  "paasa_yoga": {
                    "key": "paasa_yoga",
                    "category": "Nabhasa / Pattern",
                    "tier": "pattern",
                    "is_variant": false,
                    "card": {"summary_short": "Paasa summary"}
                  },
                  "dharidhra_yoga_144": {
                    "key": "dharidhra_yoga_144",
                    "category": "Arishta / Affliction",
                    "tier": "variant",
                    "is_variant": true,
                    "card": {"summary_short": "Variant summary"}
                  }
                }
              }
            }
        """.trimIndent()
        val chart = JsonParser.parseString(json).asJsonObject
        val cards = resolveKeyYogas(chart)
        assertTrue(cards.usingFallback)
        assertEquals(4, cards.totalDetected)
        assertEquals(3, cards.items.size)
        assertTrue(cards.items.none { it.isVariant })
        assertTrue(cards.items.any { it.rawKey == "vesi_yoga" })
    }
}
