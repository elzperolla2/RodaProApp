package com.example

import android.graphics.Color
import android.os.Bundle
import android.provider.Settings
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import com.example.core.ai.configureAppCheck
import com.example.core.update.AppUpdateStatus
import com.example.core.update.UpdateNotificationHelper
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

    override fun onStart() {
        super.onStart()
        // Aquece o servico do overlay ENQUANTO o app esta visivel. No Android
        // 15+, iniciar um foreground service em segundo plano e bloqueado,
        // entao o app precisa deixar o serviço vivo com o app aberto para o
        // card do semaforo aparecer na rua sem falhar.
        if (!Settings.canDrawOverlays(this)) return
        val container = (application as RodaNorteApp).container
        CoroutineScope(Dispatchers.IO).launch {
            // Aquece o overlay sempre que a permissão existe: o primeiro card
            // aparece mais rápido, mesmo com o aceite automático desligado.
            runCatching { RodaNorteOverlayService.warmUp(applicationContext) }
        }
        // Checagem ao abrir o app: se o painel publicou versão nova, notifica
        // imediatamente (a notificação abre a UpdateActivity).
        CoroutineScope(Dispatchers.IO).launch {
            val status = container.appUpdateManager.checkForUpdate()
            if (status is AppUpdateStatus.Available) {
                UpdateNotificationHelper.notifyAvailable(applicationContext, status.info)
            }
        }
    }
}
