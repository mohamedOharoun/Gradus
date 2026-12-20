package es.ulpgc.pamn.dominio.course.reminder

import kotlin.time.Instant

// Trunca un instante a microsegundos hacia el pasado (igual que el servidor y PostgreSQL, D2) para
// que las fechas de edición locales y remotas coincidan en la fusión LWW.
// `nanosecondsOfSecond` está siempre en 0..999_999_999 (también antes de 1970).
internal fun Instant.truncateToMicros(): Instant =
    Instant.fromEpochSeconds(epochSeconds, (nanosecondsOfSecond / 1_000) * 1_000)
