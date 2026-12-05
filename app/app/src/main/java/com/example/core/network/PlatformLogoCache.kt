package com.example.core.network

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64

/**
 * Cache em memoria das logos cadastradas no painel. O app busca em
 * /api/v1/platforms depois do login e usa no overlay e no historico.
 */
object PlatformLogoCache {

    private val byPackage = mutableMapOf<String, Bitmap>()

    fun apply(items: List<PlatformLogoDto>) {
        items.forEach { item ->
            val pkg = item.packageName.trim().lowercase()
            if (pkg.isBlank()) return@forEach
            val b64 = item.logoBase64?.trim().orEmpty()
            if (b64.isBlank()) {
                byPackage.remove(pkg)
                return@forEach
            }
            val bytes = runCatching { Base64.decode(b64, Base64.DEFAULT) }.getOrNull() ?: return@forEach
            val bitmap = runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }.getOrNull()
                ?: return@forEach
            byPackage[pkg] = bitmap
        }
    }

    fun bitmapFor(packageName: String?): Bitmap? {
        val pkg = packageName?.trim()?.lowercase().orEmpty()
        if (pkg.isBlank()) return null
        byPackage[pkg]?.let { return it }
        // Tolerante a variacoes de nome do package.
        return byPackage.entries.firstOrNull { (key, _) -> pkg.startsWith(key) || key.startsWith(pkg) }?.value
    }

    fun clear() = byPackage.clear()
}
