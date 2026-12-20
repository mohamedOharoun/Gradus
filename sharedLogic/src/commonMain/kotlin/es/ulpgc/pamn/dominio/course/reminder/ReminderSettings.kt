package es.ulpgc.pamn.dominio.course.reminder

import kotlin.time.Instant

// Preferencias de recordatorios por cuenta (algoritmo y hora preferida) que viajan en el sync
// del progreso (sincronizacion-preferencias-recordatorios.md, D1-D3). Value Object inmutable.
// `updatedAt == null` representa los valores por defecto aún sin modificar ni sincronizar.
data class ReminderSettings(
    val algorithm: ReminderAlgorithm = ReminderAlgorithm.DEFAULT,
    val time: ReminderTime = ReminderTime.DEFAULT,
    val updatedAt: Instant? = null,
) {
    companion object {
        val DEFAULT = ReminderSettings()
    }
}

// Indica si `remote` gana la fusión LWW frente a `local` (y por tanto debe sobrescribirlo y
// limpiar `pending`). Reutilizada por UserProgressSync y por ProgressSettle en Room (Paso 3).
// - `remote == null` nunca gana;
// - `local == null` pierde contra cualquier `remote`;
// - compara `updatedAt` truncado a microsegundos (`null` pierde contra cualquier instante),
//   desempatando por `algorithm.name` (SM2 > LEITNER > FSRS), `hour` y `minute`;
// - en empate total devuelve false (se conserva `local`).
fun remoteWins(local: ReminderSettings?, remote: ReminderSettings?): Boolean =
    remote != null && (
        local == null || compareReminderSettings(
            local.withTruncatedUpdatedAt(),
            remote.withTruncatedUpdatedAt(),
        ) < 0
    )

// Fusión LWW determinista, conmutativa e idempotente (idéntica al servidor, D2), coherente con
// `remoteWins`: devuelve el ganador con `updatedAt` truncado a microsegundos.
fun mergeReminderSettings(
    existing: ReminderSettings?,
    incoming: ReminderSettings?,
): ReminderSettings? =
    if (remoteWins(existing, incoming)) incoming?.withTruncatedUpdatedAt()
    else existing?.withTruncatedUpdatedAt()

private fun compareReminderSettings(a: ReminderSettings, b: ReminderSettings): Int {
    val atOrder = compareNullableInstant(a.updatedAt, b.updatedAt)
    if (atOrder != 0) return atOrder
    val algoOrder = a.algorithm.name.compareTo(b.algorithm.name)
    if (algoOrder != 0) return algoOrder
    val hourOrder = a.time.hour.compareTo(b.time.hour)
    if (hourOrder != 0) return hourOrder
    return a.time.minute.compareTo(b.time.minute)
}

private fun compareNullableInstant(a: Instant?, b: Instant?): Int = when {
    a == b -> 0
    a == null -> -1
    b == null -> 1
    else -> a.compareTo(b)
}

private fun ReminderSettings.withTruncatedUpdatedAt(): ReminderSettings {
    val at = updatedAt ?: return this
    val truncated = at.truncateToMicros()
    return if (truncated == at) this else copy(updatedAt = truncated)
}
