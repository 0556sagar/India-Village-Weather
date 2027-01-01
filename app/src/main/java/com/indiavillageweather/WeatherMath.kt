package com.example.indiavillageweather

import java.time.LocalDate
import kotlin.math.floor

object WeatherMath {
    data class MoonPhase(val illuminationPercent: Int, val name: String)

    /** Approximate lunar phase for a general-interest display, not navigation. */
    fun moonPhase(date: LocalDate): MoonPhase {
        val y = if (date.monthValue <= 2) date.year - 1 else date.year
        val m = if (date.monthValue <= 2) date.monthValue + 12 else date.monthValue
        val a = floor(y / 100.0).toInt()
        val b = 2 - a + floor(a / 4.0).toInt()
        val jd = floor(365.25 * (y + 4716)).toLong() +
            floor(30.6001 * (m + 1)).toLong() + date.dayOfMonth + b - 1524.5
        val age = (((jd - 2451550.1) / 29.530588853) % 1.0 + 1.0) % 1.0
        val illumination = (50.0 * (1.0 - kotlin.math.cos(2.0 * Math.PI * age)))
            .toInt().coerceIn(0, 100)
        val phase = when {
            age < 0.03 || age >= 0.97 -> "New moon"
            age < 0.22 -> "Waxing crescent"
            age < 0.28 -> "First quarter"
            age < 0.47 -> "Waxing gibbous"
            age < 0.53 -> "Full moon"
            age < 0.72 -> "Waning gibbous"
            age < 0.78 -> "Last quarter"
            else -> "Waning crescent"
        }
        return MoonPhase(illumination, phase)
    }

    fun aqiCategory(aqi: Int): String = when {
        aqi < 0 -> "Unavailable"
        aqi <= 50 -> "Good"
        aqi <= 100 -> "Moderate"
        aqi <= 150 -> "Unhealthy for sensitive groups"
        aqi <= 200 -> "Unhealthy"
        aqi <= 300 -> "Very unhealthy"
        else -> "Hazardous"
    }
}
