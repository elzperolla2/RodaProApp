package com.example

import com.example.domain.PtBrNumber
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Fase C: leitor pt-BR único de metas e custos. */
class PtBrNumberTest {

    @Test
    fun `milhar com virgula decimal`() {
        assertEquals(5200.0, PtBrNumber.parseOrNull("5.200,00")!!, 0.001)
        assertEquals(1234567.89, PtBrNumber.parseOrNull("1.234.567,89")!!, 0.001)
    }

    @Test
    fun `virgula decimal simples e meta diaria derivada`() {
        assertEquals(200.0, PtBrNumber.parseOrNull("200,00")!!, 0.001)
        val monthly = PtBrNumber.parseOrNull("5.200,00")!!
        assertEquals(200.0, monthly / 26, 0.001)
    }

    @Test
    fun `milhar sem decimais e ponto decimal de teclado`() {
        assertEquals(5200.0, PtBrNumber.parseOrNull("5.200")!!, 0.001)
        assertEquals(5.20, PtBrNumber.parseOrNull("5.20")!!, 0.001)
        assertEquals(2.50, PtBrNumber.parseOrNull("2,50")!!, 0.001)
        assertEquals(42.0, PtBrNumber.parseOrNull("42")!!, 0.001)
    }

    @Test
    fun `invalidos nao viram valor errado`() {
        assertNull(PtBrNumber.parseOrNull(""))
        assertNull(PtBrNumber.parseOrNull("abc"))
        assertNull(PtBrNumber.parseOrNull("5,200,00"))
        assertNull(PtBrNumber.parseOrNull("12.34,56"))
        assertNull(PtBrNumber.parseOrNull("1.2.3"))
        assertEquals(0.0, PtBrNumber.parseOrZero(""), 0.001)
        assertEquals(0.0, PtBrNumber.parseOrZero("xyz"), 0.001)
    }
}
