package com.example.core.update

/**
 * Regras puras do OTA, iguais para DEV e final — só muda o canal.
 * Separadas do Android para teste unitário direto.
 */
object AppUpdatePolicy {
    /** Com o app aberto, checa a cada 2 min: JSON pequeno, aparece rápido. */
    const val FOREGROUND_CHECK_INTERVAL_MS = 2 * 60_000L

    /** Em segundo plano, checa a cada 15 min para poupar bateria/rede. */
    const val BACKGROUND_CHECK_INTERVAL_MS = 15 * 60_000L

    /** Evita rajada de checagens ao navegar/voltar para a tela. */
    const val MIN_CHECK_INTERVAL_MS = 30_000L

    /** Mesma versão reavisa depois de 6 h se ainda não foi instalada. */
    const val RENOTIFY_INTERVAL_MS = 6 * 60 * 60_000L

    fun latestPath(devBuild: Boolean): String =
        if (devBuild) "/api/v1/app/latest-dev" else "/api/v1/app/latest"

    fun downloadPath(devBuild: Boolean): String =
        if (devBuild) "/api/v1/app/latest-dev.apk" else "/api/v1/app/latest.apk"

    fun isNewer(remoteVersion: Int, installedVersion: Int): Boolean =
        remoteVersion > installedVersion

    /**
     * Resolve a URL de download sem nunca cruzar canais: DEV jamais baixa
     * o APK de produção (e vice-versa), mesmo se o painel mandar vazio ou
     * apontar para o outro canal.
     */
    fun resolveDownloadUrl(downloadUrl: String, devBuild: Boolean): String {
        val url = downloadUrl.trim()
        if (url.isBlank()) return downloadPath(devBuild)
        return if (devBuild) {
            url.replace("/api/v1/app/latest.apk", "/api/v1/app/latest-dev.apk")
        } else {
            url.replace("/api/v1/app/latest-dev.apk", "/api/v1/app/latest.apk")
        }
    }

    fun shouldNotify(
        version: Int,
        lastNotifiedVersion: Int,
        lastNotifiedAtMillis: Long,
        nowMillis: Long
    ): Boolean {
        if (version <= 0) return false
        if (version > lastNotifiedVersion) return true
        if (version < lastNotifiedVersion) return false
        return nowMillis - lastNotifiedAtMillis >= RENOTIFY_INTERVAL_MS
    }

    fun shouldRecheck(
        lastCheckAtMillis: Long,
        nowMillis: Long,
        force: Boolean
    ): Boolean = force || lastCheckAtMillis <= 0L ||
        nowMillis - lastCheckAtMillis >= MIN_CHECK_INTERVAL_MS
}
