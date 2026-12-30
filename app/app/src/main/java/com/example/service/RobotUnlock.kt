package com.example.service

import android.content.Context
import com.example.RodaNorteApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Destrava o robô e devolve o bot ao monitoramento (bolha verde).
 *
 * Regra de segurança: este método SÓ deve ser chamado após confirmação manual
 * explícita ("Sim") do motorista dentro da janela de 5 segundos. Nunca há
 * destravamento automático por tempo, troca de tela, fim da corrida ou reinício.
 */
object RobotUnlock {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * @return true quando havia trava e ela foi liberada com o bot religado.
     */
    fun unlockAndMonitor(context: Context, reason: String): Boolean {
        val container = (context.applicationContext as? RodaNorteApp)?.container ?: return false
        val unlocked = container.robotRuntimeController.forceUnlock(reason)
        if (!unlocked) return false
        scope.launch {
            runCatching {
                container.overlayRobotConfigStore.update { it.copy(autoAcceptEnabled = true) }
            }
        }
        return true
    }
}
