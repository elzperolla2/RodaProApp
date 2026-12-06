package com.example.domain.rides

import java.util.Calendar
import kotlin.math.ceil

/**
 * Monta a mensagem automática enviada ao passageiro depois que a plataforma
 * confirma o aceite (Opção B aprovada pelo ADM).
 *
 * Regras:
 * - Saudação pelo horário local: Bom dia (05-11), Boa tarde (12-17), Boa noite.
 * - Nome do passageiro só é usado quando aparece de forma explícita
 *   ("Passageiro: João", "Cliente João") ou como nome composto visível no card.
 *   Sem certeza, a mensagem sai sem nome para não chamar o passageiro errado.
 * - ETA de embarque estimado a 30 km/h (mesma regra global do app).
 */
object RideAutoMessageBuilder {

    private val LABELED_NAME = Regex(
        "(?i)(?:passageiro|cliente|nome)\\s*[:\\-]?\\s*" +
            "([A-Za-zÀ-ÿ][A-Za-zÀ-ÿ'\\-]*(?:\\s+[A-Za-zÀ-ÿ][A-Za-zÀ-ÿ'\\-]*){0,2})"
    )
    private val NAME_WITH_RATING = Regex(
        "^\\s*([A-Za-zÀ-ÿ][A-Za-zÀ-ÿ'\\-]*(?:\\s+[A-Za-zÀ-ÿ][A-Za-zÀ-ÿ'\\-]*){1,2})" +
            "\\s+[0-5][.,]\\d\\s*[★*]?\\s*$"
    )
    private val BLOCKED_WORDS = setOf(
        "aceitar", "recusar", "rejeitar", "cheguei", "iniciar", "finalizar", "cancelar",
        "viagem", "corrida", "passageiro", "cliente", "origem", "destino", "rota",
        "mapa", "chat", "mensagem", "ligar", "aguardando", "embarque", "desembarque",
        "motorista", "app", "nota", "avaliacao", "avaliar", "uber", "indrive",
        "rapidocar", "urbano", "urban66", "move", "centro", "bairro", "cidade",
        "rua", "avenida", "travessa", "rodovia", "praça", "praca", "ji-parana",
        "ji-paraná", "rondonia", "rondônia", "ativo", "online", "offline",
        "taxi", "jipa", "mobile", "rapido", "local", "vai", "bem", "movi",
        "central", "carro", "oferta", "dinheiro", "pix", "cartao", "saldo",
        "pague", "andamento", "aceita", "recusada", "cancelada", "embarque"
    )

    fun greeting(hourOfDay: Int): String = when (hourOfDay) {
        in 5..11 -> "Bom dia"
        in 12..17 -> "Boa tarde"
        else -> "Boa noite"
    }

    fun currentGreeting(): String =
        greeting(Calendar.getInstance().get(Calendar.HOUR_OF_DAY))

    fun passengerName(nodes: List<String>): String? {
        val cleaned = nodes.map { it.trim() }.filter { it.isNotBlank() }

        for (line in cleaned) {
            val labeled = LABELED_NAME.find(line)?.groupValues?.getOrNull(1)
            cleanName(labeled, acceptAllCaps = true)?.let { return it }
        }
        for (line in cleaned) {
            val rated = NAME_WITH_RATING.find(line)?.groupValues?.getOrNull(1)
            cleanName(rated)?.let { return it }
        }
        for (line in cleaned) {
            cleanName(line, allowSingleWord = false)?.let { return it }
        }
        return null
    }

    fun build(
        passengerName: String?,
        pickupDistanceKm: Double,
        hourOfDay: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    ): String {
        val greeting = greeting(hourOfDay)
        val namePart = passengerName?.trim()?.takeIf { it.isNotBlank() }?.let { ", $it" }.orEmpty()
        val etaPart = if (pickupDistanceKm > 0.0) {
            val minutes = ceil(pickupDistanceKm * 2.0).toInt().coerceAtLeast(1)
            "Previsão de chegada: $minutes min."
        } else {
            "Previsão de chegada: alguns minutos."
        }
        return "$greeting$namePart! Já estou a caminho. $etaPart " +
            "Acompanhe minha localização em tempo real pelo GPS do aplicativo. " +
            "Qualquer coisa, me chame por aqui."
    }

    private fun cleanName(
        raw: String?,
        allowSingleWord: Boolean = true,
        acceptAllCaps: Boolean = false
    ): String? {
        val candidate = raw?.trim()?.trim(',', '.', ':', '-', '·', '|') ?: return null
        if (candidate.length !in 2..40) return null
        if (candidate.any { it.isDigit() }) return null
        if (candidate.contains("R$") || candidate.contains("@")) return null
        if (candidate.contains(" - ")) return null
        if (listOf("Av.", "R.", "Rod.", "Trav.", "Al.", "Praça", "Praca")
                .any { candidate.startsWith(it) }
        ) {
            return null
        }
        val words = candidate.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.size > 4) return null
        if (!allowSingleWord && words.size < 2) return null
        if (!acceptAllCaps && candidate == candidate.uppercase() && words.any { it.length > 2 }) {
            return null
        }
        val normalized = words.joinToString(" ") { it.lowercase() }
        if (BLOCKED_WORDS.any { normalized == it || normalized.startsWith("$it ") }) return null
        if (words.any { word ->
                val lower = word.lowercase()
                lower.length < 2 || lower in BLOCKED_WORDS ||
                    !word.first().isUpperCase()
            }
        ) {
            return null
        }
        return words.joinToString(" ")
    }
}
