package es.ulpgc.pamn.dominio.ui.screens.detail.reminder

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import es.ulpgc.pamn.dominio.course.reminder.CourseReminder
import es.ulpgc.pamn.dominio.course.reminder.ReminderStore
import es.ulpgc.pamn.dominio.course.reminder.ToggleCourseReminder
import kotlinx.coroutines.launch
import kotlin.time.Clock

// El recordatorio de un curso en su ficha (recordatorios.md, paso 6c). Va aparte de CourseDetailViewModel,
// como el de las opiniones. No sabe nada de Android: del permiso solo recibe «concedido» y «se puede pedir».
// - El estado es null hasta que el almacén emite por primera vez: así el interruptor no parpadea.
// - El interruptor no adelanta el estado: cambia cuando avisa el Flow. ToggleCourseReminder ya reprograma
//   la alarma, así que aquí no se llama a sync().
class CourseReminderViewModel(
    private val courseId: String,
    reminders: ReminderStore,
    private val toggle: ToggleCourseReminder,
    private val clock: Clock,
) : ViewModel() {

    var state by mutableStateOf<CourseReminderState?>(null)
        private set

    // Lo que llega por separado y se junta en `state` al publicar. El permiso puede llegar antes que el
    // almacén: se guarda y se usa en la primera emisión.
    private var reminder: CourseReminder? = null
    private var loaded = false
    private var notifications = NotificationAccess.ALLOWED
    private var awaitingPermission = false

    init {
        viewModelScope.launch {
            reminders.reminder(courseId).collect { latest ->
                reminder = latest
                loaded = true
                publish()
            }
        }
    }

    // Se guarda siempre, se conceda o no el permiso, y sin esperar a la respuesta del diálogo.
    fun onToggle(enabled: Boolean) {
        viewModelScope.launch { toggle.setEnabled(courseId, enabled) }
    }

    // Al entrar y al volver a la pantalla (por ejemplo, desde los ajustes del móvil). `canRequest` es false
    // antes de Android 13, donde no hay diálogo. Si una respuesta ya dijo «solo desde ajustes», se mantiene:
    // al entrar, Android no distingue «nunca pedido» de «denegado para siempre».
    fun onResume(granted: Boolean, canRequest: Boolean) {
        notifications = when {
            granted -> NotificationAccess.ALLOWED
            !canRequest -> NotificationAccess.SETTINGS_ONLY
            notifications == NotificationAccess.SETTINGS_ONLY -> NotificationAccess.SETTINGS_ONLY
            else -> NotificationAccess.REQUESTABLE
        }
        publish()
    }

    // Se va a abrir el diálogo del sistema: el aviso se oculta hasta la respuesta (aunque antes llegue onResume).
    fun onPermissionRequested() {
        awaitingPermission = true
        publish()
    }

    // La respuesta del diálogo. `canAskAgain` es shouldShowRequestPermissionRationale.
    fun onPermissionResult(granted: Boolean, canAskAgain: Boolean) {
        awaitingPermission = false
        notifications = when {
            granted -> NotificationAccess.ALLOWED
            canAskAgain -> NotificationAccess.REQUESTABLE
            else -> NotificationAccess.SETTINGS_ONLY
        }
        publish()
    }

    // `now` se lee al publicar: en cada emisión y al volver a la pantalla.
    private fun publish() {
        if (!loaded) return
        state = CourseReminderState(
            enabled = reminder?.enabled == true,
            nextDueAt = reminder?.state?.nextDueAt,
            now = clock.now(),
            notifications = notifications,
            awaitingPermission = awaitingPermission,
        )
    }

    companion object {
        // Factory Method: la vista pide el ViewModel sin saber cómo se construye.
        fun factory(
            courseId: String,
            reminders: ReminderStore,
            toggle: ToggleCourseReminder,
            clock: Clock = Clock.System,
        ) = viewModelFactory {
            initializer { CourseReminderViewModel(courseId, reminders, toggle, clock) }
        }
    }
}
