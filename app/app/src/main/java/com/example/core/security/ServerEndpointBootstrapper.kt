package com.example.core.security

import android.util.Log
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL

/**
 * Descobre o endereço atual do painel publicado pelo túnel.
 *
 * O quick tunnel do Cloudflare ganha uma URL nova a cada reinício. O painel
 * grava a URL vigente no Supabase ([scripts/tunnel.ps1]) e o app lê esse
 * registro no início de cada execução — assim o motorista nunca precisa
 * reeditar o endereço na mão (o caso real é configurar isso na rua).
 *
 * Fallback: se o Supabase não responder, testa a URL embutida no build
 * (RODANORTE_API_BASE_URL). Se responder, adota e persiste — assim o app
 * desbloqueia sozinho mesmo sem o túnel publicado no Supabase.
 */
object ServerEndpointBootstrapper {

    private const val LOOKUP_URL =
        "https://grtmwrlmyjstnpptsgjm.supabase.co/rest/v1/app_endpoint?select=base_url&id=eq.1"

    /** Chave publicável: só permite ler o endereço, nunca escrevê-lo. */
    private const val PUBLISHABLE_KEY =
        "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6ImdydG13cmxteWpzdG5wcHRzZ2ptIiwicm9sZSI6ImFub24iLCJpYXQiOjE3OTY0MzA3ODAsImV4cCI6MjExMjAwNjc4MH0.TL46l_BFkTiWShHYkHoJ66lrtQcVwsovP1V8YaSDhAo"

    suspend fun refreshConfiguredBaseUrl(store: SecureSessionStore) = withContext(Dispatchers.IO) {
        val discovered = discoverBaseUrl()
            ?.trim()?.trimEnd('/')
            ?.takeIf { it.startsWith("https://", ignoreCase = true) }
            ?: return@withContext
        val current = runCatching { store.getConfiguredHttpsBaseUrl() }
            .getOrDefault("").trim().trimEnd('/')
        if (discovered == current) return@withContext
        runCatching { store.setConfiguredHttpsBaseUrl(discovered) }
            .onSuccess { Log.i(TAG, "Endereco do painel atualizado para $discovered") }
    }

    private fun discoverBaseUrl(): String? {
        // 1) Supabase: o painel publica a URL do tunnel vigente aqui.
        val viaSupabase = runCatching { fetchSupabaseBaseUrl() }.getOrNull()
        if (!viaSupabase.isNullOrBlank()) return viaSupabase

        // 2) Fallback: URL embutida no build. Faz um health rápido antes de adotar.
        val embedded = BuildConfig.RODANORTE_API_BASE_URL.trim().trimEnd('/')
        if (embedded.isNotBlank() && pingHealth(embedded)) return embedded

        return null
    }

    private fun fetchSupabaseBaseUrl(): String? {
        val conn = (URL(LOOKUP_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 4_000
            readTimeout = 4_000
            setRequestProperty("apikey", PUBLISHABLE_KEY)
            setRequestProperty("Authorization", "Bearer $PUBLISHABLE_KEY")
            setRequestProperty("Accept", "application/json")
        }
        return try {
            if (conn.responseCode !in 200..299) return null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val rows = JSONArray(body)
            if (rows.length() == 0) null
            else rows.getJSONObject(0).optString("base_url").ifBlank { null }
        } finally {
            conn.disconnect()
        }
    }

    private fun pingHealth(baseUrl: String): Boolean {
        return runCatching {
            val conn = (URL("$baseUrl/api/v1/health").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 4_000
                readTimeout = 4_000
            }
            conn.responseCode in 200..299
        }.getOrDefault(false)
    }

    private const val TAG = "RodaEndpoint"
}
