package com.example.ui.home

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Thunderstorm
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbCloudy
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.network.WeatherConditionType
import com.example.data.local.JourneyStatus
import com.example.ui.components.AutoShrinkText
import com.example.ui.components.QuickActionIconBadge
import com.example.ui.components.RodaFormatters
import com.example.ui.components.RodaNorteTowersEmblem
import com.example.ui.sections.RadarUiState
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.AlertRed
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.CardNavy
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.CockpitGradientStart
import com.example.ui.theme.MetricHeroNumberStyle
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.RodaPurple
import com.example.ui.theme.RodaPurpleBorder
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.RoseAccent
import com.example.ui.theme.RoseAccentLight
import com.example.ui.theme.SkyAccent
import com.example.ui.theme.SkyAccentLight
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WeatherGradientStart

/**
 * Cabeçalho, Cockpit de Hoje, clima compacto e ações rápidas da Início.
 *
 * Escala real do aparelho (384x824dp, fonte 1,15) é o caso principal;
 * [compact] entra na fonte 1,3 ou na largura de 360dp: somem subtítulos
 * e períodos do clima e o gauge encolhe — valor nunca é cortado. O meio
 * da tela rola (HomeScreen), então nenhum bloco precisa caber à força:
 * nada se sobrepõe e nada trunca. Margem lateral única de 16dp (na
 * HomeScreen), padding de card 14h/12v, títulos de 16sp.
 */

@Composable
internal fun HomeHeader(
    driverName: String,
    cityLabel: String,
    journeyStatus: JourneyStatus,
    unreadNotifications: Int,
    pulse: State<Float>,
    compact: Boolean = false,
    dense: Boolean = false,
    onSettingsClick: () -> Unit,
    onNotificationsClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (dense) 48.dp else 54.dp)
            .testTag("home_header"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            RodaNorteTowersEmblem(size = if (dense || compact) 38.dp else 40.dp)
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                // Saudação de 18sp sempre em 1 linha: nome longo encolhe a
                // fonte (auto-shrink), nunca trunca com reticências.
                AutoShrinkText(
                    text = "Olá, $driverName",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 18.sp,
                        lineHeight = 21.sp,
                        letterSpacing = 0.sp
                    ),
                    color = TextPrimary,
                    minFontSizeSp = 11f,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    when (journeyStatus) {
                        JourneyStatus.ACTIVE -> {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    // Pulso do cabecalho remapeado p/ 0,65-1,0 (nunca apaga).
                                    .graphicsLayer {
                                        alpha = 0.65f + 0.35f *
                                            ((pulse.value - 0.45f) / 0.55f)
                                                .coerceIn(0f, 1f)
                                    }
                                    .background(ProfitGreen, CircleShape)
                            )
                            AutoShrinkText(
                                text = "Em turno • $cityLabel",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                    lineHeight = 14.sp,
                                    letterSpacing = 0.sp
                                ),
                                color = ProfitGreen,
                                minFontSizeSp = 9.5f,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        JourneyStatus.PAUSED -> {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .background(AlertAmber, CircleShape)
                            )
                            AutoShrinkText(
                                text = "Turno pausado • $cityLabel",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                    lineHeight = 14.sp,
                                    letterSpacing = 0.sp
                                ),
                                color = AlertAmber,
                                minFontSizeSp = 9.5f,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        else -> {
                            AutoShrinkText(
                                text = cityLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                    lineHeight = 14.sp,
                                    letterSpacing = 0.sp
                                ),
                                color = TextSecondary,
                                minFontSizeSp = 9.5f,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(
                shape = CircleShape,
                color = CardNavy,
                border = BorderStroke(1.dp, BorderNavy),
                modifier = Modifier.size(48.dp)
            ) {
                IconButton(
                    onClick = onNotificationsClick,
                    modifier = Modifier.testTag("home_notifications_button")
                ) {
                    BadgedBox(
                        badge = {
                            if (unreadNotifications > 0) {
                                Badge(containerColor = RodaYellow, contentColor = MidnightBg) {
                                    Text(unreadNotifications.toString())
                                }
                            }
                        }
                    ) {
                        Icon(
                            Icons.Filled.Notifications,
                            contentDescription = "Notificações",
                            tint = TextPrimary
                        )
                    }
                }
            }
            Surface(
                shape = CircleShape,
                color = CardNavy,
                border = BorderStroke(1.2.dp, RodaYellow.copy(alpha = 0.65f)),
                modifier = Modifier.size(48.dp)
            ) {
                IconButton(
                    onClick = onSettingsClick,
                    modifier = Modifier.testTag("home_settings_button")
                ) {
                    Icon(
                        Icons.Filled.Settings,
                        contentDescription = "Configurações",
                        tint = RodaYellow
                    )
                }
            }
        }
    }
}

@Composable
internal fun HeroTodayPanelCard(
    uiState: HomeUiState,
    totalTodayWorkedMs: Long,
    pulse: State<Float>,
    reducedMotion: Boolean,
    compact: Boolean,
    dense: Boolean = false,
    onOpenMetrics: () -> Unit,
    onEditGoalClick: () -> Unit,
    onCostPerKmClick: () -> Unit = {}
) {
    val fin = uiState.financialSummary
    val netProfit = fin.coverage.realNetProfitBrl
    val dailyTarget = uiState.monthlyAnalytics?.adjustedDailyGoalTodayBrl
        ?: uiState.goalConfig.dailyGoalBrl
    val todayEarned = uiState.monthlyAnalytics?.todayEarnedBrl
        ?: fin.todayNetRideEarningsBrl
    val rawProgress = if (dailyTarget > 0.0) {
        (todayEarned / dailyTarget).toFloat().coerceIn(0f, 1f)
    } else {
        0f
    }
    // B2: progresso como State<Float> lido só no Canvas da meta (sem
    // recompor o card a cada frame); 500ms FastOutSlowIn, snap com
    // redução de movimento. Cor/percentual usam o valor instantâneo.
    val animatedGoalProgress = animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = if (reducedMotion) {
            snap()
        } else {
            tween(durationMillis = 500, easing = FastOutSlowInEasing)
        },
        label = "home_daily_goal_progress"
    )
    val goalPct = if (dailyTarget > 0.0) {
        ((todayEarned / dailyTarget) * 100.0).toInt().coerceAtLeast(0)
    } else {
        0
    }

    val openJourney = uiState.currentOpenJourney
    val liveDistanceKm = maxOf(
        fin.todayDistanceKm,
        openJourney?.gpsDistanceKm ?: 0.0,
        uiState.liveGpsTelemetry.sessionGpsKm
    )
    val workedHours = totalTodayWorkedMs / 3_600_000.0
    val hasValidTime = totalTodayWorkedMs >= 60_000L
    // Média R$/km (mini-card): repasse líquido/km, definição existente.
    val perKmToday = if (liveDistanceKm > 0.1) {
        fin.todayNetRideEarningsBrl / liveDistanceKm
    } else {
        null
    }
    // Gauge: lucro REAL/km (líquido real depois dos custos), não repasse/km.
    val profitPerKmToday = if (liveDistanceKm > 0.1 && fin.todayRidesCount > 0) {
        netProfit / liveDistanceKm
    } else {
        null
    }
    val perHourToday = if (hasValidTime && fin.todayNetRideEarningsBrl > 0.0) {
        fin.todayNetRideEarningsBrl / workedHours
    } else {
        null
    }
    val avgPerRide = if (fin.todayRidesCount > 0) {
        fin.todayNetRideEarningsBrl / fin.todayRidesCount
    } else {
        null
    }
    val costPerKm = if (liveDistanceKm > 0.1) {
        fin.coverage.accumulatedCostsBrl.coerceAtLeast(0.0) / liveDistanceKm
    } else {
        null
    }
    val sparklineValues = remember(uiState.dayRides) {
        cockpitSparklinePerHour(uiState.dayRides)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_financial_panel"),
        shape = RoundedCornerShape(20.dp),
        color = CardNavy,
        border = BorderStroke(1.dp, RodaPurpleBorder.copy(alpha = 0.48f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(colors = listOf(CockpitGradientStart, CardNavy))
                )
                .padding(
                    horizontal = 14.dp,
                    vertical = if (dense) 8.dp else 12.dp
                ),
            verticalArrangement = Arrangement.spacedBy(
                when {
                    dense -> 6.dp
                    compact -> 8.dp
                    else -> 10.dp
                }
            )
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        Icons.Outlined.AccountBalanceWallet,
                        contentDescription = null,
                        tint = RodaYellow,
                        modifier = Modifier.size(20.dp)
                    )
                    AutoShrinkText(
                        text = "Cockpit de Hoje",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = if (compact) 15.sp else 16.sp,
                            lineHeight = 19.sp,
                            letterSpacing = 0.sp
                        ),
                        color = TextPrimary,
                        minFontSizeSp = 11f,
                        modifier = Modifier.weight(1f)
                    )
                }
                // Custo/km na linha do título (acesso preservado ao grupo
                // "Meu carro e custos", sem duplicar dado): visual de
                // 32dp dentro de alvo de toque de 48dp, com gap de 8dp do
                // título e sem espremer contra a borda do card.
                Box(
                    modifier = Modifier
                        .height(if (dense) 34.dp else 48.dp)
                        .clip(RoundedCornerShape(50))
                        .clickable { onCostPerKmClick() }
                        .semantics {
                            role = Role.Button
                            contentDescription =
                                "Custo por quilômetro: " +
                                    (costPerKm?.let { RodaFormatters.brl(it) }
                                        ?: "sem dados") +
                                    ". Abrir Meu carro e custos"
                        }
                        .testTag("home_cost_per_km_pill"),
                    contentAlignment = Alignment.Center
                ) {
                    CockpitInlinePill(
                        fillText = false,
                        label = "Custo/km",
                        value = costPerKm?.let { RodaFormatters.brl(it) } ?: "--",
                        accent = RodaYellow,
                        pillHeight = if (dense) 26.dp else 32.dp
                    )
                }
            }

            // Linha principal: faturamento à esquerda + gauge à direita.
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(
                        if (dense) 2.dp else 5.dp
                    )
                ) {
                    // Rótulo inteiro sempre em 1 linha: tracking curto e
                    // auto-shrink da fonte, nunca reticências.
                    AutoShrinkText(
                        text = "FATURAMENTO BRUTO HOJE",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.5.sp,
                            lineHeight = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.3.sp
                        ),
                        color = TextSecondary,
                        minFontSizeSp = 8.5f,
                        modifier = Modifier.fillMaxWidth()
                    )
                    // Valor grande nunca corta: a fonte encolhe pela largura
                    // real da coluna (360dp e fonte ampliada inclusos).
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val valueText = RodaFormatters.brl(fin.todayGrossRevenueBrl)
                        val fontScale = LocalDensity.current.fontScale
                        // Fonte proporcional com digitos tabulares
                        // (tnum): a virgula cola no digito, sem o avanco
                        // fixo da mono que afastava ",69". Tracking
                        // levemente negativo; teto de 32sp.
                        val fitSp = (maxWidth.value / (valueText.length * 0.56f) / fontScale)
                            .coerceIn(19f, if (dense) 23f else 32f)
                        Text(
                            text = valueText,
                            style = MetricHeroNumberStyle.copy(
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = fitSp.sp,
                                lineHeight = (fitSp * 1.12f).sp,
                                letterSpacing = (-0.5).sp,
                                // Sem tnum: digitos proporcionais e a
                                // virgula colada no digito anterior.
                                fontFeatureSettings = ""
                            ),
                            softWrap = false,
                            color = if (fin.todayGrossRevenueBrl > 0.0) {
                                RodaYellow
                            } else {
                                TextPrimary
                            },
                            maxLines = 1
                        )
                    }
                    // Só "Líquido real: R$ X", sem sufixo de gastos
                    // duplicado (gasto já vive no tile "+ Gasto");
                    // auto-shrink: valor monetário nunca vira reticências.
                    AutoShrinkText(
                        text = "Líquido real: ${RodaFormatters.brl(netProfit)}",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                            lineHeight = 15.sp,
                            letterSpacing = 0.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        minFontSizeSp = 10f,
                        color = when {
                            netProfit > 0.0 -> ProfitGreen
                            netProfit < 0.0 -> AlertRed
                            else -> TextSecondary
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    // Pílula Por corrida, largura da coluna, mesma altura
                    // (32dp) das pílulas Ritmo/R$/h.
                    CockpitInlinePill(
                        label = "Por corrida",
                        value = avgPerRide?.let { RodaFormatters.brl(it) } ?: "--",
                        accent = ProfitGreen,
                        pillHeight = if (dense) 26.dp else 32.dp,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                HomeCockpitGaugeColumn(
                    profitPerKmBrl = profitPerKmToday,
                    pulse = pulse,
                    reducedMotion = reducedMotion,
                    maxGaugeDiameter = when {
                        dense && compact -> 112.dp
                        dense -> 120.dp
                        compact -> 124.dp
                        else -> 156.dp
                    },
                    modifier = Modifier.weight(1.05f)
                )
            }

            // Pílulas gêmeas Ritmo | R$/h em largura total (legíveis com
            // sparkline de 26dp; na coluna do gauge não cabiam).
            HomeCockpitPillsRow(
                profitPerKmBrl = profitPerKmToday,
                targetPerKmBrl = uiState.goalConfig.targetPerKmBrl,
                perHourBrl = perHourToday,
                sparklineValues = sparklineValues,
                pulse = pulse,
                reducedMotion = reducedMotion,
                dense = dense
            )

            // 4 mini-cards EXATAMENTE gêmeos: mesma altura (60dp), rótulo
            // de 1 linha (R$/km e R$/h curtos, semântica completa no
            // leitor de tela) e valores todos no mesmo tamanho/peso —
            // a fonte é calculada uma vez pelo valor mais longo, então
            // nem o pior caso quebra a simetria ou a linha de base.
            val miniValues = listOf(
                fin.todayRidesCount.toString().padStart(2, '0'),
                RodaFormatters.km(liveDistanceKm),
                perKmToday?.let { RodaFormatters.brl(it) } ?: "--",
                perHourToday?.let { RodaFormatters.brl(it) } ?: "--"
            )
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val fontScale = LocalDensity.current.fontScale
                // Largura interna de cada card: linha menos 3 gaps de
                // 8dp, dividida por 4, menos o padding horizontal (4+4).
                val cardInnerDp = (maxWidth.value - 24f) / 4f - 8f
                val longestValue = miniValues.maxOf { it.length }.coerceAtLeast(1)
                val valueFontSp = (cardInnerDp / (longestValue * 0.56f) / fontScale)
                    .coerceIn(10f, 15f)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CockpitMiniCard(
                        label = "Corridas",
                        spokenLabel = "Corridas de hoje: ${miniValues[0]}",
                        value = miniValues[0],
                        valueFontSp = valueFontSp,
                        accent = TextPrimary,
                        cardHeight = if (dense) 44.dp else 60.dp,
                        modifier = Modifier.weight(1f)
                    )
                    CockpitMiniCard(
                        label = "Km rodados",
                        spokenLabel = "Quilômetros rodados hoje: ${miniValues[1]}",
                        value = miniValues[1],
                        valueFontSp = valueFontSp,
                        accent = SkyAccent,
                        cardHeight = if (dense) 44.dp else 60.dp,
                        modifier = Modifier.weight(1f)
                    )
                    CockpitMiniCard(
                        label = "R$/km",
                        spokenLabel = "Média em reais por quilômetro: ${miniValues[2]}",
                        value = miniValues[2],
                        valueFontSp = valueFontSp,
                        accent = ProfitGreen,
                        cardHeight = if (dense) 44.dp else 60.dp,
                        modifier = Modifier.weight(1f)
                    )
                    CockpitMiniCard(
                        label = "R$/h",
                        spokenLabel = "Média em reais por hora: ${miniValues[3]}",
                        value = miniValues[3],
                        valueFontSp = valueFontSp,
                        accent = ProfitGreen,
                        cardHeight = if (dense) 44.dp else 60.dp,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            CockpitGoalStrip(
                todayEarnedBrl = todayEarned,
                dailyTargetBrl = dailyTarget,
                goalPct = goalPct,
                progress = animatedGoalProgress,
                instantProgress = rawProgress,
                dense = dense,
                onEditGoalClick = onEditGoalClick,
                onOpenMetrics = onOpenMetrics
            )
        }
    }
}

/** Pílula compacta de uma linha: rótulo + valor (Ganho/corrida, Custo/km). */
@Composable
private fun CockpitInlinePill(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
    fillText: Boolean = true,
    pillHeight: androidx.compose.ui.unit.Dp = 32.dp
) {
    Row(
        modifier = modifier
            .height(pillHeight)
            .background(MidnightBg.copy(alpha = 0.55f), RoundedCornerShape(50))
            .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(50))
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            Icons.Filled.MonetizationOn,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(13.dp)
        )
        Spacer(modifier = Modifier.width(3.dp))
        AutoShrinkText(
            text = "$label: $value",
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                lineHeight = 13.sp,
                letterSpacing = 0.sp,
                fontFeatureSettings = "tnum"
            ),
            color = TextSecondary,
            textAlign = TextAlign.Center,
            minFontSizeSp = 9.5f,
            fillWidth = fillText,
            modifier = if (fillText) Modifier.weight(1f) else Modifier
        )
    }
}

/**
 * Mini-card do Cockpit: altura fixa de 60dp para os quatro, rótulo de
 * 1 linha com auto-shrink (11sp, padding horizontal de 4dp) e valor no
 * tamanho compartilhado calculado pela linha — mesma fonte, mesmo peso
 * e mesma linha de base nos quatro, inclusive no pior caso.
 */
@Composable
private fun CockpitMiniCard(
    label: String,
    spokenLabel: String,
    value: String,
    valueFontSp: Float,
    accent: Color,
    modifier: Modifier = Modifier,
    cardHeight: androidx.compose.ui.unit.Dp = 60.dp
) {
    Column(
        modifier = modifier
            .height(cardHeight)
            .clip(RoundedCornerShape(12.dp))
            .background(MidnightBg.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
            .border(1.dp, BorderNavy.copy(alpha = 0.8f), RoundedCornerShape(12.dp))
            .semantics(mergeDescendants = true) { contentDescription = spokenLabel }
            .padding(horizontal = 4.dp, vertical = if (cardHeight < 60.dp) 4.dp else 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        AutoShrinkText(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                lineHeight = 13.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.sp
            ),
            color = TextSecondary,
            textAlign = TextAlign.Center,
            minFontSizeSp = 9f,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.ExtraBold,
                fontSize = valueFontSp.sp,
                lineHeight = if (cardHeight < 60.dp) 15.sp else 17.sp,
                letterSpacing = 0.sp,
                fontFeatureSettings = "tnum"
            ),
            color = accent,
            maxLines = 1,
            softWrap = false,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Meta do dia: Editar com alvo de 48dp sobreposto no canto superior
 * direito e "Ver métricas" com toque próprio de 48dp embaixo, sem
 * clique no card inteiro disputando com os dois. Valores em 1 linha
 * com auto-shrink, nunca reticências.
 */
@Composable
private fun CockpitGoalStrip(
    todayEarnedBrl: Double,
    dailyTargetBrl: Double,
    goalPct: Int,
    progress: State<Float>,
    instantProgress: Float,
    dense: Boolean = false,
    onEditGoalClick: () -> Unit,
    onOpenMetrics: () -> Unit
) {
    val shortfall = (dailyTargetBrl - todayEarnedBrl).coerceAtLeast(0.0)
    // Cor pelo valor instantâneo, não pelo animado.
    val barAccent = if (instantProgress >= 1f) ProfitGreen else RodaYellow
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_today_goal_strip"),
        shape = RoundedCornerShape(14.dp),
        color = MidnightBg.copy(alpha = 0.72f),
        border = BorderStroke(
            1.dp,
            if (instantProgress >= 1f) ProfitGreen.copy(alpha = 0.55f) else BorderNavy
        )
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = 12.dp, end = 12.dp,
                        top = if (dense) 7.dp else 10.dp,
                        bottom = if (dense) 5.dp else 4.dp
                    ),
                verticalArrangement = Arrangement.spacedBy(
                    if (dense) 3.dp else 6.dp
                )
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(end = 54.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Filled.Flag,
                        contentDescription = null,
                        tint = barAccent,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    AutoShrinkText(
                        text = "Meta: ${RodaFormatters.brl(todayEarnedBrl)} / " +
                            RodaFormatters.brl(dailyTargetBrl),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                            lineHeight = 15.sp,
                            letterSpacing = 0.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = TextPrimary,
                        minFontSizeSp = 10.5f,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = barAccent.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = "$goalPct%",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 11.sp,
                                lineHeight = 13.sp,
                                letterSpacing = 0.sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = barAccent,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                // Barra recuada à direita para não passar sob o alvo de
                // toque de 48dp do Editar sobreposto.
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 54.dp)
                        .height(7.dp)
                ) {
                    val barH = 7.dp.toPx()
                    drawRoundRect(
                        color = BorderNavy,
                        topLeft = Offset(0f, 0f),
                        size = Size(size.width, barH),
                        cornerRadius = CornerRadius(barH, barH)
                    )
                    val animatedProgress = progress.value
                    if (animatedProgress > 0f) {
                        drawRoundRect(
                            brush = Brush.horizontalGradient(
                                listOf(RodaPurple, RodaYellow, ProfitGreen)
                            ),
                            topLeft = Offset(0f, 0f),
                            size = Size(
                                (size.width * animatedProgress).coerceAtLeast(barH),
                                barH
                            ),
                            cornerRadius = CornerRadius(barH, barH)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    AutoShrinkText(
                        text = if (shortfall <= 0.0) {
                            "Meta do dia batida!"
                        } else {
                            "Faltam ${RodaFormatters.brl(shortfall)}"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.5.sp,
                            lineHeight = 14.sp,
                            letterSpacing = 0.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = if (shortfall <= 0.0) ProfitGreen else TextSecondary,
                        minFontSizeSp = 10f,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .height(if (dense) 28.dp else 48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onOpenMetrics() }
                            .semantics {
                                role = Role.Button
                                contentDescription = "Ver métricas da meta"
                            }
                            .padding(horizontal = 8.dp)
                            .testTag("home_goal_metrics_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Ver métricas →",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                lineHeight = 14.sp,
                                letterSpacing = 0.sp
                            ),
                            color = SkyAccent,
                            maxLines = 1
                        )
                    }
                }
            }

            // Alvo de toque de 48dp de altura (visual menor, centrado),
            // sem disputar com "Ver métricas" (canto inferior direito).
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .height(if (dense) 36.dp else 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onEditGoalClick() }
                    .semantics {
                        role = Role.Button
                        contentDescription = "Editar meta do dia"
                    }
                    .padding(horizontal = 8.dp)
                    .testTag("home_edit_goal_button"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Editar",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp,
                        lineHeight = 15.sp,
                        letterSpacing = 0.sp
                    ),
                    // Contraste reforçado (antes roxo apagado no fundo).
                    color = SkyAccentLight,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
internal fun HomeWeatherMiniCard(
    radarState: RadarUiState,
    compact: Boolean,
    dense: Boolean = false,
    onOpenRadar: () -> Unit
) {
    val weather = radarState.weather
    val rainInsight = weather?.rainDemandInsight

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(
                when {
                    dense -> 50.dp
                    compact -> 56.dp
                    else -> 64.dp
                }
            )
            .clip(RoundedCornerShape(16.dp))
            .clickable { onOpenRadar() }
            .semantics {
                role = Role.Button
                contentDescription = "Abrir Radar de clima e demanda"
            }
            .testTag("home_weather_mini_card"),
        shape = RoundedCornerShape(16.dp),
        color = CardNavy,
        border = BorderStroke(
            1.dp,
            if (rainInsight?.hasUpcomingRain == true) {
                AlertAmber.copy(alpha = 0.55f)
            } else {
                SkyAccent.copy(alpha = 0.32f)
            }
        )
    ) {
        Row(
            modifier = Modifier
                .background(Brush.linearGradient(listOf(WeatherGradientStart, CardNavy)))
                .padding(horizontal = 14.dp, vertical = if (dense) 4.dp else if (compact) 8.dp else 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (weather != null) {
                QuickActionIconBadge(
                    icon = weatherMiniIcon(weather.currentCondition),
                    tint = weatherMiniTint(weather.currentCondition),
                    size = if (dense || compact) 36.dp else 44.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "${weather.currentTempC.toInt()}°C",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 17.sp,
                                lineHeight = 20.sp,
                                letterSpacing = 0.sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = TextPrimary,
                            maxLines = 1
                        )
                        Text(
                            text = "• ${radarState.activeCity}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.5.sp,
                                lineHeight = 15.sp,
                                letterSpacing = 0.sp
                            ),
                            color = SkyAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        // Sem selo "Alta demanda" inline (cortava para
                        // "Alta"): a demanda ja vai no subtitulo.
                    }
                    // Períodos do dia (mockup); somem no modo compacto /
                    // fonte ampliada antes de qualquer valor ser cortado.
                    if (!compact) {
                        val periods = weather.next24Hours
                            .filterIndexed { index, _ -> index % 3 == 0 }
                            .take(3)
                        // Chuva a caminho manda no subtitulo (ex.: "Chuva
                        // prevista as 17h - demanda sobe"); auto-shrink
                        // em vez de reticencias, nunca truncado.
                        AutoShrinkText(
                            text = when {
                                rainInsight?.hasUpcomingRain == true ->
                                    rainInsight.headline
                                periods.size >= 2 -> periods.joinToString("  •  ") { slot ->
                                    "${slot.hourLabel} ${weatherConditionLabel(slot.condition)}"
                                }
                                else -> "${weather.currentDescription} • " +
                                    "${weather.humidityPct}% umid. • " +
                                    "${weather.windSpeedKmh.toInt()} km/h"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.5.sp,
                                lineHeight = 14.sp,
                                letterSpacing = 0.sp
                            ),
                            color = TextSecondary,
                            minFontSizeSp = 9.5f,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = SkyAccent
                )
            } else {
                QuickActionIconBadge(
                    icon = Icons.Filled.Thunderstorm,
                    tint = SkyAccent,
                    size = if (dense || compact) 36.dp else 44.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Radar Clima & Eventos • ${radarState.activeCity}",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            lineHeight = 17.sp,
                            letterSpacing = 0.sp
                        ),
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!compact) {
                        Text(
                            text = if (radarState.isLoadingWeather) {
                                "Atualizando previsão..."
                            } else {
                                "Toque para ver chuva por hora e eventos"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (radarState.isLoadingWeather) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = SkyAccent,
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = SkyAccent
                    )
                }
            }
        }
    }
}

/**
 * Ações rápidas horizontais (Gasto | Corridas | Métricas), 56dp no modo
 * normal e 52dp no compacto. Gastos do dia fundidos no tile "+ Gasto"
 * (valor do dia embaixo do rótulo, toque abre o mesmo diálogo).
 */
@Composable
internal fun QuickActionsStrip(
    todayExpensesTotalBrl: Double,
    compact: Boolean = false,
    dense: Boolean = false,
    onExpenseClick: () -> Unit,
    onRidesClick: () -> Unit,
    onMetricsClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().height(
            when {
                dense -> 50.dp
                compact -> 52.dp
                else -> 56.dp
            }
        ).testTag("home_quick_actions_row"),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        HomeQuickActionTile(
            icon = Icons.Filled.ReceiptLong,
            label = "+ Gasto",
            subtitle = if (todayExpensesTotalBrl > 0.0) {
                "-${RodaFormatters.brl(todayExpensesTotalBrl)} hoje"
            } else {
                null
            },
            tint = RoseAccent,
            onClick = onExpenseClick,
            modifier = Modifier.weight(1f).testTag("home_quick_expense_button")
        )
        HomeQuickActionTile(
            icon = Icons.Filled.DirectionsCar,
            label = "Corridas",
            subtitle = null,
            tint = SkyAccent,
            onClick = onRidesClick,
            modifier = Modifier.weight(1f).testTag("home_quick_rides_button")
        )
        HomeQuickActionTile(
            icon = Icons.AutoMirrored.Outlined.TrendingUp,
            label = "Métricas",
            subtitle = null,
            tint = ProfitGreen,
            onClick = onMetricsClick,
            modifier = Modifier.weight(1f).testTag("home_quick_metrics_button")
        )
    }
}

@Composable
private fun HomeQuickActionTile(
    icon: ImageVector,
    label: String,
    subtitle: String?,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .semantics {
                role = Role.Button
                contentDescription = if (subtitle != null) "$label. $subtitle" else label
            },
        shape = RoundedCornerShape(14.dp),
        color = CardNavy,
        border = BorderStroke(1.dp, BorderNavy)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(7.dp))
            Column(modifier = Modifier.weight(1f)) {
                AutoShrinkText(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.5.sp,
                        lineHeight = 16.sp,
                        letterSpacing = 0.sp
                    ),
                    color = TextPrimary,
                    minFontSizeSp = 11f,
                    modifier = Modifier.fillMaxWidth()
                )
                if (subtitle != null) {
                    AutoShrinkText(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.5.sp,
                            lineHeight = 13.sp,
                            letterSpacing = 0.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = RoseAccentLight,
                        minFontSizeSp = 9f,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

private fun weatherConditionLabel(type: WeatherConditionType): String = when (type) {
    WeatherConditionType.CLEAR -> "Sol"
    WeatherConditionType.PARTLY_CLOUDY -> "Nublado"
    WeatherConditionType.CLOUDY -> "Nublado"
    WeatherConditionType.FOG -> "Neblina"
    WeatherConditionType.DRIZZLE -> "Chuvisco"
    WeatherConditionType.RAIN -> "Chuva"
    WeatherConditionType.HEAVY_RAIN -> "Pancadas"
    WeatherConditionType.THUNDERSTORM -> "Tempestade"
}

private fun weatherMiniIcon(type: WeatherConditionType): ImageVector = when (type) {
    WeatherConditionType.CLEAR -> Icons.Filled.WbSunny
    WeatherConditionType.PARTLY_CLOUDY -> Icons.Filled.WbCloudy
    WeatherConditionType.CLOUDY, WeatherConditionType.FOG -> Icons.Filled.Cloud
    WeatherConditionType.DRIZZLE,
    WeatherConditionType.RAIN,
    WeatherConditionType.HEAVY_RAIN -> Icons.Filled.WaterDrop
    WeatherConditionType.THUNDERSTORM -> Icons.Filled.Thunderstorm
}

private fun weatherMiniTint(type: WeatherConditionType): Color = when (type) {
    WeatherConditionType.CLEAR -> RodaYellow
    WeatherConditionType.PARTLY_CLOUDY -> SkyAccentLight
    WeatherConditionType.CLOUDY, WeatherConditionType.FOG -> TextSecondary
    WeatherConditionType.DRIZZLE,
    WeatherConditionType.RAIN,
    WeatherConditionType.HEAVY_RAIN -> SkyAccent
    WeatherConditionType.THUNDERSTORM -> RodaPurple
}

