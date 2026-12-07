package com.example.core.security

import android.content.Context
import android.content.pm.PackageManager
import com.example.BuildConfig
import java.security.MessageDigest

/**
 * Trava anti-engenharia reversa: confere se o APK está assinado com o
 * certificado oficial do RodaNorte. Um APK reempacotado (decompilado e
 * assinado por outra chave) perde o aceite automático do robô — sem
 * travar o app do motorista de verdade.
 *
 * A ofuscação (R8) dificulta a leitura do código; ESTA trava dificulta a
 * redistribuição modificada: quem altera o app precisa reassinar, e a
 * assinatura nova não bate com esta.
 */
object ReleaseSignatureGate {

    /** SHA-256 do certificado `my-upload-key.jks` (sem dois-pontos). */
    private const val EXPECTED_CERT_SHA256 =
        "629893E23EDDEBA08A137321CBB7422852A1885B12E9E42B645714C34CA143A9"

    /**
     * true = APK íntegro (ou build de depuração, que tem keystore próprio).
     * false = assinatura não bate: APK modificado/reempacotado.
     */
    fun isIntact(context: Context): Boolean {
        if (BuildConfig.DEBUG) return true
        return runCatching { currentCertSha256(context) == EXPECTED_CERT_SHA256 }
            .getOrDefault(false)
    }

    fun currentCertSha256(context: Context): String? {
        return runCatching {
            @Suppress("DEPRECATION")
            val signatures = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                context.packageManager
                    .getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                    .signingInfo
                    ?.apkContentsSigners
            } else {
                context.packageManager
                    .getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
                    .signatures
            } ?: return null
            val cert = signatures.firstOrNull() ?: return null
            val digest = MessageDigest.getInstance("SHA-256").digest(cert.toByteArray())
            digest.joinToString("") { "%02X".format(it) }
        }.getOrNull()
    }
}
