package com.example.indiavillageweather

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.animation.ValueAnimator
import android.graphics.Color
import android.graphics.Typeface
import android.text.SpannableString
import android.text.SpannableStringBuilder
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import android.view.animation.DecelerateInterpolator
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.indiavillageweather.ui.CatView
import com.example.indiavillageweather.ui.TempRangeBarView
import com.example.indiavillageweather.ui.WeatherBackgroundView
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.*
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {

    private lateinit var etSearch: EditText
    private lateinit var btnSearch: Button
    private lateinit var tvLocationName: TextView
    private lateinit var tvLocationHierarchy: TextView
    private lateinit var tvTemp: TextView
    private lateinit var tvCondition: TextView
    private lateinit var tvTempRange: TextView
    private lateinit var tvFeelsLike: TextView
    private lateinit var tvHumidity: TextView
    private lateinit var tvWind: TextView
    private lateinit var tvRainChance: TextView
    private lateinit var tvUvIndex: TextView
    private lateinit var tvAirQuality: TextView
    private lateinit var tvSunrise: TextView
    private lateinit var tvSunset: TextView
    private lateinit var layoutHourlyContainer: LinearLayout
    private lateinit var layoutDailyContainer: LinearLayout
    private lateinit var tvPopulation: TextView
    private lateinit var cardWiki: View
    private lateinit var tvWikiTitle: TextView
    private lateinit var tvWikiBody: TextView
    private lateinit var tvWikiSource: TextView
    private lateinit var progressBar: ProgressBar
    private lateinit var weatherBackgroundView: WeatherBackgroundView
    private lateinit var catView: CatView
    private lateinit var gridDetails: GridLayout
    private lateinit var cardHourly: View
    private lateinit var cardDaily: View

    private var shownTemp: Int? = null
    private var tempAnimator: ValueAnimator? = null
    private var firstBind = true

    private lateinit var store: WeatherStore
    private lateinit var scrollFavorites: View
    private lateinit var layoutFavorites: LinearLayout
    private lateinit var btnFavorite: TextView
    private lateinit var btnShare: TextView
    private lateinit var btnRefresh: TextView
    private lateinit var btnLang: TextView
    private lateinit var btnMore: TextView
    private lateinit var tvStatus: TextView
    private lateinit var tvRainSoon: TextView
    private lateinit var cardFarm: View
    private lateinit var layoutFarmContainer: LinearLayout
    private lateinit var tvFarmTitle: TextView
    private lateinit var tvHourlyTitle: TextView
    private lateinit var tvDailyTitle: TextView

    private var hindi = false
    private var activeTheme = "aurora"
    private var currentPlace: Place? = null
    private var lastUi: WeatherUi? = null
    private var lastSavedAt = 0L
    private var lastStatus = 0 // 0 fresh, 1 saved copy while refreshing, 2 offline
    private var lastFetchMs = 0L
    private var requestSeq = 0

    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())
    private lateinit var locationManager: LocationManager
    private val PERMISSION_REQUEST_CODE = 1001
    private val CHANNEL_ID = "village_weather_alerts"

    override fun onCreate(savedInstanceState: Bundle?) {
        val preferences = getSharedPreferences("village_weather", MODE_PRIVATE)
        val appearance = preferences.getString("appearance_mode", "auto") ?: "auto"
        androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(
            when (appearance) {
                "light" -> androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO
                "dark" -> androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_YES
                else -> androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            }
        )
        val selected = preferences.getString("ui_theme", "aurora") ?: "aurora"
        activeTheme = selected
        setTheme(when (selected) {
            "monsoon" -> R.style.Theme_IndiaVillageWeather_Monsoon
            "sunrise" -> R.style.Theme_IndiaVillageWeather_Sunrise
            "desert" -> R.style.Theme_IndiaVillageWeather_Desert
            "ocean" -> R.style.Theme_IndiaVillageWeather_Ocean
            "forest" -> R.style.Theme_IndiaVillageWeather_Forest
            "lavender" -> R.style.Theme_IndiaVillageWeather_Lavender
            "midnight" -> R.style.Theme_IndiaVillageWeather_Midnight
            "coral" -> R.style.Theme_IndiaVillageWeather_Coral
            "arctic" -> R.style.Theme_IndiaVillageWeather_Arctic
            "saffron" -> R.style.Theme_IndiaVillageWeather_Saffron
            "rose" -> R.style.Theme_IndiaVillageWeather_Rose
            "volcano" -> R.style.Theme_IndiaVillageWeather_Volcano
            "meadow" -> R.style.Theme_IndiaVillageWeather_Meadow
            "twilight" -> R.style.Theme_IndiaVillageWeather_Twilight
            "peacock" -> R.style.Theme_IndiaVillageWeather_Peacock
            else -> R.style.Theme_IndiaVillageWeather_Aurora
        })
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        setupEdgeToEdge()

        initViews()
        applyDashboardPreferences()
        store = WeatherStore(this)
        hindi = store.hindi
        applyLanguage()
        renderFavorites()
        setupListeners()
        createNotificationChannel()
        showCachedOnLaunch()

        mainHandler.postDelayed({
            checkAndRequestPermissions()
        }, 300)
    }

    // Android 15 forces edge-to-edge; draw the sky behind the bars and pad the content instead.
    override fun onResume() {
        super.onResume()
        val preferences = getSharedPreferences("village_weather", MODE_PRIVATE)
        val selectedTheme = preferences.getString("ui_theme", "aurora") ?: "aurora"
        if (selectedTheme != activeTheme) {
            recreate()
            return
        }
        val appearance = preferences.getString("appearance_mode", "auto") ?: "auto"
        androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(
            when (appearance) {
                "light" -> androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO
                "dark" -> androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_YES
                else -> androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            }
        )
        if (::cardHourly.isInitialized) applyDashboardPreferences()
        val p = currentPlace
        if (p != null && lastFetchMs > 0 && System.currentTimeMillis() - lastFetchMs > 20 * 60 * 1000L) {
            loadPlace(p)
        }
    }

    /** Keep the home screen aligned with the user's locally saved card preferences. */
    private fun applyDashboardPreferences() {
        if (!::cardHourly.isInitialized) return
        val p = getSharedPreferences("village_weather", MODE_PRIVATE)
        cardHourly.visibility = if (p.getBoolean("home_hourly", true)) View.VISIBLE else View.GONE
        cardDaily.visibility = if (p.getBoolean("home_daily", true)) View.VISIBLE else View.GONE
        cardFarm.visibility = if (p.getBoolean("home_farm", true)) View.VISIBLE else View.GONE
        gridDetails.visibility = if (p.getBoolean("home_details", true)) View.VISIBLE else View.GONE
        if (!p.getBoolean("home_facts", true)) cardWiki.visibility = View.GONE
    }

    private fun setupEdgeToEdge() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).isAppearanceLightStatusBars = false
        val content = findViewById<View>(R.id.contentRoot)
        val l = content.paddingLeft
        val t = content.paddingTop
        val r = content.paddingRight
        val b = content.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(content) { v, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            v.setPadding(l + bars.left, t + bars.top, r + bars.right, b + bars.bottom)
            insets
        }
    }

    private fun initViews() {
        etSearch = findViewById(R.id.etSearch)
        btnSearch = findViewById(R.id.btnSearch)
        tvLocationName = findViewById(R.id.tvLocationName)
        tvLocationHierarchy = findViewById(R.id.tvLocationHierarchy)
        tvTemp = findViewById(R.id.tvTemp)
        tvCondition = findViewById(R.id.tvCondition)
        tvTempRange = findViewById(R.id.tvTempRange)
        tvFeelsLike = findViewById(R.id.tvFeelsLike)
        tvHumidity = findViewById(R.id.tvHumidity)
        tvWind = findViewById(R.id.tvWind)
        tvRainChance = findViewById(R.id.tvRainChance)
        tvUvIndex = findViewById(R.id.tvUvIndex)
        tvAirQuality = findViewById(R.id.tvAirQuality)
        tvSunrise = findViewById(R.id.tvSunrise)
        tvSunset = findViewById(R.id.tvSunset)
        layoutHourlyContainer = findViewById(R.id.layoutHourlyContainer)
        layoutDailyContainer = findViewById(R.id.layoutDailyContainer)
        tvPopulation = findViewById(R.id.tvPopulation)
        cardWiki = findViewById(R.id.cardWiki)
        tvWikiTitle = findViewById(R.id.tvWikiTitle)
        tvWikiBody = findViewById(R.id.tvWikiBody)
        tvWikiSource = findViewById(R.id.tvWikiSource)
        progressBar = findViewById(R.id.progressBar)
        weatherBackgroundView = findViewById(R.id.weatherBackgroundView)
        catView = findViewById(R.id.catView)
        gridDetails = findViewById(R.id.gridDetails)
        cardHourly = findViewById(R.id.cardHourly)
        cardDaily = findViewById(R.id.cardDaily)
        scrollFavorites = findViewById(R.id.scrollFavorites)
        layoutFavorites = findViewById(R.id.layoutFavorites)
        btnFavorite = findViewById(R.id.btnFavorite)
        btnShare = findViewById(R.id.btnShare)
        btnRefresh = findViewById(R.id.btnRefresh)
        btnLang = findViewById(R.id.btnLang)
        btnMore = findViewById(R.id.btnMore)
        tvStatus = findViewById(R.id.tvStatus)
        tvRainSoon = findViewById(R.id.tvRainSoon)
        cardFarm = findViewById(R.id.cardFarm)
        layoutFarmContainer = findViewById(R.id.layoutFarmContainer)
        tvFarmTitle = findViewById(R.id.tvFarmTitle)
        tvHourlyTitle = findViewById(R.id.tvHourlyTitle)
        tvDailyTitle = findViewById(R.id.tvDailyTitle)
    }

    private fun setupListeners() {
        btnSearch.setOnClickListener {
            performSearch()
        }
        btnFavorite.setOnClickListener { toggleFavorite() }
        btnShare.setOnClickListener { shareWeather() }
        btnRefresh.setOnClickListener { refresh() }
        btnMore.setOnClickListener {
            val place = currentPlace
            if (place == null) {
                Toast.makeText(this, t("Choose a village first.", "पहले गाँव चुनें।"), Toast.LENGTH_SHORT).show()
            } else {
                startActivity(Intent(this, FeatureHubActivity::class.java).apply {
                    putExtra(FeatureHubActivity.EXTRA_NAME, place.name)
                    putExtra(FeatureHubActivity.EXTRA_LAT, place.lat)
                    putExtra(FeatureHubActivity.EXTRA_LON, place.lon)
                })
            }
        }
        btnLang.setOnClickListener {
            hindi = !hindi
            store.hindi = hindi
            getSharedPreferences("village_weather", MODE_PRIVATE).edit()
                .putString("language_code", if (hindi) "hi" else "en").apply()
            applyLanguage()
            renderFavorites()
            lastUi?.let { bindWeather(it, lastSavedAt, lastStatus, silent = true) }
        }

        etSearch.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                performSearch()
                true
            } else {
                false
            }
        }
    }

    private fun checkAndRequestPermissions() {
        val permissionsNeeded = mutableListOf<String>()

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            permissionsNeeded.add(Manifest.permission.ACCESS_FINE_LOCATION)
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            permissionsNeeded.add(Manifest.permission.ACCESS_COARSE_LOCATION)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                permissionsNeeded.add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        if (permissionsNeeded.isNotEmpty()) {
            ActivityCompat.requestPermissions(this, permissionsNeeded.toTypedArray(), PERMISSION_REQUEST_CODE)
        } else {
            getCurrentLocationWeather()
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == PERMISSION_REQUEST_CODE) {
            val hasLocation = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                    ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

            if (hasLocation) {
                getCurrentLocationWeather()
            } else {
                Toast.makeText(this, "Location permission denied. Search your village manually.", Toast.LENGTH_LONG).show()
            }
        }
    }

    // ------------------------------------------------- live location (GPS first, accuracy checked)

    private var locListener: LocationListener? = null
    private var bestFix: Location? = null
    private val locTimeout = Runnable { finishLocationFix() }

    private fun stopLocationUpdates() {
        mainHandler.removeCallbacks(locTimeout)
        try {
            locListener?.let { locationManager.removeUpdates(it) }
        } catch (e: Exception) {
            Log.w("MainActivity", "removeUpdates failed", e)
        }
        locListener = null
    }

    private fun finishLocationFix() {
        stopLocationUpdates()
        val fix = bestFix
        bestFix = null
        if (fix != null) {
            resolveLocationNameAndFetchWeather(fix.latitude, fix.longitude)
        } else {
            progressBar.visibility = View.GONE
            Toast.makeText(
                this,
                t("Could not get your location. Search your village.", "लोकेशन नहीं मिली। गाँव खोजें।"),
                Toast.LENGTH_LONG
            ).show()
        }
    }

    @SuppressLint("MissingPermission")
    private fun getCurrentLocationWeather() {
        locationManager = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        stopLocationUpdates()
        bestFix = null
        progressBar.visibility = View.VISIBLE

        try {
            val gpsOn = locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)
            val netOn = locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
            if (!gpsOn && !netOn) {
                progressBar.visibility = View.GONE
                Toast.makeText(
                    this,
                    t("Turn on location (GPS) or search your village.", "लोकेशन (GPS) चालू करें या गाँव खोजें।"),
                    Toast.LENGTH_LONG
                ).show()
                return
            }
            if (!gpsOn) {
                Toast.makeText(
                    this,
                    t("Turn on GPS for village-level accuracy.", "सही लोकेशन के लिए GPS चालू करें।"),
                    Toast.LENGTH_SHORT
                ).show()
            }

            // Only trust a cached fix if it is fresh (< 2 min) and reasonably precise (< 500 m).
            val now = System.currentTimeMillis()
            bestFix = listOf(
                LocationManager.GPS_PROVIDER,
                LocationManager.NETWORK_PROVIDER,
                LocationManager.PASSIVE_PROVIDER
            ).mapNotNull { prov ->
                try { locationManager.getLastKnownLocation(prov) } catch (e: Exception) { null }
            }.filter { now - it.time < 120_000L && it.hasAccuracy() && it.accuracy < 500f }
                .minByOrNull { it.accuracy }
            val seeded = bestFix
            if (seeded != null && seeded.accuracy <= 100f) {
                finishLocationFix()
                return
            }

            val listener = object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    val b = bestFix
                    val better = b == null || !b.hasAccuracy() ||
                            (location.hasAccuracy() && location.accuracy <= b.accuracy) ||
                            location.time - b.time > 30_000L
                    if (better) bestFix = location
                    // Wait until the fix is within ~100 m (GPS), then stop
                    if (location.hasAccuracy() && location.accuracy <= 100f) finishLocationFix()
                }

                override fun onProviderEnabled(provider: String) {}

                override fun onProviderDisabled(provider: String) {}

                @Deprecated("Deprecated in Java")
                override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
            }
            locListener = listener
            if (gpsOn) locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 0L, 0f, listener, Looper.getMainLooper())
            if (netOn) locationManager.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 0L, 0f, listener, Looper.getMainLooper())
            // Give GPS time to lock; if only network is on, don't make the user wait long.
            mainHandler.postDelayed(locTimeout, if (gpsOn) 20_000L else 6_000L)
        } catch (e: Exception) {
            progressBar.visibility = View.GONE
            Log.e("MainActivity", "Location error", e)
        }
    }

    override fun onDestroy() {
        stopLocationUpdates()
        mainHandler.removeCallbacksAndMessages(null)
        executor.shutdownNow()
        super.onDestroy()
    }

    /** GPS fix -> village name via Nominatim + Overpass + BigDataCloud, then Android Geocoder as fallback. */
    private fun resolveLocationNameAndFetchWeather(lat: Double, lon: Double) {
        val isHindi = hindi
        executor.execute {
            var place: Place? = try {
                GeoResolver.reverse(lat, lon, isHindi)
            } catch (e: Exception) {
                Log.e("MainActivity", "GeoResolver error", e)
                null
            }

            if (place == null) {
                var cityName = "Current Location"
                var hierarchy = "Lat: ${String.format(Locale.US, "%.4f", lat)}, Lon: ${String.format(Locale.US, "%.4f", lon)}"
                try {
                    val geocoder = Geocoder(this, Locale.getDefault())
                    @Suppress("DEPRECATION")
                    val addresses = geocoder.getFromLocation(lat, lon, 1)
                    if (!addresses.isNullOrEmpty()) {
                        val addr = addresses[0]
                        cityName = addr.subLocality ?: addr.locality ?: addr.featureName ?: addr.subAdminArea ?: "My Village"
                        val state = addr.adminArea ?: ""
                        val country = addr.countryName ?: ""
                        hierarchy = listOf(cityName, state, country).filter { it.isNotEmpty() }.joinToString(", ")
                    }
                } catch (e: Exception) {
                    Log.e("MainActivity", "Geocoder error", e)
                }
                place = Place(cityName, hierarchy, lat, lon, 0L)
            }

            val resolved: Place = place
            mainHandler.post { loadPlace(resolved) }
        }
    }

    /** Single entry point for showing a place: header, cache, network. Main thread. */
    private fun loadPlace(place: Place) {
        currentPlace = place
        store.setLastPlace(place)
        showPlace(place)
        progressBar.visibility = View.VISIBLE
        val id = ++requestSeq
        executor.execute { fetchWeatherData(place, id) }
        cardWiki.visibility = View.GONE
        executor.execute { fetchWikiInfo(place, id) }
    }

    /** History/facts for the selected place from Wikipedia - best-effort, never blocks weather. */
    private fun fetchWikiInfo(place: Place, id: Int) {
        val summary = try {
            GeoResolver.wikiSummary(place, hindi)
        } catch (e: Exception) {
            Log.e("MainActivity", "Wiki fetch error", e)
            null
        }
        mainHandler.post {
            if (id != requestSeq) return@post // a newer place replaced this one
            if (summary == null) {
                cardWiki.visibility = View.GONE
                return@post
            }
            tvWikiTitle.text = t("📜 History & Facts: ", "📜 इतिहास व तथ्य: ") + summary.title
            tvWikiBody.text = summary.extract
            tvWikiSource.text = if (summary.isEnglishFallback && hindi) {
                t("Source: Wikipedia (English - not yet on Hindi Wikipedia)", "स्रोत: विकिपीडिया (अंग्रेज़ी - हिन्दी विकिपीडिया पर उपलब्ध नहीं)")
            } else {
                t("Source: Wikipedia", "स्रोत: विकिपीडिया")
            }
            tvWikiSource.setOnClickListener {
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(summary.pageUrl)))
                } catch (e: Exception) {
                    Log.e("MainActivity", "Could not open Wikipedia link", e)
                }
            }
            cardWiki.visibility = if (getSharedPreferences("village_weather", MODE_PRIVATE).getBoolean("home_facts", true)) View.VISIBLE else View.GONE
            cardWiki.alpha = 0f
            cardWiki.translationY = 24f * resources.displayMetrics.density
            cardWiki.animate().alpha(1f).translationY(0f).setDuration(380L).start()
        }
    }

    private fun showPlace(p: Place) {
        tvLocationName.text = p.name
        tvLocationHierarchy.text = p.hierarchy
        showPopulation()
        updateFavButton()
    }

    private fun showPopulation() {
        val p = currentPlace
        tvPopulation.text = if (p != null && p.population > 0) {
            t("👥 Population: ", "👥 आबादी: ") + String.format(Locale.US, "%,d", p.population)
        } else {
            t("👥 Population: N/A", "👥 आबादी: उपलब्ध नहीं")
        }
    }

    /** Instantly show the last village from the offline copy, then let the network refresh it. */
    private fun showCachedOnLaunch() {
        val p = store.lastPlace() ?: return
        val c = store.loadForecast(p.lat, p.lon) ?: return
        try {
            currentPlace = p
            showPlace(p)
            bindWeather(parseWeather(c.json, c.aqi), c.savedAt, 1)
            loadPlace(p) // refresh that village right away; GPS may replace it a moment later
        } catch (e: Exception) {
            Log.e("MainActivity", "Cache error", e)
        }
    }

    private fun refresh() {
        val p = currentPlace
        if (p != null) loadPlace(p) else checkAndRequestPermissions()
    }

    private fun performSearch() {
        val query = etSearch.text.toString().trim()
        if (query.isEmpty()) {
            Toast.makeText(this, t("Please enter a village or city name", "गाँव या शहर का नाम लिखें"), Toast.LENGTH_SHORT).show()
            return
        }

        hideKeyboard()
        progressBar.visibility = View.VISIBLE

        executor.execute {
            try {
                val results = GeoResolver.search(query, hindi)
                mainHandler.post {
                    progressBar.visibility = View.GONE
                    when {
                        results.isEmpty() ->
                            Toast.makeText(this, t("Location not found: ", "जगह नहीं मिली: ") + query, Toast.LENGTH_SHORT).show()
                        results.size == 1 -> loadPlace(results[0])
                        else -> showPlacePicker(results)
                    }
                }
            } catch (e: Exception) {
                Log.e("MainActivity", "Search error", e)
                mainHandler.post {
                    progressBar.visibility = View.GONE
                    Toast.makeText(this, t("Search failed. Check your internet.", "खोज नहीं हो पाई। इंटरनेट जाँचें।"), Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun showPlacePicker(list: List<Place>) {
        val items = list.map { p ->
            p.hierarchy + (if (p.population > 0) "  (" + String.format(Locale.US, "%,d", p.population) + ")" else "")
        }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle(t("Which one?", "कौन सा?"))
            .setItems(items) { _, i -> loadPlace(list[i]) }
            .show()
    }

    // ------------------------------------------------- saved villages

    private fun updateFavButton() {
        val p = currentPlace
        val saved = p != null && store.favorites().any { it.sameAs(p) }
        btnFavorite.text = if (saved) t("★ Saved", "★ सेव्ड") else t("☆ Save", "☆ सेव")
    }

    private fun toggleFavorite() {
        val p = currentPlace
        if (p == null) {
            Toast.makeText(this, t("Load a village first", "पहले कोई गाँव चुनें"), Toast.LENGTH_SHORT).show()
            return
        }
        val list = store.favorites()
        val existing = list.firstOrNull { it.sameAs(p) }
        if (existing != null) {
            list.remove(existing)
        } else {
            if (list.size >= 12) list.removeAt(0)
            list.add(p)
        }
        store.saveFavorites(list)
        renderFavorites()
        updateFavButton()
    }

    private fun renderFavorites() {
        layoutFavorites.removeAllViews()
        val list = store.favorites()
        scrollFavorites.visibility = if (list.isEmpty()) View.GONE else View.VISIBLE
        list.forEach { p ->
            layoutFavorites.addView(TextView(this).apply {
                text = "📍 ${p.name}"
                setTextColor(Color.WHITE)
                textSize = 14f
                setPadding(dp(14), dp(8), dp(14), dp(8))
                background = ContextCompat.getDrawable(this@MainActivity, R.drawable.bg_chip)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = dp(8) }
                setOnClickListener { loadPlace(p) }
                setOnLongClickListener {
                    AlertDialog.Builder(this@MainActivity)
                        .setMessage(t("Remove ${p.name} from saved villages?", "${p.name} को सेव्ड गाँवों से हटाएँ?"))
                        .setPositiveButton(t("Remove", "हटाएँ")) { _, _ ->
                            val l = store.favorites()
                            l.removeAll { it.sameAs(p) }
                            store.saveFavorites(l)
                            renderFavorites()
                            updateFavButton()
                        }
                        .setNegativeButton(t("Cancel", "रद्द करें"), null)
                        .show()
                    true
                }
            })
        }
    }

    // ------------------------------------------------- share

    private fun shareWeather() {
        val u = lastUi
        val p = currentPlace
        if (u == null || p == null) {
            Toast.makeText(this, t("Load the weather first", "पहले मौसम लोड करें"), Toast.LENGTH_SHORT).show()
            return
        }
        val (desc, emoji) = describeWeather(u.code)
        val sb = StringBuilder()
        sb.append("$emoji ${p.name}: ${Math.round(u.temp)}°C, $desc\n")
        sb.append("${t("High", "अधिकतम")} ${Math.round(u.max)}° / ${t("Low", "न्यूनतम")} ${Math.round(u.min)}°\n")
        sb.append("🌧️ ${u.rainToday}%   💧 ${u.humidity}%   💨 ${Math.round(u.wind)} km/h\n")
        u.aqi?.let { sb.append("🌫️ AQI $it (${aqiLabel(it)})\n") }
        FarmAdvisor.advise(u.farm, hindi).firstOrNull { it.level >= 1 }?.let {
            sb.append("🌾 ${it.title}: ${it.body}\n")
        }
        sb.append("— Bharat Village Weather")
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, sb.toString())
        }
        startActivity(Intent.createChooser(send, t("Share weather", "मौसम शेयर करें")))
    }

    // ------------------------------------------------- language

    private fun t(en: String, hi: String): String = if (hindi) hi else en

    private fun applyLanguage() {
        etSearch.hint = t("Search Village/City (e.g. Rampur)...", "गाँव/शहर खोजें (जैसे रामपुर)...")
        btnSearch.text = t("Search", "खोजें")
        btnShare.text = t("↗ Share", "↗ शेयर")
        btnRefresh.text = t("⟳ Refresh", "⟳ रिफ्रेश")
        btnLang.text = if (hindi) "English" else "हिन्दी"
        btnMore.text = t("More", "और")
        tvHourlyTitle.text = t("Next 24 hours", "अगले 24 घंटे")
        tvDailyTitle.text = t("Next 16 days", "अगले 16 दिन")
        tvFarmTitle.text = t("🌾 Farm advice", "🌾 किसान सलाह")
        showPopulation()
        updateFavButton()
        // the Wikipedia article itself differs by language, so re-fetch for the new one
        currentPlace?.let { p -> executor.execute { fetchWikiInfo(p, requestSeq) } }
    }

    // Runs on the background executor thread (blocking network calls).
    private fun fetchWeatherData(place: Place, id: Int) {
        try {
            val forecastUrl = "https://api.open-meteo.com/v1/forecast" +
                    "?latitude=${String.format(Locale.US, "%.4f", place.lat)}" +
                    "&longitude=${String.format(Locale.US, "%.4f", place.lon)}" +
                    "&current=temperature_2m,relative_humidity_2m,apparent_temperature,is_day,weather_code,wind_speed_10m,wind_direction_10m,cloud_cover,precipitation" +
                    "&hourly=temperature_2m,weather_code,precipitation_probability,wind_speed_10m,soil_moisture_0_to_1cm" +
                    "&daily=weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset,uv_index_max,precipitation_probability_max,precipitation_sum,wind_speed_10m_max,et0_fao_evapotranspiration" +
                    "&timezone=auto&forecast_days=16"
            val forecastJson = httpGet(forecastUrl)

            // Air quality is optional: don't fail the whole screen if it errors
            var aqi: Int? = null
            try {
                val aqUrl = "https://air-quality-api.open-meteo.com/v1/air-quality" +
                        "?latitude=${String.format(Locale.US, "%.4f", place.lat)}" +
                        "&longitude=${String.format(Locale.US, "%.4f", place.lon)}&current=us_aqi"
                val aq = JSONObject(httpGet(aqUrl)).getJSONObject("current")
                if (!aq.isNull("us_aqi")) aqi = aq.getInt("us_aqi")
            } catch (e: Exception) {
                Log.e("MainActivity", "AQI error", e)
            }

            val ui = parseWeather(forecastJson, aqi)
            store.saveForecast(place, forecastJson, aqi)
            VillageWeatherWidget.refresh(this)

            mainHandler.post {
                if (id != requestSeq) return@post // a newer request replaced this one
                lastFetchMs = System.currentTimeMillis()
                bindWeather(ui, lastFetchMs, 0)
                notifyAlerts(place, ui)
            }
        } catch (e: Exception) {
            Log.e("MainActivity", "Weather error", e)
            val cached = store.loadForecast(place.lat, place.lon)
            mainHandler.post {
                if (id != requestSeq) return@post
                progressBar.visibility = View.GONE
                if (cached != null) {
                    try {
                        bindWeather(parseWeather(cached.json, cached.aqi), cached.savedAt, 2)
                    } catch (x: Exception) {
                        Log.e("MainActivity", "Cache parse error", x)
                    }
                } else {
                    Toast.makeText(
                        this,
                        t("Could not load weather. Check your internet.", "मौसम लोड नहीं हुआ। इंटरनेट जाँचें।"),
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    private fun parseWeather(json: String, aqi: Int?): WeatherUi {
        val root = JSONObject(json)
        val current = root.getJSONObject("current")
        val hourly = root.getJSONObject("hourly")
        val daily = root.getJSONObject("daily")

        val nowTime = current.getString("time") // e.g. 2026-11-26T09:15
        val sunrise = daily.getJSONArray("sunrise").getString(0).substringAfter("T")
        val sunset = daily.getJSONArray("sunset").getString(0).substringAfter("T")

        // Next 24 hours starting from the current hour
        val hTimes = hourly.getJSONArray("time")
        val hTemps = hourly.getJSONArray("temperature_2m")
        val hCodes = hourly.getJSONArray("weather_code")
        val hRain = hourly.getJSONArray("precipitation_probability")
        val hWind = hourly.optJSONArray("wind_speed_10m")
        val hSoil = hourly.optJSONArray("soil_moisture_0_to_1cm")
        val currentHour = nowTime.substring(0, 13) + ":00"
        var startIdx = 0
        for (i in 0 until hTimes.length()) {
            if (hTimes.getString(i) >= currentHour) {
                startIdx = i
                break
            }
        }
        val endIdx = minOf(startIdx + 24, hTimes.length())
        val hours = ArrayList<HourUi>()
        val hh = ArrayList<Int>()
        val hw = ArrayList<Double>()
        val hp = ArrayList<Int>()
        for (i in startIdx until endIdx) {
            hours.add(
                HourUi(
                    hTimes.getString(i).substringAfter("T"),
                    hCodes.getInt(i),
                    Math.round(hTemps.getDouble(i)).toInt(),
                    hRain.optInt(i, 0)
                )
            )
            hh.add(hTimes.getString(i).substring(11, 13).toInt())
            hw.add(hWind?.optDouble(i, 10.0) ?: 10.0)
            hp.add(hRain.optInt(i, 0))
        }
        val soil = hSoil?.optDouble(startIdx, Double.NaN) ?: Double.NaN

        val dTimes = daily.getJSONArray("time")
        val n = dTimes.length()
        val dCodes = daily.getJSONArray("weather_code")
        val dMax = daily.getJSONArray("temperature_2m_max")
        val dMin = daily.getJSONArray("temperature_2m_min")
        val dRain = daily.getJSONArray("precipitation_probability_max")
        val dMm = daily.optJSONArray("precipitation_sum")
        val dWindMax = daily.optJSONArray("wind_speed_10m_max")
        val dEt0 = daily.optJSONArray("et0_fao_evapotranspiration")

        val days = ArrayList<DayUi>()
        for (i in 0 until n) {
            days.add(DayUi(i, dTimes.getString(i), dCodes.getInt(i), dMin.getDouble(i), dMax.getDouble(i), dRain.optInt(i, 0)))
        }

        val farm = FarmInput(
            dayMax = DoubleArray(n) { dMax.getDouble(it) },
            dayMin = DoubleArray(n) { dMin.getDouble(it) },
            dayRainProb = IntArray(n) { dRain.optInt(it, 0) },
            dayRainMm = DoubleArray(n) { dMm?.optDouble(it, 0.0) ?: 0.0 },
            dayWindMax = DoubleArray(n) { dWindMax?.optDouble(it, 0.0) ?: 0.0 },
            dayEt0 = DoubleArray(n) { dEt0?.optDouble(it, Double.NaN) ?: Double.NaN },
            dayCode = IntArray(n) { dCodes.getInt(it) },
            hourHour = hh.toIntArray(),
            hourWind = hw.toDoubleArray(),
            hourRainProb = hp.toIntArray(),
            soilMoisture = soil
        )

        val nowMin = minutesOf(nowTime.substringAfter("T"))
        val sunriseMin = minutesOf(sunrise)
        val sunsetMin = minutesOf(sunset)
        val twilight = Math.abs(nowMin - sunriseMin) <= 50 || Math.abs(nowMin - sunsetMin) <= 50

        return WeatherUi(
            temp = current.getDouble("temperature_2m"),
            feels = current.getDouble("apparent_temperature"),
            humidity = current.getInt("relative_humidity_2m"),
            wind = current.getDouble("wind_speed_10m"),
            windDir = current.optInt("wind_direction_10m", -1),
            cloudCover = current.optInt("cloud_cover", -1),
            precipMm = current.optDouble("precipitation", -1.0),
            code = current.getInt("weather_code"),
            isDay = current.optInt("is_day", 1) == 1,
            twilight = twilight,
            max = dMax.getDouble(0),
            min = dMin.getDouble(0),
            rainToday = dRain.optInt(0, 0),
            uv = daily.getJSONArray("uv_index_max").optDouble(0, 0.0),
            sunrise = sunrise,
            sunset = sunset,
            sunriseMin = sunriseMin,
            sunsetMin = sunsetMin,
            nowMin = nowMin,
            aqi = aqi,
            nowDate = nowTime.substring(0, 10),
            hours = hours,
            days = days,
            farm = farm
        )
    }

    /** At most one notification per kind, per village, per day. */
    private fun notifyAlerts(place: Place, u: WeatherUi) {
        fun fire(kind: String, title: String, msg: String) {
            val key = kind + "_" + place.name
            if (store.alertShown(key, u.nowDate)) return
            store.markAlert(key, u.nowDate)
            showAlertNotification(2000 + (kind.hashCode() and 0xFF), title, msg)
        }

        val rainSoon = (1 until minOf(u.hours.size, 7)).firstOrNull { u.hours[it].rain >= 70 }
        if (rainSoon != null) {
            fire(
                "rain",
                t("Rain soon in ${place.name}", "${place.name} में जल्द बारिश"),
                t("Rain is likely in about $rainSoon hour(s). Cover crops and bring things inside.",
                    "करीब $rainSoon घंटे में बारिश के आसार हैं। फसल ढकें और सामान अंदर रखें।")
            )
        } else if (u.rainToday >= 70) {
            fire(
                "rain",
                t("Rain likely in ${place.name}", "${place.name} में बारिश के आसार"),
                t("Chance of rain today: ${u.rainToday}%. Carry an umbrella.", "आज बारिश की संभावना ${u.rainToday}% है। छाता साथ रखें।")
            )
        }
        if (u.max >= 42) {
            fire(
                "heat",
                t("Heat alert for ${place.name}", "${place.name} में लू का अलर्ट"),
                t("High of ${Math.round(u.max)}°C expected today. Stay hydrated and avoid noon sun.",
                    "आज अधिकतम ${Math.round(u.max)}°C रहेगा। पानी पीते रहें और दोपहर की धूप से बचें।")
            )
        }
        if (u.farm.dayMin.isNotEmpty() && u.farm.dayMin[0] <= 4.0) {
            fire(
                "frost",
                t("Frost risk in ${place.name}", "${place.name} में पाले का ख़तरा"),
                t("Tonight's low is ${Math.round(u.farm.dayMin[0])}°C. Cover young plants.",
                    "आज रात न्यूनतम ${Math.round(u.farm.dayMin[0])}°C रहेगा। छोटे पौधे ढकें।")
            )
        }
        if (u.code >= 95 || u.hours.take(12).any { it.code >= 95 }) {
            fire(
                "storm",
                t("Thunderstorm warning", "आँधी-तूफ़ान की चेतावनी"),
                t("Storms expected near ${place.name}. Stay indoors and keep animals safe.",
                    "${place.name} के पास तूफ़ान के आसार हैं। घर के अंदर रहें और पशुओं को सुरक्षित रखें।")
            )
        }
        val a = u.aqi
        if (a != null && a >= 200) {
            fire(
                "aqi",
                t("Poor air quality", "ख़राब हवा"),
                t("AQI is $a. Avoid outdoor work and wear a mask.", "AQI $a है। बाहर का काम टालें और मास्क पहनें।")
            )
        }
        if (u.uv >= 11) {
            fire(
                "uv",
                t("Extreme UV today", "आज UV बहुत तेज़"),
                t("Cover up and avoid the sun from 11 AM to 3 PM.", "ढककर निकलें और सुबह 11 से दोपहर 3 बजे तक धूप से बचें।")
            )
        }
    }

    // ------------------------------------------------------------------ UI

    /**
     * status: 0 = fresh from the network, 1 = saved copy shown while refreshing, 2 = offline.
     * silent: re-render only (language switch): no sky/cat changes.
     */
    private fun bindWeather(u: WeatherUi, savedAt: Long, status: Int, silent: Boolean = false) {
        lastUi = u
        lastSavedAt = savedAt
        lastStatus = status

        val (desc, emoji) = describeWeather(u.code)
        val advice = FarmAdvisor.advise(u.farm, hindi)

        if (!silent) {
            weatherBackgroundView.setWeather(
                weatherCode = u.code,
                isDay = u.isDay,
                twilight = u.twilight,
                windKmh = u.wind.toFloat(),
                windDirDeg = if (u.windDir >= 0) u.windDir.toFloat() else -1f,
                cloudCoverPct = u.cloudCover,
                precipMm = u.precipMm.toFloat(),
                sunriseMin = u.sunriseMin,
                sunsetMin = u.sunsetMin,
                nowMin = u.nowMin
            )
            catView.setWeather(u.code, u.isDay, u.temp)
            catView.setContext(u.temp, u.feels, u.humidity, u.wind, u.rainToday, u.uv, u.aqi)
            catView.setExtraLines(advice.map { it.cat })
            val aqiNow = u.aqi
            when {
                status == 2 -> catView.say("Internet nahi mil raha, purana mausam dikha rahi hoon \uD83D\uDCF6", 4200L)
                status == 1 -> Unit
                aqiNow != null && aqiNow >= 151 -> catView.say("Hawa kharab hai, mask lagao \uD83D\uDE37", 4200L)
                else -> catView.greet()
            }
        }

        // status line + rain-soon banner
        tvStatus.text = when (status) {
            0 -> t("Updated just now", "अभी अपडेट हुआ")
            1 -> t("Showing saved data from ${ago(savedAt)}, refreshing…", "${ago(savedAt)} का सेव डेटा, रिफ्रेश हो रहा है…")
            else -> t("Offline. Showing saved data from ${ago(savedAt)}", "ऑफ़लाइन। ${ago(savedAt)} का सेव डेटा दिख रहा है")
        }
        tvStatus.setTextColor(if (status == 2) 0xFFFFC107.toInt() else 0xB3FFFFFF.toInt())
        val soon = rainSoonText(u)
        tvRainSoon.text = soon ?: ""
        tvRainSoon.visibility = if (soon != null) View.VISIBLE else View.GONE

        animateTemp(Math.round(u.temp).toInt())
        tvCondition.text = "$emoji  $desc"
        tvTempRange.text = t("High ", "अधिकतम ") + "${Math.round(u.max)}°   " + t("Low ", "न्यूनतम ") + "${Math.round(u.min)}°"

        setTile(tvFeelsLike, t("🌡️  Feels like", "🌡️  महसूस"), "${Math.round(u.feels)}°C")
        setTile(tvHumidity, t("💧  Humidity", "💧  नमी"), "${u.humidity}%")
        setTile(tvWind, t("💨  Wind", "💨  हवा"), "${Math.round(u.wind)} km/h", compass(u.windDir))
        setTile(tvRainChance, t("🌧️  Rain chance", "🌧️  बारिश की संभावना"), "${u.rainToday}%", rainWord(u.rainToday))
        setTile(tvUvIndex, t("☀️  UV index", "☀️  UV इंडेक्स"), String.format(Locale.US, "%.1f", u.uv), uvLabel(u.uv), uvColor(u.uv))
        val aqiVal = u.aqi
        if (aqiVal != null) {
            setTile(tvAirQuality, t("🌫️  Air quality", "🌫️  हवा की गुणवत्ता"), "$aqiVal", aqiLabel(aqiVal), aqiColor(aqiVal))
        } else {
            setTile(tvAirQuality, t("🌫️  Air quality", "🌫️  हवा की गुणवत्ता"), "N/A", t("No data", "डेटा नहीं"))
        }
        setTile(tvSunrise, t("🌅  Sunrise", "🌅  सूर्योदय"), to12(u.sunrise, true))
        setTile(tvSunset, t("🌇  Sunset", "🌇  सूर्यास्त"), to12(u.sunset, true))

        // farm advice
        layoutFarmContainer.removeAllViews()
        advice.forEach { layoutFarmContainer.addView(buildAdviceRow(it)) }
        cardFarm.visibility = if (advice.isEmpty()) View.GONE else View.VISIBLE

        // hourly chips
        layoutHourlyContainer.removeAllViews()
        u.hours.forEachIndexed { i, h -> layoutHourlyContainer.addView(buildHourChip(h, i == 0)) }

        // 7-day rows with a min..max bar scaled to the week's range
        layoutDailyContainer.removeAllViews()
        val weekMin = u.days.minOf { it.min }
        val weekMax = u.days.maxOf { it.max }
        u.days.forEach { layoutDailyContainer.addView(buildDayRow(it, weekMin, weekMax)) }

        progressBar.visibility = if (status == 1) View.VISIBLE else View.GONE
        if (firstBind) {
            firstBind = false
            playEntrance()
        }
        updateFavButton()
    }

    private fun rainSoonText(u: WeatherUi): String? {
        val raining = u.code in 51..67 || u.code in 80..82 || u.code >= 95
        if (raining) return t("🌧️ It is raining or storming now. Take care.", "🌧️ अभी बारिश या तूफ़ान है। सावधान रहें।")
        val limit = minOf(u.hours.size, 13)
        for (i in 1 until limit) {
            if (u.hours[i].rain >= 60) {
                val at = to12(u.hours[i].time, false)
                return t(
                    "🌧️ Rain likely in about $i hour${if (i > 1) "s" else ""} ($at, ${u.hours[i].rain}%).",
                    "🌧️ करीब $i घंटे में बारिश के आसार ($at, ${u.hours[i].rain}%)।"
                )
            }
        }
        return null
    }

    private fun buildAdviceRow(a: Advice): View {
        val accent = when (a.level) {
            2 -> 0xFFFF7A7A
            1 -> 0xFFFFE066
            else -> 0xFF7BE495
        }.toInt()
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        }
        row.addView(View(this).apply {
            setBackgroundColor(accent)
            layoutParams = LinearLayout.LayoutParams(dp(4), LinearLayout.LayoutParams.MATCH_PARENT)
        })
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        col.addView(TextView(this).apply {
            text = "${a.emoji}  ${a.title}"
            setTextColor(Color.WHITE)
            textSize = 15f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        })
        col.addView(TextView(this).apply {
            text = a.body
            setTextColor(0xE6FFFFFF.toInt())
            textSize = 13.5f
            setPadding(0, dp(2), 0, 0)
        })
        row.addView(col)
        return row
    }

    private fun compass(deg: Int): String? {
        if (deg < 0) return null
        val en = arrayOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
        val hiNames = arrayOf("उत्तर", "उ-पूर्व", "पूर्व", "द-पूर्व", "दक्षिण", "द-पश्चिम", "पश्चिम", "उ-पश्चिम")
        val i = ((deg + 22.5) / 45.0).toInt() % 8
        return if (hindi) hiNames[i] else en[i]
    }

    private fun rainWord(p: Int): String = when {
        p >= 70 -> t("Likely", "आसार ज़्यादा")
        p >= 40 -> t("Possible", "संभव")
        p >= 15 -> t("Slight", "हल्की")
        else -> t("Unlikely", "कम")
    }

    private fun ago(ms: Long): String {
        if (ms <= 0L) return ""
        val m = ((System.currentTimeMillis() - ms) / 60000L).coerceAtLeast(0L)
        return when {
            m < 1L -> t("just now", "अभी")
            m < 60L -> t("$m min ago", "$m मिनट पहले")
            m < 1440L -> t("${m / 60} h ago", "${m / 60} घंटे पहले")
            else -> t("${m / 1440} days ago", "${m / 1440} दिन पहले")
        }
    }

    private fun dayLabel(d: DayUi): String = when (d.index) {
        0 -> t("Today", "आज")
        1 -> t("Tomorrow", "कल")
        else -> try {
            val parsed = java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(d.date)!!
            java.text.SimpleDateFormat("EEE", if (hindi) Locale("hi") else Locale.getDefault()).format(parsed)
        } catch (e: Exception) {
            d.date
        }
    }

    /** One orchestrated reveal on first load: panels rise in sequence. */
    private fun playEntrance() {
        val order = listOf<View>(tvTemp, tvCondition, tvTempRange, gridDetails, cardFarm, cardHourly, cardDaily, tvPopulation)
        // cardWiki isn't included here - it fetches asynchronously and plays its own
        // fade/rise-in once the Wikipedia summary actually arrives (see fetchWikiInfo)
        val rise = 36 * resources.displayMetrics.density
        order.forEachIndexed { i, v ->
            v.alpha = 0f
            v.translationY = rise
            v.animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay(80L * i)
                .setDuration(480L)
                .setInterpolator(DecelerateInterpolator(1.6f))
                .start()
        }
    }

    private fun animateTemp(target: Int) {
        val startValue = shownTemp ?: (target - 8)
        shownTemp = target
        tempAnimator?.cancel()
        tempAnimator = ValueAnimator.ofInt(startValue, target).apply {
            duration = 800L
            interpolator = DecelerateInterpolator()
            addUpdateListener { setTempText(it.animatedValue as Int) }
            start()
        }
    }

    private fun setTempText(v: Int) {
        val sp = SpannableString("$v°C")
        sp.setSpan(RelativeSizeSpan(0.38f), sp.length - 2, sp.length, 0)
        tvTemp.text = sp
    }

    private fun setTile(tv: TextView, label: String, value: String, sub: String? = null, valueColor: Int = Color.WHITE) {
        val sb = SpannableStringBuilder()
        sb.append(label)
        sb.setSpan(RelativeSizeSpan(0.82f), 0, sb.length, 0)
        sb.setSpan(ForegroundColorSpan(0xCCFFFFFF.toInt()), 0, sb.length, 0)
        sb.append("\n")
        val vs = sb.length
        sb.append(value)
        sb.setSpan(RelativeSizeSpan(1.3f), vs, sb.length, 0)
        sb.setSpan(StyleSpan(Typeface.BOLD), vs, sb.length, 0)
        sb.setSpan(ForegroundColorSpan(valueColor), vs, sb.length, 0)
        if (sub != null) {
            sb.append("\n")
            val ss = sb.length
            sb.append(sub)
            sb.setSpan(RelativeSizeSpan(0.82f), ss, sb.length, 0)
            sb.setSpan(ForegroundColorSpan(valueColor), ss, sb.length, 0)
        }
        tv.text = sb
    }

    private fun buildHourChip(h: HourUi, isNow: Boolean): TextView {
        val (_, emoji) = describeWeather(h.code)
        val sb = SpannableStringBuilder()
        sb.append(if (isNow) "Now" else to12(h.time, false))
        sb.setSpan(RelativeSizeSpan(0.85f), 0, sb.length, 0)
        sb.setSpan(ForegroundColorSpan(0xCCFFFFFF.toInt()), 0, sb.length, 0)
        sb.append("\n")
        var st = sb.length
        sb.append(emoji)
        sb.setSpan(RelativeSizeSpan(1.7f), st, sb.length, 0)
        sb.append("\n")
        st = sb.length
        sb.append("${h.temp}°")
        sb.setSpan(StyleSpan(Typeface.BOLD), st, sb.length, 0)
        sb.setSpan(RelativeSizeSpan(1.15f), st, sb.length, 0)
        sb.append("\n")
        st = sb.length
        sb.append(if (h.rain >= 20) "💧${h.rain}%" else "\u00A0")
        sb.setSpan(RelativeSizeSpan(0.78f), st, sb.length, 0)
        sb.setSpan(ForegroundColorSpan(0xFF9ADFFF.toInt()), st, sb.length, 0)

        return TextView(this).apply {
            text = sb
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            textSize = 14f
            minWidth = dp(66)
            setPadding(dp(12), dp(12), dp(12), dp(10))
            background = ContextCompat.getDrawable(this@MainActivity, if (isNow) R.drawable.bg_chip_now else R.drawable.bg_chip)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { marginEnd = dp(8) }
        }
    }

    private fun buildDayRow(d: DayUi, weekMin: Double, weekMax: Double): View {
        val (_, emoji) = describeWeather(d.code)
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(9), 0, dp(9))
        }
        row.addView(TextView(this).apply {
            text = dayLabel(d)
            setTextColor(Color.WHITE)
            textSize = 15f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            layoutParams = LinearLayout.LayoutParams(dp(80), LinearLayout.LayoutParams.WRAP_CONTENT)
        })
        row.addView(TextView(this).apply {
            val sb = SpannableStringBuilder(emoji)
            sb.setSpan(RelativeSizeSpan(1.3f), 0, sb.length, 0)
            if (d.rain >= 30) {
                sb.append("\n")
                val st = sb.length
                sb.append("${d.rain}%")
                sb.setSpan(RelativeSizeSpan(0.62f), st, sb.length, 0)
                sb.setSpan(ForegroundColorSpan(0xFF9ADFFF.toInt()), st, sb.length, 0)
            }
            text = sb
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(dp(44), LinearLayout.LayoutParams.WRAP_CONTENT)
        })
        row.addView(TextView(this).apply {
            text = "${Math.round(d.min)}°"
            setTextColor(0xB3FFFFFF.toInt())
            textSize = 15f
            gravity = Gravity.END
            layoutParams = LinearLayout.LayoutParams(dp(34), LinearLayout.LayoutParams.WRAP_CONTENT)
        })
        row.addView(TempRangeBarView(this).apply {
            setRange(d.min, d.max, weekMin, weekMax)
            layoutParams = LinearLayout.LayoutParams(0, dp(20), 1f).apply {
                marginStart = dp(10)
                marginEnd = dp(10)
            }
        })
        row.addView(TextView(this).apply {
            text = "${Math.round(d.max)}°"
            setTextColor(Color.WHITE)
            textSize = 15f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(dp(34), LinearLayout.LayoutParams.WRAP_CONTENT)
        })
        return row
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun minutesOf(hhmm: String): Int = hhmm.substring(0, 2).toInt() * 60 + hhmm.substring(3, 5).toInt()

    private fun to12(hhmm: String, withMinutes: Boolean): String {
        val h = hhmm.substring(0, 2).toInt()
        val m = hhmm.substring(3, 5)
        val ap = if (h >= 12) "PM" else "AM"
        val h12 = if (h % 12 == 0) 12 else h % 12
        return if (withMinutes) "$h12:$m $ap" else "$h12 $ap"
    }

    private fun aqiColor(aqi: Int): Int = when {
        aqi <= 50 -> 0xFF7BE495
        aqi <= 100 -> 0xFFFFE066
        aqi <= 150 -> 0xFFFFB366
        aqi <= 200 -> 0xFFFF7A7A
        aqi <= 300 -> 0xFFD88CFF
        else -> 0xFFFF5C8A
    }.toInt()

    private fun uvColor(uv: Double): Int = when {
        uv < 3 -> 0xFF7BE495
        uv < 6 -> 0xFFFFE066
        uv < 8 -> 0xFFFFB366
        uv < 11 -> 0xFFFF7A7A
        else -> 0xFFD88CFF
    }.toInt()

    private fun httpGet(urlString: String): String {
        val conn = URL(urlString).openConnection() as HttpURLConnection
        conn.requestMethod = "GET"
        conn.connectTimeout = 15000
        conn.readTimeout = 15000
        try {
            if (conn.responseCode != HttpURLConnection.HTTP_OK) {
                throw Exception("HTTP ${conn.responseCode}")
            }
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun describeWeather(code: Int): Pair<String, String> {
        val (en, emoji) = describeEn(code)
        return if (hindi) hiDesc(code) to emoji else en to emoji
    }

    private fun hiDesc(code: Int): String = when (code) {
        0 -> "साफ़ आसमान"
        1 -> "अधिकतर साफ़"
        2 -> "आंशिक बादल"
        3 -> "घने बादल"
        45, 48 -> "कोहरा"
        51, 53, 55 -> "बूंदाबांदी"
        56, 57 -> "ठंडी बूंदाबांदी"
        61, 63, 65 -> "बारिश"
        66, 67 -> "ठंडी बारिश"
        71, 73, 75, 77 -> "बर्फबारी"
        80, 81, 82 -> "बौछारें"
        85, 86 -> "बर्फ की बौछारें"
        95 -> "आँधी-तूफ़ान"
        96, 99 -> "ओलावृष्टि के साथ तूफ़ान"
        else -> "अज्ञात"
    }

    private fun describeEn(code: Int): Pair<String, String> = when (code) {
        0 -> "Clear sky" to "☀️"
        1 -> "Mainly clear" to "🌤️"
        2 -> "Partly cloudy" to "⛅"
        3 -> "Overcast" to "☁️"
        45, 48 -> "Fog" to "🌫️"
        51, 53, 55 -> "Drizzle" to "🌦️"
        56, 57 -> "Freezing drizzle" to "🌧️"
        61, 63, 65 -> "Rain" to "🌧️"
        66, 67 -> "Freezing rain" to "🌧️"
        71, 73, 75, 77 -> "Snow" to "❄️"
        80, 81, 82 -> "Rain showers" to "🌦️"
        85, 86 -> "Snow showers" to "🌨️"
        95 -> "Thunderstorm" to "⛈️"
        96, 99 -> "Thunderstorm with hail" to "⛈️"
        else -> "Unknown" to "🌡️"
    }

    private fun aqiLabel(aqi: Int): String {
        if (!hindi) return aqiLabelEn(aqi)
        return when {
            aqi <= 50 -> "अच्छी"
            aqi <= 100 -> "सामान्य"
            aqi <= 150 -> "संवेदनशील के लिए हानिकारक"
            aqi <= 200 -> "हानिकारक"
            aqi <= 300 -> "बहुत हानिकारक"
            else -> "ख़तरनाक"
        }
    }

    private fun aqiLabelEn(aqi: Int): String = when {
        aqi <= 50 -> "Good"
        aqi <= 100 -> "Moderate"
        aqi <= 150 -> "Unhealthy for sensitive"
        aqi <= 200 -> "Unhealthy"
        aqi <= 300 -> "Very unhealthy"
        else -> "Hazardous"
    }

    private fun uvLabel(uv: Double): String {
        if (!hindi) return uvLabelEn(uv)
        return when {
            uv < 3 -> "कम"
            uv < 6 -> "सामान्य"
            uv < 8 -> "ज़्यादा"
            uv < 11 -> "बहुत ज़्यादा"
            else -> "अत्यधिक"
        }
    }

    private fun uvLabelEn(uv: Double): String = when {
        uv < 3 -> "Low"
        uv < 6 -> "Moderate"
        uv < 8 -> "High"
        uv < 11 -> "Very high"
        else -> "Extreme"
    }

    @SuppressLint("MissingPermission")
    private fun showAlertNotification(id: Int, title: String, message: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        androidx.core.app.NotificationManagerCompat.from(this).notify(id, notification)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Weather Alerts",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Rain and heat alerts for your village"
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun hideKeyboard() {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        currentFocus?.let { imm.hideSoftInputFromWindow(it.windowToken, 0) }
    }
}


private data class HourUi(val time: String, val code: Int, val temp: Int, val rain: Int)

private data class DayUi(
    val index: Int,
    val date: String,
    val code: Int,
    val min: Double,
    val max: Double,
    val rain: Int
)

private data class WeatherUi(
    val temp: Double,
    val feels: Double,
    val humidity: Int,
    val wind: Double,
    val windDir: Int,
    val cloudCover: Int,
    val precipMm: Double,
    val code: Int,
    val isDay: Boolean,
    val twilight: Boolean,
    val max: Double,
    val min: Double,
    val rainToday: Int,
    val uv: Double,
    val sunrise: String,
    val sunset: String,
    val sunriseMin: Int,
    val sunsetMin: Int,
    val nowMin: Int,
    val aqi: Int?,
    val nowDate: String,
    val hours: List<HourUi>,
    val days: List<DayUi>,
    val farm: FarmInput
)
