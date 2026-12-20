package es.ulpgc.pamn.dominio.ui.screens.detail.reminder

import kotlin.time.Instant

// El estado de la tarjeta «Recordarme este curso» (recordatorios.md, paso 6c) y las reglas que deciden qué
// línea y qué aviso se ven. Son funciones puras: se prueban en el ordenador sin Android.

// Qué se puede hacer con las notificaciones de la app:
// - ALLOWED: están permitidas.
// - REQUESTABLE: no lo están, pero se pueden pedir con el diálogo del sistema (Android 13 o más).
// - SETTINGS_ONLY: solo se pueden activar en los ajustes del móvil (denegadas para siempre, o Android 12 o menos).
enum class NotificationAccess { ALLOWED, REQUESTABLE, SETTINGS_ONLY }

// `nextDueAt` es null si el curso aún no tiene recordatorio. `now` es la hora de la última emisión o de la
// última vuelta a la pantalla. `awaitingPermission`: el diálogo del sistema está abierto y aún no ha respondido.
data class CourseReminderState(
    val enabled: Boolean,
    val nextDueAt: Instant?,
    val now: Instant,
    val notifications: NotificationAccess = NotificationAccess.ALLOWED,
    val awaitingPermission: Boolean = false,
)

// La línea de estado debajo del interruptor.
sealed interface CourseReminderStatus {
    data object Off : CourseReminderStatus
    data object Muted : CourseReminderStatus
    data object Due : CourseReminderStatus
    data class Next(val at: Instant) : CourseReminderStatus

    // El enlace a Ajustes solo se muestra cuando la tarjeta enseña una fecha (activo y no pausado).
    val showsSettingsLink: Boolean
        get() = when (this) {
            Due, is Next -> true
            Off, Muted -> false
        }
}

// Por este orden: desactivado, silenciado (curso pausado), ya toca y, si no, la próxima fecha.
fun CourseReminderState.status(paused: Boolean): CourseReminderStatus {
    val dueAt = nextDueAt
    return when {
        !enabled || dueAt == null -> CourseReminderStatus.Off
        paused -> CourseReminderStatus.Muted
        now >= dueAt -> CourseReminderStatus.Due
        else -> CourseReminderStatus.Next(dueAt)
    }
}

// El aviso de permiso: ASK ofrece volver a pedirlo y SETTINGS, abrir los ajustes del móvil.
enum class ReminderNotice { ASK, SETTINGS }

// Solo con el recordatorio activado, el curso sin pausar y sin permiso. Mientras el diálogo del sistema está
// abierto no se ve: asomaría detrás de él.
fun CourseReminderState.notice(paused: Boolean): ReminderNotice? = when {
    !enabled || paused || awaitingPermission -> null
    notifications == NotificationAccess.REQUESTABLE -> ReminderNotice.ASK
    notifications == NotificationAccess.SETTINGS_ONLY -> ReminderNotice.SETTINGS
    else -> null
}
