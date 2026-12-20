package es.ulpgc.pamn.dominio.ui.navigation

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.ChecksSdkIntAtLeast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import es.ulpgc.pamn.dominio.ui.screens.detail.reminder.CourseReminderActions
import es.ulpgc.pamn.dominio.ui.screens.detail.reminder.CourseReminderViewModel

// Lo de Android del recordatorio de la ficha (recordatorios.md, paso 6c y D8): el permiso
// POST_NOTIFICATIONS y los ajustes de notificaciones del móvil. Mismo patrón que CameraRoute: la lógica
// está en CourseReminderViewModel, que solo recibe «concedido» y «se puede volver a pedir».
// - Se pide SOLO al activar el interruptor (o con «Permitir notificaciones»), nunca al entrar ni al desactivar.
// - El recordatorio se guarda siempre y antes de pedirlo: no espera a la respuesta.
// - Al entrar y al volver a la pantalla (por ejemplo, de los ajustes del móvil) se comprueba otra vez.
@Composable
internal fun rememberCourseReminderActions(
    viewModel: CourseReminderViewModel,
    onOpenSettingsTab: () -> Unit,
): CourseReminderActions {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val currentOnOpenSettingsTab by rememberUpdatedState(onOpenSettingsTab)

    // Tras un «no», si Android ya no va a volver a preguntar (shouldShowRequestPermissionRationale devuelve
    // false), solo quedan los ajustes del móvil.
    val askPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val canAskAgain = canRequestNotifications() && activity != null &&
            ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.POST_NOTIFICATIONS)
        viewModel.onPermissionResult(granted, canAskAgain)
    }
    LifecycleResumeEffect(viewModel, context) {
        viewModel.onResume(granted = context.hasNotificationPermission(), canRequest = canRequestNotifications())
        onPauseOrDispose {}
    }

    // remember: las lambdas no se crean de nuevo en cada recomposición.
    return remember(viewModel, askPermission, context) {
        // El aviso se oculta antes de abrir el diálogo, para que no asome detrás de él.
        val request = {
            if (canRequestNotifications()) {
                viewModel.onPermissionRequested()
                askPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        CourseReminderActions(
            onToggle = { enabled ->
                viewModel.onToggle(enabled)
                if (enabled && !context.hasNotificationPermission()) request()
            },
            onAllowNotifications = request,
            onOpenSettings = { context.startActivity(notificationSettingsIntent(context.packageName)) },
            onOpenSettingsTab = { currentOnOpenSettingsTab() },
        )
    }
}

// checkSelfPermission responde también antes de Android 13: entonces mira si las notificaciones de la app
// están activadas (igual que AndroidReminderNotifier). Por eso se usa la constante de la API 33 sin guarda
// y se silencia InlinedApi: el texto del permiso se copia en la app y la respuesta es la que se quiere.
@SuppressLint("InlinedApi")
private fun Context.hasNotificationPermission(): Boolean =
    ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

// El diálogo del permiso solo existe desde Android 13 (API 33).
@ChecksSdkIntAtLeast(api = Build.VERSION_CODES.TIRAMISU)
private fun canRequestNotifications(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

// Los ajustes de notificaciones de Gradus (no los generales de la app, como en la cámara).
private fun notificationSettingsIntent(packageName: String): Intent =
    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
