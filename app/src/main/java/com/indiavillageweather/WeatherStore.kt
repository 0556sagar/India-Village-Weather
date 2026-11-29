package com.example.indiavillageweather

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/** A village or city the user can view. population: 0 = unknown. */
data class Place(
    val name: String,
    val hierarchy: String,
    val lat: Double,
    val lon: Double,
    val population: Long = 0L
) {
    fun sameAs(o: Place) = Math.abs(lat - o.lat) < 0.02 && Math.abs(lon - o.lon) < 0.02

    fun toJson(): JSONObject = JSONObject()
        .put("name", name)
        .put("hier", hierarchy)
        .put("lat", lat)
        .put("lon", lon)
        .put("pop", population)

    companion object {
        fun fromJson(o: JSONObject) = Place(
            o.optString("name"), o.optString("hier"),
            o.getDouble("lat"), o.getDouble("lon"), o.optLong("pop", 0L)
        )
    }
}

class CachedForecast(val place: Place, val json: String, val aqi: Int?, val savedAt: Long)

/**
 * Everything the app remembers: offline forecast cache (6 most recent places), saved villages,
 * language choice and which alerts were already shown today.
 */
class WeatherStore(context: Context) {

    private val sp = context.applicationContext.getSharedPreferences("village_weather", Context.MODE_PRIVATE)

    private fun key(lat: Double, lon: Double) = String.format(Locale.US, "fc_%.2f_%.2f", lat, lon)

    // ------------------------------------------------------------ forecast cache

    fun saveForecast(place: Place, json: String, aqi: Int?) {
        val k = key(place.lat, place.lon)
        val keys = JSONArray(sp.getString("cache_keys", "[]"))
        val list = ArrayList<String>()
        for (i in 0 until keys.length()) {
            val x = keys.getString(i)
            if (x != k) list.add(x)
        }
        list.add(k)
        val ed = sp.edit()
        while (list.size > 6) {
            ed.remove(list.removeAt(0))
        }
        val entry = JSONObject()
            .put("place", place.toJson())
            .put("json", json)
            .put("aqi", aqi ?: -1)
            .put("t", System.currentTimeMillis())
        ed.putString(k, entry.toString())
        ed.putString("cache_keys", JSONArray(list).toString())
        ed.putString("last_place", place.toJson().toString())
        ed.apply()
    }

    fun loadForecast(lat: Double, lon: Double): CachedForecast? {
        val s = sp.getString(key(lat, lon), null) ?: return null
        return try {
            val o = JSONObject(s)
            val aqi = o.optInt("aqi", -1)
            CachedForecast(
                Place.fromJson(o.getJSONObject("place")),
                o.getString("json"),
                if (aqi >= 0) aqi else null,
                o.optLong("t", 0L)
            )
        } catch (e: Exception) {
            null
        }
    }

    fun lastPlace(): Place? {
        val s = sp.getString("last_place", null) ?: return null
        return try {
            Place.fromJson(JSONObject(s))
        } catch (e: Exception) {
            null
        }
    }

    fun setLastPlace(p: Place) {
        sp.edit().putString("last_place", p.toJson().toString()).apply()
    }

    // ----------------------------------------------------------- saved villages

    fun favorites(): MutableList<Place> {
        val out = ArrayList<Place>()
        try {
            val arr = JSONArray(sp.getString("favs", "[]"))
            for (i in 0 until arr.length()) out.add(Place.fromJson(arr.getJSONObject(i)))
        } catch (e: Exception) {
            // ignore corrupt data
        }
        return out
    }

    fun saveFavorites(list: List<Place>) {
        val arr = JSONArray()
        list.forEach { arr.put(it.toJson()) }
        sp.edit().putString("favs", arr.toString()).apply()
    }

    // ------------------------------------------------------------------ settings

    var hindi: Boolean
        get() = sp.getBoolean("hindi", false)
        set(v) {
            sp.edit().putBoolean("hindi", v).apply()
        }

    // ------------------------------------------------------------ alert de-dupe

    fun alertShown(key: String, date: String): Boolean = sp.getString("alert_$key", "") == date

    fun markAlert(key: String, date: String) {
        sp.edit().putString("alert_$key", date).apply()
    }
}
