# Mejoras de UX de recordatorios (Inicio, camino, ficha) y cierre de sesión al eliminar cuenta

Rama: `dev/reminders-ux` (desde `develop` en `497e3a4`, tras integrar `dev/my-courses-polish`). Módulo: `app/` (Compose + Material 3 + Navigation). Sin cambios en `backend/` ni en `sharedLogic/`.

Estado: **Terminada salvo pruebas manuales** — Pasos 1-5 revisados (2026-12-20); guía de pruebas manuales pospuesta; pendiente de integrar en `develop` (lo hacen los estudiantes).

Referencias: [`recordatorios.md`](recordatorios.md) (funcionalidad base y «Mejoras futuras»), [`../analisis-valoraciones-y-deuda.md`](../analisis-valoraciones-y-deuda.md) (deudas II.3.5 y II.3.6), [`../especificacion.md`](../especificacion.md) (§4.7 y §5).

---

## Relevo

- **Tarea terminada salvo pruebas manuales (2026-12-20).** Commits: Paso 1 `e9c94ae`, Paso 2 `1111f96`, Paso 3 `120875f`, Paso 4 `d053c65`; el Paso 5 (documentación) lo commitean los estudiantes.
- **Baterías finales:** JVM 1348/1348, Lint 0 errores y 0 avisos nuevos, instrumentados 980/980 en API 37 (Pixel 9a).
- **Pendiente, por orden:** (1) hacer la Guía de pruebas manuales (TalkBack: que la píldora, el enlace de Ajustes y «Completado» lean solo su frase; letra 2×); (2) migrar `CourseGuidePromptResourcesTest` a `ui/testing/StringResourceTestHelper.kt`; (3) deuda `II.3.8`; (4) suite instrumentada en API 29.
- **Siguiente paso:** integrar `dev/reminders-ux` en `develop` (lo hacen los estudiantes).

---

## Acuerdos de flujo y selección de modelos

- **Ciclo estricto por paso (`AGENTS.md` §2):** el Orquestador genera el prompt del **Implementador** → el Implementador entrega una **propuesta breve** sin editar código → el usuario y el Orquestador la revisan y aprueban → el Implementador aplica el cambio y pasa tests filtrados → el Orquestador genera el prompt del **Revisor** → el Revisor audita el diff real.
- **Casillas y Relevo:** el Implementador anota su entrega en «Progreso» como **«pendiente de revisión»** (sin marcar `[x]`); el Revisor marca `[x]` al aprobar y reescribe «Relevo» y «Siguiente paso».
- **Permisos especiales (`AGENTS.md` §9):** nunca hacer commits, push ni cambios de rama; pedir OK explícito antes de borrar/mover/renombrar ficheros o tocar Gradle, `AndroidManifest.xml`, `Color.kt` o `Theme.kt`.
- **Tests filtrados por paso, cierre agrupado:** en Pasos 1–4 solo `:app:testDebugUnitTest --tests ...`, `:app:compileDebugAndroidTestKotlin` (y `:app:lintDebug` al tocar recursos/APIs Android). Nunca `--rerun` en pasos intermedios. En Paso 5, batería completa + `adb shell am instrument` en emulador (no `connectedDebugAndroidTest` para no desinstalar la app).
- **Asignación de modelos (elegir siempre el mínimo que garantice la calidad):**
  - **`Gemini Helium`** (`Low` / `Medium`): cambios mecánicos pequeños, documentación de cierre (Paso 5) y revisiones estructurales simples.
  - **`Gemini 4 Neon`** (`Low` / `Medium` / `High`): implementación principal de ViewModels, Compose, textos `UiText` ES/EN, cableado de navegación y tests JVM/instrumentados (Pasos 1–4), y revisiones estándar.
  - **`Sonnet 5.5`** (`Medium` / `High`): revisiones exigentes (Pasos 2–4: accesibilidad/TalkBack, zonas táctiles 48 dp, navegación a ficha y Ajustes, `CancellationException`, formatos de fecha y `onResume`) o implementación con detalles sutiles.
  - **`Opus 5.5`** (`Medium` / `High`): solo bajo excepción (bugs sutiles, rebotes de revisión o problemas complejos).

---

## Objetivo

1. Hacer visible el **próximo recordatorio** y el acceso a la **ficha del curso** sin tener que buscar el curso en Buscar: en la tarjeta «Continúa donde lo dejaste» de Inicio y en la cabecera del camino del curso (con botón `ⓘ` y píldora clicable).
2. Completar el pulido de la ficha según los mockups aprobados: icono de campana y acceso directo «Cambiar en Ajustes ›» en la tarjeta de recordatorio, y estado visual **«✓ Completado»** cuando el curso está al 100 %.
3. Corregir el bug **II.3.6** en `DeleteAccountViewModel` para garantizar el cierre de sesión aunque falle la limpieza local tras eliminar la cuenta en el servidor.

## Alcance

- **Bug `II.3.6`:** aislamiento de fallos en `DeleteAccountViewModel.delete` (preservando `CancellationException`) + tests JVM.
- **Iconos vectoriales nuevos (Material Symbols, sin dependencias):** `ic_notifications.xml` (campana, Paso 2) e `ic_info.xml` (`ⓘ`, Paso 3; lo generan los estudiantes con Vector Asset).
- **Inicio:** mostrar el próximo recordatorio del curso en `ContinueCard` (a la derecha de «X de Y conceptos dominados») + TalkBack + previews + tests.
- **Camino (`ScreenCourse` / `CourseHeader` / `CourseViewModel`):** botón circular `ⓘ` arriba a la derecha (abre `Route.CourseDetail`) y píldora clicable bajo la barra (`Recordatorio: … ›` / `Pausado ›` / oculta si desactivado), refrescando la fecha en `onResume`.
- **Ficha (`CourseReminderCard` / `EnrolledProgress`):** icono campana + enlace «Lo calcula tu método de repaso · Cambiar en Ajustes ›» hacia la pestaña Ajustes; cabecera «✓ Completado» cuando `totalModules > 0 && masteredCount == totalModules`.
- **Cierre:** textos ES/EN, previews claro/oscuro, batería JVM + Lint + `adb shell am instrument`, checklist manual y actualización de `docs/especificacion.md` y `docs/analisis-valoraciones-y-deuda.md`.

## Fuera de alcance

- Cambiar «Ir al curso →» por «Repasar →» en la ficha (decisión explícita del usuario: se mantiene «Ir al curso →»).
- Añadir fecha de recordatorio o rediseñar las filas de «Tus cursos» (`CourseProgressRow`) en Inicio.
- Añadir formato relativo «dentro de N días» (se reutiliza el formato actual de `CourseReminderTexts`: `hoy`, `mañana` o fecha del calendario).
- Sincronización de recordatorios/pausa con el backend (`3a`/`3b`), cambios en `backend/` o `sharedLogic/`, dependencias nuevas o cambios en `Color.kt`/`Theme.kt`.

---

## Decisiones acordadas (2026-12-20)

- **D1. `DeleteAccountViewModel` (`II.3.6`):** tras `DeleteAccountOutcome.Deleted`, `clearUserDrafts.clearForUser(...)` y `clearUserReminders.clearForUser(...)` corren en bloques independientes que capturan cualquier fallo que **no** sea `CancellationException` (relanzándola siempre), de modo que un fallo en uno no impida ni la otra limpieza ni `signOut.signOut()` ni pasar a `DeleteAccountState.LoggedOut`.
- **D2. Inicio (`ContinueCard`):**
  - El curso de «Continúa donde lo dejaste» nunca está pausado (`homeSummary` excluye pausados).
  - Si tiene recordatorio activado, en la misma fila que «X de Y conceptos dominados» (a la derecha, encima de la barra de progreso) se muestra `ic_notifications` (decorativo) + texto corto reutilizando `CourseReminderTexts`:
    - Pendiente (`now >= nextDueAt`): etiqueta corta de pendiente hoy (p. ej. «Hoy» / «Toca hoy» — coherente con `reminder_today` / `reminder_course_due`).
    - Futuro (`now < nextDueAt`): «Hoy · 19:00» / «Mañana · 19:00» / fecha · hora (con inicial en mayúscula si va al principio de la etiqueta, como en el mockup `Hoy · 19:00`).
  - Si el recordatorio está desactivado (o no existe), no se dibuja nada en ese lado.
  - `continueDescription(...)` añade la frase del recordatorio para TalkBack (sin leer símbolos).
  - `CourseProgressRow` («Tus cursos») no cambia.
- **D3. Camino del curso (`CourseHeader`, `ScreenCourse`, `CourseViewModel`):**
  - **Botón `ⓘ` arriba a la derecha:** mismo patrón 44 dp visible / 48 dp táctil que `BackButton` (`FormTopBar.kt`), con `contentDescription` accesible («Información del curso» / «Course info»). Abre `Route.CourseDetail(courseId)` (protegido con `dropUnlessResumed`). Si se extrae un `CircleIconButton` común en `FormTopBar.kt`, `BackButton` lo reutiliza sin cambiar su comportamiento ni su firma pública.
  - **Píldora bajo la barra de progreso** (zona táctil ≥ 48 dp, abre también `Route.CourseDetail(courseId)`):
    - Curso pausado → `ic_pause` + «Pausado» + `ic_chevron_right`.
    - Recordatorio activado y no pausado → `ic_notifications` + «Recordatorio: <fecha/hora o pendiente>» (como en mockup: `Recordatorio: hoy · 19:00 ›`) + `ic_chevron_right`.
    - Recordatorio desactivado y no pausado → **oculta** (no ocupa espacio; el botón `ⓘ` siempre permite abrir la ficha).
  - `CourseViewModel` recibe `ReminderStore`, `CoursePauseStore` y `Clock` (con valores por defecto en constructor si ayuda a tests existentes, pero **sin valores por defecto en `factory`** para que producción no olvide ninguno), y expone `onResume()` conectado con `LifecycleResumeEffect` en `MainNavGraph.kt` para recalcular `now` al volver de la ficha o de otro día.
- **D4. Ficha del curso (`CourseReminderCard` y `EnrolledProgress`):**
  - `CourseReminderCard`: icono `ic_notifications` (en lugar de `ic_schedule`) + línea secundaria *«Lo calcula tu método de repaso · Cambiar en Ajustes ›»* con acción `onOpenSettings` (zona táctil ≥ 48 dp) conectada desde `CourseDetailDestination` → `MainNavGraph` mediante `navigateToTab(TopLevelDestination.SETTINGS)` (para cambiar limpiamente a la pestaña Ajustes sin duplicar barras).
  - `EnrolledProgress`: nueva propiedad `CourseDetailState.Ready.isCompleted` (`totalModules > 0 && masteredCount == totalModules`). Cuando es `true`, sustituye el bloque «Tu progreso / 100 %» + `LinearProgressIndicator` por un icono circular `EstadoDominado` con `ic_check`; el texto «Completado» en `onSurface` por contraste; junto a **«Completado»** y «X de X módulos dominados».
  - `ctaButtonText(...)` y el botón inferior **no cambian** («Ir al curso →»).
- **D5. Reutilización de formateadores de fecha:** `ReminderDateFormat`, `deviceReminderDateFormat()`, `reminderDayText` y `reminderTimeText` ya viven en `ui/screens/detail/reminder/CourseReminderTexts.kt` y `CourseReminderCard.kt`. Se pueden reutilizar directamente haciéndolos públicos/internos accesibles (sin mover ficheros salvo permiso explícito del usuario).

---

## Mapa de ficheros (verificado)

**Código (`app/src/main/java/es/ulpgc/pamn/dominio/`):**
- `ui/screens/settings/DeleteAccountViewModel.kt` (l. 73-95, caso `DeleteAccountOutcome.Deleted`).
- `ui/screens/home/HomeViewModel.kt` (ya combina `enrollments`, `pauses`, `reminders` y `clock`) · `HomeUiBuilder.kt` (`buildHomeUi`, l. 28-38) · `HomeTexts.kt` · `ContinueCard.kt` (l. 54-100) · `ScreenHome.kt` · `HomePreviewData.kt` · `HomeRemindersPreviews.kt`.
- `ui/navigation/HomeRoute.kt` · `MainNavGraph.kt` (`Route.Course`, l. 88-126; `courseDetailDestination`, l. 186; `navigateToTab`, l. 210-216) · `CourseDetailDestination.kt`.
- `ui/components/FormTopBar.kt` (`BackButton`, l. 43-62) · `ui/components/CourseHeader.kt` (solo lo usa `ScreenCourse.kt`).
- `ui/screens/course/CourseViewModel.kt` · `ScreenCourse.kt` · `CourseNoticeMessages.kt`.
- `ui/screens/detail/CourseDetailState.kt` · `CourseDetailHeader.kt` · `EnrolledProgress.kt` · `CourseDetailHeaderPreviews.kt`.
- `ui/screens/detail/reminder/CourseReminderState.kt` (`CourseReminderStatus`: `Off`, `Muted`, `Due`, `Next`) · `CourseReminderTexts.kt` · `CourseReminderCard.kt` (`deviceReminderDateFormat`, l. 90-96) · `CourseReminderActions.kt` · `CourseReminderCardPreviews.kt`.
- Recursos: `app/src/main/res/drawable/` (añadir `ic_notifications.xml` e `ic_info.xml`), `app/src/main/res/values/strings.xml` y `values-en/strings.xml`.

**Tests existentes:**
- JVM: `DeleteAccountViewModelTest.kt` · `HomeViewModelTest.kt` · `HomeViewModelRemindersTest.kt` · `HomeTextsTest.kt` · `CourseViewModelTest.kt` · `CourseViewModelGateTest.kt` · `CourseDetailTextsTest.kt` · `CourseReminderTextsTest.kt` · `CourseReminderStateTest.kt`.
- Instrumentados: `ContinueCardTest.kt` · `ScreenHomeTest.kt` · `ScreenHomeRemindersTest.kt` · `CourseInEnglishTest.kt` · `ModuleSheetTest.kt` · `CourseReminderCardTest.kt` · `ScreenCourseDetailTest.kt` · `ScreenCourseDetailPauseTest.kt`.

---

## Plan de tareas

- [x] **Paso 1 — Bug `II.3.6`: cierre de sesión seguro en `DeleteAccountViewModel`.**
  - Aislar fallos de `clearUserDrafts` y `clearUserReminders` en `DeleteAccountViewModel.delete` (caso `Deleted`), relanzando siempre `CancellationException`, de forma que `signOut()` y `LoggedOut` se ejecuten siempre (D1).
  - **Tests mínimos (en `DeleteAccountViewModelCleanupTest`, fichero nuevo junto a `DeleteAccountViewModelTest`):** falla `clearUserDrafts` → ejecuta `clearUserReminders` y `signOut()`; falla `clearUserReminders` → ejecuta `signOut()`; fallan ambos → ejecuta `signOut()`; `CancellationException` en cualquiera de los dos se propaga y NO llama a `signOut()`.
  - **Aceptación:** `./gradlew :app:testDebugUnitTest --tests "es.ulpgc.pamn.dominio.ui.screens.settings.DeleteAccountViewModel*"` (ambas clases) en verde y sin avisos nuevos.

- [x] **Paso 2 — Iconos vectoriales + próximo recordatorio en `ContinueCard` (Inicio).**
  - Añadir `ic_notifications.xml` en `res/drawable/` (vector Material Symbols; `ic_info.xml` pasa al Paso 3).
  - Exponer el recordatorio activo del curso de `continueWith` en `HomeUiState` / `buildHomeUi` (`HomeViewModel` ya lee `reminders` y `clock`).
  - Pintar en `ContinueCard` la etiqueta de recordatorio con `ic_notifications` a la derecha de «X de Y conceptos dominados» (D2), actualizar `continueDescription(...)` para TalkBack, textos ES/EN y previews claro/oscuro (con recordatorio hoy, futuro, vencido y sin recordatorio).
  - **Tests mínimos:** JVM (`HomeViewModelRemindersTest`, `HomeTextsTest`) + instrumentados (`ContinueCardTest`, `ScreenHomeRemindersTest` — ES/EN, TalkBack, oculto sin recordatorio).
  - **Aceptación:** `./gradlew :app:testDebugUnitTest --tests "es.ulpgc.pamn.dominio.ui.screens.home.*" :app:compileDebugAndroidTestKotlin :app:lintDebug` en verde (0 errores).

- [x] **Paso 3 — Camino del curso: botón `ⓘ` y píldora de recordatorio/pausa hacia la ficha.**
  - Añadir `ic_info.xml` en `res/drawable/` (Material Symbols Rounded, misma estructura que `ic_notifications.xml`; generado por los estudiantes con Vector Asset).
  - Añadir botón circular `ⓘ` (44/48 dp, como `BackButton`) arriba a la derecha de `CourseHeader` y píldora clicable bajo la barra (`Pausado ›` / `Recordatorio: … ›` / oculta si desactivado, ≥ 48 dp), ambos llamando a `onOpenDetail` (D3).
  - Ampliar `CourseUiState` y `CourseViewModel` con `ReminderStore`, `CoursePauseStore`, `Clock` y `onResume()`; conectar `onOpenDetail` (`Route.CourseDetail(route.courseId)`) y `LifecycleResumeEffect` en `MainNavGraph.kt`.
  - Textos ES/EN, TalkBack, `@LightDarkPreviews` (sin recordatorio, con recordatorio hoy/futuro/vencido, pausado).
  - **Tests mínimos:** JVM (`CourseViewModelTest` con recordatorio activo, desactivado, pausado y `onResume`; textos puros del camino) + instrumentados (cabecera del camino: botón `ⓘ` ≥ 48 dp, píldora visible/oculta según estado ≥ 48 dp, clics, ES/EN).
  - **Aceptación:** `./gradlew :app:testDebugUnitTest --tests "es.ulpgc.pamn.dominio.ui.screens.course.*" :app:compileDebugAndroidTestKotlin :app:lintDebug` en verde (0 errores).

- [x] **Paso 4 — Ficha del curso: campana + «Cambiar en Ajustes ›» y cabecera «✓ Completado».**
  - En `CourseReminderCard`: usar `ic_notifications` y añadir la línea *«Lo calcula tu método de repaso · Cambiar en Ajustes ›»* con `onOpenSettings` (≥ 48 dp) conectado en `CourseDetailDestination` / `MainNavGraph` a `navigateToTab(TopLevelDestination.SETTINGS)` (D4).
  - En `CourseDetailState.Ready` + `EnrolledProgress`: añadir `isCompleted` y mostrar el bloque `✓ Completado` + «X de X módulos dominados» cuando esté al 100 % (sin cambiar «Ir al curso →»).
  - Textos ES/EN, TalkBack, `@LightDarkPreviews` (curso completado claro/oscuro y tarjeta con enlace a Ajustes).
  - **Tests mínimos:** JVM (`CourseDetailTextsTest` / `CourseDetailState` `isCompleted` con 0/0, parcial y completo; `CourseReminderTextsTest`) + instrumentados (`CourseReminderCardTest` clic en «Cambiar en Ajustes» ≥ 48 dp; `ScreenCourseDetailTest` estado completado muestra «Completado», oculta barra y mantiene «Ir al curso», ES/EN).
  - **Aceptación:** `./gradlew :app:testDebugUnitTest --tests "es.ulpgc.pamn.dominio.ui.screens.detail.*" :app:compileDebugAndroidTestKotlin :app:lintDebug` en verde (0 errores).

- [x] **Paso 5 — Cierre de rama, emulador y documentación.**
  - Baterías automáticas y documentación hechas; pruebas manuales pospuestas (ver la guía).
  - Batería completa JVM + Lint: `./gradlew :app:testDebugUnitTest :app:lintDebug`.
  - Pase instrumentado en emulador con `adb shell am instrument` sobre las suites afectadas (`home`, `course`, `detail`, `navigation`).
  - Checklist manual para los estudiantes: claro/oscuro, ES/EN, TalkBack, Inicio → recordatorio en «Continúa», Camino → botón `ⓘ` y píldora abren la ficha (y al activar/pausar en la ficha y volver se refleja al instante), Ficha → «Cambiar en Ajustes ›» lleva a Ajustes y curso al 100 % muestra «✓ Completado».
  - Actualizar [`../especificacion.md`](../especificacion.md) (§5 Inicio, Camino y Ficha) y [`../analisis-valoraciones-y-deuda.md`](../analisis-valoraciones-y-deuda.md) (marcar II.3.5 y II.3.6 como resueltos).

---

## Guía de pruebas manuales

**Pospuesta (2026-12-20)** por decisión de los estudiantes. Las casillas siguen sin marcar: está pendiente hacerla en el emulador antes de entregar.

- [ ] **Aspecto e idioma (Inicio, Camino y Ficha):** revisar las tres pantallas en tema claro y oscuro, y en español e inglés (ES/EN), comprobando textos, iconos y alineación.
- [ ] **Inicio — tarjeta «Continúa donde lo dejaste»:** comprobar los cuatro casos del curso destacado: recordatorio para **hoy**, para **mañana**, **pendiente** y **sin recordatorio** (no aparece fila de recordatorio).
- [ ] **Camino — botón `ⓘ` y píldora:** comprobar que tanto `ⓘ` como la píldora abren la ficha del curso; pausar/reanudar o activar/desactivar el recordatorio en la ficha, volver atrás y verificar que la píldora cambia al instante (y desaparece si no está pausado y el recordatorio está desactivado).
- [ ] **Ficha — enlace a Ajustes y navegación:** pulsar «Cambiar en Ajustes ›» y comprobar que abre la pestaña Ajustes; pulsar atrás para volver a Inicio y, al volver a la pestaña de origen, comprobar que la ficha se recupera.
- [ ] **Ficha — curso completado:** abrir la ficha de un curso al 100 % (con al menos un módulo) y verificar que muestra **«✓ Completado»** manteniendo el botón inferior **«Ir al curso →»**.
- [ ] **TalkBack:** activar TalkBack y comprobar que la píldora del camino, «Cambiar en Ajustes ›» y «✓ Completado» leen **solo** su frase descriptiva (sin repetir el texto visible), y que la tarjeta «Continúa» lee la frase del recordatorio.
- [ ] **Letra 2× (Ajustes del sistema → Tamaño de fuente):** subir el tamaño de fuente al 200 % y comprobar en Inicio, Camino y Ficha que nada se corta ni se monta.

---

## Progreso

- **2026-12-20:** Documento de tarea creado en `dev/reminders-ux` (`497e3a4`). Decisiones D1–D5 cerradas con los mockups; sin código modificado todavía.
- **2026-12-20:** Paso 1 implementado (revisado): limpiezas locales aisladas con `attempt` en `DeleteAccountViewModel` (captura `Exception`, relanza `CancellationException`) y 5 tests nuevos en `DeleteAccountViewModelCleanupTest.kt`.
- **2026-12-20:** Paso 2 implementado (**revisado**) (corrección tras la 1.ª revisión: `FlowRow` con `SpaceBetween` para letra grande, preview EN 2× con fecha larga en claro/oscuro y test instrumentado con `fontScale = 2f`): recordatorio activo del curso de «Continúa donde lo dejaste» (`ContinueReminder` + `continueReminderOf` reutilizando `CourseReminderState.status`, `reminderDayText(..., capitalized = true)` con recursos ES/EN en mayúscula, `continueReminderText` / `continueReminderDescription` sin símbolos para TalkBack, fila con `FlowRow`, `ic_notifications` y `onSurfaceVariant` en `ContinueCard` + `ScreenHome`, previews claro/oscuro y tests JVM e instrumentados).
- **2026-12-20:** Paso 3 implementado (**revisado**) (corrección tras la 1.ª revisión: se quitó `clearAndSetSemantics` de la píldora para que texto y chevron existan en el árbol sin fusionar, píldora movida a `CourseHeaderStatusPill.kt`, onda recortada a la `Surface` con `interactionSource` compartido, aserción de `ContentDescription` exacta y `loadStrings` con alternativa `File("app", …)`): botón circular `ⓘ` (extrayendo `CircleIconButton` reutilizado por `BackButton`) y píldora clicable de pausa/recordatorio en `CourseHeader` / `CourseHeaderStatusPill` (`CourseHeaderPill` + `courseHeaderPillOf` + `CourseHeaderTexts` con textos ES/EN y TalkBack sin símbolos, `weight(1f, fill = false)` con `maxLines = 2` para letra 2× y zona táctil ≥ 48 dp), `CourseViewModel` con `CoursePauseStore`, `ReminderStore`, `Clock` y `onResume()` (sin defaults en `factory`), cableado en `ScreenCourse` y `MainNavGraph` (`dropUnlessResumed` + `LifecycleResumeEffect`), previews claro/oscuro/EN 2× y tests JVM e instrumentados.
- **2026-12-20:** Paso 4 implementado (**revisado**) (corrección tras la 1.ª revisión: `modifier` en `CompletedProgress`, `InProgressBlock` y `ReviewMethodSettingsLink`; `onOpenSettingsTab` en toda la cadena de navegación; test JVM de que el enlace formateado contiene la acción en ES/EN; helper común `StringResourceTestHelper.kt` en los tres tests de textos): sub-paso 4a (`CourseDetailState.Ready.isCompleted`, `completedProgressDescription`, bloque `CompletedProgress` en `EnrolledProgress` con círculo `EstadoDominado` + `ic_check` en `TextoSobreOscuro`, título «Completado» en `onSurface`, TalkBack fusionado en una frase y previews claro/oscuro) y sub-paso 4b (`ic_notifications` + `ReviewMethodSettingsLink` en `CourseReminderCard` controlado por `CourseReminderStatus.showsSettingsLink`, `onOpenSettingsTab` en `CourseReminderActions` sin tocar `onOpenSettings`, cableado con `dropUnlessResumed` hasta `MainNavGraph.navigateToTab(TopLevelDestination.SETTINGS)` pasando por `CourseDetailDestination` y `CourseReminderPermission`, textos ES/EN, previews claro/oscuro/EN 2× y tests JVM e instrumentados compilados).
- **2026-12-20:** Paso 5 implementado (**revisado (pruebas manuales pospuestas)**): batería completa JVM 1348/1348 OK (95 clases), Lint con 0 errores y 67 avisos (+ 2 *hints*, 0 avisos nuevos), y suite instrumentada completa en emulador `Pixel_9a(AVD)` (Android 17, API 37) 980/980 OK con `adb shell am instrument` (ejecutada solo en API 37, sin pasar en API 29). Actualizados `especificacion.md` (§5), `analisis-valoraciones-y-deuda.md` (II.3.5 y II.3.6 resueltos, deuda nueva II.3.8 por contraste 4.29 en `course_progress` de `CourseHeader.kt`) y `recordatorios.md`, y añadida la `Guía de pruebas manuales`.

## Siguiente paso

Integrar `dev/reminders-ux` en `develop` (lo hacen los estudiantes). Antes de entregar, hacer la Guía de pruebas manuales.
