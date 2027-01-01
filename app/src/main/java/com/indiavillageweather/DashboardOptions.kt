package com.example.indiavillageweather

data class DashboardTheme(val id: String, val name: String, val primary: String, val accent: String)
data class LanguageOption(val code: String, val label: String)

object DashboardOptions {
    val themes = listOf(
        DashboardTheme("aurora", "Aurora", "#4F46E5", "#A78BFA"),
        DashboardTheme("monsoon", "Monsoon", "#0F766E", "#5EEAD4"),
        DashboardTheme("sunrise", "Sunrise", "#C2410C", "#FDBA74"),
        DashboardTheme("desert", "Desert", "#92400E", "#FCD34D"),
        DashboardTheme("ocean", "Ocean", "#075985", "#7DD3FC"),
        DashboardTheme("forest", "Forest", "#166534", "#86EFAC"),
        DashboardTheme("lavender", "Lavender", "#6D28D9", "#DDD6FE"),
        DashboardTheme("midnight", "Midnight", "#334155", "#CBD5E1"),
        DashboardTheme("coral", "Coral", "#BE123C", "#FDA4AF"),
        DashboardTheme("arctic", "Arctic", "#0369A1", "#BAE6FD"),
        DashboardTheme("saffron", "Saffron", "#B45309", "#FDE68A"),
        DashboardTheme("rose", "Rose", "#9D174D", "#FBCFE8"),
        DashboardTheme("volcano", "Volcano", "#7F1D1D", "#FB923C"),
        DashboardTheme("meadow", "Meadow", "#365314", "#BEF264"),
        DashboardTheme("twilight", "Twilight", "#4338CA", "#F0ABFC"),
        DashboardTheme("peacock", "Peacock", "#115E59", "#A5F3FC")
    )
    val languages = listOf(
        LanguageOption("en", "English"), LanguageOption("hi", "हिन्दी"),
        LanguageOption("hinglish", "Hinglish"), LanguageOption("pa", "ਪੰਜਾਬੀ"),
        LanguageOption("gu", "ગુજરાતી"), LanguageOption("ur", "اردو"),
        LanguageOption("raj", "राजस्थानी"), LanguageOption("mr", "मराठी"),
        LanguageOption("bn", "বাংলা"), LanguageOption("te", "తెలుగు"),
        LanguageOption("ta", "தமிழ்")
    )
}
