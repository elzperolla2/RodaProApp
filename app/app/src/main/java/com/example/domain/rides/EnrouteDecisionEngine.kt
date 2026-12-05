package com.example.domain.rides

import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class EnroutePoint(val lat: Double, val lon: Double)

data class EnrouteConfig(
    /** Detour maximo aceitavel sobre a rota atual (km). */
    val maxDetourKm: Double = 2.0,
    /** Distancia maxima do desembarque atual para aceitar a nova oferta (km). */
    val maxAfterDropoffKm: Double = 2.0,
    /** Se o novo embarque estiver atras do desembarque atual, quanto tolerar (km). */
    val maxBehindKm: Double = 0.5
)

data class EnrouteDecision(
    val allowed: Boolean,
    val reason: String,
    val detourKm: Double = 0.0,
    val distanceToDropoffKm: Double = 0.0
)

/**
 * Decide se uma nova oferta pode ser aceita enquanto o motorista ja esta em
 * uma corrida ("robô engatilhado").
 *
 * Regras (as do motorista):
 * 1. Embarque atras do trajeto atual (sentido contrario) -> recusa sempre,
 *    porque o passageiro novo veria o carro indo para o lado errado.
 * 2. Embarque perto do desembarque atual (ate maxAfterDropoffKm) -> aceita.
 * 3. Embarque a frente, com desvio pequeno sobre a rota -> aceita.
 * 4. Caso contrario -> recusa.
 *
 * Usa a polilinha da rota quando disponivel (OSRM/GraphHopper). Sem rota,
 * cai para a geometria da reta embarque -> desembarque.
 */
object EnrouteDecisionEngine {

    fun evaluate(
        currentPickup: EnroutePoint,
        currentDropoff: EnroutePoint,
        newPickup: EnroutePoint,
        remainingRoute: List<EnroutePoint> = emptyList(),
        config: EnrouteConfig = EnrouteConfig()
    ): EnrouteDecision {
        val distanceToDropoff = haversineKm(newPickup, currentDropoff)

        // 1. Sentido contrario: projecao negativa sobre o trajeto atual.
        val alongTrack = projectionRatio(currentPickup, currentDropoff, newPickup)
        val behind = alongTrack < 0.0
        if (behind) {
            val behindKm = haversineKm(currentPickup, newPickup)
            if (behindKm > config.maxBehindKm) {
                return EnrouteDecision(
                    allowed = false,
                    reason = "Embarque ${fmt(behindKm)} km atrás do trajeto atual (sentido contrário).",
                    distanceToDropoffKm = distanceToDropoff
                )
            }
        }

        // 2. Perto do desembarque atual: emenda curta, aceita.
        if (distanceToDropoff <= config.maxAfterDropoffKm) {
            return EnrouteDecision(
                allowed = true,
                reason = "Embarque a ${fmt(distanceToDropoff)} km do desembarque atual.",
                distanceToDropoffKm = distanceToDropoff
            )
        }

        // 3. A frente na rota: calcula o desvio real.
        val detour = if (remainingRoute.size >= 2) {
            detourAlongRoute(remainingRoute, newPickup)
        } else {
            // Sem polilinha: desvio aproximado = ir ate o novo embarque e voltar
            // ao desembarque, menos a distancia direta restante.
            val direct = haversineKm(newPickup, currentDropoff)
            (distanceToDropoff + direct) / 2.0
        }

        return if (detour <= config.maxDetourKm) {
            EnrouteDecision(
                allowed = true,
                reason = "Embarque a frente na rota (desvio de ${fmt(detour)} km).",
                detourKm = detour,
                distanceToDropoffKm = distanceToDropoff
            )
        } else {
            EnrouteDecision(
                allowed = false,
                reason = "Desvio de ${fmt(detour)} km acima do limite (${fmt(config.maxDetourKm)} km).",
                detourKm = detour,
                distanceToDropoffKm = distanceToDropoff
            )
        }
    }

    /** 0 = no embarque, 1 = no desembarque, <0 = atras do embarque. */
    internal fun projectionRatio(a: EnroutePoint, b: EnroutePoint, p: EnroutePoint): Double {
        val ax = b.lon - a.lon
        val ay = b.lat - a.lat
        val lengthSq = ax * ax + ay * ay
        if (lengthSq <= 0.0) return 0.0
        val px = p.lon - a.lon
        val py = p.lat - a.lat
        return (px * ax + py * ay) / lengthSq
    }

    /** Menor distancia do ponto ate a polilinha restante (km). */
    internal fun detourAlongRoute(route: List<EnroutePoint>, point: EnroutePoint): Double {
        var best = Double.MAX_VALUE
        for (i in 0 until route.size - 1) {
            val d = pointToSegmentKm(route[i], route[i + 1], point)
            if (d < best) best = d
        }
        return if (best == Double.MAX_VALUE) 0.0 else best
    }

    private fun pointToSegmentKm(a: EnroutePoint, b: EnroutePoint, p: EnroutePoint): Double {
        // Projecao plana local (suficiente para trechos urbanos).
        val latRef = Math.toRadians((a.lat + b.lat) / 2.0)
        val x = { q: EnroutePoint -> q.lon * cos(latRef) }
        val y = { q: EnroutePoint -> q.lat }
        val ax = x(a); val ay = y(a)
        val bx = x(b); val by = y(b)
        val px = x(p); val py = y(p)
        val dx = bx - ax; val dy = by - ay
        val lengthSq = dx * dx + dy * dy
        val t = if (lengthSq <= 0.0) 0.0 else (((px - ax) * dx + (py - ay) * dy) / lengthSq).coerceIn(0.0, 1.0)
        val projX = ax + t * dx
        val projY = ay + t * dy
        val dLat = py - projY
        val dLon = (px - projX) / cos(latRef).coerceAtLeast(0.000001)
        return haversineKm(EnroutePoint(p.lat, p.lon), EnroutePoint(p.lat + dLat, p.lon + dLon))
    }

    fun haversineKm(a: EnroutePoint, b: EnroutePoint): Double {
        val r = 6371.0
        val dLat = Math.toRadians(b.lat - a.lat)
        val dLon = Math.toRadians(b.lon - a.lon)
        val lat1 = Math.toRadians(a.lat)
        val lat2 = Math.toRadians(b.lat)
        val h = sin(dLat / 2) * sin(dLat / 2) +
            cos(lat1) * cos(lat2) * sin(dLon / 2) * sin(dLon / 2)
        return 2 * r * asin(sqrt(h.coerceIn(0.0, 1.0)))
    }

    private fun fmt(value: Double): String = "%.1f".format(value).replace('.', ',')
}
