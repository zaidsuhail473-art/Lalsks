package com.lumen.launcher.data

import com.lumen.launcher.R
import com.lumen.launcher.model.WeatherData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

object WeatherRepository {

    suspend fun fetchWeatherForCity(cityQuery: String): Result<WeatherData> = withContext(Dispatchers.IO) {
        try {
            val cleanCity = cityQuery.trim().ifEmpty { LauncherPrefs.DEFAULT_CITY }
            val encodedCity = URLEncoder.encode(cleanCity, "UTF-8")
            val geoUrl =
                "https://geocoding-api.open-meteo.com/v1/search?name=$encodedCity&count=1&language=en&format=json"
            val geoJson = JSONObject(httpGet(geoUrl))
            val results = geoJson.optJSONArray("results")
            if (results == null || results.length() == 0) {
                return@withContext Result.failure(IllegalArgumentException("City not found: $cleanCity"))
            }

            val place = results.getJSONObject(0)
            val resolvedName = place.optString("name", cleanCity)
            val lat = place.getDouble("latitude")
            val lon = place.getDouble("longitude")

            val forecastUrl =
                "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,apparent_temperature,weather_code&daily=temperature_2m_max,temperature_2m_min&forecast_days=1&timezone=auto"
            val forecastJson = JSONObject(httpGet(forecastUrl))
            val current = forecastJson.getJSONObject("current")
            val temp = current.getDouble("temperature_2m")
            val feels = current.optDouble("apparent_temperature", temp)
            val code = current.getInt("weather_code")

            val daily = forecastJson.optJSONObject("daily")
            val high = daily?.optJSONArray("temperature_2m_max")?.optDouble(0, temp) ?: temp
            val low = daily?.optJSONArray("temperature_2m_min")?.optDouble(0, temp) ?: temp

            Result.success(
                WeatherData(
                    city = resolvedName,
                    temperatureC = temp,
                    feelsLikeC = feels,
                    highC = high,
                    lowC = low,
                    weatherCode = code,
                    conditionLabel = mapWmoCodeToLabel(code),
                    updatedAtMillis = System.currentTimeMillis()
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun formatTemp(tempC: Double, useFahrenheit: Boolean): String {
        val value = if (useFahrenheit) (tempC * 9.0 / 5.0) + 32.0 else tempC
        val unit = if (useFahrenheit) "°F" else "°C"
        return "${Math.round(value)}$unit"
    }

    private fun httpGet(urlString: String): String {
        val url = URL(urlString)
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8000
            readTimeout = 8000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "LumenLauncher/1.1")
        }
        return try {
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val body = BufferedReader(InputStreamReader(stream)).use { it.readText() }
            if (status !in 200..299) {
                throw IllegalStateException("HTTP $status")
            }
            body
        } finally {
            connection.disconnect()
        }
    }

    fun mapWmoCodeToLabel(code: Int): String = when (code) {
        0 -> "Clear"
        1 -> "Mostly Clear"
        2 -> "Partly Cloudy"
        3 -> "Overcast"
        45, 48 -> "Foggy"
        51, 53, 55 -> "Drizzle"
        56, 57 -> "Freezing Drizzle"
        61, 63, 65 -> "Rain"
        66, 67 -> "Freezing Rain"
        71, 73, 75, 77 -> "Snow"
        80, 81, 82 -> "Showers"
        85, 86 -> "Snow Showers"
        95 -> "Thunderstorm"
        96, 99 -> "Storm & Hail"
        else -> "Fair"
    }

    fun mapWmoCodeToIconRes(code: Int): Int = when (code) {
        0, 1 -> R.drawable.ic_weather_sun
        2, 3, 45, 48 -> R.drawable.ic_weather_cloud
        in 51..67, in 80..82 -> R.drawable.ic_weather_rain
        in 71..77, 85, 86 -> R.drawable.ic_weather_snow
        in 95..99 -> R.drawable.ic_weather_storm
        else -> R.drawable.ic_weather_cloud
    }
}
