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
import kotlin.concurrent.thread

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

                val wxText = URL("https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,weather_code&timezone=auto").readText()
                val cur = JSONObject(wxText).getJSONObject("current")
                val temp = Math.round(cur.getDouble("temperature_2m"))
                val code = cur.getInt("weather_code")
                val desc = codeToText(code)

                views.setTextViewText(R.id.widgetCity, "FRET • $name")
                views.setTextViewText(R.id.widgetTemp, "${temp}°")
                views.setTextViewText(R.id.widgetDesc, desc)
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

    private fun codeToText(code: Int): String = when {
        code == 0 -> "Açık"
        code <= 3 -> "Parçalı Bulutlu"
        code in 51..67 -> "Yağmur"
        code in 80..82 -> "Sağanak Yağış"
        code >= 95 -> "Fırtına"
        else -> "Bulutlu"
    }

    companion object {
        const val ACTION_REFRESH = "com.sky.weather.ACTION_REFRESH_WIDGET"
    }
}
