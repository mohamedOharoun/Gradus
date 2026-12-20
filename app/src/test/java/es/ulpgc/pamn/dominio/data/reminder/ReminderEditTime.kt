package es.ulpgc.pamn.dominio.data.reminder

import kotlin.time.Instant

// Fecha de última edición fija para los CourseReminder y las pausas de prueba que no dependen de ella
// (desde sincronizacion-recordatorios.md todo recordatorio y toda pausa llevan `updatedAt`).
internal val REMINDER_EDITED_AT: Instant = Instant.parse("2026-12-15T00:00:00Z")
