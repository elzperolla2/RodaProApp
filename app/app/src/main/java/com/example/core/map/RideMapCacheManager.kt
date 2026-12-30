package com.example.core.map

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.Shader
import android.location.LocationManager
import android.util.LruCache
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sinh
import kotlin.math.tan

data class GeoPoint(val lat: Double, val lon: Double)

data class TileKey(val z: Int, val x: Int, val y: Int)

data class RouteGeometry(
    val origin: GeoPoint,
    val destination: GeoPoint,
    val polyline: List<GeoPoint>,
    val distanceKm: Double,
    val durationMinutes: Int,
    val isRegionOnly: Boolean
)

data class RideMapSnapshot(
    val file: File,
    val bitmap: Bitmap,
    val isRegionOnly: Boolean,
    val distanceKm: Double,
    val durationMinutes: Int
)

/**
 * Motor único de mapa gratuito (OpenStreetMap + OSRM), cache offline em disco
 * por cidade e geração de "print" PNG real salvo por corrida.
 *
 * Zero chaves de API pagas e zero marcas d'água ("API KEY REQUIRED" eliminado):
 * os tiles padrão do OpenStreetMap são transformados em estilo obsidiana escuro
 * via ColorMatrix direto no Canvas do Android.
 */
object RideMapCacheManager {
    const val SNAPSHOT_WIDTH = 840
    const val SNAPSHOT_HEIGHT = 400
    const val TILE_SIZE = 256
    private const val MAX_DISK_CACHE_BYTES = 40L * 1024L * 1024L
    private const val MAX_DISK_CACHE_FILES = 1200
    private const val USER_AGENT = "RodaNorteDriverApp/3.7 (Android; +https://rodanorte.app)"
    private const val PREFS_NAME = "rodanorte_map_cache_prefs"
    private const val GEO_PREFS_NAME = "rodanorte_geo_cache"
    private const val PRECACHE_INTERVAL_MS = 12L * 60L * 60L * 1000L

    private val memoryTiles = object : LruCache<TileKey, Bitmap>(260) {}
    private val memorySnapshots = object : LruCache<Long, RideMapSnapshot>(40) {}
    private val memoryGeo = ConcurrentHashMap<String, GeoPoint>()
    private val inFlightSnapshots = ConcurrentHashMap<Long, Boolean>()
    private val tileDownloadGate = Semaphore(8)
    private val tileHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectionPool(ConnectionPool(8, 5, TimeUnit.MINUTES))
            .connectTimeout(4000, TimeUnit.MILLISECONDS)
            .readTimeout(4500, TimeUnit.MILLISECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    fun getMemoryTile(key: TileKey): Bitmap? = memoryTiles.get(key)

    fun getMemorySnapshot(rideId: Long): RideMapSnapshot? =
        if (rideId > 0L) memorySnapshots.get(rideId) else null

    /**
     * Pré-carrega os tiles mais recentes do disco para RAM para abertura instantânea.
     */
    suspend fun warmMemoryCacheFromDisk(context: Context, maxTiles: Int = 64): Int =
        withContext(Dispatchers.IO) {
            val dir = tileCacheDir(context)
            val files = dir.listFiles { f -> f.isFile && f.name.endsWith(".png") }
                ?.sortedByDescending { it.lastModified() }
                ?.take(maxTiles)
                ?: return@withContext 0
            var loaded = 0
            files.forEach { file ->
                val parts = file.nameWithoutExtension.split("_")
                if (parts.size == 3) {
                    val z = parts[0].toIntOrNull()
                    val x = parts[1].toIntOrNull()
                    val y = parts[2].toIntOrNull()
                    if (z != null && x != null && y != null) {
                        val key = TileKey(z, x, y)
                        if (memoryTiles.get(key) == null) {
                            runCatching { BitmapFactory.decodeFile(file.absolutePath) }
                                .getOrNull()
                                ?.let { bmp ->
                                    memoryTiles.put(key, bmp)
                                    loaded++
                                }
                        }
                    }
                }
            }
            loaded
        }

    /**
     * Matriz de cores que converte tiles claros padrão do OpenStreetMap em um
     * mapa escuro obsidiana suave, mantendo ruas e nomes legíveis sem brilho excessivo.
     */
    fun createObsidianMapColorMatrix(): ColorMatrix {
        val desaturate = ColorMatrix().apply { setSaturation(0.28f) }
        val invertAndTint = ColorMatrix(
            floatArrayOf(
                -0.88f, 0.00f, 0.00f, 0f, 236f,
                0.00f, -0.84f, 0.00f, 0f, 234f,
                0.00f, 0.00f, -0.76f, 0f, 224f,
                0.00f, 0.00f, 0.00f, 1f, 0f
            )
        )
        desaturate.postConcat(invertAndTint)
        return desaturate
    }

    fun lonToWorldX(lon: Double, zoom: Int): Double =
        ((lon + 180.0) / 360.0) * (2.0.pow(zoom) * TILE_SIZE)

    fun latToWorldY(lat: Double, zoom: Int): Double {
        val safeLat = lat.coerceIn(-85.0511, 85.0511)
        val rad = Math.toRadians(safeLat)
        return (1.0 - ln(tan(rad) + 1.0 / cos(rad)) / PI) / 2.0 * (2.0.pow(zoom) * TILE_SIZE)
    }

    fun worldXToLon(wx: Double, zoom: Int): Double {
        val worldSize = 2.0.pow(zoom) * TILE_SIZE
        return ((wx / worldSize) * 360.0 - 180.0).coerceIn(-180.0, 180.0)
    }

    fun worldYToLat(wy: Double, zoom: Int): Double {
        val worldSize = 2.0.pow(zoom) * TILE_SIZE
        val n = PI - 2.0 * PI * (wy / worldSize)
        return Math.toDegrees(atan(sinh(n))).coerceIn(-85.0511, 85.0511)
    }

    fun chooseZoom(points: List<GeoPoint>, widthPx: Float, heightPx: Float): Int {
        if (points.size <= 1) return 13
        val minLat = points.minOf { it.lat }
        val maxLat = points.maxOf { it.lat }
        val minLon = points.minOf { it.lon }
        val maxLon = points.maxOf { it.lon }
        for (z in 15 downTo 10) {
            val spanX = abs(lonToWorldX(maxLon, z) - lonToWorldX(minLon, z))
            val spanY = abs(latToWorldY(minLat, z) - latToWorldY(maxLat, z))
            if (spanX <= widthPx * 0.72 && spanY <= heightPx * 0.62) {
                return z
            }
        }
        return 10
    }

    /**
     * Calcula TODOS os tiles necessários para cobrir 100% de uma área centrada em
     * ([centerWx], [centerWy]) com dimensões [widthPx] x [heightPx], evitando
     * qualquer faixa vazia nas bordas.
     */
    fun computeCoveringTiles(
        centerWx: Double,
        centerWy: Double,
        zoom: Int,
        widthPx: Int,
        heightPx: Int
    ): List<TileKey> {
        val maxTile = (1 shl zoom) - 1
        val halfW = widthPx / 2.0
        val halfH = heightPx / 2.0
        val startX = max(0, floor((centerWx - halfW) / TILE_SIZE).toInt())
        val endX = min(maxTile, floor((centerWx + halfW - 0.01) / TILE_SIZE).toInt())
        val startY = max(0, floor((centerWy - halfH) / TILE_SIZE).toInt())
        val endY = min(maxTile, floor((centerWy + halfH - 0.01) / TILE_SIZE).toInt())
        val out = ArrayList<TileKey>((endX - startX + 1) * (endY - startY + 1))
        for (tx in startX..endX) {
            for (ty in startY..endY) {
                out.add(TileKey(zoom, tx, ty))
            }
        }
        return out
    }

    private fun tileCacheDir(context: Context): File =
        File(context.cacheDir, "osm_tiles").apply { mkdirs() }

    private fun snapshotDir(context: Context): File =
        File(context.filesDir, "ride_maps").apply { mkdirs() }

    fun tileFile(context: Context, key: TileKey): File =
        File(tileCacheDir(context), "${key.z}_${key.x}_${key.y}.png")

    fun snapshotFile(context: Context, rideId: Long): File =
        File(snapshotDir(context), "ride_$rideId.png")

    private fun snapshotMetaFile(context: Context, rideId: Long): File =
        File(snapshotDir(context), "ride_$rideId.meta")

    fun hasSnapshot(context: Context, rideId: Long): Boolean {
        if (rideId <= 0L) return false
        val f = snapshotFile(context, rideId)
        return f.exists() && f.length() > 1024L
    }

    fun deleteSnapshot(context: Context, rideId: Long) {
        if (rideId <= 0L) return
        memorySnapshots.remove(rideId)
        runCatching { snapshotFile(context, rideId).delete() }
        runCatching { snapshotMetaFile(context, rideId).delete() }
    }

    fun loadSnapshot(context: Context, rideId: Long): RideMapSnapshot? {
        if (rideId <= 0L) return null
        memorySnapshots.get(rideId)?.let { cached ->
            if (!cached.bitmap.isRecycled) return cached
        }
        val png = snapshotFile(context, rideId)
        if (!png.exists() || png.length() <= 1024L) return null
        val bmp = runCatching { BitmapFactory.decodeFile(png.absolutePath) }.getOrNull() ?: return null
        val meta = runCatching {
            val mf = snapshotMetaFile(context, rideId)
            if (mf.exists()) JSONObject(mf.readText()) else null
        }.getOrNull()
        return RideMapSnapshot(
            file = png,
            bitmap = bmp,
            isRegionOnly = meta?.optBoolean("isRegionOnly", false) ?: false,
            distanceKm = meta?.optDouble("distanceKm", 0.0) ?: 0.0,
            durationMinutes = meta?.optInt("durationMinutes", 0) ?: 0
        ).also { memorySnapshots.put(rideId, it) }
    }

    fun saveTileToDisk(context: Context, key: TileKey, bytes: ByteArray) {
        val target = tileFile(context, key)
        val tmp = File(target.parentFile, "${target.name}.tmp")
        runCatching {
            FileOutputStream(tmp).use { it.write(bytes) }
            if (target.exists()) target.delete()
            tmp.renameTo(target)
        }.onFailure {
            runCatching { tmp.delete() }
        }
    }

    fun readTileFromDisk(context: Context, key: TileKey): Bitmap? {
        memoryTiles.get(key)?.let { return it }
        val file = tileFile(context, key)
        if (!file.exists() || file.length() < 128L) return null
        val bmp = runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull() ?: return null
        file.setLastModified(System.currentTimeMillis())
        memoryTiles.put(key, bmp)
        return bmp
    }

    fun pruneTileCacheIfNeeded(context: Context) {
        runCatching {
            val dir = tileCacheDir(context)
            val files = dir.listFiles { f -> f.isFile && f.name.endsWith(".png") } ?: return
            var totalBytes = files.sumOf { it.length() }
            if (files.size <= MAX_DISK_CACHE_FILES && totalBytes <= MAX_DISK_CACHE_BYTES) return
            val sorted = files.sortedBy { it.lastModified() }
            var remaining = sorted.size
            for (file in sorted) {
                if (remaining <= MAX_DISK_CACHE_FILES * 8 / 10 && totalBytes <= MAX_DISK_CACHE_BYTES * 8 / 10) {
                    break
                }
                val len = file.length()
                if (file.delete()) {
                    totalBytes -= len
                    remaining--
                }
            }
        }
    }

    private fun openGet(urlStr: String, timeoutMs: Int = 6000): HttpURLConnection {
        val conn = URL(urlStr).openConnection() as HttpURLConnection
        conn.requestMethod = "GET"
        conn.connectTimeout = timeoutMs
        conn.readTimeout = timeoutMs
        conn.setRequestProperty("User-Agent", USER_AGENT)
        conn.setRequestProperty("Accept-Language", "pt-BR,pt;q=0.9")
        return conn
    }

    suspend fun loadOrFetchTile(context: Context, key: TileKey, allowNetwork: Boolean = true): Bitmap? =
        withContext(Dispatchers.IO) {
            readTileFromDisk(context, key)?.let { return@withContext it }
            if (!allowNetwork) return@withContext null
            val url = "https://tile.openstreetmap.org/${key.z}/${key.x}/${key.y}.png"
            val bytes = tileDownloadGate.withPermit {
                runCatching {
                    val req = Request.Builder()
                        .url(url)
                        .header("User-Agent", USER_AGENT)
                        .header("Accept-Language", "pt-BR,pt;q=0.9")
                        .build()
                    tileHttpClient.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) return@runCatching null
                        val data = resp.body?.bytes() ?: return@runCatching null
                        if (data.size < 128) null else data
                    }
                }.getOrNull()
            } ?: return@withContext null
            val bmp = runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }.getOrNull()
                ?: return@withContext null
            saveTileToDisk(context, key, bytes)
            memoryTiles.put(key, bmp)
            bmp
        }

    private fun getCachedGeo(context: Context, queryKey: String): GeoPoint? {
        memoryGeo[queryKey]?.let { return it }
        val prefs = context.getSharedPreferences(GEO_PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(queryKey, null) ?: return null
        val parts = raw.split(",")
        if (parts.size != 2) return null
        val lat = parts[0].toDoubleOrNull() ?: return null
        val lon = parts[1].toDoubleOrNull() ?: return null
        return GeoPoint(lat, lon).also { memoryGeo[queryKey] = it }
    }

    private fun putCachedGeo(context: Context, queryKey: String, point: GeoPoint) {
        memoryGeo[queryKey] = point
        context.getSharedPreferences(GEO_PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(queryKey, "${point.lat},${point.lon}")
            .apply()
    }

    private suspend fun queryNominatim(context: Context, query: String): GeoPoint? {
        val key = query.trim().lowercase(Locale.ROOT)
        getCachedGeo(context, key)?.let { return it }
        val encoded = runCatching { URLEncoder.encode(query.trim(), "UTF-8") }.getOrNull() ?: return null
        val url = "https://nominatim.openstreetmap.org/search?format=json&limit=1&countrycodes=br&q=$encoded"
        val point = runCatching {
            val conn = openGet(url, timeoutMs = 5000)
            try {
                if (conn.responseCode != 200) return@runCatching null
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val arr = JSONArray(body)
                if (arr.length() == 0) return@runCatching null
                val obj = arr.getJSONObject(0)
                val lat = obj.getString("lat").toDoubleOrNull() ?: return@runCatching null
                val lon = obj.getString("lon").toDoubleOrNull() ?: return@runCatching null
                GeoPoint(lat, lon)
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
        if (point != null) {
            putCachedGeo(context, key, point)
        }
        return point
    }

    suspend fun geocodeProgressive(
        context: Context,
        rawQuery: String,
        cityHint: String
    ): GeoPoint? = withContext(Dispatchers.IO) {
        val cleaned = rawQuery.trim()
        val city = cityHint.trim()
        if (cleaned.length < 3 && city.length < 3) return@withContext null

        val cityShort = city.substringBefore("-").trim()
        val hasCity = cityShort.isNotBlank() && cleaned.contains(cityShort, ignoreCase = true)

        val candidates = buildList {
            if (cleaned.length >= 3) {
                add(if (hasCity || city.isBlank()) "$cleaned, Brasil" else "$cleaned, $city, Brasil")
                val streetOnly = cleaned
                    .substringBefore(" - ")
                    .replace(Regex(",?\\s*\\d+\\w*"), "")
                    .replace(Regex("^R\\.\\s*", RegexOption.IGNORE_CASE), "Rua ")
                    .replace(Regex("^Av\\.\\s*", RegexOption.IGNORE_CASE), "Avenida ")
                    .trim()
                if (streetOnly.length >= 4 && streetOnly != cleaned) {
                    add(if (city.isBlank()) "$streetOnly, Brasil" else "$streetOnly, $city, Brasil")
                }
                val afterDash = cleaned.substringAfter(" - ", "").substringBefore(",").trim()
                if (afterDash.length >= 3 && city.isNotBlank()) {
                    add("$afterDash, $city, Brasil")
                }
            }
            if (city.isNotBlank()) {
                add("$city, Brasil")
            }
        }.distinct()

        for (candidate in candidates) {
            queryNominatim(context, candidate)?.let { return@withContext it }
        }
        null
    }

    suspend fun fetchOsrmRoute(origin: GeoPoint, dest: GeoPoint): RouteGeometry = withContext(Dispatchers.IO) {
        val url = String.format(
            Locale.US,
            "https://router.project-osrm.org/route/v1/driving/%.6f,%.6f;%.6f,%.6f?overview=full&geometries=geojson",
            origin.lon, origin.lat, dest.lon, dest.lat
        )
        runCatching {
            val conn = openGet(url, timeoutMs = 6000)
            try {
                if (conn.responseCode != 200) return@runCatching null
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(body)
                val routes = json.optJSONArray("routes") ?: return@runCatching null
                if (routes.length() == 0) return@runCatching null
                val first = routes.getJSONObject(0)
                val distKm = first.optDouble("distance", 0.0) / 1000.0
                val durMin = (first.optDouble("duration", 0.0) / 60.0).roundToInt().coerceAtLeast(1)
                val coords = first.getJSONObject("geometry").getJSONArray("coordinates")
                val points = ArrayList<GeoPoint>(coords.length())
                for (i in 0 until coords.length()) {
                    val pair = coords.getJSONArray(i)
                    points.add(GeoPoint(pair.getDouble(1), pair.getDouble(0)))
                }
                if (points.size >= 2) {
                    RouteGeometry(origin, dest, points, distKm, durMin, isRegionOnly = false)
                } else null
            } finally {
                conn.disconnect()
            }
        }.getOrNull() ?: RouteGeometry(
            origin = origin,
            destination = dest,
            polyline = listOf(origin, dest),
            distanceKm = 0.0,
            durationMinutes = 0,
            isRegionOnly = false
        )
    }

    /**
     * Renderiza o bitmap final estilo "print" (840x400 px) com tiles OSM escuros
     * cobrindo 100% da área + rota real + pinos de embarque/destino.
     */
    fun renderSnapshotBitmap(
        route: RouteGeometry,
        tiles: Map<TileKey, Bitmap>,
        zoom: Int,
        gradeColorArgb: Int,
        widthPx: Int = SNAPSHOT_WIDTH,
        heightPx: Int = SNAPSHOT_HEIGHT
    ): Bitmap {
        val out = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(Color.parseColor("#0D151F"))

        val minWx = route.polyline.minOf { lonToWorldX(it.lon, zoom) }
        val maxWx = route.polyline.maxOf { lonToWorldX(it.lon, zoom) }
        val minWy = route.polyline.minOf { latToWorldY(it.lat, zoom) }
        val maxWy = route.polyline.maxOf { latToWorldY(it.lat, zoom) }
        val centerWx = (minWx + maxWx) / 2.0
        val centerWy = (minWy + maxWy) / 2.0

        val tilePaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(createObsidianMapColorMatrix())
        }
        val srcRect = Rect(0, 0, TILE_SIZE, TILE_SIZE)
        tiles.forEach { (key, bmp) ->
            val left = (key.x * TILE_SIZE - centerWx + widthPx / 2.0).roundToInt()
            val top = (key.y * TILE_SIZE - centerWy + heightPx / 2.0).roundToInt()
            val dst = Rect(left, top, left + TILE_SIZE + 1, top + TILE_SIZE + 1)
            canvas.drawBitmap(bmp, srcRect, dst, tilePaint)
        }

        // Vinheta escura sutil nas bordas para destacar o trajeto
        val vignettePaint = Paint().apply {
            shader = LinearGradient(
                0f, 0f, 0f, heightPx.toFloat(),
                intArrayOf(
                    Color.parseColor("#550A0F14"),
                    Color.parseColor("#180A0F14"),
                    Color.parseColor("#750A0F14")
                ),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, widthPx.toFloat(), heightPx.toFloat(), vignettePaint)

        if (route.isRegionOnly) {
            val cx = widthPx / 2f
            val cy = heightPx / 2f
            val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(60, Color.red(gradeColorArgb), Color.green(gradeColorArgb), Color.blue(gradeColorArgb))
            }
            val midPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(120, Color.red(gradeColorArgb), Color.green(gradeColorArgb), Color.blue(gradeColorArgb))
            }
            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = gradeColorArgb }
            val whitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
            canvas.drawCircle(cx, cy, 48f, glowPaint)
            canvas.drawCircle(cx, cy, 24f, midPaint)
            canvas.drawCircle(cx, cy, 10f, dotPaint)
            canvas.drawCircle(cx, cy, 3.5f, whitePaint)
        } else {
            val path = Path()
            route.polyline.forEachIndexed { idx, pt ->
                val px = (lonToWorldX(pt.lon, zoom) - centerWx + widthPx / 2.0).toFloat()
                val py = (latToWorldY(pt.lat, zoom) - centerWy + heightPx / 2.0).toFloat()
                if (idx == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            val glowStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 14f
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                color = Color.argb(95, Color.red(gradeColorArgb), Color.green(gradeColorArgb), Color.blue(gradeColorArgb))
            }
            val coreStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 5.5f
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                color = gradeColorArgb
            }
            canvas.drawPath(path, glowStroke)
            canvas.drawPath(path, coreStroke)

            val ox = (lonToWorldX(route.origin.lon, zoom) - centerWx + widthPx / 2.0).toFloat()
            val oy = (latToWorldY(route.origin.lat, zoom) - centerWy + heightPx / 2.0).toFloat()
            val dx = (lonToWorldX(route.destination.lon, zoom) - centerWx + widthPx / 2.0).toFloat()
            val dy = (latToWorldY(route.destination.lat, zoom) - centerWy + heightPx / 2.0).toFloat()

            drawPin(canvas, ox, oy, Color.parseColor("#22C55E"))
            drawPin(canvas, dx, dy, Color.parseColor("#EF4444"))
        }
        return out
    }

    private fun drawPin(canvas: Canvas, x: Float, y: Float, colorArgb: Int) {
        val halo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(85, Color.red(colorArgb), Color.green(colorArgb), Color.blue(colorArgb))
        }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorArgb }
        val center = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        canvas.drawCircle(x, y, 20f, halo)
        canvas.drawCircle(x, y, 9.5f, fill)
        canvas.drawCircle(x, y, 3.5f, center)
    }

    internal fun saveSnapshotAtomically(
        context: Context,
        rideId: Long,
        bitmap: Bitmap,
        route: RouteGeometry
    ): File? {
        val target = snapshotFile(context, rideId)
        val tmp = File(target.parentFile, "${target.name}.tmp")
        val ok = runCatching {
            FileOutputStream(tmp).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 92, fos)
            }
            if (target.exists()) target.delete()
            tmp.renameTo(target)
        }.getOrDefault(false)
        if (!ok) {
            runCatching { tmp.delete() }
            return null
        }
        runCatching {
            val polyArray = JSONArray().apply {
                route.polyline.forEach { pt ->
                    put(JSONArray().put(pt.lat).put(pt.lon))
                }
            }
            val meta = JSONObject().apply {
                put("isRegionOnly", route.isRegionOnly)
                put("distanceKm", route.distanceKm)
                put("durationMinutes", route.durationMinutes)
                put("originLat", route.origin.lat)
                put("originLon", route.origin.lon)
                put("destLat", route.destination.lat)
                put("destLon", route.destination.lon)
                put("polyline", polyArray)
                put("savedAt", System.currentTimeMillis())
            }
            snapshotMetaFile(context, rideId).writeText(meta.toString())
        }
        return target
    }

    fun loadRouteFromMeta(context: Context, rideId: Long): RouteGeometry? {
        if (rideId <= 0L) return null
        val mf = snapshotMetaFile(context, rideId)
        if (!mf.exists()) return null
        return runCatching {
            val meta = JSONObject(mf.readText())
            if (!meta.has("originLat") || !meta.has("destLat")) return@runCatching null
            val origin = GeoPoint(meta.getDouble("originLat"), meta.getDouble("originLon"))
            val dest = GeoPoint(meta.getDouble("destLat"), meta.getDouble("destLon"))
            val polyJson = meta.optJSONArray("polyline")
            val poly = if (polyJson != null && polyJson.length() > 0) {
                buildList(polyJson.length()) {
                    for (i in 0 until polyJson.length()) {
                        val pair = polyJson.optJSONArray(i) ?: continue
                        if (pair.length() >= 2) {
                            add(GeoPoint(pair.getDouble(0), pair.getDouble(1)))
                        }
                    }
                }
            } else {
                listOf(origin, dest)
            }
            RouteGeometry(
                origin = origin,
                destination = dest,
                polyline = poly.ifEmpty { listOf(origin, dest) },
                distanceKm = meta.optDouble("distanceKm", 0.0),
                durationMinutes = meta.optInt("durationMinutes", 0),
                isRegionOnly = meta.optBoolean("isRegionOnly", false)
            )
        }.getOrNull()
    }

    suspend fun resolveRouteGeometry(
        context: Context,
        rideId: Long,
        originText: String,
        destinationText: String,
        cityHint: String,
        allowNetwork: Boolean = true
    ): RouteGeometry? = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        loadRouteFromMeta(appCtx, rideId)?.let { return@withContext it }
        if (originText.isBlank() && destinationText.isBlank() && cityHint.isBlank()) {
            return@withContext null
        }
        val (o, d) = coroutineScope {
            val oDef = async {
                if (originText.isNotBlank()) geocodeProgressive(appCtx, originText, cityHint)
                else geocodeProgressive(appCtx, cityHint, cityHint)
            }
            val dDef = async {
                if (destinationText.isNotBlank()) geocodeProgressive(appCtx, destinationText, cityHint)
                else geocodeProgressive(appCtx, cityHint, cityHint)
            }
            oDef.await() to dDef.await()
        }
        val startPt = o ?: d
        val endPt = d ?: o
        if (startPt == null || endPt == null) return@withContext null

        val samePoint = abs(startPt.lat - endPt.lat) < 0.0005 && abs(startPt.lon - endPt.lon) < 0.0005
        if (samePoint || !allowNetwork) {
            RouteGeometry(
                origin = startPt,
                destination = endPt,
                polyline = if (samePoint) listOf(startPt) else listOf(startPt, endPt),
                distanceKm = 0.0,
                durationMinutes = 0,
                isRegionOnly = samePoint
            )
        } else {
            fetchOsrmRoute(startPt, endPt)
        }
    }

    suspend fun fetchTilesForViewport(
        context: Context,
        keys: List<TileKey>,
        allowNetwork: Boolean = true
    ): Map<TileKey, Bitmap> = withContext(Dispatchers.IO) {
        if (keys.isEmpty()) return@withContext emptyMap()
        val appCtx = context.applicationContext
        val pairs = coroutineScope {
            keys.take(28).map { key ->
                async {
                    loadOrFetchTile(appCtx, key, allowNetwork = allowNetwork)?.let { key to it }
                }
            }.awaitAll().filterNotNull()
        }
        pairs.toMap()
    }

    /**
     * Retorna o "print" salvo da corrida instantaneamente (se existir). Caso contrário,
     * consulta Nominatim + OSRM + tiles OSM em cache/rede, renderiza, salva atomicamente
     * e devolve o snapshot pronto.
     */
    suspend fun getOrGenerateSnapshot(
        context: Context,
        rideId: Long,
        originText: String,
        destinationText: String,
        cityHint: String,
        gradeColorArgb: Int,
        allowNetwork: Boolean = true
    ): RideMapSnapshot? = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        if (rideId > 0L) {
            loadSnapshot(appCtx, rideId)?.let { return@withContext it }
        }
        if (originText.isBlank() && destinationText.isBlank() && cityHint.isBlank()) {
            return@withContext null
        }
        if (rideId > 0L && inFlightSnapshots.putIfAbsent(rideId, true) != null) {
            // Já existe geração em andamento para essa corrida; aguarda até 4s pelo arquivo.
            repeat(20) {
                kotlinx.coroutines.delay(200)
                loadSnapshot(appCtx, rideId)?.let { return@withContext it }
            }
            return@withContext null
        }
        try {
            val (o, d) = coroutineScope {
                val oDef = async {
                    if (originText.isNotBlank()) geocodeProgressive(appCtx, originText, cityHint)
                    else geocodeProgressive(appCtx, cityHint, cityHint)
                }
                val dDef = async {
                    if (destinationText.isNotBlank()) geocodeProgressive(appCtx, destinationText, cityHint)
                    else geocodeProgressive(appCtx, cityHint, cityHint)
                }
                oDef.await() to dDef.await()
            }
            val startPt = o ?: d
            val endPt = d ?: o
            if (startPt == null || endPt == null) return@withContext null

            val samePoint = abs(startPt.lat - endPt.lat) < 0.0005 && abs(startPt.lon - endPt.lon) < 0.0005
            val route = if (samePoint || !allowNetwork) {
                RouteGeometry(
                    origin = startPt,
                    destination = endPt,
                    polyline = if (samePoint) listOf(startPt) else listOf(startPt, endPt),
                    distanceKm = 0.0,
                    durationMinutes = 0,
                    isRegionOnly = samePoint
                )
            } else {
                fetchOsrmRoute(startPt, endPt)
            }

            val zoom = if (route.isRegionOnly) 13 else chooseZoom(
                route.polyline,
                SNAPSHOT_WIDTH.toFloat(),
                SNAPSHOT_HEIGHT.toFloat()
            )
            val centerWx = (route.polyline.minOf { lonToWorldX(it.lon, zoom) } +
                route.polyline.maxOf { lonToWorldX(it.lon, zoom) }) / 2.0
            val centerWy = (route.polyline.minOf { latToWorldY(it.lat, zoom) } +
                route.polyline.maxOf { latToWorldY(it.lat, zoom) }) / 2.0

            val keys = computeCoveringTiles(centerWx, centerWy, zoom, SNAPSHOT_WIDTH, SNAPSHOT_HEIGHT)
            val loadedPairs = coroutineScope {
                keys.map { key ->
                    async { loadOrFetchTile(appCtx, key, allowNetwork = allowNetwork)?.let { key to it } }
                }.awaitAll().filterNotNull()
            }
            if (loadedPairs.isEmpty()) return@withContext null

            val bmp = renderSnapshotBitmap(route, loadedPairs.toMap(), zoom, gradeColorArgb)
            val savedFile = if (rideId > 0L) {
                saveSnapshotAtomically(appCtx, rideId, bmp, route)
            } else {
                null
            }
            pruneTileCacheIfNeeded(appCtx)
            RideMapSnapshot(
                file = savedFile ?: snapshotFile(appCtx, rideId),
                bitmap = bmp,
                isRegionOnly = route.isRegionOnly,
                distanceKm = route.distanceKm,
                durationMinutes = route.durationMinutes
            ).also { snap ->
                if (rideId > 0L) memorySnapshots.put(rideId, snap)
            }
        } finally {
            if (rideId > 0L) {
                inFlightSnapshots.remove(rideId)
            }
        }
    }

    /** Dispara geração silenciosa em segundo plano sem bloquear overlay nem UI. */
    fun enqueueSnapshotGeneration(
        context: Context,
        rideId: Long,
        originText: String,
        destinationText: String,
        cityHint: String,
        gradeColorArgb: Int
    ) {
        if (rideId <= 0L || hasSnapshot(context, rideId)) return
        // Chamador deve executar dentro de um CoroutineScope(Dispatchers.IO)
        // Mantemos esta função leve para reusar em repositórios e serviços.
        val appCtx = context.applicationContext
        Thread(
            {
                runCatching {
                    kotlinx.coroutines.runBlocking {
                        getOrGenerateSnapshot(
                            context = appCtx,
                            rideId = rideId,
                            originText = originText,
                            destinationText = destinationText,
                            cityHint = cityHint,
                            gradeColorArgb = gradeColorArgb,
                            allowNetwork = true
                        )
                    }
                }
            },
            "rodanorte-map-snap-$rideId"
        ).apply {
            priority = Thread.MIN_PRIORITY
            start()
        }
    }

    @SuppressLint("MissingPermission")
    private fun readLastKnownLocation(context: Context): GeoPoint? {
        val hasFine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasFine && !hasCoarse) return null

        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        )
        for (provider in providers) {
            val loc = runCatching { lm.getLastKnownLocation(provider) }.getOrNull()
            if (loc != null) {
                return GeoPoint(loc.latitude, loc.longitude)
            }
        }
        return null
    }

    /**
     * Pré-carrega tiles da cidade/região atual do motorista no cache em disco.
     * Funciona em qualquer cidade (GPS ou cityHint) e respeita limite de 1x a cada 12h.
     */
    suspend fun precacheCityArea(
        context: Context,
        cityHint: String = "",
        force: Boolean = false
    ): Int = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val center = readLastKnownLocation(appCtx)
            ?: cityHint.takeIf { it.isNotBlank() }?.let { geocodeProgressive(appCtx, it, it) }
            ?: return@withContext 0

        val cellKey = String.format(
            Locale.US,
            "precache_%.2f_%.2f",
            center.lat,
            center.lon
        )
        val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lastAt = prefs.getLong(cellKey, 0L)
        if (!force && System.currentTimeMillis() - lastAt < PRECACHE_INTERVAL_MS) {
            return@withContext 0
        }

        val keys = buildList {
            for (z in listOf(12, 13, 14)) {
                val radius = if (z == 13) 2 else 1
                val maxTile = (1 shl z) - 1
                val cx = floor(lonToWorldX(center.lon, z) / TILE_SIZE).toInt()
                val cy = floor(latToWorldY(center.lat, z) / TILE_SIZE).toInt()
                for (dx in -radius..radius) {
                    for (dy in -radius..radius) {
                        val tx = (cx + dx).coerceIn(0, maxTile)
                        val ty = (cy + dy).coerceIn(0, maxTile)
                        add(TileKey(z, tx, ty))
                    }
                }
            }
        }.distinct()

        val fetched = coroutineScope {
            keys.map { key ->
                async {
                    val existing = readTileFromDisk(appCtx, key)
                    if (existing != null) 0
                    else if (loadOrFetchTile(appCtx, key, allowNetwork = true) != null) 1 else 0
                }
            }.awaitAll().sum()
        }
        prefs.edit().putLong(cellKey, System.currentTimeMillis()).apply()
        pruneTileCacheIfNeeded(appCtx)
        fetched
    }
}
