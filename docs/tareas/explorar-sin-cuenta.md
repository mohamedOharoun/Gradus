# Explorar cursos sin cuenta (modo invitado, 2.3)

Rama: `dev/guest-browsing` (desde `develop` en `e481053`). Módulo: `app/` (Compose + Material 3 + Navigation). Sin cambios en `backend/` ni en `sharedLogic/`.

Estado: **terminada** — Pasos 1 a 4 revisados (`APROBADO`) y prueba manual hecha sin fallos (2026-12-21).

Referencias: [`../especificacion.md`](../especificacion.md) (§5 Bienvenida, Buscar y Ficha), [`buscar-cursos.md`](buscar-cursos.md), [`mejora-busqueda-filtros.md`](mejora-busqueda-filtros.md), [`ficha-e-inscripcion-curso.md`](ficha-e-inscripcion-curso.md) y [`valoraciones-app.md`](valoraciones-app.md).

---

## Relevo

*Se **reescribe** al cerrar cada paso; nunca se acumula (máx. ~10 líneas).*

- **Hecho (2026-12-21):** modo invitado completo en `dev/guest-browsing`: Bienvenida → `Route.GuestSearch` (botón atrás, sin barra inferior ni «Tus etiquetas») → `Route.GuestCourseDetail` («Inicia sesión para inscribirte», opiniones de solo lectura) → Login → Inicio, todo fuera de `Route.Main`.
- **Verificado:** JVM 1370/1370, `lintDebug` sin errores ni avisos en líneas de la rama, emulador en verde (`FilterSheetTest` 66/66, `GradusNavHostGuestTest` 10/10) y prueba manual hecha sin fallos.
- **Docs:** `docs/especificacion.md` §5 (Bienvenida, Buscar, Ficha) actualizada.
- **Fuera de alcance (no hecho):** `backend/` y `sharedLogic/` sin cambios; sin inscripción, valoración ni recordatorio en modo invitado; tras iniciar sesión no se vuelve al curso.
- **Siguiente paso:** integrar la rama en `develop` (lo hacen los estudiantes).

---

## Acuerdos de flujo y selección de modelos

- **Ciclo estricto por paso (`AGENTS.md` §2):** el Orquestador genera el prompt del **Implementador** → el Implementador entrega una **propuesta breve** sin editar código → el usuario y el Orquestador la revisan y aprueban → el Implementador aplica el cambio y pasa tests filtrados → el Orquestador genera el prompt del **Revisor** → el Revisor audita el diff real.
- **Casillas y Relevo:** el Implementador anota su entrega en «Progreso» como **«pendiente de revisión»** (sin marcar `[x]`); el Revisor marca `[x]` al aprobar y reescribe «Relevo» y «Siguiente paso».
- **Permisos especiales (`AGENTS.md` §9):** nunca hacer commits, push ni cambios de rama; pedir OK explícito antes de borrar/mover/renombrar ficheros o tocar Gradle, `AndroidManifest.xml`, `Color.kt` o `Theme.kt`.
- **Tests filtrados por paso, cierre agrupado:** en Pasos 1–3 solo `:app:testDebugUnitTest --tests "<paquete>" :app:compileDebugAndroidTestKotlin` (y `:app:lintDebug` al tocar recursos/UI). Nunca `--rerun` en pasos intermedios. En Paso 4, batería completa + `adb shell am instrument` en emulador (no `connectedDebugAndroidTest`).
- **Asignación de modelos (elegir siempre el mínimo que garantice calidad máxima):**
  - **`Gemini Helium`** (`Low` / `Medium`): cambios mecánicos pequeños, documentación de cierre (Paso 4) y revisiones estructurales simples.
  - **`Gemini 4 Neon`** (`Low` / `Medium` / `High`): implementación principal de Compose, textos `UiText` ES/EN, rutas/destinos y tests JVM/instrumentados (Pasos 1–3), y revisiones estándar.
  - **`Sonnet 5.5`** (`Medium` / `High`): revisiones exigentes (Pasos 2–3: navegación raíz sin romper `StartNavigation` / 401 / `enterHome()`, TalkBack, zonas ≥ 48 dp, ausencia total de llamadas con sesión en modo invitado).
  - **`Opus 5.5`** (`Medium` / `High`): solo bajo excepción (problemas complejos o rebotes de revisión).

---

## Objetivo

Conectar el último botón sin acción de la pantalla de Bienvenida (**«Explorar cursos sin cuenta»**) para que cualquier persona sin cuenta pueda buscar, filtrar y ordenar cursos del catálogo, abrir la ficha de un curso (incluida la pestaña «Opiniones» en solo lectura) e ir directamente a iniciar sesión si desea inscribirse, alineando además la app con lo documentado en `README.md`.

## Alcance

- Adaptar `ScreenSearch`, `FilterSheet`, `FilterSheetContent` y `TagFilterSection` para soportar `onBack` opcional (`BackButton`) y ocultar «Tus etiquetas» / «Personalizar mis etiquetas ›» (`showPreferredTags = false`).
- Adaptar `ScreenCourseDetail` y `CourseDetailTexts` para modo invitado (`isGuest = true`: botón inferior «Inicia sesión para inscribirte» / «Log in to enroll»).
- Añadir rutas `Route.GuestSearch` y `Route.GuestCourseDetail(courseId)` fuera de `Route.Main`, crear `GuestDestinations.kt` y conectar `onExploreCourses` en `GradusNavHost.kt`.
- Textos ES/EN, `@LightDarkPreviews`, TalkBack, zonas táctiles ≥ 48 dp, tests JVM e instrumentados y actualización de `docs/especificacion.md`.

## Fuera de alcance

- Cambios en `backend/` o `sharedLogic/` (búsqueda, sugerencias de etiquetas, descarga de ficha y opiniones ya son rutas públicas; `OfflineCourseGateway` no depende de sesión; `ReviewEligibility` ya maneja `NO_SESSION`).
- Filtro de fecha personalizada en Buscar (si se quiere más adelante, irá en su propia rama).
- Abrir el camino del curso (`Route.Course`) o estudiar/valorar sin cuenta.
- Recordar el curso que estaba mirando el invitado para redirigir automáticamente tras iniciar sesión (al iniciar sesión `enterHome()` entra en `Home`, como en el flujo normal).
- Dependencias nuevas o cambios en `Color.kt`, `Theme.kt` o `AndroidManifest.xml`.

---

## Decisiones acordadas (2026-12-21)

- **D1. Rutas de invitado fuera de `Route.Main`:**
  - `Route.GuestSearch` (`data object`) y `Route.GuestCourseDetail(val courseId: String)` (`data class`) en `Routes.kt`, registradas al mismo nivel que `Welcome`, `Register` y `Login` en `GradusNavHost.kt`.
  - No se modifica `StartState.mainExit` ni `isInMain()`: `Route.Main` sigue protegido al 100 % para usuarios autenticados, y `GradusNavHostStartTest` / `GradusNavHostPendingCourseTest` mantienen intactas sus invariantes.
  - En `ScreenWelcome`, `onExploreCourses = dropUnlessResumed { navController.navigate(Route.GuestSearch) }`.
- **D2. Búsqueda en modo invitado (`ScreenSearch` + `FilterSheet` + `TagFilterSection`):**
  - `ScreenSearch` añade `onBack: (() -> Unit)? = null` y `showPreferredTags: Boolean = true` (valores por defecto para no romper el uso actual en `MainNavGraph` ni tests/previews existentes).
  - Cuando `onBack != null`, pinta `BackButton(onClick = onBack)` (44/48 dp, de `FormTopBar.kt`) encima del título «Buscar» (con espaciado limpio).
  - `showPreferredTags` baja por `FilterSheet` → `FilterSheetContent` → `TagFilterSection`. Cuando es `false`, **no se pintan ni `PreferredTagsBlock` («Tus etiquetas») ni `EmptyPreferredTagsCard` («Personalizar mis etiquetas ›»)**.
  - En `GuestDestinations.kt`, `SearchViewModel` usa `AppContainer.courseGateway`, `EnrolledCourses.NONE`, `AppContainer.courseRatingUpdates`, `AppContainer.courseTagGateway` y `emptyFlow()`. Tocar una tarjeta navega a `Route.GuestCourseDetail(id)` (con `onlyWhenResumed`).
- **D3. Ficha en modo invitado (`ScreenCourseDetail` + `CourseDetailTexts` + `GuestDestinations`):**
  - **Opción A (aprobada):** `ScreenCourseDetail` añade `isGuest: Boolean = false` (y `ctaButtonText(enrolled, enrolling, isGuest = false)`).
  - Cuando `isGuest == true`: el botón inferior muestra **«Inicia sesión para inscribirte»** / **«Log in to enroll»** (`R.string.detail_login_to_enroll`), sin icono `ic_arrow_forward`, siempre habilitado, y llama a `actions.onEnroll`.
  - En `guestCourseDetailDestination`, `actions.onEnroll` navega directamente a `Route.Login` (`dropUnlessResumed { navController.navigate(Route.Login) }`), **sin llamar nunca a `detailViewModel.onEnroll()`**.
  - `guestCourseDetailDestination` no crea `CourseReviewSheetViewModel`, ni `CourseReminderViewModel`, ni `CourseReviewSheetHost` (pasa `reminder = null`, `reminderActions = CourseReminderActions.Empty`, y `onReview = {}` en `CourseOpinionsActions`; como `enrolled == false` y `ReviewEligibility == NO_SESSION`, la UI ya oculta menú `⋮`, recordatorio y tarjeta «Valora el curso»).
- **D4. Comportamiento de la pila al pasar a Login/Registro:**
  - Desde `GuestCourseDetail` → pulsar «Inicia sesión para inscribirte» deja `[Welcome, GuestSearch, GuestCourseDetail, Login]`: pulsar «atrás» sin iniciar sesión devuelve naturalmente a la ficha del curso.
  - Al iniciar sesión con éxito, `enterHome()` (`popUpTo<Route.Welcome> { inclusive = true }`) limpia toda la pila de invitado y entra en `Route.Main` (`Home`), sin poder volver atrás a `GuestSearch`.
  - Si desde `Login` pulsa «Crear cuenta», el comportamiento existente (`popUpTo<Route.Welcome>()`) lleva a `[Welcome, Register]` de forma limpia.

---

## Mapa de ficheros (verificado)

**Código (`app/src/main/java/es/ulpgc/pamn/dominio/`):**
- `ui/screens/ScreenSearch.kt` (cabecera en l. 49-54; pasa props a `FilterSheet` en l. 69-71).
- `ui/screens/search/FilterSheet.kt` (l. 29-35, 64-71) · `FilterSheetContent.kt` (l. 40-55) · `TagFilterSection.kt` (l. 43-69: `PreferredTagsBlock` y `EmptyPreferredTagsCard`) · `ScreenSearchPreviews.kt`.
- `ui/components/FormTopBar.kt` (`BackButton`, l. 43-62).
- `ui/screens/detail/ScreenCourseDetail.kt` (`DetailBottomBar`, l. 157-182) · `CourseDetailTexts.kt` (`ctaButtonText`, l. 39-43) · `ScreenCourseDetailPreviews.kt`.
- `ui/navigation/Routes.kt` (rutas fuera de `Main` en l. 8-15) · `GradusNavHost.kt` (`onExploreCourses` stub en l. 92; `enterHome()` en l. 154-158) · `CourseDetailDestination.kt` (referencia de cableado) · `MainNavGraph.kt` (`onlyWhenResumed`, `Route.Search` en l. 52-84) · nuevo `ui/navigation/GuestDestinations.kt`.
- Recursos: `app/src/main/res/values/strings.xml` y `values-en/strings.xml`.

**Tests existentes:**
- JVM: `CourseDetailTextsTest.kt` · `StartNavigationTest.kt` · `SearchViewModelTest.kt` · `FilterTextsTest.kt`.
- Instrumentados: `FilterSheetTest.kt` · `ScreenCourseDetailTest.kt` · `GradusNavHostStartTest.kt` · `GradusNavHostPendingCourseTest.kt` · `NavHostTestSupport.kt`.

---

## Plan de tareas (4 pasos)

- [x] **Paso 1 — `ScreenSearch` y hoja de filtros en modo invitado.**
  - Añadir `onBack: (() -> Unit)? = null` (pintando `BackButton` arriba cuando no es `null`) y `showPreferredTags: Boolean = true` en `ScreenSearch`, propagado a `FilterSheet` → `FilterSheetContent` → `TagFilterSection` (D2: cuando `false`, no pinta ni «Tus etiquetas» ni «Personalizar mis etiquetas ›»).
  - Previews claro/oscuro en `ScreenSearchPreviews.kt` (búsqueda con `BackButton`) y `TagFilterSection.kt` (`showPreferredTags = false`).
  - **Tests mínimos:** `FilterSheetTest` (con `showPreferredTags = false` no aparecen ni «Tus etiquetas» ni «Personalizar mis etiquetas», pero sí el campo `#` y los chips seleccionados; con `true` sigue igual) + test instrumentado de `ScreenSearch` con `onBack` (botón atrás ≥ 48 dp dispara callback; sin `onBack` no aparece; ES/EN).
  - **Aceptación:** `./gradlew :app:testDebugUnitTest --tests "es.ulpgc.pamn.dominio.ui.screens.search.*" :app:compileDebugAndroidTestKotlin :app:lintDebug` en verde (0 errores).

- [x] **Paso 2 — `ScreenCourseDetail` en modo invitado.**
  - Añadir `isGuest: Boolean = false` en `ScreenCourseDetail` y `ctaButtonText(enrolled, enrolling, isGuest = false)` devolviendo `R.string.detail_login_to_enroll` («Inicia sesión para inscribirte» / «Log in to enroll») cuando `isGuest == true`, sin flecha final y siempre habilitado (D3).
  - Textos ES/EN en `values/strings.xml` y `values-en/strings.xml`, y preview claro/oscuro en `ScreenCourseDetailPreviews.kt` (ficha en modo invitado).
  - **Tests mínimos:** JVM (`CourseDetailTextsTest` con `isGuest = true` en ES/EN) + instrumentados (`ScreenCourseDetailTest` o `GuestCourseDetailTest`: muestra «Inicia sesión para inscribirte» / «Log in to enroll», clic ≥ 48 dp invoca `onEnroll`, no muestra menú `⋮` ni recordatorio, y permite abrir la pestaña «Opiniones» sin tarjeta «Valora el curso»).
  - **Aceptación:** `./gradlew :app:testDebugUnitTest --tests "es.ulpgc.pamn.dominio.ui.screens.detail.*" :app:compileDebugAndroidTestKotlin :app:lintDebug` en verde (0 errores).

- [x] **Paso 3 — Rutas de invitado y cableado en `GradusNavHost`.**
  - Añadir `Route.GuestSearch` y `Route.GuestCourseDetail(val courseId: String)` en `Routes.kt` fuera de `Route.Main` (D1).
  - Crear `ui/navigation/GuestDestinations.kt` con `guestSearchDestination` y `guestCourseDetailDestination` (D2–D4: `SearchViewModel` sin inscripciones ni etiquetas preferidas; `CourseDetailViewModel` + `CourseOpinionsViewModel` sin recordatorios ni hoja de valoración; `onEnroll` navega a `Route.Login`).
  - Conectar `onExploreCourses = dropUnlessResumed { navController.navigate(Route.GuestSearch) }` y registrar `guestDestinations(navController)` en `GradusNavHost.kt` (eliminando el comentario stub).
  - **Tests mínimos:** `GradusNavHostGuestTest` (instrumentado, siguiendo `NavHostTestSupport.kt` con gateway falso o configuración de test sin red real): Bienvenida → «Explorar cursos sin cuenta» → aparece Buscar con `BackButton` y sin barra inferior ni etiquetas preferidas en filtros → «Atrás» vuelve a Bienvenida; pulsar «Inicia sesión para inscribirte» abre Login y «Atrás» devuelve a la ficha; al iniciar sesión (`SignedIn`) entra en `Main` limpiando la pila de invitado. Comprobar también que `GradusNavHostStartTest` y `GradusNavHostPendingCourseTest` siguen intactos en verde.
  - **Aceptación:** `./gradlew :app:testDebugUnitTest --tests "es.ulpgc.pamn.dominio.ui.navigation.*" :app:compileDebugAndroidTestKotlin :app:lintDebug` en verde (0 errores).

- [x] **Paso 4 — Cierre de rama, emulador y documentación.**
  - Batería completa JVM + Lint: `./gradlew :app:testDebugUnitTest :app:lintDebug`.
  - Pase instrumentado en emulador con `adb shell am instrument` sobre `ui.navigation`, `ui.screens.search`, `ui.screens.detail`, `ui.components` (por el cambio en `PrimaryButton`) y las clases `ScreenSearch*` de `ui.screens`.
  - Redactar guía breve de prueba manual (ES/EN, claro/oscuro, TalkBack, flujo completo: Bienvenida → Explorar sin cuenta → filtrar sin «Tus etiquetas» → abrir ficha → pestaña Opiniones → pulsar «Inicia sesión para inscribirte» → volver atrás → iniciar sesión y comprobar que atrás en Inicio cierra la app).
  - Actualizar [`../especificacion.md`](../especificacion.md) (§5 Bienvenida, Buscar y Ficha reflejando el modo sin cuenta).

---

## Guía de prueba manual

- **Preparación:** arranca el servidor local siguiendo [`../../README.md` (§ 2. Servidor en local)](../../README.md#2-servidor-en-local) y abre la app sin sesión iniciada (en Bienvenida).
1. **Bienvenida → Explorar sin cuenta:** pulsa «Explorar cursos sin cuenta». *Esperado:* abre Buscar con botón atrás arriba, sin barra inferior y con el listado de cursos.
2. **Buscar, ordenar y filtrar (sin «Tus etiquetas»):** escribe una búsqueda, cambia el orden y abre «Filtros». *Esperado:* funcionan la búsqueda, el orden, el campo `#`, creador y fecha; no aparecen «Tus etiquetas» ni «Personalizar mis etiquetas ›».
3. **Ficha del curso y pestaña Opiniones:** toca un curso, abre «Opiniones» y gira el móvil. *Esperado:* aparece el botón «Inicia sesión para inscribirte» sin menú `⋮`, recordatorio ni «Valora el curso»; las opiniones son de solo lectura y al girar sigue en «Opiniones».
4. **«Inicia sesión para inscribirte», atrás e inicio de sesión:** pulsa el botón inferior; en Login pulsa atrás; vuelve a pulsarlo, inicia sesión y pulsa atrás en Inicio. *Esperado:* el primer atrás devuelve a la ficha en «Opiniones»; tras iniciar sesión entra en Inicio y pulsar atrás cierra la app sin volver al flujo de invitado.
5. **Repaso (idioma, tema, letra, TalkBack y red):** repite en inglés, tema oscuro, letra grande (el botón de la ficha no se corta), con TalkBack y sin conexión (aviso de red con «Reintentar»).

---

## Progreso

- **2026-12-21:** Documento de tarea creado en `dev/guest-browsing` (`e481053`). Decisiones D1–D4 (Opción A + ocultar etiquetas preferidas en filtros) cerradas; sin código modificado todavía.
- **2026-12-21 (paso previo, revisada):** `ScreenSearchTest.kt` (56 `@Test`) dividido en `ScreenSearchTest` (16), `ScreenSearchFiltersTest` (20), `ScreenSearchStatesTest` (15), `ScreenSearchScrollTest` (5) y `ScreenSearchTestSupport.kt`; nombres idénticos a `HEAD`, compilado y 56/56 en verde en emulador.
- **2026-12-21 (Paso 1, revisado):** añadidos `onBack: (() -> Unit)? = null` y `showPreferredTags: Boolean = true` en `ScreenSearch` (propagado a `FilterSheet` → `FilterSheetContent` → `TagFilterSection`), con previews claro/oscuro (`GuestSearchPreview` y `TagFilterSectionWithoutPreferredPreview`). Añadidos 3 tests en `FilterSheetTest` y 4 en `ScreenSearchGuestTest` (reutilizando `ScreenSearchTestSupport`). Unitarios de `ui.screens.search.*` (211/211) y `lintDebug` (0 errores, 0 avisos) en verde; instrumentados solo compilados (sus tests instrumentados se ejecutan en el Paso 4).
- **2026-12-21 (Paso 2, revisado):** añadidos `isGuest: Boolean = false` en `ScreenCourseDetail` y `ctaButtonText`, el texto `detail_login_to_enroll` en ES/EN, `GuestPreview` (`@LightDarkPreviews`) y el ajuste en `PrimaryButton` (`.heightIn(min = 56.dp)` y `TextAlign.Center`) para evitar cortes con letra grande en pantalla estrecha. Añadidos 2 tests JVM en `CourseDetailTextsTest`, 6 instrumentados en `GuestCourseDetailTest` y 2 en `PrimaryButtonTest` (los instrumentados solo están compilados; sus tests instrumentados se ejecutan en el Paso 4).
- **2026-12-21 (Paso 3, revisado):** añadidas `Route.GuestSearch` y `Route.GuestCourseDetail` fuera de `Route.Main`, creados `GuestDependencies.kt` (`GuestCatalog`, `AppGuestCatalog`, objetos vacíos y factories con `InMemoryProgressStore(NoSession)` dentro del `initializer`) y `GuestDestinations.kt`, conectado `onExploreCourses` en `GradusNavHost.kt`, y añadidos 9 tests en `GradusNavHostGuestTest`. Verificados JVM de `ui.navigation.*` (62/62), `lintDebug` (0 errores, 0 avisos) y emulador (`GradusNavHostGuestTest`, `GradusNavHostStartTest`, `GradusNavHostPendingCourseTest`: 31/31).
- **2026-12-21 (Paso 4, revisado):** batería JVM `:app:testDebugUnitTest` (1370/1370, 95 suites) y `:app:lintDebug` (0 errores; 67 avisos y 2 hints preexistentes, 0 en líneas de esta rama). Emulador inicial: pasada (a) 275/276 y pasada (b) `ScreenSearch*` en `ui.screens` 60/60 (`ScreenSearchGuestTest` 4/4, `GuestCourseDetailTest` 6/6, `PrimaryButtonTest` 2/2). Falló `FilterSheetTest.when_preferred_tags_are_hidden_selected_chips_tag_field_and_suggestions_still_work` (pasaba texto fijo `"datos"` sin estado reactivo); corregido con `mutableStateOf("datos")` y añadido `guest_detail_keeps_opinions_tab_after_returning_from_login` en `GradusNavHostGuestTest`. Reejecución en emulador: `FilterSheetTest` 66/66 y `GradusNavHostGuestTest` 10/10 (76/76), con `:app:lintDebug` limpio (0 errores). Actualizado `docs/especificacion.md` (§5) y añadida la guía de prueba manual ; prueba manual hecha sin fallos.

## Siguiente paso

Integrar `dev/guest-browsing` en `develop`: lo hacen los estudiantes (commits, merge y push no los hace el agente).
