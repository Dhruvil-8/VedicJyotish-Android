package com.example.vedicjyotish.ui.apple

import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppleKundliCanvasTest {

    @Test
    fun buildChartHouses_d1_extractsSignsAndOccupants() {
        val json = """
            {
              "planetary_table": [
                {"name": "Sun", "sign": "Ar", "sign_degree": 12.34, "retrograde": false},
                {"name": "Saturn", "sign": "Ta", "sign_degree": 22.10, "retrograde": true}
              ],
              "houses": [
                {"number": 1, "sign": "Ar", "lord": "Mars", "occupants": ["Sun"]},
                {"number": 2, "sign": "Ta", "lord": "Venus", "occupants": ["Saturn"]},
                {"number": 3, "sign": "Ge", "lord": "Mercury", "occupants": []},
                {"number": 4, "sign": "Cn", "lord": "Moon", "occupants": []},
                {"number": 5, "sign": "Le", "lord": "Sun", "occupants": []},
                {"number": 6, "sign": "Vi", "lord": "Mercury", "occupants": []},
                {"number": 7, "sign": "Li", "lord": "Venus", "occupants": []},
                {"number": 8, "sign": "Sc", "lord": "Mars", "occupants": []},
                {"number": 9, "sign": "Sg", "lord": "Jupiter", "occupants": []},
                {"number": 10, "sign": "Cp", "lord": "Saturn", "occupants": []},
                {"number": 11, "sign": "Aq", "lord": "Saturn", "occupants": []},
                {"number": 12, "sign": "Pi", "lord": "Jupiter", "occupants": []}
              ]
            }
        """.trimIndent()

        val chart = JsonParser.parseString(json).asJsonObject
        val houses = buildChartHouses(chart, "D1")

        assertEquals(12, houses.size)
        assertEquals("Aries", houses[0].sign)
        assertEquals(1, houses[0].signNumber)
        assertEquals(listOf("Su"), houses[0].planets.map { it.shortName })
        assertEquals(12.34, houses[0].planets[0].signDegree ?: 0.0, 0.001)

        assertEquals("Taurus", houses[1].sign)
        assertEquals(2, houses[1].signNumber)
        assertEquals(listOf("Sa"), houses[1].planets.map { it.shortName })
        assertTrue(houses[1].planets[0].isRetrograde)
    }

    @Test
    fun buildChartHouses_d9_groupsPlanetsByHouseFromLagna() {
        val json = """
            {
              "divisional_charts": {
                "D9": {
                  "lagna": {"sign": "Le", "sign_degree": 5.0},
                  "planets": [
                    {"name": "Moon", "sign": "Le", "sign_degree": 14.5, "house": 1},
                    {"name": "Jupiter", "sign": "Sg", "sign_degree": 9.2, "house": 5}
                  ]
                }
              }
            }
        """.trimIndent()

        val chart = JsonParser.parseString(json).asJsonObject
        val houses = buildChartHouses(chart, "D9")

        assertEquals(12, houses.size)
        assertEquals("Leo", houses[0].sign)
        assertEquals(5, houses[0].signNumber)
        assertEquals(listOf("Mo"), houses[0].planets.map { it.shortName })

        assertEquals("Sagittarius", houses[4].sign)
        assertEquals(9, houses[4].signNumber)
        assertEquals(listOf("Ju"), houses[4].planets.map { it.shortName })
    }
}
