package com.example.core.ai

import android.util.Log
import com.example.core.network.DemandImpactLevel
import com.example.core.network.LocalEventNewsItem
import com.example.core.network.WeatherForecastReport
import com.example.domain.financial.DriverHeatmapReport
import com.example.domain.financial.MonthlyGoalAnalytics
import com.example.domain.financial.PeriodMetricsSummary
import com.example.domain.financial.VehicleIndicators
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.util.Locale

private const val TAG = "RodaNorteGeminiAI"

data class AiEventFilterDecision(
    val eventId: String,
    val driverActionTip: String,
    val recommendedHour: String?,
    val impactLevel: DemandImpactLevel
)

data class AiFilteredEventsResult(
    val filteredEvents: List<LocalEventNewsItem>,
    val totalRawCount: Int,
    val removedCount: Int,
    val headlineSummary: String
)

data class AiRecommendationCardData(
    val category: String,
    val title: String,
    val detail: String,
    val expectedImpactLabel: String
)

data class AiDriverAnalyticsReport(
    val efficiencyScore: Int,
    val executiveSummary: String,
    val strongestComboLabel: String,
    val leakageAlert: String,
    val recommendations: List<AiRecommendationCardData>,
    val generatedAtMillis: Long = System.currentTimeMillis()
)

data class MapsHotspotSuggestion(
    val name: String,
    val neighborhood: String,
    val peakWindow: String,
    val demandReason: String,
    val mapsSearchQuery: String
)

data class AiMapsHotspotsReport(
    val cityLabel: String,
    val summary: String,
    val hotspots: List<MapsHotspotSuggestion>,
    val generatedAtMillis: Long = System.currentTimeMillis()
)

sealed interface AiOperationResult<out T> {
    data class Success<T>(val data: T) : AiOperationResult<T>
    data class Error(val message: String) : AiOperationResult<Nothing>
}

/**
 * Serviço interno de IA via Firebase AI Logic (Gemini 3.8 Flash, sem chave de API no cliente):
 *  1) Filtro inteligente de eventos/notícias com prompt preciso para motoristas de app.
 *  2) Análise estratégica cruzada (plataformas x bairros x horários x custos x clima).
 */
class RodaNorteGeminiAiService {

    private val eventFilterModel by lazy {
        val schema = Schema.obj(
            properties = mapOf(
                "summaryHeadline" to Schema.string(
                    description = "Resumo curto em 1 frase (pt-BR) do cenário de eventos para o motorista hoje."
                ),
                "usefulEvents" to Schema.array(
                    description = "Somente eventos realmente úteis para motoristas de aplicativo (gera demanda, tarifa dinâmica, show, feira, jogo, trânsito ou alerta climático).",
                    items = Schema.obj(
                        properties = mapOf(
                            "eventId" to Schema.string(description = "ID exato do item recebido na entrada"),
                            "driverActionTip" to Schema.string(
                                description = "Dica prática direta para o motorista (máx. 110 caracteres), indicando onde posicionar ou qual cuidado ter."
                            ),
                            "recommendedHour" to Schema.string(
                                description = "Horário sugerido para ficar na região (ex: '19:30 - 23:00' ou 'Agora').",
                                nullable = true
                            ),
                            "impactLevel" to Schema.enumeration(
                                values = listOf("ALTA", "MODERADA", "NORMAL"),
                                description = "Nível de impacto esperado na demanda de corridas"
                            )
                        ),
                        optionalProperties = listOf("recommendedHour")
                    )
                )
            )
        )
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                temperature = 0.2f
                responseMimeType = "application/json"
                responseSchema = schema
            }
        )
    }

    private val analyticsModel by lazy {
        val schema = Schema.obj(
            properties = mapOf(
                "efficiencyScore" to Schema.integer(description = "Nota de 0 a 100 da eficiência operacional atual do motorista"),
                "executiveSummary" to Schema.string(description = "Diagnóstico direto em 2 frases sobre lucro real, custos e posicionamento"),
                "strongestComboLabel" to Schema.string(description = "Melhor combinação detectada (Ex: Uber • Nova Brasília • 20h-00h)"),
                "leakageAlert" to Schema.string(description = "Principal ponto de perda de lucro ou km vazio a corrigir imediatamente"),
                "recommendations" to Schema.array(
                    description = "Lista de 3 a 5 recomendações práticas cruzando plataformas, bairros, horários, custos e clima",
                    items = Schema.obj(
                        properties = mapOf(
                            "category" to Schema.string(description = "Plataforma, Bairro, Horário, Custo ou Clima"),
                            "title" to Schema.string(description = "Título curto e acionável"),
                            "detail" to Schema.string(description = "Explicação objetiva usando os números reais do motorista"),
                            "expectedImpactLabel" to Schema.string(description = "Ganho ou economia estimada (ex: '+R$ 0,45/km' ou 'Menos km vazio')")
                        )
                    )
                )
            )
        )
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                temperature = 0.3f
                responseMimeType = "application/json"
                responseSchema = schema
            }
        )
    }

    private val mapsHotspotsModel by lazy {
        val schema = Schema.obj(
            properties = mapOf(
                "summary" to Schema.string(description = "Resumo curto (1 frase) da estratégia de posicionamento no Google Maps para o horário atual na cidade."),
                "hotspots" to Schema.array(
                    description = "Lista de 4 a 6 polos reais de alta demanda na cidade (rodoviária, shoppings, hospitais, universidades, praças, corredores comerciais) para abrir no Google Maps.",
                    items = Schema.obj(
                        properties = mapOf(
                            "name" to Schema.string(description = "Nome do local ou polo de demanda"),
                            "neighborhood" to Schema.string(description = "Bairro ou região da cidade"),
                            "peakWindow" to Schema.string(description = "Melhor janela horária (ex: '18:00 - 22:30')"),
                            "demandReason" to Schema.string(description = "Motivo prático da alta demanda para motoristas de app"),
                            "mapsSearchQuery" to Schema.string(description = "Texto preciso de busca no Google Maps (Local, Cidade - UF)")
                        )
                    )
                )
            )
        )
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                temperature = 0.25f
                responseMimeType = "application/json"
                responseSchema = schema
            }
        )
    }

    suspend fun filterDriverUsefulEvents(
        cityLabel: String,
        currentHourLabel: String,
        rawEvents: List<LocalEventNewsItem>
    ): AiOperationResult<AiFilteredEventsResult> {
        if (rawEvents.isEmpty()) {
            return AiOperationResult.Success(
                AiFilteredEventsResult(
                    filteredEvents = emptyList(),
                    totalRawCount = 0,
                    removedCount = 0,
                    headlineSummary = "Nenhum evento local encontrado na busca atual para $cityLabel."
                )
            )
        }
        return try {
            val prompt = buildEventsFilterPrompt(cityLabel, currentHourLabel, rawEvents)
            val response = withTimeout(45_000L) {
                eventFilterModel.generateContent(prompt)
            }
            val jsonText = response.text
                ?: return AiOperationResult.Error("A IA retornou resposta vazia ao filtrar eventos.")
            val result = parseEventFilterJson(jsonText, rawEvents)
            AiOperationResult.Success(result)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Event filtering timed out", e)
            AiOperationResult.Error("Tempo limite excedido ao filtrar eventos com a IA. Tente atualizar novamente.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to filter driver events with Gemini AI", e)
            AiOperationResult.Error(e.localizedMessage ?: "Falha ao filtrar eventos via IA do Google.")
        }
    }

    suspend fun analyzeDriverPerformance(
        cityLabel: String,
        currentHourLabel: String,
        metrics: PeriodMetricsSummary?,
        monthly: MonthlyGoalAnalytics?,
        heatmap: DriverHeatmapReport?,
        vehicleIndicators: VehicleIndicators,
        weather: WeatherForecastReport?
    ): AiOperationResult<AiDriverAnalyticsReport> {
        return try {
            val prompt = buildDriverAnalysisPrompt(
                cityLabel = cityLabel,
                currentHourLabel = currentHourLabel,
                metrics = metrics,
                monthly = monthly,
                heatmap = heatmap,
                vehicleIndicators = vehicleIndicators,
                weather = weather
            )
            val response = withTimeout(60_000L) {
                analyticsModel.generateContent(prompt)
            }
            val jsonText = response.text
                ?: return AiOperationResult.Error("A IA retornou resposta vazia na análise.")
            val report = parseDriverAnalysisJson(jsonText)
            AiOperationResult.Success(report)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Driver analytics timed out", e)
            AiOperationResult.Error("A análise com IA excedeu 60s. Verifique sua conexão e tente novamente.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to analyze driver metrics with Gemini AI", e)
            AiOperationResult.Error(e.localizedMessage ?: "Erro ao gerar recomendações via IA do Google.")
        }
    }

    suspend fun suggestGoogleMapsHotspots(
        cityLabel: String,
        currentHourLabel: String,
        knownTopNeighborhoods: List<String>
    ): AiOperationResult<AiMapsHotspotsReport> {
        return try {
            val prompt = buildString {
                appendLine("Você é um especialista em mobilidade urbana e pontos de alta demanda para motoristas de aplicativo no Brasil.")
                appendLine("Cidade foco: $cityLabel | Horário atual: $currentHourLabel.")
                if (knownTopNeighborhoods.isNotEmpty()) {
                    appendLine("Bairros com bom histórico deste motorista: ${knownTopNeighborhoods.joinToString(", ")}.")
                }
                appendLine("Liste 5 pontos reais e estratégicos de $cityLabel (ex.: rodoviária, shoppings, centros comerciais, hospitais, faculdades, praças movimentadas) com boa chance de chamadas agora ou nas próximas horas, com o texto exato de busca para abrir no Google Maps.")
            }
            val response = withTimeout(45_000L) {
                mapsHotspotsModel.generateContent(prompt)
            }
            val jsonText = response.text
                ?: return AiOperationResult.Error("Resposta vazia ao buscar pontos quentes para o Google Maps.")
            val root = Json.parseToJsonElement(jsonText).jsonObject
            val summary = root["summary"]?.jsonPrimitive?.contentOrNull
                ?.takeIf { it.isNotBlank() }
                ?: "Pontos estratégicos sugeridos para $cityLabel no Google Maps."
            val spots = mutableListOf<MapsHotspotSuggestion>()
            root["hotspots"]?.jsonArray?.forEach { elem ->
                val obj = elem.jsonObject
                val name = obj["name"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: return@forEach
                spots.add(
                    MapsHotspotSuggestion(
                        name = name,
                        neighborhood = obj["neighborhood"]?.jsonPrimitive?.contentOrNull.orEmpty().ifBlank { cityLabel },
                        peakWindow = obj["peakWindow"]?.jsonPrimitive?.contentOrNull.orEmpty().ifBlank { "Agora" },
                        demandReason = obj["demandReason"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                        mapsSearchQuery = obj["mapsSearchQuery"]?.jsonPrimitive?.contentOrNull
                            ?.takeIf { it.isNotBlank() } ?: "$name, $cityLabel"
                    )
                )
            }
            AiOperationResult.Success(
                AiMapsHotspotsReport(
                    cityLabel = cityLabel,
                    summary = summary,
                    hotspots = spots
                )
            )
        } catch (e: TimeoutCancellationException) {
            AiOperationResult.Error("Tempo limite excedido ao consultar pontos quentes do Google Maps.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to suggest Google Maps hotspots", e)
            AiOperationResult.Error(e.localizedMessage ?: "Erro ao buscar pontos quentes via IA.")
        }
    }

    internal fun buildEventsFilterPrompt(
        cityLabel: String,
        currentHourLabel: String,
        rawEvents: List<LocalEventNewsItem>
    ): String = buildString {
        appendLine("Você é um analista operacional de mobilidade urbana especialista em demanda para motoristas de aplicativo (Uber, 99, inDrive) no Brasil.")
        appendLine("Cidade do motorista: $cityLabel | Horário local atual: $currentHourLabel.")
        appendLine()
        appendLine("TAREFA: Filtre rigorosamente a lista de notícias/eventos abaixo e mantenha APENAS os itens que tenham UTILIDADE PRÁTICA para um motorista de aplicativo.")
        appendLine("CRITÉRIOS PARA MANTER (útil):")
        appendLine("- Shows, festivais, rodeios, feiras, exposições, jogos, formaturas, cultos grandes ou eventos em praças/parques que geram pico de passageiros na entrada e saída.")
        appendLine("- Interdições de vias, obras em avenidas principais, alagamentos, temporais ou bloqueios de trânsito que afetam rotas ou disparam tarifa dinâmica.")
        appendLine("- Abertura de shoppings, hospitais, universidades ou grandes inaugurações com movimentação de público.")
        appendLine()
        appendLine("CRITÉRIOS PARA DESCARTAR (lixo/irrelevante):")
        appendLine("- Política partidária, fofoca, crime comum sem bloqueio de via, concursos genéricos, editais burocráticos, notícias antigas sem evento presencial ou de outra cidade distante.")
        appendLine()
        appendLine("Para cada item mantido, gere uma 'driverActionTip' curta e direta em português (ex.: 'Posicionar perto da Praça da Bíblia 30 min antes do término às 22h') e informe o 'recommendedHour' se identificável.")
        appendLine()
        appendLine("ITENS BRUTOS:")
        rawEvents.forEach { item ->
            appendLine("- id=${item.id} | titulo=\"${item.title}\" | fonte=${item.source} | categoria=${item.category} | horarioDetectado=${item.detectedTimeHint ?: "nenhum"} | publicado=${item.publishedLabel}")
        }
    }

    internal fun parseEventFilterJson(
        jsonString: String,
        rawEvents: List<LocalEventNewsItem>
    ): AiFilteredEventsResult {
        val root = Json.parseToJsonElement(jsonString).jsonObject
        val summary = root["summaryHeadline"]?.jsonPrimitive?.contentOrNull
            ?.takeIf { it.isNotBlank() }
            ?: "Filtro inteligente concluído para sua região."
        val array = root["usefulEvents"]?.jsonArray
        val rawById = rawEvents.associateBy { it.id }

        val enriched = mutableListOf<LocalEventNewsItem>()
        array?.forEach { element ->
            val obj = element.jsonObject
            val id = obj["eventId"]?.jsonPrimitive?.contentOrNull ?: return@forEach
            val original = rawById[id] ?: return@forEach
            val tip = obj["driverActionTip"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
            val recHour = obj["recommendedHour"]?.jsonPrimitive?.contentOrNull
                ?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
            val impactName = obj["impactLevel"]?.jsonPrimitive?.contentOrNull ?: original.demandImpact.name
            val impact = runCatching {
                DemandImpactLevel.valueOf(impactName)
            }.getOrDefault(original.demandImpact)

            enriched.add(
                original.copy(
                    demandImpact = impact,
                    detectedTimeHint = recHour?.let { "Janela IA: $it" } ?: original.detectedTimeHint,
                    aiDriverTip = tip,
                    aiVerifiedUseful = true
                )
            )
        }

        val removed = (rawEvents.size - enriched.size).coerceAtLeast(0)
        return AiFilteredEventsResult(
            filteredEvents = enriched,
            totalRawCount = rawEvents.size,
            removedCount = removed,
            headlineSummary = summary
        )
    }

    internal fun buildDriverAnalysisPrompt(
        cityLabel: String,
        currentHourLabel: String,
        metrics: PeriodMetricsSummary?,
        monthly: MonthlyGoalAnalytics?,
        heatmap: DriverHeatmapReport?,
        vehicleIndicators: VehicleIndicators,
        weather: WeatherForecastReport?
    ): String = buildString {
        appendLine("Você é um consultor financeiro e estratégico sênior para motoristas de aplicativo no Brasil (RodaNorte AI).")
        appendLine("Cidade: $cityLabel | Hora atual: $currentHourLabel.")
        appendLine("Analise os dados REAIS cruzados abaixo (plataformas, bairros, faixas horárias, custos do veículo, metas e clima) e entregue recomendações cirúrgicas em português do Brasil.")
        appendLine("NUNCA invente corridas ou valores que não estejam nos dados; se algum histórico ainda estiver zerado, oriente exatamente o próximo passo operacional para maximizar o lucro real.")
        appendLine()

        appendLine("=== RESUMO DO PERÍODO (${metrics?.label ?: "Hoje"}) ===")
        if (metrics != null) {
            appendLine("Corridas: ${metrics.ridesCount} | Bruto: R$ ${fmt(metrics.grossRevenueBrl)} | Líquido app: R$ ${fmt(metrics.netRideEarningsBrl)} | Custos: R$ ${fmt(metrics.estimatedCostsBrl)} | Lucro Real: R$ ${fmt(metrics.realNetProfitBrl)}")
            appendLine("R$/km: ${metrics.earningsPerKmBrl?.let { fmt(it) } ?: "N/D"} | R$/h: ${metrics.earningsPerHourBrl?.let { fmt(it) } ?: "N/D"} | Margem: ${metrics.profitMarginPercent?.let { "${fmt(it)}%" } ?: "N/D"} | Km total: ${fmt(metrics.totalDistanceKm)} | Km vazio: ${fmt(metrics.emptyKm)}")
            appendLine("Cobertura custos fixos: ${metrics.fixedCostsCoveragePercent?.let { "${fmt(it)}%" } ?: "N/D"} (Fixo acumulado: R$ ${fmt(metrics.fixedCostsAccumulatedBrl)})")
            if (metrics.platformBreakdowns.isNotEmpty()) {
                appendLine("Plataformas no período:")
                metrics.platformBreakdowns.forEach { p ->
                    appendLine("  - ${p.displayName}: ${p.ridesCount} corridas (${fmt(p.sharePercent)}%), Líquido R$ ${fmt(p.netEarningsBrl)}, Lucro Real R$ ${fmt(p.realNetProfitBrl)}")
                }
            }
        } else {
            appendLine("Sem corridas no período selecionado.")
        }

        appendLine()
        appendLine("=== VEÍCULO E CUSTO REAL ===")
        appendLine("Propulsão: ${vehicleIndicators.propulsionType.name} | Custo/km: ${vehicleIndicators.costPerKmBrl?.let { "R$ ${fmt(it)}" } ?: "N/D"} | Eficiência: ${vehicleIndicators.averageConsumptionKmPerL?.let { "${fmt(it)} ${vehicleIndicators.efficiencyUnitLabel}" } ?: "N/D"}")

        if (monthly != null) {
            appendLine()
            appendLine("=== META MENSAL & RITMO ===")
            appendLine("Meta mensal: R$ ${fmt(monthly.monthlyGoalBrl)} | Meta hoje ajustada: R$ ${fmt(monthly.adjustedDailyGoalTodayBrl)} | Ganho hoje: R$ ${fmt(monthly.todayEarnedBrl)} | Projeção fim do mês: R$ ${fmt(monthly.projectedMonthEndBrl)} (${fmt(monthly.projectedAttainmentPercent)}%) | Ritmo: ${monthly.paceStatus.name}")
        }

        if (heatmap != null) {
            appendLine()
            appendLine("=== MAPA DE CALOR (BAIRROS × HORÁRIOS × PLATAFORMA) ===")
            appendLine("Corridas analisadas: ${heatmap.complexStats.analyzedRidesCount} | Ticket médio: R$ ${fmt(heatmap.complexStats.avgTicketBrl)} | Taxa aceitação: ${heatmap.complexStats.acceptanceRatePct?.let { "${fmt(it)}%" } ?: "N/D"} | Melhor dia: ${heatmap.complexStats.bestWeekdayLabel ?: "N/D"} | Melhor plataforma R$/km: ${heatmap.complexStats.bestPlatformLabel ?: "N/D"} (${heatmap.complexStats.bestPlatformPerKmBrl?.let { "R$ ${fmt(it)}/km" } ?: "N/D"})")
            if (heatmap.bestTimeSlots.isNotEmpty()) {
                appendLine("Melhores horários: " + heatmap.bestTimeSlots.joinToString("; ") { "${it.slotLabel}: R$ ${fmt(it.avgPerHourBrl)}/h, R$ ${fmt(it.avgPerKmBrl)}/km (${it.ridesCount} corr.)" })
            }
            if (heatmap.worstTimeSlots.isNotEmpty()) {
                appendLine("Piores horários: " + heatmap.worstTimeSlots.joinToString("; ") { "${it.slotLabel}: R$ ${fmt(it.avgPerHourBrl)}/h, R$ ${fmt(it.avgPerKmBrl)}/km" })
            }
            if (heatmap.bestNeighborhoods.isNotEmpty()) {
                appendLine("Melhores bairros: " + heatmap.bestNeighborhoods.joinToString("; ") { "${it.name} (${it.riskLevel.name}): score ${it.heatScore}, R$ ${fmt(it.avgPerKmBrl)}/km, ${it.ridesCount} corr." })
            }
            if (heatmap.worstNeighborhoods.isNotEmpty()) {
                appendLine("Piores bairros: " + heatmap.worstNeighborhoods.joinToString("; ") { "${it.name} (${it.riskLevel.name}): score ${it.heatScore}, R$ ${fmt(it.avgPerKmBrl)}/km" })
            }
        }

        if (weather != null) {
            appendLine()
            appendLine("=== CLIMA & DEMANDA ATUAL ===")
            appendLine("Temp: ${fmt(weather.currentTempC)}°C (${weather.currentDescription}) | Alerta chuva: ${weather.rainDemandInsight.headline} (${weather.rainDemandInsight.impactLevel.label})")
        }
    }

    internal fun parseDriverAnalysisJson(jsonString: String): AiDriverAnalyticsReport {
        val root = Json.parseToJsonElement(jsonString).jsonObject
        val score = (root["efficiencyScore"]?.jsonPrimitive?.intOrNull ?: 70).coerceIn(0, 100)
        val summary = root["executiveSummary"]?.jsonPrimitive?.contentOrNull
            ?.takeIf { it.isNotBlank() }
            ?: "Análise concluída com base nos seus registros."
        val combo = root["strongestComboLabel"]?.jsonPrimitive?.contentOrNull
            ?.takeIf { it.isNotBlank() }
            ?: "Combine horários de pico com bairros seguros"
        val leakage = root["leakageAlert"]?.jsonPrimitive?.contentOrNull
            ?.takeIf { it.isNotBlank() }
            ?: "Monitore km vazio e custos fixos diários."

        val recArray = root["recommendations"]?.jsonArray
        val recs = mutableListOf<AiRecommendationCardData>()
        recArray?.forEach { element ->
            val item = element.jsonObject
            recs.add(
                AiRecommendationCardData(
                    category = item["category"]?.jsonPrimitive?.contentOrNull ?: "Estratégia",
                    title = item["title"]?.jsonPrimitive?.contentOrNull ?: "Ajuste operacional",
                    detail = item["detail"]?.jsonPrimitive?.contentOrNull ?: "",
                    expectedImpactLabel = item["expectedImpactLabel"]?.jsonPrimitive?.contentOrNull ?: "Otimização"
                )
            )
        }

        return AiDriverAnalyticsReport(
            efficiencyScore = score,
            executiveSummary = summary,
            strongestComboLabel = combo,
            leakageAlert = leakage,
            recommendations = recs
        )
    }

    private fun fmt(v: Double): String = "%.2f".format(Locale.US, v)
}
