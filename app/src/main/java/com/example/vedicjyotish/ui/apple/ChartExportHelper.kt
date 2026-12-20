package com.example.vedicjyotish.ui.apple

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import com.example.vedicjyotish.data.astrology.SavedBirthProfile
import com.example.vedicjyotish.data.astrology.arr
import com.example.vedicjyotish.data.astrology.bool
import com.example.vedicjyotish.data.astrology.intVal
import com.example.vedicjyotish.data.astrology.num
import com.example.vedicjyotish.data.astrology.obj
import com.example.vedicjyotish.data.astrology.str
import com.google.gson.GsonBuilder
import com.google.gson.JsonObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ChartExportHelper {

    private val SIGNS_FULL = listOf(
        "Aries", "Taurus", "Gemini", "Cancer", "Leo", "Virgo",
        "Libra", "Scorpio", "Sagittarius", "Capricorn", "Aquarius", "Pisces"
    )
    private val SIGNS_SHORT = listOf("Ar", "Ta", "Ge", "Cn", "Le", "Vi", "Li", "Sc", "Sg", "Cp", "Aq", "Pi")

    fun buildTxtReport(chart: JsonObject, profile: SavedBirthProfile): String {
        val sb = StringBuilder()
        val now = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
        sb.appendLine("======================================================================")
        sb.appendLine("VEDIC JYOTISH — COMPLETE CALCULATION REPORT")
        sb.appendLine("Exported:     $now")
        sb.appendLine("======================================================================")
        sb.appendLine("Name:         ${profile.name}")
        sb.appendLine("Date:         ${profile.date}   Time: ${profile.time}")
        sb.appendLine("Place:        ${profile.city} (${String.format(Locale.US, "%.4f, %.4f", profile.lat, profile.lon)}, TZ ${profile.timezoneOffsetHours})")
        sb.appendLine()

        val asc = chart.obj("ascendant")
        if (asc.str("sign").isNotBlank()) {
            sb.appendLine("Lagna:        ${fullSignName(asc.str("sign"))} ${String.format(Locale.US, "%.2f°", asc.num("sign_degree", asc.num("degree") % 30.0))}")
        }
        val moon = chart.obj("moon_intelligence")
        if (moon.str("sign").isNotBlank() || moon.str("rashi").isNotBlank()) {
            sb.appendLine("Moon Sign:    ${fullSignName(moon.str("sign", moon.str("rashi")))} | ${moon.str("nakshatra")} Pada ${moon.intVal("pada", 1)}")
        }
        sb.appendLine()

        // Planetary Table (D1)
        val rows = chart.arr("planetary_table")
        if (rows != null && rows.size() > 0) {
            sb.appendLine("--- PLANETARY POSITIONS (D1 RASI) ---")
            sb.appendLine(String.format(Locale.US, "%-11s %-12s %7s %-16s %4s %5s %s", "Planet", "Sign", "Deg", "Nakshatra", "Pada", "House", "Flags"))
            for (i in 0 until rows.size()) {
                val p = rows[i].asJsonObject
                val flags = buildList {
                    if (p.bool("retrograde")) add("R")
                    if (p.bool("combust")) add("C")
                    val d = p.str("dignity")
                    if (d.isNotBlank()) add(d)
                }.joinToString(",")
                sb.appendLine(
                    String.format(
                        Locale.US,
                        "%-11s %-12s %6.2f° %-16s %4d %5d %s",
                        p.str("name"),
                        fullSignName(p.str("sign")),
                        p.num("sign_degree", p.num("degree") % 30.0),
                        p.str("nakshatra", "-"),
                        p.intVal("nakshatra_pada", p.intVal("pada", 1)),
                        p.intVal("house", 1),
                        flags
                    )
                )
            }
            sb.appendLine()
        }

        // Upagrahas
        val upa = chart.obj("upagrahas")
        if (upa != null && upa.keySet().isNotEmpty()) {
            sb.appendLine("--- UPAGRAHAS ---")
            for (k in upa.keySet()) {
                val u = upa.obj(k) ?: continue
                sb.appendLine(
                    String.format(
                        Locale.US,
                        "%-12s %-11s %6.2f° %s (P%d) H%d",
                        k,
                        fullSignName(u.str("sign")),
                        u.num("sign_degree", u.num("longitude_deg") % 30.0),
                        u.str("nakshatra", "-"),
                        u.intVal("nakshatra_pada", 1),
                        u.intVal("house", 0)
                    )
                )
            }
            sb.appendLine()
        }

        // Sphutas
        val sphWrap = chart.obj("sphutas")
        val sph = sphWrap?.obj("sphutas")?.takeIf { it.keySet().isNotEmpty() } ?: sphWrap
        val sphKeys = sph?.keySet()?.filter { sph.get(it).isJsonObject }.orEmpty()
        if (sph != null && sphKeys.isNotEmpty()) {
            val gSrc = sphWrap.str("gulika_source")
            sb.appendLine("--- SPHUTAS${if (gSrc.isNotBlank()) " (Gulika: $gSrc)" else ""} ---")
            for (k in sphKeys) {
                val s = sph.obj(k) ?: continue
                if (s.str("sign").isNotBlank()) {
                    sb.appendLine(
                        String.format(
                            Locale.US,
                            "%-16s %-11s %6.2f°",
                            k,
                            fullSignName(s.str("sign")),
                            s.num("sign_degree", s.num("longitude_deg") % 30.0)
                        )
                    )
                }
            }
            sb.appendLine()
        }

        // Shadbala
        val shadbala = chart.obj("strength")?.obj("shadbala")?.takeIf { it.keySet().isNotEmpty() } ?: chart.obj("shadbala")
        if (shadbala != null && shadbala.keySet().isNotEmpty()) {
            sb.appendLine("--- SHADBALA ---")
            sb.appendLine(String.format(Locale.US, "%-10s %8s %6s %6s %7s %6s %7s %7s %6s %6s", "Planet", "Total", "Rupas", "Ratio", "Sthana", "Dig", "Kaala", "Cheshta", "Nais.", "Drik"))
            for (pl in shadbala.keySet()) {
                val v = shadbala.obj(pl) ?: continue
                sb.appendLine(
                    String.format(
                        Locale.US,
                        "%-10s %8.2f %6.2f %6.2f %7.2f %6.2f %7.2f %7.2f %6.2f %6.2f",
                        pl,
                        v.num("total_shashtiamsa"),
                        v.num("total_rupas"),
                        v.num("strength_ratio_raw"),
                        v.num("sthana_bala"),
                        v.num("dig_bala"),
                        v.num("kaala_bala"),
                        v.num("cheshta_bala"),
                        v.num("naisargika_bala"),
                        v.num("drik_bala")
                    )
                )
            }
            sb.appendLine()
        }

        // Ashtakavarga (BAV + SAV)
        val ash = chart.obj("ashtakavarga")
        val bav = ash?.obj("bav")?.takeIf { it.keySet().isNotEmpty() } ?: ash?.obj("bhinnashtakavarga")
        if (bav != null && bav.keySet().isNotEmpty()) {
            sb.appendLine("--- ASHTAKAVARGA (BAV & SAV) ---")
            sb.appendLine("%-10s".format("Planet") + SIGNS_SHORT.joinToString("") { "%3s".format(it) } + "  Tot")
            for (pl in bav.keySet()) {
                val row = bav.get(pl) ?: continue
                var sum = 0
                val cells = (0 until 12).joinToString("") { idx ->
                    val v = when {
                        row.isJsonObject -> {
                            val o = row.asJsonObject
                            val el = o.get(SIGNS_FULL[idx]) ?: o.get(SIGNS_SHORT[idx])
                            el?.asInt
                        }
                        row.isJsonArray && idx < row.asJsonArray.size() -> row.asJsonArray[idx].asInt
                        else -> null
                    }
                    if (v != null) { sum += v; "%3d".format(v) } else "  -"
                }
                sb.appendLine("%-10s%s  %3d".format(pl, cells, sum))
            }
            val savEl = ash?.get("sav") ?: ash?.get("sarvashtakavarga")
            if (savEl != null && (savEl.isJsonObject || savEl.isJsonArray)) {
                var sum = 0
                val cells = (0 until 12).joinToString("") { idx ->
                    val v = when {
                        savEl.isJsonObject -> {
                            val o = savEl.asJsonObject
                            val el = o.get(SIGNS_FULL[idx]) ?: o.get(SIGNS_SHORT[idx])
                            el?.asInt
                        }
                        savEl.isJsonArray && idx < savEl.asJsonArray.size() -> savEl.asJsonArray[idx].asInt
                        else -> null
                    }
                    if (v != null) { sum += v; "%3d".format(v) } else "  -"
                }
                sb.appendLine("-".repeat(51))
                sb.appendLine("%-10s%s  %3d".format("SAV", cells, sum))
            }
            sb.appendLine()
        }

        // Vimshottari Dasha
        val vim = chart.arr("vimshottari_timeline")
        if (vim != null && vim.size() > 0) {
            sb.appendLine("--- VIMSHOTTARI DASHA ---")
            for (i in 0 until vim.size()) {
                val md = vim[i].asJsonObject
                val start = md.str("start", md.str("start_date")).take(10)
                val end = md.str("end", md.str("end_date")).take(10)
                sb.appendLine(String.format(Locale.US, "%-9s %s .. %s", md.str("lord"), start, end))
            }
            sb.appendLine()
        }

        // Divisional Charts
        val vargas = chart.obj("divisional_charts")
        if (vargas != null && vargas.keySet().isNotEmpty()) {
            sb.appendLine("--- DIVISIONAL CHARTS ---")
            for (k in vargas.keySet()) {
                val v = vargas.obj(k) ?: continue
                val vLagna = v.obj("lagna").str("sign", "-")
                val planets = v.arr("planets")?.joinToString(" ") { el ->
                    val po = el.asJsonObject
                    "${po.str("name").take(2)}:${po.str("sign")}"
                } ?: ""
                sb.appendLine(String.format(Locale.US, "%-5s Lagna=%-4s %s", k, vLagna, planets))
            }
            sb.appendLine()
        }

        return sb.toString()
    }

    fun buildAiPrompt(chart: JsonObject, profile: SavedBirthProfile): String =
        "You are an expert Parashari Vedic Astrologer (Jyotishi). Analyze the following astronomically verified birth chart (Swiss Ephemeris via Rust jyotish engine).\n\n" +
            buildTxtReport(chart, profile) +
            "\n### Question\nPlease explain personality, career, relationships, wealth, health indicators, and the current Dasha chapter in clear, practical language."

    fun shareText(context: Context, title: String, text: String) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(sendIntent, title))
    }

    fun shareJson(context: Context, chart: JsonObject, profile: SavedBirthProfile) {
        // Interpretation cards are UI-only; keep JSON exports to calculation data.
        val export = chart.deepCopy()
        export.remove("interpretations")
        val pretty = GsonBuilder().setPrettyPrinting().create().toJson(export)
        shareText(context, "Vedic Chart JSON — ${profile.name}", pretty)
    }

    fun shareTxt(context: Context, chart: JsonObject, profile: SavedBirthProfile) {
        shareText(context, "Vedic Chart Report — ${profile.name}", buildTxtReport(chart, profile))
    }

    fun copyForAi(context: Context, chart: JsonObject, profile: SavedBirthProfile) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("Vedic Chart AI Prompt", buildAiPrompt(chart, profile)))
        Toast.makeText(context, "Copied full chart prompt for AI!", Toast.LENGTH_SHORT).show()
    }

    fun printPdf(context: Context, chart: JsonObject, profile: SavedBirthProfile) {
        val txt = buildTxtReport(chart, profile)
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
        val html = """
            <!doctype html><html><head><meta charset="utf-8"/>
            <style>
              body { font-family: monospace; font-size: 9.5px; line-height: 1.45; color: #1a1a1a; margin: 16px; }
              h1 { font-family: Georgia, serif; font-size: 16px; color: #78350f; border-bottom: 1px solid #b45309; padding-bottom: 4px; }
              pre { white-space: pre-wrap; word-break: break-word; }
            </style></head><body>
            <h1>Vedic Jyotish — ${profile.name.replace("<", "&lt;")}</h1>
            <pre>$txt</pre>
            </body></html>
        """.trimIndent()
        val webView = WebView(context)
        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView, url: String) {
                val printManager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
                val adapter = view.createPrintDocumentAdapter("VedicChart_${profile.name.replace(" ", "_")}")
                printManager.print("VedicChart", adapter, PrintAttributes.Builder().build())
            }
        }
        webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
    }
}
