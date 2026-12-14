package com.example.indiavillageweather

import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Free, key-less location sources combined so even small villages and hamlets are found.
 *
 * SEARCH  (name -> coordinates), all queried in parallel and merged:
 *   1. Open-Meteo Geocoding   (GeoNames data, gives population)
 *   2. Nominatim search       (OpenStreetMap, best for villages/hamlets)
 *   3. Photon by Komoot       (OpenStreetMap, fuzzy / typo friendly)
 *
 * REVERSE (GPS -> village name), all queried in parallel:
 *   1. Nominatim reverse      (village / hamlet + tehsil + district + state)
 *   2. Overpass API           (nearest place=village|hamlet node, works when boundaries are missing)
 *   3. BigDataCloud           (locality + state fallback)
 *   Android's on-device Geocoder stays as the last fallback in MainActivity.
 *
 * Every function blocks: call from a background thread only.
 */
object GeoResolver {

    private const val TAG = "GeoResolver"
    private const val UA = "IndiaVillageWeather/1.0 (+https://github.com/0556sagar/India-Village-Weather)"

    private val pool = Executors.newFixedThreadPool(4) { r ->
        Thread(r, "geo-resolver").apply { isDaemon = true }
    }

    // ------------------------------------------------------------------ http helpers

    private fun http(url: String, timeoutMs: Int = 8000): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.requestMethod = "GET"
        c.connectTimeout = timeoutMs
        c.readTimeout = timeoutMs
        c.setRequestProperty("User-Agent", UA)
        c.setRequestProperty("Accept", "application/json")
        try {
            if (c.responseCode != HttpURLConnection.HTTP_OK) throw Exception("HTTP ${c.responseCode}")
            return c.inputStream.bufferedReader().use { it.readText() }
        } finally {
            c.disconnect()
        }
    }

    /** Nominatim's usage policy: custom User-Agent and at most 1 request per second. */
    private var lastNominatimMs = 0L

    @Synchronized
    private fun nominatim(url: String): String {
        val wait = 1100L - (System.currentTimeMillis() - lastNominatimMs)
        if (wait > 0) Thread.sleep(wait)
        try {
            return http(url)
        } finally {
            lastNominatimMs = System.currentTimeMillis()
        }
    }

    private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")
    private fun f(x: Double): String = String.format(Locale.US, "%.5f", x)

    private fun <T> runAll(tasks: List<Callable<T>>, timeoutSec: Long): List<T?> {
        val futures = pool.invokeAll(tasks, timeoutSec, TimeUnit.SECONDS)
        return futures.map { fut ->
            try {
                fut.get()
            } catch (e: Exception) {
                Log.w(TAG, "source failed: ${e.javaClass.simpleName} ${e.message}")
                null
            }
        }
    }

    private fun distKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2) * sin(dLon / 2)
        return 2 * r * atan2(sqrt(a), sqrt(1 - a))
    }

    // ------------------------------------------------------------------ SEARCH

    /** Up to 15 distinct matches. India first; many villages share a name (dozens of "Rampur"). */
    fun search(query: String, hindi: Boolean): List<Place> {
        val q = enc(query)
        val lang = if (hindi) "hi,en" else "en"
        val results = runAll(
            listOf(
                Callable<List<Place>> { openMeteoSearch(q, hindi, true).ifEmpty { openMeteoSearch(q, hindi, false) } },
                Callable<List<Place>> { nominatimSearch(q, lang) },
                Callable<List<Place>> { photonSearch(q, hindi) }
            ), 12
        )
        val merged = ArrayList<Place>()
        for (list in results) {
            for (p in list ?: emptyList()) {
                val i = merged.indexOfFirst { isSamePlace(it, p) }
                if (i < 0) merged.add(p)
                else if (merged[i].population == 0L && p.population > 0L) merged[i] = p
            }
        }
        return merged.take(15)
    }

    private fun isSamePlace(a: Place, b: Place): Boolean {
        if (abs(a.lat - b.lat) > 0.03 || abs(a.lon - b.lon) > 0.03) return false
        val x = a.name.trim()
        val y = b.name.trim()
        return x.equals(y, true) || x.contains(y, true) || y.contains(x, true)
    }

    private fun openMeteoSearch(encoded: String, hindi: Boolean, indiaOnly: Boolean): List<Place> {
        val lang = if (hindi) "hi" else "en"
        val url = "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=10&language=$lang&format=json" +
                (if (indiaOnly) "&countryCode=IN" else "")
        val arr = JSONObject(http(url)).optJSONArray("results") ?: return emptyList()
        val out = ArrayList<Place>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val name = o.optString("name")
            if (name.isBlank()) continue
            val hierarchy = listOf(
                name, o.optString("admin3"), o.optString("admin2"),
                o.optString("admin1"), o.optString("country")
            ).filter { it.isNotEmpty() }.distinct().joinToString(", ")
            out.add(Place(name, hierarchy, o.getDouble("latitude"), o.getDouble("longitude"), o.optLong("population", 0L)))
        }
        return out
    }

    private fun nominatimSearch(encoded: String, lang: String): List<Place> {
        val url = "https://nominatim.openstreetmap.org/search?q=$encoded&format=jsonv2&countrycodes=in" +
                "&addressdetails=1&extratags=1&limit=12&accept-language=$lang"
        val arr = JSONArray(nominatim(url))
        val out = ArrayList<Place>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val category = o.optString("category")
            if (category != "place" && category != "boundary") continue // skip shops, roads, etc.
            val name = o.optString("name")
            if (name.isBlank()) continue
            val a = o.optJSONObject("address")
            val hierarchy = listOf(
                name,
                a?.optString("county").orEmpty(),
                a?.optString("state_district").orEmpty(),
                a?.optString("state").orEmpty()
            ).filter { it.isNotBlank() }.distinct().joinToString(", ")
            val pop = o.optJSONObject("extratags")?.optString("population").orEmpty()
                .filter { it.isDigit() }.toLongOrNull() ?: 0L
            out.add(Place(name, hierarchy, o.getDouble("lat"), o.getDouble("lon"), pop))
        }
        return out
    }

    private fun photonSearch(encoded: String, hindi: Boolean): List<Place> {
        // bbox = India (minLon,minLat,maxLon,maxLat); osm_tag=place keeps villages/hamlets/towns only
        val url = "https://photon.komoot.io/api/?q=$encoded&limit=12&osm_tag=place&bbox=68.1,6.5,97.4,37.1" +
                (if (!hindi) "&lang=en" else "")
        val feats = JSONObject(http(url)).optJSONArray("features") ?: return emptyList()
        val out = ArrayList<Place>()
        for (i in 0 until feats.length()) {
            val ft = feats.getJSONObject(i)
            val p = ft.optJSONObject("properties") ?: continue
            if (!p.optString("countrycode").equals("IN", true)) continue
            val name = p.optString("name")
            if (name.isBlank()) continue
            val coords = ft.optJSONObject("geometry")?.optJSONArray("coordinates") ?: continue
            val hierarchy = listOf(
                name,
                p.optString("district").ifBlank { p.optString("county") },
                p.optString("state")
            ).filter { it.isNotBlank() }.distinct().joinToString(", ")
            out.add(Place(name, hierarchy, coords.getDouble(1), coords.getDouble(0), 0L))
        }
        return out
    }

    // ------------------------------------------------------------------ REVERSE

    private data class Nom(
        val village: String?, val urban: String?,
        val tehsil: String?, val district: String?, val state: String?
    )

    private data class Near(val name: String, val km: Double, val type: String)
    private data class Bdc(val locality: String?, val state: String?)

    /**
     * Turns an exact GPS fix into a village-level Place. Coordinates in the result are the
     * GPS ones (not the village centre) so the forecast stays hyper-local.
     * Returns null if every web source failed (caller falls back to the on-device Geocoder).
     */
    fun reverse(lat: Double, lon: Double, hindi: Boolean): Place? {
        val lang = if (hindi) "hi,en" else "en"
        val r = runAll(
            listOf(
                Callable<Any?> { nominatimReverse(lat, lon, lang) },
                Callable<Any?> { overpassNearest(lat, lon, lang) },
                Callable<Any?> { bigDataCloud(lat, lon, hindi) }
            ), 14
        )
        val nom = r[0] as? Nom
        val near = r[1] as? Near
        val bdc = r[2] as? Bdc

        val smallTypes = setOf("village", "hamlet", "isolated_dwelling")
        val nomVillage = nom?.village
        val nomUrban = nom?.urban
        val bdcLocality = bdc?.locality
        val nearPrefix = if (hindi) "पास में " else "Near "

        val name: String = when {
            nomVillage != null -> nomVillage
            near != null && near.type in smallTypes && near.km <= 1.5 -> near.name
            nomUrban != null -> nomUrban
            near != null && near.km <= 6.0 -> if (near.km > 1.5) nearPrefix + near.name else near.name
            bdcLocality != null -> bdcLocality
            else -> return null
        }

        val hierarchy = listOf(name, nom?.tehsil, nom?.district, nom?.state ?: bdc?.state)
            .filterNotNull().filter { it.isNotBlank() }.distinct().joinToString(", ")
        return Place(name, hierarchy, lat, lon, 0L)
    }

    private fun nominatimReverse(lat: Double, lon: Double, lang: String): Nom? {
        val url = "https://nominatim.openstreetmap.org/reverse?format=jsonv2&zoom=16&addressdetails=1" +
                "&lat=${f(lat)}&lon=${f(lon)}&accept-language=$lang"
        val a = JSONObject(nominatim(url)).optJSONObject("address") ?: return null
        fun g(k: String): String? = a.optString(k).takeIf { it.isNotBlank() }
        return Nom(
            village = g("hamlet") ?: g("village") ?: g("isolated_dwelling"),
            urban = g("suburb") ?: g("neighbourhood") ?: g("city_district") ?: g("town") ?: g("city"),
            tehsil = g("county") ?: g("subdistrict"),
            district = g("state_district"),
            state = g("state")
        )
    }

    private val overpassMirrors = listOf(
        "https://overpass-api.de/api/interpreter",
        "https://overpass.kumi.systems/api/interpreter"
    )

    /** Nearest named place node within 6 km, villages and hamlets preferred over towns. */
    private fun overpassNearest(lat: Double, lon: Double, lang: String): Near? {
        val q = "[out:json][timeout:8];" +
                "node(around:6000,${f(lat)},${f(lon)})" +
                "[place~\"^(village|hamlet|isolated_dwelling|suburb|neighbourhood|town|locality|city)\$\"][name];" +
                "out 40;"
        var body: String? = null
        for (mirror in overpassMirrors) {
            try {
                body = http("$mirror?data=${enc(q)}", 10000)
                break
            } catch (e: Exception) {
                Log.w(TAG, "overpass mirror failed: ${e.message}")
            }
        }
        val els = JSONObject(body ?: return null).optJSONArray("elements") ?: return null

        var best: Near? = null
        var bestScore = Double.MAX_VALUE
        for (i in 0 until els.length()) {
            val e = els.getJSONObject(i)
            val tags = e.optJSONObject("tags") ?: continue
            val type = tags.optString("place")
            val localized = if (lang.startsWith("hi")) tags.optString("name:hi") else tags.optString("name:en")
            val name = localized.ifBlank { tags.optString("name") }
            if (name.isBlank()) continue
            val km = distKm(lat, lon, e.getDouble("lat"), e.getDouble("lon"))
            val penalty = when (type) {
                "village", "hamlet" -> 0.0
                "isolated_dwelling", "suburb", "neighbourhood" -> 0.3
                "locality", "town" -> 0.5
                else -> 1.0
            }
            val score = km + penalty
            if (score < bestScore) {
                bestScore = score
                best = Near(name, km, type)
            }
        }
        return best
    }

    // ------------------------------------------------------------------ wikipedia

    /** A short Wikipedia summary for a place - history/facts shown once a place is selected. */
    data class WikiSummary(
        val title: String,
        val extract: String,
        val pageUrl: String,
        val isEnglishFallback: Boolean
    )

    private fun wikiHttp(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.requestMethod = "GET"
        c.connectTimeout = 8000
        c.readTimeout = 8000
        c.setRequestProperty("User-Agent", UA)
        c.setRequestProperty("Accept", "application/json")
        try {
            if (c.responseCode != HttpURLConnection.HTTP_OK) throw Exception("HTTP ${c.responseCode}")
            return c.inputStream.bufferedReader().use { it.readText() }
        } finally {
            c.disconnect()
        }
    }

    /** Wikipedia's opensearch: best-matching article title for a free-text query, or null. */
    private fun wikiBestTitle(host: String, query: String): String? = try {
        val url = "https://$host/w/api.php?action=opensearch&format=json&limit=1&namespace=0&search=${enc(query)}"
        val titles = JSONArray(wikiHttp(url)).optJSONArray(1)
        if (titles != null && titles.length() > 0) titles.optString(0).takeIf { it.isNotBlank() } else null
    } catch (e: Exception) {
        Log.e(TAG, "Wiki opensearch error", e)
        null
    }

    /** The REST summary (intro extract) for an exact article title, or null if there isn't one. */
    private fun wikiSummaryFor(host: String, title: String): WikiSummary? = try {
        val url = "https://$host/api/rest_v1/page/summary/${enc(title)}"
        val o = JSONObject(wikiHttp(url))
        if (o.optString("type") == "disambiguation") null else {
            val extract = o.optString("extract").takeIf { it.isNotBlank() }
            if (extract == null) null else {
                val pageUrl = o.optJSONObject("content_urls")?.optJSONObject("desktop")?.optString("page")
                    ?: "https://$host/wiki/${enc(title)}"
                WikiSummary(o.optString("title", title), extract, pageUrl, host == "en.wikipedia.org")
            }
        }
    } catch (e: Exception) {
        null // typically a 404 - no article under this exact title, not a real error
    }

    /**
     * History/facts for a place, Wikipedia-sourced. Tries, in order: the place name qualified
     * with its state (best disambiguation for small villages), then the bare name, in the
     * requested language - and if Hindi Wikipedia has nothing (common for small villages),
     * falls back to English, which has far wider coverage.
     */
    fun wikiSummary(place: Place, hindi: Boolean): WikiSummary? {
        val stateQualifier = place.hierarchy.split(",").map { it.trim() }
            .lastOrNull { it.isNotBlank() && !it.equals("India", ignoreCase = true) && !it.equals(place.name, ignoreCase = true) }
        val qualified = if (stateQualifier != null) "${place.name}, $stateQualifier" else place.name

        fun tryHost(host: String): WikiSummary? {
            wikiBestTitle(host, qualified)?.let { t -> wikiSummaryFor(host, t)?.let { return it } }
            if (qualified != place.name) {
                wikiBestTitle(host, place.name)?.let { t -> wikiSummaryFor(host, t)?.let { return it } }
            }
            return null
        }

        val host = if (hindi) "hi.wikipedia.org" else "en.wikipedia.org"
        tryHost(host)?.let { return it }
        if (hindi) tryHost("en.wikipedia.org")?.let { return it }
        return null
    }

    private fun bigDataCloud(lat: Double, lon: Double, hindi: Boolean): Bdc? {
        val url = "https://api.bigdatacloud.net/data/reverse-geocode-client" +
                "?latitude=${f(lat)}&longitude=${f(lon)}&localityLanguage=${if (hindi) "hi" else "en"}"
        val j = JSONObject(http(url))
        val locality = j.optString("locality").takeIf { it.isNotBlank() }
            ?: j.optString("city").takeIf { it.isNotBlank() }
        val state = j.optString("principalSubdivision").takeIf { it.isNotBlank() }
        if (locality == null && state == null) return null
        return Bdc(locality, state)
    }
}
