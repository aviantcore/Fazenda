package com.fazenda.app.service

import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

class WeatherService(private val context: Context) {

    companion object {
        private const val OPEN_METEO_API = "https://api.open-meteo.com/v1/forecast"
    }

    suspend fun getForecast(latitude: Double, longitude: Double): WeatherForecast? {
        return withContext(Dispatchers.IO) {
            var connection: HttpURLConnection? = null
            try {
                val url = "$OPEN_METEO_API?latitude=$latitude&longitude=$longitude&daily=temperature_2m_max,temperature_2m_min,precipitation_sum,weathercode&forecast_days=7"
                connection = URL(url).openConnection() as HttpURLConnection
                connection.requestMethod = "GET"
                connection.connectTimeout = 5000
                connection.readTimeout = 5000

                if (connection.responseCode == 200) {
                    val response = BufferedReader(InputStreamReader(connection.inputStream)).use { it.readText() }
                    parseWeatherResponse(response)
                } else {
                    null
                }
            } catch (e: Exception) {
                Log.e("WeatherService", "Failed to get forecast", e)
                null
            } finally {
                connection?.disconnect()
            }
        }
    }

    suspend fun getCurrentLocation(): Location? {
        return withContext(Dispatchers.IO) {
            try {
                val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
                val lastKnown = locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                    ?: locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                lastKnown
            } catch (e: Exception) {
                Log.e("WeatherService", "Failed to get current location", e)
                null
            }
        }
    }

    private fun parseWeatherResponse(json: String): WeatherForecast? {
        return try {
            val daily = JSONObject(json).optJSONObject("daily") ?: return null
            val tempsArray = daily.optJSONArray("temperature_2m_max")
            val precipArray = daily.optJSONArray("precipitation_sum")
            val codesArray = daily.optJSONArray("weathercode")

            val temps = buildList {
                if (tempsArray != null) {
                    for (i in 0 until tempsArray.length()) {
                        if (!tempsArray.isNull(i)) add(tempsArray.getDouble(i))
                    }
                }
            }
            val precip = buildList {
                if (precipArray != null) {
                    for (i in 0 until precipArray.length()) {
                        if (!precipArray.isNull(i)) add(precipArray.getDouble(i))
                    }
                }
            }
            val codes = buildList {
                if (codesArray != null) {
                    for (i in 0 until codesArray.length()) {
                        if (!codesArray.isNull(i)) add(codesArray.getInt(i))
                    }
                }
            }

            WeatherForecast(
                maxTemps = temps,
                precipitation = precip,
                weatherCodes = codes
            )
        } catch (e: Exception) {
            Log.e("WeatherService", "Failed to parse weather JSON", e)
            null
        }
    }

    fun getWeatherDescription(code: Int): String {
        return when (code) {
            0 -> "☀️ Ясно"
            1, 2, 3 -> "⛅ Мінлива хмарність"
            45, 48 -> "🌫️ Туман"
            51, 53, 55 -> "🌦️ Мряка"
            61, 63, 65 -> "🌧️ Дощ"
            71, 73, 75 -> "❄️ Сніг"
            80, 81, 82 -> "🌦️ Злива"
            95, 96, 99 -> "⛈️ Гроза"
            else -> "🌤️ Помірна погода"
        }
    }

    fun getFarmingAdvice(forecast: WeatherForecast?): String {
        if (forecast == null) return "Немає даних про погоду"
        
        val maxTemp = forecast.maxTemps.maxOrNull() ?: 0.0
        val totalPrecip = forecast.precipitation.sum()
        
        return buildString {
            append("📊 Прогноз на 7 днів:\n")
            append("🌡️ Макс. температура: ${String.format(Locale.US, "%.1f", maxTemp)}°C\n")
            append("🌧️ Опади: ${String.format(Locale.US, "%.1f", totalPrecip)} мм\n\n")
            
            if (maxTemp < 5) {
                append("🥶 Холодно! Обприскування не рекомендується.\n")
            } else if (maxTemp > 30) {
                append("🥵 Спекотно! Обробляти вранці або ввечері.\n")
            } else {
                append("✅ Температура сприятлива для обробок.\n")
            }
            
            if (totalPrecip > 20) {
                append("🌧️ Очікуються дощі. Відкладіть обприскування.\n")
            } else if (totalPrecip > 5) {
                append("🌦️ Можливий дощ. Перевірте прогноз перед обробкою.\n")
            } else {
                append("☀️ Суха погода — ідеально для обробок!\n")
            }
        }
    }
}

data class WeatherForecast(
    val maxTemps: List<Double>,
    val precipitation: List<Double>,
    val weatherCodes: List<Int>
)
