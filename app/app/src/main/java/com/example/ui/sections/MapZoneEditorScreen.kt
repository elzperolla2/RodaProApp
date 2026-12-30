package com.example.ui.sections

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Rect
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Hexagon
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.location.DriverLocationHelper
import com.example.core.map.RideMapCacheManager
import com.example.core.map.TileKey
import com.example.core.network.GeoPoint
import com.example.data.local.MapZoneEntity
import com.example.domain.rides.LatLonPoint
import com.example.domain.rides.MapZoneBlockMode
import com.example.domain.rides.MapZoneEvaluator
import com.example.domain.rides.MapZoneShape
import com.example.core.security.DriverProfile
import com.example.ui.theme.AlertRed
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.CardNavy
import com.example.ui.theme.KpiCyan
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.NightNavy
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.roundToInt

enum class MapZoneDrawTool(
    val label: String,
    val icon: ImageVector,
    val testTag: String,
    val helperHint: String
) {
    MOVE(
        label = "Mover",
        icon = Icons.Filled.OpenWith,
        testTag = "zone_tool_move",
        helperHint = "Arraste o mapa para navegar ou toque em uma zona vermelha para editar"
    ),
    SQUARE(
        label = "Quadrado",
        icon = Icons.Filled.CropSquare,
        testTag = "zone_tool_square",
        helperHint = "Toque e arraste no mapa para desenhar uma zona quadrada"
    ),
    HEXAGON(
        label = "Hexágono",
        icon = Icons.Filled.Hexagon,
        testTag = "zone_tool_hexagon",
        helperHint = "Toque no centro e arraste para abrir o hexágono de bloqueio"
    ),
    FREEHAND(
        label = "Livre",
        icon = Icons.Filled.Draw,
        testTag = "zone_tool_freehand",
        helperHint = "Desenhe livremente com o dedo ao redor da área que deseja bloquear"
    )
}

private data class PendingZoneModalState(
    val existingZoneId: Long,
    val shape: MapZoneShape,
    val polygon: List<LatLonPoint>,
    val initialName: String,
    val initialBlockMode: MapZoneBlockMode,
    val initialEnabled: Boolean
)

/**
 * Editor interativo em tela cheia para zonas de bloqueio no mapa do robô.
 * - Busca Google-First (comércios, ruas, bairros) via [onSearchPlaces]
 * - Ferramentas de desenho: Mover, Quadrado, Hexágono e Livre (Douglas-Peucker)
 * - Opções por zona: Bloquear embarque, Bloquear desembarque ou Bloquear ambos.
 */
@Composable
fun MapZoneEditorScreen(
    zones: List<MapZoneEntity>,
    driver: DriverProfile?,
    initialEditingZoneId: Long? = null,
    onUpsertZone: (MapZoneEntity) -> Unit,
    onDeleteZone: (Long) -> Unit,
    onSearchPlaces: suspend (Context, String) -> List<GeoPoint>,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()

    val initialTargetZone = remember(initialEditingZoneId, zones) {
        initialEditingZoneId?.let { id -> zones.firstOrNull { it.id == id } }
    }

    var centerLat by remember {
        mutableDoubleStateOf(
            initialTargetZone?.centerLat
                ?: driver?.focusLatitude
                ?: -10.8853
        )
    }
    var centerLon by remember {
        mutableDoubleStateOf(
            initialTargetZone?.centerLon
                ?: driver?.focusLongitude
                ?: -61.9517
        )
    }
    var zoom by remember { mutableIntStateOf(if (initialTargetZone != null) 15 else 14) }
    var activeTool by remember { mutableStateOf(MapZoneDrawTool.MOVE) }

    var canvasW by remember { mutableIntStateOf(1) }
    var canvasH by remember { mutableIntStateOf(1) }
    var tiles by remember { mutableStateOf<Map<TileKey, Bitmap>>(emptyMap()) }

    var searchQuery by remember { mutableStateOf("") }
    var isSearching by remember { mutableStateOf(false) }
    var searchResults by remember { mutableStateOf<List<GeoPoint>>(emptyList()) }
    var searchEmptyMessage by remember { mutableStateOf<String?>(null) }
    var pinnedPoint by remember { mutableStateOf<GeoPoint?>(null) }

    var draftPolygon by remember { mutableStateOf<List<LatLonPoint>>(emptyList()) }
    var pendingModal by remember { mutableStateOf<PendingZoneModalState?>(null) }
    var openedInitialZone by remember(initialEditingZoneId) { mutableStateOf(false) }

    LaunchedEffect(initialEditingZoneId, zones) {
        if (!openedInitialZone && initialEditingZoneId != null) {
            val found = zones.firstOrNull { it.id == initialEditingZoneId }
            if (found != null) {
                openedInitialZone = true
                centerLat = found.centerLat
                centerLon = found.centerLon
                zoom = 15
                val pts = MapZoneEvaluator.parsePoints(found.pointsSerialized)
                if (pts.size >= 3) {
                    pendingModal = PendingZoneModalState(
                        existingZoneId = found.id,
                        shape = runCatching { MapZoneShape.valueOf(found.shapeType) }
                            .getOrDefault(MapZoneShape.SQUARE),
                        polygon = pts,
                        initialName = found.name,
                        initialBlockMode = runCatching { MapZoneBlockMode.valueOf(found.blockMode) }
                            .getOrDefault(MapZoneBlockMode.BOTH),
                        initialEnabled = found.enabled
                    )
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        if (initialTargetZone == null && driver?.focusLatitude == null) {
            val gps = DriverLocationHelper.getBestCurrentCoordinates(context)
            if (gps != null) {
                centerLat = gps.latitude
                centerLon = gps.longitude
            }
        }
    }

    // Carrega tiles em cache imediatamente + rede em background
    LaunchedEffect(centerLat, centerLon, zoom, canvasW, canvasH) {
        if (canvasW <= 1 || canvasH <= 1) return@LaunchedEffect
        val cWx = RideMapCacheManager.lonToWorldX(centerLon, zoom)
        val cWy = RideMapCacheManager.latToWorldY(centerLat, zoom)
        val keys = RideMapCacheManager.computeCoveringTiles(cWx, cWy, zoom, canvasW, canvasH)
        val memMap = buildMap<TileKey, Bitmap> {
            keys.forEach { k -> RideMapCacheManager.getMemoryTile(k)?.let { put(k, it) } }
        }
        if (memMap.isNotEmpty()) {
            tiles = memMap
        }
        val fetched = RideMapCacheManager.fetchTilesForViewport(context, keys, allowNetwork = true)
        if (fetched.isNotEmpty()) {
            tiles = fetched
        }
    }

    fun executePlaceSearch() {
        val q = searchQuery.trim()
        if (q.length < 2 || isSearching) return
        focusManager.clearFocus()
        isSearching = true
        searchEmptyMessage = null
        scope.launch {
            val found = runCatching { onSearchPlaces(context, q) }.getOrDefault(emptyList())
            searchResults = found
            searchEmptyMessage = if (found.isEmpty()) "Nenhum local encontrado para \"$q\"." else null
            isSearching = false
        }
    }

    fun screenToGeo(px: Float, py: Float, cLat: Double, cLon: Double, z: Int, w: Int, h: Int): LatLonPoint {
        val cWx = RideMapCacheManager.lonToWorldX(cLon, z)
        val cWy = RideMapCacheManager.latToWorldY(cLat, z)
        val wx = cWx + (px - w / 2.0)
        val wy = cWy + (py - h / 2.0)
        return LatLonPoint(
            lat = RideMapCacheManager.worldYToLat(wy, z),
            lon = RideMapCacheManager.worldXToLon(wx, z)
        )
    }

    fun geoToScreen(pt: LatLonPoint, cLat: Double, cLon: Double, z: Int, w: Int, h: Int): Offset {
        val cWx = RideMapCacheManager.lonToWorldX(cLon, z)
        val cWy = RideMapCacheManager.latToWorldY(cLat, z)
        val sx = (RideMapCacheManager.lonToWorldX(pt.lon, z) - cWx + w / 2.0).toFloat()
        val sy = (RideMapCacheManager.latToWorldY(pt.lat, z) - cWy + h / 2.0).toFloat()
        return Offset(sx, sy)
    }

    val obsidianPaint = remember {
        Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(RideMapCacheManager.createObsidianMapColorMatrix())
        }
    }
    val labelBgPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(215, 11, 14, 17)
        }
    }
    val labelBorderPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.2f
        }
    }
    val labelTextPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 31f
            isFakeBoldText = true
            textAlign = Paint.Align.CENTER
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RobotObsidianBg)
            .statusBarsPadding()
            .testTag("map_zone_editor_screen")
    ) {
        // Barra superior: voltar + busca Google + GPS
        Surface(
            color = MidnightBg,
            border = BorderStroke(0.8.dp, BorderNavy),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("map_zone_editor_back")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Voltar",
                            tint = TextPrimary
                        )
                    }
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = {
                            searchQuery = it
                            searchEmptyMessage = null
                        },
                        placeholder = {
                            Text(
                                text = "Buscar comércio, rua ou bairro…",
                                color = TextMuted,
                                fontSize = 12.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { executePlaceSearch() }),
                        trailingIcon = {
                            if (searchQuery.isNotEmpty() || searchResults.isNotEmpty()) {
                                IconButton(
                                    onClick = {
                                        searchQuery = ""
                                        searchResults = emptyList()
                                        searchEmptyMessage = null
                                        pinnedPoint = null
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Limpar busca",
                                        tint = TextSecondary
                                    )
                                }
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = RodaYellow,
                            unfocusedBorderColor = BorderNavy,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedContainerColor = CardNavy,
                            unfocusedContainerColor = CardNavy
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("map_zone_search_input")
                    )
                    IconButton(
                        onClick = { executePlaceSearch() },
                        modifier = Modifier.testTag("map_zone_search_button")
                    ) {
                        if (isSearching) {
                            CircularProgressIndicator(
                                color = RodaYellow,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = "Pesquisar no Google",
                                tint = RodaYellow
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            scope.launch {
                                val gps = DriverLocationHelper.getBestCurrentCoordinates(context)
                                if (gps != null) {
                                    centerLat = gps.latitude
                                    centerLon = gps.longitude
                                    zoom = 15
                                }
                            }
                        },
                        modifier = Modifier.testTag("map_zone_gps_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MyLocation,
                            contentDescription = "Centralizar no meu GPS",
                            tint = KpiCyan
                        )
                    }
                }

                if (searchEmptyMessage != null) {
                    Text(
                        text = searchEmptyMessage.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = AlertRed,
                        modifier = Modifier.padding(start = 52.dp, top = 4.dp, end = 8.dp)
                    )
                }
            }
        }

        // Área principal do Mapa + Overlay de busca + Botões Zoom
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .onSizeChanged { sz ->
                    canvasW = sz.width.coerceAtLeast(1)
                    canvasH = sz.height.coerceAtLeast(1)
                }
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("map_zone_canvas")
                    .pointerInput(activeTool, zoom, zones, canvasW, canvasH) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val startPx = down.position
                            var lastPx = startPx
                            var totalMove = 0f

                            when (activeTool) {
                                MapZoneDrawTool.MOVE -> {
                                    while (true) {
                                        val ev = awaitPointerEvent()
                                        val change = ev.changes.firstOrNull { it.id == down.id }
                                            ?: ev.changes.firstOrNull()
                                        if (change == null || !change.pressed) break
                                        val dx = change.position.x - lastPx.x
                                        val dy = change.position.y - lastPx.y
                                        totalMove += hypot(dx, dy)
                                        if (totalMove >= 8f) {
                                            val cWx = RideMapCacheManager.lonToWorldX(centerLon, zoom) - dx
                                            val cWy = RideMapCacheManager.latToWorldY(centerLat, zoom) - dy
                                            centerLon = RideMapCacheManager.worldXToLon(cWx, zoom)
                                            centerLat = RideMapCacheManager.worldYToLat(cWy, zoom)
                                        }
                                        lastPx = change.position
                                        change.consume()
                                    }
                                    if (totalMove < 12f) {
                                        val tapGeo = screenToGeo(
                                            startPx.x, startPx.y,
                                            centerLat, centerLon, zoom, canvasW, canvasH
                                        )
                                        val hitZone = zones.asReversed().firstOrNull { zone ->
                                            val poly = MapZoneEvaluator.parsePoints(zone.pointsSerialized)
                                            MapZoneEvaluator.containsPoint(poly, tapGeo.lat, tapGeo.lon)
                                        }
                                        if (hitZone != null) {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            pendingModal = PendingZoneModalState(
                                                existingZoneId = hitZone.id,
                                                shape = runCatching { MapZoneShape.valueOf(hitZone.shapeType) }
                                                    .getOrDefault(MapZoneShape.SQUARE),
                                                polygon = MapZoneEvaluator.parsePoints(hitZone.pointsSerialized),
                                                initialName = hitZone.name,
                                                initialBlockMode = runCatching { MapZoneBlockMode.valueOf(hitZone.blockMode) }
                                                    .getOrDefault(MapZoneBlockMode.BOTH),
                                                initialEnabled = hitZone.enabled
                                            )
                                        }
                                    }
                                }

                                MapZoneDrawTool.SQUARE, MapZoneDrawTool.HEXAGON -> {
                                    val anchorGeo = screenToGeo(
                                        startPx.x, startPx.y,
                                        centerLat, centerLon, zoom, canvasW, canvasH
                                    )
                                    var endPx = startPx
                                    while (true) {
                                        val ev = awaitPointerEvent()
                                        val change = ev.changes.firstOrNull { it.id == down.id }
                                            ?: ev.changes.firstOrNull()
                                        if (change == null || !change.pressed) break
                                        endPx = change.position
                                        totalMove = hypot(endPx.x - startPx.x, endPx.y - startPx.y)
                                        val edgeGeo = screenToGeo(
                                            endPx.x, endPx.y,
                                            centerLat, centerLon, zoom, canvasW, canvasH
                                        )
                                        draftPolygon = if (activeTool == MapZoneDrawTool.SQUARE) {
                                            MapZoneEvaluator.createSquarePolygon(
                                                anchorGeo.lat, anchorGeo.lon,
                                                edgeGeo.lat, edgeGeo.lon
                                            )
                                        } else {
                                            MapZoneEvaluator.createHexagonPolygon(
                                                anchorGeo.lat, anchorGeo.lon,
                                                edgeGeo.lat, edgeGeo.lon
                                            )
                                        }
                                        change.consume()
                                    }
                                    val finalPoly = if (totalMove < 22f) {
                                        // Toque simples cria uma zona padrão visível centrada no ponto
                                        val offset = 0.0024
                                        if (activeTool == MapZoneDrawTool.SQUARE) {
                                            MapZoneEvaluator.createSquarePolygon(
                                                anchorGeo.lat - offset,
                                                anchorGeo.lon - offset,
                                                anchorGeo.lat + offset,
                                                anchorGeo.lon + offset
                                            )
                                        } else {
                                            MapZoneEvaluator.createHexagonPolygon(
                                                anchorGeo.lat,
                                                anchorGeo.lon,
                                                anchorGeo.lat + offset,
                                                anchorGeo.lon + offset
                                            )
                                        }
                                    } else {
                                        draftPolygon
                                    }
                                    draftPolygon = emptyList()
                                    if (finalPoly.size >= 3) {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        val defaultName = pinnedPoint?.resolvedLabel
                                            ?.substringBefore("•")
                                            ?.trim()
                                            ?.takeIf { it.isNotBlank() }
                                            ?: "Zona ${zones.size + 1}"
                                        pendingModal = PendingZoneModalState(
                                            existingZoneId = 0L,
                                            shape = if (activeTool == MapZoneDrawTool.SQUARE) {
                                                MapZoneShape.SQUARE
                                            } else {
                                                MapZoneShape.HEXAGON
                                            },
                                            polygon = finalPoly,
                                            initialName = defaultName,
                                            initialBlockMode = MapZoneBlockMode.BOTH,
                                            initialEnabled = true
                                        )
                                    }
                                }

                                MapZoneDrawTool.FREEHAND -> {
                                    val collected = mutableListOf(
                                        screenToGeo(
                                            startPx.x, startPx.y,
                                            centerLat, centerLon, zoom, canvasW, canvasH
                                        )
                                    )
                                    draftPolygon = collected.toList()
                                    while (true) {
                                        val ev = awaitPointerEvent()
                                        val change = ev.changes.firstOrNull { it.id == down.id }
                                            ?: ev.changes.firstOrNull()
                                        if (change == null || !change.pressed) break
                                        val dist = hypot(
                                            change.position.x - lastPx.x,
                                            change.position.y - lastPx.y
                                        )
                                        if (dist >= 9f) {
                                            lastPx = change.position
                                            collected += screenToGeo(
                                                change.position.x, change.position.y,
                                                centerLat, centerLon, zoom, canvasW, canvasH
                                            )
                                            draftPolygon = collected.toList()
                                        }
                                        change.consume()
                                    }
                                    val simplified = MapZoneEvaluator.simplifyFreehandPolygon(collected)
                                    draftPolygon = emptyList()
                                    if (simplified.size >= 3) {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        val defaultName = pinnedPoint?.resolvedLabel
                                            ?.substringBefore("•")
                                            ?.trim()
                                            ?.takeIf { it.isNotBlank() }
                                            ?: "Zona ${zones.size + 1}"
                                        pendingModal = PendingZoneModalState(
                                            existingZoneId = 0L,
                                            shape = MapZoneShape.FREEHAND,
                                            polygon = simplified,
                                            initialName = defaultName,
                                            initialBlockMode = MapZoneBlockMode.BOTH,
                                            initialEnabled = true
                                        )
                                    }
                                }
                            }
                        }
                    }
            ) {
                val w = size.width.toInt().coerceAtLeast(1)
                val h = size.height.toInt().coerceAtLeast(1)
                drawRect(Color(0xFF0D151F))

                val cWx = RideMapCacheManager.lonToWorldX(centerLon, zoom)
                val cWy = RideMapCacheManager.latToWorldY(centerLat, zoom)
                val srcRect = Rect(0, 0, RideMapCacheManager.TILE_SIZE, RideMapCacheManager.TILE_SIZE)

                // Renderiza tiles OSM no tema escuro obsidiana
                drawIntoCanvas { canvas ->
                    val nativeCanvas = canvas.nativeCanvas
                    tiles.forEach { (key, bmp) ->
                        if (key.z == zoom && !bmp.isRecycled) {
                            val left = (key.x * RideMapCacheManager.TILE_SIZE - cWx + w / 2.0).roundToInt()
                            val top = (key.y * RideMapCacheManager.TILE_SIZE - cWy + h / 2.0).roundToInt()
                            val dst = Rect(
                                left,
                                top,
                                left + RideMapCacheManager.TILE_SIZE + 1,
                                top + RideMapCacheManager.TILE_SIZE + 1
                            )
                            nativeCanvas.drawBitmap(bmp, srcRect, dst, obsidianPaint)
                        }
                    }
                }

                // Desenha zonas salvas
                zones.forEach { zone ->
                    val pts = MapZoneEvaluator.parsePoints(zone.pointsSerialized)
                    if (pts.size < 3) return@forEach
                    val path = Path()
                    val screenPts = pts.map { pt -> geoToScreen(pt, centerLat, centerLon, zoom, w, h) }
                    screenPts.forEachIndexed { i, off ->
                        if (i == 0) path.moveTo(off.x, off.y) else path.lineTo(off.x, off.y)
                    }
                    path.close()

                    val zoneColor = if (zone.enabled) AlertRed else TextMuted
                    drawPath(path, color = zoneColor.copy(alpha = if (zone.enabled) 0.28f else 0.14f))
                    drawPath(
                        path = path,
                        color = zoneColor.copy(alpha = if (zone.enabled) 0.92f else 0.55f),
                        style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )

                    // Etiqueta central da zona
                    val centerPt = MapZoneEvaluator.centroidOf(pts)
                    if (centerPt != null) {
                        val centerOff = geoToScreen(centerPt, centerLat, centerLon, zoom, w, h)
                        val mode = runCatching { MapZoneBlockMode.valueOf(zone.blockMode) }
                            .getOrDefault(MapZoneBlockMode.BOTH)
                        val labelText = "${zone.name} • ${mode.shortBadge}"
                        val textW = labelTextPaint.measureText(labelText)
                        val padX = 16f
                        val rectHalfW = (textW / 2f) + padX
                        val rectTop = centerOff.y - 22f
                        val rectBottom = centerOff.y + 16f
                        drawIntoCanvas { canvas ->
                            val nc = canvas.nativeCanvas
                            nc.drawRoundRect(
                                centerOff.x - rectHalfW,
                                rectTop,
                                centerOff.x + rectHalfW,
                                rectBottom,
                                14f,
                                14f,
                                labelBgPaint
                            )
                            labelBorderPaint.color = zoneColor.copy(alpha = 0.85f).toArgb()
                            nc.drawRoundRect(
                                centerOff.x - rectHalfW,
                                rectTop,
                                centerOff.x + rectHalfW,
                                rectBottom,
                                14f,
                                14f,
                                labelBorderPaint
                            )
                            labelTextPaint.color = if (zone.enabled) android.graphics.Color.WHITE else android.graphics.Color.LTGRAY
                            nc.drawText(labelText, centerOff.x, centerOff.y + 7f, labelTextPaint)
                        }
                    }
                }

                // Desenho ao vivo do rascunho atual
                if (draftPolygon.size >= 2) {
                    val draftPath = Path()
                    draftPolygon.forEachIndexed { idx, pt ->
                        val off = geoToScreen(pt, centerLat, centerLon, zoom, w, h)
                        if (idx == 0) draftPath.moveTo(off.x, off.y) else draftPath.lineTo(off.x, off.y)
                    }
                    if (draftPolygon.size >= 3) {
                        if (activeTool != MapZoneDrawTool.FREEHAND) draftPath.close()
                        drawPath(draftPath, color = RobotCoral.copy(alpha = 0.25f))
                    }
                    drawPath(
                        path = draftPath,
                        color = RodaYellow,
                        style = Stroke(
                            width = 3.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(16f, 10f))
                        )
                    )
                }

                // Pino da busca Google
                pinnedPoint?.let { pin ->
                    val off = geoToScreen(LatLonPoint(pin.latitude, pin.longitude), centerLat, centerLon, zoom, w, h)
                    drawCircle(color = KpiCyan.copy(alpha = 0.28f), radius = 22.dp.toPx(), center = off)
                    drawCircle(color = KpiCyan, radius = 9.dp.toPx(), center = off)
                    drawCircle(color = Color.White, radius = 3.5.dp.toPx(), center = off)
                }
            }

            // Badge de contagem no canto superior esquerdo
            Surface(
                shape = RoundedCornerShape(50),
                color = MidnightBg.copy(alpha = 0.88f),
                border = BorderStroke(1.dp, BorderNavy),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
            ) {
                Text(
                    text = "${zones.count { it.enabled }} zona(s) ativa(s)",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (zones.any { it.enabled }) AlertRed else TextSecondary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }

            // Controles de Zoom + / - no canto superior direito
            Column(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MidnightBg.copy(alpha = 0.90f),
                    border = BorderStroke(1.dp, BorderNavy)
                ) {
                    IconButton(
                        onClick = { if (zoom < 18) zoom++ },
                        modifier = Modifier.testTag("map_zone_zoom_in")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Aproximar zoom", tint = TextPrimary)
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = MidnightBg.copy(alpha = 0.90f),
                    border = BorderStroke(1.dp, BorderNavy)
                ) {
                    IconButton(
                        onClick = { if (zoom > 11) zoom-- },
                        modifier = Modifier.testTag("map_zone_zoom_out")
                    ) {
                        Icon(Icons.Filled.Remove, contentDescription = "Afastar zoom", tint = TextPrimary)
                    }
                }
            }

            // Lista suspensa de resultados do Google/Geocoder
            if (searchResults.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = NightNavy.copy(alpha = 0.96f),
                    border = BorderStroke(1.dp, RodaYellow.copy(alpha = 0.55f)),
                    shadowElevation = 8.dp,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Column {
                        searchResults.forEachIndexed { idx, pt ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 50.dp)
                                    .clickable {
                                        centerLat = pt.latitude
                                        centerLon = pt.longitude
                                        zoom = 16
                                        pinnedPoint = pt
                                        searchResults = emptyList()
                                    }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                                    .testTag("map_zone_search_result_$idx"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.LocationOn,
                                    contentDescription = null,
                                    tint = KpiCyan,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = pt.resolvedLabel.ifBlank { "${pt.latitude}, ${pt.longitude}" },
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = TextPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (idx < searchResults.lastIndex) {
                                HorizontalDivider(color = BorderNavy.copy(alpha = 0.6f))
                            }
                        }
                    }
                }
            }
        }

        // Barra inferior de ferramentas de desenho
        Surface(
            color = MidnightBg,
            border = BorderStroke(0.8.dp, BorderNavy),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("map_zone_toolbar")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = activeTool.helperHint,
                    style = MaterialTheme.typography.labelSmall,
                    color = RodaYellow,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MapZoneDrawTool.entries.forEach { tool ->
                        val selected = activeTool == tool
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) RodaYellow else CardNavy,
                            border = BorderStroke(1.dp, if (selected) RodaYellow else BorderNavy),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    activeTool = tool
                                    draftPolygon = emptyList()
                                }
                                .testTag(tool.testTag)
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = tool.icon,
                                    contentDescription = tool.label,
                                    tint = if (selected) MidnightBg else TextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = tool.label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                        fontSize = 10.5.sp
                                    ),
                                    color = if (selected) MidnightBg else TextSecondary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    pendingModal?.let { modal ->
        MapZoneConfigDialog(
            state = modal,
            onSave = { name, mode, enabled ->
                val center = MapZoneEvaluator.centroidOf(modal.polygon) ?: LatLonPoint(centerLat, centerLon)
                onUpsertZone(
                    MapZoneEntity(
                        id = modal.existingZoneId,
                        name = name.trim().ifBlank { "Zona bloqueada" },
                        shapeType = modal.shape.name,
                        blockMode = mode.name,
                        pointsSerialized = MapZoneEvaluator.serializePoints(modal.polygon),
                        centerLat = center.lat,
                        centerLon = center.lon,
                        enabled = enabled,
                        updatedAtMillis = System.currentTimeMillis()
                    )
                )
                pendingModal = null
                activeTool = MapZoneDrawTool.MOVE
            },
            onDelete = if (modal.existingZoneId > 0L) {
                {
                    onDeleteZone(modal.existingZoneId)
                    pendingModal = null
                }
            } else null,
            onDismiss = { pendingModal = null }
        )
    }
}

@Composable
private fun MapZoneConfigDialog(
    state: PendingZoneModalState,
    onSave: (String, MapZoneBlockMode, Boolean) -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    var name by remember(state) { mutableStateOf(state.initialName) }
    var blockMode by remember(state) { mutableStateOf(state.initialBlockMode) }
    var enabled by remember(state) { mutableStateOf(state.initialEnabled) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NightNavy,
        modifier = Modifier.testTag("map_zone_config_dialog"),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (state.existingZoneId > 0L) "Configurar zona" else "Nova zona (${state.shape.label})",
                    color = TextPrimary,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.weight(1f)
                )
                if (onDelete != null) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("map_zone_delete_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = "Excluir zona",
                            tint = AlertRed
                        )
                    }
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(40) },
                    label = { Text("Nome da zona") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = semaforoFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("map_zone_name_input")
                )

                Text(
                    text = "TIPO DE BLOQUEIO",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = RodaYellow
                )

                listOf(
                    MapZoneBlockMode.PICKUP to "zone_mode_pickup",
                    MapZoneBlockMode.DROPOFF to "zone_mode_dropoff",
                    MapZoneBlockMode.BOTH to "zone_mode_both"
                ).forEach { (mode, tag) ->
                    val selected = blockMode == mode
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) AlertRed.copy(alpha = 0.16f) else CardNavy,
                        border = BorderStroke(1.dp, if (selected) AlertRed else BorderNavy),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { blockMode = mode }
                            .testTag(tag)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            RadioButton(
                                selected = selected,
                                onClick = null,
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = AlertRed,
                                    unselectedColor = TextMuted
                                )
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = if (selected) TextPrimary else TextSecondary
                                )
                                Text(
                                    text = mode.description,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                                    color = TextMuted
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Zona ativa no robô",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextPrimary
                    )
                    Switch(
                        checked = enabled,
                        onCheckedChange = { enabled = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MidnightBg,
                            checkedTrackColor = ProfitGreen
                        ),
                        modifier = Modifier.testTag("map_zone_enabled_switch")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, blockMode, enabled) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = RodaYellow,
                    contentColor = MidnightBg
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("map_zone_save_button")
            ) {
                Text("Salvar zona", fontWeight = FontWeight.ExtraBold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Cancelar", color = TextSecondary)
            }
        }
    )
}
