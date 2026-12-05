package com.example.core.network

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.runBlocking
import okhttp3.ConnectionSpec
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

data class TunnelPingResult(
    val reachable: Boolean,
    val httpCode: Int?,
    val latencyMs: Long,
    val message: String
)

class HttpsClientFactory(
    private val tokenProvider: suspend () -> String?
) {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    fun isValidHttpsUrl(url: String): Boolean {
        val trimmed = url.trim()
        return trimmed.startsWith("https://", ignoreCase = true) && trimmed.length > "https://".length
    }

    fun isTunnelHost(host: String): Boolean {
        val lower = host.trim().lowercase()
        return lower.endsWith(".ngrok-free.app") ||
            lower.endsWith(".ngrok-free.dev") ||
            lower.endsWith(".ngrok.io") ||
            lower.endsWith(".ngrok.app") ||
            lower.endsWith(".trycloudflare.com") ||
            lower.endsWith(".loca.lt") ||
            lower.endsWith(".devtunnels.ms") ||
            lower.endsWith(".ts.net")
    }

    fun createService(baseUrl: String): RodaNorteApiService {
        val normalized = normalizeHttpsUrl(baseUrl)
        val okHttp = buildOkHttpClient()

        return Retrofit.Builder()
            .baseUrl(normalized)
            .client(okHttp)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(RodaNorteApiService::class.java)
    }

    /**
     * Baixa um arquivo (APK) usando o mesmo cliente HTTPS (túnel + token).
     * [pathOrUrl] pode ser relativo (resolve contra [baseUrl]) ou absoluto.
     */
    fun downloadFile(
        baseUrl: String,
        pathOrUrl: String,
        dest: java.io.File,
        onProgress: (bytesRead: Long, totalBytes: Long) -> Unit = { _, _ -> }
    ): java.io.File {
        val absolute = if (pathOrUrl.startsWith("http://", true) || pathOrUrl.startsWith("https://", true)) {
            pathOrUrl
        } else {
            normalizeHttpsUrl(baseUrl) + pathOrUrl.trimStart('/')
        }
        require(isValidHttpsUrl(absolute)) {
            "Download bloqueado: apenas URLs HTTPS são permitidas."
        }

        val client = buildOkHttpClient(connectTimeoutSeconds = 20, readTimeoutSeconds = 180)
        val request = Request.Builder().url(absolute).get().build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw java.io.IOException("Falha ao baixar APK (HTTP ${response.code}).")
            }
            val body = response.body ?: throw java.io.IOException("Resposta vazia no download do APK.")
            val total = body.contentLength()
            dest.parentFile?.mkdirs()
            body.byteStream().use { input ->
                dest.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var read = 0L
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        output.write(buffer, 0, count)
                        read += count
                        onProgress(read, total)
                    }
                }
            }
        }
        return dest
    }

    fun pingServer(baseUrl: String): TunnelPingResult {
        val normalized = normalizeHttpsUrl(baseUrl)
        val client = buildOkHttpClient(connectTimeoutSeconds = 8, readTimeoutSeconds = 10)
        val start = System.currentTimeMillis()
        val request = Request.Builder()
            .url("${normalized}api/v1/health")
            .get()
            .build()

        return try {
            client.newCall(request).execute().use { response ->
                val latency = (System.currentTimeMillis() - start).coerceAtLeast(1L)
                val bodyPreview = response.peekBody(512).string()
                val contentType = response.header("Content-Type").orEmpty().lowercase()
                val looksLikeHtml = contentType.contains("text/html") ||
                    bodyPreview.trimStart().startsWith("<", ignoreCase = true)

                when {
                    response.isSuccessful && !looksLikeHtml -> TunnelPingResult(
                        reachable = true,
                        httpCode = response.code,
                        latencyMs = latency,
                        message = "Túnel ativo! Servidor respondeu HTTP ${response.code} em ${latency}ms."
                    )
                    looksLikeHtml -> TunnelPingResult(
                        reachable = false,
                        httpCode = response.code,
                        latencyMs = latency,
                        message = "O túnel respondeu HTML (HTTP ${response.code}). Verifique se o servidor local está rodando na porta exposta."
                    )
                    response.code == 404 -> TunnelPingResult(
                        reachable = true,
                        httpCode = response.code,
                        latencyMs = latency,
                        message = "Túnel alcançável (${latency}ms), mas a rota /api/v1/health retornou 404."
                    )
                    else -> TunnelPingResult(
                        reachable = false,
                        httpCode = response.code,
                        latencyMs = latency,
                        message = "Servidor respondeu HTTP ${response.code} em ${latency}ms."
                    )
                }
            }
        } catch (e: Exception) {
            val latency = (System.currentTimeMillis() - start).coerceAtLeast(1L)
            TunnelPingResult(
                reachable = false,
                httpCode = null,
                latencyMs = latency,
                message = "Não foi possível alcançar o túnel: ${e.localizedMessage ?: "tempo esgotado ou endereço inacessível"}"
            )
        }
    }

    private fun normalizeHttpsUrl(baseUrl: String): String {
        val normalized = baseUrl.trim().let { if (it.endsWith("/")) it else "$it/" }
        require(isValidHttpsUrl(normalized)) {
            "Conexão bloqueada: o backend RodaNorte exige protocolo HTTPS (ex: túnel ngrok ou Cloudflare)."
        }
        return normalized
    }

    private fun buildOkHttpClient(
        // O backend pode estar no Render free: o primeiro acesso do dia espera
        // o servico acordar (~60s). Timeout curto fazia o cadastro falhar.
        connectTimeoutSeconds: Long = 30,
        readTimeoutSeconds: Long = 90
    ): OkHttpClient {
        val authAndTunnelInterceptor = Interceptor { chain ->
            val original = chain.request()
            val token = runBlocking { tokenProvider() }
            val host = original.url.host.lowercase()
            val builder = original.newBuilder()
                .header("Accept", "application/json")

            // Bypass de páginas intermediárias comuns em túneis locais de teste
            if (host.contains("ngrok")) {
                builder.header("ngrok-skip-browser-warning", "true")
            }
            if (host.endsWith(".loca.lt")) {
                builder.header("Bypass-Tunnel-Reminder", "true")
            }

            if (!token.isNullOrBlank() && !token.startsWith("dev-master-")) {
                builder.header("Authorization", "Bearer $token")
            }
            chain.proceed(builder.build())
        }

        val logging = HttpLoggingInterceptor().apply {
            redactHeader("Authorization")
            level = HttpLoggingInterceptor.Level.BASIC
        }

        return OkHttpClient.Builder()
            .connectionSpecs(listOf(ConnectionSpec.MODERN_TLS, ConnectionSpec.COMPATIBLE_TLS))
            .addInterceptor(authAndTunnelInterceptor)
            .addInterceptor(logging)
            .connectTimeout(connectTimeoutSeconds, TimeUnit.SECONDS)
            .readTimeout(readTimeoutSeconds, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    fun parseErrorMessage(rawErrorBody: String?): String? {
        if (rawErrorBody.isNullOrBlank()) return null
        val trimmed = rawErrorBody.trimStart()
        if (trimmed.startsWith("<!DOCTYPE", ignoreCase = true) || trimmed.startsWith("<html", ignoreCase = true)) {
            return "O túnel retornou uma página HTML em vez de JSON. Verifique se o servidor local está ativo."
        }
        return runCatching {
            moshi.adapter(ApiErrorDto::class.java).fromJson(rawErrorBody)?.message
        }.getOrNull()
    }
}
