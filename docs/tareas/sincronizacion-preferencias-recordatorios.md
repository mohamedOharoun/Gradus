# Sincronización de algoritmo y hora preferida de recordatorios por cuenta (alcance 3b)

Rama: `dev/reminders-settings-sync` (desde `develop` en `041eafb`, tras integrar `3a` / `dev/reminders-sync`). Módulos: `backend/` (Java 25 + PostgreSQL), `sharedLogic/` (KMP, Kotlin puro) y `app/` (Room v6 + Ajustes).

Estado: **Pasos 1 (backend), 2 (`sharedLogic/`), 3 (`app/`) y 4 (cierre) revisados y aprobados (2026-12-21); pendiente en manos de los estudiantes: pasar la guía E2E manual y hacer el merge a `develop`.**

Referencias: [`sincronizacion-recordatorios.md`](sincronizacion-recordatorios.md) (base `3a` cerrada), [`recordatorios.md`](recordatorios.md), [`../arquitectura-progreso.md`](../arquitectura-progreso.md), [`../../backend/docs/api-progreso.md`](../../backend/docs/api-progreso.md) y [`../analisis-valoraciones-y-deuda.md`](../analisis-valoraciones-y-deuda.md) (II.3.7).

---

## Relevo

*Se **reescribe** al cerrar cada paso; nunca se acumula (máx. ~10 líneas).*

- **Estado (2026-12-21):** los **4 pasos** de `3b` están revisados y aprobados en `dev/reminders-settings-sync`.
- **Conteos finales:** `backend/` `mvn -o test` **1736** (0 fallos); `sharedLogic/` `:testAndroidHostTest` **2362** (0 fallos) + `:compileKotlinIosSimulatorArm64` OK (tests en iOS no comprobados); `app/` JVM **1368** (0 fallos, lint 0 errores); instrumentados (`emulator-5556`, API 29) **1043** (0 fallos tras `33d894f`).
- **Documentación y deudas:** actualizados `arquitectura-progreso.md`, `especificacion.md`, guía E2E en `sincronizacion-recordatorios.md` y `analisis-valoraciones-y-deuda.md` (`II.3.7` cerrada; deudas abiertas: **`II.2.4`** comas en tests antiguos de `sharedLogic` sin comprobar en iOS y **`II.3.9`** `watchForUser` en `app/.../data/session/SessionFlow.kt`).
- **Pendiente (estudiantes):** aplicar `011` en la BD de desarrollo (`./gradus.sh db`/`up`), **pasar la guía E2E manual** (aún sin ejecutar) y **hacer el merge a `develop`**.

---

## Acuerdos de flujo y selección de modelos

- **Ciclo estricto por paso (`AGENTS.md` §2):** el Orquestador genera el prompt del **Implementador** → el Implementador entrega una **propuesta breve** sin editar código → el usuario y el Orquestador la revisan y aprueban → el Implementador aplica el cambio y pasa tests filtrados → el Orquestador genera el prompt del **Revisor** → el Revisor audita el diff real.
- **TDD obligatorio en lógica pura (`backend/` y `sharedLogic/`):** rojo → verde → refactor. En `sharedLogic` (`kotlin.test`), nombres de tests **sin comas `,` ni paréntesis `()`** (compatibilidad iOS).
- **Casillas y Relevo:** el Implementador anota su entrega en «Progreso» como **«pendiente de revisión»** (sin marcar `[x]`); el Revisor marca `[x]` al aprobar y reescribe «Relevo» y «Siguiente paso».
- **Permisos especiales (`AGENTS.md` §9):** nunca hacer commits, push ni cambios de rama; pedir OK explícito antes de borrar/mover/renombrar ficheros o tocar Gradle, `AndroidManifest.xml`, `Color.kt` o `Theme.kt`.
- **Tests filtrados por paso, cierre agrupado:**
  - Paso 1 (`backend/`): `mvn test -Dtest=<Clases>` en `1a`, `mvn test` completo + verificación PostgreSQL desechable al cerrar Paso 1.
  - Paso 2 (`sharedLogic/`): `./gradlew :sharedLogic:testAndroidHostTest :sharedLogic:compileKotlinIosSimulatorArm64`.
  - Paso 3 (`app/`): `:app:testDebugUnitTest --tests "<paquete>" :app:compileDebugAndroidTestKotlin :app:lintDebug` + `adb shell am instrument` dirigido (no `connectedDebugAndroidTest`, nunca `--rerun` en pasos intermedios).
  - Paso 4: batería completa en los 3 módulos + iOS + emulador.
- **Asignación de modelos (elegir siempre el mínimo que garantice calidad máxima):**
  - **`Gemini Helium`** (`Low` / `Medium`): cambios mecánicos, documentación de cierre (Paso 4) y revisiones estructurales simples.
  - **`Gemini 4 Neon`** (`Low` / `Medium` / `High`): implementación estándar de SQL, dominio, DTOs/Ktor, Room v6, `SettingsViewModel` y tests, y revisiones directas.
  - **`Sonnet 5.5`** (`Medium` / `High`): revisiones exigentes (LWW, ediciones en vuelo en `settle`, aislamiento entre cuentas en `SettingsViewModel` / `watchForUser`, `MIGRATION_5_6`, SQLite 3.22).
  - **`Opus 5.5`** (`Medium` / `High`): solo bajo excepción (bugs sutiles de concurrencia o rebotes complejos).

---

## Objetivo

Completar la sincronización de recordatorios (`3b`) convirtiendo el **algoritmo de repaso** y la **hora preferida** en preferencias **por cuenta** sincronizadas mediante `POST /api/progress/sync`, de modo que sobrevivan a `pm clear`, se compartan entre dispositivos y no se mezclen entre dos cuentas en el mismo móvil.

## Alcance

- **Backend (`backend/`):** migración `011_create_user_reminder_settings.sql` + check SQL, contrato `api-progreso.md`, modelos y fusión LWW en `domain/progress/`, lectura/escritura atómica en `JdbcEnrollmentRepository` / `InMemoryEnrollmentRepository` y `SyncRequestJson` / `SyncResponse`.
- **Lógica compartida (`sharedLogic/`):** `ReminderSettings`, `ReminderSettingsStore` (puerto por usuario + implementación en memoria), retirada de `reminderAlgorithm` y `reminderTime` de `AppSettings` y `SettingsStore`, `ProgressSnapshot.reminderSettings`, LWW + ediciones en vuelo en `UserProgressSync`, `ProgressDtos`/`Mappers`/`HttpProgressGateway`, caso de uso `ChangeReminderAlgorithm` y adaptación de `ChangeReminderTime`, `ToggleCourseReminder` y `RecordCoursePractice`.
- **App (`app/`):** `ProgressDatabase` v5 → v6 (`MIGRATION_5_6`: tabla `user_reminder_settings` + `6.json`), `RoomReminderSettingsStore`, `ProgressDao` / `ProgressSettle` atómicos, retirada de claves viejas en `SharedPreferencesSettingsStore`, borrado al eliminar cuenta en `UserRemindersCleaner`, cableado en `ProgressModule`/`ReminderModule` y adaptación de `SettingsViewModel` / `SettingsDestination`.
- **Cierre:** baterías completas en los 3 módulos + iOS + emulador, guía E2E ampliada y cierre definitivo de `II.3.7`.

## Fuera de alcance

- Retrocompatibilidad con APKs viejos o migración de las antiguas claves de `SharedPreferences` a Room (app académica no comercial; sin código legacy).
- Sincronización de tema oscuro, idioma o etiquetas preferidas (siguen siendo del dispositivo).
- Deudas técnicas ajenas (`II.3.1`, `II.2.1`, `II.1.4`, `II.2.3`, `II.3.8`) o dependencias nuevas.

---

## Decisiones acordadas (2026-12-20)

- **D1. Tabla propia `user_reminder_settings` en PostgreSQL (`011`) y campo raíz en `POST /api/progress/sync`:**
  - `user_reminder_settings`: `user_id UUID PRIMARY KEY REFERENCES users (id) ON DELETE CASCADE`, `algorithm VARCHAR(16) NOT NULL CHECK (algorithm IN ('SM2', 'LEITNER', 'FSRS'))`, `hour SMALLINT NOT NULL CHECK (hour BETWEEN 0 AND 23)`, `minute SMALLINT NOT NULL CHECK (minute BETWEEN 0 AND 59)`, `updated_at TIMESTAMPTZ NOT NULL`. No toca la tabla `users` ni `JdbcUserRepository`.
  - En la raíz de petición y respuesta de `POST /api/progress/sync`, junto a `enrollments`, va siempre la clave obligatoria **`reminderSettings`**: `null` (nunca modificada o sin cambio pendiente al subir) o `{ "algorithm": "SM2"|"LEITNER"|"FSRS", "hour": 0..23, "minute": 0..59, "updatedAt": "<ISO-8601 UTC>" }`.
  - Clave ausente, tipo equivocado o valor fuera de rango → `400 MALFORMED_BODY`.
- **D2. Validación, fechas futuras y fusión LWW:**
  - `reminderSettings.updatedAt` se recorta a `clock.instant()` del servidor si viene en el futuro y se trunca a microsegundos (igual que `pause.updatedAt` y `reminder.updatedAt`).
  - **LWW determinista e idempotente:** `null` pierde contra cualquier `ReminderSettings`. Entre dos, gana `updatedAt` mayor (`>`). En empate exacto de `updatedAt`, desempate determinista conmutativo por clave natural (`(algorithm.name, hour, minute)` tomando el mayor lexicográfico/numérico).
  - **Ediciones en vuelo en `settle`:** igual que `3a`, solo se limpia `pending = 0` si el `updatedAt` local coincide con el enviado en `sent.reminderSettings.updatedAt`; al fusionar `remote`, si `remote` gana LWW sobrescribe y deja `pending = 0`, y si gana local conserva valor y `pending`.
- **D3. Puerto segregado `ReminderSettingsStore` por cuenta en `ProgressDatabase` v6 (ISP):**
  - `SettingsStore` / `AppSettings` / `SharedPreferencesSettingsStore` quedan **solo** con `darkMode` y `preferredTags` (del dispositivo).
  - `ReminderSettings(val algorithm: ReminderAlgorithm = ReminderAlgorithm.DEFAULT, val time: ReminderTime = ReminderTime.DEFAULT, val updatedAt: Instant? = null)` vive tras el puerto `ReminderSettingsStore` (`settings(): Flow<ReminderSettings>`, escritura de algoritmo y hora fijando `updatedAt`). Sin sesión emite `ReminderSettings.DEFAULT` (`watchForUser`).
  - En Room (`ProgressDatabase` v5 → v6, `MIGRATION_5_6` = `CREATE TABLE IF NOT EXISTS user_reminder_settings (...)` + `6.json`), tabla `user_reminder_settings` (`user_id` PK, `algorithm`, `hour`, `minute`, `updated_at`, `pending`). Sin `ON CONFLICT DO UPDATE` manual (SQLite 3.22 / Android 10).
  - `ProgressDao.pending` incluye `reminderSettings` si `pending = 1`, y `ProgressDao.settle` fusiona `enrollments` + `mastered_modules` + `course_reminders` + `user_reminder_settings` en **una única transacción atómica**.
  - `UserRemindersCleaner` (`ClearUserReminders`) borra también la fila de `user_reminder_settings` del usuario al eliminar su cuenta.
- **D4. Casos de uso y Ajustes (`SettingsViewModel`):**
  - Nuevo caso de uso `ChangeReminderAlgorithm(settingsStore, progressSync, clock)` que guarda el algoritmo con `updatedAt = clock.now().truncateToMicros()` y dispara `progressSync.requestSync()` si cambió.
  - `ChangeReminderTime` lee/escribe en `ReminderSettingsStore`, mueve los recordatorios no vencidos con `updatedAt = now`, reprograma alarma y pide `progressSync.requestSync()` **siempre que cambie la hora** (aunque no haya cursos con recordatorios activos).
  - `ToggleCourseReminder` y `RecordCoursePractice` leen el algoritmo/hora actuales desde `ReminderSettingsStore`.
  - `SettingsViewModel` recibe `ReminderSettingsStore`, `ChangeReminderAlgorithm` y `ChangeReminderTime` (y observa `reminderSettings.settings()`).
  - `ProgressSyncWorker` ya llama a `syncReminderSchedule.sync()` tras `Synced` (hecho en `3a`); al bajar `reminderSettings` nuevo de otro móvil, las fechas de los cursos ya llegan actualizadas por `3a`.
- **D5. Higiene `II.3.3`:** todo el cableado nuevo vive dentro de `ProgressModule` y `ReminderModule`, añadiendo en `AppContainer.kt` únicamente los accesos mínimos imprescindibles (`reminderSettingsStore`, `changeReminderAlgorithm`).

---

## Mapa de ficheros (verificado)

- **`backend/`:**
  - Nuevo `db/init/011_create_user_reminder_settings.sql` · nuevo `db/checks/011_reminder_settings_check.sql` · `docs/api-progreso.md`.
  - `domain/progress/`: `ProgressValidation.java`, `ProgressMerge.java`, `ValidatedProgress.java`, `ReminderRules.java` + nuevos `ReminderSettings.java`, `ReminderSettingsDraft.java`.
  - `application/progress/`: `EnrollmentRepository.java`, `SyncProgress.java`, `SyncResult.java`.
  - `infrastructure/persistence/`: `JdbcEnrollmentRepository.java`, `EnrollmentRows.java`, `CourseReminderSql.java`.
  - `web/progress/`: `SyncRequestJson.java`, `SyncResponse.java`, `ProgressController.java`, `ProgressRequestReader.java`, `JsonField.java`.
- **`sharedLogic/src/commonMain/kotlin/es/ulpgc/pamn/dominio/`:**
  - `settings/`: `AppSettings.kt`, `SettingsStore.kt` (retirar `reminderAlgorithm` y `reminderTime`).
  - `course/reminder/`: nuevos `ReminderSettings.kt`, `ReminderSettingsStore.kt`, `ChangeReminderAlgorithm.kt` + `ChangeReminderTime.kt`, `ToggleCourseReminder.kt`, `RecordCoursePractice.kt`, `TruncateToMicros.kt`.
  - `course/progress/`: `ProgressSnapshot.kt`, `UserProgress.kt`, `UserProgressSync.kt`, `InMemoryProgressStore.kt`, `ProgressSyncStore.kt`, `FakeProgressGateway.kt`.
  - `course/progress/http/`: `ProgressDtos.kt`, `ProgressDtoMappers.kt`, `HttpProgressGateway.kt`.
- **`app/src/main/java/es/ulpgc/pamn/dominio/`:**
  - `data/SharedPreferencesSettingsStore.kt` (retirar claves de recordatorios).
  - `data/progress/`: `ProgressDatabase.kt` (v5 → v6), `ProgressDao.kt`, `ProgressRows.kt`, `ProgressSettle.kt`, `RoomProgressStore.kt`, `ProgressModule.kt` · `app/schemas/.../ProgressDatabase/6.json`.
  - `data/reminder/`: nuevos `UserReminderSettingsEntity.kt`, `UserReminderSettingsDao.kt`, `RoomReminderSettingsStore.kt` + `ReminderModule.kt`, `UserRemindersCleaner.kt`.
  - `data/AppContainer.kt`.
  - `ui/screens/settings/SettingsViewModel.kt` · `ui/navigation/SettingsDestination.kt`.
- **Tests clave afectados:** `SharedPreferencesSettingsStoreTest`, `SettingsViewModelTest`, `SettingsViewModelRemindersTest`, `ProgressDatabaseMigrationTest`, `RoomProgressSyncTest`, `RoomSettleInFlightTest`, `ReminderModuleTest`, `UserRemindersCleanerTest`, `AppContainerTest`, `RoomCourseCopyStoreTest` (comprueba versión de DB!).

---

## Plan de tareas (4 pasos)

- [x] **Paso 1 — Backend (`backend/`): SQL `011`, contrato, dominio LWW, JDBC y capa web.** *(Divisible en `1a` SQL+contrato+dominio y `1b` JDBC+web si supera ~150 líneas.)*
  - Crear `011_create_user_reminder_settings.sql` + `011_reminder_settings_check.sql` y actualizar `backend/docs/api-progreso.md` (D1–D2).
  - Añadir `ReminderSettings` / `ReminderSettingsDraft`, validación (algoritmo válido, `hour 0..23`, `minute 0..59`, `updatedAt` recortado a `now` y truncado a microsegundos) y LWW determinista/idempotente en `ProgressMerge` y `SyncProgress`.
  - Ampliar `EnrollmentRepository` (`JdbcEnrollmentRepository` e `InMemoryEnrollmentRepository`), `SyncRequestJson` (exige `reminderSettings` presente como `null` u objeto, `400 MALFORMED_BODY` si falta o es inválido) y `SyncResponse`.
  - Verificar `011` y `011_reminder_settings_check.sql` (y `ON DELETE CASCADE` al borrar usuario) en PostgreSQL 18 desechable.
  - **Tests mínimos (JUnit):** validación de algoritmo/hora/minuto/fecha futura, LWW (nuevo gana, viejo pierde, `null` pierde, empate exacto conmutativo/idempotente), `SyncRequestJson` clave ausente/inválida → 400, round-trip completo en `ProgressController` / `SyncProgress` (incluido sync con `enrollments: []` y solo `reminderSettings`).
  - **Aceptación:** `cd backend && mvn test` completo en verde + verificación SQL en PostgreSQL 18.

- [x] **Paso 2 — Lógica compartida (`sharedLogic/`, KMP + TDD + iOS).**
  - Crear `ReminderSettings`, `ReminderSettingsStore` (con doble en memoria integrado o coordinado con `InMemoryProgressStore`), y limpiar `reminderAlgorithm`/`reminderTime` de `AppSettings` y `SettingsStore`.
  - Ampliar `ProgressSnapshot` con `reminderSettings: ReminderSettings? = null`, implementar LWW + protección de ediciones en vuelo (D2) en `UserProgressSync` y ampliar `ProgressDtos` (`reminderSettings` siempre escrito como `null` u objeto), `ProgressDtoMappers`, `HttpProgressGateway` (`MockEngine`) y `FakeProgressGateway`.
  - Crear `ChangeReminderAlgorithm` y actualizar `ChangeReminderTime` (pide sync **siempre** que cambie la hora, aunque no haya cursos), `ToggleCourseReminder` y `RecordCoursePractice` para usar `ReminderSettingsStore`.
  - **Tests mínimos (`kotlin.test`, sin comas ni paréntesis):** LWW de `ReminderSettings` y empates, edición en vuelo protegida en `settle`, `pending()` con `enrollments = []` y solo `reminderSettings` pendiente, serialización/deserialización `null` y objeto, `ChangeReminderAlgorithm` (cambia y pide sync / mismo valor no hace nada), `ChangeReminderTime` pide sync con 0 cursos.
  - **Aceptación:** `./gradlew :sharedLogic:testAndroidHostTest :sharedLogic:compileKotlinIosSimulatorArm64` en verde sin avisos nuevos.

- [x] **Paso 3 — App Android (`app/`): Room v6 (`MIGRATION_5_6`), módulos y Ajustes.** *(Divisible en `3a` Room/módulos y `3b` `SettingsViewModel`/`SettingsDestination` si supera ~150 líneas.)*
  - Subir `ProgressDatabase` v5 → **v6** (`MIGRATION_5_6`: `CREATE TABLE IF NOT EXISTS user_reminder_settings`, `6.json`, actualizar `RoomCourseCopyStoreTest` si fija la versión), crear `UserReminderSettingsEntity` / `UserReminderSettingsDao` / `RoomReminderSettingsStore` (sin `ON CONFLICT DO UPDATE` manual por SQLite 3.22).
  - Integrar `user_reminder_settings` en `ProgressDao.pendingRows` y `ProgressDao.settle` / `ProgressSettle` en una sola transacción atómica, limpiar `SharedPreferencesSettingsStore`, borrar la fila en `UserRemindersCleaner`, cablear en `ProgressModule`/`ReminderModule`/`AppContainer` (D5) y adaptar `SettingsViewModel` + `SettingsDestination`.
  - **Tests mínimos:** JVM (`SharedPreferencesSettingsStoreTest`, `SettingsViewModelTest`, `SettingsViewModelRemindersTest`, mappers) + instrumentados (`adb shell am instrument` sobre `ProgressDatabaseMigrationTest` v5→v6, `RoomSettleInFlightTest` / `RoomProgressSyncTest` con `reminderSettings`, aislamiento entre usuarios, `UserRemindersCleanerTest`, `ReminderModuleTest`, `AppContainerTest`, `ScreenSettingsTest`).
  - **Aceptación:** `:app:testDebugUnitTest :app:compileDebugAndroidTestKotlin :app:lintDebug` y pase instrumentado de `data.progress`, `data.reminder`, `data.course`, `AppContainerTest` y `ui.screens.settings` en verde.

- [x] **Paso 4 — Cierre: batería completa, guía E2E y documentación.**
  - Batería completa:
    - `cd backend && mvn test`
    - `./gradlew :sharedLogic:testAndroidHostTest :sharedLogic:compileKotlinIosSimulatorArm64`
    - `./gradlew :app:testDebugUnitTest :app:lintDebug`
    - Pase instrumentado en emulador con `adb shell am instrument` de `data.progress`, `data.reminder`, `data.course`, `AppContainerTest` y `ui.screens.settings`.
  - Actualizar guía E2E (verificar que algoritmo y hora preferida sobreviven a `pm clear` y se aíslan al cambiar de cuenta en el mismo móvil).
  - Actualizar [`../arquitectura-progreso.md`](../arquitectura-progreso.md) (`ProgressDatabase` v6, `user_reminder_settings`), [`../especificacion.md`](../especificacion.md) (§4.7, §5 Ajustes y §8) y [`../analisis-valoraciones-y-deuda.md`](../analisis-valoraciones-y-deuda.md) (marcar **II.3.7** completamente resuelta).

---

## Progreso

- **2026-12-20:** Documento de tarea creado en `dev/reminders-settings-sync` (`041eafb`). Alcance `3b` y decisiones D1–D5 cerrados; sin código modificado todavía.
- **2026-12-20 · Paso 1 (1a+1b) — revisado y aprobado (2026-12-20):**
  - Creado enum `domain/progress/ReminderAlgorithm` (`SM2`, `LEITNER`, `FSRS`) con `fromName(String)`, ya que no existía ningún enum de algoritmo en `backend/`.
  - `ReminderRules.java` sin modificar: `ReminderSettings.from` reutiliza directamente `ReminderRules.rule(...)` y `ProgressValidation.pastDate(...)`.
  - Separado el SQL y mapeo en `infrastructure/persistence/UserReminderSettingsSql` (Data Mapper, espejo de `CourseReminderSql`): `INSERT … ON CONFLICT DO NOTHING` + `SELECT … FOR UPDATE` + fusión LWW en `ProgressMerge.mergeReminderSettings` + `UPDATE` solo si gana el entrante, dentro de la misma transacción `inTransaction` (y lectura atómica en `inSnapshot` vía `EnrollmentRepository.ProgressSnapshot`).
  - Ampliado `web/progress/ParsedRequest.Parsed` para transportar `Optional<ReminderSettingsDraft>`; `SyncRequestJson` exige `reminderSettings` en la raíz (Tolerant Reader en campos extra e `IsoInstants::parse` para `updatedAt`, igual que `pause`/`reminder`).
  - Adaptados los fixtures de tests web/aplicación al nuevo contrato sin retrocompatibilidad v1.0 (`"reminderSettings": null`) sin debilitar aserciones.
  - Revisión: sin bloqueantes; `mvn test` 1736 tests en verde. Opcionales abiertos: ninguno.
  - Verificados `001`–`011` (con `011` repetida) y `011_reminder_settings_check.sql` en contenedor desechable `postgres:18` (CHECK y `ON DELETE CASCADE` OK).
- **2026-12-20 · Paso 2 (2a+2b+2c) — revisado y aprobado (2026-12-20):** tras corregir el bloqueante (`pending` se limpiaba por igualdad; ahora solo si `remoteWins`, con 8 tests nuevos). Opcional abierto: nombres de test con comas en ficheros ajenos al diff, deuda para el Paso 4.
  - Comprobado antes de crear ficheros que no existía ningún tipo `ReminderSettings` en `sharedLogic/src`; `settings/ReminderSettingsTest` solo probaba los campos antiguos de `AppSettings` y se ha adaptado al puerto `ReminderSettingsStore`.
  - `mergeReminderSettings` (función pura LWW en `course/reminder/ReminderSettings.kt`) normaliza `updatedAt` con `truncateToMicros()` preservando identidad de referencia en empate total; `null` en `updatedAt` pierde contra cualquier instante.
  - `ReminderSettingsStore` (`setAlgorithm`/`setTime` devolviendo `Boolean`) implementado en `InMemoryProgressStore` dentro de `UserProgress`; `unenroll` conserva la entrada del usuario cuando queda sin cursos pero tiene `reminderSettings`.
  - Política del mapper igual que `pause`/`reminder` en `3a`: en lectura (`decodeSyncResponse`), `algorithm` desconocido, `hour`/`minute` fuera de rango, `updatedAt` inválido o clave ausente lanzan `IllegalArgumentException` que se captura devolviendo `null` (`HttpProgressGateway` → `SyncOutcome.ServerFailure`); en escritura (`encodeSyncRequest`), `requireNotNull(updatedAt)` impide serializar preferencias sin marca temporal.
  - Verificación: `./gradlew -q :sharedLogic:testAndroidHostTest :sharedLogic:compileKotlinIosSimulatorArm64` en verde (2354 tests, 0 fallos, 0 omitidos, compilación iOS Simulator Arm64 OK); `app/` sin tocar (rotura esperada hasta el Paso 3).
  - Arreglo tras revisión: añadida `remoteWins(local, remote)` pública en `ReminderSettings.kt` (reutilizada por `mergeReminderSettings` y `withRemoteReminderSettings`) para no limpiar `pending` cuando un local sin truncar gana o empata; +8 tests (2362 en verde, 0 fallos).
- **2026-12-20 · Paso 3 (3a+3b) — revisado y aprobado (2026-12-20)** (sin bloqueantes; opcionales resueltos):
  - `UserReminderSettingsEntity` guarda `updated_at INTEGER NOT NULL` (`InstantConverter`), truncado a microsegundos con `truncateToMicros()` de `sharedLogic`.
  - `watchForUser` (`SessionFlow.kt`) lee `sessions.current()` solo al empezar a colectar y no reacciona a cambios de sesión posteriores; por eso `SettingsViewModel` mantiene `activeUserId: MutableStateFlow<String?>` (actualizado en `init`, `onResume` y `onLogOut`) para reiniciar `reminderSettings.settings()` con `flatMapLatest` y combinarlo con `SettingsStore` usando `SharingStarted.Eagerly` (igual que `StartViewModel`).
  - `CourseReminderDao.deleteAllReminderDataForUser` borra en una única `@Transaction` tanto `course_reminders` como `user_reminder_settings` del usuario; `SharedPreferencesSettingsStore` ignora las claves viejas sin migrarlas ni borrarlas.
  - Verificación: `:app:testDebugUnitTest` (1368 tests, 0 fallos), `:app:compileDebugAndroidTestKotlin` y `:app:lintDebug` (0 avisos nuevos) OK; instrumentados en `emulator-5554`: 360 tests de paquetes (`data.progress`, `data.reminder`, `data.course`, `ui.screens.settings`) + 40 tests (`AppContainerTest`, `SharedPreferencesSettingsStoreTest`) = 400 tests, 0 fallos.
  - Arreglo previo al commit (2026-12-21): `truncateToMicros` pasa a pública en `sharedLogic`, se elimina la copia de `UserReminderSettingsEntity.kt` y se completa el comentario del orden de fusión en `ProgressDao.settle` incluyendo `user_reminder_settings`.
- **2026-12-21 · Paso 4 — revisado y aprobado (2026-12-21):**
  - Batería completa ejecutada (sin tocar código ni tests):
    - `backend/`: `mvn -o test` → **1736** pasan, 0 fallan, 0 omitidos.
    - `sharedLogic/`: `:sharedLogic:testAndroidHostTest :sharedLogic:compileKotlinIosSimulatorArm64` → **2362** pasan, 0 fallan, 0 omitidos; compilación iOS OK (solo código principal; los tests en iOS **no se han comprobado**).
    - `app/` (JVM): `:app:testDebugUnitTest :app:lintDebug` → **1368** pasan, 0 fallan, 0 omitidos; lint: 0 errores, 67 *Warning*, 2 *Hint*.
    - `app/` (instrumentados, primer pase en `emulator-5556`, **API 29** / SQLite 3.22, pantalla **1440×3040**, densidad **560**, 669,3 s): **1041 pasan y 2 fallan** (1043 ejecutados). Todos los paquetes de la rama (`data.progress`, `data.reminder`, `data.course`, `AppContainerTest`, `SharedPreferencesSettingsStoreTest`, `ScreenSettingsTest`, `ui.screens.settings`) pasan.
    - Fallos del primer pase (de los propios tests, no de producción: redondeo de 1 px y scroll insuficiente), arreglados en un commit `test:` aparte (`33d894f`):
      1. `SingleChoiceRowTest#all_the_options_have_the_same_width` — `AssertionError: anchos distintos: [462, 461, 461]`.
      2. `ScreenMyCoursesTest#published_card_ratings_in_english` — `AssertionError: Assert failed: The component with Text + InputText + EditableText contains 'No ratings' (ignoreCase: false) is not displayed!`.
    - `app/` (instrumentados, pase repetido por el Revisor tras `33d894f` en `emulator-5556`, **API 29**, 682,7 s): **1043 pasan, 0 fallan**.
  - Documentación actualizada: [`../arquitectura-progreso.md`](../arquitectura-progreso.md) (`ProgressDatabase` v6, `MIGRATION_5_6`, `user_reminder_settings`, `reminderSettings`, LWW como unidad y `remoteWins`), [`../especificacion.md`](../especificacion.md) (§4.4, §4.7, §5 Mis cursos y Ajustes, §8), [`../analisis-valoraciones-y-deuda.md`](../analisis-valoraciones-y-deuda.md) (`II.3.7` cerrada, nuevas `II.2.4` y `II.3.9`; `II.3.1` intacta) y guía E2E unificada en [`sincronizacion-recordatorios.md`](sincronizacion-recordatorios.md#guía-de-prueba-manual-e2e).
  - Pendiente manual de los estudiantes: aplicar `011` en la BD de desarrollo con `./gradus.sh db`/`up`, ejecutar los 5 casos de la guía E2E y hacer el merge a `develop`.

## Siguiente paso

En manos de los estudiantes: aplicar `011` en la BD de desarrollo (`./gradus.sh db`/`up`), **pasar la guía E2E manual** ([`sincronizacion-recordatorios.md`](sincronizacion-recordatorios.md#guía-de-prueba-manual-e2e), aún sin ejecutar) y **hacer el merge de `dev/reminders-settings-sync` a `develop`**.
