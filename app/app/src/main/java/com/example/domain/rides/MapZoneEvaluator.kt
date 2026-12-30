package com.example.domain.rides

import com.example.data.local.MapZoneEntity
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

enum class MapZoneShape(val label: String) {
    SQUARE("Quadrado"),
    HEXAGON("Hexágono"),
    FREEHAND("Livre")
}

enum class MapZoneBlockMode(
    val label: String,
    val shortBadge: String,
    val description: String
) {
    PICKUP("Bloquear embarque", "EMB", "Impede o robô de aceitar corridas que buscam passageiro dentro desta zona."),
    DROPOFF("Bloquear desembarque", "DES", "Impede o robô de aceitar corridas com destino dentro desta zona."),
    BOTH("Bloquear ambos", "AMBOS", "Bloqueia tanto embarque quanto desembarque dentro desta zona.")
}

data class LatLonPoint(
    val lat: Double,
    val lon: Double
)

data class MapZoneCheckResult(
    val blocked: Boolean,
    val reason: String? = null,
    val matchedZone: MapZoneEntity? = null
)

object MapZoneEvaluator {

    fun parsePoints(serialized: String): List<LatLonPoint> {
        if (serialized.isBlank()) return emptyList()
        return serialized.split(";").mapNotNull { token ->
            val parts = token.trim().split(",")
            if (parts.size != 2) return@mapNotNull null
            val lat = parts[0].toDoubleOrNull() ?: return@mapNotNull null
            val lon = parts[1].toDoubleOrNull() ?: return@mapNotNull null
            if (!lat.isFinite() || !lon.isFinite()) return@mapNotNull null
            LatLonPoint(lat.coerceIn(-85.0, 85.0), lon.coerceIn(-180.0, 180.0))
        }
    }

    fun serializePoints(points: List<LatLonPoint>): String {
        return points.joinToString(";") { "%.6f,%.6f".format(java.util.Locale.US, it.lat, it.lon) }
    }

    fun centroidOf(points: List<LatLonPoint>): LatLonPoint? {
        if (points.isEmpty()) return null
        val avgLat = points.sumOf { it.lat } / points.size.toDouble()
        val avgLon = points.sumOf { it.lon } / points.size.toDouble()
        return LatLonPoint(avgLat, avgLon)
    }

    fun createSquarePolygon(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double
    ): List<LatLonPoint> {
        val minLat = min(lat1, lat2)
        val maxLat = max(lat1, lat2)
        val minLon = min(lon1, lon2)
        val maxLon = max(lon1, lon2)
        return listOf(
            LatLonPoint(maxLat, minLon),
            LatLonPoint(maxLat, maxLon),
            LatLonPoint(minLat, maxLon),
            LatLonPoint(minLat, minLon)
        )
    }

    fun createHexagonPolygon(
        centerLat: Double,
        centerLon: Double,
        edgeLat: Double,
        edgeLon: Double
    ): List<LatLonPoint> {
        val cosLat = cos(Math.toRadians(centerLat)).coerceAtLeast(0.25)
        val dLat = edgeLat - centerLat
        val dLonVisual = (edgeLon - centerLon) * cosLat
        val radiusLat = hypot(dLat, dLonVisual).coerceAtLeast(0.0008)
        return (0 until 6).map { i ->
            val angle = Math.toRadians(i * 60.0 - 30.0)
            val lat = centerLat + radiusLat * sin(angle)
            val lon = centerLon + (radiusLat * cos(angle)) / cosLat
            LatLonPoint(lat.coerceIn(-85.0, 85.0), lon.coerceIn(-180.0, 180.0))
        }
    }

    fun simplifyFreehandPolygon(
        points: List<LatLonPoint>,
        toleranceDeg: Double = 0.00022
    ): List<LatLonPoint> {
        if (points.size <= 4) return points
        val simplified = douglasPeucker(points, toleranceDeg)
        return if (simplified.size >= 3) simplified else points.take(3)
    }

    private fun douglasPeucker(points: List<LatLonPoint>, epsilon: Double): List<LatLonPoint> {
        if (points.size < 3) return points
        var maxDistance = 0.0
        var index = 0
        val first = points.first()
        val last = points.last()
        for (i in 1 until points.lastIndex) {
            val d = perpendicularDistance(points[i], first, last)
            if (d > maxDistance) {
                index = i
                maxDistance = d
            }
        }
        return if (maxDistance > epsilon) {
            val left = douglasPeucker(points.subList(0, index + 1), epsilon)
            val right = douglasPeucker(points.subList(index, points.size), epsilon)
            left.dropLast(1) + right
        } else {
            listOf(first, last)
        }
    }

    private fun perpendicularDistance(p: LatLonPoint, start: LatLonPoint, end: LatLonPoint): Double {
        val dx = end.lon - start.lon
        val dy = end.lat - start.lat
        if (abs(dx) < 1e-12 && abs(dy) < 1e-12) {
            return hypot(p.lon - start.lon, p.lat - start.lat)
        }
        val num = abs(dy * p.lon - dx * p.lat + end.lon * start.lat - end.lat * start.lon)
        val den = hypot(dx, dy)
        return num / den
    }

    /**
     * Teste rapido ponto-em-poligono (bounding box + ray-casting even-odd rule).
     */
    fun containsPoint(
        polygon: List<LatLonPoint>,
        lat: Double,
        lon: Double
    ): Boolean {
        if (polygon.size < 3) return false
        var minLat = Double.POSITIVE_INFINITY
        var maxLat = Double.NEGATIVE_INFINITY
        var minLon = Double.POSITIVE_INFINITY
        var maxLon = Double.NEGATIVE_INFINITY
        for (pt in polygon) {
            if (pt.lat < minLat) minLat = pt.lat
            if (pt.lat > maxLat) maxLat = pt.lat
            if (pt.lon < minLon) minLon = pt.lon
            if (pt.lon > maxLon) maxLon = pt.lon
        }
        if (lat < minLat || lat > maxLat || lon < minLon || lon > maxLon) return false

        var inside = false
        var j = polygon.lastIndex
        for (i in polygon.indices) {
            val yi = polygon[i].lat
            val xi = polygon[i].lon
            val yj = polygon[j].lat
            val xj = polygon[j].lon

            val intersects = ((yi > lat) != (yj > lat)) &&
                (lon < (xj - xi) * (lat - yi) / ((yj - yi).takeIf { abs(it) > 1e-15 } ?: 1e-15) + xi)
            if (intersects) inside = !inside
            j = i
        }
        return inside
    }

    fun evaluateZones(
        zones: List<MapZoneEntity>,
        originCoords: LatLonPoint?,
        destinationCoords: LatLonPoint?
    ): MapZoneCheckResult {
        if (zones.isEmpty()) return MapZoneCheckResult(blocked = false)
        for (zone in zones) {
            if (!zone.enabled) continue
            val mode = runCatching { MapZoneBlockMode.valueOf(zone.blockMode) }
                .getOrDefault(MapZoneBlockMode.BOTH)
            val polygon = parsePoints(zone.pointsSerialized)
            if (polygon.size < 3) continue

            val blocksPickup = mode == MapZoneBlockMode.PICKUP || mode == MapZoneBlockMode.BOTH
            val blocksDropoff = mode == MapZoneBlockMode.DROPOFF || mode == MapZoneBlockMode.BOTH

            if (blocksPickup && originCoords != null && containsPoint(polygon, originCoords.lat, originCoords.lon)) {
                return MapZoneCheckResult(
                    blocked = true,
                    reason = "Zona bloqueada para embarque (${zone.name})",
                    matchedZone = zone
                )
            }
            if (blocksDropoff && destinationCoords != null && containsPoint(polygon, destinationCoords.lat, destinationCoords.lon)) {
                return MapZoneCheckResult(
                    blocked = true,
                    reason = "Zona bloqueada para desembarque (${zone.name})",
                    matchedZone = zone
                )
            }
        }
        return MapZoneCheckResult(blocked = false)
    }
}
