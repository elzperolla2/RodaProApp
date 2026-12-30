package com.example.domain.financial

import com.example.data.local.ExpenseEntity
import com.example.data.local.FuelingEntity
import com.example.data.local.JourneyEntity
import com.example.data.local.RideEntity
import com.example.data.local.VehicleProfileEntity
import com.example.domain.rides.RideEvaluationConfig
import com.example.domain.rides.RideRecordState
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Filtros de período do dashboard financeiro (sub-aba Resumo).
 *
 * O pedido original falava em "2–3 dias"; o filtro foi fechado como
 * [ULTIMOS_3_DIAS] ("Últimos 3 dias", incluindo hoje) para a janela ter
 * tamanho fixo e comparável com os 3 dias anteriores. Janela móvel de
 * tamanho variável ("2 ou 3") impediria variação honesta entre períodos.
 */
enum class FinancePeriodFilter(val label: String) {
    HOJE("Hoje"),
    ONTEM("Ontem"),
    ANTEONTEM("Anteontem"),
    ULTIMOS_3_DIAS("Últimos 3 dias"),
    ULTIMOS_7_DIAS("Últimos 7 dias"),
    MES_ATUAL("Mês atual")
}

/**
 * Resumo do dashboard financeiro de um período.
 *
 * Todo o dinheiro vem de [FinancialEngine.calculatePeriodMetrics] aplicado
 * à janela do período (e à janela anterior, para a variação): este arquivo
 * só recorta janelas e deriva razões, nunca recalcula custo/lucro por fora.
 *
 * Razões (R$/h, R$/km, R$/corrida) usam o líquido real como numerador e
 * são `null` sem base real (sem turno, sem km, sem corrida) — a tela mostra
 * "--" em vez de inventar número. [variationPercent] é `null` quando o
 * período anterior não teve lucro positivo (nunca infinito/NaN).
 */
data class FinanceDashboardSummary(
    val period: FinancePeriodFilter,
    /** Rótulo do período com o intervalo, ex.: "Últimos 7 dias • 22/12–28/12". */
    val periodLabel: String,
    val windowStartMillis: Long,
    /** Fim da janela usado no motor: agora (período parcial) ou virada do dia. */
    val windowEndMillis: Long,
    /** Dias corridos do período (base das médias por dia). */
    val daysCount: Int,
    /** Faturamento bruto das plataformas. */
    val grossRevenueBrl: Double,
    /** Repasse líquido das plataformas (bruto menos taxa já retida). */
    val netRideEarningsBrl: Double,
    /** Custos totais do período (variável + fixo aplicado + gastos extras). */
    val totalCostsBrl: Double,
    /** Composição: custo variável por km (energia/manutenção/pneus/depreciação). */
    val variableCostsBrl: Double,
    /** Composição: custo fixo rateado efetivamente aplicado no período. */
    val fixedCostsBrl: Double,
    /** Composição: gastos extras lançados no período. */
    val extraExpensesBrl: Double,
    /** Líquido real: repasse menos todos os custos. */
    val realNetProfitBrl: Double,
    val ridesCount: Int,
    val distanceKm: Double,
    /**
     * Tempo ativo de turno na janela (descontadas as pausas), ou `null`
     * quando não há turno registrado no período.
     */
    val tempoAtivoMillis: Long?,
    /** Líquido real por hora ativa; `null` sem turno/tempo ativo. */
    val profitPerHourBrl: Double?,
    /** Líquido real por km; `null` sem km registrado. */
    val profitPerKmBrl: Double?,
    /** Líquido real por corrida; `null` sem corridas. */
    val profitPerRideBrl: Double?,
    /** Corridas por dia corrido do período. */
    val ridesPerDay: Double,
    /** Líquido real por dia corrido do período. */
    val profitPerDayBrl: Double,
    /** Variação % do líquido real vs. período anterior; `null` sem base. */
    val variationPercent: Double?,
    /** Líquido real do período anterior (base da variação). */
    val previousRealNetProfitBrl: Double,
    /** Rótulo do período de comparação, ex.: "ontem (dia inteiro)". */
    val previousPeriodLabel: String,
    /** Houve corrida, turno, km ou gasto no período. */
    val hasActivity: Boolean
)

/**
 * Janela de um período e da sua comparação. [endExclusiveMillis] é o limite
 * de recorte dos registros; [engineNowMillis] é o "agora" passado ao motor
 * (fim da janela): agora nos períodos parciais, virada do dia nos fechados.
 */
data class FinancePeriodWindow(
    val startMillis: Long,
    val endExclusiveMillis: Long,
    val engineNowMillis: Long,
    val daysCount: Int,
    val previousStartMillis: Long,
    val previousEndExclusiveMillis: Long,
    val previousEngineNowMillis: Long,
    val previousLabel: String
)

/**
 * Agrega o dashboard financeiro por período delegando o dinheiro ao
 * [FinancialEngine]. Regras de recorte:
 *
 * - Corridas "tocadas" nunca entram; gastos extras entram na janela deles.
 * - Abastecimentos NÃO são filtrados por janela nem somados como caixa:
 *   vão inteiros ao motor, que os usa só para o custo por km (mesma regra
 *   das métricas e do calendário existentes).
 * - Turnos entram pela data de início na janela (convenção atual do app);
 *   o tempo ativo é o [FinancialEngine.workedMillisOf] recortado à janela.
 * - Comparações: hoje (parcial) vs. ontem inteiro; ontem vs. anteontem;
 *   anteontem vs. dia anterior; últimos 3/7 dias vs. os 3/7 anteriores;
 *   mês atual vs. mesmo trecho do mês anterior.
 */
class FinanceDashboardAggregator(
    private val financialEngine: FinancialEngine = FinancialEngine()
) {

    fun aggregate(
        period: FinancePeriodFilter,
        rides: List<RideEntity>,
        journeys: List<JourneyEntity>,
        fuelings: List<FuelingEntity>,
        vehicleProfile: VehicleProfileEntity?,
        costConfig: RideEvaluationConfig? = null,
        expenses: List<ExpenseEntity> = emptyList(),
        nowMillis: Long = System.currentTimeMillis()
    ): FinanceDashboardSummary {
        val window = windowFor(period, nowMillis)
        val current = metricsForWindow(
            label = period.label,
            rides = rides,
            journeys = journeys,
            fuelings = fuelings,
            vehicleProfile = vehicleProfile,
            costConfig = costConfig,
            expenses = expenses,
            startMillis = window.startMillis,
            endExclusiveMillis = window.endExclusiveMillis,
            engineNowMillis = window.engineNowMillis
        )
        val previous = metricsForWindow(
            label = window.previousLabel,
            rides = rides,
            journeys = journeys,
            fuelings = fuelings,
            vehicleProfile = vehicleProfile,
            costConfig = costConfig,
            expenses = expenses,
            startMillis = window.previousStartMillis,
            endExclusiveMillis = window.previousEndExclusiveMillis,
            engineNowMillis = window.previousEngineNowMillis
        )

        val metrics = current.metrics
        val realNet = metrics.realNetProfitBrl
        val previousRealNet = previous.metrics.realNetProfitBrl

        // Composição derivada do total do motor: o fixo só entra se a
        // configuração manda incluí-lo (o motor expõe o acumulado sempre).
        val appliedFixedCosts = if (costConfig == null || costConfig.includeFixedCost) {
            metrics.fixedCostsAccumulatedBrl
        } else {
            0.0
        }
        val variableCosts = (
            metrics.estimatedCostsBrl - appliedFixedCosts - metrics.extraExpensesBrl +
                metrics.overlappingExpensesSavedBrl
            ).coerceAtLeast(0.0)

        val tempoAtivoMillis = if (current.journeysInWindow.isEmpty()) {
            null
        } else {
            current.journeysInWindow.sumOf { journey ->
                financialEngine.workedMillisOf(
                    journey = journey,
                    windowStartMillis = window.startMillis,
                    windowEndMillis = window.engineNowMillis
                )
            }
        }

        val days = window.daysCount.coerceAtLeast(1)
        return FinanceDashboardSummary(
            period = period,
            periodLabel = periodLabel(period, window),
            windowStartMillis = window.startMillis,
            windowEndMillis = window.engineNowMillis,
            daysCount = days,
            grossRevenueBrl = metrics.grossRevenueBrl,
            netRideEarningsBrl = metrics.netRideEarningsBrl,
            totalCostsBrl = metrics.estimatedCostsBrl,
            variableCostsBrl = variableCosts,
            fixedCostsBrl = appliedFixedCosts,
            extraExpensesBrl = metrics.extraExpensesBrl,
            realNetProfitBrl = realNet,
            ridesCount = metrics.ridesCount,
            distanceKm = metrics.totalDistanceKm,
            tempoAtivoMillis = tempoAtivoMillis,
            profitPerHourBrl = tempoAtivoMillis
                ?.takeIf { it > 0L }
                ?.let { realNet / (it / 3_600_000.0) },
            profitPerKmBrl = if (metrics.totalDistanceKm > 0.0) {
                realNet / metrics.totalDistanceKm
            } else {
                null
            },
            profitPerRideBrl = if (metrics.ridesCount > 0) {
                realNet / metrics.ridesCount
            } else {
                null
            },
            ridesPerDay = metrics.ridesCount.toDouble() / days,
            profitPerDayBrl = realNet / days,
            variationPercent = if (previousRealNet > 0.0) {
                ((realNet - previousRealNet) / previousRealNet) * 100.0
            } else {
                null
            },
            previousRealNetProfitBrl = previousRealNet,
            previousPeriodLabel = window.previousLabel,
            hasActivity = metrics.ridesCount > 0 ||
                current.journeysInWindow.isNotEmpty() ||
                current.expensesInWindow.isNotEmpty() ||
                metrics.totalDistanceKm > 0.0
        )
    }

    /** Janela do período e da comparação, em horário local do aparelho. */
    fun windowFor(period: FinancePeriodFilter, nowMillis: Long): FinancePeriodWindow {
        val todayStart = startOfDay(nowMillis)
        return when (period) {
            FinancePeriodFilter.HOJE -> FinancePeriodWindow(
                startMillis = todayStart,
                endExclusiveMillis = nowMillis + 1,
                engineNowMillis = nowMillis,
                daysCount = 1,
                previousStartMillis = addDays(todayStart, -1),
                previousEndExclusiveMillis = todayStart,
                previousEngineNowMillis = todayStart,
                previousLabel = "ontem (dia inteiro)"
            )
            FinancePeriodFilter.ONTEM -> FinancePeriodWindow(
                startMillis = addDays(todayStart, -1),
                endExclusiveMillis = todayStart,
                engineNowMillis = todayStart,
                daysCount = 1,
                previousStartMillis = addDays(todayStart, -2),
                previousEndExclusiveMillis = addDays(todayStart, -1),
                previousEngineNowMillis = addDays(todayStart, -1),
                previousLabel = "anteontem"
            )
            FinancePeriodFilter.ANTEONTEM -> FinancePeriodWindow(
                startMillis = addDays(todayStart, -2),
                endExclusiveMillis = addDays(todayStart, -1),
                engineNowMillis = addDays(todayStart, -1),
                daysCount = 1,
                previousStartMillis = addDays(todayStart, -3),
                previousEndExclusiveMillis = addDays(todayStart, -2),
                previousEngineNowMillis = addDays(todayStart, -2),
                previousLabel = "dia anterior (${shortDate(addDays(todayStart, -3))})"
            )
            FinancePeriodFilter.ULTIMOS_3_DIAS -> rollingWindow(
                todayStart = todayStart,
                nowMillis = nowMillis,
                days = 3,
                previousLabel = "3 dias anteriores"
            )
            FinancePeriodFilter.ULTIMOS_7_DIAS -> rollingWindow(
                todayStart = todayStart,
                nowMillis = nowMillis,
                days = 7,
                previousLabel = "7 dias anteriores"
            )
            FinancePeriodFilter.MES_ATUAL -> {
                val monthStart = Calendar.getInstance().apply {
                    timeInMillis = nowMillis
                    set(Calendar.DAY_OF_MONTH, 1)
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                val previousMonthStart = Calendar.getInstance().apply {
                    timeInMillis = monthStart
                    add(Calendar.MONTH, -1)
                }.timeInMillis
                // Mesmo trecho: do dia 1 até o mesmo dia/hora do mês anterior.
                val previousEnd = Calendar.getInstance().apply {
                    timeInMillis = nowMillis
                    add(Calendar.MONTH, -1)
                }.timeInMillis
                val dayOfMonth = Calendar.getInstance().apply { timeInMillis = nowMillis }
                    .get(Calendar.DAY_OF_MONTH)
                FinancePeriodWindow(
                    startMillis = monthStart,
                    endExclusiveMillis = nowMillis + 1,
                    engineNowMillis = nowMillis,
                    daysCount = dayOfMonth,
                    previousStartMillis = previousMonthStart,
                    previousEndExclusiveMillis = previousEnd + 1,
                    previousEngineNowMillis = previousEnd,
                    previousLabel = "mesmo trecho do mês anterior"
                )
            }
        }
    }

    private fun rollingWindow(
        todayStart: Long,
        nowMillis: Long,
        days: Int,
        previousLabel: String
    ): FinancePeriodWindow {
        val start = addDays(todayStart, -(days - 1))
        return FinancePeriodWindow(
            startMillis = start,
            endExclusiveMillis = nowMillis + 1,
            engineNowMillis = nowMillis,
            daysCount = days,
            previousStartMillis = addDays(start, -days),
            previousEndExclusiveMillis = start,
            previousEngineNowMillis = start,
            previousLabel = previousLabel
        )
    }

    private data class WindowMetrics(
        val metrics: PeriodMetricsSummary,
        val journeysInWindow: List<JourneyEntity>,
        val expensesInWindow: List<ExpenseEntity>
    )

    private fun metricsForWindow(
        label: String,
        rides: List<RideEntity>,
        journeys: List<JourneyEntity>,
        fuelings: List<FuelingEntity>,
        vehicleProfile: VehicleProfileEntity?,
        costConfig: RideEvaluationConfig?,
        expenses: List<ExpenseEntity>,
        startMillis: Long,
        endExclusiveMillis: Long,
        engineNowMillis: Long
    ): WindowMetrics {
        val ridesInWindow = rides.filter {
            it.rideState != RideRecordState.TOCADA.name &&
                it.timestampMillis in startMillis until endExclusiveMillis
        }
        val journeysInWindow = journeys.filter {
            it.startedAtMillis in startMillis until endExclusiveMillis
        }
        val expensesInWindow = expenses.filter {
            it.timestampMillis in startMillis until endExclusiveMillis
        }
        val metrics = financialEngine.calculatePeriodMetrics(
            label = label,
            rides = ridesInWindow,
            journeys = journeysInWindow,
            // Sem recorte: abastecimento alimenta o custo por km, não é caixa.
            fuelings = fuelings,
            vehicleProfile = vehicleProfile,
            costConfig = costConfig,
            nowMillis = engineNowMillis,
            expenses = expensesInWindow
        )
        return WindowMetrics(metrics, journeysInWindow, expensesInWindow)
    }

    private fun periodLabel(period: FinancePeriodFilter, window: FinancePeriodWindow): String {
        val start = shortDate(window.startMillis)
        // Último dia exibido: hoje nos períodos parciais, o dia fechado nos demais.
        val lastDayMillis = when (period) {
            FinancePeriodFilter.ONTEM, FinancePeriodFilter.ANTEONTEM ->
                window.endExclusiveMillis - 1
            else -> window.engineNowMillis
        }
        val end = shortDate(lastDayMillis)
        return if (start == end) {
            "${period.label} • $start"
        } else {
            "${period.label} • $start–$end"
        }
    }

    private fun startOfDay(millis: Long): Long = Calendar.getInstance().apply {
        timeInMillis = millis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun addDays(dayStartMillis: Long, days: Int): Long =
        Calendar.getInstance().apply {
            timeInMillis = dayStartMillis
            add(Calendar.DAY_OF_MONTH, days)
        }.timeInMillis

    private fun shortDate(millis: Long): String =
        SimpleDateFormat("dd/MM", Locale("pt", "BR")).format(millis)
}
