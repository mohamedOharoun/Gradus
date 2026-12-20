package es.ulpgc.pamn.dominio.ui.screens.detail.reminder

// Lo que la tarjeta del recordatorio avisa hacia fuera (objeto de parámetros, como CourseOpinionsActions).
// Sin valores por defecto: una lambda olvidada compilaría y no haría nada. Para tests y previews hay una
// instancia con nombre, `Empty` (patrón Null Object).
data class CourseReminderActions(
    // El valor pedido: true al activar el interruptor, false al desactivarlo.
    val onToggle: (enabled: Boolean) -> Unit,
    val onAllowNotifications: () -> Unit,
    /** Abre los ajustes de notificaciones del móvil para Gradus. */
    val onOpenSettings: () -> Unit,
    /** Abre la pestaña Ajustes de la app para cambiar el método o la hora de repaso. */
    val onOpenSettingsTab: () -> Unit,
) {
    companion object {
        val Empty = CourseReminderActions(
            onToggle = {},
            onAllowNotifications = {},
            onOpenSettings = {},
            onOpenSettingsTab = {},
        )
    }
}
