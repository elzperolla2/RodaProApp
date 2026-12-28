package com.example

import androidx.compose.ui.graphics.Color
import com.example.domain.rides.SemaphoreGrade
import com.example.ui.sections.RideDisplayGrade
import com.example.ui.sections.displayClassificationReason
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Mapeamento de exibição 6 graus internos -> 4 rótulos da tela Corridas.
 * É pelo grau (com travas do motor), nunca pelo score.
 */
class RideDisplayGradeTest {

    @Test
    fun `mapeia os seis graus internos para os quatro rotulos`() {
        assertEquals(RideDisplayGrade.RUIM, RideDisplayGrade.from(SemaphoreGrade.CATASTROFE))
        assertEquals(RideDisplayGrade.RUIM, RideDisplayGrade.from(SemaphoreGrade.RUIM))
        assertEquals(RideDisplayGrade.MEDIA, RideDisplayGrade.from(SemaphoreGrade.MEDIA))
        assertEquals(RideDisplayGrade.BOA, RideDisplayGrade.from(SemaphoreGrade.BOA))
        assertEquals(RideDisplayGrade.TOP, RideDisplayGrade.from(SemaphoreGrade.OTIMA))
        assertEquals(RideDisplayGrade.TOP, RideDisplayGrade.from(SemaphoreGrade.EXTRAORDINARIA))
    }

    @Test
    fun `rotulos e cores exatos da especificacao`() {
        assertEquals("RUIM", RideDisplayGrade.RUIM.label)
        assertEquals(Color(0xFFE5484D), RideDisplayGrade.RUIM.color)
        assertEquals("MÉDIA", RideDisplayGrade.MEDIA.label)
        assertEquals(Color(0xFFF5A623), RideDisplayGrade.MEDIA.color)
        assertEquals("BOA", RideDisplayGrade.BOA.label)
        assertEquals(Color(0xFF17C964), RideDisplayGrade.BOA.color)
        assertEquals("TOP", RideDisplayGrade.TOP.label)
        assertEquals(Color(0xFF18A0FB), RideDisplayGrade.TOP.color)
    }

    @Test
    fun `badge mostra rotulo e nota`() {
        assertEquals("MÉDIA 100", RideDisplayGrade.MEDIA.badgeText(100))
        assertEquals("TOP 98", RideDisplayGrade.TOP.badgeText(98))
        assertEquals("RUIM", RideDisplayGrade.RUIM.badgeText(0))
    }

    @Test
    fun `motivo troca o prefixo do grau interno pelo rotulo novo`() {
        assertEquals(
            "TOP: rentabilidade extraordinária.",
            displayClassificationReason(
                "EXTRAORDINÁRIA: rentabilidade extraordinária.",
                SemaphoreGrade.EXTRAORDINARIA
            )
        )
        assertEquals(
            "TOP: excelente rentabilidade.",
            displayClassificationReason("EXCELENTE: excelente rentabilidade.", SemaphoreGrade.OTIMA)
        )
        assertEquals(
            "RUIM: rentabilidade péssima.",
            displayClassificationReason("PÉSSIMA: rentabilidade péssima.", SemaphoreGrade.CATASTROFE)
        )
        assertEquals(
            "MÉDIA: ganho por hora abaixo do mínimo.",
            displayClassificationReason(
                "MÉDIA: ganho por hora abaixo do mínimo.",
                SemaphoreGrade.MEDIA
            )
        )
        assertEquals(
            "BOA: rentável e interessante.",
            displayClassificationReason("BOA: rentável e interessante.", SemaphoreGrade.BOA)
        )
        assertEquals(
            "RUIM: baixa rentabilidade.",
            displayClassificationReason("RUIM: baixa rentabilidade.", SemaphoreGrade.RUIM)
        )
    }

    @Test
    fun `motivo sem prefixo conhecido fica como veio`() {
        assertEquals(
            "Sem dados suficientes para avaliar.",
            displayClassificationReason("Sem dados suficientes para avaliar.", SemaphoreGrade.MEDIA)
        )
        assertEquals("", displayClassificationReason("", SemaphoreGrade.BOA))
        assertEquals(
            "Aviso: confira o embarque.",
            displayClassificationReason("Aviso: confira o embarque.", SemaphoreGrade.BOA)
        )
    }
}
