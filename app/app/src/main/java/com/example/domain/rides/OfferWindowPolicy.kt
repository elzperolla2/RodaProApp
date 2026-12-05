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
        if (spec == null) return false
        val evt = eventPackage.trim()
        return evt.isBlank() || spec.ownsPackage(evt)
    }
}
