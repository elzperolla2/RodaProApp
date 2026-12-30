package com.example.ui.sections

import androidx.compose.runtime.Composable
import com.example.domain.financial.HeatmapMetricMode
import com.example.domain.financial.HeatmapPeriodFilter

@Composable
fun MetricsScreen(
    uiState: SectionsUiState,
    onSelectPeriod: (MetricsPeriod) -> Unit,
    onToggleRealMode: (Boolean) -> Unit,
    onEditGoal: () -> Unit = {},
    onSelectHeatmapPeriod: (HeatmapPeriodFilter) -> Unit = {},
    onSelectHeatmapMetricMode: (HeatmapMetricMode) -> Unit = {},
    onGenerateAiInsights: () -> Unit = {},
    onDiscoverMapsHotspots: () -> Unit = {},
    onOpenFinanceCalendar: (() -> Unit)? = null,
    onOpenJourneyClick: (() -> Unit)? = null
) {
    MetricsRedesignContent(
        uiState = uiState,
        onSelectPeriod = onSelectPeriod,
        onToggleRealMode = onToggleRealMode,
        onEditGoal = onEditGoal,
        onOpenFinanceCalendar = onOpenFinanceCalendar,
        onOpenJourneyClick = onOpenJourneyClick
    )
}
