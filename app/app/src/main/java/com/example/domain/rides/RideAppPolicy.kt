package com.example.domain.rides

/**
 * Decide se um pacote desconhecido ainda pode ser plataforma de corrida.
 *
 * O robô lia qualquer app em primeiro plano como "candidato": Instagram,
 * YouTube e jogos (Clash Royale e afins) mostram valores em R$ e entravam na
 * varredura da árvore, no parse e no print — o que travava o aparelho fora do
 * expediente. Agora só pacotes com cara de plataforma de corrida são lidos.
 *
 * Plataformas cadastradas no painel não passam por aqui: o catálogo as conhece.
 * Para cadastrar uma plataforma nova, o pacote precisa entrar no painel ou ter
 * um dos termos abaixo.
 */
object RideAppPolicy {

    private val PACKAGE_KEYWORDS = listOf(
        "uber",
        "taxi",
        "driver",
        "motorista",
        "corrida",
        "ride",
        "mobilidade",
        "passageiro",
        "indrive",
        "lamove",
        "rapidocar",
        "urban",
        // Apps de teste em tools/offer-simulator.
        "simulador"
    )

    fun mayBeRideApp(pkg: String): Boolean {
        val lower = pkg.trim().lowercase()
        if (lower.isBlank()) return false
        return PACKAGE_KEYWORDS.any { lower.contains(it) }
    }
}
