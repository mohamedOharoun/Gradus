package es.ulpgc.pamn.dominio.course.reminder

import kotlinx.coroutines.flow.Flow
import kotlin.time.Instant

// Puerto segregado (ISP / Port & Adapter) para las preferencias de recordatorios de la cuenta
// activa (sincronizacion-preferencias-recordatorios.md, D3).
// Separado de SettingsStore (preferencias del móvil) para aislar por usuario y sincronizarlas con
// el progreso.
interface ReminderSettingsStore {

    // Preferencias actuales del usuario con sesión abierta. Sin sesión o sin cambios guardados,
    // emite ReminderSettings.DEFAULT.
    fun settings(): Flow<ReminderSettings>

    // Guarda el algoritmo con `updatedAt` (truncado a microsegundos) y lo marca pendiente de subir.
    // Sin sesión o si el algoritmo efectivo no cambia, no escribe nada y devuelve false.
    suspend fun setAlgorithm(algorithm: ReminderAlgorithm, updatedAt: Instant): Boolean

    // Guarda la hora preferida con `updatedAt` (truncado a microsegundos) y la marca pendiente de
    // subir. Sin sesión o si la hora efectiva no cambia, no escribe nada y devuelve false.
    suspend fun setTime(time: ReminderTime, updatedAt: Instant): Boolean
}
