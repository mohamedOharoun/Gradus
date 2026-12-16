# Recordatorios de cursos (SM-2, Leitner y FSRS) y «Pausar curso»

Estado: **en curso — Pasos 0 a 7 aprobados (Bloques A, B y C); toca el Paso 8 (cierre)** (2026-12-16). Módulos: `sharedLogic/` (KMP, Kotlin puro) y `app/` (Compose + Material 3 + Room + WorkManager + Notificaciones). Sin cambios en `backend/`.

Especificación: [`docs/especificacion.md`](../especificacion.md) (§4.7, §5 Inicio/Ajustes/Ficha y §9 Anillo 1).
Arquitectura de progreso: [`docs/arquitectura-progreso.md`](../arquitectura-progreso.md).
Bases anteriores: [`docs/tareas/ficha-e-inscripcion-curso.md`](ficha-e-inscripcion-curso.md) (nota de `MIGRATION_3_4` y «Pausar curso»), [`docs/tareas/inicio.md`](inicio.md) (decisión A: tarjeta de repasos/recordatorios), [`docs/tareas/ajustes.md`](ajustes.md) y [`docs/analisis-valoraciones-y-deuda.md`](../analisis-valoraciones-y-deuda.md).

## Relevo

- **Dónde estamos (2026-12-16):** Bloques A (`sharedLogic`), B (`app/data/`) y C (`app/ui/`) cerrados. Se puede pausar un curso y activar su recordatorio; al terminar una prueba, la fecha se actualiza sola; Inicio enseña «Recordatorios de hoy» y «Cursos pausados»; y tocar el aviso abre el camino del curso. **Siguiente: subpaso 8b (documentación).** Sin dependencias nuevas en Gradle.
- **Entradas de `AppContainer`:** almacenes `reminderStore`, `coursePauseStore` y `settingsStore`; casos de uso `toggleCourseReminder.setEnabled(courseId, enabled)`, `recordCoursePractice.record(courseId, grade)`, `changeReminderTime.change(time)` y `toggleCoursePause.setPaused(courseId, paused)`. Los cuatro son `suspend` y **ya reprograman la alarma**: la interfaz no llama a `sync()`.
- **Piezas del Paso 5 para reutilizar:** `formatReminderTime(time, is24Hour, locale)` (`ui/screens/settings/ReminderTexts.kt`) para escribir la hora, el icono `ic_repeat` y, en los tests JVM, `ui/testing/ReminderTestFakes.kt`.
- **Ficha y ejercicios (Paso 6, hecho):** la tarjeta del recordatorio está en `ui/screens/detail/reminder/` y el permiso, en `ui/navigation/CourseReminderPermission.kt`. `ExerciseViewModel` anota con `AppContainer.practiceRecorder` (no es `suspend` y sobrevive a salir de la pantalla).
- **Inicio (7a, hecho):** `HomeViewModel` combina inscripciones, pausas y recordatorios (`HomeData`), y la función pura `buildHomeUi` (`HomeUiBuilder.kt`) calcula lo que se pinta. `onResume` recalcula con la hora de ahora, sin descargar. `HomeSection` y `CoursesCard` son comunes a las secciones.
- **Aviso → app (7b, hecho):** `MainActivity` lee el curso con `Intent.reminderCourseId()` (en `onCreate` sin estado guardado y en `onNewIntent`) y lo guarda en `PendingCourseViewModel`. `GradusNavHost` aplica la regla `pendingCourseAction` una sola vez: la pila queda `[Home, Course]`. Si vencen varios cursos, el aviso no lleva extra y la app se abre donde estaba.
- **Cómo funciona la alarma:** `ReminderModule` crea el único `SyncReminderSchedule`; no se debe crear otro. `WorkReminderScheduler` programa el trabajo único `course-reminders`, y `ReminderWorker` ejecuta `NotifyDueReminders` (avisa y después `sync()`). `AppContainer.reminderSync.requestSync()` la repasa al abrir la app, al cambiar de sesión y tras una baja; `clearUserReminders`, al eliminar la cuenta. `GradusApplication` **no** debe llamar a `sync()`.
- **Room:** `ProgressDatabase` v4 (`4.json` congelado): `CourseReminderDao` (tabla `course_reminders`) y `enrollments.paused`. Darse de baja borra en cascada los módulos dominados y el recordatorio.
- **Pendiente (Paso 8):** solo la documentación (8b). La batería completa, también en Android 10, y las pruebas a mano están hechas.

## Acuerdos de flujo

- **Proponer antes de editar (`AGENTS.md` §2):** que un paso esté detallado en este documento **no** autoriza a implementarlo directamente; quien implementa propone primero ficheros, forma del código y tests, y espera OK.
- **Prompts *just-in-time* (un paso cada vez):** planificar/lanzar el detalle exacto de cada paso justo después de cerrar el anterior, usando los nombres reales de clases, métodos y recursos recién creados.
- **TDD en lógica pura (`sharedLogic`):** rojo → verde → refactor, usando `kotlin.test` y **sin comas `,` ni paréntesis `()`** en los nombres de tests (compatibilidad iOS).
- **Tests filtrados por paso, cierre agrupado:** en pasos intermedios se ejecutan solo los tests afectados; los instrumentados de emulador se agrupan al cerrar los Bloques B y C, y la batería completa se pasa en el Paso 8.
- **Textos y accesibilidad (`AGENTS.md` §6):** todos los textos visibles y descripciones de TalkBack van en `app/src/main/res/values/strings.xml` y `values-en/strings.xml` (`UiText`, `stringResource`, `pluralStringResource`), colores solo desde el tema, zonas táctiles ≥ 48 dp y `@LightDarkPreviews`.
- **Permisos especiales (`AGENTS.md` §9):** pedir permiso explícito antes de modificar `AndroidManifest.xml`, el tema o borrar/mover ficheros. Nunca hacer commits, push ni cambios de rama.
- **Casillas:** quien implementa deja «pendiente de revisión» en «Progreso»; la casilla `[x]` la marca quien revisa.

## Objetivo

1. Permitir al estudiante activar **recordatorios de estudio/repaso** sobre cualquier curso inscrito y recibir **notificaciones locales** en el móvil cuando toque volver a practicarlo.
2. Permitir elegir en **Ajustes** entre los tres algoritmos de repetición espaciada (**SM-2**, **Leitner** y **FSRS**) y configurar la **hora preferida** de los avisos, adaptando los recordatorios activos sin perder historial.
3. Actualizar el intervalo de forma **100 % automática** al completar ejercicios/pruebas de dominio de cualquier módulo del curso (sin botones manuales de autoevaluación), y mostrar los cursos que toca practicar hoy en la tarjeta **«Recordatorios de hoy»** de Inicio.
4. Completar la funcionalidad pendiente de **«Pausar curso»** (silenciando sus recordatorios y moviéndolo a una sección «Cursos pausados» en Inicio sin perder progreso) aprovechando la migración `MIGRATION_3_4` de `ProgressDatabase`.

## Alcance

- **Paso 0 — Saneamiento previo de Lint:** corregir los 2 errores previos de `:app:lintDebug` (`LanguageSetting.kt:39` e `InSpanishTest.kt:36`).
- **Bloque A — Núcleo puro en `sharedLogic` (Dominio + Aplicación, TDD):**
  - Estrategias de repetición espaciada (`ReminderScheduler` con **SM-2**, **Leitner** y **FSRS**, más `ReminderSchedulers`), traducción pura de resultados de práctica (`MasteryTest` / `StudyStage`) a `ReviewGrade`, adaptación de estado entre algoritmos y regla anti-inflación en el mismo día.
  - Modelos de recordatorio (`CourseReminder`, `ReminderTime`), puertos (`ReminderStore`, `CoursePauseStore`, `LocalReminderClock`, `ReminderAlarmScheduler`), dobles en memoria (`InMemoryReminderStore`, extensión de `InMemoryProgressStore`), casos de uso y soporte de cursos pausados y recordatorios vencidos en `HomeSummary`.
  - Ampliación de `AppSettings` y `SettingsStore` con algoritmo elegido y hora preferida.
- **Bloque B — Persistencia, segundo plano y notificaciones en `app/data/`:**
  - Persistencia del algoritmo y hora preferida en `SharedPreferencesSettingsStore`.
  - `ProgressDatabase` v3 → v4 (`MIGRATION_3_4`, esquema congelado `4.json` sin borrado destructivo): columna `enrollments.paused`, reconstrucción de `mastered_modules` con `ON DELETE CASCADE`, nueva tabla `course_reminders` con clave ajena `ON DELETE CASCADE` hacia `enrollments`.
  - `RoomReminderStore`, implementación de `CoursePauseStore` en `RoomProgressStore` / `ProgressModule`, `ReminderModule` (Facade) conectado a `AppContainer` y limpieza de recordatorios/trabajos al eliminar cuenta (`DeleteAccountViewModel`).
  - `NotificationChannel` en `GradusApplication`, permiso `POST_NOTIFICATIONS` en `AndroidManifest.xml`, `AndroidLocalReminderClock`, `AndroidReminderNotifier`, `ReminderWorker` y `WorkReminderScheduler` sobre `WorkManager`.
- **Bloque C — Interfaz y navegación en `app/ui/`:**
  - **Ajustes:** sección «Recordatorios» con selector de algoritmo (diálogo con `RadioButton` y breve explicación de SM-2, Leitner y FSRS) y selector de hora preferida, reprogramando `WorkManager` al cambiar.
  - **Ficha del curso y práctica:** dividir `CourseDetailHeader.kt` antes de ampliarlo; activar «Pausar curso» / «Reanudar curso» (con badge «Pausado») y control de recordatorio del curso (con petición amable de `POST_NOTIFICATIONS` en Android 13+); conectar `ExerciseViewModel` para actualizar el recordatorio automáticamente tras terminar una prueba/módulo.
  - **Inicio y *deep-link*:** tarjeta **«Recordatorios de hoy»** y sección **«Cursos pausados»** en `ScreenHome`; apertura directa del camino del curso (`Route.Course`) al tocar la notificación desde `MainActivity` → `GradusNavHost` respetando `StartState`.
- **Cierre:** textos ES/EN, previews claro/oscuro, TalkBack, batería completa de tests, prueba manual en emulador y actualización de `docs/especificacion.md` y `docs/arquitectura-progreso.md`.

## Fuera de alcance

- **Alcance 2 (repasos por pregunta/módulo):** registro inmutable de cada respuesta individual (`especificacion.md` §4.4), cuarto estado visual `NEEDS_REVIEW` en `ModuleState` / grafo y pantalla dedicada de sesión de repaso multi-módulo.
- **Cambios en `backend/`:** ni recordatorios ni «Pausar curso» se sincronizan con el servidor en esta versión (son locales al dispositivo, igual que notas con cámara y etiquetas preferidas).
- **Botones manuales de autoevaluación** («Fácil / Bien / Difícil / Repetir») para marcar un recordatorio sin hacer ejercicios.
- **Alarmas exactas al minuto (`AlarmManager` + `SCHEDULE_EXACT_ALARM` + `BOOT_COMPLETED`):** se usa `WorkManager` (ya en el proyecto, sin dependencias ni permisos de alarma exacta).
- **Dependencias nuevas** en `gradle/libs.versions.toml` (ni `kotlinx-datetime`, ni librerías de FSRS, ni librerías de iconos).
- **Deuda técnica no relacionada:** mover `account/http/` a `dominio/http/` (`II.2.1`), unificar `GradusDatabase` con `ProgressDatabase`, tests JDBC / refactor de `App.main` / HikariCP / 413–500 en backend, limpiar `gradus/` (`II.2.3`), renombrar los ~50 tests antiguos de `sharedLogic`, mostrar `rating` en `AuthorCourseCard`, redactar `ScreenCourseGuide` o activar «Explorar sin cuenta».

## Decisiones acordadas (2026-12-15)

- **D1. Tres algoritmos seleccionables en Ajustes (Dominio, patrón *Strategy* + *Factory Method*):**
  - `ReminderAlgorithm`: **`SM2`** (por defecto, coherente con `especificacion.md` §4.7), **`LEITNER`** y **`FSRS`**.
  - Los tres viven en **Dominio** (`sharedLogic/src/commonMain/.../course/reminder/`) porque son reglas matemáticas puras del negocio sin E/S ni librerías externas. Los casos de uso dependen solo de la interfaz `ReminderScheduler` y obtienen la implementación con `ReminderSchedulers.forAlgorithm(algorithm)`.
  - **Especificación base de cada algoritmo** (todas devuelven `intervalDays >= 1`):
    - **SM-2:** `easeFactor` inicial `2.5` (mínimo `1.3`). Mapeo `ReviewGrade → q`: `AGAIN = 1`, `HARD = 3`, `GOOD = 4`, `EASY = 5`. Con `q < 3`: `repetitions = 0`, `intervalDays = 1`, `lapses + 1`. Con `q >= 3`: `repetitions == 0 → 1 día`, `1 → 6 días`, `>= 2 → (intervalDays * EF).roundToInt()` con el `EF` anterior a la revisión (los medios suben: `12.5 → 13`), y actualización estándar `EF' = max(1.3, EF + (0.1 - (5 - q) * (0.08 + (5 - q) * 0.02)))`.
    - **Leitner:** 5 cajas (`0..4`) con intervalos `[1, 3, 7, 14, 30]` días. `GOOD` / `EASY` → `min(box + 1, 4)`; `HARD` → misma caja (`box`); `AGAIN` → caja `0` (`1` día) y `lapses + 1`.
    - **FSRS-4.5** (no v4 ni v5: los pesos y la curva son distintos): modelo DSR (*Difficulty* en `1.0..10.0`, *Stability* `>= 0.01`, *Retrievability* con `DECAY = -0.5`, `FACTOR = 19.0 / 81.0`), los 17 pesos por defecto de `py-fsrs` v2.5.0 y retención objetivo `0.9` (el intervalo es la propia estabilidad), calculado solo con `kotlin.math`. `AGAIN` puede dar más de 1 día si la estabilidad era alta, pero nunca la aumenta. Estabilidad y dificultad van juntas en `FsrsMemory?`.
- **D2. Actualización 100 % automática al hacer ejercicios (sin botón manual):**
  - Al terminar la prueba de dominio o un repaso de cualquier módulo del curso (`StudyStage.Testing → Finished` en `ExerciseViewModel`), se deriva el `ReviewGrade` con una función pura:
    - `MasteryResult.Failed` → **`AGAIN`**.
    - `MasteryResult.Passed` y `correctCount == total` con `minCorrect < total` → **`EASY`**.
    - `MasteryResult.Passed` y `correctCount == minCorrect` con `minCorrect < total` → **`HARD`**.
    - Resto de `MasteryResult.Passed` (aprobado holgado, o cuando `minCorrect == total` como `1/1` o `3/3`) → **`GOOD`**.
  - En un módulo sin reserva que termina en `StudyStage.Done` (p. ej. cursos de prueba), cuenta como **`GOOD`**.
  - **Regla anti-inflación en el mismo día:** si el recordatorio todavía no ha vencido (`now < nextDueAt`) y ya tiene al menos una revisión previa (`lastReviewedAt != null`), un aprobado (`HARD`/`GOOD`/`EASY`) **no** vuelve a multiplicar el intervalo (conserva `nextDueAt` para evitar farmear intervalos haciendo varios módulos seguidos). Un suspenso (`AGAIN`) **sí** se aplica siempre; si llega antes de vencer, se queda **la fecha más temprana** entre la que había y la nueva, para que suspender nunca retrase el aviso. Si el recordatorio ya venció (`now >= nextDueAt`) o es la primera práctica tras activarlo (`lastReviewedAt == null`), se aplica el algoritmo completo.
  - **Practicar un curso pausado también cuenta:** la pausa solo silencia avisos; si no contara, al reanudarlo saldría vencido aunque se acabara de practicar.
  - Funciona también en cursos dominados al 100 %, porque en el camino siempre se puede abrir cualquier módulo dominado y pulsar «Repasar».
- **D3. Estado portable y cambio de algoritmo en caliente:**
  - El estado va en dos piezas: **`MemoryState`** (sin fechas: `repetitions`, `lapses`, `intervalDays` y los campos propios de cada algoritmo), que es lo único que reciben y devuelven los `ReminderScheduler`, y **`ReminderState`** (un `MemoryState` más `lastReviewedAt` y `nextDueAt`). Motivo: un algoritmo solo sabe «dentro de N días»; la fecha exacta depende de la hora local (`LocalReminderClock`, D4).
  - **El algoritmo se adapta al practicar** (`RecordCoursePractice`), no al cambiarlo en Ajustes: el ajuste es del móvil y los recordatorios son de cada usuario, así que los de otra cuenta quedarían sin adaptar. `ReminderState.adaptTo(algorithm)` adapta la memoria con `ReminderScheduler.adopt(memory)`, que es idempotente y no cambia `intervalDays` ni `lapses`. Por eso las fechas no se mueven: los vencidos siguen vencidos. Cada algoritmo deduce su estado del intervalo: SM-2 su fase (`repetitions`), Leitner la caja más alta que quepa y FSRS la estabilidad, conservando la dificultad que ya tuviera.
  - Tras un cambio, aprobar no acorta el intervalo, con dos excepciones propias de Leitner: su techo de 30 días y `HARD`, que vuelve al intervalo de la caja.
- **D4. Hora preferida global y reloj local sin dependencias nuevas:**
  - `ReminderTime(hour: Int, minute: Int)` (validado `0..23` y `0..59`, defecto **`19:00`**) guardado en `AppSettings` / `SharedPreferencesSettingsStore` (igual que modo oscuro y etiquetas).
  - Al activar un recordatorio en un curso, su primer `nextDueAt` se fija para **mañana a la hora preferida** (`intervalDays = 1`). Reactivarlo conserva el historial y avisa en la fecha más tardía entre la que tenía y mañana a esa hora.
  - Al cambiar la hora (`ChangeReminderTime`), los recordatorios no vencidos del usuario pasan al mismo día local con la hora nueva, también los desactivados; los vencidos no se tocan.
  - Como `sharedLogic` (`commonMain`) no tiene `java.time.ZoneId`, el cálculo de «hoy + N días a la hora local `HH:mm` → `Instant`» vive detrás del puerto `LocalReminderClock` en `sharedLogic`, implementado en `app/data/reminder/AndroidLocalReminderClock.kt` con `java.time`.
- **D5. Persistencia 100 % local en `ProgressDatabase` v4 (`MIGRATION_3_4`):**
  - Se sube `ProgressDatabase` de v3 a **v4** con migración explícita y esquema exportado `4.json` (sin borrado destructivo):
    1. `ALTER TABLE enrollments ADD COLUMN paused INTEGER NOT NULL DEFAULT 0`. `ProgressDao.settle` no sobrescribe `paused` (solo hace `INSERT OR IGNORE` + `UPDATE enrolled_at = MIN(...)`), así que la sincronización con el servidor conserva intacto el estado pausado local.
    2. Reconstruir `mastered_modules` añadiendo `ON DELETE CASCADE` en su clave ajena hacia `enrollments` (cierra la deuda prevista en `MasteredModuleEntity.kt:15`).
    3. Crear la tabla `course_reminders` con clave primaria `(user_id, course_id)` y clave ajena `(user_id, course_id) → enrollments` con **`ON DELETE CASCADE`**.
  - Al darse de baja de un curso (`UnenrollFromCourse`), la cascada elimina el recordatorio y el flujo reprograma `WorkManager`. Al eliminar la cuenta (`DeleteAccountViewModel`), un limpiador (`ClearUserReminders`, análogo a `ClearUserDrafts`) elimina recordatorios locales del usuario y cancela/reprograma el trabajo de `WorkManager`.
- **D6. «Pausar curso» (puerto segregado `CoursePauseStore`):**
  - Se crea el puerto segregado `CoursePauseStore` (`paused(courseId): Flow<Boolean>`, `pausedCourseIds(): Flow<Set<String>>`, `setPaused(courseId, paused: Boolean)`) implementado por `InMemoryProgressStore` y `RoomProgressStore` (expuesto en `ProgressModule`), sin cambiar `EnrollmentStore` ni romper sus fakes.
  - Pausar un curso: (a) silencia sus notificaciones y lo excluye de «Recordatorios de hoy» (reprogramando `WorkManager`), (b) alterna «Pausar curso» ↔ «Reanudar curso» en el menú `⋮` de la ficha y muestra un badge «Pausado», (c) lo saca de «Continúa donde lo dejaste» y «Tus cursos» y lo coloca en una sección secundaria **«Cursos pausados»** al final de Inicio para que sea fácil reanudarlo. El camino sigue siendo accesible para consulta/reanudación.
- **D7. Planificación en segundo plano con `WorkManager`:**
  - Un único trabajo `enqueueUniqueWork("course-reminders", ExistingWorkPolicy.REPLACE, OneTimeWorkRequest)` con `initialDelay` hasta el próximo `nextDueAt` más temprano de los cursos activos (no pausados) y con recordatorio activado de la sesión actual. **Sin** `NetworkType.CONNECTED` (funciona completamente sin conexión).
  - Cuando `ReminderWorker` se ejecuta: comprueba la sesión guardada y los recordatorios vencidos no pausados; si hay alguno, muestra notificación (una agrupada o resumen si vencen varios a la vez, evitando spam) y reprograma el trabajo para el siguiente vencimiento futuro. Si no quedan recordatorios activos, cancela el trabajo único.
  - **Un aviso por vencimiento:** la alarma va siempre al siguiente vencimiento **futuro**. Lo ya vencido no programa nada y se ve en «Recordatorios de hoy»; si se programara para «ahora», cualquier cambio repetiría un aviso ya dado.
  - **Límite aceptado:** si se abre la app justo cuando suena la alarma, `sync()` puede cancelar el worker antes de que avise. No se pierde nada: el curso se ve en «Recordatorios de hoy».
  - Se reprograma tras: activar/desactivar un recordatorio, registrar una práctica, pausar/reanudar un curso, cambiar la hora en Ajustes, iniciar/cerrar sesión, darse de baja y eliminar cuenta. Cambiar de algoritmo no mueve fechas, así que no reprograma.
- **D8. Notificaciones locales y permiso `POST_NOTIFICATIONS`:**
  - `NotificationChannel` (`gradus_course_reminders`, importancia por defecto) creado en `GradusApplication.onCreate()`.
  - Permiso `POST_NOTIFICATIONS` en `AndroidManifest.xml` (con OK explícito antes de editar en el Paso 4).
  - En Android 13+ (`Build.VERSION.SDK_INT >= 33`), el permiso se solicita **solo cuando el usuario activa un recordatorio**. Si se deniega una vez, se muestra explicación breve; si se deniega permanentemente, se ofrece abrir los ajustes del sistema (mismo patrón que cámara en `notas-camara.md`). Rechazar notificaciones **no impide** activar el recordatorio: seguirá apareciendo en «Recordatorios de hoy» en Inicio.
- **D9. *Deep-link* desde la notificación:**
  - Tocar la notificación abre `MainActivity` con el extra `EXTRA_REMINDER_COURSE_ID` (soportando arranque en frío en `onCreate` y app ya abierta en `onNewIntent`).
  - `GradusNavHost` solo consume el destino pendiente cuando `start == StartState.SignedIn`, abriendo `Route.Course(courseId)` encima de `Route.Home` (así «atrás» vuelve a Inicio). Si `start` es `SignedOut`, descarta/ignora el *deep-link* sin saltarse el inicio de sesión.
- **D10. Deuda técnica acotada incluida:**
  - Paso 0: arreglar `LanguageSetting.kt:39` e `InSpanishTest.kt:36` para que `:app:lintDebug` pase con 0 errores.
  - Paso 3: `ON DELETE CASCADE` en `MasteredModuleEntity` y `ReminderModule` separado para no engordar `AppContainer`.
  - Paso 6: extraer previews y subbloques de `CourseDetailHeader.kt` (hoy 403 líneas) antes de añadir pausa y recordatorio.
  - Paso 8: corregir la línea desfasada de `docs/especificacion.md` §5 («sin valoraciones ni marcador») junto con la documentación nueva.

## Arquitectura hexagonal (mapa de piezas)

| Capa hexagonal | Ubicación | Piezas principales |
|---|---|---|
| **Dominio** *(modelos y reglas puras + Strategy)* | `sharedLogic/src/commonMain/.../course/reminder/`, `home/`, `settings/` | `ReminderAlgorithm`, `ReviewGrade`, `ReminderTime`, `MemoryState`, `ReminderState`, `CourseReminder`, `ReminderScheduler` (*Strategy*), `Sm2Scheduler`, `LeitnerScheduler`, `FsrsScheduler`, `ReminderSchedulers` (*Factory Method*), `reviewGrade()`, `adopt` / `adaptTo`, `dueReminders`, `nextTriggerInstant`, `HomeSummary` (con pausados) |
| **Aplicación** *(casos de uso y puertos)* | `sharedLogic/src/commonMain/.../course/reminder/`, `course/progress/`, `settings/` | Puertos: `ReminderStore`, `CoursePauseStore`, `SettingsStore`, `LocalReminderClock`, `ReminderAlarmScheduler`. Casos de uso: `ToggleCourseReminder`, `RecordCoursePractice`, `ChangeReminderTime`, `ToggleCoursePause`, `SyncReminderSchedule` |
| **Infraestructura** *(adaptadores salientes)* | `app/src/main/.../data/reminder/`, `data/progress/`, `data/` | `CourseReminderEntity`, `CourseReminderDao`, `RoomReminderStore`, `RoomProgressStore` (+ `CoursePauseStore`), `ProgressDatabase` v4 (`MIGRATION_3_4`), `ReminderModule`, `ClearUserReminders`, `SharedPreferencesSettingsStore`, `AndroidLocalReminderClock`, `AndroidReminderNotifier`, `ReminderNotificationChannel`, `ReminderWorker`, `WorkReminderScheduler` |
| **Interfaz** *(adaptadores entrantes)* | `app/src/main/.../ui/screens/{settings,detail,home,exercise}/`, `ui/navigation/`, `MainActivity.kt` | Sección de recordatorios y diálogos en Ajustes, control de pausa y recordatorio en Ficha del curso, actualización automática en `ExerciseViewModel`, tarjeta «Recordatorios de hoy» y sección «Cursos pausados» en Inicio, *deep-link* en `MainActivity` y `GradusNavHost` |

## Plan de tareas

Cada paso sigue el ciclo de `AGENTS.md`: **proponer ficheros, forma y tests → esperar OK → implementar (TDD en lógica pura) → comprobar → explicar**. La lista de tests indicada es la mínima, no la única.

### Paso 0 — Saneamiento previo de Lint

- [x] **0. Arreglar los 2 errores previos de `:app:lintDebug`** (`app/`). *Esfuerzo sugerido:* bajo. *(Aprobado 2026-12-15.)*
  - `LanguageSetting.kt:39`: anotar o acotar `localeManager()` con `@RequiresApi(Build.VERSION_CODES.TIRAMISU)` para eliminar el error `NewApi`.
  - `InSpanishTest.kt:36`: sustituir la lectura que dispara Lint en el test instrumentado sin cambiar lo que verifica.
  - **Aceptación:** `./gradlew :app:lintDebug :app:testDebugUnitTest :app:compileDebugAndroidTestKotlin` en verde con **0 errores** de Lint.

### Bloque A — Lógica pura en `sharedLogic` (TDD)

- [x] **1. Algoritmos de repetición espaciada y traducción de práctica** (`sharedLogic/.../course/reminder/`). *Esfuerzo sugerido:* medio-alto.
  - [x] **1a.** `ReminderTime`, `ReviewGrade` con `reviewGrade()`, `MemoryState`, `ReminderScheduler`, `Sm2Scheduler` y `LeitnerScheduler`. *(Aprobado 2026-12-15.)*
  - [x] **1b.** `FsrsMemory`, `FsrsScheduler`, `ReminderAlgorithm`, `ReminderSchedulers`, `ReminderState`, adaptación entre algoritmos y regla anti-inflación. *(Aprobado 2026-12-15.)*
  - `ReminderAlgorithm` (`SM2`, `LEITNER`, `FSRS`), `ReviewGrade` (`AGAIN`, `HARD`, `GOOD`, `EASY`), `ReminderTime` (invariantes `0..23` / `0..59`, defecto `19:00`), `MemoryState` y `ReminderState`.
  - Interfaz `ReminderScheduler` (*Strategy*), implementaciones puras `Sm2Scheduler`, `LeitnerScheduler` y `FsrsScheduler`, fábrica `ReminderSchedulers.forAlgorithm(...)` (*Factory Method*).
  - Adaptación pura entre algoritmos al cambiar de estrategia (`adaptTo(algorithm)`) y función pura de traducción de práctica (`StudyStage.Finished.reviewGrade(minCorrect)` y `ModuleStudy.reviewGrade()`), más la regla anti-inflación en el mismo día (D2).
  - **Tests mínimos (sin comas ni paréntesis):** progresión de intervalos en SM-2 (`1 → 6 → EF`), límite mínimo `EF = 1.3`, reinicio en `AGAIN`; progresión y techo de cajas Leitner (`1, 3, 7, 14, 30`), `HARD` mantiene caja, `AGAIN` vuelve a caja 0; FSRS primer repaso por cada grado, estabilidad creciente con `elapsedDays`, caída en `AGAIN`, acotamiento `D ∈ [1, 10]` e intervalo `>= 1`; adaptación entre los 3 algoritmos sin NaN ni valores fuera de invariante; mapeo `MasteryTest` (`Failed → AGAIN`, `minCorrect → HARD`, intermedio → `GOOD`, `100 %` → `EASY`, caso `minCorrect == total → GOOD`, `Done → GOOD`); regla anti-inflación mismo día (aprobado antes de vencer conserva fecha, `AGAIN` acorta).
  - **Aceptación:** `./gradlew :sharedLogic:testAndroidHostTest :sharedLogic:compileKotlinIosSimulatorArm64` en verde sin avisos.

- [x] **2. Puertos, casos de uso, ajustes y `HomeSummary`** (`sharedLogic/...`). *Esfuerzo sugerido:* medio-alto.
  - [x] **2a.** `AppSettings` / `SettingsStore` (con *stub* en `SharedPreferencesSettingsStore`), `CoursePauseStore` y pausados en `HomeSummary`. *(Aprobado 2026-12-15.)*
  - [x] **2b.** `CourseReminder`, `ReminderStore`, `LocalReminderClock`, `ReminderAlarmScheduler`, `InMemoryReminderStore` y casos de uso. *(Aprobado 2026-12-15.)*
  - `CourseReminder` (por `courseId`, `enabled`, `state`), puertos `ReminderStore`, `LocalReminderClock`, `ReminderAlarmScheduler`, `CoursePauseStore` y dobles en memoria (`InMemoryReminderStore`, más `CoursePauseStore` en `InMemoryProgressStore`).
  - Casos de uso puros:
    - `ToggleCourseReminder` (activa para mañana a la hora preferida o reactiva conservando el historial; desactiva; reprograma la alarma).
    - `RecordCoursePractice` (si el curso tiene recordatorio activado, aunque esté pausado, aplica el algoritmo vigente en `SettingsStore`, guarda y reprograma la alarma).
    - `ChangeReminderTime` (guarda la hora en `SettingsStore`, mueve los recordatorios no vencidos del usuario y reprograma la alarma). El algoritmo no necesita caso de uso: basta `SettingsStore.setReminderAlgorithm`.
    - `ToggleCoursePause` (alterna pausa en `CoursePauseStore` y reprograma alarma).
    - `SyncReminderSchedule` (programa o cancela la alarma), con las funciones puras `dueReminders(reminders, pausedCourseIds, now)` y `nextTriggerInstant(...)`.
  - Ampliar `AppSettings` y `SettingsStore` (`InMemorySettingsStore`) con `reminderAlgorithm = ReminderAlgorithm.SM2` y `reminderTime = ReminderTime.DEFAULT`.
  - Ampliar `HomeSummary` con soporte de cursos pausados (`pausedCourseIds: Set<String> = emptySet()` para compatibilidad hacia atrás): `continueWith` excluye pausados, `otherCourses` solo activos y nueva propiedad `pausedCourses` ordenada por actividad.
  - **Tests mínimos:** activar/desactivar recordatorio, registrar práctica con cada algoritmo, cambiar de algoritmo sin mover la fecha, pausar/reanudar silencia y reactiva avisos, sin sesión no falla ni filtra datos de otro usuario, `dueReminders` excluye desactivados y pausados, `nextTriggerInstant` elige el mínimo futuro y da null si todo está vencido, `HomeSummary` con mezcla de activos, terminados y pausados (todos pausados → `continueWith == null`, `isEmpty` sigue distinguiendo sin cursos vs todos pausados).
  - **Aceptación:** `./gradlew :sharedLogic:testAndroidHostTest :sharedLogic:compileKotlinIosSimulatorArm64` en verde sin avisos.

### Bloque B — Persistencia, segundo plano y notificaciones (`app/data/`)

- [x] **3. Room `MIGRATION_3_4`, almacenes y `SharedPreferencesSettingsStore`** (`app/data/`). *Esfuerzo sugerido:* alto.
  - [x] **3a.** Esquema v4: `paused`, `CASCADE` en `mastered_modules`, `course_reminders` (entidad, Mapper y DAO mínimo), `MIGRATION_3_4` y `4.json`. *(Aprobado 2026-12-15.)*
  - [x] **3b.** `RoomReminderStore`, `CoursePauseStore` en `RoomProgressStore` / `ProgressModule` y preferencias de recordatorios. Cierra el Paso 3 con el pase de emulador de `data.progress` y `data.reminder`. *(Aprobado 2026-12-15.)*
  - `SharedPreferencesSettingsStore`: persistir `reminder_algorithm` (por nombre estable, con *fallback* seguro a `SM2` ante valores desconocidos) y `reminder_hour` / `reminder_minute` (defecto `19:00`).
  - `ProgressDatabase` v3 → v4 con `MIGRATION_3_4` y esquema exportado `app/schemas/.../ProgressDatabase/4.json`:
    - `EnrollmentEntity` añade `paused: Boolean = false` (columna `paused INTEGER NOT NULL DEFAULT 0`). Verificar que `ProgressDao.settle` preserva `paused`.
    - `MasteredModuleEntity` añade `onDelete = ForeignKey.CASCADE` y `MIGRATION_3_4` reconstruye la tabla preservando todas las filas.
    - Nueva entidad `CourseReminderEntity` (tabla `course_reminders`, PK `(user_id, course_id)`, FK hacia `enrollments` con `ON DELETE CASCADE`), `CourseReminderDao` y `RoomReminderStore`.
  - `ProgressDao` + `RoomProgressStore` implementan `CoursePauseStore` y se expone en `ProgressModule`.
  - `ReminderModule` y `ClearUserReminders` pasan al Paso 4 (4b y 4c), porque necesitan la alarma y el reloj reales.
  - **Tests mínimos:** tests JVM de mappers y `SharedPreferencesSettingsStoreTest` ampliado; tests instrumentados de migración real `v3 → v4` preservando inscripciones, módulos dominados, copias y borradores, verificación de `ON DELETE CASCADE` al borrar una inscripción (borra módulos dominados y recordatorio), `settle` conserva `paused = true`, y aislamiento por usuario en `RoomReminderStore`.
  - **Aceptación:** `:app:testDebugUnitTest`, `:app:lintDebug` y pase instrumentado de `data.progress` / `data.reminder` en verde.

- [x] **4. `WorkManager`, canal de notificaciones y `POST_NOTIFICATIONS`** (`app/data/reminder/`, `GradusApplication.kt`, `AndroidManifest.xml`). *Esfuerzo sugerido:* alto.
  - [x] **4a.** `AndroidLocalReminderClock`, `ReminderNotificationChannel`, `AndroidReminderNotifier`, textos ES/EN y permiso en `AndroidManifest.xml`. *(Aprobado 2026-12-15.)*
  - [x] **4b.** `WorkReminderScheduler`, `ReminderWorker`, `ReminderModule` (Facade, con la única instancia de `SyncReminderSchedule`) y `AppContainer`. Ojo: `sync()` usa `REPLACE` sobre el trabajo que se está ejecutando, así que el worker notifica primero y llama a `sync()` al final. *(Aprobado 2026-12-15.)*
  - [x] **4c.** `sync()` al abrir la app, al cambiar de sesión y al darse de baja, y `ClearUserReminders` en `DeleteAccountViewModel` (borra las filas del usuario y reprograma). Cierra el Bloque B con el pase de emulador, incluido `InSpanishTest`. *(Aprobado 2026-12-15.)*
  - *(OK explícito dado el 2026-12-15, solo para esta línea.)* Añadir `<uses-permission android:name="android.permission.POST_NOTIFICATIONS" />`.
  - `AndroidLocalReminderClock` (`java.time.ZoneId`, conversión `LocalDate` + `ReminderTime` → `Instant` manejando correctamente cambios de horario/DST).
  - `ReminderNotificationChannel` (creado en `GradusApplication.onCreate`) y `AndroidReminderNotifier` (`NotificationCompat`, textos localizados desde `strings.xml`, `PendingIntent` con `EXTRA_REMINDER_COURSE_ID`, seguro si falta permiso `POST_NOTIFICATIONS` sin lanzar `SecurityException`).
  - `ReminderWorker` (`CoroutineWorker` con `WorkerFactory` de test, igual que `ProgressSyncWorker` y `CourseUploadWorker`): lee sesión, busca vencidos no pausados, notifica si hay (y reprograma el siguiente futuro).
  - `WorkReminderScheduler` (implementa `ReminderAlarmScheduler`): `enqueueUniqueWork("course-reminders", ExistingWorkPolicy.REPLACE, ...)` con `initialDelay`, o `cancelUniqueWork` si no hay recordatorios futuros.
  - Reprogramar para que cambiar de usuario no deje avisos de la cuenta anterior. `StartViewModel` escucha todos los cambios de sesión (abrir, entrar, salir y 401), así que `LoginViewModel` y `SessionMonitor` no se tocan; la baja la pide `CourseDetailViewModel`.
  - **Tests mínimos:** tests JVM de `AndroidLocalReminderClock` (medianoche, zona horaria, día siguiente) y lógica del worker con fakes; tests instrumentados con `WorkManagerTestInitHelper` / `TestListenableWorkerBuilder` verificando encolado único sin duplicados, cancelación cuando no hay pendientes, ejecución sin red, comportamiento seguro sin sesión o sin vencidos y limpieza al eliminar cuenta.
  - **Aceptación:** `:app:testDebugUnitTest`, `:app:lintDebug` y pase instrumentado del Bloque B en verde.

### Bloque C — Interfaz y navegación (`app/ui/`)

- [x] **5. Ajustes: sección «Recordatorios» (algoritmo y hora preferida)** (`app/ui/screens/settings/`). *Esfuerzo sugerido:* medio.
  - Añadir textos ES/EN en `values/strings.xml` y `values-en/strings.xml` (título de sección, algoritmo, nombres y descripciones breves de SM-2 / Leitner / FSRS, hora preferida, TalkBack).
  - Nuevo componente `ReminderAlgorithmDialog` (patrón `RadioButton` + `selectableGroup`, como `LanguageDialog`) y selector de hora (`TimePicker` de Material 3 dentro de diálogo accesible).
  - Ampliar `SettingsScreenState`, `SettingsActions`, `SettingsViewModel` (inyectando `ChangeReminderTime` para la hora y `SettingsStore` para el algoritmo), `SettingsContent` y `SettingsDestination`.
  - Previews claro/oscuro de la sección y de ambos diálogos.
  - **Tests mínimos:** `SettingsViewModelTest` (cambiar el algoritmo lo guarda en `SettingsStore`, cambiar la hora llama a `ChangeReminderTime`, y ambos actualizan el estado; elegir el mismo no dispara trabajo innecesario), tests JVM de textos (`ReminderTextsTest`) y `ScreenSettingsTest` en emulador (ES/EN, zonas ≥ 48 dp, TalkBack).
  - **Aceptación:** `:app:testDebugUnitTest`, `:app:lintDebug` y compilación de instrumentados en verde.

- [x] **6. Ficha del curso (pausa + recordatorio) y actualización automática en `ExerciseViewModel`** (`app/ui/screens/detail/`, `app/ui/screens/exercise/`). *Esfuerzo sugerido:* alto.
  - **Subpasos:** [x] 6a refactor de la cabecera · [x] 6b pausa y badge · [x] 6c recordatorio y permiso · [x] 6d `ExerciseViewModel`.
  - **Refactor previo (deuda `II.3.2`):** extraer previews y subbloques de `CourseDetailHeader.kt` (403 líneas) a ficheros hermanos dentro de `ui/screens/detail/` sin cambiar comportamiento, para mantener los ficheros pequeños.
  - **«Pausar curso» / «Reanudar curso»:** conectar el ítem del menú `⋮` con `ToggleCoursePause` desde `CourseDetailViewModel`, alternando texto («Pausar curso» ↔ «Reanudar curso») y mostrando un chip/badge «Pausado» en la cabecera cuando proceda.
  - **Recordatorio del curso:** añadir control en la ficha de curso inscrito (fila/interruptor o ítem dedicado mostrando el estado y la próxima fecha programada, p. ej. «Próximo recordatorio: mañana · 19:00» o «Silenciado mientras el curso esté pausado»). Al activarlo en Android 13+, pedir `POST_NOTIFICATIONS` con flujo amable (explicación + abrir ajustes del sistema si se deniega permanentemente, sin impedir guardar el recordatorio).
  - **Actualización automática en `ExerciseViewModel`:** al llegar a `StudyStage.Finished` (o `StudyStage.Done`), invocar `RecordCoursePractice` de forma segura (sin bloquear ni interferir con `markMastered` / `progressSync`).
  - Previews claro/oscuro (recordatorio inactivo, activo con fecha, curso pausado, aviso de permiso).
  - **Tests mínimos:** `CourseDetailViewModelTest` (pausar/reanudar, activar/desactivar recordatorio, darse de baja limpia estado), `ExerciseViewModelTest` (aprobar perfecto, aprobar justo, suspender y repetir prueba actualizan el recordatorio con el grado correcto; salir a medias no lo toca) y textos ES/EN.
  - **Aceptación:** `:app:testDebugUnitTest`, `:app:lintDebug` y compilación de instrumentados en verde.

- [x] **7. Inicio («Recordatorios de hoy» + «Cursos pausados») y *deep-link* desde notificación** (`app/ui/screens/home/`, `MainActivity.kt`, `GradusNavHost.kt`). *Esfuerzo sugerido:* medio-alto.
  - **Subpasos:** [x] 7a Inicio · [x] 7b abrir el curso desde el aviso, tests de «¡Hola!» y pase instrumentado.
  - Ampliar `HomeViewModel` combinando `EnrollmentsReader`, `CoursePauseStore`, `ReminderStore` y `Clock`: calcula `dueReminders` (ordenados por más atrasados/próximos) y pasa `pausedCourseIds` a `homeSummary`.
  - Nuevos componentes sin estado en `ui/screens/home/`:
    - `RemindersTodayCard` (o sección «Recordatorios de hoy» encima de «Continúa donde lo dejaste», oculta si no hay ninguno pendiente hoy, con número de cursos a repasar y toque directo al camino del curso).
    - Sección secundaria `PausedCoursesSection` («Cursos pausados») al final de `ScreenHome`, visible solo si hay cursos pausados, permitiendo abrir el curso para consultarlo o reanudarlo.
  - **Deep-link en `MainActivity` + `GradusNavHost`:** extraer `courseId` de `intent` (`onCreate` y `onNewIntent`), pasarlo como destino pendiente a `GradusNavHost` y navegar a `Route.Course(courseId)` sobre `Route.Home` solo cuando `start == StartState.SignedIn`, limpiando el evento tras consumirlo (no se reabre al girar pantalla ni si `SignedOut`).
  - Arreglar los 5 tests de `GradusNavHostStartTest` que buscan «¡Hola!» (Inicio cambió en `af42c3e`) y, si ya nadie lo usa, quitar el texto `home_hello`.
  - Previews claro/oscuro (Inicio con recordatorios hoy, con cursos pausados, solo cursos pausados, vacío).
  - **Tests mínimos:** `HomeViewModelTest` (recordatorios vencidos, excluye pausados y futuros, reactivo al practicar o pausar), tests JVM de textos (`HomeTextsTest`), tests de navegación/deep-link (`StartNavigation` / `GradusNavHost`) y pase instrumentado del Bloque C (`ScreenSettingsTest`, `ScreenCourseDetailTest`, `ScreenHomeTest`).
  - **Aceptación:** `:app:testDebugUnitTest`, `:app:lintDebug` y pase instrumentado del Bloque C en verde.

### Cierre

- [ ] **8. Batería completa, prueba manual en emulador y documentación**. *Esfuerzo sugerido:* medio.
  - **Subpasos:** [x] 8a batería y pruebas a mano · [ ] 8b documentación y cierre.
  - Ejecutar con `--rerun`:
    - `./gradlew :sharedLogic:testAndroidHostTest :sharedLogic:compileKotlinIosSimulatorArm64`
    - `./gradlew :app:testDebugUnitTest :app:lintDebug`
    - Pase instrumentado de todas las suites afectadas (Room migración v3→v4, WorkManager, Ajustes, Ficha, Inicio, Navegación).
  - Repetir el pase instrumentado de `data.progress`, `data.reminder` y `AppContainerTest` en un emulador con Android 10 (API 29): `@Upsert` y notificaciones aún no se han probado ahí.
  - **Prueba manual en emulador:**
    1. Activar recordatorio en un curso inscrito → diálogo de permiso `POST_NOTIFICATIONS` (probar aceptar y denegar).
    2. Cambiar algoritmo en Ajustes (`SM-2` → `Leitner` → `FSRS`) y hora preferida → comprobar persistencia al reabrir la app y actualización de la próxima fecha.
    3. Comprobar tarjeta «Recordatorios de hoy» en Inicio y notificación real disparada; tocar notificación con la app cerrada y con la app en segundo plano → abre el camino del curso y «atrás» vuelve a Inicio.
    4. Completar prueba de un módulo (aprobar y suspender) → desaparece de «Recordatorios de hoy» / reprograma fecha automáticamente.
    5. Pausar curso → desaparece de «Recordatorios de hoy» y «Continúa», aparece en «Cursos pausados» en Inicio, badge «Pausado» en ficha → reanudar vuelve a su sitio.
    6. Darse de baja de un curso con recordatorio → se borra limpiamente sin errores.
    7. Revisión en modo claro/oscuro, español/inglés y árbol de accesibilidad / TalkBack.
  - Actualizar [`docs/especificacion.md`](../especificacion.md) (§4.7 con los 3 algoritmos, §5 Inicio/Ajustes/Ficha corrigiendo también la mención obsoleta «sin valoraciones ni marcador», §8 Room v4) y [`docs/arquitectura-progreso.md`](../arquitectura-progreso.md) (`MIGRATION_3_4`, `ON DELETE CASCADE`, `paused`, `CoursePauseStore` y recordatorios).

## Progreso

- **2026-12-15:** Análisis de deuda técnica y funcionalidades pendientes completado. Decisiones D1–D10 acordadas con los estudiantes (SM-2 + Leitner + FSRS detrás de `ReminderScheduler` en Dominio, 100 % automático al hacer ejercicios sin botón manual, «Pausar curso» + `ON DELETE CASCADE` en `MIGRATION_3_4`, WorkManager + `POST_NOTIFICATIONS`, sin cambios en backend). Documento de planificación creado; **sin código modificado todavía**.
- **2026-12-15:** Paso 0 implementado y **aprobado en revisión cruzada**: `LanguageSetting.kt` (`@RequiresApi(TIRAMISU)` + chequeo `SDK_INT` explícito) e `InSpanishTest.kt` (`localContext: Context?` capturado y leído fuera del `@Composable`, sin `@Suppress`). Verificado `lint-results-debug.txt` posterior a la edición con **0 errores** y sin menciones a los ficheros tocados; `:app:testDebugUnitTest --rerun` y `:app:compileDebugAndroidTestKotlin` en verde. `InSpanishTest` queda pendiente de ejecutarse en el próximo pase de emulador.
- **2026-12-15:** Subpaso 1a implementado y **aprobado en revisión cruzada** (segunda ronda), con 47 tests en `course/reminder/`. Cada algoritmo cambia solo sus campos de `MemoryState` y las transiciones comunes (`remembered` / `forgotten`) acotan el intervalo a `1..36_500` días. `elapsedDays` es `Double` porque entre dos prácticas de días seguidos puede no pasar un día entero; solo lo usará FSRS.
- **2026-12-15:** Subpaso 1b implementado y **aprobado en revisión cruzada** (segunda ronda): 102 tests en `course/reminder/`, con los valores de referencia de FSRS calculados aparte. La revisión encontró dos fallos en la adaptación a SM-2 (un aprobado bajaba a 1 día tras un suspenso en FSRS, y con `easeFactor` mínimo el intervalo se quedaba en 1 día para siempre); se corrigieron deduciendo la fase del intervalo. Con esto queda cerrado el Paso 1.
- **2026-12-15:** Subpaso 2a implementado y **aprobado en revisión cruzada** (segunda ronda), con 35 tests nuevos. `CoursePauseStore.setPaused` no hace nada si el curso no está inscrito (la baja puede terminar justo al pulsar «Pausar»), y `HomeSummary.courses` sigue incluyendo los pausados para que `HomeViewModel` distinga «sin cursos» de «todos pausados». Algoritmo y hora se guardan solo en memoria en `SharedPreferencesSettingsStore` hasta el Paso 3.
- **2026-12-15:** Subpaso 2b implementado y **aprobado en revisión cruzada** (segunda ronda), con 76 tests nuevos (178 en `course/reminder/`). `SyncReminderSchedule` lee dentro de un `Mutex` para que dos sincronizaciones a la vez no dejen una alarma vieja, y `ChangeReminderTime` no pisa una fecha que haya cambiado entretanto. La revisión anotó carreras entre cambiar la hora y otra acción casi simultánea: se aceptan porque se corrigen solas en la siguiente práctica. **Con esto queda cerrado el Bloque A.**
- **2026-12-15:** Subpaso 3a implementado y **aprobado en revisión cruzada** (segunda ronda), con 5 tests JVM y 36 instrumentados en verde en Android 17. `ProgressDatabase` v4 queda congelada en `4.json`. La baja es ahora un solo `DELETE` de la inscripción: la cascada borra dominados y recordatorio, y los Flow siguen avisando. La revisión solo pidió reforzar tests (cruce simétrico de campos en el Mapper y lectura de filas con media pareja de FSRS). Falta probar en Android 10 (API 29), por ejemplo `@Upsert`: conviene hacerlo al cerrar el Bloque B.
- **2026-12-15:** Subpaso 3b implementado y **aprobado en revisión cruzada** (segunda ronda). `CourseReminderDao.updateIfEnrolled` comprueba la inscripción, lee y escribe en una sola transacción. `SessionStore.watchForUser` (`data/session/SessionFlow.kt`) es la función común para los `Flow` por usuario. Los nombres de `ReminderAlgorithm` quedan fijados por un test, porque se guardan en el móvil. Pase del Paso 3 en Android 17: 201 tests en `data.progress` y `data.reminder`, más `SharedPreferencesSettingsStoreTest` y `AppContainerTest`, en verde y con 0 errores de Lint. **Con esto queda cerrado el Paso 3.**
- **2026-12-15:** Subpaso 4a implementado y **aprobado en revisión cruzada** (segunda ronda), con 9 tests JVM y 21 instrumentados en verde en Android 17. Si vencen varios cursos sale un solo aviso con la lista, que abre la app sin `EXTRA_REMINDER_COURSE_ID`; con uno solo, lleva el extra. La comprobación de `POST_NOTIFICATIONS` con `ContextCompat` vale también antes de Android 13. La revisión corrigió una carrera en los tests: cancelar notificaciones es asíncrono. Que tras dos avisos de cursos distintos se abra el del segundo (`FLAG_UPDATE_CURRENT`) se probó a mano en el 8a.
- **2026-12-15:** Subpaso 4b implementado y **aprobado en revisión cruzada** (segunda ronda): `CourseCopyStore.loadCourse`, `WorkReminderScheduler` (`delayMillisUntil` hacia arriba y nunca negativo), `NotifyDueReminders`, `ReminderWorker`, `ReminderModule` y los accesos de `AppContainer`, que comparte una sola `RoomCourseCopyStore`. `NotifyDueReminders` avisa **antes** de `sync()`, porque el REPLACE cancela el propio worker. La prueba de extremo a extremo confirma que no se pierde ni el aviso ni la alarma siguiente. Tests nuevos en verde: 5 en `sharedLogic`, 29 en la JVM y 14 instrumentados. El pase instrumentado de lo afectado (48 tests en Android 17, con `AppContainerTest`, `WorkSyncRequesterTest` y `ProgressSyncWorkerTest`) también pasa, con 0 errores de Lint. La revisión solo pidió tests: que `loadCourse` propague los fallos del almacén y que `ReminderModule` use su reloj.
- **2026-12-15:** Subpaso 4c implementado y **aprobado en revisión cruzada** (primera ronda): `ReminderSyncLauncher` (en `appScope`; un fallo no cierra la app), `CourseReminderDao.deleteReminders` y `UserRemindersCleaner`, conectados en `StartViewModel`, `CourseDetailViewModel` y `DeleteAccountViewModel`. Pase de cierre: 2212 tests de `sharedLogic`, 1088 de `app` en la JVM y, en Android 17, 237 de `data.progress` y `data.reminder` más 42 de `SharedPreferencesSettingsStoreTest`, `AppContainerTest` e `InSpanishTest`; todo en verde y con 0 errores de Lint. Sin probar en Android 10, porque no hay emulador con API 29. Deuda anterior a esta tarea: si falla la limpieza local al eliminar la cuenta, la excepción se escapa y no se cierra la sesión. **Con esto queda cerrado el Bloque B.**
- **2026-12-15:** Paso 5 implementado y **aprobado en revisión cruzada** (segunda ronda): sección «Recordatorios» en Ajustes, entre Apariencia e Intereses. El diálogo de hora es un `AlertDialog` y no un `TimePickerDialog` porque el contenido de este no se desplaza en Material 3 1.4.0; el reloj va siempre en vertical y el botón de modo, encima. `TimeInput` ignora una hora fuera de rango y trata un campo vacío como 0: dos tests lo fijan por si cambia al actualizar Material 3. La revisión pidió botones de 48 dp y reforzar tests (giro, vuelta al reloj y 12 h). 46 tests JVM y 44 instrumentados en verde en Android 17, con 0 errores de Lint. Diálogo de hora revisado en horizontal y con letra al 200 %.
- **2026-12-15:** Subpaso 6a implementado y **aprobado en revisión cruzada** (primera ronda): `CourseDetailHeader.kt` baja de 403 a 109 líneas, repartido en `CourseOptionsMenu.kt`, `UnenrolledStats.kt`, `EnrolledProgress.kt` y `CourseDetailHeaderPreviews.kt`, sin cambios de comportamiento (comparado línea a línea con el original). 38 tests JVM y 23 instrumentados sin modificar, en verde en Android 17. `CourseOptionsMenu` también lo usa `DetailTabRow.kt`: la pausa tiene que llegar a los dos sitios. Queda para el 6b llevar `HeaderTopBar` a `CourseDetailHeader.kt`, su único usuario.
- **2026-12-15:** Subpaso 6b implementado y **aprobado en revisión cruzada** (segunda ronda): «Pausar curso» / «Reanudar curso» en los dos menús `⋮` de la ficha (cabecera y barra compacta) y `PausedBadge`, reutilizable en Inicio. `paused` solo es true si el curso está inscrito, y el estado cambia cuando avisa el Flow: dos toques muy seguidos piden lo mismo. `DetailStickyHeader` no tiene valores por defecto, para que olvidar conectar una lambda no compile. La revisión solo pidió tests. 54 tests JVM (16 de pausa) y 31 instrumentados de la ficha en verde en Android 17; Lint con 0 errores y 66 avisos.
- **2026-12-15:** Subpaso 6c implementado y **aprobado en revisión cruzada** (primera ronda, con cuatro retoques opcionales aplicados): tarjeta «Recordarme este curso» al principio de «Sobre el curso» (`detail/reminder/`, con su propio `CourseReminderViewModel`) y permiso `POST_NOTIFICATIONS` en `ui/navigation/CourseReminderPermission.kt`. Se pide solo al activar, y el recordatorio se guarda siempre. Al entrar, Android no distingue «nunca pedido» de «denegado para siempre»: sale «Permitir notificaciones» hasta que una respuesta diga «solo desde ajustes». `reminder_date_year_pattern` no lleva `translatable="false"`, porque cada idioma tiene su orden. 157 tests JVM (64 nuevos) y 51 instrumentados en verde en Android 17; Lint con 0 errores y 66 avisos. `CourseReminderPermission.kt` no tiene test automático: los estudiantes probaron a mano en Android 17 aceptar, denegar una y dos veces, activarlo desde ajustes y girar con el diálogo abierto.
- **2026-12-16:** Subpaso 6d implementado y **aprobado en revisión cruzada** (primera ronda, con los retoques opcionales aplicados); cierra el Paso 6. `PracticeRecorder` y `PracticeRecordLauncher` (patrón *Command* en `appScope`) y `ExerciseViewModel.recordIfFinished`, llamado desde `change()` para cubrir también «Entregar más tarde» en módulos sin prueba. Se anota una vez por intento, justo al pasar de «sin nota» a «con nota». Si falla la escritura, esa práctica se pierde y se conserva la fecha. Con SM-2 el primer aprobado da «mañana», la misma fecha que al activar: para ver el cambio a mano conviene usar FSRS. 170 tests JVM (24 nuevos) y 23 instrumentados de `AppContainerTest` en verde; Lint con 0 errores y 66 avisos. La prueba a mano se hizo en el 8a.
- **2026-12-16:** Subpaso 7a implementado y **aprobado en revisión cruzada** (primera ronda, con tres de los cuatro retoques opcionales): «Recordatorios de hoy» encima de «Continúa» y «Cursos pausados» al final. Un curso vencido sale también en su sección normal, y uno terminado también puede vencer. Un curso pausado abre su ficha (`Route.CourseDetail`), donde se reanuda; el resto abre su camino (`Route.Course`). Un curso que falló al cargar se vuelve a pedir con cada cambio, pero `onResume` no descarga nunca. No hay test de que las filas no digan «Pausado»: `CourseProgressRow` usa `clearAndSetSemantics` y ese test pasaría siempre. 128 tests JVM (20 nuevos) y 41 instrumentados de Inicio (11 nuevos) en verde en Android 17; Lint con 0 errores y 66 avisos. La prueba a mano se hizo en el 8a.
- **2026-12-16:** Subpaso 7b implementado y **aprobado en revisión cruzada** (segunda ronda); cierra el Paso 7 y el Bloque C: `Intent.reminderCourseId()` (solo acepta ids `[A-Za-z0-9-]{1,64}`, porque `MainActivity` está exportada y con «..» se pediría otra dirección del servidor: lo encontró la revisión; sin extra, con otra forma o desde «Recientes» → null), `PendingCourseViewModel` (vive con la Activity), regla pura `pendingCourseAction` (`Keep` / `Discard` / `Open(courseId)`) y `openCourseOverHome` (pila siempre `[Home, Course]`, cierra también un ejercicio a medias). `GradusNavHost` consume el curso una sola vez; sin cambios en el manifest. Los 5 tests de «¡Hola!» ahora comprueban la pestaña «Inicio» (`NavHostTestSupport.kt`) y se quita `home_hello`. 190 tests JVM y, en Android 17, pase instrumentado del Bloque C en verde (180 + 38; tras la corrección de la revisión se repitieron solo navegación, 22, y los tests del aviso, 20); Lint con 0 errores y 65 avisos. El aviso real se probó a mano en el 8a.
- **2026-12-16:** Subpaso 8a, batería completa en verde: 2212 tests de `sharedLogic` (y compila para iOS), 1251 de `app` en la JVM, 931 instrumentados en Android 17 y, por primera vez, 486 en **Android 10 (API 29)**: datos, recordatorios, navegación, Inicio, Ajustes y ficha. Lint con 0 errores y 65 avisos. La suite entera encontró un test atrasado desde el 3a: `RoomCourseCopyStoreTest` esperaba la versión 3 de la base de datos; ahora comprueba la 4 y la tabla `course_reminders` (repetida solo esa clase, 8 tests). Los estudiantes hicieron además las pruebas a mano en el emulador, y todo fue bien: práctica aprobada y suspendida con FSRS, pausar y reanudar, «Recordatorios de hoy», y dos avisos reales de cursos distintos (con la app cerrada y en segundo plano), que abren cada uno su curso. De ahí salió la mejora de interfaz de «Mejoras futuras». **Con esto queda cerrado el 8a.**

## Mejoras futuras

- **Ver el próximo recordatorio sin buscar el curso** (tarea aparte, con su diseño en Figma). Hoy la fecha, el recordatorio y la pausa solo están en la ficha, y a la ficha de un curso activo solo se llega desde Buscar: Inicio y «Continúa» abren el camino. Ideas, sin decidir todavía:
  - En el camino, una línea bajo el título («Próximo repaso: mañana · 23:00») que abra la ficha.
  - En Inicio, la fecha en la tarjeta «Continúa» y en las filas de «Tus cursos».
  - La ficha sigue siendo el único sitio donde se cambia algo, para no tener dos interruptores de lo mismo.
- **Sincronizar entre dispositivos** los recordatorios, la pausa, el algoritmo y la hora preferida. Hoy son locales del móvil; haría falta ampliar `POST /api/progress/sync` o un servicio nuevo en `backend/`.

## Siguiente paso

**Subpaso 8b (cierre):** actualizar `especificacion.md` y `arquitectura-progreso.md`, y cerrar este documento.
