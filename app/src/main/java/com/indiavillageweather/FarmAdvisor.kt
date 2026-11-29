package com.example.indiavillageweather

import kotlin.math.min

/** One line of farm advice. level: 0 = good / info, 1 = be careful, 2 = warning. */
class Advice(
    val emoji: String,
    val title: String,
    val body: String,
    val level: Int,
    /** Same advice as a short Hinglish line for the cat to say. */
    val cat: String
)

/** Everything the rules need, already pulled out of the forecast. Arrays are per day / per hour. */
class FarmInput(
    val dayMax: DoubleArray,
    val dayMin: DoubleArray,
    val dayRainProb: IntArray,
    val dayRainMm: DoubleArray,
    val dayWindMax: DoubleArray,
    val dayEt0: DoubleArray,
    val dayCode: IntArray,
    /** next 24 hours starting now: hour of day, wind km/h, rain probability % */
    val hourHour: IntArray,
    val hourWind: DoubleArray,
    val hourRainProb: IntArray,
    /** surface soil moisture m3/m3, NaN when unknown */
    val soilMoisture: Double
)

/**
 * Simple, explainable rules (no black box). They only use free Open-Meteo data:
 * rain, wind, temperature, evapotranspiration (ET0) and surface soil moisture.
 * This is general guidance, not a replacement for local agriculture office advice.
 */
object FarmAdvisor {

    fun advise(f: FarmInput, hi: Boolean): List<Advice> {
        fun t(en: String, h: String) = if (hi) h else en
        val out = ArrayList<Advice>()
        val n = f.dayMax.size
        if (n == 0) return out
        fun lim(k: Int) = min(k, n)

        // ---- irrigation
        var rain48 = 0.0
        var prob48 = 0
        for (i in 0 until lim(2)) {
            if (!f.dayRainMm[i].isNaN()) rain48 += f.dayRainMm[i]
            if (f.dayRainProb[i] > prob48) prob48 = f.dayRainProb[i]
        }
        var etSum = 0.0
        var etN = 0
        for (i in 0 until lim(3)) {
            if (!f.dayEt0[i].isNaN()) {
                etSum += f.dayEt0[i]
                etN++
            }
        }
        val et = if (etN > 0) etSum / etN else Double.NaN
        val mm = Math.round(rain48).toInt()
        val etR = if (et.isNaN()) 0 else Math.round(et).toInt()

        when {
            rain48 >= 8.0 || (prob48 >= 70 && rain48 >= 3.0) -> out.add(
                Advice(
                    "💧", t("Hold irrigation", "सिंचाई रोकें"),
                    t(
                        "About $mm mm of rain is expected in the next 2 days. Skip watering and save water.",
                        "अगले 2 दिन में लगभग $mm मिमी बारिश का अनुमान है। सिंचाई रोकें और पानी बचाएँ।"
                    ),
                    0, "Barish aane wali hai, sinchai rok do aur paani bachao."
                )
            )
            !f.soilMoisture.isNaN() && f.soilMoisture < 0.12 && rain48 < 3.0 -> out.add(
                Advice(
                    "💧", t("Irrigate soon", "जल्द सिंचाई करें"),
                    t(
                        "Topsoil is very dry and little rain is coming. Water in the early morning or evening.",
                        "ऊपरी मिट्टी बहुत सूखी है और बारिश कम है। सुबह जल्दी या शाम को सिंचाई करें।"
                    ),
                    1, "Mitti bahut sukhi hai, subah ya shaam sinchai kar lo."
                )
            )
            !et.isNaN() && et >= 5.0 && rain48 < 3.0 -> out.add(
                Advice(
                    "💧", t("High water loss", "पानी का वाष्पन ज़्यादा"),
                    t(
                        "Heat and sun are drying fields fast (about $etR mm/day). Give light, frequent watering or use mulch.",
                        "गर्मी और धूप से खेत जल्दी सूख रहे हैं (लगभग $etR मिमी/दिन)। हल्की सिंचाई करें या मल्चिंग करें।"
                    ),
                    1, "Dhoop se khet jaldi sukh rahe hain, halki sinchai ya mulching karo."
                )
            )
            else -> out.add(
                Advice(
                    "💧", t("Irrigation not urgent", "सिंचाई की जल्दी नहीं"),
                    t(
                        "No dry-spell warning in the next 2 days. Check soil by hand before watering.",
                        "अगले 2 दिन में सूखे का संकेत नहीं है। सिंचाई से पहले हाथ से मिट्टी जाँच लें।"
                    ),
                    0, "Abhi sinchai ki jaldi nahi hai."
                )
            )
        }

        // ---- spraying: needs 2+ calm, dry daytime hours in a row
        val hn = min(f.hourHour.size, 24)
        var start = -1
        var end = -1
        var run = -1
        for (i in 0 until hn) {
            val ok = f.hourHour[i] in 5..18 && f.hourWind[i] <= 15.0 && f.hourRainProb[i] <= 20
            if (ok) {
                if (run < 0) run = i
            } else {
                if (run >= 0 && i - run >= 2) {
                    start = run
                    end = i
                    break
                }
                run = -1
            }
        }
        if (start < 0 && run >= 0 && hn - run >= 2) {
            start = run
            end = hn
        }
        if (start >= 0) {
            end = min(end, start + 4) // a focused window is more useful than "all day"
            val from = fmtHour(f.hourHour[start])
            val to = fmtHour((f.hourHour[end - 1] + 1) % 24)
            out.add(
                Advice(
                    "🧪", t("Spray window", "छिड़काव का समय"),
                    t(
                        "Best time to spray: $from to $to (light wind, no rain).",
                        "छिड़काव का सही समय: $from से $to (हवा हल्की, बारिश नहीं)।"
                    ),
                    0, "Spray ke liye $from se $to achha samay hai."
                )
            )
        } else {
            out.add(
                Advice(
                    "🧪", t("Avoid spraying", "छिड़काव न करें"),
                    t(
                        "Wind or rain chances are too high in the next 24 hours. Spray would drift or wash off.",
                        "अगले 24 घंटे में हवा तेज़ या बारिश के आसार हैं। दवा उड़ेगी या धुल जाएगी।"
                    ),
                    1, "Aaj spray mat karna, hawa tez ya barish ke chance hain."
                )
            )
        }

        // ---- harvest and drying
        var p3 = 0
        for (i in 0 until lim(3)) if (f.dayRainProb[i] > p3) p3 = f.dayRainProb[i]
        if (p3 >= 60) {
            out.add(
                Advice(
                    "🌾", t("Protect cut crop", "कटी फसल बचाएँ"),
                    t(
                        "Rain chance up to $p3% in 3 days. Cover cut crop and keep grain indoors.",
                        "3 दिन में बारिश की संभावना $p3% तक है। कटी फसल ढकें और अनाज अंदर रखें।"
                    ),
                    if (p3 >= 80) 2 else 1, "Kati hui fasal dhak do, barish ke chance hain."
                )
            )
        } else if (p3 <= 25) {
            out.add(
                Advice(
                    "🌾", t("Good drying weather", "सुखाने का अच्छा मौसम"),
                    t(
                        "Dry spell ahead. A good time for harvesting and drying grain.",
                        "आगे मौसम सूखा रहेगा। कटाई और अनाज सुखाने के लिए अच्छा समय है।"
                    ),
                    0, "Mausam sukha hai, katai aur anaaj sukhane ka achha waqt hai."
                )
            )
        }

        // ---- heat
        var hot = -100.0
        for (i in 0 until lim(3)) if (f.dayMax[i] > hot) hot = f.dayMax[i]
        if (hot >= 40.0) {
            out.add(
                Advice(
                    "🔥", t("Heatwave risk", "लू का ख़तरा"),
                    t(
                        "High of ${Math.round(hot)}°C ahead. Avoid field work from noon to 4 PM. Give animals shade and clean water.",
                        "अधिकतम तापमान ${Math.round(hot)}°C रहेगा। दोपहर 12 से 4 बजे खेत का काम न करें। पशुओं को छाँव और साफ़ पानी दें।"
                    ),
                    2, "Loo ka khatra hai, dopahar mein khet ka kaam mat karo, pashuon ko chhaanv do."
                )
            )
        } else if (hot >= 36.0) {
            out.add(
                Advice(
                    "🔥", t("Hot days", "गर्म दिन"),
                    t(
                        "Do heavy work early morning or evening. Keep animals in shade with water.",
                        "भारी काम सुबह या शाम को करें। पशुओं को छाँव और पानी दें।"
                    ),
                    1, "Garmi tez hai, bhaari kaam subah ya shaam ko karo."
                )
            )
        }

        // ---- cold and frost
        var cold = 100.0
        for (i in 0 until lim(3)) if (f.dayMin[i] < cold) cold = f.dayMin[i]
        if (cold <= 4.0) {
            out.add(
                Advice(
                    "🥶", t("Frost risk", "पाला पड़ने का ख़तरा"),
                    t(
                        "Night low of ${Math.round(cold)}°C. Cover young plants at night and give a light evening watering.",
                        "रात का न्यूनतम तापमान ${Math.round(cold)}°C। छोटे पौधों को रात में ढकें और शाम को हल्की सिंचाई करें।"
                    ),
                    2, "Paala padne ka khatra hai, raat ko paudhe dhak do."
                )
            )
        } else if (cold <= 8.0) {
            out.add(
                Advice(
                    "🥶", t("Cold nights", "ठंडी रातें"),
                    t(
                        "Keep animals and young plants protected from the cold at night.",
                        "रात में पशुओं और छोटे पौधों को ठंड से बचाएँ।"
                    ),
                    1, "Raatein thandi hain, pashu aur chhote paudhe bacha ke rakho."
                )
            )
        }

        // ---- storm and strong wind
        var storm = false
        var wind = 0.0
        for (i in 0 until lim(2)) {
            if (f.dayCode[i] in 95..99) storm = true
            if (f.dayWindMax[i] > wind) wind = f.dayWindMax[i]
        }
        if (storm || wind >= 40.0) {
            out.add(
                Advice(
                    "🌪️", t("Storm warning", "आँधी-तूफ़ान की चेतावनी"),
                    t(
                        "Storm or very strong wind expected. Secure standing crop and roofs, keep animals inside, stay away from trees.",
                        "आँधी-तूफ़ान या बहुत तेज़ हवा का अनुमान है। खड़ी फसल और छत सँभालें, पशुओं को अंदर रखें, पेड़ के नीचे न रहें।"
                    ),
                    2, "Aandhi-toofan aa sakta hai, pashu andar rakho aur ped ke neeche mat raho."
                )
            )
        } else if (wind >= 25.0) {
            out.add(
                Advice(
                    "💨", t("Strong wind", "तेज़ हवा"),
                    t(
                        "Support tall or young crops and avoid spraying today.",
                        "ऊँची या छोटी फसल को सहारा दें और आज छिड़काव न करें।"
                    ),
                    1, "Hawa tez hai, lambi fasal ko sahara de do."
                )
            )
        }

        return out.sortedByDescending { it.level }.take(5)
    }

    private fun fmtHour(h: Int): String {
        val h12 = if (h % 12 == 0) 12 else h % 12
        return "$h12 ${if (h >= 12) "PM" else "AM"}"
    }
}
