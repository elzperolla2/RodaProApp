package com.example

import com.example.service.BotBubbleColorState
import com.example.service.BotBubblePolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Bolha flutuante do robô: ela só aparece sobre outros apps. Dentro do
 * próprio RodaNorte ela se esconde sem mexer na preferência nem no
 * auto-aceite, e nunca fica na faixa da status bar/cabeçalho (onde tampava
 * sino e engrenagem e o toque ligava o auto-aceite sem querer).
 */
class FloatingBotBubblePolicyTest {

    // Tela de exemplo em px (densidade 3): janela 48dp, topo mínimo 72dp,
    // margem 4dp, padrão meio-direita igual ao do overlay.
    private val screenWidth = 1080
    private val screenHeight = 2400
    private val windowPx = 144
    private val minTopPx = 216
    private val edgeMarginPx = 12
    private val defaultX = 900
    private val defaultY = 912

    @Test
    fun `bolha aparece sobre outro app com preferencia ligada e robo liberado`() {
        assertTrue(
            BotBubblePolicy.shouldShowBubble(
                preferenceEnabled = true,
                robotEnabled = true,
                ownAppInForeground = false
            )
        )
    }

    @Test
    fun `bolha se esconde dentro do proprio RodaNorte`() {
        assertFalse(
            BotBubblePolicy.shouldShowBubble(
                preferenceEnabled = true,
                robotEnabled = true,
                ownAppInForeground = true
            )
        )
    }

    @Test
    fun `bolha nao aparece com preferencia desligada nem robo bloqueado`() {
        assertFalse(
            BotBubblePolicy.shouldShowBubble(
                preferenceEnabled = false,
                robotEnabled = true,
                ownAppInForeground = false
            )
        )
        assertFalse(
            BotBubblePolicy.shouldShowBubble(
                preferenceEnabled = true,
                robotEnabled = false,
                ownAppInForeground = false
            )
        )
        assertFalse(
            BotBubblePolicy.shouldShowBubble(
                preferenceEnabled = false,
                robotEnabled = false,
                ownAppInForeground = true
            )
        )
    }

    @Test
    fun `arrasto nao entra na faixa do cabecalho nem cola nas bordas`() {
        // Tentando arrastar para o canto superior direito (sobre a engrenagem).
        assertEquals(
            screenWidth - windowPx - edgeMarginPx,
            BotBubblePolicy.clampX(5000, screenWidth, windowPx, edgeMarginPx)
        )
        assertEquals(
            minTopPx,
            BotBubblePolicy.clampY(0, screenHeight, windowPx, minTopPx, edgeMarginPx)
        )
        assertEquals(
            minTopPx,
            BotBubblePolicy.clampY(-300, screenHeight, windowPx, minTopPx, edgeMarginPx)
        )
        assertEquals(
            edgeMarginPx,
            BotBubblePolicy.clampX(-50, screenWidth, windowPx, edgeMarginPx)
        )
        assertEquals(
            screenHeight - windowPx - edgeMarginPx,
            BotBubblePolicy.clampY(9999, screenHeight, windowPx, minTopPx, edgeMarginPx)
        )
        // Dentro da área permitida, a posição não muda.
        assertEquals(400, BotBubblePolicy.clampX(400, screenWidth, windowPx, edgeMarginPx))
        assertEquals(
            900,
            BotBubblePolicy.clampY(900, screenHeight, windowPx, minTopPx, edgeMarginPx)
        )
    }

    @Test
    fun `posicao salva na faixa proibida volta ao padrao meio-direita ao anexar`() {
        // Salva sobre o cabeçalho (y pequeno), como no print do aparelho.
        val (x, y) = BotBubblePolicy.resolveAttachPosition(
            savedXPx = 924,
            savedYPx = 60,
            screenWidthPx = screenWidth,
            screenHeightPx = screenHeight,
            windowPx = windowPx,
            minTopPx = minTopPx,
            edgeMarginPx = edgeMarginPx,
            defaultXPx = defaultX,
            defaultYPx = defaultY
        )
        assertEquals(defaultX, x)
        assertEquals(defaultY, y)
        assertTrue(BotBubblePolicy.isSavedPositionForbidden(60, minTopPx))
        assertFalse(BotBubblePolicy.isSavedPositionForbidden(minTopPx, minTopPx))
        assertFalse(BotBubblePolicy.isSavedPositionForbidden(-1, minTopPx))
    }

    @Test
    fun `sem posicao salva anexa no padrao e posicao valida e mantida`() {
        val (defaultAttachX, defaultAttachY) = BotBubblePolicy.resolveAttachPosition(
            savedXPx = -1,
            savedYPx = -1,
            screenWidthPx = screenWidth,
            screenHeightPx = screenHeight,
            windowPx = windowPx,
            minTopPx = minTopPx,
            edgeMarginPx = edgeMarginPx,
            defaultXPx = defaultX,
            defaultYPx = defaultY
        )
        assertEquals(defaultX, defaultAttachX)
        assertEquals(defaultY, defaultAttachY)

        val (keptX, keptY) = BotBubblePolicy.resolveAttachPosition(
            savedXPx = 24,
            savedYPx = 1200,
            screenWidthPx = screenWidth,
            screenHeightPx = screenHeight,
            windowPx = windowPx,
            minTopPx = minTopPx,
            edgeMarginPx = edgeMarginPx,
            defaultXPx = defaultX,
            defaultYPx = defaultY
        )
        assertEquals(24, keptX)
        assertEquals(1200, keptY)
    }

    @Test
    fun `descricao do leitor de tela em portugues por estado, sem OFF BOT LOCK`() {
        val descriptions = BotBubbleColorState.entries.map {
            BotBubblePolicy.contentDescription(it)
        }
        descriptions.forEach { description ->
            assertTrue(description.contains("Bolha do robô"))
            assertFalse(description.contains("OFF"))
            assertFalse(description.contains("BOT"))
            assertFalse(description.contains("LOCK"))
        }
        assertTrue(
            BotBubblePolicy.contentDescription(BotBubbleColorState.GREEN)
                .contains("ligada")
        )
        assertTrue(
            BotBubblePolicy.contentDescription(BotBubbleColorState.GRAY)
                .contains("desligada")
        )
        assertTrue(
            BotBubblePolicy.contentDescription(BotBubbleColorState.RED)
                .contains("travado")
        )
    }

    @Test
    fun `topo minimo fica abaixo do cabecalho`() {
        assertTrue(BotBubblePolicy.MIN_TOP_DP >= 72)
    }
}
