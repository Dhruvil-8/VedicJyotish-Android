package com.example.vedicjyotish.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.util.Log
import android.widget.RemoteViews
import com.example.vedicjyotish.MainActivity
import com.example.vedicjyotish.R
import com.example.vedicjyotish.data.astrology.OfflineJyotishRepository
import com.example.vedicjyotish.data.astrology.ProfileStore
import com.example.vedicjyotish.data.astrology.arr
import com.example.vedicjyotish.data.astrology.intVal
import com.example.vedicjyotish.data.astrology.obj
import com.example.vedicjyotish.data.astrology.str
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale

class VedicClockWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        val ids = appWidgetIds.copyOf()
        widgetScope.launch {
            try {
                for (appWidgetId in ids) {
                    updateAppWidget(appContext, appWidgetManager, appWidgetId)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_REFRESH) {
            val pendingResult = goAsync()
            val appContext = context.applicationContext
            widgetScope.launch {
                try {
                    val appWidgetManager = AppWidgetManager.getInstance(appContext)
                    val thisWidget = ComponentName(appContext, VedicClockWidgetProvider::class.java)
                    val allWidgetIds = appWidgetManager.getAppWidgetIds(thisWidget)
                    for (id in allWidgetIds) {
                        updateAppWidget(appContext, appWidgetManager, id)
                    }
                } finally {
                    pendingResult.finish()
                }
            }
            return
        }
        super.onReceive(context, intent)
    }

    companion object {
        const val ACTION_REFRESH = "com.example.vedicjyotish.widget.ACTION_REFRESH"
        private const val TAG = "VedicClockWidget"
        private val widgetScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

        private fun attachIntents(context: Context, views: RemoteViews) {
            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingLaunch = PendingIntent.getActivity(
                context,
                0,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, pendingLaunch)

            val refreshIntent = Intent(context, VedicClockWidgetProvider::class.java).apply {
                action = ACTION_REFRESH
            }
            val pendingRefresh = PendingIntent.getBroadcast(
                context,
                1,
                refreshIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_btn_refresh, pendingRefresh)
        }

        suspend fun updateAppWidget(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int) {
            val views = RemoteViews(context.packageName, R.layout.widget_vedic_clock)
            attachIntents(context, views)
            try {
                val (city, tz, coords) = ProfileStore.getClockLocation(context)
                val (lat, lon) = coords
                val riseSetMode = ProfileStore.loadProfileConfig(context).riseSetMode

                val now = Calendar.getInstance()
                val dateStr = String.format(
                    Locale.US,
                    "%02d/%02d/%04d",
                    now.get(Calendar.DAY_OF_MONTH),
                    now.get(Calendar.MONTH) + 1,
                    now.get(Calendar.YEAR)
                )
                val timeStr = String.format(
                    Locale.US,
                    "%02d:%02d",
                    now.get(Calendar.HOUR_OF_DAY),
                    now.get(Calendar.MINUTE)
                )

                val p = OfflineJyotishRepository.computePanchanga(
                    context = context,
                    date = dateStr,
                    time = timeStr,
                    lat = lat,
                    lon = lon,
                    tz = tz,
                    placeName = city.substringBefore(","),
                    riseSetMode = riseSetMode
                )

                val vt = p.obj("vedic_time")
                val ghati = vt.intVal("ghati")
                val vighati = vt.intVal("vighati")
                val vipal = vt.intVal("vipal")
                val praharName = vt.str("prahar_sanskrit", vt.str("prahar_name", "Prahar"))
                val muhurtaName = vt.str("muhurta_name", "Muhurta")
                val muhurtaNum = vt.intVal("muhurta_num", 0)

                val sunrise = p.str("sunrise", "--:--")
                val sunset = p.str("sunset", "--:--")
                val tithiName = p.obj("tithi").str("name")
                val paksha = p.obj("tithi").str("paksha", "")
                val nakName = p.obj("nakshatra").str("name")

                val rahuArr = p.obj("kaala_windows").arr("rahu_kaalam")
                val rahuText = if (rahuArr != null && rahuArr.size() >= 2) {
                    "${rahuArr[0].asString} - ${rahuArr[1].asString}"
                } else {
                    "—"
                }

                views.setTextViewText(R.id.widget_txt_city, city.substringBefore(","))
                views.setTextViewText(
                    R.id.widget_txt_ishta_kala,
                    String.format(Locale.US, "%02d:%02d:%02d Ghati", ghati, vighati, vipal)
                )
                views.setTextViewText(R.id.widget_txt_day_length, "Sunrise $sunrise • Sunset $sunset")

                views.setTextViewText(
                    R.id.widget_txt_muhurta_name,
                    if (muhurtaNum > 0) "$muhurtaName (#$muhurtaNum)" else muhurtaName
                )
                views.setTextViewText(R.id.widget_txt_muhurta_time, praharName)
                val isAbhijit = muhurtaName.contains("Abhijit", ignoreCase = true) ||
                    muhurtaName.contains("Brahma", ignoreCase = true)
                views.setTextViewText(
                    R.id.widget_txt_muhurta_quality,
                    if (isAbhijit) "Auspicious Muhurta" else if (muhurtaNum > 0) "Muhurta $muhurtaNum / 30" else "Tap to open"
                )
                val muhurtaColor = if (isAbhijit) Color.parseColor("#248A3D") else Color.parseColor("#B86B11")
                views.setTextColor(R.id.widget_txt_muhurta_name, muhurtaColor)
                views.setTextColor(R.id.widget_txt_muhurta_quality, muhurtaColor)

                val vara = p.str("vara", "")
                val samvatsara = p.str("samvatsara", "")
                views.setTextViewText(
                    R.id.widget_txt_next_muhurta,
                    listOf(vara, samvatsara).filter { it.isNotBlank() }.joinToString(" • ").ifBlank { dateStr }
                )
                views.setTextViewText(R.id.widget_txt_next_quality, "Offline")
                views.setTextColor(R.id.widget_txt_next_quality, Color.parseColor("#248A3D"))

                views.setTextViewText(
                    R.id.widget_txt_tithi_nakshatra,
                    listOf(
                        listOf(paksha, tithiName).filter { it.isNotBlank() }.joinToString(" "),
                        nakName
                    ).filter { it.isNotBlank() }.joinToString(" • ")
                )
                views.setTextViewText(R.id.widget_txt_rahu_kalam, "Rahu: $rahuText")
            } catch (e: Throwable) {
                Log.e(TAG, "Error updating Vedic Clock widget", e)
                views.setTextViewText(R.id.widget_txt_ishta_kala, "Tap to retry")
                views.setTextViewText(R.id.widget_txt_muhurta_name, "Vedic Clock")
            }
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
