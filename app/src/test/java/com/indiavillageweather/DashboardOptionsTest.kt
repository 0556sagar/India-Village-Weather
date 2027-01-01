package com.example.indiavillageweather

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DashboardOptionsTest {
    @Test fun exposesAtLeastSixteenUniqueThemes() {
        assertTrue(DashboardOptions.themes.size >= 16)
        assertEquals(DashboardOptions.themes.size, DashboardOptions.themes.map { it.id }.toSet().size)
    }

    @Test fun includesRequestedIndianLanguagesAndHinglish() {
        val codes = DashboardOptions.languages.map { it.code }.toSet()
        assertTrue(setOf("en", "hi", "hinglish", "pa", "gu", "ur", "raj", "mr", "bn", "te", "ta").all { it in codes })
    }
}
