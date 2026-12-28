package com.example.baselineprofile

import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Mede a abertura a frio do app para comparar antes/depois do Baseline
 * Profile no mesmo aparelho. Rodar com o S23 conectado:
 *   gradle :baselineprofile:connectedBenchmarkReleaseAndroidTest
 * (ou pela tarefa de benchmark gerada pelo plugin; conferir com
 *  gradle :baselineprofile:tasks --all | grep -i benchmark)
 */
@RunWith(AndroidJUnit4::class)
class StartupBenchmark {

    @get:Rule
    val rule = MacrobenchmarkRule()

    @Test
    fun startupCold() {
        rule.measureRepeated(
            packageName = "com.aistudio.rodanorte.jiparana",
            metrics = listOf(StartupTimingMetric()),
            compilationMode = CompilationMode.Partial(),
            iterations = 5,
            startupMode = StartupMode.COLD
        ) {
            pressHome()
            startActivityAndWait()
        }
    }
}
