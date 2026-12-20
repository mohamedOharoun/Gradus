# Mejoras en «Mis cursos» (valoraciones, «Ver opiniones» y guía real de IA)

Rama: `dev/my-courses-polish` (desde `develop` en `8f4474b`, `v1.0`). Módulo: `app/` (Compose + Material 3 + Navigation). Sin cambios en `backend/` ni en `sharedLogic/`.

Estado: **terminada — Pasos 1–4 cerrados (2026-12-20); checklist manual en el emulador aplazado**.

Referencias: [`subida-cursos.md`](subida-cursos.md) (pestaña «Mis cursos» cerrada), [`valoraciones-app.md`](valoraciones-app.md) (pestaña Opiniones y componentes de valoración), [`../analisis-valoraciones-y-deuda.md`](../analisis-valoraciones-y-deuda.md) (deuda II.3.2), [`../especificacion.md`](../especificacion.md) (§5) y [`../../backend/docs/especificacion-cursos-v1.md`](../../backend/docs/especificacion-cursos-v1.md) (formato v1).

---

## Relevo

*Se **reescribe** al cerrar cada paso; nunca se acumula (máx. ~10 líneas).*

- **Dónde estamos (2026-12-20):** rama terminada, Pasos 1–4 cerrados.
- **Entrega:** valoración real en «Mis cursos», «Ver opiniones» hacia la pestaña Opiniones, guía real de IA con prompt v1 para copiar, `PlaceholderScreen` borrado y `AuthorCourseCard` dividido.
- **Verificación:** 1286 tests JVM, 128 instrumentados, Lint sin avisos nuevos.
- **Pendiente:** checklist manual aplazado (claro/oscuro, ES/EN, TalkBack, «Ver opiniones» → Opiniones, «Guía → Copiar prompt» y pegar el JSON).

---

## Acuerdos de flujo y selección de modelos

- **Ciclo estricto por paso (`AGENTS.md` §2):** el Orquestador genera el prompt del **Implementador** → el Implementador entrega una **propuesta breve** sin editar código → el usuario y el Orquestador la revisan y aprueban → el Implementador aplica el cambio y pasa tests filtrados → el Orquestador genera el prompt del **Revisor** → el Revisor audita el diff real.
- **Casillas y Relevo:** el Implementador anota su entrega en «Progreso» como **«pendiente de revisión»** (sin marcar `[x]`); el Revisor marca `[x]` al aprobar y reescribe «Relevo» y «Siguiente paso».
- **Permisos especiales (`AGENTS.md` §9):** nunca hacer commits, push ni cambios de rama; pedir OK explícito antes de borrar/mover/renombrar ficheros (incluido `PlaceholderScreen.kt`) o tocar Gradle, `AndroidManifest.xml`, `Color.kt` o `Theme.kt`.
- **Tests filtrados por paso, cierre agrupado:** en Pasos 1–3 solo `:app:testDebugUnitTest --tests ...`, `:app:compileDebugAndroidTestKotlin` (y `:app:lintDebug` al tocar recursos/APIs Android). Nunca `--rerun` en pasos intermedios. En Paso 4, batería completa + `adb shell am instrument` en emulador (no `connectedDebugAndroidTest` para no desinstalar la app).
- **Asignación de modelos (elegir siempre el mínimo que garantice la calidad):**
  - **`Gemini Helium`** (`Low` / `Medium`): refactors mecánicos sin cambio de comportamiento (Paso 1), actualizaciones de documentación (Paso 4) y revisiones puramente estructurales.
  - **`Gemini 4 Neon`** (`Low` / `Medium` / `High`): implementación principal de Compose, textos `UiText` ES/EN, cableado de navegación y tests JVM/instrumentados (Pasos 2 y 3), y revisiones estándar.
  - **`Sonnet 5.5`** (`Medium` / `High`): revisiones exigentes (Pasos 2 y 3: accesibilidad/TalkBack, `rememberSaveable`, `LocalClipboard`, regresiones de navegación, calidad pedagógica del prompt v1) o implementación con detalles sutiles.
  - **`Opus 5.5`** (`Medium` / `High`): solo bajo excepción (bugs sutiles, rebotes de revisión o problemas complejos).

---

## Objetivo

1. Mostrar la **valoración real** de cada curso publicado en las tarjetas de «Mis cursos» y permitir al autor pulsar **«Ver opiniones»** para abrir la ficha directamente en la pestaña de opiniones.
2. Sustituir la pantalla provisional `ScreenCourseGuide` (último `PlaceholderScreen` de la app) por una **guía útil para crear cursos con IA**, con pasos claros, resumen del formato v1 y un **prompt listo para copiar**.

## Alcance

- Refactor previo de `AuthorCourseCard.kt` (534 líneas → ficheros pequeños y previews aparte).
- Línea de valoración (`★ 4,6 (12)` / «Sin valoraciones») en tarjetas con curso publicado y limpieza de `AuthorCourseMetrics` sin usar.
- Botón «Ver opiniones» en tarjetas con curso publicado y parámetro opcional `openOpinions: Boolean = false` en `Route.CourseDetail` para abrir la ficha en `DetailTab.OPINIONS`.
- Pantalla real `ScreenCourseGuide` (ES/EN, claro/oscuro, TalkBack, copiado al portapapeles con `LocalClipboard` + `ClipEntry`).
- Tests JVM e instrumentados de lo nuevo, verificación manual en emulador y actualización breve de `docs/especificacion.md` y `docs/analisis-valoraciones-y-deuda.md`.

## Fuera de alcance

- Cambios en `backend/` o `sharedLogic/` (`GET /api/users/me/courses` ya envía `rating` y `sharedLogic` ya lo mapea en `AuthorCourseItem.published.rating`).
- Contador de estudiantes inscritos (`studentCount`): el backend no lo expone todavía.
- Dependencias nuevas, cambios en `Color.kt`/`Theme.kt` o en `AndroidManifest.xml`.
- Otras tareas pendientes de otras ramas (`2.3` explorar sin cuenta, `1` próximo recordatorio, `II.3.6` `DeleteAccountViewModel`, `3a/3b` sincronización).

---

## Decisiones acordadas (2026-12-20)

- **D1. Valoración en `AuthorCourseCard`:** se muestra siempre que `item.published != null` (tanto en tarjetas publicadas como en cursos publicados que tengan un borrador de nueva versión encima). Usa `item.published.rating: CourseRating`:
  - Con valoraciones: estrella `ic_star` (`colorScheme.tertiary`), media con `average.valueText()` y recuento con `courseRatingCountText(count)` (`★ 4,6 (12)`), siguiendo el estilo de `CourseMetaLine.kt`.
  - Sin valoraciones: texto `R.string.course_no_ratings` («Sin valoraciones» / «No ratings yet»).
  - Accesibilidad: descripción hablada natural con `average.starsDescription()` + `ratingsCountText(count)` sin leer `★`.
  - Se elimina el hueco muerto `AuthorCourseMetrics` (`MyCoursesState.kt`) y el parámetro `metrics` de `AuthorCourseCard`.
- **D2. Botón «Ver opiniones» y navegación a pestaña:** aparece en `AuthorCourseActionsRow` cuando `item.published != null` (con zona táctil ≥ 48 dp y `onlyWhenResumed`).
  - `Route.CourseDetail(val courseId: String, val openOpinions: Boolean = false)` conserva compatibilidad con todas las llamadas existentes (`Route.CourseDetail(id)`).
  - En `CourseDetailDestination`, `selectedTab` se inicializa con `rememberSaveable { mutableStateOf(if (route.openOpinions) DetailTab.OPINIONS else DetailTab.ABOUT) }`.
  - El autor ya ve la pestaña en solo lectura (`ReviewEligibility.OWN_COURSE` oculta la tarjeta de valorar).
- **D3. Guía real de cursos con IA (`ScreenCourseGuide`):** pantalla desplazable sin estado de negocio (cabecera con `BackButton` + título, `safeDrawingPadding`, ancho máximo legible). Incluye:
  1. Flujo en pasos (generar JSON con IA → subir en «Mis cursos» → si falla, copiar el informe y pasarlo a la IA → publicar).
  2. Tarjeta con **plantilla de *prompt* lista para copiar** (adaptada al idioma ES/EN) y botón «Copiar prompt» usando **`LocalClipboard.current` + `ClipEntry(ClipData.newPlainText(...))`** (patrón vigente de `CourseReportSheet.kt`, sin el obsoleto `LocalClipboardManager`), con aviso accesible `LiveRegionMode.Polite` e icono `ic_content_copy`.
  3. Resumen conciso de reglas y límites clave del formato v1.
- **D4. `PlaceholderScreen.kt`:** sin otros usos ni tests en `app/src/`. No se borra ni se elimina `placeholder_note` sin OK explícito del usuario en el Paso 3 (`AGENTS.md` §9). Resuelto (2026-12-20): borrados con permiso del usuario en 3a.

---

## Mapa de ficheros y reglas v1 (referencia compacta)

**Ficheros clave (`app/src/main/java/es/ulpgc/pamn/dominio/`):**
- `ui/screens/mycourses/AuthorCourseCard.kt` (534 l.): `CourseMetricsLine` (l. 166-170), `AuthorCourseActionsRow` (l. 288-360), previews (l. 362-534).
- `ui/screens/mycourses/MyCoursesState.kt`: `AuthorCourseMetrics` (l. 25-29), `MyCoursesActions` (l. 45-58).
- `ui/screens/mycourses/MyCoursesTexts.kt` · `MyCoursesViewModel.kt` (`actions(...)`, l. 231-248) · `ui/screens/ScreenMyCourses.kt` (l. 121).
- `ui/screens/mycourses/ScreenCourseGuide.kt` (31 l., único uso de `PlaceholderScreen`).
- `ui/screens/mycourses/CourseReportSheet.kt` (referencia de portapapeles `LocalClipboard` + `ClipEntry` + `LiveRegionMode.Polite`).
- `ui/navigation/Routes.kt` (`Route.CourseDetail`, l. 51; `Route.CourseGuide`, l. 79) · `MyCoursesDestination.kt` · `CourseDetailDestination.kt` (l. 52) · `ui/screens/detail/DetailTab.kt`.
- `ui/components/CourseMetaLine.kt` · `CourseTexts.kt` · `OpinionTexts.kt` · `PlaceholderScreen.kt`.
- Recursos: `app/src/main/res/values/strings.xml` y `values-en/strings.xml` (`placeholder_note`, `course_guide_title`, `my_courses_*`, `course_no_ratings`, `detail_header_rating_count`).
- Tests: `MyCoursesTextsTest.kt`, `MyCoursesViewModelTest.kt`, `ScreenMyCoursesTest.kt`.

**Reglas clave del formato v1 (verificadas contra `especificacion-cursos-v1.md`):**
- Fichero JSON UTF-8 válido, sin claves duplicadas, **≤ 2 MiB**. Prohibidos campos extra (`additionalProperties: false`: no poner `id` del curso, `author`, `version` ni fechas en la raíz).
- Raíz: `formatVersion: 1`, `title` (1–120), `description` (1–500), `language` (ISO 639-1, p. ej. `es`/`en`), `tags` (1–10, 1–32 chars, sin repetir), `defaults.mastery` (`{ questions, minCorrect }`, ambos 1–20, `minCorrect <= questions`), `modules` (1–100).
- Módulo: `id` (`^[a-z0-9]+(-[a-z0-9]+)*$`, ≤ 64 chars, único en todo el curso y estable entre versiones), `title` (1–120), `requires` (0–20 ids de otros módulos, **sin ciclos** ni autorreferencias), `mastery` (opcional), `steps` (1–50), `review` (1–100 ejercicios; `review.size >= questions`, ideal `>= 2 * questions`).
- Pasos/ejercicios (`type` + `id` único; en ejercicios `prompt` ≤ 2000 y `explanation` obligatoria ≤ 3000 en CommonMark):
  - `lesson` (solo en `steps`): `text` Markdown ≤ 10 000.
  - `singleChoice`: `options` (2–6 `{ id, text }`), `answer`.
  - `multipleChoice`: `options` (3–6), `correct` (1–5, nunca todas las opciones).
  - `matching`: `pairs` (2–8 `{ left, right }`, lados únicos; aviso si > 6).
  - `photo` (solo en `steps`, nunca en `review`): resuelto en papel con foto; `explanation` es la solución.

---

## Plan de tareas

- [x] **Paso 1 — Refactor previo de `AuthorCourseCard.kt` (sin cambio de comportamiento).**
  - Extraer previews (`AuthorCourseCardPreviews.kt`) y subcomponentes internos coherentes dentro de `ui/screens/mycourses/`, dejando `AuthorCourseCard.kt` pequeño y legible (deuda II.3.2).
  - **Aceptación:** sin cambios visibles ni de comportamiento; `./gradlew :app:testDebugUnitTest --tests "es.ulpgc.pamn.dominio.ui.screens.mycourses.*" :app:compileDebugAndroidTestKotlin` en verde y sin avisos nuevos.

- [x] **Paso 2 — `2.1` Valoraciones y botón «Ver opiniones» en «Mis cursos».** *(Se puede dividir en 2a/2b si el cambio pasa de ~120 líneas nuevas.)*
  - Mostrar `item.published?.rating` en la tarjeta (D1) y eliminar `AuthorCourseMetrics` / `CourseMetricsLine` provisionales.
  - Añadir botón «Ver opiniones» en tarjetas con curso publicado (D2), `openOpinions: Boolean = false` en `Route.CourseDetail`, inicialización de `selectedTab` en `CourseDetailDestination` y cableado en `MyCoursesRoute` / `MyCoursesViewModel.actions` / `MyCoursesActions`.
  - Textos ES/EN, TalkBack (sin leer `★`), zonas ≥ 48 dp, `@LightDarkPreviews` (valorado, 1 valoración, sin valoraciones, publicado + borrador v2).
  - **Tests mínimos:** JVM (`MyCoursesTextsTest` con textos/TalkBack de valoración; `MyCoursesViewModelTest` si cambia `actions`) + `ScreenMyCoursesTest` (valorado, sin valoraciones, borrador sin publicar sin valoración ni «Ver opiniones», clic en «Ver opiniones» ≥ 48 dp, ES/EN).
  - **Aceptación:** tests JVM de `mycourses` + `detail`, `:app:compileDebugAndroidTestKotlin` y `:app:lintDebug` en verde (0 errores).

- [x] **Paso 3 — `2.2` Guía real de cursos con IA (`ScreenCourseGuide.kt`).**
  - Sustituir `PlaceholderScreen` en `ScreenCourseGuide.kt` (y subcomponentes/textos propios en `ui/screens/mycourses/` si conviene) siguiendo D3: cabecera con `BackButton`, pasos del flujo, bloque de *prompt* copiable (`LocalClipboard` + `ClipEntry`, aviso `LiveRegionMode.Polite`) y resumen de reglas v1.
  - Preguntar explícitamente al usuario si autoriza borrar `PlaceholderScreen.kt` y `placeholder_note` (D4).
  - Textos ES/EN, TalkBack, zonas ≥ 48 dp y `@LightDarkPreviews`.
  - **Tests mínimos:** JVM (textos/prompt v1 en `CourseGuideTextsTest` o similar: incluye campos clave del formato v1) + instrumentado (`ScreenCourseGuideTest`: ES/EN, botón atrás ≥ 48 dp, «Copiar prompt» ≥ 48 dp copia al portapapeles y muestra confirmación con `LiveRegionMode.Polite`).
  - **Aceptación:** tests JVM de `mycourses`, `:app:compileDebugAndroidTestKotlin` y `:app:lintDebug` en verde (0 errores).

- [x] **Paso 4 — Cierre de rama, emulador y documentación.**
  - Batería completa JVM + Lint: `./gradlew :app:testDebugUnitTest :app:lintDebug`.
  - Pase instrumentado en emulador con `adb shell am instrument` sobre las suites afectadas (`ScreenMyCoursesTest`, `ScreenCourseGuideTest` y tests de ficha/navegación afectados).
  - Checklist manual para los estudiantes: claro/oscuro, ES/EN, TalkBack, flujo real «Mis cursos → Ver opiniones» (abre directamente la pestaña Opiniones como autor) y «Mis cursos → Guía de IA → Copiar prompt». **Checklist manual aplazado por decisión de los usuarios (2026-12-20).**
  - Actualizar [`../especificacion.md`](../especificacion.md) (§5 «Mis cursos») y [`../analisis-valoraciones-y-deuda.md`](../analisis-valoraciones-y-deuda.md) (II.3.2 si `AuthorCourseCard.kt` bajó de tamaño).

---

## Progreso

- **2026-12-20:** Documento de tarea creado en `dev/my-courses-polish` (`8f4474b`). Decisiones D1–D4 cerradas; sin código modificado todavía.
- **2026-12-20:** **Paso 1 — revisado y aprobado (2026-12-20).** Refactor de `AuthorCourseCard.kt` (534 → 153 l.) sin cambios de comportamiento ni firmas públicas: extraídos `AuthorCourseBody.kt` (142 l., con su `Column` original y `modifier: Modifier = Modifier`), `AuthorCourseActionsRow.kt` (105 l., con `modifier: Modifier = Modifier`) y `AuthorCourseCardPreviews.kt` (197 l., solo llamadas a `AuthorCourseCard`). `CourseMetricsLine` intacto (se borra en Paso 2).
- **2026-12-20:** **Paso 2a — revisado y aprobado (2026-12-20).** Valoración real en `AuthorCourseCard` (`AuthorCourseRatingLine` según `rating.visibleAverage`, TalkBack sin `★` vía `CourseRating.myCoursesRatingDescription()`), eliminación de `AuthorCourseMetrics`/`CourseMetricsLine`, `@LightDarkPreviews` y tests JVM/instrumentados (ES/EN).
- **2026-12-20:** **Paso 2b — revisado y aprobado (2026-12-20).** Botón «Ver opiniones» en `AuthorCourseActionsRow` (solo si `item.published != null`, pasando `published.id`, ≥ 48 dp), `Route.CourseDetail(courseId, openOpinions = false)`, `initialDetailTab` en `DetailTab.kt` usado por `CourseDetailDestination`, cableado protegido con `onlyWhenResumed`, ajuste semántico de 2a en `ScreenMyCoursesTest` y tests JVM/instrumentados (ES/EN).
- **2026-12-20:** **Paso 3a — revisado y aprobado (2026-12-20).** `ScreenCourseGuide` real sin estado de negocio (cabecera `BackButton` + título con `heading()`, intro, pasos y reglas v1; `safeDrawingPadding` antes de `verticalScroll`), `CourseGuideContent.kt` (`courseGuideSteps` / `courseGuideRules` en `List<UiText>`), `CourseGuideSection.kt` reutilizable (numerado y con viñeta, `mergeDescendants = true`, `@LightDarkPreviews`), strings ES/EN y tests `CourseGuideContentTest` + `ScreenCourseGuideTest`. `PlaceholderScreen.kt` y `placeholder_note` borrados (D4, con permiso del usuario).
- **2026-12-20:** **Paso 3b — revisado y aprobado (2026-12-20).** `CourseGuidePromptCard.kt` (`SelectionContainer` + portapapeles `LocalClipboard` + `ClipEntry` + `LiveRegionMode.Polite` + `@LightDarkPreviews`), integrada en `ScreenCourseGuide` entre pasos y reglas, strings ES/EN (`course_guide_prompt*` y `course_guide_prompt_example` JSON v1 válido con los 5 tipos), `CourseGuidePromptResourcesTest` (JVM sobre `strings.xml` reales) y ampliación de `ScreenCourseGuideTest` con `FakeClipboard` vía `CompositionLocalProvider`. Gradle: testImplementation(libs.kotlinx.serialization.json), autorizado por el usuario. Opcionales de la revisión aplicados.
- **2026-12-20:** **Paso 4 — revisado y aprobado (2026-12-20).** `./gradlew :app:testDebugUnitTest :app:lintDebug` → 1286 tests JVM OK (0 fallos, 0 errores, 0 omitidos), Lint 0 errores (71 avisos, 2 sugerencias); `./gradlew :app:installDebug :app:installDebugAndroidTest` + `adb shell am instrument -w -e package es.ulpgc.pamn.dominio.ui.screens.detail,es.ulpgc.pamn.dominio.ui.navigation,es.ulpgc.pamn.dominio.ui.screens.mycourses es.ulpgc.pamn.dominio.test/androidx.test.runner.AndroidJUnitRunner` → `OK (128 tests)`. Checklist manual aplazado por decisión de los usuarios (2026-12-20). Actualizados `especificacion.md`, `analisis-valoraciones-y-deuda.md` y `progreso-app.md`.

## Siguiente paso

Integrar `dev/my-courses-polish` en `develop` (lo hacen los usuarios) y, cuando haya tiempo, hacer el checklist manual aplazado.
