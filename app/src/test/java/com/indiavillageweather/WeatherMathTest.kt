package com.example.indiavillageweather

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class WeatherMathTest {
    @Test fun aqiCategoriesCoverStandardBands() {
        assertEquals("Good", WeatherMath.aqiCategory(25))
        assertEquals("Moderate", WeatherMath.aqiCategory(75))
        assertEquals("Unhealthy", WeatherMath.aqiCategory(175))
        assertEquals("Hazardous", WeatherMath.aqiCategory(350))
        assertEquals("Unavailable", WeatherMath.aqiCategory(-1))
    }

    @Test fun moonIlluminationStaysWithinPhysicalBounds() {
        val result = WeatherMath.moonPhase(LocalDate.of(2027, 1, 1))
        assertTrue(result.illuminationPercent in 0..100)
        assertTrue(result.name.isNotBlank())
    }
}
