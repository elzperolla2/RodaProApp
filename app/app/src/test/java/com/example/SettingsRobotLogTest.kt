package com.example

import com.example.domain.rides.RobotCaptureEvent
import com.example.ui.sections.groupRobotEvents
import com.example.ui.sections.robotActionLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Log do robô: agrupamento de ocorrências consecutivas e tradução dos códigos. */
class SettingsRobotLogTest {

    private fun event(id: Long, action: String, reason: String = "motivo") = RobotCaptureEvent(
        id = id,
        timestampMillis = 1_000L + id,
        platformName = "Uber",
        fareBrl = 12.0,
        totalKm = 6.0,
        durationMinutes = 15,
        etaEstimated = false,
        action = action,
        reason = reason
    )

    @Test
    fun `ocorrencias identicas e consecutivas viram um grupo com contador`() {
        val events = listOf(
            event(3, "BLOQUEADA_GATE"),
            event(2, "BLOQUEADA_GATE"),
            event(1, "AUTO_ACEITA")
        )

        val groups = groupRobotEvents(events)

        assertEquals(2, groups.size)
        assertEquals("BLOQUEADA_GATE", groups[0].event.action)
        assertEquals(2, groups[0].count)
        // A data exibida é a da ocorrência mais recente do grupo.
        assertEquals(1_003L, groups[0].event.timestampMillis)
        assertEquals(1, groups[1].count)
    }

    @Test
    fun `mesmo codigo com motivo diferente nao agrupa`() {
        val groups = groupRobotEvents(
            listOf(event(2, "BLOQUEADA_GATE", "bairro ruim"), event(1, "BLOQUEADA_GATE", "nota baixa"))
        )

        assertEquals(2, groups.size)
    }

    @Test
    fun `codigos tecnicos saem em portugues direto`() {
        assertEquals("Aceita automaticamente", robotActionLabel("AUTO_ACEITA"))
        assertEquals("Barrada pelas metas", robotActionLabel("BLOQUEADA_GATE"))
        assertTrue(robotActionLabel("CODIGO_NOVO").isNotBlank())
    }
}
