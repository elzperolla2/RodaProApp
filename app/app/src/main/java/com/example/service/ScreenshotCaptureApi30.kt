package com.example.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityService.ScreenshotResult
import android.accessibilityservice.AccessibilityService.TakeScreenshotCallback
import android.graphics.Bitmap
import android.os.Build
import android.view.Display
import androidx.annotation.RequiresApi
import java.io.ByteArrayOutputStream
import java.util.concurrent.Executors

/**
 * Isolamento das APIs de screenshot (Android 11+). Manter essas classes fora
 * do serviço evita NoClassDefFoundError em aparelhos Android 9/10, onde
 * AccessibilityService.TakeScreenshotCallback não existe.
 */
@RequiresApi(Build.VERSION_CODES.R)
object ScreenshotCaptureApi30 {

    // O callback do takeScreenshot roda no executor informado. Nunca usar a
    // main thread aqui: wrapHardwareBuffer + cópia ARGB + JPEG + Base64
    // travavam a animação/exibição do card por centenas de ms.
    private val captureExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "rn-screenshot").apply { isDaemon = true }
    }

    fun capture(
        service: AccessibilityService,
        onReady: (jpegBase64: String?, width: Int, height: Int) -> Unit
    ) {
        runCatching {
            service.takeScreenshot(
                Display.DEFAULT_DISPLAY,
                captureExecutor,
                object : TakeScreenshotCallback {
                    override fun onSuccess(screenshot: ScreenshotResult) {
                        val buffer = screenshot.hardwareBuffer
                        if (buffer == null) {
                            onReady(null, 0, 0)
                            return
                        }
                        val bitmap = runCatching {
                            Bitmap.wrapHardwareBuffer(buffer, screenshot.colorSpace)
                        }.getOrNull()
                        buffer.close()
                        if (bitmap == null) {
                            onReady(null, 0, 0)
                            return
                        }
                        val result = runCatching { encode(bitmap) }.getOrNull()
                        onReady(result?.first, result?.second ?: 0, result?.third ?: 0)
                    }

                    override fun onFailure(errorCode: Int) {
                        onReady(null, 0, 0)
                    }
                }
            )
        }.onFailure { onReady(null, 0, 0) }
    }

    private fun encode(bitmap: Bitmap): Triple<String, Int, Int>? {
        val softwareCopy = if (bitmap.config == Bitmap.Config.HARDWARE) {
            bitmap.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            null
        }
        val software = softwareCopy ?: bitmap

        val maxWidth = 720
        val scale = if (software.width > maxWidth) {
            maxWidth.toFloat() / software.width
        } else {
            1f
        }
        val outWidth = (software.width * scale).toInt().coerceAtLeast(1)
        val outHeight = (software.height * scale).toInt().coerceAtLeast(1)
        val scaled = if (scale < 1f) {
            Bitmap.createScaledBitmap(software, outWidth, outHeight, true)
        } else {
            software
        }
        val bytes = ByteArrayOutputStream().use { out ->
            scaled.compress(Bitmap.CompressFormat.JPEG, 60, out)
            out.toByteArray()
        }
        // Em aparelho fraco, deixar 10 MB de bitmap para o GC liberar depois
        // pesa no meio do processamento da oferta. Libera as copias agora.
        if (scaled !== software) scaled.recycle()
        softwareCopy?.recycle()
        if (bytes.size > 1_500_000) return null
        return Triple(
            android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP),
            outWidth,
            outHeight
        )
    }
}
