package com.example.indiavillageweather

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.widget.EditText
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
        addAction("🌫  Detailed air quality", "AQI, PM2.5 and PM10") { loadAirQuality() }
        addAction("⛈  7-day risk outlook", "Rain, heat, cold, wind and UV signals") { loadRiskOutlook() }
        addAction("🌱  Crop-wise field guide", "Weather-aware guidance for 8 crop groups") { chooseCrop() }
        addAction("🏥  Nearby village services", "Hospitals, vets, schools, fuel and markets") { loadNearbyServices() }
        addAction("☀  Solar potential", "Approximate output from forecast radiation") { estimateSolar() }
        addAction("📊  Compare locations", "Compare weather with another coordinate pair") { compareLocation() }
        addAction("🛰  Satellite cloud view", "Open satellite imagery around this village") { openUrl("https://zoom.earth/#view=" + latitude + "," + longitude + ",7z") }
        addAction("🧺  Mandi prices", "Open official e-NAM platform") { openUrl("https://www.enam.gov.in/web/") }
        addAction("🇮🇳  Farmer schemes", "Open official PM-KISAN information") { openUrl("https://pmkisan.gov.in/") }
        addText("Data & safety", 17f, true, Color.WHITE)
        addText("Radar, satellite, mandi and scheme links open external services. Forecast, AQI and archive data use free public APIs. Nearby services use OpenStreetMap and may be incomplete. Solar output is approximate. Community reports are shared only when you choose. Risk signals are informational, not official IMD warnings.", 13f, false, 0xFFD0DCE7.toInt())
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


    private fun validPlace() = latitude in -90.0..90.0 && longitude in -180.0..180.0 && !(latitude == 0.0 && longitude == 0.0)

    private fun getText(address: String): String {
        val connection=URL(address).openConnection() as HttpURLConnection
        connection.connectTimeout=9000; connection.readTimeout=12000
        connection.setRequestProperty("User-Agent","IndiaVillageWeather/1.2 Android")
        return try {
            if(connection.responseCode !in 200..299) error("HTTP " + connection.responseCode)
            connection.inputStream.bufferedReader().use { it.readText() }
        } finally { connection.disconnect() }
    }

    private fun loadAirQuality() {
        if(!validPlace()) { showResult("Location required","Choose a valid village first."); return }
        worker.execute {
            try {
                val u="https://air-quality-api.open-meteo.com/v1/air-quality?latitude="+latitude+"&longitude="+longitude+"&current=us_aqi,pm2_5,pm10,ozone&timezone=auto"
                val o=JSONObject(getText(u)).getJSONObject("current"); val a=o.optInt("us_aqi",-1)
                val cat=when { a<0->"Unavailable"; a<=50->"Good"; a<=100->"Moderate"; a<=150->"Sensitive groups"; a<=200->"Unhealthy"; a<=300->"Very unhealthy"; else->"Hazardous" }
                val msg=placeName+"\nUS AQI: "+a+" ("+cat+")\nPM2.5: "+o.optDouble("pm2_5")+" µg/m³\nPM10: "+o.optDouble("pm10")+" µg/m³\nOzone: "+o.optDouble("ozone")+" µg/m³\n\nModelled regional estimate, not a certified local station."
                runOnUiThread { showResult("Air quality",msg) }
            } catch(e:Exception) { runOnUiThread { showResult("AQI unavailable",e.message ?: "Try again later.") } }
        }
    }

    private fun loadRiskOutlook() {
        if(!validPlace()) { showResult("Location required","Choose a valid village first."); return }
        worker.execute {
            try {
                val u="https://api.open-meteo.com/v1/forecast?latitude="+latitude+"&longitude="+longitude+"&daily=temperature_2m_max,temperature_2m_min,precipitation_sum,precipitation_probability_max,wind_speed_10m_max,uv_index_max&forecast_days=7&timezone=auto"
                val d=JSONObject(getText(u)).getJSONObject("daily")
                val date=d.getJSONArray("time"); val hi=d.getJSONArray("temperature_2m_max"); val lo=d.getJSONArray("temperature_2m_min")
                val mm=d.getJSONArray("precipitation_sum"); val pp=d.getJSONArray("precipitation_probability_max")
                val ww=d.getJSONArray("wind_speed_10m_max"); val uv=d.getJSONArray("uv_index_max")
                val result=(0 until date.length()).joinToString("\n\n") { i ->
                    val risks=mutableListOf<String>()
                    if(pp.optInt(i)>=70 || mm.optDouble(i)>=25) risks.add("Heavy-rain signal")
                    if(hi.optDouble(i)>=40) risks.add("Extreme heat")
                    if(lo.optDouble(i)<=4) risks.add("Cold/frost signal")
                    if(ww.optDouble(i)>=40) risks.add("Strong wind")
                    if(uv.optDouble(i)>=8) risks.add("Very high UV")
                    date.getString(i)+" • "+hi.optDouble(i).toInt()+"/"+lo.optDouble(i).toInt()+"°C • Rain "+pp.optInt(i)+"% ("+mm.optDouble(i)+" mm)\n"+risks.ifEmpty { listOf("No threshold crossed") }.joinToString(" • ")
                }
                runOnUiThread { showResult("7-day risk outlook",result+"\n\nInformational model thresholds, not official IMD warnings.") }
            } catch(e:Exception) { runOnUiThread { showResult("Forecast unavailable",e.message ?: "Try again later.") } }
        }
    }

    private fun chooseCrop() {
        val crops=arrayOf("Wheat","Mustard","Rice","Cotton","Bajra / pearl millet","Maize","Pulses","Vegetables")
        androidx.appcompat.app.AlertDialog.Builder(this).setTitle("Choose crop").setItems(crops) { _,i -> loadCrop(crops[i]) }.show()
    }

    private fun loadCrop(crop:String) {
        if(!validPlace()) { showResult("Location required","Choose a valid village first."); return }
        worker.execute {
            try {
                val u="https://api.open-meteo.com/v1/forecast?latitude="+latitude+"&longitude="+longitude+"&daily=temperature_2m_max,temperature_2m_min,precipitation_sum,precipitation_probability_max,wind_speed_10m_max&forecast_days=3&timezone=auto"
                val d=JSONObject(getText(u)).getJSONObject("daily")
                val h=d.getJSONArray("temperature_2m_max"); val l=d.getJSONArray("temperature_2m_min")
                val r=d.getJSONArray("precipitation_sum"); val p=d.getJSONArray("precipitation_probability_max"); val w=d.getJSONArray("wind_speed_10m_max")
                val high=(0 until h.length()).maxOf { h.optDouble(it) }; val low=(0 until l.length()).minOf { l.optDouble(it) }
                val rain=(0 until r.length()).sumOf { r.optDouble(it) }; val chance=(0 until p.length()).maxOf { p.optInt(it) }
                val wind=(0 until w.length()).maxOf { w.optDouble(it) }
                val advice=when(crop) {
                    "Wheat"->"Check soil moisture before irrigation; avoid waterlogging and protect harvested grain from rain."
                    "Mustard"->"Avoid unnecessary irrigation in wet spells. Monitor aphids and follow local KVK thresholds."
                    "Rice"->"Manage field water by crop stage; avoid fertiliser application just before heavy rain."
                    "Cotton"->"Scout for pests; avoid spraying in strong wind or before rain. Follow pesticide labels."
                    "Bajra / pearl millet"->"Conserve soil moisture and avoid irrigation when useful rain is expected."
                    "Maize"->"Watch moisture near flowering and avoid waterlogging; plan work around rain."
                    "Pulses"->"Prevent waterlogging and inspect for disease after humid weather."
                    else->"Use crop-stage-specific irrigation; avoid spraying before rain or in strong wind."
                }
                val alerts=mutableListOf<String>()
                if(high>=38) alerts.add("Heat stress: move field work to cooler hours.")
                if(low<=5) alerts.add("Cold/frost signal: check local crop-stage guidance.")
                if(chance>=70 || rain>=20) alerts.add("Rain likely: postpone spraying and protect harvested produce.")
                if(wind>=25) alerts.add("Windy: avoid pesticide spraying.")
                val msg=crop+" • "+placeName+"\n3-day high/low: "+high.toInt()+"/"+low.toInt()+"°C • Rain "+String.format(Locale.US,"%.1f",rain)+" mm • max chance "+chance+"%\n\n"+advice+"\n\n"+alerts.ifEmpty { listOf("No major weather threshold detected.") }.joinToString("\n")+"\n\nGeneral guidance only. Confirm crop stage and local agriculture-office advice."
                runOnUiThread { showResult(crop+" field guide",msg) }
            } catch(e:Exception) { runOnUiThread { showResult("Crop guide unavailable",e.message ?: "Try again later.") } }
        }
    }

    private fun loadNearbyServices() {
        if(!validPlace()) { showResult("Location required","Choose a valid village first."); return }
        worker.execute {
            try {
                val q="[out:json][timeout:15];(node(around:7000,"+latitude+","+longitude+")[amenity~\"hospital|clinic|doctors|veterinary|school|fuel|marketplace\"];way(around:7000,"+latitude+","+longitude+")[amenity~\"hospital|clinic|doctors|veterinary|school|fuel|marketplace\"];);out center tags 30;"
                val encoded=java.net.URLEncoder.encode(q,"UTF-8")
                val arr=JSONObject(getText("https://overpass-api.de/api/interpreter?data="+encoded)).getJSONArray("elements")
                val rows=(0 until arr.length()).mapNotNull { i ->
                    val tags=arr.getJSONObject(i).optJSONObject("tags") ?: return@mapNotNull null
                    val name=tags.optString("name").ifBlank { tags.optString("name:en") }
                    if(name.isBlank()) null else name+" — "+tags.optString("amenity","place").replace('_',' ')
                }.distinct().take(25)
                runOnUiThread { showResult("Nearby services • "+placeName,if(rows.isEmpty()) "No mapped services found within 7 km. Coverage may be incomplete." else rows.joinToString("\n")+"\n\nVerify details before travelling.") }
            } catch(e:Exception) { runOnUiThread { showResult("Nearby search unavailable",e.message ?: "Map service busy; retry later.") } }
        }
    }

    private fun estimateSolar() {
        if(!validPlace()) { showResult("Location required","Choose a valid village first."); return }
        worker.execute {
            try {
                val u="https://api.open-meteo.com/v1/forecast?latitude="+latitude+"&longitude="+longitude+"&daily=shortwave_radiation_sum&forecast_days=7&timezone=auto"
                val a=JSONObject(getText(u)).getJSONObject("daily").getJSONArray("shortwave_radiation_sum")
                val values=(0 until a.length()).map { a.optDouble(it,Double.NaN) }.filter { !it.isNaN() }
                if(values.isEmpty()) error("Radiation data unavailable")
                val avg=values.average(); val hours=avg/3.6; val output=hours*0.75
                val msg=placeName+"\nAverage solar energy: "+String.format(Locale.US,"%.2f",avg)+" MJ/m²/day\nPeak-sun-hour equivalent: "+String.format(Locale.US,"%.1f",hours)+" h/day\nEstimated output: "+String.format(Locale.US,"%.1f",output)+" kWh/day per 1 kWp\n\nAssumes 75% system performance. Shade, roof direction, dust and equipment affect real output; not a site survey."
                runOnUiThread { showResult("Solar potential estimate",msg) }
            } catch(e:Exception) { runOnUiThread { showResult("Solar estimate unavailable",e.message ?: "Try again later.") } }
        }
    }

    private fun compareLocation() {
        val input=EditText(this).apply { hint="Latitude, longitude"; setSingleLine(true) }
        androidx.appcompat.app.AlertDialog.Builder(this).setTitle("Compare another location").setMessage("Enter coordinates for a second place.")
            .setView(input).setNegativeButton("Cancel",null).setPositiveButton("Compare") { _,_ ->
                val parts=input.text.toString().split(",")
                val lat=parts.getOrNull(0)?.trim()?.toDoubleOrNull(); val lon=parts.getOrNull(1)?.trim()?.toDoubleOrNull()
                if(lat==null || lon==null || lat !in -90.0..90.0 || lon !in -180.0..180.0) showResult("Invalid coordinates","Enter latitude and longitude separated by a comma.")
                else worker.execute {
                    try {
                        fun current(a:Double,b:Double)=JSONObject(getText("https://api.open-meteo.com/v1/forecast?latitude="+a+"&longitude="+b+"&current=temperature_2m,relative_humidity_2m,wind_speed_10m&timezone=auto")).getJSONObject("current")
                        val x=current(latitude,longitude); val y=current(lat,lon)
                        val msg=placeName+": "+x.optDouble("temperature_2m")+"°C, humidity "+x.optInt("relative_humidity_2m")+"%, wind "+x.optDouble("wind_speed_10m")+" km/h\n\nOther location: "+y.optDouble("temperature_2m")+"°C, humidity "+y.optInt("relative_humidity_2m")+"%, wind "+y.optDouble("wind_speed_10m")+" km/h\n\nModelled conditions, not station observations."
                        runOnUiThread { showResult("Weather comparison",msg) }
                    } catch(e:Exception) { runOnUiThread { showResult("Comparison unavailable",e.message ?: "Try again later.") } }
                }
            }.show()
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
