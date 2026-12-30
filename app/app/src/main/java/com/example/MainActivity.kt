package com.example

import android.graphics.Color
import android.os.Bundle
import android.provider.Settings
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import com.example.core.ai.configureAppCheck
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.core.map.RideMapCacheManager
import com.example.core.update.AppUpdatePolicy
import com.example.core.update.AppUpdateStatus
import com.example.core.update.UpdateNotificationHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import com.example.service.RodaNorteOverlayService
import com.example.ui.navigation.RodaNorteRoot
import com.example.ui.theme.RodaNorteTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Firebase/AppCheck e sincrono e pesado: inicializa em background para
        // nao segurar o primeiro frame (o recurso de IA so e usado depois).
        Thread {
            runCatching { configureAppCheck(applicationContext, intent) }
        }.start()

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        val appContainer = (application as RodaNorteApp).container
        setContent {
            RodaNorteTheme {
                RodaNorteRoot(container = appContainer)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Dentro do próprio app a bolha flutuante some (não tampa o
        // cabeçalho nem liga o auto-aceite num toque na engrenagem).
        setOwnAppInForeground(true)
    }

    override fun onPause() {
        // Saiu para outro app: a bolha volta se a preferência estiver ligada.
        setOwnAppInForeground(false)
        super.onPause()
    }

    private fun setOwnAppInForeground(foreground: Boolean) {
        runCatching {
            (application as RodaNorteApp).container.robotRuntimeController
                .setOwnAppInForeground(foreground)
        }
    }

    override fun onStart() {
        super.onStart()
        val container = (application as RodaNorteApp).container
        // Checagem OTA ao abrir/voltar ao app, igual no DEV e na final.
        // (Antes ela ficava depois do retorno por falta de permissão de
        // sobreposição: sem overlay, a atualização nunca era checada aqui.)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (isActive) {
                    val status = runCatching {
                        container.appUpdateManager.checkForUpdate()
                    }.getOrNull()
                    if (status is AppUpdateStatus.Available) {
                        UpdateNotificationHelper.notifyAvailable(
                            applicationContext, status.info
                        )
                    }
                    // App aberto: a atualização aparece em poucos minutos.
                    delay(AppUpdatePolicy.FOREGROUND_CHECK_INTERVAL_MS)
                }
            }
        }
        // Pré-aquece o cache offline do mapa (OpenStreetMap) em RAM e em disco
        // para que o mapa abra instantaneamente sem esperar rede.
        CoroutineScope(Dispatchers.IO).launch {
            runCatching { RideMapCacheManager.warmMemoryCacheFromDisk(applicationContext) }
            delay(600L)
            val cityHint = runCatching {
                container.sessionStore.getEncryptedVaultSession()?.driver?.city.orEmpty()
            }.getOrDefault("")
            runCatching {
                RideMapCacheManager.precacheCityArea(
                    context = applicationContext,
                    cityHint = cityHint
                )
            }
        }
        // Aquece o servico do overlay ENQUANTO o app esta visivel. No Android
        // 15+, iniciar um foreground service em segundo plano e bloqueado,
        // entao o app precisa deixar o serviço vivo com o app aberto para o
        // card do semaforo aparecer na rua sem falhar.
        if (!Settings.canDrawOverlays(this)) return
        CoroutineScope(Dispatchers.IO).launch {
            runCatching { RodaNorteOverlayService.warmUp(applicationContext) }
        }
    }
}
