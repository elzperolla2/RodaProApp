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
 * Regra de produto: o Hard-Lock pós-aceite continua desligando o auto-aceite,
 * mas o destravamento — manual ou automático ao fim da corrida — é uma ação
 * explícita do motorista, então o bot volta ligado para capturar a próxima
 * oferta. Antes ele voltava "OFF" (cinza) e o motorista precisava ligar de
 * novo depois de cada corrida.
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
