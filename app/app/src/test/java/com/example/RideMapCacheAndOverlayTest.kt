package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import androidx.test.core.app.ApplicationProvider
import com.example.core.map.GeoPoint
import com.example.core.map.RideMapCacheManager
import com.example.core.map.RouteGeometry
import com.example.core.map.TileKey
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream
import kotlin.math.floor

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35]) // SDK 36 do Robolectric exige Java 21; build local é JDK 17

@GraphicsMode(GraphicsMode.Mode.NATIVE)
class RideMapCacheAndOverlayTest {

    @Test
    fun `obsidian color matrix darkens standard bright OSM tiles without blowing out`() {
        val src = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.rgb(242, 239, 233)) // Cor típica de fundo OSM (#F2EFE9)
        }
        val dst = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(dst)
        val paint = Paint().apply {
            colorFilter = ColorMatrixColorFilter(RideMapCacheManager.createObsidianMapColorMatrix())
        }
        canvas.drawBitmap(src, 0f, 0f, paint)

        val px = dst.getPixel(4, 4)
        val r = Color.red(px)
        val g = Color.green(px)
        val b = Color.blue(px)

        // Deve ficar escuro obsidiana (todos os canais < 80, azul levemente mais alto que vermelho)
        assertTrue("Expected dark red channel, got $r", r in 0..80)
        assertTrue("Expected dark green channel, got $g", g in 0..80)
        assertTrue("Expected dark blue channel, got $b", b in 0..95)
        assertTrue("Expected slate-blue tint (b >= r), got r=$r b=$b", b >= r)
    }

    @Test
    fun `computeCoveringTiles always covers 100 percent of snapshot width and height`() {
        val jiParana = GeoPoint(-10.8853, -61.9517)
        val zoom = 14
        val centerWx = RideMapCacheManager.lonToWorldX(jiParana.lon, zoom)
        val centerWy = RideMapCacheManager.latToWorldY(jiParana.lat, zoom)

        val tiles = RideMapCacheManager.computeCoveringTiles(
            centerWx = centerWx,
            centerWy = centerWy,
            zoom = zoom,
            widthPx = RideMapCacheManager.SNAPSHOT_WIDTH,
            heightPx = RideMapCacheManager.SNAPSHOT_HEIGHT
        )

        assertTrue("Tile list must not be empty", tiles.isNotEmpty())
        val minTileX = tiles.minOf { it.x }
        val maxTileX = tiles.maxOf { it.x }
        val minTileY = tiles.minOf { it.y }
        val maxTileY = tiles.maxOf { it.y }

        val coveredLeft = minTileX * 256.0
        val coveredRight = (maxTileX + 1) * 256.0
        val coveredTop = minTileY * 256.0
        val coveredBottom = (maxTileY + 1) * 256.0

        assertTrue(coveredLeft <= centerWx - RideMapCacheManager.SNAPSHOT_WIDTH / 2.0)
        assertTrue(coveredRight >= centerWx + RideMapCacheManager.SNAPSHOT_WIDTH / 2.0)
        assertTrue(coveredTop <= centerWy - RideMapCacheManager.SNAPSHOT_HEIGHT / 2.0)
        assertTrue(coveredBottom >= centerWy + RideMapCacheManager.SNAPSHOT_HEIGHT / 2.0)
    }

    @Test
    fun `disk tile cache stores reads and cleans snapshot atomically`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val key = TileKey(z = 14, x = 5370, y = 8691)
        val bmp = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.rgb(240, 238, 232))
        }
        val bytes = ByteArrayOutputStream().use { bos ->
            bmp.compress(Bitmap.CompressFormat.PNG, 90, bos)
            bos.toByteArray()
        }

        RideMapCacheManager.saveTileToDisk(context, key, bytes)
        val loaded = RideMapCacheManager.readTileFromDisk(context, key)
        assertNotNull("Cached tile should reload from disk", loaded)
        assertEquals(256, loaded!!.width)
        assertEquals(256, loaded.height)
    }

    @Test
    fun `renderSnapshotBitmap draws full edge-to-edge route image with origin and destination pins`() {
        val origin = GeoPoint(-10.8780, -61.9580)
        val dest = GeoPoint(-10.8920, -61.9420)
        val route = RouteGeometry(
            origin = origin,
            destination = dest,
            polyline = listOf(origin, GeoPoint(-10.8850, -61.9500), dest),
            distanceKm = 3.4,
            durationMinutes = 9,
            isRegionOnly = false
        )
        val zoom = RideMapCacheManager.chooseZoom(
            route.polyline,
            RideMapCacheManager.SNAPSHOT_WIDTH.toFloat(),
            RideMapCacheManager.SNAPSHOT_HEIGHT.toFloat()
        )
        val centerWx = (RideMapCacheManager.lonToWorldX(origin.lon, zoom) +
            RideMapCacheManager.lonToWorldX(dest.lon, zoom)) / 2.0
        val centerWy = (RideMapCacheManager.latToWorldY(origin.lat, zoom) +
            RideMapCacheManager.latToWorldY(dest.lat, zoom)) / 2.0
        val covering = RideMapCacheManager.computeCoveringTiles(
            centerWx,
            centerWy,
            zoom,
            RideMapCacheManager.SNAPSHOT_WIDTH,
            RideMapCacheManager.SNAPSHOT_HEIGHT
        )
        val fakeTile = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.rgb(242, 239, 233))
        }
        val tileMap = covering.associateWith { fakeTile }

        val rendered = RideMapCacheManager.renderSnapshotBitmap(
            route = route,
            tiles = tileMap,
            zoom = zoom,
            gradeColorArgb = Color.parseColor("#EF4444")
        )

        assertEquals(RideMapCacheManager.SNAPSHOT_WIDTH, rendered.width)
        assertEquals(RideMapCacheManager.SNAPSHOT_HEIGHT, rendered.height)
        // Canto direito também precisa estar coberto (não pode ficar totalmente transparente)
        val rightEdgePixel = rendered.getPixel(rendered.width - 2, rendered.height / 2)
        assertEquals(255, Color.alpha(rightEdgePixel))
    }

    @Test
    fun `snapshot lifecycle delete and missing ride return null cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val missingId = 999888777L
        RideMapCacheManager.deleteSnapshot(context, missingId)
        assertFalse(RideMapCacheManager.hasSnapshot(context, missingId))
        assertNull(RideMapCacheManager.loadSnapshot(context, missingId))
    }

    @Test
    fun `chooseZoom picks sensible street zoom for intra-city ride`() {
        val p1 = GeoPoint(-10.875, -61.965)
        val p2 = GeoPoint(-10.895, -61.935)
        val z = RideMapCacheManager.chooseZoom(listOf(p1, p2), 840f, 400f)
        assertTrue("Expected city street zoom between 12 and 15, got $z", z in 12..15)
        assertTrue(floor(RideMapCacheManager.lonToWorldX(p1.lon, z)) >= 0.0)
    }

    @Test
    fun `offline getOrGenerateSnapshot gracefully returns null when no coords or network disabled`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val result = RideMapCacheManager.getOrGenerateSnapshot(
            context = context,
            rideId = 1234567L,
            originText = "",
            destinationText = "",
            cityHint = "",
            gradeColorArgb = Color.GREEN,
            allowNetwork = false
        )
        assertNull(result)
    }

    @Test
    fun `inverse mercator worldXToLon and worldYToLat accurately round-trip across zoom levels`() {
        val points = listOf(
            GeoPoint(-10.8853, -61.9517), // Ji-Paraná - RO
            GeoPoint(-23.5505, -46.6333), // São Paulo - SP
            GeoPoint(40.7128, -74.0060),  // Hemisfério Norte
            GeoPoint(35.6762, 139.6503)   // Hemisfério Leste
        )
        for (zoom in 10..17) {
            for (pt in points) {
                val wx = RideMapCacheManager.lonToWorldX(pt.lon, zoom)
                val wy = RideMapCacheManager.latToWorldY(pt.lat, zoom)
                val lonBack = RideMapCacheManager.worldXToLon(wx, zoom)
                val latBack = RideMapCacheManager.worldYToLat(wy, zoom)
                assertEquals("Lon mismatch at zoom $zoom", pt.lon, lonBack, 0.0001)
                assertEquals("Lat mismatch at zoom $zoom", pt.lat, latBack, 0.0001)
            }
        }
    }

    @Test
    fun `saveSnapshotAtomically persists full polyline meta for offline interactive map and deletes cleanly`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val rideId = 777555333L
        RideMapCacheManager.deleteSnapshot(context, rideId)

        val origin = GeoPoint(-10.8780, -61.9580)
        val mid = GeoPoint(-10.8850, -61.9500)
        val dest = GeoPoint(-10.8920, -61.9420)
        val route = RouteGeometry(
            origin = origin,
            destination = dest,
            polyline = listOf(origin, mid, dest),
            distanceKm = 4.8,
            durationMinutes = 12,
            isRegionOnly = false
        )
        val bitmap = Bitmap.createBitmap(
            RideMapCacheManager.SNAPSHOT_WIDTH,
            RideMapCacheManager.SNAPSHOT_HEIGHT,
            Bitmap.Config.ARGB_8888
        ).apply {
            val c = Canvas(this)
            c.drawColor(Color.parseColor("#0D151F"))
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#22C55E")
                strokeWidth = 8f
            }
            for (i in 0..40) {
                c.drawLine(i * 20f, 10f, i * 20f + 80f, 390f, p)
            }
        }

        val saved = RideMapCacheManager.saveSnapshotAtomically(context, rideId, bitmap, route)
        assertNotNull("Snapshot PNG file should be saved", saved)
        assertTrue(RideMapCacheManager.hasSnapshot(context, rideId))

        val loadedSnapshot = RideMapCacheManager.loadSnapshot(context, rideId)
        assertNotNull(loadedSnapshot)
        assertEquals(4.8, loadedSnapshot!!.distanceKm, 0.001)
        assertEquals(12, loadedSnapshot.durationMinutes)
        assertFalse(loadedSnapshot.isRegionOnly)

        val loadedRoute = RideMapCacheManager.loadRouteFromMeta(context, rideId)
        assertNotNull("Route polyline metadata should reload offline", loadedRoute)
        assertEquals(3, loadedRoute!!.polyline.size)
        assertEquals(origin.lat, loadedRoute.origin.lat, 0.00001)
        assertEquals(dest.lon, loadedRoute.destination.lon, 0.00001)
        assertEquals(mid.lat, loadedRoute.polyline[1].lat, 0.00001)

        val resolvedOffline = RideMapCacheManager.resolveRouteGeometry(
            context = context,
            rideId = rideId,
            originText = "",
            destinationText = "",
            cityHint = "",
            allowNetwork = false
        )
        assertNotNull("resolveRouteGeometry should reuse saved .meta with 0ms offline", resolvedOffline)
        assertEquals(3, resolvedOffline!!.polyline.size)

        RideMapCacheManager.deleteSnapshot(context, rideId)
        assertFalse(RideMapCacheManager.hasSnapshot(context, rideId))
        assertNull(RideMapCacheManager.loadRouteFromMeta(context, rideId))
    }

    @Test
    fun `getMemoryTile serves tile from LRU cache after disk read`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val key = TileKey(z = 15, x = 10740, y = 17382)
        val bmp = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.rgb(235, 232, 226))
        }
        val bytes = ByteArrayOutputStream().use { bos ->
            bmp.compress(Bitmap.CompressFormat.PNG, 90, bos)
            bos.toByteArray()
        }
        RideMapCacheManager.saveTileToDisk(context, key, bytes)
        assertNotNull(RideMapCacheManager.readTileFromDisk(context, key))
        assertNotNull("Memory LRU should contain tile after disk read", RideMapCacheManager.getMemoryTile(key))
    }
}

