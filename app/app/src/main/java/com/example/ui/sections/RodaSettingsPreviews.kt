package com.example.ui.sections

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.domain.rides.RideEvaluationConfig
import com.example.ui.components.RodaNorteCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.AlertAmberContainer
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.ProfitGreenContainer
import com.example.ui.theme.RodaNorteTheme
import com.example.ui.theme.TextSecondary

/**
 * Previews do design system em três perfis de tela — compacto (360dp),
 * convencional (412dp) e grande com fonte ampliada (600dp + 130%).
 *
 * São os componentes padronizados nesta auditoria; servem de referência
 * visual antes de abrir o emulador.
 */

@Preview(name = "Aba compacta 360dp", widthDp = 360, heightDp = 80)
@Preview(name = "Aba convencional 412dp", widthDp = 412, heightDp = 80)
@Preview(name = "Aba ampla 600dp", widthDp = 600, heightDp = 80)
@Composable
private fun SettingsTabStripPreview() {
    RodaNorteTheme {
        Surface(color = MidnightBg) {
            Column(modifier = Modifier.padding(12.dp)) {
                SettingsTabStrip(
                    tabs = listOf("Plataformas", "Regras", "Log"),
                    selectedIndex = 1,
                    onSelect = {},
                    testTagPrefix = "preview_tab"
                )
            }
        }
    }
}

@Preview(name = "Home Config compacta 360dp", widthDp = 360, heightDp = 640)
@Preview(name = "Home Config 412dp", widthDp = 412, heightDp = 915)
@Preview(name = "Home Config 600dp fonte 130%", widthDp = 600, heightDp = 915, fontScale = 1.3f)
@Composable
private fun SettingsHomeSectionsPreview() {
    RodaNorteTheme {
        Surface(color = MidnightBg) {
            Column(modifier = Modifier.padding(16.dp)) {
                SettingsHomeHeader(onBack = {})
                SettingsHomeSections(
                    overlaySubtitle = "Clássico • 94% • 25s",
                    neighborhoodCount = 12,
                    vehicleCostPerKm = 0.72,
                    config = RideEvaluationConfig(),
                    permissionsOk = true,
                    robotEnabled = true,
                    isOnline = true,
                    subscriptionStatus = "ativa",
                    onSelect = {}
                )
            }
        }
    }
}

@Preview(name = "Pílula de status 360dp", widthDp = 360, heightDp = 120)
@Composable
private fun StatusPillPreview() {
    RodaNorteTheme {
        Surface(color = MidnightBg) {
            Column(modifier = Modifier.padding(16.dp)) {
                RodaNorteCard {
                    StatusPill(
                        text = "ATIVA • ADM",
                        dotColor = ProfitGreen,
                        containerColor = ProfitGreenContainer,
                        textColor = ProfitGreen
                    )
                    StatusPill(
                        text = "PENDENTE",
                        dotColor = AlertAmber,
                        containerColor = AlertAmberContainer,
                        textColor = AlertAmber
                    )
                    StatusPill(
                        text = "fechado",
                        dotColor = TextSecondary,
                        containerColor = MidnightBg,
                        textColor = TextSecondary,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
