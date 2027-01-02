package com.example.engine

import org.json.JSONObject
import kotlin.math.abs
import kotlin.random.Random

/**
 * Generates deterministic-random isolated personas for Sandbox Mode tabs.
 * Each sandbox tab gets its own realistic city, timezone, screen dimensions,
 * hardware profile, and Canvas/Audio fingerprint seed — completely detached
 * from the device's real GPS, screen pixels, CPU cores, and timezone.
 */
data class SandboxPersona(
    val city: String,
    val timezone: String,
    val tzOffsetMinutes: Int, // JS Date.getTimezoneOffset() sign convention (UTC+1 => -60)
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Int,
    val screenWidth: Int,
    val screenHeight: Int,
    val dpr: Int,
    val cores: Int,
    val memoryGb: Int,
    val platform: String,
    val language: String,
    val noiseSeed: Int
) {
    fun shortLabel(): String {
        val sign = if (tzOffsetMinutes <= 0) "+" else "-"
        val absHrs = abs(tzOffsetMinutes) / 60
        return "$city · ${screenWidth}×${screenHeight} · ${cores}c · UTC$sign$absHrs"
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("city", city)
        put("timezone", timezone)
        put("tzOffsetMinutes", tzOffsetMinutes)
        put("latitude", latitude)
        put("longitude", longitude)
        put("accuracyMeters", accuracyMeters)
        put("screenWidth", screenWidth)
        put("screenHeight", screenHeight)
        put("dpr", dpr)
        put("cores", cores)
        put("memoryGb", memoryGb)
        put("platform", platform)
        put("language", language)
        put("noiseSeed", noiseSeed)
    }

    companion object {
        private data class CityProfile(
            val name: String,
            val tz: String,
            val offsetMin: Int,
            val lat: Double,
            val lng: Double,
            val lang: String
        )

        private val CITIES = listOf(
            CityProfile("Zurich", "Europe/Zurich", -60, 47.3769, 8.5417, "en-US"),
            CityProfile("Tokyo", "Asia/Tokyo", -540, 35.6762, 139.6503, "en-US"),
            CityProfile("Toronto", "America/Toronto", 300, 43.6532, -79.3832, "en-CA"),
            CityProfile("Berlin", "Europe/Berlin", -60, 52.5200, 13.4050, "en-US"),
            CityProfile("Reykjavik", "Atlantic/Reykjavik", 0, 64.1466, -21.9426, "en-GB"),
            CityProfile("Singapore", "Asia/Singapore", -480, 1.3521, 103.8198, "en-SG"),
            CityProfile("Amsterdam", "Europe/Amsterdam", -60, 52.3676, 4.9041, "en-US"),
            CityProfile("Auckland", "Pacific/Auckland", -720, -36.8485, 174.7633, "en-NZ"),
            CityProfile("Seoul", "Asia/Seoul", -540, 37.5665, 126.9780, "en-US"),
            CityProfile("Lisbon", "Europe/Lisbon", 0, 38.7223, -9.1393, "en-GB")
        )

        private val SCREENS = listOf(
            1280 to 720,
            1366 to 768,
            1440 to 900,
            1536 to 864,
            1920 to 1080
        )

        private val PLATFORMS = listOf("Linux x86_64", "Win32", "MacIntel")
        private val CORES = listOf(4, 8)
        private val MEMORIES = listOf(4, 8)

        fun forTab(tabId: String): SandboxPersona {
            val seed = (tabId.hashCode().toLong() xor 0x5DEECE66DL)
            val rng = Random(seed)
            val city = CITIES[rng.nextInt(CITIES.size)]
            val screen = SCREENS[rng.nextInt(SCREENS.size)]
            val latJitter = (rng.nextDouble() - 0.5) * 0.08
            val lngJitter = (rng.nextDouble() - 0.5) * 0.08
            return SandboxPersona(
                city = city.name,
                timezone = city.tz,
                tzOffsetMinutes = city.offsetMin,
                latitude = ((city.lat + latJitter) * 1000.0).toInt() / 1000.0,
                longitude = ((city.lng + lngJitter) * 1000.0).toInt() / 1000.0,
                accuracyMeters = 25000,
                screenWidth = screen.first,
                screenHeight = screen.second,
                dpr = 1,
                cores = CORES[rng.nextInt(CORES.size)],
                memoryGb = MEMORIES[rng.nextInt(MEMORIES.size)],
                platform = PLATFORMS[rng.nextInt(PLATFORMS.size)],
                language = city.lang,
                noiseSeed = rng.nextInt(1, 97)
            )
        }
    }
}
