package es.ulpgc.pamn.dominio.course.progress

// Puerto (patrón Strategy): con lo que la sincronización habla con el almacén del progreso.
// El usuario va por parámetro (lo pone quien sincroniza, que ya tiene la sesión).
// Hoy lo implementa InMemoryProgressStore; la versión Room (parte C) tiene que cumplir lo mismo.
interface ProgressSyncStore {

    // Lo que falta por subir del usuario: cada inscripción, módulo, pausa y recordatorio pendientes,
    // y sus preferencias de recordatorios si están pendientes.
    // - Un módulo, una pausa o un recordatorio pendientes van dentro de su inscripción aunque esa
    //   inscripción ya estuviera subida (el contrato no admite nada suelto; reenviarla es inofensivo:
    //   el servidor fusiona).
    // - En cada inscripción solo van los módulos pendientes, no todos los dominados.
    // - La pausa, el recordatorio y las preferencias de recordatorios van solo si están pendientes;
    //   si no, null («sin cambio que subir»). Puede haber `reminderSettings` pendiente con
    //   `enrollments` vacío.
    // - Un usuario sin nada guardado no tiene nada pendiente (snapshot vacío).
    suspend fun pending(userId: String): ProgressSnapshot

    // Tras un 200: sent es lo que se envió y remote, todo el progreso del usuario en el servidor.
    // Room debe hacerlo en UNA sola transacción, con estas dos partes:
    // 1. Todo lo de sent sale de la cola, por clave (courseId; courseId + moduleId), nunca por fecha
    //    (el servidor redondea a microsegundos). También lo que el servidor omitió (skipped): sale de
    //    la cola y se conserva en el móvil. Lo que sent tenga y el móvil no, se ignora.
    //    La pausa, el recordatorio y las preferencias de recordatorios (D2/D3) salen de la cola solo
    //    si sent los llevaba y su fecha de edición local sigue siendo la enviada: lo editado mientras
    //    la petición viajaba sigue pendiente.
    // 2. remote se fusiona: unión; en lo que ya estaba, gana la fecha más antigua y su marca de
    //    pendiente no cambia; lo nuevo no queda pendiente. Nunca se borra nada local.
    //    La pausa, el recordatorio y las preferencias de recordatorios se fusionan con LWW
    //    (mergePause / mergeReminder / mergeReminderSettings, null pierde): si gana el remoto,
    //    sobrescribe el local y deja de estar pendiente; si no, no se toca nada.
    // Lo inscrito o dominado mientras la petición viajaba no está en sent: sigue pendiente.
    // Aplicarlo dos veces con lo mismo deja el mismo estado. Quien escucha mastered o enrolled
    // se entera de lo que llega del servidor.
    suspend fun settle(userId: String, sent: ProgressSnapshot, remote: ProgressSnapshot)
}
