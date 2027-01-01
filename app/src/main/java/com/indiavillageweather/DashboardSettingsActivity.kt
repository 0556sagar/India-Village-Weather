package com.example.indiavillageweather

import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

/** Local-only dashboard personalization. No account, tracking or paid backend required. */
class DashboardSettingsActivity : AppCompatActivity() {
    private val prefs by lazy { getSharedPreferences("village_weather", MODE_PRIVATE) }
    private lateinit var content: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(7, 18, 32))
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(22), dp(22), dp(16))
            background = gradient("#142D48", "#203B59", 24)
        }
        header.addView(TextView(this).apply {
            text = "Make it yours"
            textSize = 27f
            setTextColor(Color.WHITE)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        })
        header.addView(TextView(this).apply {
            text = "Personalize your village weather dashboard"
            textSize = 13f
            setTextColor(0xFFB8CCDF.toInt())
            setPadding(0, dp(5), 0, 0)
        })
        root.addView(header, LinearLayout.LayoutParams(-1, -2).apply {
            setMargins(dp(16), dp(16), dp(16), dp(8))
        })
        val scroll = ScrollView(this).apply { clipToPadding = false }
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(28))
        }
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)

        addSection("01  •  Colour themes", "16 distinct accent palettes")
        DashboardOptions.themes.chunked(2).forEach { pair ->
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            pair.forEach { theme ->
                val selected = prefs.getString("ui_theme", "aurora") == theme.id
                val tile = TextView(this).apply {
                    text = (if (selected) "✓  " else "") + theme.name
                    textSize = 14f
                    gravity = Gravity.CENTER_VERTICAL
                    setTextColor(Color.WHITE)
                    setPadding(dp(14), dp(16), dp(8), dp(16))
                    background = gradient(theme.primary, theme.accent, 18)
                    isClickable = true
                    isFocusable = true
                    setOnClickListener {
                        prefs.edit().putString("ui_theme", theme.id).apply()
                        recreate()
                    }
                }
                row.addView(tile, LinearLayout.LayoutParams(0, dp(58), 1f).apply {
                    setMargins(dp(4), dp(4), dp(4), dp(4))
                })
            }
            if (pair.size == 1) row.addView(View(this), LinearLayout.LayoutParams(0, dp(58), 1f))
            content.addView(row)
        }

        addSection("02  •  Appearance", "Auto follows your Android system appearance")
        addChoiceRow(listOf("auto" to "Auto", "light" to "Light", "dark" to "Dark"),
            prefs.getString("appearance_mode", "auto") ?: "auto") { value ->
            prefs.edit().putString("appearance_mode", value).apply()
            recreate()
        }

        addSection("03  •  Preferred language",
            "Hindi and English are currently translated in the main dashboard. Other language choices are saved for upcoming translation packs.")
        DashboardOptions.languages.chunked(3).forEach { group ->
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            group.forEach { option ->
                val selected = prefs.getString("language_code", "en") == option.code
                val button = Button(this).apply {
                    text = (if (selected) "✓ " else "") + option.label
                    textSize = 11f
                    isAllCaps = false
                    setTextColor(Color.WHITE)
                    background = gradient(if (selected) "#2563EB" else "#1A314B",
                        if (selected) "#0EA5E9" else "#29435E", 14)
                    setOnClickListener {
                        prefs.edit().putString("language_code", option.code)
                            .putBoolean("hindi", option.code == "hi").apply()
                        recreate()
                    }
                }
                row.addView(button, LinearLayout.LayoutParams(0, dp(48), 1f).apply {
                    setMargins(dp(3), dp(3), dp(3), dp(3))
                })
            }
            repeat(3 - group.size) { row.addView(View(this), LinearLayout.LayoutParams(0, dp(48), 1f)) }
            content.addView(row)
        }

        addSection("04  •  Home screen cards", "Choose which sections stay visible")
        addToggle("home_details", "Live conditions & air quality")
        addToggle("home_hourly", "Hourly forecast")
        addToggle("home_daily", "16-day forecast")
        addToggle("home_farm", "Farm advice")
        addToggle("home_facts", "Village history & facts")

        val reset = Button(this).apply {
            text = "Reset dashboard preferences"
            isAllCaps = false
            setTextColor(Color.WHITE)
            background = gradient("#334155", "#475569", 16)
            setOnClickListener {
                prefs.edit().remove("ui_theme").remove("appearance_mode").remove("language_code")
                    .remove("home_details").remove("home_hourly").remove("home_daily")
                    .remove("home_farm").remove("home_facts").apply()
                recreate()
            }
        }
        content.addView(reset, LinearLayout.LayoutParams(-1, dp(52)).apply {
            setMargins(dp(4), dp(20), dp(4), dp(8))
        })
    }

    private fun addSection(title: String, subtitle: String) {
        content.addView(TextView(this).apply {
            text = title
            textSize = 17f
            setTextColor(Color.WHITE)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            setPadding(dp(5), dp(18), dp(5), dp(3))
        })
        content.addView(TextView(this).apply {
            text = subtitle
            textSize = 12f
            setTextColor(0xFF9FB5CA.toInt())
            setPadding(dp(5), 0, dp(5), dp(8))
        })
    }

    private fun addChoiceRow(options: List<Pair<String, String>>, selected: String, onPick: (String) -> Unit) {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        options.forEach { (value, label) ->
            val button = Button(this).apply {
                text = (if (value == selected) "✓ " else "") + label
                isAllCaps = false
                setTextColor(Color.WHITE)
                background = gradient(if (value == selected) "#2563EB" else "#1A314B", "#29435E", 14)
                setOnClickListener { onPick(value) }
            }
            row.addView(button, LinearLayout.LayoutParams(0, dp(48), 1f).apply {
                setMargins(dp(3), dp(3), dp(3), dp(3))
            })
        }
        content.addView(row)
    }

    private fun addToggle(key: String, label: String) {
        val check = CheckBox(this).apply {
            text = label
            textSize = 14f
            setTextColor(0xFFE5EEF7.toInt())
            buttonTintList = ColorStateList.valueOf(0xFF38BDF8.toInt())
            isChecked = prefs.getBoolean(key, true)
            setPadding(dp(8), dp(7), dp(8), dp(7))
            setOnCheckedChangeListener { _, checked -> prefs.edit().putBoolean(key, checked).apply() }
        }
        content.addView(check, LinearLayout.LayoutParams(-1, -2).apply {
            setMargins(dp(4), dp(2), dp(4), dp(2))
        })
    }

    private fun gradient(start: String, end: String, radius: Int) = GradientDrawable(
        GradientDrawable.Orientation.TL_BR,
        intArrayOf(Color.parseColor(start), Color.parseColor(end))
    ).apply { cornerRadius = dp(radius).toFloat() }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}
