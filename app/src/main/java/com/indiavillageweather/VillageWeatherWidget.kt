package com.example.indiavillageweather

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.widget.RemoteViews
import org.json.JSONObject
import java.util.Locale

/** Home-screen glance widget backed by the app's offline forecast cache. */
class VillageWeatherWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { updateOne(context, manager, it) }
    }

    companion object {
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, VillageWeatherWidget::class.java)
            manager.getAppWidgetIds(component).forEach { updateOne(context, manager, it) }
        }

        private fun updateOne(context: Context, manager: AppWidgetManager, id: Int) {
            val views = RemoteViews(context.packageName, R.layout.widget_weather)
            val prefs = context.getSharedPreferences("village_weather", Context.MODE_PRIVATE)
            try {
                val place = JSONObject(prefs.getString("last_place", "{}") ?: "{}")
                val name = place.optString("name", "Village Weather")
                val lat = place.optDouble("lat", Double.NaN)
                val lon = place.optDouble("lon", Double.NaN)
                val key = String.format(Locale.US, "fc_%.2f_%.2f", lat, lon)
                val cached = JSONObject(prefs.getString(key, "{}") ?: "{}")
                val forecast = JSONObject(cached.optString("json", "{}"))
                val current = forecast.optJSONObject("current")
                val temp = current?.optDouble("temperature_2m", Double.NaN) ?: Double.NaN
                val code = current?.optInt("weather_code", -1) ?: -1
                views.setTextViewText(R.id.widget_location, name)
                views.setTextViewText(R.id.widget_temperature, if (temp.isFinite()) "${temp.toInt()}°C" else "--°C")
                views.setTextViewText(R.id.widget_condition, condition(code))
                val savedAt = cached.optLong("t", 0L)
                views.setTextViewText(R.id.widget_updated, if (savedAt > 0) "Saved weather • tap to refresh" else "Open app to load weather")
            } catch (_: Exception) {
                views.setTextViewText(R.id.widget_location, "Village Weather")
                views.setTextViewText(R.id.widget_temperature, "--°C")
                views.setTextViewText(R.id.widget_condition, "Weather not cached yet")
                views.setTextViewText(R.id.widget_updated, "Open app to get started")
            }
            val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)
            if (launch != null) {
                val pending = PendingIntent.getActivity(context, 41, launch,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                views.setOnClickPendingIntent(R.id.widget_root, pending)
            }
            manager.updateAppWidget(id, views)
        }

        private fun condition(code: Int): String = when (code) {
            0 -> "Clear sky"
            1, 2 -> "Partly cloudy"
            3 -> "Cloudy"
            in 45..48 -> "Fog"
            in 51..67 -> "Drizzle / rain"
            in 71..77 -> "Snow"
            in 80..82 -> "Rain showers"
            in 95..99 -> "Thunderstorm"
            else -> "Weather update"
        }
    }
}
