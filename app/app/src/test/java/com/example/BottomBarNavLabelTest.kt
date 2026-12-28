package com.example

import com.example.ui.navigation.NAV_TAB_LABEL_BASE_FONT_SIZE_SP
import com.example.ui.navigation.NAV_TAB_LABEL_MIN_FONT_SIZE_SP
import com.example.ui.navigation.navBarTotalHeightDp
import com.example.ui.navigation.navTabLabelAvailableWidthDp
import com.example.ui.navigation.navTabLabelFontSizeSp
import com.example.ui.navigation.navTabTouchHeightDp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Geometria da barra inferior de 6 abas: reserva lateral do rótulo,
 * redução de fonte só o necessário e altura total enxuta.
 *
 * Largura do slot: tela menos respiro externo (2×10dp) e da cápsula
 * (2×4dp), dividida por 6 abas de peso igual.
 * 384dp (escala real do S23): (384 - 28) / 6 = 59,33dp.
 * 360dp: (360 - 28) / 6 = 55,33dp.
 */
class BottomBarNavLabelTest {

    private fun slotWidthDp(screenWidthDp: Float): Float =
        (screenWidthDp - 28f) / 6f

    @Test
    fun `largura util do rotulo reserva 4dp de cada lado do slot`() {
        assertEquals(51.33f, navTabLabelAvailableWidthDp(slotWidthDp(384f)), 0.01f)
        assertEquals(47.33f, navTabLabelAvailableWidthDp(slotWidthDp(360f)), 0.01f)
        assertEquals(0f, navTabLabelAvailableWidthDp(6f), 0f)
    }

    @Test
    fun `rotulos vizinhos no limite nunca colam`() {
        // Dois rótulos ocupando toda a largura útil, centrados nos slots:
        // a folga texto-a-texto é o slot menos a largura útil = 8dp.
        for (screenWidth in listOf(384f, 360f)) {
            val slot = slotWidthDp(screenWidth)
            val gap = slot - navTabLabelAvailableWidthDp(slot)
            assertTrue("folga $gap em ${screenWidth}dp", gap >= 4f)
            assertEquals(8f, gap, 0.01f)
        }
    }

    @Test
    fun `fonte base quando o rotulo ja cabe`() {
        assertEquals(
            NAV_TAB_LABEL_BASE_FONT_SIZE_SP,
            navTabLabelFontSizeSp(measuredWidthPx = 80f, availableWidthPx = 100f),
            0f
        )
        assertEquals(
            NAV_TAB_LABEL_BASE_FONT_SIZE_SP,
            navTabLabelFontSizeSp(measuredWidthPx = 0f, availableWidthPx = 100f),
            0f
        )
    }

    @Test
    fun `fonte reduz so o necessario para caber inteiro`() {
        // Medição 25% maior que o espaço: fonte cai na mesma proporção.
        assertEquals(
            NAV_TAB_LABEL_BASE_FONT_SIZE_SP * 0.8f,
            navTabLabelFontSizeSp(measuredWidthPx = 125f, availableWidthPx = 100f),
            0.001f
        )
    }

    @Test
    fun `piso de fonte so em caso extremo`() {
        assertEquals(
            NAV_TAB_LABEL_MIN_FONT_SIZE_SP,
            navTabLabelFontSizeSp(measuredWidthPx = 400f, availableWidthPx = 100f),
            0f
        )
        assertEquals(
            NAV_TAB_LABEL_MIN_FONT_SIZE_SP,
            navTabLabelFontSizeSp(measuredWidthPx = 100f, availableWidthPx = 0f),
            0f
        )
    }

    @Test
    fun `altura total enxuta na escala real e toque minimo garantido`() {
        // Fonte 1,0 e escala real do S23 (1,15): dentro do alvo 68-72dp.
        assertEquals(70f, navBarTotalHeightDp(fontScale = 1f), 0.01f)
        assertEquals(71.8f, navBarTotalHeightDp(fontScale = 1.15f), 0.01f)
        assertTrue(navBarTotalHeightDp(fontScale = 1.15f) in 68f..72f)
        // Fonte ampliada 1,3x cresce um pouco em vez de cortar o rótulo.
        assertEquals(73.6f, navBarTotalHeightDp(fontScale = 1.3f), 0.01f)
        // Alvo de toque da aba sempre >= 48dp de altura (e ~55dp de
        // largura em 360dp).
        for (fontScale in listOf(1f, 1.15f, 1.3f)) {
            assertTrue(navTabTouchHeightDp(fontScale) >= 48f)
        }
        assertTrue(slotWidthDp(360f) >= 48f)
    }
}
