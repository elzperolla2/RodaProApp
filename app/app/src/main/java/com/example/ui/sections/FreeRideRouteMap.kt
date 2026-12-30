package com.example.ui.sections

import android.graphics.Bitmap
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.map.GeoPoint
import com.example.core.map.RideMapCacheManager
import com.example.core.map.RideMapSnapshot
import com.example.core.map.RouteGeometry
import com.example.core.map.TileKey
import com.example.ui.components.tactilePress
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.AlertRed
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.CardNavy
import com.example.ui.theme.CardNavyElevated
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.KpiCyan
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.RodaYellow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt

private sealed interface RideMapCardState {
    data object Loading : RideMapCardState
    data class Ready(val snapshot: RideMapSnapshot, val fromCache: Boolean) : RideMapCardState
    data object Fallback : RideMapCardState
}

/**
 * Cartão de mapa gratuito (OpenStreetMap + OSRM, zero chaves de API) com suporte
 * interativo completo:
 * - Abre instantaneamente (0ms) pelo "print" salvo em disco no estado padrão.
 * - Permite dar zoom direto no card (pinça com 2 dedos ou botões `+` / `-`).
 * - Ao tocar duas vezes no mapa (ou no ícone ampliar), abre uma janela cheia em
 *   primeiro plano seguindo o estilo obsidiana do RodaNorte com pan/zoom livres.
 */
@Composable
internal fun FreeRideRouteMapCard(
    rideId: Long = -1L,
    originText: String,
    destinationText: String,
    cityHint: String,
    pickupKm: Double,
    tripKm: Double,
    durationMinutes: Int,
    gradeColor: Color,
    onOpenMaps: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val ptBr = remember { Locale("pt", "BR") }
    val totalKm = (pickupKm + tripKm).coerceAtLeast(tripKm)
    val gradeArgb = gradeColor.toArgb()
    val lookupKey = remember(rideId, originText, destinationText, cityHint) {
        "$rideId|${originText.trim()}|${destinationText.trim()}|${cityHint.trim()}"
    }

    val initialMemorySnap = remember(lookupKey) { RideMapCacheManager.getMemorySnapshot(rideId) }
    var state by remember(lookupKey) {
        mutableStateOf<RideMapCardState>(
            if (initialMemorySnap != null) RideMapCardState.Ready(initialMemorySnap, fromCache = true)
            else RideMapCardState.Loading
        )
    }
    var routeGeometry by remember(lookupKey) { mutableStateOf<RouteGeometry?>(null) }
    var showFullscreenMap by remember(lookupKey) { mutableStateOf(false) }

    // Estado interativo inline do card
    var inlineCenter by remember(lookupKey) { mutableStateOf<GeoPoint?>(null) }
    var inlineBaseZoom by remember(lookupKey) { mutableFloatStateOf(13f) }
    var inlineZoom by remember(lookupKey) { mutableFloatStateOf(13f) }

    LaunchedEffect(lookupKey) {
        // 1) Carregamento instantâneo de snapshot PNG + geometria salva em .meta
        val cachedPair = withContext(Dispatchers.IO) {
            if (rideId > 0L) {
                RideMapCacheManager.loadSnapshot(context, rideId) to
                    RideMapCacheManager.loadRouteFromMeta(context, rideId)
            } else {
                null to null
            }
        }
        val cached = cachedPair.first
        val cachedMetaRoute = cachedPair.second
        if (cachedMetaRoute != null) {
            routeGeometry = cachedMetaRoute
            val fit = computeRouteCenterAndZoom(
                cachedMetaRoute,
                RideMapCacheManager.SNAPSHOT_WIDTH.toFloat(),
                RideMapCacheManager.SNAPSHOT_HEIGHT.toFloat()
            )
            inlineCenter = fit.first
            inlineBaseZoom = fit.second
            inlineZoom = fit.second
        }
        if (cached != null) {
            state = RideMapCardState.Ready(cached, fromCache = true)
            if (cachedMetaRoute == null) {
                val resolved = RideMapCacheManager.resolveRouteGeometry(
                    context = context,
                    rideId = rideId,
                    originText = originText,
                    destinationText = destinationText,
                    cityHint = cityHint,
                    allowNetwork = true
                )
                if (resolved != null) {
                    routeGeometry = resolved
                    val fit = computeRouteCenterAndZoom(
                        resolved,
                        RideMapCacheManager.SNAPSHOT_WIDTH.toFloat(),
                        RideMapCacheManager.SNAPSHOT_HEIGHT.toFloat()
                    )
                    inlineCenter = fit.first
                    inlineBaseZoom = fit.second
                    inlineZoom = fit.second
                }
            }
            return@LaunchedEffect
        }

        // 2) Gera e salva o snapshot + geometria para as próximas aberturas offline
        val generated = RideMapCacheManager.getOrGenerateSnapshot(
            context = context,
            rideId = rideId,
            originText = originText,
            destinationText = destinationText,
            cityHint = cityHint,
            gradeColorArgb = gradeArgb,
            allowNetwork = true
        )
        val resolved = withContext(Dispatchers.IO) {
            RideMapCacheManager.loadRouteFromMeta(context, rideId)
        } ?: RideMapCacheManager.resolveRouteGeometry(
            context = context,
            rideId = rideId,
            originText = originText,
            destinationText = destinationText,
            cityHint = cityHint,
            allowNetwork = generated != null
        )
        if (resolved != null) {
            routeGeometry = resolved
            val fit = computeRouteCenterAndZoom(
                resolved,
                RideMapCacheManager.SNAPSHOT_WIDTH.toFloat(),
                RideMapCacheManager.SNAPSHOT_HEIGHT.toFloat()
            )
            inlineCenter = fit.first
            inlineBaseZoom = fit.second
            inlineZoom = fit.second
        }
        state = if (generated != null) {
            RideMapCardState.Ready(generated, fromCache = false)
        } else {
            RideMapCardState.Fallback
        }
    }

    val isInlineInteractive = routeGeometry != null &&
        abs(inlineZoom - inlineBaseZoom) > 0.08f

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("ride_detail_map_card"),
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF0D151F),
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.horizontalGradient(
                listOf(
                    BorderNavy,
                    if (isInlineInteractive) KpiCyan.copy(alpha = 0.55f) else BorderNavy
                )
            )
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(178.dp)
                .pointerInput(lookupKey) {
                    detectTapGestures(
                        onDoubleTap = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            showFullscreenMap = true
                        }
                    )
                }
                .pointerInput(lookupKey, routeGeometry != null, inlineBaseZoom) {
                    // Intercepta pinça (2 dedos) sempre, ou arraste com 1 dedo só quando já ampliado,
                    // preservando a rolagem vertical suave da ficha de detalhes!
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        do {
                            val event = awaitPointerEvent()
                            val pointerCount = event.changes.count { it.pressed }
                            val zoomedIn = abs(inlineZoom - inlineBaseZoom) > 0.08f
                            if (pointerCount >= 2 || zoomedIn) {
                                val zoomChange = event.calculateZoom()
                                val pan = event.calculatePan()
                                if (abs(zoomChange - 1f) > 0.004f || pan != Offset.Zero) {
                                    val route = routeGeometry
                                    if (route != null) {
                                        val nextZoom = (inlineZoom + kotlin.math.ln(zoomChange.toDouble()).toFloat() / kotlin.math.ln(2.0).toFloat())
                                            .coerceIn(10.5f, 17.5f)
                                        val curCenter = inlineCenter ?: route.origin
                                        val tileZ = nextZoom.toInt().coerceIn(10, 17)
                                        val tileScale = 2.0.pow((nextZoom - tileZ).toDouble())
                                        val nextWx = RideMapCacheManager.lonToWorldX(curCenter.lon, tileZ) - pan.x / tileScale
                                        val nextWy = RideMapCacheManager.latToWorldY(curCenter.lat, tileZ) - pan.y / tileScale
                                        inlineZoom = nextZoom
                                        inlineCenter = GeoPoint(
                                            lat = RideMapCacheManager.worldYToLat(nextWy, tileZ),
                                            lon = RideMapCacheManager.worldXToLon(nextWx, tileZ)
                                        )
                                        event.changes.forEach { it.consume() }
                                    }
                                }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                }
        ) {
            val activeRoute = routeGeometry
            val activeCenter = inlineCenter
            if (isInlineInteractive && activeRoute != null && activeCenter != null) {
                InteractiveOsmRouteCanvas(
                    route = activeRoute,
                    center = activeCenter,
                    zoomLevel = inlineZoom,
                    gradeColor = gradeColor,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Crossfade(
                    targetState = state,
                    animationSpec = tween(durationMillis = 220),
                    label = "ride_map_crossfade"
                ) { current ->
                    when (current) {
                        is RideMapCardState.Ready -> {
                            Image(
                                bitmap = current.snapshot.bitmap.asImageBitmap(),
                                contentDescription = if (current.snapshot.isRegionOnly) {
                                    "Mapa da região da corrida. Toque duas vezes para ampliar"
                                } else {
                                    "Mapa com rota real da corrida. Toque duas vezes para ampliar"
                                },
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        RideMapCardState.Loading, RideMapCardState.Fallback -> {
                            StylizedFallbackRouteCanvas(
                                gradeColor = gradeColor,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }

            // Status Pill (topo esquerdo)
            Surface(
                shape = RoundedCornerShape(50),
                color = Color(0xCC0A111A),
                border = BorderStroke(1.dp, BorderNavy.copy(alpha = 0.85f)),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    when (val current = state) {
                        RideMapCardState.Loading -> {
                            CircularProgressIndicator(
                                modifier = Modifier.size(10.dp),
                                strokeWidth = 1.5.dp,
                                color = KpiCyan
                            )
                            Text(
                                text = "Carregando mapa...",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = TextPrimary
                            )
                        }
                        is RideMapCardState.Ready -> {
                            if (current.fromCache) {
                                Icon(
                                    imageVector = Icons.Filled.OfflinePin,
                                    contentDescription = null,
                                    tint = if (current.snapshot.isRegionOnly) KpiCyan else ProfitGreen,
                                    modifier = Modifier.size(12.dp)
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .background(
                                            if (current.snapshot.isRegionOnly) KpiCyan else ProfitGreen,
                                            CircleShape
                                        )
                                )
                            }
                            Text(
                                text = when {
                                    isInlineInteractive -> "Zoom %.1fx • 2x tela cheia".format(ptBr, inlineZoom)
                                    current.snapshot.isRegionOnly && current.fromCache -> "Região • 2x ampliar"
                                    current.snapshot.isRegionOnly -> "Mapa da região • OSM"
                                    current.fromCache -> "Rota real • 2x ampliar"
                                    else -> "Rota real • OSM"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = TextPrimary
                            )
                        }
                        RideMapCardState.Fallback -> {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .background(AlertAmber, CircleShape)
                            )
                            Text(
                                text = "Trajeto estimado • 2x ampliar",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = TextMuted
                            )
                        }
                    }
                }
            }

            // Controles rápidos no topo direito: Ampliar (tela cheia) e +/- zoom inline
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (isInlineInteractive) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xDC0A111A),
                        border = BorderStroke(1.dp, RodaYellow.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(50))
                            .clickable {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                val route = routeGeometry
                                if (route != null) {
                                    val fit = computeRouteCenterAndZoom(
                                        route,
                                        RideMapCacheManager.SNAPSHOT_WIDTH.toFloat(),
                                        RideMapCacheManager.SNAPSHOT_HEIGHT.toFloat()
                                    )
                                    inlineCenter = fit.first
                                    inlineZoom = fit.second
                                }
                            }
                            .testTag("ride_detail_map_recenter_inline")
                    ) {
                        Text(
                            text = "Reset",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = RodaYellow,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                if (routeGeometry != null) {
                    InlineMapMiniButton(
                        icon = Icons.Filled.Add,
                        contentDescription = "Aumentar zoom no mapa",
                        testTag = "ride_detail_map_zoom_in",
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            inlineZoom = (inlineZoom + 0.9f).coerceAtMost(17.5f)
                        }
                    )
                    InlineMapMiniButton(
                        icon = Icons.Filled.Remove,
                        contentDescription = "Diminuir zoom no mapa",
                        testTag = "ride_detail_map_zoom_out",
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val next = (inlineZoom - 0.9f).coerceAtLeast(10.5f)
                            if (abs(next - inlineBaseZoom) < 0.35f) {
                                val route = routeGeometry
                                if (route != null) {
                                    val fit = computeRouteCenterAndZoom(
                                        route,
                                        RideMapCacheManager.SNAPSHOT_WIDTH.toFloat(),
                                        RideMapCacheManager.SNAPSHOT_HEIGHT.toFloat()
                                    )
                                    inlineCenter = fit.first
                                    inlineZoom = fit.second
                                }
                            } else {
                                inlineZoom = next
                            }
                        }
                    )
                }

                InlineMapMiniButton(
                    icon = Icons.Filled.OpenInFull,
                    contentDescription = "Abrir mapa interativo em tela cheia",
                    tint = RodaYellow,
                    testTag = "ride_detail_map_expand_button",
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        showFullscreenMap = true
                    }
                )
            }

            // Bottom Overlay Bar com gradiente suave
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0x000A111A), Color(0xD80A111A), Color(0xF20A111A))
                        )
                    )
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "%.1f km • %d min  (Emb. %.1f)".format(ptBr, totalKm, durationMinutes, pickupKm),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    ),
                    color = TextPrimary,
                    maxLines = 1
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = CardNavyElevated,
                    border = BorderStroke(1.dp, KpiCyan.copy(alpha = 0.48f)),
                    modifier = Modifier
                        .clickable(onClick = onOpenMaps)
                        .testTag("ride_detail_open_maps_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Map,
                            contentDescription = null,
                            tint = KpiCyan,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "Abrir Maps",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.5.sp
                            ),
                            color = TextPrimary
                        )
                    }
                }
            }
        }
    }

    if (showFullscreenMap) {
        FullscreenInteractiveRideMapDialog(
            rideId = rideId,
            initialRoute = routeGeometry,
            originText = originText,
            destinationText = destinationText,
            cityHint = cityHint,
            pickupKm = pickupKm,
            tripKm = tripKm,
            durationMinutes = durationMinutes,
            gradeColor = gradeColor,
            isOfflineSnapshot = (state as? RideMapCardState.Ready)?.fromCache == true,
            onOpenMaps = onOpenMaps,
            onDismiss = { showFullscreenMap = false }
        )
    }
}

@Composable
private fun InlineMapMiniButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    tint: Color = TextPrimary,
    testTag: String,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .tactilePress(interaction, 0.90f)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            )
            .padding(3.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = CircleShape,
            color = Color(0xD80A111A),
            border = BorderStroke(1.dp, BorderNavy.copy(alpha = 0.85f)),
            modifier = Modifier.size(28.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = tint,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

/**
 * Janela bonita em primeiro plano com mapa interativo em tela cheia,
 * mantendo exatamente a mesma estética obsidiana/dourado/esmeralda e traçado da rota.
 */
@Composable
internal fun FullscreenInteractiveRideMapDialog(
    rideId: Long,
    initialRoute: RouteGeometry?,
    originText: String,
    destinationText: String,
    cityHint: String,
    pickupKm: Double,
    tripKm: Double,
    durationMinutes: Int,
    gradeColor: Color,
    isOfflineSnapshot: Boolean,
    onOpenMaps: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val ptBr = remember { Locale("pt", "BR") }
    val totalKm = (pickupKm + tripKm).coerceAtLeast(tripKm)

    var route by remember(rideId, initialRoute) { mutableStateOf(initialRoute) }
    var center by remember { mutableStateOf(initialRoute?.let { computeRouteCenterAndZoom(it, 900f, 1200f).first }) }
    var zoomLevel by remember { mutableFloatStateOf(initialRoute?.let { computeRouteCenterAndZoom(it, 900f, 1200f).second } ?: 14f) }

    LaunchedEffect(rideId, originText, destinationText, cityHint) {
        if (route == null) {
            val resolved = RideMapCacheManager.resolveRouteGeometry(
                context = context,
                rideId = rideId,
                originText = originText,
                destinationText = destinationText,
                cityHint = cityHint,
                allowNetwork = true
            )
            if (resolved != null) {
                route = resolved
                val fit = computeRouteCenterAndZoom(resolved, 900f, 1200f)
                center = fit.first
                zoomLevel = fit.second
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MidnightBg)
                .testTag("ride_fullscreen_map_dialog")
        ) {
            // 1) Área interativa do mapa em tela cheia (Arrastar + Pinça + 2x toque para zoom)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(route != null) {
                        detectTapGestures(
                            onDoubleTap = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                zoomLevel = if (zoomLevel >= 16.5f) {
                                    route?.let { computeRouteCenterAndZoom(it, size.width.toFloat(), size.height.toFloat()).second } ?: 13.5f
                                } else {
                                    (zoomLevel + 1.35f).coerceAtMost(17.5f)
                                }
                            }
                        )
                    }
                    .pointerInput(route != null) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val r = route ?: return@detectTransformGestures
                            val nextZoom = (zoomLevel + kotlin.math.ln(zoom.toDouble()).toFloat() / kotlin.math.ln(2.0).toFloat())
                                .coerceIn(10.0f, 17.8f)
                            val curCenter = center ?: r.origin
                            val tileZ = nextZoom.toInt().coerceIn(10, 17)
                            val tileScale = 2.0.pow((nextZoom - tileZ).toDouble())
                            val nextWx = RideMapCacheManager.lonToWorldX(curCenter.lon, tileZ) - pan.x / tileScale
                            val nextWy = RideMapCacheManager.latToWorldY(curCenter.lat, tileZ) - pan.y / tileScale
                            zoomLevel = nextZoom
                            center = GeoPoint(
                                lat = RideMapCacheManager.worldYToLat(nextWy, tileZ),
                                lon = RideMapCacheManager.worldXToLon(nextWx, tileZ)
                            )
                        }
                    }
            ) {
                val activeRoute = route
                val activeCenter = center
                if (activeRoute != null && activeCenter != null) {
                    InteractiveOsmRouteCanvas(
                        route = activeRoute,
                        center = activeCenter,
                        zoomLevel = zoomLevel,
                        gradeColor = gradeColor,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    StylizedFallbackRouteCanvas(
                        gradeColor = gradeColor,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // 2) Cabeçalho flutuante obsidiana
            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                shape = RoundedCornerShape(18.dp),
                color = Color(0xE80D151F),
                border = BorderStroke(
                    1.dp,
                    Brush.horizontalGradient(
                        listOf(
                            RodaYellow.copy(alpha = 0.45f),
                            BorderNavy,
                            KpiCyan.copy(alpha = 0.35f)
                        )
                    )
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("ride_fullscreen_map_close")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Voltar aos detalhes",
                            tint = TextPrimary
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Mapa da Corrida",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.ExtraBold
                            ),
                            color = TextPrimary,
                            maxLines = 1
                        )
                        Text(
                            text = if (route?.isRegionOnly == true) {
                                "Região • Arraste ou dê zoom com os dedos"
                            } else if (isOfflineSnapshot) {
                                "Rota real offline • Zoom %.1fx".format(ptBr, zoomLevel)
                            } else {
                                "Rota real OSM • Zoom %.1fx".format(ptBr, zoomLevel)
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = gradeColor.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, gradeColor.copy(alpha = 0.55f)),
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        Text(
                            text = "%.1fx".format(ptBr, zoomLevel),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 11.sp
                            ),
                            color = gradeColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            // 3) Botões táteis de Zoom / Centralizar na lateral direita
            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                FullscreenMapToolButton(
                    icon = Icons.Filled.Add,
                    contentDescription = "Aproximar mapa",
                    tint = TextPrimary,
                    testTag = "ride_fullscreen_zoom_in",
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        zoomLevel = (zoomLevel + 1f).coerceAtMost(17.8f)
                    }
                )
                FullscreenMapToolButton(
                    icon = Icons.Filled.Remove,
                    contentDescription = "Afastar mapa",
                    tint = TextPrimary,
                    testTag = "ride_fullscreen_zoom_out",
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        zoomLevel = (zoomLevel - 1f).coerceAtLeast(10.0f)
                    }
                )
                FullscreenMapToolButton(
                    icon = Icons.Filled.CenterFocusStrong,
                    contentDescription = "Centralizar rota",
                    tint = RodaYellow,
                    testTag = "ride_fullscreen_recenter",
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        route?.let {
                            val fit = computeRouteCenterAndZoom(it, 900f, 1200f)
                            center = fit.first
                            zoomLevel = fit.second
                        }
                    }
                )
            }

            // 4) Cartão inferior flutuante com endereços, métricas e Abrir Maps
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                shape = RoundedCornerShape(20.dp),
                color = Color(0xEC0D151F),
                border = BorderStroke(1.dp, BorderNavy)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (originText.isNotBlank() || destinationText.isNotBlank()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (originText.isNotBlank()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .background(ProfitGreen, CircleShape)
                                    )
                                    Text(
                                        text = originText,
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (destinationText.isNotBlank()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .background(AlertRed, CircleShape)
                                    )
                                    Text(
                                        text = destinationText,
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = BorderNavy.copy(alpha = 0.6f))
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "%.1f km totais • %d min".format(ptBr, totalKm, durationMinutes),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = RodaYellow
                            )
                            Text(
                                text = "Embarque %.1f km • Viagem %.1f km".format(ptBr, pickupKm, tripKm),
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = CardNavyElevated,
                            border = BorderStroke(1.dp, KpiCyan.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .height(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(onClick = onOpenMaps)
                                .testTag("ride_fullscreen_open_maps")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Map,
                                    contentDescription = null,
                                    tint = KpiCyan,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Abrir Maps",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = TextPrimary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FullscreenMapToolButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    tint: Color,
    testTag: String,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xE80D151F),
        border = BorderStroke(1.dp, BorderNavy),
        modifier = Modifier
            .size(48.dp)
            .tactilePress(interaction, 0.92f)
            .clip(RoundedCornerShape(14.dp))
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            )
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

/**
 * Renderiza tiles reais do OpenStreetMap com o filtro escuro obsidiana do RodaNorte
 * e o traçado vetorial nítido da rota em qualquer nível de zoom (10..17.8).
 */
@Composable
private fun InteractiveOsmRouteCanvas(
    route: RouteGeometry,
    center: GeoPoint,
    zoomLevel: Float,
    gradeColor: Color,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val obsidianFilter = remember {
        ColorFilter.colorMatrix(ColorMatrix(RideMapCacheManager.createObsidianMapColorMatrix().array))
    }
    val loadedTiles = remember { mutableStateMapOf<TileKey, Bitmap>() }

    BoxWithConstraints(modifier = modifier) {
        val widthPx = with(density) { maxWidth.toPx() }.roundToInt().coerceAtLeast(256)
        val heightPx = with(density) { maxHeight.toPx() }.roundToInt().coerceAtLeast(256)
        val tileZoom = zoomLevel.toInt().coerceIn(10, 17)
        val tileScale = 2.0.pow((zoomLevel - tileZoom).toDouble())
        val centerWx = RideMapCacheManager.lonToWorldX(center.lon, tileZoom)
        val centerWy = RideMapCacheManager.latToWorldY(center.lat, tileZoom)

        val coveringKeys = remember(
            tileZoom,
            (tileScale * 4.0).roundToInt(),
            (centerWx / 64.0).roundToInt(),
            (centerWy / 64.0).roundToInt(),
            widthPx,
            heightPx
        ) {
            RideMapCacheManager.computeCoveringTiles(
                centerWx = centerWx,
                centerWy = centerWy,
                zoom = tileZoom,
                widthPx = (widthPx / tileScale).roundToInt() + 128,
                heightPx = (heightPx / tileScale).roundToInt() + 128
            )
        }

        // Busca tiles faltantes em cache/rede (debounce curto durante pinça/arraste contínuo)
        LaunchedEffect(coveringKeys) {
            val missing = coveringKeys.filter { key ->
                if (loadedTiles.containsKey(key)) return@filter false
                val mem = RideMapCacheManager.getMemoryTile(key)
                if (mem != null) {
                    loadedTiles[key] = mem
                    false
                } else {
                    true
                }
            }
            if (missing.isNotEmpty()) {
                delay(45L)
                val fetched = RideMapCacheManager.fetchTilesForViewport(
                    context = context,
                    keys = missing,
                    allowNetwork = true
                )
                loadedTiles.putAll(fetched)
            }
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(Color(0xFF0D151F))

            coveringKeys.forEach { key ->
                val bmp = loadedTiles[key] ?: RideMapCacheManager.getMemoryTile(key)
                if (bmp != null) {
                    val left = ((key.x * RideMapCacheManager.TILE_SIZE - centerWx) * tileScale + size.width / 2.0).roundToInt()
                    val top = ((key.y * RideMapCacheManager.TILE_SIZE - centerWy) * tileScale + size.height / 2.0).roundToInt()
                    val drawSize = (RideMapCacheManager.TILE_SIZE * tileScale).roundToInt() + 2
                    drawImage(
                        image = bmp.asImageBitmap(),
                        dstOffset = IntOffset(left, top),
                        dstSize = IntSize(drawSize, drawSize),
                        colorFilter = obsidianFilter
                    )
                }
            }

            // Vinheta obsidiana sutil
            drawRect(
                brush = Brush.verticalGradient(
                    listOf(
                        Color(0x380A0F14),
                        Color(0x100A0F14),
                        Color(0x450A0F14)
                    )
                )
            )

            if (route.isRegionOnly) {
                val pt = Offset(
                    x = ((RideMapCacheManager.lonToWorldX(route.origin.lon, tileZoom) - centerWx) * tileScale + size.width / 2.0).toFloat(),
                    y = ((RideMapCacheManager.latToWorldY(route.origin.lat, tileZoom) - centerWy) * tileScale + size.height / 2.0).toFloat()
                )
                drawCircle(gradeColor.copy(alpha = 0.22f), radius = 28.dp.toPx(), center = pt)
                drawCircle(gradeColor.copy(alpha = 0.45f), radius = 14.dp.toPx(), center = pt)
                drawCircle(gradeColor, radius = 6.dp.toPx(), center = pt)
                drawCircle(Color.White, radius = 2.dp.toPx(), center = pt)
            } else {
                val path = Path()
                route.polyline.forEachIndexed { idx, pt ->
                    val px = ((RideMapCacheManager.lonToWorldX(pt.lon, tileZoom) - centerWx) * tileScale + size.width / 2.0).toFloat()
                    val py = ((RideMapCacheManager.latToWorldY(pt.lat, tileZoom) - centerWy) * tileScale + size.height / 2.0).toFloat()
                    if (idx == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                drawPath(
                    path = path,
                    color = gradeColor.copy(alpha = 0.34f),
                    style = Stroke(width = 11.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawPath(
                    path = path,
                    color = gradeColor,
                    style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )

                val ox = ((RideMapCacheManager.lonToWorldX(route.origin.lon, tileZoom) - centerWx) * tileScale + size.width / 2.0).toFloat()
                val oy = ((RideMapCacheManager.latToWorldY(route.origin.lat, tileZoom) - centerWy) * tileScale + size.height / 2.0).toFloat()
                val dx = ((RideMapCacheManager.lonToWorldX(route.destination.lon, tileZoom) - centerWx) * tileScale + size.width / 2.0).toFloat()
                val dy = ((RideMapCacheManager.latToWorldY(route.destination.lat, tileZoom) - centerWy) * tileScale + size.height / 2.0).toFloat()

                drawCircle(ProfitGreen.copy(alpha = 0.32f), radius = 13.dp.toPx(), center = Offset(ox, oy))
                drawCircle(ProfitGreen, radius = 6.5.dp.toPx(), center = Offset(ox, oy))
                drawCircle(Color.White, radius = 2.5.dp.toPx(), center = Offset(ox, oy))

                drawCircle(AlertRed.copy(alpha = 0.32f), radius = 13.dp.toPx(), center = Offset(dx, dy))
                drawCircle(AlertRed, radius = 6.5.dp.toPx(), center = Offset(dx, dy))
                drawCircle(Color.White, radius = 2.5.dp.toPx(), center = Offset(dx, dy))
            }
        }
    }
}

@Composable
private fun StylizedFallbackRouteCanvas(
    gradeColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val step = 26.dp.toPx()
        var x = 0f
        while (x < size.width) {
            drawLine(
                Color(0xFF1A2A37),
                Offset(x, 0f),
                Offset(x, size.height),
                strokeWidth = 1.dp.toPx()
            )
            x += step
        }
        var y = 0f
        while (y < size.height) {
            drawLine(
                Color(0xFF1A2A37),
                Offset(0f, y),
                Offset(size.width, y),
                strokeWidth = 1.dp.toPx()
            )
            y += step
        }

        val pStart = Offset(size.width * 0.14f, size.height * 0.30f)
        val pMid = Offset(size.width * 0.48f, size.height * 0.50f)
        val pEnd = Offset(size.width * 0.84f, size.height * 0.62f)

        drawPath(
            path = Path().apply {
                moveTo(pStart.x, pStart.y)
                quadraticTo(size.width * 0.30f, size.height * 0.22f, pMid.x, pMid.y)
            },
            color = AlertAmber,
            style = Stroke(
                width = 2.8.dp.toPx(),
                cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
            )
        )
        drawPath(
            path = Path().apply {
                moveTo(pMid.x, pMid.y)
                quadraticTo(size.width * 0.66f, size.height * 0.72f, pEnd.x, pEnd.y)
            },
            color = gradeColor,
            style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round)
        )
        drawCircle(ProfitGreen, radius = 6.dp.toPx(), center = pStart)
        drawCircle(RodaYellow, radius = 4.dp.toPx(), center = pMid)
        drawCircle(AlertRed, radius = 6.dp.toPx(), center = pEnd)
    }
}

private fun computeRouteCenterAndZoom(
    route: RouteGeometry,
    widthPx: Float,
    heightPx: Float
): Pair<GeoPoint, Float> {
    if (route.polyline.isEmpty()) return route.origin to 13f
    val minLat = route.polyline.minOf { it.lat }
    val maxLat = route.polyline.maxOf { it.lat }
    val minLon = route.polyline.minOf { it.lon }
    val maxLon = route.polyline.maxOf { it.lon }
    val center = GeoPoint((minLat + maxLat) / 2.0, (minLon + maxLon) / 2.0)
    val zoom = if (route.isRegionOnly) {
        13.5f
    } else {
        RideMapCacheManager.chooseZoom(route.polyline, widthPx, heightPx).toFloat()
    }
    return center to zoom
}
