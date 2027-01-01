# India Village Weather 🌦️

A native, fast, lightweight Android weather application built in **100% Kotlin** delivering hyper-local village, town, tehsil, and city weather forecasts across India with real-time location auto-sync, dynamic visual atmospheric rendering, custom UI components, and an interactive cat companion mascot.

---

## ✨ Key Features

### 📍 Village-Level Search & GPS Location Sync
- **Pan-India Search:** Search weather conditions for thousands of Indian villages, towns, tehsils, and cities by querying Open-Meteo Geocoding, OpenStreetMap Nominatim and Photon in parallel and merging the results, so small villages and hamlets are found too.
- **Automatic GPS Location Sync:** GPS-first fix from Android `LocationManager` (waits for ~100 m accuracy, ignores stale cached fixes). The village name is resolved with Nominatim reverse, Overpass nearest-village lookup and BigDataCloud, with Android `Geocoder` as the offline fallback.
- **Census Population Lookup:** Displays village/town census details via OpenStreetMap/Wikidata integration (`P1082`).

### 🌡️ Real-Time & Extended Forecasts
- **Current Conditions:** Real-time temperature (°C), "Feels Like" index, min/max range, and descriptive weather states.
- **Detailed Atmospheric Metrics:** Air Quality (AQI), UV Index, Humidity (%), Wind Speed (km/h), Pressure (hPa), Visibility (km), Sunrise, and Sunset times.
- **24-Hour Hourly Forecast:** Hourly temperature, weather icons, and precipitation trends.
- **7-Day Daily Forecast:** Extended multi-day forecasts with daily high/low visual indicators.

### 🎨 Custom UI & Interactive Views
- **`CatView` Mascot:** An interactive, animated cat companion mascot reacting dynamically to touch interactions, meows, and live weather conditions.
- **`TempRangeBarView`:** A custom-designed gradient temperature spectrum bar visually displaying current temperature relative to daily min/max boundaries.
- **`WeatherBackgroundView`:** A procedural dynamic background render engine displaying animated atmospheric effects (raindrops, cloud cover, sun rays, night stars, fog/mist).
- **Material 3 Design:** Built with Android Material Design guidelines, CardView layouts, and responsive components.

---

## 🛠️ Tech Stack & Architecture

- **Language:** Kotlin
- **Platform:** Android (Native)
- **Target SDK:** API level 35 (Android 15)
- **Compile SDK:** API level 35
- **Minimum SDK:** API level 29 (Android 10)
- **Architecture & Libraries:**
  - `androidx.core:core-ktx`
  - `androidx.appcompat:appcompat`
  - `com.google.android.material:material`
  - `androidx.constraintlayout:constraintlayout` & `androidx.cardview:cardview`
  - `androidx.lifecycle:lifecycle-livedata-ktx` & `lifecycle-viewmodel-ktx`
  - `LocationManager` & `Geocoder` APIs
  - Open-Meteo, OpenStreetMap Nominatim, Photon (Komoot), Overpass and BigDataCloud free APIs (no keys)

---

## 🚀 CI/CD & Automated Releases

The repository features an automated GitHub Actions CI/CD pipeline defined in `.github/workflows/build-apk.yml`:
- **Automated Builds:** Triggered on every push to `main` branch or manual `workflow_dispatch`.
- **JDK & Build Environment:** Java 17 (Temurin), Gradle 8.5 on `ubuntu-latest`.
- **Automated Release Tagging:** Automatically calculates incremental version codes and names (`v1.0.X`).
- **GitHub Release Publishing:** Publishes compiled debug and release APKs (`India-Village-Weather-1.0.X.apk`) directly to GitHub Releases via `softprops/action-gh-release`.

---

## 💻 Local Setup & Building

1. **Clone the Repository:**
   ```bash
   git clone https://github.com/0556sagar/India-Village-Weather.git
   cd India-Village-Weather
   ```

2. **Open in Android Studio:**
   - Open Android Studio (Ladybug / Jellyfish or newer).
   - Ensure JDK 17 is selected in Project Structure settings.

3. **Build & Run:**
   - Sync Gradle project files (`./gradlew sync`).
   - Build debug APK: `./gradlew assembleDebug`
   - Run on an Android emulator or connected device (API 29+).


## Dashboard personalization (2027)

- 12 selectable accent palettes: Aurora, Monsoon, Sunrise, Desert, Ocean, Forest, Lavender, Midnight, Coral, Arctic, Saffron and Rose.
- Auto / Light / Dark appearance preference (Auto follows Android system appearance).
- Preferred-language selector for English, Hindi, Hinglish, Punjabi, Gujarati, Urdu, Rajasthani, Marathi, Bengali, Telugu and Tamil. The current main-dashboard translations are English and Hindi; additional choices are saved as preferences for future translation packs and are not yet fully translated.
- Show/hide controls for live condition tiles, hourly forecast, 16-day forecast, farm advice and village facts.
- Settings are stored locally; no account, paid backend or API key is required.

## Release signing and CI

The Actions workflow runs unit tests, Android lint, debug build and release build. Configure these repository Actions secrets to produce an installable, privately signed release APK:

- `ANDROID_KEYSTORE_BASE64`: base64-encoded JKS/PKCS12 keystore
- `ANDROID_KEYSTORE_PASSWORD`
- `ANDROID_KEY_ALIAS`
- `ANDROID_KEY_PASSWORD`

If signing secrets are absent, the workflow labels the release APK as unsigned and still publishes a signed debug APK for testing. Never commit keystore files or passwords to the repository.
