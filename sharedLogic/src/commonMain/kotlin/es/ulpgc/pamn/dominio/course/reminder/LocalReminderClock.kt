package es.ulpgc.pamn.dominio.course.reminder

import kotlin.time.Instant

// Puerto: convierte «dentro de N días a tal hora» en un instante usando la zona horaria del
// móvil, que commonMain no conoce (recordatorios.md, D4). En la app lo implementa
// AndroidLocalReminderClock con java.time.
// Debe ser pura para unos mismos datos: se llama dentro del `change` de ReminderStore.update.
fun interface LocalReminderClock {

    // El día local de `from` más `days`, a la hora `time` local. Con days = 0, el mismo día a
    // otra hora (puede quedar antes que `from`).
    fun dueAt(from: Instant, days: Int, time: ReminderTime): Instant
}
