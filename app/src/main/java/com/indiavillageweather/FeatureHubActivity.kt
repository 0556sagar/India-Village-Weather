package com.example.indiavillageweather

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.util.Locale
import java.util.concurrent.Executors

/** Free, keyless weather tools. Community reports are shared by the user, never silently uploaded. */
class FeatureHubActivity : AppCompatActivity() {
    private val worker = Executors.newSingleThreadExecutor()
    private lateinit var content: LinearLayout
    private var placeName = "Selected village"
    private var latitude = 0.0
    private var longitude = 0.0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        placeName = intent.getStringExtra(EXTRA_NAME) ?: placeName
        latitude = intent.getDoubleExtra(EXTRA_LAT, 0.0)
        longitude = intent.getDoubleExtra(EXTRA_LON, 0.0)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(9, 24, 42))
            setPadding(dp(20), dp(22), dp(20), dp(24))
        }
        val scroll = ScrollView(this)
        content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)

        addText("Village Weather Plus", 26f, true, Color.WHITE)
        addText(placeName, 15f, false, 0xFFB7C8D9.toInt())
        addText("Free tools • No account • Public data may be delayed", 12f, false, 0xFF8FA7BC.toInt())
        addAction("🎨  Personalize dashboard", "12 colour themes, appearance, language and home cards") {
            startActivity(Intent(this, DashboardSettingsActivity::class.java))
        }
        addAction("🌧  Live rain radar", "Open RainViewer radar around this location") {
            openUrl("https://www.rainviewer.com/weather-radar-map-live.html?loc=$latitude,$longitude,8")
        }
        addAction("🗺  Village weather map", "Explore nearby roads and settlements") {
            openUrl("https://www.openstreetmap.org/?mlat=$latitude&mlon=$longitude#map=12/$latitude/$longitude")
        }
        addAction("📅  Historical weather", "Previous 7 complete days from Open-Meteo Archive") { loadHistory() }
        addAction("🌙  Sun & moon", "Calculate the current lunar phase locally") {
            val moon = WeatherMath.moonPhase(LocalDate.now())
            showResult("Sun & moon", "Date: ${LocalDate.now()}\nMoon: ${moon.name}\nIllumination: ${moon.illuminationPercent}%\n\nSunrise and sunset are shown on the main weather dashboard.")
        }
        addAction("📣  Community weather report", "Share a local observation; not an official forecast") { shareObservation() }
        addAction("🌾  Farming guidance", "Weather-based advice is available on the main dashboard") {
            Toast.makeText(this, "See the Farm advice card on the main screen.", Toast.LENGTH_LONG).show()
        }
        addAction("⚠  Weather alerts", "Rain, heat, frost, storm, UV and AQI notifications") {
            showResult("Weather alerts", "Alerts are generated from the selected village forecast. Keep notifications enabled. This is not an official emergency-warning service.")
        }
        addText("Data & safety", 17f, true, Color.WHITE)
        addText("Radar and map open public websites. Historical data is best-effort and requires internet. Community reports are shared through Android's share sheet; this app does not upload them to a server.", 13f, false, 0xFFD0DCE7.toInt())
    }

    private fun addText(value: String, size: Float, bold: Boolean, color: Int) {
        content.addView(TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
            setPadding(0, dp(7), 0, dp(7))
        })
    }

    private fun addAction(title: String, subtitle: String, action: () -> Unit) {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(13), dp(16), dp(13))
            setBackgroundColor(0xFF18334D.toInt())
            isClickable = true
            isFocusable = true
            foreground = getDrawable(android.R.drawable.list_selector_background)
            setOnClickListener { action() }
        }
        card.addView(TextView(this).apply {
            text = title; textSize = 16f; setTextColor(Color.WHITE)
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        })
        card.addView(TextView(this).apply {
            text = subtitle; textSize = 12f; setTextColor(0xFFB8CADB.toInt())
            setPadding(0, dp(4), 0, 0)
        })
        content.addView(card, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
    }

    private fun loadHistory() {
        if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) {
            showResult("Historical weather", "Choose a village first."); return
        }
        Toast.makeText(this, "Loading historical weather…", Toast.LENGTH_SHORT).show()
        worker.execute {
            val end = LocalDate.now().minusDays(1)
            val start = end.minusDays(6)
            val url = "https://archive-api.open-meteo.com/v1/archive?latitude=$latitude&longitude=$longitude" +
                "&start_date=$start&end_date=$end&daily=temperature_2m_max,temperature_2m_min,precipitation_sum&timezone=auto"
            try {
                val connection = URL(url).openConnection() as HttpURLConnection
                connection.connectTimeout = 8000
                connection.readTimeout = 10000
                connection.setRequestProperty("User-Agent", "IndiaVillageWeather/1.1")
                val body = try {
                    if (connection.responseCode !in 200..299) error("HTTP ${connection.responseCode}")
                    connection.inputStream.bufferedReader().use { it.readText() }
                } finally { connection.disconnect() }
                val daily = JSONObject(body).getJSONObject("daily")
                val dates = daily.getJSONArray("time")
                val highs = daily.getJSONArray("temperature_2m_max")
                val lows = daily.getJSONArray("temperature_2m_min")
                val rain = daily.getJSONArray("precipitation_sum")
                val lines = (0 until dates.length()).joinToString("\n") { i ->
                    "${dates.getString(i)}  •  ${highs.optDouble(i)}° / ${lows.optDouble(i)}°  •  Rain ${rain.optDouble(i)} mm"
                }
                runOnUiThread { showResult("Last 7 complete days", lines.ifBlank { "No archive data available." }) }
            } catch (error: Exception) {
                runOnUiThread { showResult("Historical weather unavailable", error.message ?: "Please try again later.") }
            }
        }
    }

    private fun shareObservation() {
        val text = "Community weather observation\nPlace: $placeName\nCoordinates: ${String.format(Locale.US, "%.4f, %.4f", latitude, longitude)}\n\nObserved condition: [Add what you can see]\nDate: ${LocalDate.now()}\n\nPersonal observation, not an official forecast."
        startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Weather observation - $placeName")
            putExtra(Intent.EXTRA_TEXT, text)
        }, "Share weather observation"))
    }

    private fun showResult(title: String, message: String) {
        androidx.appcompat.app.AlertDialog.Builder(this).setTitle(title).setMessage(message)
            .setPositiveButton("Close", null).show()
    }
    private fun openUrl(url: String) {
        try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        catch (_: Exception) { Toast.makeText(this, "No browser available.", Toast.LENGTH_LONG).show() }
    }
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    override fun onDestroy() { worker.shutdownNow(); super.onDestroy() }

    companion object {
        const val EXTRA_NAME = "place_name"
        const val EXTRA_LAT = "place_lat"
        const val EXTRA_LON = "place_lon"
    }
}
