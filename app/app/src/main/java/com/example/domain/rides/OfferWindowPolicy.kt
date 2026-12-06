package com.example.domain.rides

/**
 * Decide se o texto da janela ativa pode ser lido como card de oferta.
 *
 * A barra de notificações não é card: o evento de notificação carrega o pacote
 * de quem publicou, mas o texto lido ali é o próprio aviso (inclusive o aviso
 * do RodaNorte, que já contém km, R$/km e R$/h). Ler esse texto virava uma
 * segunda "oferta" com 0,0 km de embarque, distância total no lugar da viagem
 * e bairro de destino tirado do relógio da barra ("sáb.").
 */
object OfferWindowPolicy {

    /** Janelas que nunca são card de oferta, mesmo sem plataforma cadastrada. */
    private val BLOCKED_PACKAGE_PREFIXES = listOf(
        "com.android.systemui",
        "com.android.launcher",
        "com.android.settings",
        "com.android.permissioncontroller",
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
        "com.google.android.apps.maps",
        "com.google.android.googlequicksearchbox",
        "com.google.android.inputmethod",
        "com.android.inputmethod",
        "com.android.vending"
    )

    /** Apps de conversa/navegador/social que nunca são oferta de corrida. */
    private val BLOCKED_PACKAGE_KEYWORDS = listOf(
        "whatsapp",
        "telegram",
        "messenger",
        "instagram",
        "facebook",
        "chrome",
        "browser",
        "youtube",
        "gmail",
        "outlook",
        "teams",
        "discord",
        "linkedin",
        "twitter",
        "tiktok",
        "kwai",
        "netflix",
        "spotify",
        "android.mms",
        "google.android.gm"
    )

    private fun isBlockedWindow(pkg: String): Boolean {
        val lower = pkg.lowercase()
        if (BLOCKED_PACKAGE_PREFIXES.any { lower == it || lower.startsWith("$it.") }) return true
        return BLOCKED_PACKAGE_KEYWORDS.any { lower.contains(it) }
    }

    /** Apps que nunca são oferta; usado para encerrar o estado "Maps ativo". */
    fun isBlockedPackage(pkg: String): Boolean = isBlockedWindow(pkg)

    fun shouldReadOffer(
        isNotificationEvent: Boolean,
        activeWindowPackage: String,
        eventPackage: String,
        ownPackage: String,
        spec: PlatformSpec?
    ): Boolean {
        if (isNotificationEvent) return false
        val rootPkg = activeWindowPackage.trim()
        val own = ownPackage.trim()
        if (rootPkg.isBlank() || (own.isNotBlank() && rootPkg == own)) return false
        if (isBlockedWindow(rootPkg)) return false

        val evt = eventPackage.trim()
        if (spec == null) {
            // Plataforma ainda não cadastrada: é candidata. Só aceita evento da
            // própria janela ativa (evita notificação/overlay de outro pacote).
            return evt.isBlank() || evt == rootPkg
        }
        return evt.isBlank() || spec.ownsPackage(evt)
    }
}
