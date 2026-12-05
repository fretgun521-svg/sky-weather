package com.sky.weather

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import org.json.JSONObject
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.concurrent.thread
import kotlin.math.roundToInt

class FretWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            updateSingleWidget(context, appWidgetManager, appWidgetId)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH || intent.action == AppWidgetManager.ACTION_APPWIDGET_UPDATE) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, FretWidgetProvider::class.java))
            for (id in ids) {
                updateSingleWidget(context, mgr, id)
            }
        }
    }

    private fun cleanTemp(v: Double): Int {
        val r = v.roundToInt()
        return if (r == 0) 0 else r
    }

    private fun updateSingleWidget(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int
    ) {
        val views = RemoteViews(context.packageName, R.layout.widget_fret)

        val openAppIntent = Intent(context, MainActivity::class.java)
        val openPending = PendingIntent.getActivity(
            context,
            appWidgetId,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widgetRoot, openPending)

        val refreshIntent = Intent(context, FretWidgetProvider::class.java).apply {
            action = ACTION_REFRESH
        }
        val refreshPending = PendingIntent.getBroadcast(
            context,
            appWidgetId + 1000,
            refreshIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widgetRefresh, refreshPending)
        views.setTextViewText(R.id.widgetDesc, "Güncelleniyor...")
        appWidgetManager.updateAppWidget(appWidgetId, views)

        thread {
            try {
                val city = "Batman"
                val encoded = URLEncoder.encode(city, "UTF-8")
                val geoText = URL("https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=1&language=tr").readText()
                val geoResults = JSONObject(geoText).optJSONArray("results")
                if (geoResults == null || geoResults.length() == 0) {
                    setError(appWidgetManager, appWidgetId, views, "Konum yok")
                    return@thread
                }

                val place = geoResults.getJSONObject(0)
                val lat = place.getDouble("latitude")
                val lon = place.getDouble("longitude")
                val name = place.optString("name", city)

                val wxUrl = "https://api.open-meteo.com/v1/forecast" +
                    "?latitude=$lat&longitude=$lon" +
                    "&current=temperature_2m,apparent_temperature,relative_humidity_2m,precipitation_probability,weather_code,wind_speed_10m" +
                    "&daily=temperature_2m_max,temperature_2m_min" +
                    "&wind_speed_unit=kmh&timezone=auto"

                val wxJson = JSONObject(URL(wxUrl).readText())
                val cur = wxJson.getJSONObject("current")
                val daily = wxJson.optJSONObject("daily")

                val temp = cleanTemp(cur.optDouble("temperature_2m", 0.0))
                val feels = cleanTemp(cur.optDouble("apparent_temperature", temp.toDouble()))
                val humidity = cleanTemp(cur.optDouble("relative_humidity_2m", 0.0))
                val precip = cleanTemp(cur.optDouble("precipitation_probability", 0.0))
                val wind = cleanTemp(cur.optDouble("wind_speed_10m", 0.0))
                val code = cur.optInt("weather_code", 0)

                val maxT = daily?.optJSONArray("temperature_2m_max")?.optDouble(0, temp.toDouble())?.let { cleanTemp(it) } ?: temp
                val minT = daily?.optJSONArray("temperature_2m_min")?.optDouble(0, temp.toDouble())?.let { cleanTemp(it) } ?: temp

                val (desc, icon) = codeToMeta(code)
                val nowTime = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())

                views.setTextViewText(R.id.widgetCity, "SKY • $name")
                views.setTextViewText(R.id.widgetUpdated, nowTime)
                views.setTextViewText(R.id.widgetTemp, "${temp}°")
                views.setTextViewText(R.id.widgetDesc, desc)
                views.setTextViewText(R.id.widgetIcon, icon)
                views.setTextViewText(R.id.widgetFeels, "Hissedilen ${feels}°")
                views.setTextViewText(R.id.widgetHiLo, "Y:${maxT}° D:${minT}°")
                views.setTextViewText(R.id.widgetPrecip, "🌧️ ${precip}%")
                views.setTextViewText(R.id.widgetHumidity, "💧 ${humidity}%")
                views.setTextViewText(R.id.widgetWind, "💨 ${wind} km/sa")

                appWidgetManager.updateAppWidget(appWidgetId, views)
            } catch (_: Exception) {
                setError(appWidgetManager, appWidgetId, views, "Bağlantı hatası")
            }
        }
    }

    private fun setError(
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        views: RemoteViews,
        msg: String
    ) {
        views.setTextViewText(R.id.widgetDesc, msg)
        appWidgetManager.updateAppWidget(appWidgetId, views)
    }

    private fun codeToMeta(code: Int): Pair<String, String> = when {
        code == 0 || code == 1 -> "Açık ve Güneşli" to "☀️"
        code in 2..3 || code in 45..48 -> "Parçalı Bulutlu" to "⛅"
        code in 71..77 -> "Kar Yağışlı" to "❄️"
        code >= 95 -> "Fırtına" to "⛈️"
        code in 80..82 -> "Sağanak Yağış" to "🌧️"
        else -> "Yağmur" to "🌧️"
    }

    companion object {
        const val ACTION_REFRESH = "com.sky.weather.ACTION_REFRESH_WIDGET"
    }
}
