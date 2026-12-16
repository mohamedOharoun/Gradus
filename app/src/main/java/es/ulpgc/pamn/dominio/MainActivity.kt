package es.ulpgc.pamn.dominio

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.ulpgc.pamn.dominio.data.AppContainer
import es.ulpgc.pamn.dominio.data.reminder.reminderCourseId
import es.ulpgc.pamn.dominio.ui.navigation.GradusNavHost
import es.ulpgc.pamn.dominio.ui.navigation.PendingCourseViewModel
import es.ulpgc.pamn.dominio.ui.navigation.StartViewModel
import es.ulpgc.pamn.dominio.ui.theme.GradusTheme

class MainActivity : ComponentActivity() {

    // Vive con la Activity (sobrevive al giro) y escucha la sesión guardada desde que se crea.
    private val startViewModel: StartViewModel by viewModels {
        StartViewModel.factory(AppContainer.sessionUpdates, AppContainer.progressSync, AppContainer.reminderSync)
    }

    // El curso del aviso que aún no se ha abierto. Vive con la Activity: un giro mientras se lee la sesión no lo pierde.
    private val pendingCourse: PendingCourseViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Con estado guardado (giro o proceso recreado) no se relee el Intent: ese aviso ya se atendió.
        if (savedInstanceState == null) pendingCourse.open(intent.reminderCourseId())
        enableEdgeToEdge()
        setContent {
            // El modo oscuro elegido en Ajustes; si no se ha tocado, el del sistema (decisión B).
            val settings by AppContainer.settingsStore.settings.collectAsStateWithLifecycle()
            val dark = settings.isDark(systemDark = isSystemInDarkTheme())

            // Los iconos de las barras del sistema (hora, batería) siguen a la app, no al sistema.
            // Se vuelve a ejecutar solo cuando cambia `dark`.
            DisposableEffect(dark) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
                    navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
                )
                onDispose {}
            }

            GradusTheme(darkTheme = dark) {
                // Con lifecycle: si la sesión se borra con la app en segundo plano, al volver ya se aplica.
                val start = startViewModel.state.collectAsStateWithLifecycle().value
                GradusNavHost(
                    start = start,
                    accountGateway = AppContainer.accountGateway,
                    sessionStore = AppContainer.sessionStore,
                    progressSync = AppContainer.progressSync,
                    pendingCourseId = pendingCourse.courseId,
                    onPendingCourseHandled = pendingCourse::onHandled,
                )
            }
        }
    }

    // Con la app ya abierta, tocar un aviso llega aquí (los flags de reminderIntent reutilizan esta Activity).
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        pendingCourse.open(intent.reminderCourseId())
    }
}
