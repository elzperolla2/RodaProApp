package com.example.core.network

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.ConnectionSpec
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.w3c.dom.Element
import org.xml.sax.InputSource
import java.io.StringReader
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.math.roundToInt

enum class WeatherConditionType {
    CLEAR,
    PARTLY_CLOUDY,
    CLOUDY,
    FOG,
    DRIZZLE,
    RAIN,
    HEAVY_RAIN,
    THUNDERSTORM
}

enum class DemandImpactLevel(val label: String) {
    ALTA("Alta Demanda"),
    MODERADA("Atenção na Região"),
    NORMAL("Demanda Normal")
}

data class HourlyWeatherSlot(
    val isoTime: String,
    val hourLabel: String,
    val temperatureC: Double,
    val precipitationProbabilityPct: Int,
    val precipitationMm: Double,
    val weatherCode: Int,
    val condition: WeatherConditionType,
    val isRainWindow: Boolean
)

data class DailyWeatherSlot(
    val dateIso: String,
    val dayLabel: String,
    val minTempC: Double,
    val maxTempC: Double,
    val maxRainProbPct: Int,
    val totalRainMm: Double,
    val condition: WeatherConditionType,
    val summary: String
)

data class RainDemandInsight(
    val hasUpcomingRain: Boolean,
    val headline: String,
    val detail: String,
    val nextRainHourLabel: String?,
    val peakProbabilityPct: Int,
    val impactLevel: DemandImpactLevel
)

data class WeatherForecastReport(
    val cityLabel: String,
    val latitude: Double,
    val longitude: Double,
    val currentTempC: Double,
    val apparentTempC: Double,
    val humidityPct: Int,
    val windSpeedKmh: Double,
    val currentRainMm: Double,
    val currentCondition: WeatherConditionType,
    val currentDescription: String,
    val rainDemandInsight: RainDemandInsight,
    val next24Hours: List<HourlyWeatherSlot>,
    val dailyForecast: List<DailyWeatherSlot>,
    val fetchedAtMillis: Long = System.currentTimeMillis()
)

data class LocalEventNewsItem(
    val id: String,
    val title: String,
    val source: String,
    val publishedLabel: String,
    val url: String,
    val category: String,
    val detectedTimeHint: String?,
    val demandImpact: DemandImpactLevel,
    val aiDriverTip: String? = null,
    val aiVerifiedUseful: Boolean = false
)

@JsonClass(generateAdapter = true)
internal data class OpenMeteoCurrentDto(
    @Json(name = "time") val time: String? = null,
    @Json(name = "temperature_2m") val temperature: Double = 0.0,
    @Json(name = "apparent_temperature") val apparentTemperature: Double = 0.0,
    @Json(name = "relative_humidity_2m") val humidity: Int = 0,
    @Json(name = "precipitation") val precipitation: Double = 0.0,
    @Json(name = "rain") val rain: Double = 0.0,
    @Json(name = "weather_code") val weatherCode: Int = 0,
    @Json(name = "wind_speed_10m") val windSpeed: Double = 0.0
)

@JsonClass(generateAdapter = true)
internal data class OpenMeteoHourlyDto(
    @Json(name = "time") val time: List<String> = emptyList(),
    @Json(name = "temperature_2m") val temperature: List<Double> = emptyList(),
    @Json(name = "precipitation_probability") val precipProb: List<Int> = emptyList(),
    @Json(name = "precipitation") val precipitation: List<Double> = emptyList(),
    @Json(name = "weather_code") val weatherCode: List<Int> = emptyList()
)

@JsonClass(generateAdapter = true)
internal data class OpenMeteoDailyDto(
    @Json(name = "time") val time: List<String> = emptyList(),
    @Json(name = "weather_code") val weatherCode: List<Int> = emptyList(),
    @Json(name = "temperature_2m_max") val tempMax: List<Double> = emptyList(),
    @Json(name = "temperature_2m_min") val tempMin: List<Double> = emptyList(),
    @Json(name = "precipitation_probability_max") val precipProbMax: List<Int> = emptyList(),
    @Json(name = "precipitation_sum") val precipSum: List<Double> = emptyList()
)

@JsonClass(generateAdapter = true)
internal data class OpenMeteoForecastDto(
    @Json(name = "current") val current: OpenMeteoCurrentDto? = null,
    @Json(name = "hourly") val hourly: OpenMeteoHourlyDto? = null,
    @Json(name = "daily") val daily: OpenMeteoDailyDto? = null
)

/**
 * Serviço 100% gratuito (sem chave de API) para Radar de Demanda do Motorista:
 *  1) Previsão do tempo hora a hora + alerta de chuva (Open-Meteo API)
 *  2) Notícias e agenda de eventos/shows/feiras na cidade (Google News RSS + Bing News RSS fallback)
 */
class WeatherAndEventsService(
    private val routeCalculatorService: FreeRouteCalculatorService = FreeRouteCalculatorService()
) {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val okHttp: OkHttpClient = OkHttpClient.Builder()
        .connectionSpecs(listOf(ConnectionSpec.MODERN_TLS, ConnectionSpec.COMPATIBLE_TLS))
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    suspend fun fetchWeatherForCity(
        cityLabel: String,
        latitude: Double? = null,
        longitude: Double? = null
    ): Result<WeatherForecastReport> = withContext(Dispatchers.IO) {
        try {
            val coords = if (latitude != null && longitude != null) {
                latitude to longitude
            } else {
                val resolved = routeCalculatorService.resolveCityCenter(cityLabel)
                    ?: return@withContext Result.failure(
                        IllegalStateException("Não foi possível localizar as coordenadas de $cityLabel.")
                    )
                resolved.latitude to resolved.longitude
            }

            val url = "https://api.open-meteo.com/v1/forecast".toHttpUrl()
                .newBuilder()
                .addQueryParameter("latitude", "%.4f".format(Locale.US, coords.first))
                .addQueryParameter("longitude", "%.4f".format(Locale.US, coords.second))
                .addQueryParameter(
                    "current",
                    "temperature_2m,apparent_temperature,relative_humidity_2m,precipitation,rain,weather_code,wind_speed_10m"
                )
                .addQueryParameter(
                    "hourly",
                    "temperature_2m,precipitation_probability,precipitation,weather_code"
                )
                .addQueryParameter(
                    "daily",
                    "weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max,precipitation_sum"
                )
                .addQueryParameter("timezone", "auto")
                .addQueryParameter("forecast_days", "3")
                .build()

            val request = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .header("Accept", "application/json")
                .get()
                .build()

            okHttp.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("Serviço de clima retornou HTTP ${resp.code}.")
                    )
                }
                val body = resp.body?.string().orEmpty()
                val report = parseOpenMeteoResponse(
                    json = body,
                    cityLabel = cityLabel,
                    latitude = coords.first,
                    longitude = coords.second
                ) ?: return@withContext Result.failure(
                    IllegalStateException("Resposta de previsão do tempo inválida.")
                )
                Result.success(report)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchLocalEventsAndNews(cityLabel: String): Result<List<LocalEventNewsItem>> =
        withContext(Dispatchers.IO) {
            try {
                val cityShort = cityLabel.substringBefore("-").substringBefore(",").trim()
                    .ifBlank { "Ji-Paraná" }
                val statePart = cityLabel.substringAfter("-", "").trim()
                    .ifBlank { cityLabel.substringAfter(",", "").trim() }

                val queryTerm = buildString {
                    append("\"").append(cityShort).append("\" ")
                    if (statePart.length == 2) append(statePart).append(" ")
                    append("(show OR evento OR feira OR festival OR praça OR exposição OR agenda OR programação)")
                }

                // 1) Google News RSS (pt-BR)
                val googleItems = queryGoogleNewsRss(queryTerm)
                if (googleItems.isNotEmpty()) {
                    return@withContext Result.success(googleItems)
                }

                // 2) Fallback mais amplo (eventos + notícias da cidade)
                val broadGoogle = queryGoogleNewsRss("$cityShort $statePart eventos shows agenda")
                if (broadGoogle.isNotEmpty()) {
                    return@withContext Result.success(broadGoogle)
                }

                // 3) Fallback Bing News RSS
                val bingItems = queryBingNewsRss("$cityShort $statePart eventos shows feira")
                Result.success(bingItems)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    private fun queryGoogleNewsRss(query: String): List<LocalEventNewsItem> {
        val url = "https://news.google.com/rss/search".toHttpUrl()
            .newBuilder()
            .addQueryParameter("q", query)
            .addQueryParameter("hl", "pt-BR")
            .addQueryParameter("gl", "BR")
            .addQueryParameter("ceid", "BR:pt-419")
            .build()

        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/rss+xml, application/xml, text/xml")
            .get()
            .build()

        return runCatching {
            okHttp.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                parseRssFeedXml(resp.body?.string().orEmpty())
            }
        }.getOrDefault(emptyList())
    }

    private fun queryBingNewsRss(query: String): List<LocalEventNewsItem> {
        val url = "https://www.bing.com/news/search".toHttpUrl()
            .newBuilder()
            .addQueryParameter("q", query)
            .addQueryParameter("format", "rss")
            .addQueryParameter("setlang", "pt-BR")
            .build()

        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .get()
            .build()

        return runCatching {
            okHttp.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                parseRssFeedXml(resp.body?.string().orEmpty())
            }
        }.getOrDefault(emptyList())
    }

    internal fun parseOpenMeteoResponse(
        json: String,
        cityLabel: String,
        latitude: Double,
        longitude: Double
    ): WeatherForecastReport? {
        if (json.isBlank()) return null
        val adapter = moshi.adapter(OpenMeteoForecastDto::class.java)
        val dto = runCatching { adapter.fromJson(json) }.getOrNull() ?: return null
        val current = dto.current ?: return null

        val currentTimePrefix = current.time.orEmpty().take(13) // "2026-11-18T14"
        val hourlyDto = dto.hourly
        val allHours = if (hourlyDto != null) {
            val count = minOf(
                hourlyDto.time.size,
                hourlyDto.temperature.size,
                hourlyDto.precipProb.size,
                hourlyDto.precipitation.size,
                hourlyDto.weatherCode.size
            )
            (0 until count).map { i ->
                val iso = hourlyDto.time[i]
                val prob = hourlyDto.precipProb[i].coerceIn(0, 100)
                val mm = hourlyDto.precipitation[i].coerceAtLeast(0.0)
                val code = hourlyDto.weatherCode[i]
                val cond = mapWmoCondition(code)
                val hourStr = iso.substringAfter("T", iso).take(5)
                HourlyWeatherSlot(
                    isoTime = iso,
                    hourLabel = hourStr,
                    temperatureC = hourlyDto.temperature[i],
                    precipitationProbabilityPct = prob,
                    precipitationMm = mm,
                    weatherCode = code,
                    condition = cond,
                    isRainWindow = prob >= 45 || mm >= 0.3 || cond == WeatherConditionType.RAIN ||
                        cond == WeatherConditionType.HEAVY_RAIN || cond == WeatherConditionType.THUNDERSTORM
                )
            }
        } else {
            emptyList()
        }

        val startIndex = allHours.indexOfFirst { it.isoTime >= currentTimePrefix }.coerceAtLeast(0)
        val next24h = allHours.drop(startIndex).take(24)

        val dailyDto = dto.daily
        val dailyList = if (dailyDto != null) {
            val count = minOf(
                dailyDto.time.size,
                dailyDto.weatherCode.size,
                dailyDto.tempMax.size,
                dailyDto.tempMin.size,
                dailyDto.precipProbMax.size,
                dailyDto.precipSum.size
            )
            (0 until count).map { i ->
                val dateIso = dailyDto.time[i]
                val cond = mapWmoCondition(dailyDto.weatherCode[i])
                DailyWeatherSlot(
                    dateIso = dateIso,
                    dayLabel = formatDayLabel(dateIso, i),
                    minTempC = dailyDto.tempMin[i],
                    maxTempC = dailyDto.tempMax[i],
                    maxRainProbPct = dailyDto.precipProbMax[i].coerceIn(0, 100),
                    totalRainMm = dailyDto.precipSum[i].coerceAtLeast(0.0),
                    condition = cond,
                    summary = describeCondition(cond)
                )
            }
        } else {
            emptyList()
        }

        val currentCondition = mapWmoCondition(current.weatherCode)
        val insight = buildRainDemandInsight(current.rain.coerceAtLeast(current.precipitation), next24h)

        return WeatherForecastReport(
            cityLabel = cityLabel,
            latitude = latitude,
            longitude = longitude,
            currentTempC = current.temperature,
            apparentTempC = current.apparentTemperature,
            humidityPct = current.humidity,
            windSpeedKmh = current.windSpeed,
            currentRainMm = current.rain.coerceAtLeast(current.precipitation),
            currentCondition = currentCondition,
            currentDescription = describeCondition(currentCondition),
            rainDemandInsight = insight,
            next24Hours = next24h,
            dailyForecast = dailyList
        )
    }

    internal fun buildRainDemandInsight(
        currentRainMm: Double,
        next24Hours: List<HourlyWeatherSlot>
    ): RainDemandInsight {
        val rainySlots = next24Hours.filter { it.isRainWindow }
        if (currentRainMm >= 0.3) {
            val peakProb = rainySlots.maxOfOrNull { it.precipitationProbabilityPct } ?: 90
            return RainDemandInsight(
                hasUpcomingRain = true,
                headline = "Chovendo agora • Pico de demanda ativo!",
                detail = "Corridas tendem a ter tarifa dinâmica e maior volume em shoppings, hospitais, escolas e centros comerciais.",
                nextRainHourLabel = "Agora",
                peakProbabilityPct = peakProb,
                impactLevel = DemandImpactLevel.ALTA
            )
        }
        val firstRain = rainySlots.firstOrNull()
        if (firstRain != null) {
            val lastContinuous = rainySlots.take(4).lastOrNull() ?: firstRain
            val peakProb = rainySlots.maxOfOrNull { it.precipitationProbabilityPct } ?: firstRain.precipitationProbabilityPct
            val windowText = if (lastContinuous.hourLabel != firstRain.hourLabel) {
                "${firstRain.hourLabel} às ${lastContinuous.hourLabel}"
            } else {
                "por volta das ${firstRain.hourLabel}"
            }
            val mmFormatted = "%.1f".format(Locale("pt", "BR"), firstRain.precipitationMm)
            return RainDemandInsight(
                hasUpcomingRain = true,
                headline = "Chuva prevista às ${firstRain.hourLabel} (${firstRain.precipitationProbabilityPct}%)",
                detail = "Janela de chuva de $windowText (~$mmFormatted mm). Prepare-se: aumento de chamadas e tarifa dinâmica esperada na região.",
                nextRainHourLabel = firstRain.hourLabel,
                peakProbabilityPct = peakProb,
                impactLevel = if (peakProb >= 65) DemandImpactLevel.ALTA else DemandImpactLevel.MODERADA
            )
        }
        val maxProb = next24Hours.maxOfOrNull { it.precipitationProbabilityPct } ?: 0
        return RainDemandInsight(
            hasUpcomingRain = false,
            headline = "Sem chuva forte prevista nas próximas 24h",
            detail = "Probabilidade máxima de chuva em $maxProb%. Foque nos horários de pico de deslocamento e eventos locais abaixo.",
            nextRainHourLabel = null,
            peakProbabilityPct = maxProb,
            impactLevel = DemandImpactLevel.NORMAL
        )
    }

    internal fun parseRssFeedXml(xml: String, maxItems: Int = 15): List<LocalEventNewsItem> {
        if (xml.isBlank()) return emptyList()
        val items = mutableListOf<LocalEventNewsItem>()
        runCatching {
            val factory = DocumentBuilderFactory.newInstance().apply {
                isNamespaceAware = false
                runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
                runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
                runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
            }
            val builder = factory.newDocumentBuilder()
            val document = builder.parse(InputSource(StringReader(xml)))
            val nodeList = document.getElementsByTagName("item")

            for (i in 0 until nodeList.length) {
                if (items.size >= maxItems) break
                val element = nodeList.item(i) as? Element ?: continue
                val title = firstChildText(element, "title")
                val link = firstChildText(element, "link")
                val pubDate = firstChildText(element, "pubDate")
                val source = firstChildText(element, "source")
                val description = firstChildText(element, "description")

                val cleanTitle = cleanHeadline(title)
                if (cleanTitle.length >= 6) {
                    val resolvedSource = source.ifBlank {
                        title.substringAfterLast(" - ", "").trim().ifBlank { "Notícia Local" }
                    }
                    val combinedText = "$cleanTitle $description"
                    val category = classifyEventCategory(combinedText)
                    val timeHint = extractEventTimeHint(combinedText)
                    val impact = estimateEventDemandImpact(combinedText, category)
                    items.add(
                        LocalEventNewsItem(
                            id = "${cleanTitle.hashCode()}_${items.size}",
                            title = cleanTitle,
                            source = resolvedSource,
                            publishedLabel = formatRssPubDate(pubDate),
                            url = link,
                            category = category,
                            detectedTimeHint = timeHint,
                            demandImpact = impact
                        )
                    )
                }
            }
        }
        return items
    }

    private fun firstChildText(parent: Element, tagName: String): String {
        val nodes = parent.getElementsByTagName(tagName)
        if (nodes.length == 0) return ""
        return nodes.item(0)?.textContent.orEmpty().trim()
    }

    internal fun extractEventTimeHint(text: String): String? {
        val clean = text.replace(Regex("<[^>]+>"), " ")
        val timeRegex = Regex(
            "(?:a partir das|às|as|das|horário|horario)?\\s*(\\d{1,2}h(?:\\d{2})?|\\d{1,2}:\\d{2})",
            RegexOption.IGNORE_CASE
        )
        val match = timeRegex.find(clean)
        if (match != null) {
            val rawTime = match.groupValues[1].lowercase()
            val hour = rawTime.substringBefore("h").substringBefore(":").toIntOrNull()
            if (hour != null && hour in 0..23) {
                return "Horário citado: $rawTime"
            }
        }
        val dayMatch = Regex(
            "\\b(hoje|amanhã|amanha|neste sábado|neste sabado|neste domingo|sexta-feira|sábado|domingo|fim de semana)\\b",
            RegexOption.IGNORE_CASE
        ).find(clean)
        return dayMatch?.value?.replaceFirstChar { it.uppercase() }?.let { "Agenda: $it" }
    }

    internal fun classifyEventCategory(text: String): String {
        val lower = text.lowercase()
        return when {
            listOf("show", "festival", "música", "musica", "cantor", "banda", "sertanejo", "rodeio", "balada").any { lower.contains(it) } ->
                "Show / Música"
            listOf("expo", "exposição", "exposicao", "feira", "parque de exposições", "agronegócio", "rondônia rural").any { lower.contains(it) } ->
                "Feira / Expo"
            listOf("praça", "praca", "cultural", "teatro", "cinema", "desfile", "natal", "carnaval", "evento").any { lower.contains(it) } ->
                "Evento / Praça"
            listOf("jogo", "campeonato", "estádio", "estadio", "corrida de rua", "futebol", "ginásio").any { lower.contains(it) } ->
                "Esporte"
            listOf("chuva", "temporal", "alagamento", "interdição", "interdicao", "trânsito", "transito", "obra").any { lower.contains(it) } ->
                "Trânsito / Clima"
            else -> "Agenda Local"
        }
    }

    private fun estimateEventDemandImpact(text: String, category: String): DemandImpactLevel {
        val lower = text.lowercase()
        val highKeywords = listOf(
            "show", "festival", "rodeio", "exposição", "exposicao", "rondônia rural",
            "gratuito", "praça", "estádio", "interdição", "temporal", "inauguração", "lotação"
        )
        return when {
            category == "Show / Música" || category == "Feira / Expo" || highKeywords.any { lower.contains(it) } ->
                DemandImpactLevel.ALTA
            category == "Evento / Praça" || category == "Esporte" || category == "Trânsito / Clima" ->
                DemandImpactLevel.MODERADA
            else -> DemandImpactLevel.NORMAL
        }
    }

    private fun cleanHeadline(raw: String): String {
        val stripped = raw.replace(Regex("<[^>]+>"), "").trim()
        val dashIdx = stripped.lastIndexOf(" - ")
        return if (dashIdx > 20) stripped.substring(0, dashIdx).trim() else stripped
    }

    private fun formatRssPubDate(raw: String): String {
        if (raw.isBlank()) return "Recente"
        val parser = SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss Z", Locale.US)
        val out = SimpleDateFormat("dd/MM • HH:mm", Locale("pt", "BR"))
        return runCatching {
            val date = parser.parse(raw) ?: return "Recente"
            out.format(date)
        }.getOrDefault("Recente")
    }

    private fun formatDayLabel(dateIso: String, index: Int): String {
        if (index == 0) return "Hoje"
        if (index == 1) return "Amanhã"
        val inFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val outFmt = SimpleDateFormat("EEE, dd/MM", Locale("pt", "BR"))
        return runCatching {
            val d = inFmt.parse(dateIso) ?: return dateIso
            outFmt.format(d).replaceFirstChar { it.uppercase() }
        }.getOrDefault(dateIso)
    }

    internal fun mapWmoCondition(code: Int): WeatherConditionType = when (code) {
        0 -> WeatherConditionType.CLEAR
        1, 2 -> WeatherConditionType.PARTLY_CLOUDY
        3 -> WeatherConditionType.CLOUDY
        45, 48 -> WeatherConditionType.FOG
        51, 53, 55, 56, 57 -> WeatherConditionType.DRIZZLE
        61, 63, 80, 81 -> WeatherConditionType.RAIN
        65, 66, 67, 82 -> WeatherConditionType.HEAVY_RAIN
        95, 96, 99 -> WeatherConditionType.THUNDERSTORM
        else -> WeatherConditionType.PARTLY_CLOUDY
    }

    internal fun describeCondition(type: WeatherConditionType): String = when (type) {
        WeatherConditionType.CLEAR -> "Céu limpo"
        WeatherConditionType.PARTLY_CLOUDY -> "Parcialmente nublado"
        WeatherConditionType.CLOUDY -> "Nublado"
        WeatherConditionType.FOG -> "Neblina"
        WeatherConditionType.DRIZZLE -> "Garoa leve"
        WeatherConditionType.RAIN -> "Chuva"
        WeatherConditionType.HEAVY_RAIN -> "Chuva forte"
        WeatherConditionType.THUNDERSTORM -> "Tempestade"
    }

    companion object {
        private const val USER_AGENT = "RodaNorteAndroid/1.0 (https://rodanorte.app)"
        fun formatTemp(temp: Double): String = "${temp.roundToInt()}°C"
    }
}
