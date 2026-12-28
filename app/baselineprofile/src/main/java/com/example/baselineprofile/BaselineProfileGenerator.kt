package com.example.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Jornada crítica do Baseline Profile: abrir o app (prod, o dos
 * motoristas) e chegar na tela Corridas. Tolerante de propósito: se o
 * aparelho estiver na tela de login/permissões, o perfil cobre a
 * abertura até ali em vez de falhar a geração.
 *
 * Gerar com o S23 conectado:
 *   gradle :app:generateProdReleaseBaselineProfile
 */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {

    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun generate() {
        rule.collect(packageName = "com.aistudio.rodanorte.jiparana") {
            pressHome()
            startActivityAndWait()
            // Espera a UI assentar e tenta abrir Corridas pelo texto do
            // menu; se não estiver visível (login/permissão), segue sem.
            device.waitForIdle()
            runCatching {
                val corridas = device.wait(Until.findObject(By.text("Corridas")), 5_000)
                corridas?.click()
                device.waitForIdle()
            }
        }
    }
}
