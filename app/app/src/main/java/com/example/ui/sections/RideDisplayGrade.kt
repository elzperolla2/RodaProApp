package com.example.ui.sections

import androidx.compose.ui.graphics.Color
import com.example.domain.rides.SemaphoreGrade

/**
 * Classificação de EXIBIÇÃO da tela Corridas: 4 rótulos (RUIM, MÉDIA, BOA,
 * TOP) derivados do grau interno do motor, nunca do score — as travas do
 * motor rebaixam o grau sem rebaixar a nota, e é o grau que manda.
 *
 * O enum interno [SemaphoreGrade] não muda: ele é persistido e usado pelo
 * robô/overlay. Isto é só a camada de apresentação da lista/detalhe.
 */
enum class RideDisplayGrade(
    val label: String,
    val color: Color,
    /** Texto sobre a cor do badge, escolhido por contraste em cada cor. */
    val onColor: Color
) {
    RUIM("RUIM", Color(0xFFE5484D), Color(0xFF140B0B)),
    MEDIA("MÉDIA", Color(0xFFF5A623), Color(0xFF1A1200)),
    BOA("BOA", Color(0xFF17C964), Color(0xFF04140A)),
    TOP("TOP", Color(0xFF18A0FB), Color(0xFF03121F));

    /** Texto do badge uniforme da linha, ex.: "MÉDIA 100". */
    fun badgeText(score: Int): String = if (score > 0) "$label $score" else label

    companion object {
        fun from(grade: SemaphoreGrade): RideDisplayGrade = when (grade) {
            SemaphoreGrade.CATASTROFE, SemaphoreGrade.RUIM -> RUIM
            SemaphoreGrade.MEDIA -> MEDIA
            SemaphoreGrade.BOA -> BOA
            SemaphoreGrade.OTIMA, SemaphoreGrade.EXTRAORDINARIA -> TOP
        }
    }
}

/**
 * O motivo vem do motor com o prefixo do grau interno
 * ("EXTRAORDINÁRIA: rentabilidade extraordinária."). Na tela Corridas o
 * prefixo vira o rótulo de exibição ("TOP: ..."), sem tocar no motor.
 * Motivo sem prefixo conhecido volta como veio.
 */
fun displayClassificationReason(reason: String, grade: SemaphoreGrade): String {
    val trimmed = reason.trim()
    if (trimmed.isEmpty()) return trimmed
    val separator = trimmed.indexOf(": ")
    if (separator <= 0) return trimmed
    val prefix = trimmed.substring(0, separator).uppercase()
    val knownPrefixes = setOf(
        "EXTRAORDINÁRIA", "EXTRAORDINARIA", "EXCELENTE", "ÓTIMA", "OTIMA",
        "BOA", "MÉDIA", "MEDIA", "RUIM", "PÉSSIMA", "PESSIMA", "CATÁSTROFE", "CATASTROFE"
    )
    if (prefix !in knownPrefixes) return trimmed
    val display = RideDisplayGrade.from(grade)
    return "${display.label}: ${trimmed.substring(separator + 2)}"
}
