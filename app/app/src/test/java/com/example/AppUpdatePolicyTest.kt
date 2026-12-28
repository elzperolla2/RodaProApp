package com.example

import com.example.core.update.AppUpdatePolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdatePolicyTest {

    @Test
    fun `canal por flavor`() {
        assertEquals("/api/v1/app/latest-dev", AppUpdatePolicy.latestPath(devBuild = true))
        assertEquals("/api/v1/app/latest", AppUpdatePolicy.latestPath(devBuild = false))
        assertEquals("/api/v1/app/latest-dev.apk", AppUpdatePolicy.downloadPath(devBuild = true))
        assertEquals("/api/v1/app/latest.apk", AppUpdatePolicy.downloadPath(devBuild = false))
    }

    @Test
    fun `comparacao de versao`() {
        assertTrue(AppUpdatePolicy.isNewer(458, 457))
        assertFalse(AppUpdatePolicy.isNewer(457, 457))
        assertFalse(AppUpdatePolicy.isNewer(441, 457))
    }

    @Test
    fun `fallback de download nunca cruza canal`() {
        // Vazio: cai no canal do próprio flavor.
        assertEquals(
            "/api/v1/app/latest-dev.apk",
            AppUpdatePolicy.resolveDownloadUrl("", devBuild = true)
        )
        assertEquals(
            "/api/v1/app/latest.apk",
            AppUpdatePolicy.resolveDownloadUrl("", devBuild = false)
        )
        // Painel apontando para o outro canal: corrige para o canal certo.
        assertEquals(
            "/api/v1/app/latest-dev.apk",
            AppUpdatePolicy.resolveDownloadUrl("/api/v1/app/latest.apk", devBuild = true)
        )
        assertEquals(
            "/api/v1/app/latest.apk",
            AppUpdatePolicy.resolveDownloadUrl("/api/v1/app/latest-dev.apk", devBuild = false)
        )
        // URL correta é preservada.
        assertEquals(
            "/api/v1/app/latest-dev.apk",
            AppUpdatePolicy.resolveDownloadUrl("/api/v1/app/latest-dev.apk", devBuild = true)
        )
    }

    @Test
    fun `notificacao nao repete mas reavisa depois de 6h`() {
        val t0 = 1_000_000_000L
        assertTrue(AppUpdatePolicy.shouldNotify(458, 0, 0L, t0))
        assertTrue(AppUpdatePolicy.shouldNotify(459, 458, t0, t0 + 60_000L))
        assertFalse(AppUpdatePolicy.shouldNotify(458, 458, t0, t0 + 60_000L))
        assertFalse(
            AppUpdatePolicy.shouldNotify(
                458, 458, t0, t0 + AppUpdatePolicy.RENOTIFY_INTERVAL_MS - 1
            )
        )
        assertTrue(
            AppUpdatePolicy.shouldNotify(
                458, 458, t0, t0 + AppUpdatePolicy.RENOTIFY_INTERVAL_MS
            )
        )
        assertFalse(AppUpdatePolicy.shouldNotify(457, 458, t0, t0 + 999_999_999L))
    }

    @Test
    fun `rechecagem respeita trava mas force sempre checa`() {
        val t0 = 1_000_000_000L
        assertTrue(AppUpdatePolicy.shouldRecheck(0L, t0, force = false))
        assertFalse(AppUpdatePolicy.shouldRecheck(t0, t0 + 5_000L, force = false))
        assertTrue(AppUpdatePolicy.shouldRecheck(t0, t0 + 5_000L, force = true))
        assertTrue(
            AppUpdatePolicy.shouldRecheck(
                t0, t0 + AppUpdatePolicy.MIN_CHECK_INTERVAL_MS, force = false
            )
        )
        // Intervalos: aberto aparece em poucos minutos; fundo poupa bateria.
        assertEquals(2 * 60_000L, AppUpdatePolicy.FOREGROUND_CHECK_INTERVAL_MS)
        assertEquals(15 * 60_000L, AppUpdatePolicy.BACKGROUND_CHECK_INTERVAL_MS)
    }
}
