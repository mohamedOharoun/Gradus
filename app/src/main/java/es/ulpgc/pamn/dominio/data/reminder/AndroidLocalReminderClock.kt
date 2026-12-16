package es.ulpgc.pamn.dominio.data.reminder

import es.ulpgc.pamn.dominio.course.reminder.LocalReminderClock
import es.ulpgc.pamn.dominio.course.reminder.ReminderTime
import java.time.ZoneId
import kotlin.time.Instant
import kotlin.time.toJavaInstant
import kotlin.time.toKotlinInstant

// Adapter: implementa el puerto LocalReminderClock de sharedLogic con java.time (recordatorios.md, D4).
//
// La zona entra como función y se lee en cada llamada, no al construir: si el móvil cambia de zona,
// el siguiente cálculo ya usa la nueva (y los tests pueden cambiarla).
//
// Suma días de calendario (no 24 horas) y después pone la hora local. Con los cambios de hora,
// java.time decide así:
// - si esa hora no existe ese día (el reloj salta), se adelanta lo que salte el reloj;
// - si existe dos veces (el reloj retrocede), vale la primera.
class AndroidLocalReminderClock(
    private val zone: () -> ZoneId = ZoneId::systemDefault,
) : LocalReminderClock {

    override fun dueAt(from: Instant, days: Int, time: ReminderTime): Instant {
        val zone = zone()
        val day = from.toJavaInstant().atZone(zone).toLocalDate().plusDays(days.toLong())
        return day.atTime(time.hour, time.minute).atZone(zone).toInstant().toKotlinInstant()
    }
}
