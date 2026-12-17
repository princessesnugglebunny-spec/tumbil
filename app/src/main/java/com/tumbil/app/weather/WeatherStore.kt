package com.tumbil.app.weather

import android.content.Context
import com.tumbil.app.data.DeviceSettings
import com.tumbil.app.marketplace.CityTables
import com.tumbil.core.rules.ParsedCity
import com.tumbil.core.weather.WeatherReading
import com.tumbil.core.weather.WeatherRules
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Fetches and caches the current weather for the operator's centre city.
 *
 * Open-Meteo needs no key or account. Coordinates come from the bundled AU/NZ
 * city table, so no location permission is involved.
 */
class WeatherStore(context: Context, private val settings: DeviceSettings) {

    private val appContext = context.applicationContext
    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()
    private val cityIndex = CityTables.load(appContext)
    private var fetchedAt: Instant? = settings.weatherFetchedAt()
    private val state = MutableStateFlow(settings.cachedWeather()?.let(WeatherRules::parseReading))

    /** Latest known reading, cached across launches. */
    val reading: StateFlow<WeatherReading?> = state

    /**
     * Refreshes when the cache is older than fifteen minutes.
     *
     * Returns the current reading, cached or fresh; never throws.
     */
    suspend fun refresh(centre: ParsedCity?, force: Boolean = false): WeatherReading? =
        withContext(Dispatchers.IO) {
            val now = Clock.System.now()
            val last = fetchedAt
            val cached = state.value
            if (!force && cached != null && last != null && (now - last).inWholeMinutes < MAX_AGE_MINUTES) {
                return@withContext cached
            }
            val city = centre ?: return@withContext cached
            val point = cityIndex.points[city.key()] ?: return@withContext cached
            val url = "https://api.open-meteo.com/v1/forecast?latitude=${point.lat}&longitude=${point.lon}" +
                "&current=temperature_2m,weather_code,is_day,wind_speed_10m&timezone=auto"
            runCatching {
                http.newCall(Request.Builder().url(url).build()).execute().use { response ->
                    if (!response.isSuccessful) return@withContext cached
                    val raw = response.body?.string().orEmpty()
                    val reading = WeatherRules.parseReading(raw) ?: return@withContext cached
                    settings.saveWeather(raw, now)
                    fetchedAt = now
                    state.value = reading
                    reading
                }
            }.getOrDefault(cached)
        }

    private companion object {
        const val MAX_AGE_MINUTES = 15
    }
}
