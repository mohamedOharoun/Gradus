# Progreso del estudiante — cómo está hecho y cómo se comporta

Documento de **referencia**: describe el estado **actual** (no la historia; esa está en
`docs/tareas/progreso-logica.md` y `progreso-app.md`). Léelo antes de mergear una rama que toque el
progreso o de añadir algo que lo use (p. ej. un tipo de ejercicio nuevo).

Cada paso que cambie una pieza actualiza su sección; el orquestador la revisa junto con el código.
Contrato con el servidor: `backend/docs/api-progreso.md`.

## Mapa de piezas

Puertos, implementaciones, casos de uso y el patrón de diseño de cada uno.

Paquete `course/progress/` (Kotlin puro, sin textos):

| Pieza | Qué es | Patrón |
|---|---|---|
| `StudyAccess` (`Allowed \| NotEnrolled`) | Si se puede estudiar un curso | Jerarquía sellada (tipo suma): el `when` es exhaustivo |
| `studyAccess(enrolled)` | Decide el acceso solo por la inscripción | Función pura |
| `ModuleTap` (`OpenPractice \| Locked(missing) \| NotEnrolled`) y `Course.tapModule(moduleId, mastered, access): ModuleTap?` | Qué pasa al tocar un módulo del camino: combina `StudyAccess` con `ModuleState`. Sin inscripción gana `NotEnrolled` (C-6); `Locked` lleva los prerrequisitos directos que faltan (`missingFor`); `null` si el módulo no existe | Jerarquía sellada (tipo suma) y función pura (extensión) |
| `Enrollment(courseId, enrolledAt)` y `EnrollmentPause(paused, updatedAt)` | Una inscripción con su fecha y el estado de pausa con marca de edición | *Value object* (`data class`) |
| `MasteredModule(moduleId, masteredAt)` | Un módulo dominado y su fecha | *Value object* (`data class`) |
| `EnrollmentStore` | Puerto: `enrolled(courseId): Flow<Boolean>`, `suspend enroll(courseId)` y `suspend unenroll(userId, courseId)` (`userId` explícito, idempotente, sin leer sesión) | *Strategy* (puerto con implementaciones intercambiables) |
| `ProgressStore` | Puerto: `mastered(courseId): Flow<Set<String>>` y `suspend markMastered(courseId, moduleId)` | *Strategy* |
| `ProgressSnapshot(enrollments, reminderSettings)` → `EnrollmentSnapshot(enrollment, mastered, pause, reminder)` | Lo que se envía o se recibe al sincronizar, con la forma del contrato (módulos dominados, pausa y recordatorio dentro de su inscripción, y `reminderSettings` en la raíz). Las listas no tienen orden garantizado; `isEmpty` = nada que subir (`ProgressSync` llama igual, B-10) | *Value object* / DTO de dominio |
| `ProgressSyncStore` | Puerto de la sincronización: `suspend pending(userId)` y `suspend settle(userId, sent, remote)`; el usuario va por parámetro (decisión 11) | *Strategy* |
| `ProgressSyncTrigger` | `fun interface` (`requestSync()`) en `sharedLogic` para que los casos de uso de `course/reminder/` pidan sincronizar sin depender de Android ni WorkManager | *Command* / *Dependency Inversion* |
| `CoursePauseStore` | Puerto: `paused(courseId): Flow<Boolean>`, `pausedCourseIds(): Flow<Set<String>>` y `suspend setPause(courseId, pause: EnrollmentPause)`. Se sincroniza con el servidor por LWW. Lo implementan `InMemoryProgressStore` y `RoomProgressStore` | *Strategy*; *Interface Segregation* |
| `InMemoryProgressStore(sessions, clock)` | Implementa los puertos de progreso, pausa, `ReminderStore` y `ReminderSettingsStore` con un solo `MutableStateFlow`; en la app se usan `RoomProgressStore`, `RoomReminderStore` y `RoomReminderSettingsStore` (queda para tests en `sharedLogic`) | *Interface Segregation* (un objeto, varios puertos pequeños); inyección de dependencias (`SessionStore`, `Clock`) |
| `UserProgress` → `CourseProgress` (`internal`) | El estado de un usuario: `courses: courseId → CourseProgress(enrollment, mastered, enrollmentPending, pendingModules, pause, pausePending, reminder, reminderPending)` y `reminderSettings` (`reminderSettingsPending`), con transformación pura `withoutCourse(courseId)` para la baja | Valor inmutable con transformaciones puras (enfoque funcional) |
| `UserProgress.pending()`, `.settled(sent, remote)`, `mergePause`, `mergeReminder`, `mergeReminderSettings` y `remoteWins` | Las transformaciones puras de la sincronización (`UserProgressSync.kt` y `ReminderSettings.kt`); `mergePause`, `mergeReminder`, `mergeReminderSettings` y `remoteWins` son públicas y puras para reutilizar la misma fusión LWW en Room | Funciones puras (extensión) |
| `SyncResponse(remote, skipped)` | Un 200 de la sincronización en el modelo de la app: todo el progreso remoto (`ProgressSnapshot`) y lo omitido | *Value object* |
| `SkippedProgress` (`WholeEnrollment \| SingleModule`) | Lo que el servidor no guardó, con su `code` como texto. Solo informativo (B-8, B-9) | Jerarquía sellada (tipo suma) |
| `ProgressGateway` | Puerto: `suspend sync(session, pending): SyncOutcome` y `suspend unenroll(session, courseId): UnenrollOutcome`. La `Session` va por parámetro (decisión 11) | *Strategy* |
| `SyncOutcome` (`Synced(SyncResponse) \| SessionExpired \| Unreachable \| ServerFailure`) | Desenlace de la sincronización, sin textos; nunca se lanza una excepción por red o servidor | Jerarquía sellada (tipo suma) |
| `UnenrollOutcome` (`Unenrolled \| SessionExpired \| Unreachable \| ServerFailure`) | Desenlace de la baja en línea (`DELETE`), sin textos; nunca se lanza una excepción por red o servidor | Jerarquía sellada (tipo suma) |
| `ProgressGateways.http(baseUrl)` | La única forma de obtener el gateway real desde fuera de `sharedLogic`. `AppContainer` se lo pasa a `ProgressModule` (C8a) | *Factory method* |
| `FakeProgressGateway(answer, unenrollAnswer)` y `SyncCall(userId, sent)` / `UnenrollCall(userId, courseId)` | Gateway sin red para los tests de `ProgressSync` y `UnenrollFromCourse`: responde lo configurado y recuerda **el id del usuario**, nunca la `Session` (el token no queda guardado). Las lambdas son `suspend` (pueden esperar a un `CompletableDeferred`) y cada llamada se apunta antes de suspender | *Test double* (fake) |
| `ProgressSync(store, gateway)` y `suspend sync(session): SyncOutcome` | Caso de uso de la sincronización: sube lo pendiente del usuario de la sesión, fusiona la respuesta y devuelve el desenlace del gateway tal cual | Caso de uso (*Interactor*) sobre dos puertos inyectados (*Strategy*) |
| `SessionProgressSync(sessions, sync)` y `suspend run(): SessionSyncResult` (11a) | Sincroniza con la sesión **guardada**: sin sesión devuelve `NoSession` sin llamar; si no, `Finished(outcome)` con el desenlace tal cual. Con `SessionExpired` borra la sesión con `clearIfCurrent(session)` (la que se leyó al empezar). Lo ejecuta `ProgressSyncWorker` (13b) | Caso de uso que compone dos puertos |
| `SessionSyncResult` (`NoSession \| Finished(outcome)`) | Qué pasó al sincronizar con la sesión guardada | Jerarquía sellada (tipo suma) |
| `UnenrollFromCourse(sessions, gateway, enrollments)` y `suspend unenroll(courseId): UnenrollResult` | Caso de uso de la baja en línea: sin sesión devuelve `NoSession`; si hay sesión llama una sola vez a `gateway.unenroll(session, courseId)`, con `Unenrolled` borra `(session.account.id, courseId)` en `EnrollmentStore`, con `SessionExpired` llama a `sessions.clearIfCurrent(session)` sin borrar progreso local, y con `Unreachable`/`ServerFailure` no toca nada | Caso de uso (*Interactor*) sobre tres puertos inyectados |
| `UnenrollResult` (`NoSession \| Finished(outcome)`) | Espejo de `SessionSyncResult`: qué pasó al darse de baja con la sesión guardada | Jerarquía sellada (tipo suma) |
| `BackgroundSyncDecision` (`Done \| Retry \| GiveUp`), `MAX_SERVER_FAILURE_ATTEMPTS = 5` y `backgroundSyncDecision(result, attempt)` (13a) | Política de reintento del trabajo en segundo plano (sin acoplar a WorkManager): `NoSession` o `Synced` → `Done`; `Unreachable` → `Retry` siempre; `ServerFailure` → `Retry` en intentos `0..3` y `GiveUp` desde `4` (5.º intento, `runAttemptCount` 0-based); `SessionExpired` → `GiveUp`. `attempt < 0` lanza `IllegalArgumentException` | Jerarquía sellada (tipo suma) y función pura |

Paquete `course/` y `course/http/` (copia local de cursos; Kotlin puro, desde 12a):

| Pieza | Qué es | Patrón |
|---|---|---|
| `encodeCourseVersion(course)` (`course/http/CourseDtoEncoder.kt`) | Inverso de `decodeCourseVersion`: serializa un `Course` al JSON de `GET /api/courses/{id}` (`CourseVersionDto` con `version`/`author`/`publishedAt` si `course.publication != null` + `CourseContentDto` con `formatVersion = 1`). Soporta `Step.Lesson`, `Step.Exercise` y `Step.Photo` (`PhotoDto`), genera ids estables `"o$index"` para opciones y ordena `MultipleChoice.correct`; comparte `internal val courseJson` de `CourseDtoMappers.kt` | *Mapper*, funciones puras |
| `CourseCopyStore` y `InMemoryCourseCopyStore` (`course/`) | Puerto local `save(courseId, json)` (sobrescribe) y `load(courseId): String?`, con implementación en memoria sobre `MutableStateFlow` para tests | *Strategy* (puerto hexagonal) |
| `OfflineCourseGateway(delegate, copies)` (`course/`) | Red primero: en `Found` guarda la copia bajo el `id` pedido y la devuelve; en `Unreachable` carga y decodifica la copia (si falta o es `Malformed`/`UnsupportedFormat` devuelve `Unreachable` sin borrarla). `NotFound`, `UnsupportedFormat`, `ServerFailure` y `search` pasan tal cual sin tocar `copies`; fallos del almacén se propagan | *Decorator* sobre `CourseGateway` |

Paquete `account/` (piezas de la sesión que usa el progreso; Kotlin puro, desde 11a):

| Pieza | Qué es | Patrón |
|---|---|---|
| `SessionStore.clearIfCurrent(session)` | Borra la sesión guardada solo si tiene **el mismo token** (un 401 invalida el token sea cual sea su `expiresAt`); con otra o sin ninguna, nada. El puerto no cambia. **Límite:** lee y borra en dos pasos (el puerto no tiene uno atómico); una sesión guardada justo entre los dos se borraría. Guardar mientras la petición viaja sí está protegido (probado) | Función de extensión |
| `encodeSession(session)` y `decodeSession(text): Session?` (`account/storage/`) | `Session` ↔ JSON para guardarla en disco. Lo ilegible (roto, vacío, no es objeto, falta un campo, `null` o tipo equivocado) da `null` y nunca lanza; el fallo no lleva texto. **El JSON lleva el token en claro**: se cifra en la app (11b) y no se registra nunca. Campos desconocidos, ignorados. Sin campo de versión: un formato viejo da `null` (volver a iniciar sesión) | *Mapper*, funciones puras |
| `StoredSessionDto` y `StoredAccountDto` (`internal`) | El JSON del disco, aparte del de la red (`SessionResponseDto`): si cambia el del servidor, lo guardado sigue leyéndose. El `toString` oculta el token | DTO |

Paquete `course/progress/http/` (`internal`, traduce entre el modelo y el JSON; sin HTTP):

| Pieza | Qué es | Patrón |
|---|---|---|
| `ProgressDtos.kt` (`SyncRequestDto`, `EnrollmentDto`, `MasteredDto`, `PauseDto`, `ReminderDto`, `ReminderSettingsDto`, `SyncResponseDto`, `SkippedDto`) | El JSON de `POST /api/progress/sync`, campo a campo (`reminderSettings` en la raíz, y `pause` y `reminder` en cada inscripción, obligatorios y sin valores por defecto; `explicitNulls = true`) | DTO |
| `encodeSyncRequest(snapshot)` | `ProgressSnapshot` → texto JSON de la petición | *Mapper*, función pura |
| `decodeSyncResponse(body)` | Texto JSON de un 200 → `SyncResponse?` (`null` = no se puede leer o incumple invariantes del recordatorio; no lanza) | *Mapper*, función pura |
| `HttpProgressGateway(client, baseUrl)` | Adaptador Ktor del puerto: `POST /api/progress/sync` y `DELETE /api/progress/enrollments/{courseId}` (`encodeSlash = true`, sin cuerpo) con `Authorization: Bearer`. Solo HTTP: el JSON es de los mappers; las excepciones van por `callServer` | Adaptador (*Adapter*); `callServer` es una función de orden superior |

Paquete `app/.../data/progress/` (Room, solo Android; desde 7a–7c, conectado a `AppContainer` en 7d a través de `ProgressModule`):

| Pieza | Qué es | Patrón |
|---|---|---|
| `EnrollmentEntity` | Tabla `enrollments(user_id, course_id, enrolled_at, pending, paused, paused_updated_at, pause_pending)`, clave primaria `(user_id, course_id)`. Desde v5 guarda la marca de edición (`paused_updated_at`) y si la pausa está pendiente de subir (`pause_pending`) | Entidad de persistencia (fila de tabla) |
| `MasteredModuleEntity` | Tabla `mastered_modules(user_id, course_id, module_id, mastered_at, pending)`, clave primaria `(user_id, course_id, module_id)` y clave foránea `(user_id, course_id)` → `enrollments`. Desde v4 (`MIGRATION_3_4`) la clave foránea lleva `ON DELETE CASCADE`: borrar la inscripción borra sus módulos dominados (y su recordatorio, en `course_reminders`). La clave foránea es el principio de la clave primaria, así que su índice la cubre | Entidad de persistencia |
| `InstantConverter` | `Instant` ↔ `Long` en nanosegundos desde 1970: sin pérdida y conserva el orden (`MIN` = la más antigua). Aunque el servidor trunca a microsegundos, `settle` evita el «ping-pong» (probado en `RoomSettlePrecisionTest`). Rango: 1677-09-21T00:12:43.145224192Z a 2262-04-11T23:47:16.854775807Z; fuera, `IllegalArgumentException` | *Adapter* (*TypeConverter*), funciones puras |
| `ProgressDao` | Insertar y leer (7a); `insert…IfAbsent` (`INSERT OR IGNORE`) y los `Flow` `watchEnrolled` / `watchMasteredIds` (7b); sincronización (`pendingRows` y `settle`, `@Transaction`, nunca `DELETE`, con `ProgressSettle.kt` aplicando `mergePause`, `mergeReminder`, `mergeReminderSettings` y `remoteWins`, y protegiendo ediciones en vuelo); baja y marcado seguro (B4): `deleteEnrollment` (un solo `DELETE`; la cascada hace el resto) y `markMasteredIfEnrolled` (`@Transaction`); pausa: `watchPaused`, `watchPausedCourseIds` y `updatePause` | *DAO* (*Data Access Object*); *Unit of Work* (`@Transaction`) |
| `ProgressRows(enrollments, modules, reminders, reminderSettings)`, `ProgressSnapshot.toRows(userId)` y `ProgressRows.toSnapshot()` | Las filas de las cuatro tablas sincronizadas (`enrollments`, `mastered_modules`, `course_reminders` y `user_reminder_settings`) y su traducción a la forma del contrato. `toRows` pone el usuario y `pending = false`; `toSnapshot` anida cada módulo y recordatorio en su inscripción y deja `reminderSettings` en la raíz | *Mapper*, funciones puras |
| `RoomProgressStore(dao, sessions, clock)` | Implementa **los tres puertos** (`ProgressStore`, `EnrollmentStore` y `ProgressSyncStore`; además, `CoursePauseStore`) con Room, igual que `InMemoryProgressStore` | *Adapter* de los puertos; *Interface Segregation*; inyección de dependencias (`ProgressDao`, `SessionStore`, `Clock`) |
| `ProgressModule(database, sessions, gateway)` | Crea **un** `RoomProgressStore` y lo expone como `progressStore`, `enrollmentStore`, `syncStore` y `coursePauseStore` (entre otros): todos son el mismo objeto. Sobre ese **mismo** objeto construye `sync` (`ProgressSync`), `sessionSync` (`SessionProgressSync`) y `unenroll` (`UnenrollFromCourse`, B4). Recibe la base ya creada (y no el `Context`) para probarlo con una base en memoria | *Facade*; inyección de dependencias |
| `ProgressSyncRequester` | `fun interface` con `requestSync()` (no `suspend`): pedir sincronizar sin esperar al resultado. Es lo que reciben los ViewModels (8b) y se adapta a `ProgressSyncTrigger` en `AppContainer` para `ReminderModule`; en tests basta una lambda | *Command* |
| `ProgressSyncWorker` (`CoroutineWorker`) (13b-1; ampliado en v5) | Ejecuta `sessionSync.run()`, traduce `backgroundSyncDecision(result, runAttemptCount)` a `Result` (`Done` → `success`, `Retry` → `retry`, `GiveUp` → `failure`) y, **solo tras `Finished(Synced)`** (ya confirmado `settle`), ejecuta `syncReminderSchedule.sync()` para reprogramar la alarma `course-reminders`. Constructor público usa `AppContainer.sessionProgressSync` y `AppContainer.reminderSync`; constructor `internal` + `ProgressSyncWorker.factory(sessionSync, syncReminderSchedule)` permiten probarlo sin `AppContainer`. No captura excepciones (si falla el almacén o `syncReminderSchedule.sync()`, el trabajo pasa a `FAILED` sin reintento y sin perder datos ya fusionados; la cancelación se propaga) | *Worker*; *Factory method* (`factory`) |
| `WorkSyncRequester(workManager)` (13b-1) | Implementa `ProgressSyncRequester` encolando trabajo único `"progress-sync"` (`ExistingWorkPolicy.REPLACE`, `NetworkType.CONNECTED`, `BackoffPolicy.EXPONENTIAL` de 30 s) | *Command*; *Adapter* sobre WorkManager |
| `ProgressDatabase` y `create(context, name = DATABASE_NAME)` | Versión **6** (`enrollments` con `paused`, `paused_updated_at` y `pause_pending`, `mastered_modules`, `course_copies`, `course_drafts`, `course_reminders` con `updated_at` y `pending`, y `user_reminder_settings` con `user_id` PK, `algorithm`, `hour`, `minute`, `updated_at` y `pending`), **esquema congelado** (`exportSchema = true`, `app/schemas/es.ulpgc.pamn.dominio.data.progress.ProgressDatabase/6.json`, `MIGRATION_2_3`, `MIGRATION_3_4`, `MIGRATION_4_5` y `MIGRATION_5_6` con `CREATE TABLE IF NOT EXISTS user_reminder_settings`) y sin borrado destructivo. El fichero es `gradus-progress.db`; los tests pasan otro nombre | *Factory method* |

Paquete `app/.../data/course/` (copias locales de cursos en Room; solo Android, desde 12b-1):

| Pieza | Qué es | Patrón |
|---|---|---|
| `CourseCopyEntity` | Tabla `course_copies(course_id, json)`, clave primaria `course_id`. Sin `user_id` ni clave foránea a `enrollments`: las copias son globales al dispositivo | Entidad de persistencia |
| `CourseCopyDao` | `save(copy)` con `@Insert(onConflict = OnConflictStrategy.REPLACE)` (compatible con SQLite 3.22 / `minSdk` 29) y `loadJson(courseId): String?` | *DAO* |
| `RoomCourseCopyStore(dao)` | Implementa `CourseCopyStore` sobre `CourseCopyDao`. En `AppContainer`, `courseGateway` es `CachingCourseGateway(OfflineCourseGateway(http, RoomCourseCopyStore))` | *Adapter* del puerto |
| `CourseCopyRequester` (12b-2) | `fun interface` con `requestCopy(courseId)` (no `suspend`): pide precargar la copia local sin esperar al resultado. Es lo único que recibe `CourseDetailViewModel` | *Command* |
| `CourseCopyLauncher(gateway, scope)` (12b-2) | Implementa `CourseCopyRequester` lanzando `gateway.course(courseId)` en `appScope` (no se cancela al salir de `ScreenCourseDetail`). Precarga oportunista (*best effort*): descarta desenlaces de fallo sin reintentar, relanza siempre `CancellationException` y captura `Exception` (no `Throwable`) para que un fallo de disco no tumbe la app tras inscribirse bien | *Command*; inyección de dependencias |

Paquete `app/.../data/session/` (la sesión guardada cifrada; desde 11b, conectada a `AppContainer` en
11c-1):

| Pieza | Qué es | Patrón |
|---|---|---|
| `SessionCipher` | `encrypt(bytes)` y `decrypt(bytes)`; `decrypt` lanza `GeneralSecurityException` si no se puede descifrar (otra clave, byte cambiado, muy corto o sin clave). Los fallos del sistema (`ProviderException` de Keystore, `IOException` de `KeyStore.load`) salen tal cual | *Strategy* |
| `KeystoreSessionCipher(alias = DEFAULT_ALIAS)` | AES-256-GCM con una clave de Android Keystore (no sale del sistema). Formato: IV de 12 bytes + cifrado + etiqueta de 16. **Solo `encrypt` crea la clave**; buscar o crear va dentro de un cerrojo compartido por todas las instancias (generar con un alias existente sustituye la clave). La clave se busca en cada operación | Implementación de la *Strategy* |
| `EncryptedSessionSerializer(cipher)` | `Serializer<Session?>` de DataStore: `encodeSession` + cifrar al escribir, descifrar + `decodeSession` al leer. «Sin sesión» = fichero vacío. No se puede descifrar o no es una sesión → `CorruptionException` con texto fijo (nunca el token). Una `IOException` del disco **sale tal cual** (no borra una sesión buena) | *Adapter* |
| `DataStoreSessionStore(dataStore)` y `create(context, scope, fileName, cipher)` | Implementa `SessionStore` sin cambiar el puerto; además `session: Flow<Session?>` (cada cambio). Fichero `gradus-session.bin` en `noBackupFilesDir`; `ReplaceFileCorruptionHandler { null }`: fichero roto o clave perdida = sin sesión. **Un solo `DataStore` activo por fichero** (dos lanzan): la app crea uno; los tests cancelan el ámbito antes de abrir otro y usan alias propios, nunca `DEFAULT_ALIAS` | *Adapter* del puerto; *Factory method* |
| `SessionSignOut` y `SessionUpdate` (`Active \| Missing(voluntary)`) | Puerto ligero en `app/` (`fun interface`) para salidas voluntarias («Cerrar sesión» y cuenta eliminada) y tipo suma con el estado de sesión observado por el arranque; mantiene `SessionStore` puro en `sharedLogic` | *Command*; jerarquía sellada (tipo suma) |
| `SessionMonitor(store, sessionFlow)` | Envuelve a `DataStoreSessionStore` exponiendo `SessionStore` (`save`/`clear` dejan `voluntary = false`), `SessionSignOut` (`signOut` marca `voluntary = true` antes de borrar y lo restaura si falla) y `updates: Flow<SessionUpdate>` | *Decorator*; *Interface Segregation* |

En `app/.../ui/navigation/` (el arranque y salida unificada según la sesión guardada; 11c-2, 11c-3 y merge con `dev/joel`):

| Pieza | Qué es | Patrón |
|---|---|---|
| `MainExit` (`ToWelcome \| ToLogin`) y `StartState` (`Loading \| SignedIn \| SignedOut(exit)`) | Qué sabe la app sobre la sesión guardada y a dónde salir si estaba en `Main` (`ToWelcome` tras cierre voluntario/eliminación; `ToLogin` tras 401 o sesión ausente). Sin datos sensibles: el token no puede salir por aquí | Jerarquía sellada (tipo suma) |
| `StartViewModel(sessions: Flow<SessionUpdate>, progressSync: ProgressSyncRequester, retryDelay = 2 s)` | `state: StateFlow<StartState>` (`Eagerly`, empieza en `Loading`). Si el primer estado resuelto tras `Loading` es `SignedIn`, llama a `progressSync.requestSync()` una sola vez (13b-2); en `SignedOut → SignedIn` tras Login o tras un error pasajero de lectura no lo llama (no pisa a `LoginViewModel`). Si leer lanza `IOException` (incluida `CorruptionException`) o `ProviderException`: `SignedOut(MainExit.ToLogin)` sin borrar nada y vuelve a leer cada 2 s (un `Flow` que falla muere). Otro error no se traga. **Consecuencia:** un error pasajero dentro de `Main` lleva a Login aunque la sesión siga guardada | *Observer* (`StateFlow`); `retryWhen` |
| `StartNavigation.kt`: `startRoute()`, `mainExit(inMain)`, `isInMain()`, `NavController.leaveToWelcome()` y `NavController.leaveMain()` | `Loading` → sin ruta (solo el fondo); `SignedIn` → `Route.Main`; `SignedOut` → `Route.Welcome` al arrancar. **Regla sobre el estado, no sobre el cambio:** `SignedOut` dentro de `Main` → `leaveToWelcome()` (`[Welcome]`) si `ToWelcome`, o `leaveMain()` (`[Welcome, Login]`) si `ToLogin`. Vale con la app abierta y al restaurar la pila; con `Loading` no se sale | Funciones puras (extensiones) |
| `GradusNavHost(start, …)` y `MainActivity` | `MainActivity` crea `StartViewModel(AppContainer.sessionUpdates, AppContainer.progressSync)` (`by viewModels`), aplica el tema oscuro reactivo de `settingsStore` y pasa `start` y `progressSync` a `GradusNavHost`. `GradusNavHost` es la **única fuente de navegación** al salir de `Main` (ni Ajustes ni Editar perfil ni Cambiar contraseña navegan por su cuenta); pinta un `Box` con el fondo del tema en `Loading`, fija la ruta inicial **una vez** con el primer estado no `Loading`, y al iniciar sesión `enterHome()` espera a `start == SignedIn` | *State hoisting*; única fuente de verdad (*Single Source of Truth*) |

Tests: `EncryptedSessionSerializerTest` (JVM, con `FakeSessionCipher`); `KeystoreSessionCipherTest`,
`DataStoreSessionStoreTest`, `DataStoreSessionStoreFileTest` y `DataStoreSessionStoreFailureTest`
(instrumentados, con `SessionStoreRule`).

Fallos del sistema al leer la sesión (`ProviderException` de Keystore, `IOException`; DataStore envuelve
esta en otra `IOException` con la original como causa): salen de `current()` y del `Flow`, **no borran**
la sesión y, si son pasajeros, el mismo `DataStore` vuelve a leer y a guardar. Si no pasan, `save` también
lanza (`updateData` lee antes de escribir) y `LoginViewModel` no lo captura: iniciar sesión cerraría la
app. Muy improbable; conocido y aceptado (11c-1).

Las fechas son `kotlin.time.Instant` (estable, sin `@OptIn`), nunca texto. El `Clock` se inyecta
(`Clock.System` por defecto); los tests usan un `FakeClock`.

Cómo está hecho `InMemoryProgressStore`:

- **Estado:** un `MutableStateFlow<Map<String, UserProgress>>`; la clave es `session.account.id`.
- **Lo dominado está anidado en su inscripción** (`CourseProgress.mastered`), como en el contrato.
  El estado «dominados sin inscripción» no se puede representar.
- **Escribir** (`enroll`, `markMastered`): primero se lee la sesión y la hora (`current()` es
  `suspend`, y la lambda de `update` puede repetirse, así que debe ser pura); después, un
  `update` atómico aplica la transformación. Si la lambda lanza, el valor no cambia: no queda nada.
- **Leer** (`mastered`, `enrolled`): un `flow { … }` que lee la sesión **al empezar a escuchar**.
  Sin sesión emite el vacío (`emptySet()` / `false`) y termina. Con `distinctUntilChanged` no avisa
  de cambios en otros cursos.
- **Lo pendiente es estado interno**, no va en `Enrollment` ni en `MasteredModule`:
  `CourseProgress.enrollmentPending` y `CourseProgress.pendingModules` (ids, siempre ⊆
  `mastered.keys`). `enroll` y `markMastered` lo marcan; lo que llega del servidor entra sin marcar.
  En Room son una columna `pending` en la tabla de inscripciones y otra en la de dominados.
- **`unenroll(userId, courseId)`** aplica `withoutCourse(courseId)` con `update` atómico (limpia la
  entrada del mapa si el usuario queda sin cursos). Recibe `userId` explícito y no lee `SessionStore`.
- **`settle`** es `update { … settled(sent, remote) }`: una sola transformación pura, atómica.
  Como cambia el mismo `StateFlow`, quien escucha `mastered` o `enrolled` se entera de lo fusionado.
- `progressOf(userId)` es `internal` y de solo lectura: existe para que los tests vean todo el estado
  con sus fechas (los puertos no las exponen, y `pending` solo enseña lo pendiente). Se mantiene.

Cómo está hecho `RoomProgressStore` (7b, 7c y B4):

- **Estado:** las tablas `enrollments` y `mastered_modules`; cada consulta filtra por
  `user_id = session.account.id` (salvo `pending`, `settle` y `unenroll`, que reciben `userId`
  explícito).
- **Escribir (`enroll`):** se lee la sesión (sin sesión, `IllegalStateException` como en memoria) y
  después se inserta con `INSERT OR IGNORE` y `pending = true`. Si la fila ya existía no se toca: se
  conservan la primera fecha y su `pending`.
- **`markMastered`** llama a `dao.markMasteredIfEnrolled(module)` (`@Transaction`), que comprueba la
  inscripción (`enrollment`) e inserta con `INSERT OR IGNORE` en la **misma transacción**; si devuelve
  `false`, `RoomProgressStore` lanza la `IllegalStateException` del puerto (con el `courseId`, nunca
  el token). La clave foránea queda como segunda capa. Como Room serializa los `@Transaction`, no
  puede entrelazarse con una baja concurrente (decisión B-5).
- **`unenroll(userId, courseId)`** (no lee la sesión: decisión B-2) llama a
  `dao.deleteEnrollment(userId, courseId)`: un solo `DELETE` de la inscripción, y la cascada borra
  sus módulos dominados y su recordatorio. Es
  idempotente, no toca otros cursos, otros usuarios ni `course_copies`, y los `Flow` de Room emiten
  `false` y `emptySet()` al confirmarse la transacción.
- **Leer:** un `flow { … }` que lee la sesión **al empezar a escuchar** y luego emite el `Flow` de Room
  con ese `userId`. Sin sesión emite el vacío y termina sin abrir la consulta. Room vuelve a consultar
  con cualquier cambio en la tabla (otro curso, otro usuario): `distinctUntilChanged` no deja pasar el
  valor repetido.
- **`pending(userId)`** (no lee la sesión: decisión 11) = `dao.pendingRows(userId).toSnapshot()`. Tres
  lecturas en una transacción (todas ven el mismo estado):
  - las inscripciones del usuario con `pending = 1`, `pause_pending = 1`, `EXISTS` algún módulo suyo con
    `pending = 1` **o** `EXISTS` su recordatorio con `pending = 1` (solo se incluye `pause` en la instantánea
    si `pause_pending = 1`);
  - los módulos del usuario con `pending = 1`;
  - los recordatorios del usuario con `pending = 1`;
  - la fila de `user_reminder_settings` del usuario si tiene `pending = 1`.
  Así cada módulo, pausa o recordatorio pendiente viaja dentro de su inscripción aunque la inscripción ya
  estuviera subida, `pause = null` / `reminder = null` indican «sin cambio que subir» y
  `reminderSettings = null` en la raíz indica lo mismo para las preferencias de la cuenta (aunque
  `enrollments` esté vacío).
- **`settle(userId, sent, remote)`** = `dao.settle(sent.toRows(userId), remote.toRows(userId))`, **una sola
  transacción** (`@Transaction` en un método con cuerpo del DAO; sin `room-ktx`, apoyado en `ProgressSettle.kt`),
  en este orden:
  1. por cada inscripción y cada módulo de `sent`, `UPDATE … SET pending = 0 WHERE` su clave (nunca por
     fecha); para cada pausa, recordatorio y `reminderSettings` de `sent`, solo se limpia
     `pause_pending = 0` / `pending = 0` si el `updated_at` local sigue coincidiendo con el enviado
     (`AND updated_at = :sentUpdatedAt`), para proteger ediciones locales hechas mientras viajaba la
     petición HTTP;
  2. por cada inscripción de `remote`, después cada módulo y cada recordatorio (por las claves foráneas),
     `INSERT OR IGNORE` con `pending = 0`, `UPDATE` de fecha mínima (`MIN`) para inscripción y módulos, y
     fusión LWW con `mergePause` / `mergeReminder` para pausa y recordatorio (si gana `remote`, sobrescribe
     y pone `pending = 0`; si gana el local, no toca ni el valor ni `pending`); por último, para
     `remote.reminderSettings`, la misma fusión LWW en `user_reminder_settings` usando `remoteWins(local, remote)`
     (solo sobrescribe y deja `pending = 0` si `remote` gana estrictamente).
  Nunca `DELETE`. Idempotente. Si algo lanza a mitad, se deshace todo. Los `Flow` emiten lo fusionado
  porque Room avisa al terminar la transacción.
- **Sin UPSERT** (`INSERT … ON CONFLICT DO UPDATE`): necesita SQLite 3.24 y Android 10 (`minSdk` 29) trae
  la 3.22. Tampoco `@Upsert` de Room: reescribe la fila entera, `pending` incluido.
- **Tests** (`app/src/androidTest/.../data/progress/`, base en memoria): `RoomEnrollmentTest`,
  `RoomMasteryTest`, `RoomMasteryRequiresEnrollmentTest`, `RoomNoSessionTest`, `RoomProgressPerUserTest`,
  `RoomProgressFlowTest` y `ProgressDaoInsertIfAbsentTest` (7b); `RoomPendingTest`, `RoomSettleQueueTest`,
  `RoomSettleMergeTest`, `RoomSettleFlowTest`, `RoomSettleAtomicityTest` y `RoomProgressSyncTest`
  (`ProgressSync` con Room y `FakeProgressGateway`) (7c); `RoomUnenrollTest`, `RoomUnenrollFlowTest` y
  `ProgressModuleTest` (baja local, `@Transaction` y cableado, B4); soporte en
  `RoomProgressTestSupport.kt` (`RoomProgressRule`, `TestClock`, `listenTo`) y `RoomSyncTestSupport.kt`
  (`snapshot`, `enrollment`, `assertSameSnapshot`, `allRows`). En la JVM, `ProgressRowsTest` (`app/src/test`). El todo o nada se
  prueba con una fecha remota de 2300 en el último módulo: `InstantConverter` lanza al guardarla, a mitad
  de `settle` (quitando el `@Transaction`, esos tests fallan). Los `Flow` se esperan con un `Channel` (`receive()`), sin
  `delay`; «no avisa» se prueba cambiando otra cosa, esperando a un segundo oyente de esa otra cosa
  (barrera) y comprobando que lo siguiente que llega es lo propio.

Cómo está hecho `ProgressSync`:

- Tres pasos y nada más: `sent = store.pending(userId)`, `gateway.sync(session, sent)` y, **solo si es
  `Synced`**, `store.settle(userId, sent, response.remote)`. Devuelve el desenlace con `also`.
- `userId = session.account.id`: la sesión llega por parámetro (decisión 11), no se lee de `SessionStore`.
- Sin `Mutex` ni `NonCancellable` (B-11): lo explican los invariantes de la sincronización.

## Flujo

Inscribirse → estudiar → dominar → sincronizar → (opcional) darse de baja en línea.

1. **Inscribirse:** `EnrollmentStore.enroll(courseId)`. Sin error si ya estaba inscrito (se queda la
   primera fecha). Sin sesión lanza `IllegalStateException`.
2. **Estudiar:** la interfaz lee `enrolled(courseId)` y decide con `studyAccess(enrolled)`.
   `NotEnrolled` → no se ofrece estudiar ni practicar. Funciona sin red: todo sale del almacén local.
3. **Dominar:** `ProgressStore.markMastered(courseId, moduleId)` guarda el módulo con la fecha del
   `Clock`. Dominar dos veces conserva la primera fecha. Sin inscripción o sin sesión lanza
   `IllegalStateException` y no escribe nada.
4. **Sincronizar:** `ProgressSync(store, gateway).sync(session)`, con la sesión actual por parámetro.
   1. `sent = pending(userId)`, con `userId = session.account.id`: cada inscripción pendiente y cada
      módulo pendiente, este dentro de su inscripción aunque ya estuviera subida (el contrato no admite
      módulos sueltos).
   2. `gateway.sync(session, sent)` **siempre**, también con `sent` vacío (B-10: envía
      `{"enrollments":[],"reminderSettings":null}` y así llega lo dominado o cambiado en otro móvil).
      Un solo intento. Mientras viaja, el estudiante puede seguir inscribiéndose, dominando y cambiando
      preferencias.
   3. Tras un 200: `settle(userId, sent, remote)`, en una sola operación:
      - todo lo de `sent` sale de la cola **por clave** (curso; curso + módulo), nunca por fecha. Lo
        omitido por el servidor (`skipped`) también sale y se conserva en el móvil (B-8);
      - `remote` (todo el progreso del usuario en el servidor) se fusiona: unión, gana la fecha más
        antigua, lo nuevo no queda pendiente, nada local se borra.
      Lo hecho mientras la petición viajaba no está en `sent`: sigue pendiente.
   4. Si no hay 200 (`SessionExpired`, `Unreachable`, `ServerFailure`), no se llama a `settle`: el
      almacén no cambia y todo sigue pendiente.
   5. `sync` devuelve el desenlace del gateway tal cual; qué hacer con él lo decide quien llama (ver
      «Cómo extenderlo»).
5. **Darse de baja en línea:** `UnenrollFromCourse(sessions, gateway, enrollments).unenroll(courseId)`.
   1. Lee la sesión guardada; si no hay sesión, devuelve `UnenrollResult.NoSession` sin tocar ni red
      ni almacén.
   2. Llama una sola vez a `gateway.unenroll(session, courseId)` (`DELETE /api/progress/enrollments/{courseId}`).
   3. Solo si responde `204` (`Unenrolled`) llama a `enrollments.unenroll(session.account.id, courseId)`,
      borrando inscripción, módulos dominados, pendientes y recordatorio de ese usuario en ese curso
      (sin tocar otros cursos, otros usuarios, `course_copies` ni notas).
   4. Si responde `401` (`SessionExpired`), llama a `sessions.clearIfCurrent(session)` y **no** borra
      progreso local. Con `Unreachable` o `ServerFailure` no toca ni la sesión ni el almacén.
   5. Devuelve `UnenrollResult.Finished(outcome)`.

## Invariantes

Reglas que nunca se rompen (p. ej. no hay módulo dominado sin inscripción).

- `studyAccess` solo mira la inscripción; no recibe el estado del módulo (B-6). La combinación con
  `ModuleState` ya no es cosa de la interfaz: la hace `Course.tapModule` (C9a), donde «sin
  inscripción» va antes que «bloqueado» (C-6).
- **No existe un módulo dominado sin inscripción.** Lo impone la estructura (`CourseProgress`
  contiene lo dominado) y `UserProgress.masteredIn`, que lanza `IllegalStateException` si el curso
  no está inscrito. El mensaje lleva el `courseId`, nunca el token.
- **Un fallo no deja nada escrito:** en memoria la comprobación va dentro de la lambda de `update`;
  en Room va dentro de `ProgressDao.markMasteredIfEnrolled` (`@Transaction`).
- **El progreso es por usuario** (clave: `account.id`). Cambiar de sesión no mezcla ni pierde datos.
- **Sin sesión:** leer da vacío/`false` y el `Flow` termina; escribir (`enroll`, `markMastered`) lanza
  `IllegalStateException` (fallo de programación, no un caso de usuario). `unenroll(userId, courseId)`
  recibe el usuario explícito y funciona incluso sin sesión activa.
- **La primera fecha se conserva:** inscribirse o dominar otra vez no cambia ninguna fecha. Reinscribirse
  tras darse de baja sí arranca limpio con la nueva fecha y `pending = true`.
- **Baja en línea (servidor primero) y protección contra carreras:** la baja borra primero en el
  servidor (`DELETE`) y solo borra en local tras un `204`. Con `401` cierra sesión con
  `clearIfCurrent(session)` sin borrar progreso local. En local, la baja es un solo `DELETE` de la
  inscripción (`ON DELETE CASCADE` borra módulos dominados y recordatorio), y `markMasteredIfEnrolled` también va
  en `@Transaction`, por lo que Room serializa ambas operaciones y no pueden entrelazarse. La baja no
  borra `course_copies`, notas ni entregas con foto.
- **Un módulo pendiente está dominado:** `pendingModules ⊆ mastered.keys` (los tests lo comprueban
  donde se marca y donde se fusiona).
- **La cola de inscripciones y módulos se vacía por clave, nunca por fecha** (el servidor trunca a
  microsegundos). Para pausa, recordatorio y `reminderSettings` (LWW), `settle` solo limpia `pending` si
  el `updatedAt` local sigue coincidiendo con el enviado (`sent`), para no descartar ediciones hechas en
  vuelo. Al fusionar `remote.reminderSettings`, algoritmo y hora viajan como **una sola unidad**
  (un único `updatedAt`): si un móvil cambia solo el algoritmo y otro solo la hora, gana entera la
  edición más reciente sin mezclar campos. Se compara con `remoteWins(local, remote)`: `null` pierde
  contra cualquier valor, gana el `updatedAt` mayor (`>`) y, en empate exacto, desempata de forma
  determinista y conmutativa por `(algorithm.name, hour, minute)` tomando el mayor; solo si gana `remote`
  se sobrescribe y se deja `pending = 0`. Lo que `sent` tenga y el móvil no, se ignora.
- **La fusión es unión y gana la fecha más antigua**, en los dos sentidos. Nunca borra nada local ni
  cambia la marca de pendiente de lo que ya estaba: lo pendiente que también llega del servidor sigue
  pendiente (reenviarlo es inofensivo).
- **Fechas en el futuro:** si el reloj del móvil va adelantado, su fecha es más tardía que la que el
  servidor recorta a su hora (regla 8). Al fusionar gana la más antigua, así que el móvil se queda con
  la del servidor: los dos acaban con la misma fecha.
- **`settle` es idempotente:** dos veces con lo mismo deja el mismo estado.
- **`ProgressSync` solo llama a `settle` tras `Synced`, y con el `sent` que de verdad envió.** Con
  `SessionExpired`, `Unreachable` o `ServerFailure` el almacén queda igual (cola, fechas y nada nuevo).
- **Un solo intento por `sync`:** ni tras un 401 ni tras un fallo de red. Reintentar es cosa de quien
  llama (parte D).
- **`sync` nunca lanza por la red ni por el servidor** (llega como `SyncOutcome`). Si falla el almacén
  (p. ej. Room), su excepción sí sale; la cancelación también se propaga.
- **Dos `sync` a la vez no pierden ni deshacen nada** (B-11, sin `Mutex`): cada una solo saca de la
  cola **su** `sent`, por clave, y la fusión es unión con la fecha mínima, así que una respuesta antigua
  que llega tarde no borra lo nuevo. El coste es una llamada repetida.
- **Una cancelación antes de `settle` solo provoca un reenvío inofensivo:** `settle` es todo o nada,
  así que todo sigue pendiente; la siguiente `sync` lo reenvía y el servidor lo fusiona (fecha mínima).
- **Quien escucha conserva su usuario:** `mastered` y `enrolled` leen la sesión al empezar; si luego
  entra otro usuario, quien ya escuchaba no se entera de lo suyo. La interfaz debe volver a escuchar
  al cambiar de sesión.
- **Cualquier otra implementación de los puertos** (Room, en la parte C) tiene que cumplir todo lo
  anterior; los comentarios de `ProgressStore` y `EnrollmentStore` lo dicen.

## Recordatorios

- `ReminderStore` es el puerto por curso; `RoomReminderStore` lo implementa sobre `course_reminders`
  (guardando `updated_at` en nanosegundos y `pending = true` en cada mutación local).
- `ReminderSettingsStore` es el puerto **por cuenta** para algoritmo (`SM2`, `LEITNER`, `FSRS`) y hora
  preferida (`ReminderSettings`); `RoomReminderSettingsStore` lo implementa sobre `user_reminder_settings`
  (`user_id` PK, `algorithm`, `hour`, `minute`, `updated_at` truncado a microsegundos y `pending`). El
  tema oscuro y las etiquetas preferidas siguen en `SettingsStore` / `SharedPreferencesSettingsStore`
  (del dispositivo).
- Casos de uso de `course/reminder/`: `ToggleCourseReminder`, `RecordCoursePractice`,
  `ToggleCoursePause`, `ChangeReminderAlgorithm` y `ChangeReminderTime`. Fijan
  `updatedAt = clock.now().truncateToMicros()`, reprograman la alarma (`SyncReminderSchedule`) cuando
  corresponde y, solo cuando cambia el estado, llaman a `ProgressSyncTrigger.requestSync()`: la interfaz
  no llama ni a `sync()` ni a `progressSync.requestSync()`. `ChangeReminderTime` pide sincronizar
  **siempre** que cambie la hora, aunque no haya cursos con recordatorios activos.
- `ReminderModule` (*Facade*) comparte un solo almacén de recordatorios, el almacén de preferencias por
  cuenta, un solo `SyncReminderSchedule` y recibe el `ProgressSyncTrigger` desde `AppContainer`.
  `UserRemindersCleaner` borra en una misma `@Transaction` las filas de `course_reminders` y
  `user_reminder_settings` del usuario al eliminar su cuenta.
- La alarma es el trabajo único de WorkManager `course-reminders`, y `ProgressSyncWorker` la reprograma
  automáticamente tras cada `SessionSyncResult.Finished(Synced)` para reflejar pausas y recordatorios
  llegados desde otro dispositivo.
- Detalle y decisiones: [`tareas/recordatorios.md`](tareas/recordatorios.md),
  [`tareas/sincronizacion-recordatorios.md`](tareas/sincronizacion-recordatorios.md) y
  [`tareas/sincronizacion-preferencias-recordatorios.md`](tareas/sincronizacion-preferencias-recordatorios.md).

## Contrato ↔ DTO

Cómo pasa cada campo y cada respuesta de `POST /api/progress/sync` al modelo de la app.

Código: `course/progress/http/` (`ProgressDtos.kt` y `ProgressDtoMappers.kt`). Solo traduce; el HTTP, el
estado y los desenlaces son del gateway (`HttpProgressGateway`, mismo paquete).

**Petición** (`encodeSyncRequest`):
- Todos los campos se escriben, también `"reminderSettings":null` en la raíz y `"mastered":[]`,
  `"pause":null` y `"reminder":null` en cada inscripción. Los DTO **no tienen valores por defecto** y el
  `Json` lleva `encodeDefaults = true` y `explicitNulls = true` (el servidor exige todas las claves y
  responde `400 MALFORMED_BODY` si falta alguna).
- Las fechas van con `Instant.toString()`: UTC con `Z`. Con nanosegundos, se escriben todos; el servidor
  **trunca** a microsegundos (y recorta al presente las fechas pasadas, incluida `reminderSettings.updatedAt`,
  pero **no** `reminder.nextDueAt`).
- Lo dominado, la pausa y el recordatorio van dentro de su inscripción; `reminderSettings` va en la raíz
  (la forma de `ProgressSnapshot`).

**Respuesta 200** (`decodeSyncResponse`):

| Contrato | En la app |
|---|---|
| `enrollments[]` (`courseId`, `enrolledAt`, `mastered[]`, `pause`, `reminder`) y `reminderSettings` (`null` u objeto con `algorithm`, `hour`, `minute`, `updatedAt`) | `SyncResponse.remote` (`ProgressSnapshot`); `courseId` tal cual llega |
| Fechas con 0, 3 o 6 decimales (`nextDueAt` futura intacta) | `Instant.parse` las acepta todas |
| `skipped[]` sin `moduleId` **o con `"moduleId": null`** | `SkippedProgress.WholeEnrollment(courseId, code)` |
| `skipped[]` con `moduleId` (también `""` y `" "`) | `SkippedProgress.SingleModule(courseId, moduleId, code)` |
| `code` | Texto: la app no depende de los códigos |
| Campos desconocidos | Se ignoran en todos los niveles |
| Falta un campo obligatorio, vale `null` sin poder, tipo equivocado, fecha o invariante de recordatorio inválido | `null` (no se puede leer) |
| JSON roto, cuerpo vacío o no JSON | `null` |

- Obligatorio es todo salvo `moduleId` en `skipped`. Estricto en `enrollments`; tolerante con lo
  desconocido.
- `"moduleId": null` se lee como la inscripción entera (B-9): `skipped` es solo informativo (B-8) y
  hacer ilegible la respuesta por un campo que nadie usa impediría `settle` y vaciar la cola.
- `decodeSyncResponse` captura `IllegalArgumentException` (de ella heredan `SerializationException` y
  el error de fecha): nunca sale una excepción hacia fuera.
- Quien use el resultado no debe emparejar inscripciones ni módulos por fecha (el servidor trunca a
  microsegundos): se emparejan por clave (`settle`). Para pausa y recordatorio, `settle` compara
  `updatedAt` local contra `sent` (los dos en nanosegundos de Room) y fusiona `remote` con LWW.

**Estados → desenlaces** (`HttpProgressGateway`; mira primero el estado y solo lee el cuerpo en el 200):

| Respuesta o fallo | `SyncOutcome` |
|---|---|
| 200 con cuerpo legible | `Synced(SyncResponse)` |
| 200 con cuerpo ilegible (`decodeSyncResponse` da `null`) | `ServerFailure` |
| 401 (el cuerpo no se lee) | `SessionExpired` |
| 400 `MALFORMED_BODY` (error de la app) | `ServerFailure` |
| 413 en `text/plain` (`Content Too Large`) | `ServerFailure` |
| 5xx y cualquier otro estado (404…) | `ServerFailure` |
| Sin red, servidor apagado o tiempo agotado (`IOException`) | `Unreachable` |
| Otra excepción (no de red) | `ServerFailure` |
| Cancelación de la corrutina | se relanza (no es un fallo) |

- **Petición:** `POST {baseUrl}/api/progress/sync`, cabecera `Authorization: Bearer <token>`, cuerpo
  `TextContent(encodeSyncRequest(pending), ContentType.Application.Json)`. `TextContent` es un cuerpo
  ya hecho: `ContentNegotiation` no lo serializa otra vez. El tipo va sin `charset` y Ktor lo codifica
  en UTF-8 sin BOM, que es lo que pide el contrato (lo comprueban los tests con los bytes reales).
- **El token nunca sale de la cabecera:** no está en ningún `toString` (`Session` lo oculta), ni en
  `SyncOutcome`/`UnenrollOutcome` (no guardan la sesión), ni en lo que recuerda el Fake (`SyncCall` y
  `UnenrollCall` guardan solo el `userId`).
- Un 401 (`SessionExpired`) no se reintenta con la misma sesión; `Unreachable` y `ServerFailure` dejan
  todo pendiente (decisión de `ProgressSync`, tarea 6).

**Baja en línea** (`DELETE {baseUrl}/api/progress/enrollments/{courseId}`):
- `courseId` se codifica como segmento único (`encodeSlash = true`), cabecera `Authorization: Bearer <token>`,
  sin cuerpo de petición, y nunca se lee el cuerpo de la respuesta.
- `204` → `UnenrollOutcome.Unenrolled`; `401` → `UnenrollOutcome.SessionExpired`; cualquier otro código
  (`400`, `404`, `5xx`, `200`…) → `UnenrollOutcome.ServerFailure`; `IOException` → `Unreachable`; otra
  excepción → `ServerFailure`; `CancellationException` se relanza.

## Cómo extenderlo

- **Un tipo de ejercicio nuevo:**
  1. Antes de ofrecerlo, lee `enrolled(courseId)` de `EnrollmentStore` y decide con
     `studyAccess(enrolled)`. Si da `NotEnrolled`, no lo abras (la interfaz pone el mensaje).
  2. Al dominar el módulo, llama a `ProgressStore.markMastered(courseId, moduleId)`.
  3. **No captures** la `IllegalStateException` de `markMastered`: es el invariante y avisa de un fallo
     de programación (se llegó a dominar sin comprobar `studyAccess`). Taparla escondería el fallo.
  4. Nunca escribas lo dominado por otro camino que no sea `markMastered`.
- **Inscribirse y darse de baja desde la ficha (o desde otra pantalla):** `CourseDetailViewModel(courseId,
  gateway, enrollment, progress, progressSync, courseCopy, unenroll, reminderSync, pauses, togglePause)` (en `ui/screens/detail/`, cableado
  en `CourseDetailDestination.kt`) combina `enrollment.enrolled(courseId)` y `progress.mastered(courseId)`
  con `combine`, pide sincronizar y precargar la copia local tras terminar `enroll`, y ejecuta la baja en
  línea mediante `UnenrollFromCourse`. No captures la `IllegalStateException` de `enroll` sin sesión
  (fallo de programación). Si otra pantalla necesitara inscribirse por su cuenta, inyecta los mismos
  puertos (`EnrollmentStore`, `ProgressSyncRequester`, `CourseCopyRequester`) desde `AppContainer`.
- **Otra forma de guardar el progreso (otra base de datos, otro servidor):** implementa
  `ProgressStore` y `EnrollmentStore` cumpliendo los invariantes de arriba (por usuario, nada escrito
  si falla, primera fecha, sin sesión). Para sincronizar, implementa también `ProgressSyncStore`:
  - Guarda lo pendiente como una columna (`pending`) en cada fila de inscripción y de módulo
    dominado, no en los *value objects*. `enroll` y `markMastered` ponen `pending = true` al insertar
    (y no lo tocan si la fila ya existía).
  - `pending(userId)`: las inscripciones con `pending` o con algún módulo `pending`, cada una con solo
    sus módulos `pending`.
  - `settle` en **una sola transacción** (`@Transaction`): poner `pending = false` por clave en lo de
    `sent` (sin mirar fechas; lo que no exista, se ignora), y después, por cada fila de `remote`,
    insertar con `pending = false` si no existe o, si existe, quedarse con la fecha mínima sin tocar
    `pending`. Nunca `DELETE`.
  - Los `Flow` de `mastered` y `enrolled` deben emitir tras `settle` (con Room, al leer de las mismas
    tablas, sale solo).
  - `ProgressSync` no cambia: se le pasa el almacén Room en lugar del de memoria.
- **Sincronizar desde la app (WorkManager, desde 13b):**
  1. `ProgressModule` crea `ProgressSync(store, gateway)` y `SessionProgressSync(sessions, sync)` sobre el
     **mismo** `RoomProgressStore` y el mismo `SessionStore`. `AppContainer` expone `sessionProgressSync`
     (para `ProgressSyncWorker`) y `progressSync: ProgressSyncRequester` (un `WorkSyncRequester` sobre
     `WorkManager.getInstance(requireContext())`).
     **Cómo se pide desde la app:** los ViewModels reciben `ProgressSyncRequester` por constructor (nunca
     `WorkSyncRequester` ni `AppContainer`) y llaman a `requestSync()` (sin `suspend`). `WorkSyncRequester`
     encola el trabajo único `"progress-sync"` (`REPLACE`, `NetworkType.CONNECTED`, `BackoffPolicy.EXPONENTIAL`
     de 30 s), que ejecuta `ProgressSyncWorker` incluso con la app cerrada (deslizada desde Recientes).
     **Los cuatro momentos** (las fábricas de `MainNavGraph` y `MainActivity` → `GradusNavHost` pasan
     `AppContainer.progressSync`):
     - `StartViewModel`: una sola vez al arrancar si el primer estado resuelto tras `Loading` es `SignedIn`
       (nunca en `GradusApplication`, para no sustituir al trabajo que arrancó el proceso; ni en
       `SignedOut → SignedIn` tras Login, para no pisar a `LoginViewModel`).
     - `LoginViewModel`: justo después de `sessionStore.save` de un inicio de sesión correcto (trae lo
       dominado en otros móviles). Con un inicio fallido (credenciales, servidor, formulario no válido) no se pide.
     - `CourseDetailViewModel`: después de que `enroll` termine. Si el botón no actúa (ya inscrito,
       inscribiendo o fuera de `Ready`) no se pide; si `enroll` lanza, tampoco.
     - `ExerciseViewModel`: después de `markMastered`, solo al aprobar la prueba de dominio (el mismo
       sitio donde se llama a `markMastered`), no en cada «Continuar»; si `markMastered` lanza, no.
  2. Qué hace `ProgressSyncWorker` con cada desenlace (mediante `SessionProgressSync` + `backgroundSyncDecision`):
     - `NoSession` o `Synced`: `Result.success()`; quien escucha `mastered` y `enrolled` ya ve lo fusionado.
       `skipped` es solo informativo (B-8): no hay que borrar ni reintentar nada.
     - `SessionExpired`: `SessionProgressSync` borra la sesión con `clearIfCurrent` y el worker devuelve
       `Result.failure()` (no reintenta). La interfaz observa `sessionUpdates` y, si está en `Main`, lleva a
       Iniciar sesión (`leaveMain`).
     - `Unreachable`: `Result.retry()` siempre (con espera exponencial y restricción `NetworkType.CONNECTED`).
     - `ServerFailure`: `Result.retry()` en los intentos `0..3` y `Result.failure()` en el 5.º (`attempt >= 4`).
  3. No captures excepciones alrededor de `sync` para «tapar» la red: no las lanza. Las del almacén (Room o
     lectura de sesión) salen de `doWork()` y WorkManager marca el trabajo como `FAILED` sin reintentar en bucle;
     la cancelación se propaga limpiamente y lo pendiente queda intacto.

## Qué cuidar al mergear

- **Gradle con Room y KSP (7a y 14):** `gradle/libs.versions.toml` (`room`, `ksp`, `androidx-room-runtime`,
  `androidx-room-compiler` y el plugin `ksp`), el `build.gradle.kts` raíz (`alias(libs.plugins.ksp) apply false`),
  `app/build.gradle.kts` (el plugin, `ksp { arg("room.schemaLocation", "$projectDir/schemas") }`, `room-runtime`,
  `ksp(room-compiler)` y `kotlinx-coroutines-test` en `androidTestImplementation`) y el esquema exportado
  `app/schemas/es.ulpgc.pamn.dominio.data.progress.ProgressDatabase/2.json`. `dev/joel` también toca los tres
  ficheros de Gradle: al resolver conflictos, conserva las líneas de los dos lados.
- **Arranque y salida según la sesión (11c-3 y merge con `dev/joel`):** `GradusNavHost` recibe `start: StartState` y ya no empieza siempre en `Route.Welcome`; `MainActivity` crea el `StartViewModel` (con `AppContainer.sessionUpdates`) y aplica el modo oscuro reactivo de `settingsStore`. Conservar en `GradusNavHost`: el `Box` de `Loading` con su `return`, la ruta inicial con `remember(start == StartState.Loading)`, un solo `LaunchedEffect(exit)` para salir de `Main` (`MainExit.ToWelcome` → `leaveToWelcome()`, `MainExit.ToLogin` → `leaveMain()`) antes del `NavHost`, los parámetros `pendingCourseId` y `onPendingCourseHandled` con su segundo `LaunchedEffect(pendingAction)` (abre o descarta el curso del aviso) y la condición `&& start == StartState.SignedIn` en Login. Las pantallas dentro de `Main` (`SettingsRoute`, `EditProfile`, `ChangePassword`) **no** navegan fuera de `Main`: solo borran la sesión (con `sessionSignOut` si es salida voluntaria o `sessionStore.clear()` ante un 401). Lo prueban `SessionMonitorTest`, `StartViewModelTest`, `StartNavigationTest` y `GradusNavHostStartTest`.
- **Gradle con DataStore (11b) y WorkManager (13b-1):** `datastore = "1.3.0"` (`androidx-datastore`), `work = "2.12.0"` (`androidx-work-runtime` y `androidx-work-testing`) en `gradle/libs.versions.toml`, e `implementation(libs.androidx.datastore)`, `implementation(libs.androidx.work.runtime)` y `androidTestImplementation(libs.androidx.work.testing)` en `app/build.gradle.kts`.
- **`app/.../data/AppContainer.kt`, progreso, copias y notas (desde 7d; WorkManager 13b; copias 12b; merge `dev/joel`; baja B4):**
  `private var appContext: Context?`, `private fun requireContext()` y `fun init(context)` (solo cuenta la
  primera llamada, desde `GradusApplication.onCreate`). Hay dos bases Room separadas: `progressDatabase` (`ProgressDatabase` v6 en `gradus-progress.db`, compartida entre `progress`, `courseGateway` con `OfflineCourseGateway` + `RoomCourseCopyStore`, `courseDraftStore` y `reminders`) y `database` (`GradusDatabase` en `gradus.db` para `notesStore`). Encima de `progress`: `val progressStore: ProgressStore`, `val enrollmentStore: EnrollmentStore`, `val sessionProgressSync: SessionProgressSync` y `val unenrollFromCourse: UnenrollFromCourse` (tienen que salir del **mismo** `ProgressModule`; lo comprueba `AppContainerTest`). `val progressSync: ProgressSyncRequester` usa `WorkSyncRequester` (también adaptado como `ProgressSyncTrigger` para `ReminderModule`), y `val courseCopy: CourseCopyRequester` usa `CourseCopyLauncher(courseGateway, appScope)`. La sesión usa una **única** instancia de `DataStoreSessionStore` (`persistentSessions`) envuelta en `sessionMonitor: SessionMonitor`, expuesto como `sessionStore: SessionStore`, `sessionSignOut: SessionSignOut` y `sessionUpdates: Flow<SessionUpdate>`. Todo lo que usa `Context` pasa por `requireContext()` (lo comprueban `AppContainerInitTest` y `AppContainerTest`).
- **`GradusApplication` y el manifiesto (7d):** `GradusApplication : Application` llama a
  `AppContainer.init(this)` en `onCreate`, y `AndroidManifest.xml` lleva `android:name=".GradusApplication"`
  (junto a `android:localeConfig="@xml/locales_config"` y el permiso `CAMERA`). Sin `GradusApplication`,
  usar progreso, sesión, copias, notas o ajustes lanza `IllegalStateException` («AppContainer.init(context) must be called first»). Solo `accountGateway` y `submissionGateway` no necesitan `Context`.
- **Fábricas con parámetros nuevos (9b, 8b, 13b-2, 12b-2, merge `dev/joel`, ficha del curso y 3b):** `CourseViewModel.factory(courseId, gateway, progress, enrollment, notes)`, `ExerciseViewModel.factory(course, moduleId, progress, enrollment, progressSync, submissions, sessions, photos, cleanup, practice, random)`, `CourseDetailViewModel.factory(courseId, gateway, enrollment, progress, progressSync, courseCopy, unenroll, reminderSync, pauses, togglePause)`, `CourseReminderViewModel.factory(courseId, reminders, toggle, clock)`, `HomeViewModel.factory(sessions, enrollments, pauses, reminders, gateway, clock)`, `LoginViewModel.factory(accountGateway, sessionStore, progressSync)`, `StartViewModel.factory(sessions, progressSync, reminderSync)`, `SettingsViewModel.factory(accounts, sessions, settings, reminderSettings, languages, changeReminderAlgorithm, changeReminderTime, signOut)` y `DeleteAccountViewModel.factory(accounts, sessions, signOut, clearUserDrafts, clearUserReminders)`.
- **`ExerciseViewModel` ya no se alcanza sin inscripción (9b):** el camino no abre la hoja ni la práctica sin
  inscripción (`tapModule`), y la entrada de `Route.Exercise` en `MainNavGraph` vuelve atrás según
  `exerciseViewModel.access` antes de componer `ScreenExercise`. Por eso `markMastered` ya no lanza en
  uso normal (y no se captura: si lanzara, sería un fallo de programación). Al aprobar, `onContinue` llama a `progress.markMastered` y `progressSync.requestSync()`.
- **Buscar abre `Route.CourseDetail` (ficha definitiva):** en `MainNavGraph`, la pestaña Buscar navega con `Route.CourseDetail(id)` (registrado mediante `courseDetailDestination(navController)`). La pantalla provisional `ScreenCourseOverview`, `Route.CourseOverview`, `EnrollmentViewModel` y `EnrollButton` se retiraron al integrarse la ficha definitiva.
- **`CourseViewModel` (`mastered`, `enrolled` y `notes`):** escucha los tres con `combine`; sin sesión ve el progreso vacío y sin inscripción. Sin inscripción, tocar cualquier módulo saca `CourseNotice.NotEnrolled` (`UiText.of(R.string.course_not_enrolled)`); con inscripción, `ModuleTap.OpenPractice` abre `ModuleSheet` (`sheet = moduleId`) y desde ahí «Estudiar» abre la práctica. `CourseUiState.enrolled` vale `false` por defecto.
- **`courseId` en mayúsculas:** `settle` compara el `courseId` tal cual, y el servidor lo devuelve en
  minúsculas (forma canónica). Si los ids de curso que usa el móvil vinieran en mayúsculas, el mismo
  curso aparecería dos veces tras sincronizar. **Comprobado en C (2026-11-25):** el móvil no inventa
  ids. La página de inscripción usa el `id` de la búsqueda (`CourseSummaryDto.id`) y el camino y la
  práctica el de `GET /api/courses/{id}` (`CourseVersionDto.id` → `Course.id`); los dos son el UUID
  que crea el servidor, que lo escribe en minúsculas. Que son el mismo id lo probó el 10b en el
  emulador (inscribirse en la página abre la práctica en el camino). Por eso no se normaliza. **Si
  algún día un id llega de otro sitio** (un enlace, un id escrito a mano), normalízalo antes de usarlo
  con los puertos. El curso de ejemplo (`estructuras-de-datos`) también va en minúsculas.
