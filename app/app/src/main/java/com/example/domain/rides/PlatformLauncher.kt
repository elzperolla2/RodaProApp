package com.example.domain.rides

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.util.Log

/**
 * Lança os apps de plataforma de corrida instalados no aparelho.
 * O RodaNorte não controla o login nem coloca o motorista online em cada app
 * (isso depende de cada plataforma); ele apenas abre todos de uma vez para o
 * motorista não precisar abrir um por um.
 */
object PlatformLauncher {

    /** Pacotes conhecidos de plataformas de corrida (motorista). */
    val knownPackages = listOf(
        "br.com.devbase.rapidocar.prestador",
        "br.com.urban66.taxi.drivermachine",
        "br.com.urbanonorte.taxi.drivermachine",
        "br.com.movejipa.taxi.drivermachine",
        "br.com.lamover.taxi.drivermachine",
        "br.com.rondocar.taxi.drivermachine",
        "br.com.motonorte.taxi.taximachine",
        "com.app99.driver",
        "com.taxis99",
        "com.ubercab.driver",
        "sinet.startup.inDriver"
    )

    /** Retorna os pacotes da lista que estão instalados no aparelho. */
    fun installedPackages(context: Context): List<String> {
        val pm = context.packageManager
        return knownPackages.filter { pkg ->
            runCatching {
                pm.getPackageInfo(pkg, 0)
                true
            }.getOrDefault(false)
        }
    }

    /** Abre todos os apps de plataforma instalados (MAIN + LAUNCHER). */
    fun launchAllInstalled(context: Context) {
        val pm = context.packageManager
        for (pkg in knownPackages) {
            val intent = pm.getLaunchIntentForPackage(pkg)
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
                runCatching { context.startActivity(intent) }
                    .onFailure { Log.w("PlatformLauncher", "Falha ao abrir $pkg", it) }
            }
        }
    }

}
