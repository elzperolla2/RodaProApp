package com.example.core.network

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import java.util.Collections

/**
 * Ícone OFICIAL do aplicativo da plataforma instalado no aparelho, resolvido
 * pelo package vindo do catálogo remoto (painel). Nenhum package é embutido
 * no app: quem manda é a spec sincronizada.
 *
 * A visibilidade de packages usa a declaração `<queries>` MAIN/LAUNCHER já
 * existente no manifesto (sem QUERY_ALL_PACKAGES): app de plataforma sem
 * launcher visível ou não instalado simplesmente não resolve e o chamador
 * cai para a logo do painel / monograma.
 *
 * Cache por package (acerto e erro), conversão Drawable -> Bitmap uma única
 * vez. O bitmap guarda respiro ao redor do desenho para o recorte circular
 * da UI não cortar adaptive icon (cujo conteúdo útil já vem com margem de
 * segurança própria; desenhar "cheio" e recortar em círculo comeria as
 * bordas do glifo).
 */
object PlatformIconCache {

    /** Lado do bitmap gerado; suficiente para os círculos de 38-44dp. */
    private const val ICON_SIZE_PX = 192

    /** Fração do lado ocupada pelo desenho; o resto é respiro transparente. */
    private const val CONTENT_FRACTION = 0.86f

    // synchronizedMap (e não ConcurrentHashMap) porque o cache guarda
    // também os erros como null, e ConcurrentHashMap rejeita valor null.
    private val cache: MutableMap<String, Bitmap?> =
        Collections.synchronizedMap(mutableMapOf())

    /**
     * Bitmap do ícone oficial de [packageName], ou null se o app não está
     * instalado / não é visível / o ícone não pôde ser convertido.
     * Seguro para chamar da UI: acerto e erro ficam em cache.
     */
    fun bitmapFor(context: Context, packageName: String?): Bitmap? {
        val pkg = packageName?.trim().orEmpty()
        if (pkg.isBlank()) return null
        cache[pkg]?.let { return it }
        if (cache.containsKey(pkg)) return null
        val bitmap = runCatching { loadIconBitmap(context.applicationContext, pkg) }
            .getOrNull()
        cache[pkg] = bitmap
        return bitmap
    }

    /** Esquece acertos e erros (ex.: plataforma instalada depois). */
    fun clear() = cache.clear()

    private fun loadIconBitmap(context: Context, packageName: String): Bitmap? {
        val pm = context.packageManager
        val drawable = try {
            pm.getApplicationIcon(packageName)
        } catch (e: PackageManager.NameNotFoundException) {
            return null
        }
        return drawableToBitmap(drawable)
    }

    private fun drawableToBitmap(drawable: Drawable): Bitmap? {
        // Todo drawable passa pelo mesmo canvas com respiro, para o recorte
        // circular da UI se comportar igual em qualquer formato de ícone.
        val bitmap = Bitmap.createBitmap(ICON_SIZE_PX, ICON_SIZE_PX, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val content = (ICON_SIZE_PX * CONTENT_FRACTION).toInt()
        val inset = (ICON_SIZE_PX - content) / 2
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            drawable is AdaptiveIconDrawable
        ) {
            // Adaptive icon: fundo e glifo separados. Desenha as duas camadas
            // no retângulo com respiro; a máscara do launcher NÃO é aplicada
            // aqui porque a UI já recorta em círculo.
            drawable.background?.let { layer ->
                layer.setBounds(inset, inset, inset + content, inset + content)
                layer.draw(canvas)
            }
            drawable.foreground?.let { layer ->
                layer.setBounds(inset, inset, inset + content, inset + content)
                layer.draw(canvas)
            }
        } else {
            drawable.setBounds(inset, inset, inset + content, inset + content)
            drawable.draw(canvas)
        }
        return bitmap
    }
}
