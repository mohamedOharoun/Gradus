# Sincronización de recordatorios y pausa de cursos (alcance 3a)

Rama: `dev/reminders-sync` (desde `develop` en `c47f00c`, tras integrar `dev/reminders-ux`). Módulos: `backend/` (Java 25 + PostgreSQL), `sharedLogic/` (KMP, Kotlin puro) y `app/` (Room v5 + WorkManager).

Estado: **cerrada — Pasos 1–6 revisados y aprobados (Bloques A, B y C y cierre)** (2026-12-20).

Referencias: [`recordatorios.md`](recordatorios.md) (algoritmos, modelo y deuda de sincronización), [`../arquitectura-progreso.md`](../arquitectura-progreso.md), [`../../backend/docs/api-progreso.md`](../../backend/docs/api-progreso.md) y [`../analisis-valoraciones-y-deuda.md`](../analisis-valoraciones-y-deuda.md) (II.3.3 y II.3.7).

---

## Relevo

*Se **reescribe** al cerrar cada paso; nunca se acumula (máx. ~10 líneas).*

- **Tarea `3a` cerrada (2026-12-20)** en `dev/reminders-sync`, commits `998cf96`–`6555898` más el cierre documental del Paso 6: la pausa y los recordatorios por curso se sincronizan en `POST /api/progress/sync` con LWW.
- **Decisiones vigentes:**
  - Room guarda cada `Instant` en nanosegundos (sin pérdida); el servidor trunca a microsegundos y `settle` evita el «ping-pong».
  - Si `syncReminderSchedule.sync()` falla tras `Synced`, el trabajo queda `FAILED` sin reintento y sin perder datos; la alarma queda desactualizada hasta el siguiente `sync()`.
- **Pendiente del usuario:** ejecutar la «Guía de prueba manual E2E» y fusionar la rama en `main`.
- **Ampliación futura (`3b`):** migración `011` en `users`, `reminderSettings` en el sync y preferencias por cuenta (algoritmo y hora preferida).

---

## Acuerdos de flujo y selección de modelos

- **Ciclo estricto por paso (`AGENTS.md` §2):** el Orquestador genera el prompt del **Implementador** → el Implementador entrega una **propuesta breve** sin editar código → el usuario y el Orquestador la revisan y aprueban → el Implementador aplica el cambio y pasa tests filtrados → el Orquestador genera el prompt del **Revisor** → el Revisor audita el diff real.
- **TDD obligatorio en lógica pura (`backend/` y `sharedLogic/`):** rojo → verde → refactor. En `sharedLogic` (`kotlin.test`), nombres de tests **sin comas `,` ni paréntesis `()`** (compatibilidad iOS).
- **Casillas y Relevo:** el Implementador anota su entrega en «Progreso» como **«pendiente de revisión»** (sin marcar `[x]`); el Revisor marca `[x]` al aprobar y reescribe «Relevo» y «Siguiente paso».
- **Permisos especiales (`AGENTS.md` §9):** nunca hacer commits, push ni cambios de rama; pedir OK explícito antes de borrar/mover/renombrar ficheros o tocar Gradle, `AndroidManifest.xml`, `Color.kt` o `Theme.kt`.
- **Tests filtrados por paso, cierre agrupado:**
  - Bloque A (`backend/`): `mvn test -Dtest=<Clases>` en Paso 1; `mvn test` completo + verificación en PostgreSQL desechable en Paso 2.
  - Bloque B (`sharedLogic/`): `./gradlew :sharedLogic:testAndroidHostTest --tests "es.ulpgc.pamn.dominio.course.*"` en Paso 3; `:sharedLogic:testAndroidHostTest :sharedLogic:compileKotlinIosSimulatorArm64` en Paso 4.
  - Bloque C (`app/`): `:app:testDebugUnitTest --tests "es.ulpgc.pamn.dominio.data.*" :app:compileDebugAndroidTestKotlin :app:lintDebug` + `adb shell am instrument` dirigido (no `connectedDebugAndroidTest`, nunca `--rerun` en pasos intermedios). Batería total en Paso 6.
- **Asignación de modelos (elegir siempre el mínimo que garantice calidad máxima):**
  - **`Gemini Helium`** (`Low` / `Medium`): cambios mecánicos, documentación de cierre (Paso 6) y revisiones estructurales simples.
  - **`Gemini 4 Neon`** (`Low` / `Medium` / `High`): implementación estándar de SQL/DTOs/mappers/repositorios/DAOs/tests y revisiones directas.
  - **`Sonnet 5.5`** (`Medium` / `High`): diseño/revisión de reglas LWW, migraciones (`010` y `MIGRATION_4_5`), transacciones atómicas de `settle` (ediciones en vuelo) y revisiones exigentes en los 3 módulos.
  - **`Opus 5.5`** (`Medium` / `High`): solo bajo excepción (bugs sutiles de concurrencia/LWW o rebotes complejos).

---

## Objetivo

Sincronizar entre dispositivos (y recuperar tras un `pm clear` o cambio de móvil) el **estado de pausa** y los **recordatorios de cada curso** (activado/desactivado, próxima fecha y memoria SM-2/Leitner/FSRS), integrándolos de forma limpia en `POST /api/progress/sync` y `WorkManager`, dejando abierta una ampliación sencilla a `3b` (algoritmo y hora preferida por cuenta).

## Alcance

- **Bloque A (`backend/`):** migración SQL `010_add_enrollment_pause_and_reminders.sql` (necesaria para `migrate.sh` en Render/Neon), contrato único en `backend/docs/api-progreso.md`, modelos y reglas de validación/fusión LWW en `domain/progress/`, persistencia atómica en `JdbcEnrollmentRepository` / `InMemoryEnrollmentRepository` y serialización/deserialización en `web/progress/`.
- **Bloque B (`sharedLogic/`):** `EnrollmentPause`, `updatedAt` en `CourseReminder`, `EnrollmentSnapshot` ampliado, fusión LWW pura + protección de ediciones en vuelo en `UserProgressSync` y dobles en memoria, DTOs/mappers/Ktor en `course/progress/http/` y casos de uso actualizando `updatedAt` y disparando sync.
- **Bloque C (`app/`):** `ProgressDatabase` v4 → v5 con `MIGRATION_4_5` minimalista (4 `ALTER TABLE` + `5.json`, sin *backfill* v4), DAOs compatibles con SQLite 3.22 / Android 10, `settle` atómico en una sola transacción, `ProgressSyncWorker` reprogramando la alarma (`SyncReminderSchedule.sync()`) tras `Synced` y disparos de `progressSync.requestSync()` desde `ReminderModule`.
- **Cierre:** baterías completas en los 3 módulos + iOS + emulador, guía de prueba manual E2E (`pm clear`) y actualización de documentación.

## Fuera de alcance

- **Retrocompatibilidad con APKs o datos locales viejos (decisión del usuario, 2026-12-20):** app académica no comercial; nada de ramas de código, payloads opcionales legacy ni *backfill* de v4 por compatibilidad hacia atrás.
- **Alcance `3b`:** sincronizar algoritmo de repaso y hora preferida por cuenta (extensible luego añadiendo migración `011` en `users`, `reminderSettings` en `POST /api/progress/sync` y preferencias por cuenta).
- **Deudas técnicas ajenas:** unificar `GradusDatabase` con `ProgressDatabase` (`II.3.1`), mover `account/http/` a `dominio/http/` (`II.2.1`), `II.1.4`, `II.2.3`, `II.3.8`, Testcontainers/JDBC IT (`II.1.3` nivel 2) o refactorizar módulos ajenos en `AppContainer`.
- **Dependencias nuevas** en `gradle/libs.versions.toml` o `backend/pom.xml`.

---

## Decisiones acordadas (2026-12-20)

- **D1. Contrato único en `POST /api/progress/sync` (una sola ruta, una sola transacción):**
  - Pausa y recordatorio cuelgan de `enrollments` por clave ajena `(user_id, course_id) ON DELETE CASCADE` en PostgreSQL y Room. Viajar dentro de cada entrada de `enrollments[]` garantiza el orden `enrollments → mastered_modules → course_reminders` en **una única transacción atómica** en backend y en Room (`settle`). `DELETE /api/progress/enrollments/{courseId}` ya borra el recordatorio automáticamente por cascada.
  - **Todas las claves son obligatorias** en cada elemento de `enrollments[]` (petición y respuesta), igual que `mastered`:
    - `pause`: `null` (sin pausa o sin cambio de pausa que subir) o `{ "paused": true|false, "updatedAt": "<ISO-8601 UTC>" }`.
    - `reminder`: `null` (sin recordatorio o sin cambio de recordatorio que subir) o `{ "enabled": true|false, "nextDueAt": "...", "lastReviewedAt": "..."|null, "repetitions": Int, "lapses": Int, "intervalDays": Int, "easeFactor": Double, "leitnerBox": Int, "fsrsStability": Double|null, "fsrsDifficulty": Double|null, "updatedAt": "..." }`.
  - Si falta `pause` o `reminder` en la petición o su tipo/invariante es inválido → `400 MALFORMED_BODY` (sin ramas legacy para clientes v1.0).
- **D2. Validación de invariantes y regla crítica de fechas futuras:**
  - Invariantes del recordatorio (espejo entre backend, `CHECK` SQL y `sharedLogic`): `repetitions >= 0`, `lapses >= 0`, `intervalDays in 1..36_500`, `easeFactor >= 1.3` (finito), `leitnerBox in 0..4`, `fsrsStability` y `fsrsDifficulty` ambos presentes o ambos `null` (`stability in 0.01..36_500`, `difficulty in 1.0..10.0`, finitos; el máximo de `stability` se añadió en 4c para igualar `FsrsMemory.MAX_STABILITY` de `sharedLogic`).
  - **Regla de fechas futuras:** `enrolledAt`, `masteredAt`, `pause.updatedAt`, `reminder.lastReviewedAt` y `reminder.updatedAt` son hechos pasados y **se recortan a `clock.instant()` del servidor** si llegan en el futuro (y se truncan a microsegundos). **`reminder.nextDueAt` NO se recorta al presente**: es una fecha futura por diseño (solo se trunca a microsegundos y valida año 0001–9999).
- **D3. Fusión determinista LWW (*last-write-wins*) y ediciones en vuelo:**
  - **Pausa:** `null` pierde contra cualquier `EnrollmentPause`. Entre dos `EnrollmentPause`, gana el `updatedAt` mayor (`>`). En empate exacto, gana `paused = existing.paused || incoming.paused` (conmutativo, asociativo e idempotente).
  - **Recordatorio:** `null` pierde contra cualquier `CourseReminder`. Entre dos `CourseReminder`, gana el `updatedAt` mayor (`>`). En empate exacto, gana el de mayor `repetitions + lapses`; si persiste el empate, gana `enabled = true` (o el existente si también coincide).
  - **Ediciones en vuelo (`settle` en Room e `InMemory`):** al sacar `sent` de la cola, solo se pone `pause_pending = 0` / `reminder.pending = 0` si el `updatedAt` local actual coincide con el enviado en `sent` (un cambio local hecho mientras viajaba la petición HTTP queda pendiente para el siguiente sync). Al aplicar `remote`, si `remote` gana la regla LWW sobrescribe el valor local y pone `pending = 0`; si gana el local, no se toca ni el valor ni `pending`.
- **D4. `ProgressDatabase` v4 → v5 minimalista (compatible con Android 10 / SQLite 3.22):**
  - `MIGRATION_4_5` + esquema congelado `5.json`: solo **4 `ALTER TABLE ADD COLUMN`** con `DEFAULT` (sin *backfill* de filas v4 viejas):
    - `enrollments`: `paused_updated_at INTEGER` (nullable) y `pause_pending INTEGER NOT NULL DEFAULT 0`.
    - `course_reminders`: `updated_at INTEGER NOT NULL DEFAULT 0` y `pending INTEGER NOT NULL DEFAULT 0`.
  - **SQLite 3.22 (Android 10, `minSdk 29`):** prohibido escribir SQL manual `INSERT ... ON CONFLICT DO UPDATE` en `ProgressDao` / `CourseReminderDao` (usar `INSERT OR IGNORE` + `UPDATE` condicional dentro de `@Transaction` o `database.withTransaction`).
- **D5. Disparadores de sync, reprogramación de alarmas e higiene `II.3.3`:**
  - Las mutaciones locales (`ToggleCoursePause`, `ToggleCourseReminder`, `RecordCoursePractice`, `ChangeReminderTime`) fijan `updatedAt = clock.now()`, marcan `pending = true` y llaman a un disparador ligero de sincronización inyectado desde `ReminderModule` (la UI no llama a `progressSync.requestSync()`).
  - `ProgressSyncWorker` ejecuta `syncReminderSchedule.sync()` tras `SessionSyncResult.Synced` (inyectable en `ProgressSyncWorker.factory(...)` para tests).
  - Todo el cableado nuevo vive en `ProgressModule` y `ReminderModule` sin añadir propiedades sueltas a `AppContainer.kt` (`II.3.3`).

---

## Mapa de ficheros (verificado)

- **`backend/`:**
  - `db/init/006_create_enrollments.sql` · nuevo `db/init/010_add_enrollment_pause_and_reminders.sql` · nuevo `db/checks/010_reminders_sync_check.sql`.
  - `docs/api-progreso.md`.
  - `domain/progress/`: `Enrollment.java`, `EnrollmentDraft.java`, `MasteredModule.java`, `MasteredModuleDraft.java`, `ProgressValidation.java`, `ProgressMerge.java`, `SkippedEntry.java`, `ValidatedProgress.java`.
  - `application/progress/`: `EnrollmentRepository.java`, `SyncProgress.java`, `SyncResult.java`, `UnenrollCourse.java`.
  - `infrastructure/persistence/`: `JdbcEnrollmentRepository.java`, `EnrollmentRows.java`, `EnrollmentWriteOrder.java`, `Timestamps.java`.
  - `web/progress/`: `ProgressController.java`, `ProgressRequestReader.java`, `SyncRequestJson.java`, `SyncResponse.java`, `IsoInstants.java`.
- **`sharedLogic/src/commonMain/kotlin/es/ulpgc/pamn/dominio/`:**
  - `course/progress/`: `Enrollment.kt`, `ProgressSnapshot.kt`, `ProgressSyncStore.kt`, `UserProgress.kt`, `UserProgressSync.kt`, `InMemoryProgressStore.kt`, `ProgressSync.kt`, `SessionProgressSync.kt`, `ProgressGateway.kt`, `FakeProgressGateway.kt`, `CoursePauseStore.kt`.
  - `course/progress/http/`: `ProgressDtos.kt`, `ProgressDtoMappers.kt`, `HttpProgressGateway.kt`.
  - `course/reminder/`: `CourseReminder.kt`, `ReminderState.kt`, `MemoryState.kt`, `FsrsMemory.kt`, `ReminderStore.kt`, `InMemoryReminderStore.kt`, `ToggleCoursePause.kt`, `ToggleCourseReminder.kt`, `RecordCoursePractice.kt`, `ChangeReminderTime.kt`, `SyncReminderSchedule.kt`.
- **`app/src/main/java/es/ulpgc/pamn/dominio/data/`:**
  - `progress/`: `ProgressDatabase.kt` (v4 → v5), `EnrollmentEntity.kt`, `ProgressDao.kt`, `ProgressRows.kt`, `RoomProgressStore.kt`, `ProgressModule.kt`, `ProgressSyncWorker.kt`.
  - `reminder/`: `CourseReminderEntity.kt`, `CourseReminderDao.kt`, `CourseReminderMapper.kt`, `RoomReminderStore.kt`, `ReminderModule.kt`.
  - `AppContainer.kt` (no engordar) · `app/schemas/.../ProgressDatabase/5.json`.
  - Tests de datos relevantes: `ProgressDatabaseMigrationTest.kt`, `RoomSettlePausedTest.kt`, `RoomProgressSyncTest.kt`, `ProgressSyncWorkerTest.kt`, `ReminderModuleTest.kt`, `AppContainerTest.kt`.

---

## Plan de tareas (6 pasos)

### Bloque A — Backend (`backend/`, Java 25 + PostgreSQL)

- [x] **Paso 1 — SQL `010`, contrato `api-progreso.md` y dominio LWW (TDD).**
  - Crear `010_add_enrollment_pause_and_reminders.sql` (columnas `paused` + `paused_updated_at` en `enrollments`, tabla `course_reminders` con FK `ON DELETE CASCADE` y `CHECK` de D2) + `010_reminders_sync_check.sql`, y actualizar `backend/docs/api-progreso.md` (contrato único con `pause` y `reminder` obligatorios como `null` u objeto, D1–D3).
  - Añadir `EnrollmentPause`, `EnrollmentPauseDraft`, `CourseReminderSnapshot`, `CourseReminderDraft` y ampliar `Enrollment` / `EnrollmentDraft`.
  - Ampliar `ProgressValidation` (invariantes D2; fechas pasadas recortadas a `now`; **`nextDueAt` sin recortar**) y `ProgressMerge` (LWW determinista e idempotente para `pause` y `reminder`, D3); verificar `SyncProgress`.
  - **Tests mínimos (JUnit):** rangos e invariantes de `CourseReminder` (FSRS parcial, `intervalDays`, `easeFactor`, `leitnerBox`, `NaN`/`Infinity`); `nextDueAt` futuro intacto frente a fechas pasadas recortadas; LWW de pausa y recordatorio (nuevo gana, viejo pierde, `null` pierde, empates conmutativos/idempotentes, repetidos en la misma petición) y curso inexistente en `skipped`.
  - **Aceptación:** `mvn test -Dtest="*Progress*Test,*Enrollment*Test,*Reminder*Test"` en verde (compilando también el resto del módulo si se adaptan constructores).

- [x] **Paso 2 — JDBC, repositorio en memoria, capa web y PostgreSQL real.**
  - Ampliar `InMemoryEnrollmentRepository` y `JdbcEnrollmentRepository` + `EnrollmentRows` (`ON CONFLICT` en PostgreSQL aplicando LWW exacto de D3; `findAll` lee inscripciones + módulos + pausa + recordatorio en una instantánea).
  - Ampliar `SyncRequestJson` (exige `pause` y `reminder` presentes como `null` u objeto, `400 MALFORMED_BODY` si faltan o son inválidos) y `SyncResponse`.
  - Probar `010_add_enrollment_pause_and_reminders.sql` y `010_reminders_sync_check.sql` (incluido `ON DELETE CASCADE` al darse de baja) en un PostgreSQL 18 desechable en Docker (con permiso si se levanta contenedor).
  - **Tests mínimos (JUnit):** `SyncRequestJsonTest` / `ProgressControllerTest` / `ProgressEndpointsTest` cubriendo `pause` y `reminder` válidos, `null`, clave ausente → 400, invariante inválido → 400, FSRS presente/ausente, `nextDueAt` futuro, round-trip completo y `DELETE` borrando recordatorio.
  - **Aceptación:** `mvn test` completo en verde + verificación SQL en PostgreSQL 18.

### Bloque B — Lógica compartida (`sharedLogic/`, KMP + TDD)

- [x] **Paso 3 — Modelos, `updatedAt`, fusión LWW y almacenes en memoria (TDD).**
  - Añadir `EnrollmentPause(val paused: Boolean, val updatedAt: Instant)` y `updatedAt: Instant` en `CourseReminder`.
  - Ampliar `EnrollmentSnapshot` con `pause` y `reminder`, implementar fusión LWW + protección de ediciones en vuelo (D3) en `UserProgressSync` y actualizar `InMemoryProgressStore` / `InMemoryReminderStore` (coordinando `pending`/`settle` en memoria).
  - **Tests mínimos (`kotlin.test`, sin comas ni paréntesis):** LWW de pausa y recordatorio (local gana, remoto gana, empates), edición local en vuelo sigue pendiente tras `settle`, baja borra pausa y recordatorio, `pending()` incluye inscripción cuando solo pausa o recordatorio está pendiente.
  - **Aceptación:** `./gradlew :sharedLogic:testAndroidHostTest --tests "es.ulpgc.pamn.dominio.course.*"` en verde.

- [x] **Paso 4 — DTOs, Ktor (`HttpProgressGateway`) y casos de uso de recordatorios (TDD + iOS).**
  - Ampliar `ProgressDtos` (`pause` y `reminder` siempre escritos como `null` u objeto, sin `encodeDefaults` ambiguos), `ProgressDtoMappers`, `HttpProgressGateway` (`MockEngine`) y `FakeProgressGateway`.
  - Actualizar `ToggleCoursePause`, `ToggleCourseReminder`, `RecordCoursePractice` y `ChangeReminderTime` para fijar `updatedAt = clock.now()` y llamar al disparador de sync (D5) solo cuando realmente cambia algo.
  - **Tests mínimos (`kotlin.test`, sin comas ni paréntesis):** serialización/deserialización completa (con/sin pausa, con/sin recordatorio, FSRS presente/ausente, `lastReviewedAt` nulo/presente, `nextDueAt` futuro intacto, cuerpo ilegible → `ServerFailure`) y cada caso de uso actualizando `updatedAt` y disparando sync solo al haber cambio.
  - **Aceptación:** `./gradlew :sharedLogic:testAndroidHostTest :sharedLogic:compileKotlinIosSimulatorArm64` en verde sin avisos nuevos.

### Bloque C — App Android (`app/data/`) y cierre

- [x] **Paso 5 — Room v5 (`MIGRATION_4_5`), `settle` atómico, cableado y `ProgressSyncWorker`.** *(Divisible en `5a` Room y `5b` WorkManager/módulos si el cambio supera ~150 líneas.)*
  - Subir `ProgressDatabase` v4 → **v5** con `MIGRATION_4_5` minimalista (4 `ALTER TABLE`, sin *backfill*, D4) y exportar `5.json`.
  - Actualizar `EnrollmentEntity`, `CourseReminderEntity`, `CourseReminderMapper`, `ProgressDao`, `CourseReminderDao` (sin `ON CONFLICT DO UPDATE` manual por SQLite 3.22 / Android 10), `RoomProgressStore` y `RoomReminderStore` (`pending` y `settle` atómicos en una sola transacción, actualizando `RoomSettlePausedTest` a la nueva semántica LWW).
  - Conectar en `ProgressModule` y `ReminderModule` (sin engordar `AppContainer.kt`, `II.3.3`) los disparadores hacia `progressSync.requestSync()` y la llamada a `syncReminderSchedule.sync()` tras `SessionSyncResult.Synced` en `ProgressSyncWorker` (con su `factory` de test).
  - **Tests mínimos:** JVM de mappers + instrumentados (`adb shell am instrument`) de `ProgressDatabaseMigrationTest` (`v4 → v5`), `RoomSettlePausedTest` / `RoomProgressSyncTest` (LWW, ediciones en vuelo, cascada en baja, aislamiento por usuario), `ProgressSyncWorkerTest` (reprograma alarma solo en `Synced`) y `ReminderModuleTest` / `AppContainerTest`.
  - **Aceptación:** `:app:testDebugUnitTest --tests "es.ulpgc.pamn.dominio.data.*" :app:compileDebugAndroidTestKotlin :app:lintDebug` + pase instrumentado de `data.progress`, `data.reminder`, `data.course` y `AppContainerTest` en verde.

- [x] **Paso 6 — Cierre: batería completa, guía E2E y documentación.**
  - Batería completa:
    - `cd backend && mvn test`
    - `./gradlew :sharedLogic:testAndroidHostTest :sharedLogic:compileKotlinIosSimulatorArm64`
    - `./gradlew :app:testDebugUnitTest :app:lintDebug`
    - Pase instrumentado en emulador con `adb shell am instrument` de `data.progress`, `data.reminder`, `data.course`, `AppContainerTest`, `home`, `course` y `detail`.
  - Redactar guía breve de prueba manual E2E (`pm clear` / segundo móvil contra backend local: comprobar recuperación de pausa, recordatorio, fecha, historial SM-2/Leitner/FSRS y trabajo `course-reminders`).
  - Actualizar [`../arquitectura-progreso.md`](../arquitectura-progreso.md) (`ProgressDatabase` v5, `MIGRATION_4_5`, `pause` y `reminder` en `settle`), [`../especificacion.md`](../especificacion.md) (§4.7 y §8) y [`../analisis-valoraciones-y-deuda.md`](../analisis-valoraciones-y-deuda.md) (actualizar II.3.7 indicando `3a` resuelto).

---

## Progreso

- **2026-12-20:** Documento creado y simplificado a **6 pasos** en `dev/reminders-sync` (`c47f00c`): contrato único sin retrocompatibilidad v1.0 y `MIGRATION_4_5` minimalista. Sin código modificado todavía.
- **2026-12-20 — Paso 1 (1a + 1b): revisado y aprobado.** Migración `010` y su comprobación (sin ejecutar: Paso 2), contrato `api-progreso.md` y dominio: `EnrollmentPause`, `CourseReminderSnapshot` y sus `Draft`, rangos en `ReminderRules`, `ProgressValidation` y `SyncProgress` devuelven `Result<…>`, y fusión LWW en `ProgressMerge`. `mvn test` completo: 1580 en verde (224 con el filtro del paso).
  - **Pendiente para el Paso 2:** quitar de `api-progreso.md` el aviso de «el servidor todavía no lo implementa entero»; leer `pause` y `reminder` en `SyncRequestJson` y `EnrollmentRows` (hoy pasan `Optional.empty()`); añadir ambas claves al mensaje del `400` de cuerpo mal formado; probar por HTTP la rama de fallo del `ProgressController` (ya conectada a `400`, todavía inalcanzable).
- **2026-12-20 — Paso 2 (2a + 2b): revisado y aprobado.** 2a: pausa y recordatorio en `JdbcEnrollmentRepository` (`CourseReminderSql`, *upsert* LWW de D3) y tests del repositorio en memoria. 2b: `SyncRequestJson` + `ReminderRequestJson` exigen `pause` y `reminder` (`JsonField`: ausente, `null` o valor), `SyncResponse` los escribe siempre, tests HTTP de pausa/recordatorio separados en `ProgressControllerReminderTest` (con `ProgressHttpFixture`) y `api-progreso.md` ya no avisa de que falte implementarlos. `mvn test`: 1662 en verde. HTTP se prueba con repositorio en memoria; el recorrido HTTP → PostgreSQL entero va a la guía E2E del Paso 6.
- **2026-12-20 — Paso 2a, verificación en PostgreSQL 18** (contenedor desechable `postgres:18-alpine`; el repositorio JDBC real desde un programa fuera del repo):
  - Migraciones: 001–010 con `db/migrate.sh`, la `010` otra vez y `010_reminders_sync_check.sql` → correcto.
  - Ida y vuelta (con y sin pausa, recordatorio y FSRS; `nextDueAt` futuro; idempotencia; `reminder` vacío sin fila) → 7/7.
  - Pausa LWW (nueva gana, vieja pierde, `null` no borra, empates) → 8/8.
  - Recordatorio LWW (nuevo, viejo, `null` no borra, tres desempates, empate total, enteros enormes) → 11/11.
  - Fechas y módulos (gana la más antigua y la pausa sigue) → 1/1.
  - SQL frente a `ProgressMerge` (parejas al azar con muchos empates) → 2000/2000.
  - Transacción única (un fallo en `course_reminders` no deja la inscripción) → 2/2.
  - Baja en cascada (otro curso y otro usuario intactos; reinscripción limpia) → 4/4.
- **2026-12-20 — Paso 3 (3a + 3b): revisado y aprobado.**
  - 3a: `EnrollmentPause`, `updatedAt` en `CourseReminder`, `EnrollmentSnapshot` con `pause` y `reminder`, y `mergePause` / `mergeReminder` públicas y puras, que reutilizará Room.
  - 3b: `CourseProgress` es la raíz del agregado y guarda `pause`, `pausePending`, `reminder`, `reminderPending` y la consulta derivada `paused`. `pending()` y `settle` siguen D3 (ediciones en vuelo y LWW). `InMemoryProgressStore` también implementa `ReminderStore`. `CoursePauseStore.setPause(courseId, EnrollmentPause)`.
  - `./gradlew :sharedLogic:testAndroidHostTest --tests "es.ulpgc.pamn.dominio.course.*"`: 1813 en verde (59 nuevos).
  - **Provisionales para el Paso 4:** `ProgressDtoMappers` lee `pause = null, reminder = null`; `ToggleCoursePause` usa `Clock.System` por defecto; `RecordCoursePractice` y `ChangeReminderTime` copian el `updatedAt` viejo; `ToggleCourseReminder` solo pone `updatedAt = now` al crear el recordatorio.
- **2026-12-20 — Paso 4 (4a + 4b): revisado y aprobado** (tras añadir `RetryingReminderStore` y un test de reintento de `update` por caso de uso, dejar una sola guarda `newDue == oldDue` en `ChangeReminderTime` y quitar la salida anticipada de `ToggleCoursePause`).
  - 4a: `PauseDto`, `ReminderDto` y `EnrollmentDto` (`pause` y `reminder` sin defaults), `progressJson` con `explicitNulls = true`, mappers bidireccionales DTO ↔ dominio (`nextDueAt` intacto), invariantes D2 centralizados en el dominio (`FsrsMemory.ofNullable`, `easeFactor.isFinite()` en `MemoryState`), tests con `MockEngine` y `FakeProgressGateway`, y ajustes opcionales en `SettleInFlightTest` y `PauseLwwTest`.
  - 4b: `fun interface ProgressSyncTrigger { fun requestSync() }` (en `course/progress/ProgressSyncTrigger.kt`), `internal fun Instant.truncateToMicros()` (en `course/reminder/TruncateToMicros.kt`) y los cuatro casos de uso actualizados (`ToggleCoursePause`, `ToggleCourseReminder`, `RecordCoursePractice`, `ChangeReminderTime`) recibiendo `progressSync: ProgressSyncTrigger` (obligatorio, antes de `clock: Clock = Clock.System`), fijando `updatedAt = clock.now().truncateToMicros()` y disparando sync solo ante cambios reales; resueltos los 4 provisionales del Relevo.
  - `./gradlew :sharedLogic:testAndroidHostTest :sharedLogic:compileKotlinIosSimulatorArm64`: 2319 en verde (46 nuevos: 26 en 4a + 20 en 4b), sin avisos nuevos (solo el previo de `HttpSubmissionGatewayTest.kt:63`).
  - **Para el cableado del Paso 5 (`ReminderModule`):** inyectar `ProgressSyncTrigger { progressSync.requestSync() }` en `ToggleCoursePause`, `ToggleCourseReminder`, `RecordCoursePractice` y `ChangeReminderTime`.
- **2026-12-20 — 4c (backend, hecha por el Orquestador a petición del usuario; revisada y aprobada):** `fsrsStability` acotada a `0.01..36 500` en `ReminderRules`, `CHECK course_reminders_fsrs_stability_range` de la `010` (corregida en sitio: no estaba desplegada) y `010_reminders_sync_check.sql` (36 500,01 rechazado, 36 500 admitido), para igualar `FsrsMemory.MAX_STABILITY` de `sharedLogic` y que una estabilidad guardada en el servidor nunca haga fallar la respuesta entera en el cliente. D2 y `api-progreso.md` (regla 10) actualizados. `mvn test`: 1662 en verde (rojo previo en `fsrsStabilityLimits`); `001`–`010` + `010` repetida + check en PostgreSQL 18 desechable: todo OK.
- **2026-12-20 — Paso 5 (5a + 5b): revisado y aprobado** (tras añadir `RoomReminderCascadeTest`, el test de no-escritura sin cambio en `RoomReminderStoreTest`, actualizar comentarios de `RoomSettlePausedTest` y compartir `store` en `WorkerFixture` con `Scheduled(remoteDue)` en `ProgressSyncWorkerTest`).
  - 5a (Room): `ProgressDatabase` v5 con `MIGRATION_4_5` (4 `ALTER TABLE ADD COLUMN`, sin *backfill*) y `5.json`; pausa y recordatorio con `pending` y fecha de edición; `settle` atómico (`@Transaction` en `ProgressDao`, con `ProgressSettle.kt`) que reutiliza `mergePause` y `mergeReminder` y respeta las ediciones en vuelo con `... AND updated_at = :sentUpdatedAt`; `pending()` y `enrollments()` consistentes (un `@Transaction` y un `combine` de 3 flujos). Un v4 con `paused = 1` queda sin pausa guardada y los recordatorios v4 quedan con `updated_at = 0` y sin pendiente.
  - **Room guarda cada `Instant` en nanosegundos desde 1970 (`Long`, sin pérdida)**; el servidor trunca a microsegundos y los tests de precisión comprueban que no hay «ping-pong».
  - 5b (WorkManager y módulos): `ProgressSyncWorker.factory(sessionSync, syncReminderSchedule)` llama a `syncReminderSchedule.sync()` solo con `Finished(Synced)` y después de que `settle` haya guardado; `ReminderModule` recibe el `ProgressSyncTrigger` (cableado en `AppContainer` con una sola línea, sin propiedades nuevas).
  - JVM `data.*`: 155 en verde. Instrumentados: `data.progress` 217, `data.reminder` 67, `data.course` 8 y `AppContainerTest` 27, todos en verde. Compilación y `lintDebug` sin avisos nuevos.
- **2026-12-20 — Paso 6 (cierre): revisado y aprobado.** Solo documentación; afirmaciones cotejadas con el código (migración, `settle`, *trigger*, *worker*, límites FSRS) y sin credenciales en el diff.
  - **Batería completa:** `backend/` (`mvn test`): **1662**; `sharedLogic/` (`:sharedLogic:testAndroidHostTest` + `:sharedLogic:compileKotlinIosSimulatorArm64`): **2319** (compilación iOS en verde); `app/` JVM (`:app:testDebugUnitTest` + `:app:lintDebug`): **1360** (0 errores de lint); emulador (`adb shell am instrument`, 0 reintentos): `data.progress` **217**, `data.reminder` **67**, `data.course` **8**, `AppContainerTest` **27**, `ui.screens.home` **56**, `ui.screens.course` **19** y `ui.screens.detail` **83** (total instrumentados: **477**).
  - **Prueba HTTP → PostgreSQL 18** (`gradus-pg-sync-test` desechable en `127.0.0.1`, migraciones `001`–`010` con `db/migrate.sh`, backend arrancado con `mvn -q compile exec:java`, limpio al terminar sin tocar `gradus-postgres`):
    1. Registro (`POST /api/users`), login (`POST /api/sessions`) y publicación de curso (`POST /api/courses`): `201`, `201`, `201` (OK).
    2. `POST /api/progress/sync` con `pause` (`paused: true`) y `reminder` (con FSRS y `nextDueAt` futuro en ns): `200`, devuelve ambos campos guardados (OK).
    3. `POST /api/progress/sync` con `pause: null` y `reminder: null`: `200`, devuelve los mismos valores guardados; `psql` confirma filas intactas en `enrollments` y `course_reminders` (OK).
    4. `POST /api/progress/sync` con `pause` y `reminder` de `updatedAt` más viejo: `200`, pierde por LWW y conserva los valores más recientes (OK).
    5. `POST /api/progress/sync` con `easeFactor: 1.2`: `400 MALFORMED_BODY` (OK).
    6. `DELETE /api/progress/enrollments/{courseId}`: `204`; `psql` confirma `enrollments = 0` y `course_reminders = 0` por cascada (OK).
    7. `POST /api/progress/sync` con `pause.updatedAt` y `reminder.updatedAt` en 2035: `200`, vuelven recortados a la hora del servidor (OK).
    8. Comprobación sobre el caso 2: `nextDueAt` futuro (`2027-01-15T19:00:00.987654321Z`) vuelve intacto (sin recortar) y truncado a microsegundos (`2027-01-15T19:00:00.987654Z`) (OK).
  - **Guía E2E y documentación:** añadida sección «Guía de prueba manual E2E» abajo y actualizados `arquitectura-progreso.md`, `especificacion.md`, `analisis-valoraciones-y-deuda.md` y `recordatorios.md`.

---

## Guía de prueba manual E2E

Guía unificada para **`3a` (pausa y recordatorios por curso)** y **`3b` (algoritmo y hora preferida por cuenta)**. Comprueba el recorrido completo en el emulador (y, opcionalmente, un segundo emulador o móvil) contra el backend local sin usar credenciales reales.

### Preparación (base de datos existente y actualización conjunta)
1. **Aviso de compatibilidad:** actualiza **backend y app juntos** (esta rama exige la clave raíz `reminderSettings` en `POST /api/progress/sync`; una app anterior recibe `400`).
2. Si ya tenías la base de datos de desarrollo creada, los scripts de `backend/db/init/` **no** se vuelven a ejecutar solos con el arranque de Docker porque el volumen ya existe. Desde `backend/`, aplica las migraciones pendientes (incluida `011_create_user_reminder_settings.sql`) usando el mismo script que gestiona `schema_migrations`:
   - `./gradus.sh db` (solo PostgreSQL + migraciones pendientes, si arrancas el servidor desde el IDE), o
   - `./gradus.sh up` (PostgreSQL + migraciones pendientes + servidor en `http://localhost:7070` + `adb reverse tcp:7070 tcp:7070`).
   - *Resultado esperado:* la salida muestra `Aplicando 011_create_user_reminder_settings.sql` (o `No hay migraciones pendientes.` si ya se había aplicado) y el servidor escucha en `http://localhost:7070` (si hay dos dispositivos conectados, ejecuta `adb -s <serial> reverse tcp:7070 tcp:7070` en ambos).
3. Para consultar la tabla de preferencias en **solo lectura** durante los casos (sin mostrar credenciales):
   ```bash
   docker exec -i gradus-postgres sh -c \
     'psql -X -U "$POSTGRES_USER" -d "$POSTGRES_DB" -c "SELECT user_id, algorithm, hour, minute, updated_at FROM user_reminder_settings ORDER BY updated_at DESC;"'
   ```
   *(Puedes filtrar por usuario con `WHERE user_id = '<uuid>'` si conoces el ID.)*
4. Instala la variante `debug` en el dispositivo A (`./gradlew :app:installDebug`), abre la app y crea o inicia sesión con una **cuenta de prueba desechable** (cuenta A).
   - *Resultado esperado:* entras en la pantalla **Inicio** con la sesión activa.

### Caso 1 — Recuperación tras `pm clear` (preferencias `3b` + pausa/recordatorios `3a`)
1. En **Ajustes → Recordatorios**, elige un algoritmo distinto al por defecto (p. ej. **FSRS** o **Leitner**) y una hora preferida distinta (p. ej. `20:30`).
   - *Resultado esperado:* Ajustes muestra el algoritmo y la hora elegidos.
2. Inscríbete en dos cursos del catálogo (curso A y curso B):
   - En el **curso A**, activa **«Recordarme este curso»** (concede permiso de notificaciones si aparece), abre el curso y completa una práctica o prueba de dominio de un módulo.
   - En el **curso B**, activa **«Recordarme este curso»** y después pulsa `⋮ → Pausar curso`.
   - *Resultado esperado:* el curso A muestra su próxima fecha (`nextDueAt`) a la hora elegida; el curso B muestra la insignia **«Pausado»**, aparece en **Inicio → Cursos pausados** y **no** aparece en «Recordatorios de hoy».
3. Espera unos segundos con red activa (en **Android Studio › App Inspection › Background Task Inspector** comprueba que `progress-sync` pasó a `SUCCEEDED`; alternativa sin Android Studio: `adb shell dumpsys jobscheduler | grep -A3 es.ulpgc.pamn.dominio`, sabiendo que solo muestra `SystemJobService`).
4. **Antes de borrar los datos locales**, ejecuta la consulta `SELECT` de la Preparación para comprobar que la fila de la cuenta A ya está en `user_reminder_settings` con el algoritmo y la hora elegidos.
   - *Resultado esperado:* aparece la fila de la cuenta A. **Si no aparece, detente y espera a que sincronice: sin esa fila el `pm clear` no prueba nada.**
5. Borra todos los datos locales de la app en el dispositivo A:
   ```bash
   adb shell pm clear es.ulpgc.pamn.dominio
   ```
   - *Resultado esperado:* la app vuelve a la pantalla de **Bienvenida** sin datos locales.
6. Inicia sesión con la misma cuenta A y espera a que termine la sincronización inicial tras el login.
   - *Resultado esperado:*
     - En **Ajustes → Recordatorios** vuelven el **algoritmo** y la **hora preferida** que elegiste (ya no se reinician a `SM-2` / `19:00`).
     - El **curso B** vuelve en **Cursos pausados** con insignia «Pausado», su recordatorio conservado y sin aparecer en «Recordatorios de hoy».
     - El **curso A** vuelve inscrito con su recordatorio activado y la **misma fecha y hora (`nextDueAt`)** exacta que tenía antes de `pm clear` (también visible en «Continúa donde lo dejaste» y en la píldora del camino), y al repetir una práctica continúa desde el historial SM-2/Leitner/FSRS recuperado.
     - En **Background Task Inspector**, el trabajo `course-reminders` aparece en `ENQUEUED` con su hora prevista.

### Caso 2 — Aislamiento entre dos cuentas en el mismo móvil (`3b`)
1. Con la cuenta A ya configurada en el dispositivo (p. ej. **FSRS** y `20:30`), ve a **Ajustes → Cerrar sesión**.
   - *Resultado esperado:* vuelves a **Bienvenida**.
2. Inicia sesión (o regístrate) con una segunda cuenta de prueba desechable (**cuenta B**) que no haya cambiado sus preferencias.
   - *Resultado esperado:* en **Ajustes → Recordatorios**, la cuenta B ve los valores **por defecto** (`SM-2` y `19:00`, o los suyos propios si ya tenía), **nunca** los de la cuenta A.
3. Cambia la cuenta B a otro algoritmo/hora (p. ej. **Leitner** y `08:15`), espera a que sincronice y cierra sesión.
   - *Resultado esperado:* con el `SELECT` de la Preparación ves **dos filas distintas** en `user_reminder_settings` (una por cada cuenta).
4. Vuelve a iniciar sesión con la **cuenta A**.
   - *Resultado esperado:* la cuenta A conserva sus valores (**FSRS** y `20:30`), sin mezclarse con los de B.

### Caso 3 — Edición sin conexión y con 0 cursos (`3b` + `3a`)
1. Inicia sesión con una cuenta de prueba **sin ningún curso inscrito** (o desinscríbete antes de probar).
   - *Resultado esperado:* **Inicio** no muestra cursos inscritos.
2. Activa el **Modo avión** en el dispositivo.
3. En **Ajustes → Recordatorios**, cambia la hora preferida (p. ej. `21:45`).
   - *Resultado esperado:* Ajustes refleja `21:45` al instante aunque no haya conexión ni cursos.
4. Desactiva el **Modo avión** y espera a que WorkManager ejecute `progress-sync`.
   - *Resultado esperado:* el `SELECT` de la Preparación muestra `hour = 21`, `minute = 45` actualizado en el servidor para esa cuenta (no hace falta tener cursos inscritos). *(Para `3a`: también puedes pausar/reanudar un curso en modo avión y confirmar que sube al reconectar.)*

### Caso 4 — Edición simultánea en dos dispositivos (LWW: gana la más reciente)
1. **Requisito previo:** comprueba que los **dos dispositivos** (A y B, con `adb -s <serial> reverse tcp:7070 tcp:7070`) tienen la **hora automática activada** en los ajustes de Android, porque LWW decide con la fecha del dispositivo (`updatedAt`).
2. Inicia sesión con la misma cuenta en A y en B, espera a que ambos sincronicen el mismo estado inicial y pon **ambos en Modo avión**.
   - *Resultado esperado:* los dos parten del mismo algoritmo, hora y estado de cursos.
3. En el dispositivo **A** (en `T₁`), cambia el algoritmo/hora (p. ej. `Leitner` / `18:00`) y, si pruebas también `3a`, pausa el curso A. Espera al menos 2 segundos y, en el dispositivo **B** (en `T₂ > T₁`), cambia el algoritmo/hora a otro valor (p. ej. `FSRS` / `22:15`) y modifica el estado del curso A.
   - *Resultado esperado:* cada dispositivo muestra su cambio local mientras está sin red.
4. Desactiva el Modo avión primero en **B** (espera a que sincronice) y después en **A** (o primero **A** y luego **B**). Si alguno ya estaba abierto, fuerza un nuevo arranque/sync para bajar la última instantánea.
   - *Resultado esperado:* en ambos dispositivos y en el `SELECT` de `user_reminder_settings` prevalece la edición más reciente (`T₂`, la de B), sin que `T₁` sobrescriba a `T₂` ni entren en bucles de sincronización.
   - *Nota (unidad algoritmo + hora):* algoritmo y hora viajan como una sola unidad con un único `updatedAt`. Si A cambia **solo el algoritmo** en `T₁` y B cambia **solo la hora** en `T₂ > T₁`, gana entero el par `(algoritmo, hora)` de B (no se mezclan el algoritmo de A con la hora de B).

### Caso 5 — Eliminar cuenta borra sus preferencias en el servidor (`3b`)
1. **Aviso: esta acción no se puede deshacer.** Usa **únicamente una cuenta de prueba desechable**.
2. Con esa cuenta de prueba iniciada y con sus preferencias cambiadas y sincronizadas, ejecuta el `SELECT` de la Preparación y anota su `user_id`.
   - *Resultado esperado:* existe una fila en `user_reminder_settings` con ese `user_id`.
3. En la app, ve a **Ajustes → Eliminar cuenta** y confirma la eliminación.
   - *Resultado esperado:* la app vuelve a **Bienvenida** sin sesión activa.
4. Repite el `SELECT` de la Preparación (filtrando por el `user_id` anotado).
   - *Resultado esperado:* **0 filas** para ese `user_id` (`ON DELETE CASCADE` al borrar el usuario).

## Siguiente paso

Ninguno dentro de esta tarea. La guía E2E manual y el merge de `dev/reminders-sync` en `main` los hace el usuario; la ampliación `3b` tiene su documento en [`sincronizacion-preferencias-recordatorios.md`](sincronizacion-preferencias-recordatorios.md).
