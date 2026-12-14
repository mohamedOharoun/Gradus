# Mejora de búsqueda y filtros

Estado: **terminada** (2026-12-14). Rama: `dev/improve-search-filter`. Módulos: `backend/` (Java 25 + Javalin + PostgreSQL), `sharedLogic/` (KMP) y `app/` (Compose + Material 3).

Contrato del servidor: [`backend/docs/api-cursos.md`](../../backend/docs/api-cursos.md).
Especificación: [`docs/especificacion.md`](../especificacion.md) («Con sesión → Buscar»).
Base anterior: [`docs/tareas/buscar-cursos.md`](buscar-cursos.md) (terminada), [`docs/tareas/valoraciones-app.md`](valoraciones-app.md) (terminada), [`docs/tareas/etiquetas-preferidas-buscar.md`](etiquetas-preferidas-buscar.md) (sustituida por el Bloque C).
Deuda técnica revisada: [`docs/analisis-valoraciones-y-deuda.md`](../analisis-valoraciones-y-deuda.md).

Mockups de referencia (en `assets/mockups/`):
- `assets/mockups/search-v2.png` — pantalla **Buscar cursos** (ordenación, valoraciones y badge «Inscrito»).
- `assets/mockups/filter-sheet-with-favorite-tags-v2.png` — hoja **Filtros** con búsqueda de etiquetas y «Tus etiquetas».
- `assets/mockups/filter-sheet-with-no-favorite-tags-v2.png` — hoja **Filtros** sin etiquetas guardadas («Personalizar mis etiquetas ›»).

## Relevo

- **Bloque A (tarjetas):** valoración (`CourseRating`) y badge «Inscrito» (`EnrolledCourses`) en `CourseCard`; la valoración se actualiza al volver de la ficha (`CourseRatingUpdates`).
- **Bloque B (orden):** `GET /api/courses?sort=date|rating&dir=desc|asc` con media bayesiana en SQL (`BayesianRating`, `CourseOrderSql`), `CourseQuery.sort`/`direction` y controles ↓/↑ en Buscar (`SearchSortControls.kt`).
- **Bloque C (etiquetas):** `GET /api/courses/tags?q=` (`SuggestCourseTags`), `CourseTagGateway`, buscador `#` en la hoja de filtros (`TagSearch`, `TagSearchRunner`, `TagFilterSection.kt`) y «Tus etiquetas» o enlace a Etiquetas preferidas sin cerrar la hoja.
- **Cifras finales (2026-12-14):** `mvn test` 1532; `sharedLogic` 1960 (iOS compila sin avisos); `:app:testDebugUnitTest` 987; instrumentados: Bloque A 103, Bloque B `ScreenSearchTest` 55 y Bloque C 151; Yaak («Cursos · Consulta») con 8 peticiones nuevas (`sort`/`dir` y `/api/courses/tags`); lint solo con `LanguageSetting.kt:39` e `InSpanishTest.kt:36`.
- **Datos de prueba:** los cursos «Prueba 8b · C1…C5» y su cuenta siguen en la base de desarrollo; solo se quitan con `./gradus.sh reset`.
- **Deuda:** `SearchViewModel` con 284 líneas (II.3.3); los dos errores previos de lint; sin tests de integración JDBC (II.1.3); Inicio todavía no usa las etiquetas preferidas.
- **Deuda de documentación:** `docs/especificacion.md`: la ficha del curso aún dice «sin valoraciones ni marcador».
- **Siguiente:** el PR de la rama a `develop` (lo abrimos nosotros).

## Acuerdos de flujo (Bloques A, B y C)

- **Prompts *just-in-time* (un paso cada vez):** el Planificador del bloque emite los prompts de Implementador y Revisor **de uno en uno**, nunca varios pasos por adelantado, para incluir los nombres exactos de clases, funciones y recursos creados en el paso anterior.
- **Eficiencia de tokens en Implementador y Revisor:**
  - El Implementador recibe la **lista cerrada de ficheros** a leer y tocar (sin explorar el resto del repo salvo bloqueo real), decisiones cerradas, lista mínima de tests y comando exacto de comprobación.
  - El Revisor inspecciona **`git status` y `git diff`** primero en lugar de releer ficheros completos que no hayan cambiado, valida el checklist del paso, ejecuta los comandos con `--rerun` y responde con veredicto breve (`APROBADO` o lista concreta `fichero:línea`).
- **Revisión cruzada entre familias de modelos (*cross-model review*):** siempre que sea posible, alternar familia entre Implementador y Revisor (si implementa `Sonnet 5.5` o `Claude Opus`, revisa `Gemini Neon` o `Gemini Hydrogen`, y viceversa).
  - Modelos disponibles y esfuerzo (`bajo` | `medio` | `alto`):
    - **`Gemini Hydrogen` (bajo/medio):** pasos o revisiones acotadas y mecánicas (textos, ajustes menores, pasos simples).
    - **`Sonnet 5.5` (medio/alto):** implementación estándar de TDD, Room/DAO, backend y Compose (`alto` con `Flow`/concurrencia o coordinación entre ViewModels).
    - **`Gemini Neon` (medio/alto):** revisión cruzada, diseño/implementación de estado o UI Compose.
    - **`Claude Opus` (medio/alto):** solo para pasos o revisiones con mayor riesgo arquitectónico o de concurrencia.
- **Tests filtrados en pasos intermedios, cierre agrupado por bloque:** durante cada paso se lanzan solo las clases de test afectadas (`--tests '…'`); los tests instrumentados de emulador del bloque se ejecutan en un solo pase al cerrar el bloque (y la batería completa en el Paso 11).
- **Relevo reescribible al cerrar cada bloque (≤ 10 líneas):** al aprobar el último paso de un bloque, el Planificador sobrescribe la sección *Relevo* en un máximo de 10 líneas con los nombres clave creados y el estado actual, para que el siguiente bloque arranque limpio.
- **Reglas generales:** ningún agente hace commits; el Implementador propone y espera OK antes de editar y no marca `[x]` (lo marca el Planificador tras la revisión); en `sharedLogic`, nombres de test sin comas `,` ni paréntesis `()`; textos visibles siempre en `values/strings.xml` y `values-en/strings.xml` (`UiText`/`stringResource`/`pluralStringResource`).

## Objetivo

1. Mostrar en las tarjetas de Buscar la **valoración del curso** (`★ 4,8 (3)` o `Sin valoraciones`) y si el alumno ya está **inscrito** (`✓ Inscrito`), manteniendo la valoración actualizada al volver desde la ficha.
2. Permitir **ordenar resultados** por **Fecha** o **Valoraciones** y cambiar la **dirección** (`↓` / `↑`), resuelto en el servidor con media bayesiana y cursos sin valoraciones al final.
3. Renovar la sección **Etiquetas** de la hoja de filtros: chips seleccionados arriba, **autocompletado contra el backend** con número de cursos (solo etiquetas existentes) y acceso rápido a **«Tus etiquetas»** (o tarjeta vacía hacia `Route.PreferredTags` conservando la hoja abierta al volver).

## Alcance

- **Bloque A — Tarjetas y frescura:**
  - `rating` (`average`, `count`) en `CourseSummary` y tarjetas `CourseCard` (`★ 4,8 (3)` o `Sin valoraciones`).
  - `enrolledCourseIds()` en `EnrollmentStore` / Room y badge `✓ Inscrito` en `CourseCard`.
  - Refresco/propagación de cambios de valoración al volver desde la ficha a Buscar (deuda `II.2.2`).
- **Bloque B — Ordenación en backend y app:**
  - `GET /api/courses` acepta `sort=date|rating` y `dir=desc|asc` (por defecto `date` y `desc`).
  - Ordenación por valoración en PostgreSQL con `LEFT JOIN` agregado y media bayesiana (deuda `II.1.5`), con cursos sin valoraciones al final (`NULLS LAST`) en ambos sentidos y desempate determinista.
  - Cabecera de resultados con `N resultados`, selector `Ordenar: Fecha ⌄` y botón `↓`/`↑`.
- **Bloque C — Nueva sección de Etiquetas en Filtros:**
  - Endpoint `GET /api/courses/tags?q=…` en backend con etiquetas existentes y recuento de cursos.
  - En la hoja de filtros: chips seleccionados con `×`, campo `# Escribe una etiqueta` con desplegable (`+ etiqueta` · `N cursos`) que solo permite elegir etiquetas devueltas por el servidor, y sección «Tus etiquetas» (o tarjeta «Personalizar mis etiquetas ›» que abre `Route.PreferredTags` y vuelve con la hoja abierta).
  - Actualizar el texto «Pronto…» de Ajustes (`R.string.tags_soon`) para reflejar el nuevo comportamiento.
- Textos en `values/strings.xml` y `values-en/strings.xml`, accesibilidad (TalkBack y zonas táctiles ≥ 48 dp), previews claro/oscuro y tests TDD (`kotlin.test` sin comas ni paréntesis en nombres; JUnit en backend; JVM/emulador en `app`).

## Fuera de alcance

- Priorización silenciosa de resultados por etiquetas preferidas (manda siempre el selector de ordenación).
- Filtro por idioma, historial de búsquedas o búsqueda sin conexión.
- Deuda técnica no ligada a esta funcionalidad: mover `account/http/` a `dominio/http/` (`II.2.1`), extraer `App.main` / tests de integración JDBC (`II.1.3`), handler global 413 (`II.1.4`), unificar `GradusDatabase`/`ProgressDatabase` (`II.3.1`), partir `AuthorCourseCard`/`CourseDetailHeader` (`II.3.2`), «Pausar curso» (`II.3.4`), limpiar plantilla `gradus/` (`II.2.3`) y renombrar los 34 tests antiguos de `sharedLogic` para iOS.

## Decisiones acordadas (2026-12-13)

- **D1. Ordenación con dos parámetros:** `sort=date|rating` y `dir=desc|asc` (por defecto `date` y `desc`). Refleja directamente los dos controles de la pantalla y es extensible. Valores inválidos devuelven `400 INVALID_PARAMETER` en `sort` y/o `dir`.
- **D2. Ranking por valoraciones:** media bayesiana para evitar que un curso con 1 voto de 5★ supere a uno con muchos votos de 4,7★. Los cursos sin valoraciones (`count == 0`) van **siempre al final**, tanto en `desc` como en `asc`. Desempate final determinista (`v.published_at DESC, c.id ASC`).
  - *Confirmado (2026-12-13):* prior **fijo** `m = 5` votos de `C = 3.5★` (7 medias estrellas). Puntuación en estrellas `(halfStarSum + 35) / (2 · (count + 5))`, vacía si `count == 0`. Las constantes viven en una sola clase de dominio y el SQL se construye a partir de ellas. Con `asc`, el desempate sigue siendo `v.published_at DESC, c.id ASC`; con `date`, el desempate es solo `c.id ASC`.
  - *Confirmado (2026-12-13):* `CourseRepository.search` devuelve `Page<RatedCourse>` en una sola consulta (`LEFT JOIN` del agregado de `course_ratings`); desaparece `SearchCourses.attachRatings` y `SearchCourses` deja de depender de `RatingRepository`.
- **D3. Manda el selector:** no se aplica reordenación silenciosa por etiquetas preferidas; las preferencias del usuario viven en «Tus etiquetas» dentro de la hoja de filtros.
- **D4. Sugerencias de etiquetas desde el backend:** `GET /api/courses/tags?q=…` devuelve etiquetas existentes con su número de cursos. Desde el campo `#` no se pueden añadir etiquetas inexistentes (el usuario selecciona de la lista). En «Tus etiquetas» siguen apareciendo las guardadas por el usuario en Ajustes (salvo las ya seleccionadas).
  - *Confirmado (2026-12-13):* recuento **global** sobre las últimas versiones (`COUNT(DISTINCT c.id)`: una etiqueta repetida en un curso cuenta una vez), sin tener en cuenta el resto del borrador. Límite **fijo de 10** (constante de dominio, sin parámetro `limit`). `q` ausente o en blanco no da error: devuelve las 10 más frecuentes; la app solo consulta con al menos 1 carácter tras recortar y quita la `#` inicial (el servidor toma `q` literal).
  - *Confirmado (2026-12-13):* se devuelve la **forma normalizada** (`search_tags`, `TextNormalizer`: minúsculas, conserva tildes), agrupando por ella; coincide con `PreferredTags` y `FilterSheetState.isSelected`. Orden: más cursos primero y, a igualdad, alfabético (`COLLATE "C"` en SQL = `String.compareTo` en memoria); sin prioridad por prefijo.
  - *Confirmado (2026-12-13):* en `sharedLogic`, puerto segregado `CourseTagGateway` (`CourseTagGateways.http`, `FakeCourseTagGateway`); `CourseGateway` y sus 7 implementaciones no cambian. `TagSuggestions.kt`/`ShowAllChip` solo se borran tras el Paso 10 y con permiso explícito.
  - *Confirmado (2026-12-13):* desplegable `#`: cargando (fila con progreso), sin coincidencias (fila no pulsable «Ninguna etiqueta coincide con «x»»), error (texto + «Reintentar» de 48 dp); las ya seleccionadas no se sugieren; elegir una vacía el campo; respuestas tardías descartadas; debounce ~300 ms en el ViewModel.
- **D5. Volver desde «Personalizar mis etiquetas ›»:** navegar a `Route.PreferredTags` **sin cerrar** `SearchViewModel.filters`; al pulsar «atrás», la hoja sigue abierta con el borrador intacto y refleja al instante las nuevas etiquetas preferidas desde `SettingsStore`.
- **D6. Restablecer filtros:** «Restablecer» sigue limpiando etiquetas, creador y fecha, conservando el texto de búsqueda **y el orden elegido** (la ordenación vive fuera de la hoja).
- **D7. Deuda técnica incluida:**
  - `II.1.5`: resolver el orden por valoración en SQL en `JdbcCourseRepository` (Paso 5).
  - `II.2.2`: refrescar/propagar valoraciones en Buscar al volver desde la ficha (Paso 4).
  - `II.3.2` / `II.3.3`: mantener `SearchViewModel` fino (hoy 216 líneas) llevando toda la lógica nueva de ordenación y autocompletado a `sharedLogic`.

## Tareas

Cada paso sigue `AGENTS.md`: proponer detalles y tests → esperar OK → implementar (TDD en lógica pura y backend) → comprobar → explicar.

### Bloque A — Tarjetas (`CourseCard`): valoraciones, «Inscrito» y frescura

- [x] **1. `sharedLogic`: valoración en `CourseSummary` y DTOs**
  - Añadir un resumen ligero de valoración (`average: Double?`, `count: Int`, valor por defecto vacío) a `CourseSummary`, `CourseSummaryDto` y `CourseDtoMappers` (tolerante si falta en JSON antiguos o fakes).
  - Reutilizar `VisibleAverage` para el redondeo visible; actualizar `DemoSearchResults` / `FakeCourseGateway` con cursos valorados y sin valorar.
  - **Aceptación:** tests TDD en `sharedLogic` (parseo con valoración, con `average: null` / `count: 0`, campo ausente, decimales sin redondear) en verde y sin comas ni paréntesis en nombres.
- [x] **2. `app`: valoración en `CourseCard`**
  - Mostrar `★ 4,8 (3) · 8 módulos · nov 2026` si tiene valoraciones y `Sin valoraciones · 6 módulos · dic 2026` si `count == 0` (reutilizando `ic_star` y `MaterialTheme.colorScheme.tertiary`).
  - Actualizar `CourseTexts.kt` para TalkBack (lectura natural sin leer el símbolo `★`, plurales correctos).
  - Textos en `values/strings.xml` y `values-en/strings.xml`; previews claro/oscuro (con valoraciones, 1 valoración, sin valoraciones).
  - **Aceptación:** `:app:testDebugUnitTest` (incluyendo `CourseTextsTest`), previews claro/oscuro y verificación visual/TalkBack.
- [x] **3. `sharedLogic` + `app`: badge `✓ Inscrito` en `CourseCard`**
  - Dividido en **3a** (datos) y **3b** (`SearchViewModel` e interfaz), acordado el 2026-12-13.
  - [x] **3a:** puerto nuevo `EnrolledCourses.enrolledCourseIds(): Flow<Set<String>>` (segregación de interfaces: `EnrollmentStore` no cambia y sus 4 dobles de test no se tocan), implementado por `InMemoryProgressStore` y `RoomProgressStore` (`ProgressDao.watchEnrolledCourseIds`) y expuesto en `ProgressModule.enrolledCourses`.
  - [x] **3b:** pasar el conjunto de IDs inscritos desde `SearchViewModel` (inyectando `EnrolledCourses`) hasta `CourseCard` (`enrolled: Boolean = false`).
  - Pintar `✓ Inscrito` en la esquina superior derecha cuando `enrolled == true` (usando colores del tema y texto en `strings.xml` + mención en `spokenText()` para TalkBack).
  - **Aceptación:** `EnrolledCoursesTest` (sharedLogic), `RoomEnrolledCoursesTest` y `ProgressModuleTest` (emulador, al cerrar el bloque), tests de `SearchViewModel`, `CourseTextsTest` y previews claro/oscuro con y sin «Inscrito».
- [x] **4. `sharedLogic` + `app`: frescura de valoraciones al volver de la ficha (deuda `II.2.2`)**
  - Propagar o refrescar la valoración de un curso en `SearchViewModel` cuando el usuario publica, edita o elimina su valoración en `ScreenCourseDetail` y vuelve atrás a Buscar (sin perder posición ni filtros).
  - **Aceptación:** test JVM que verifica que al actualizarse una valoración, la tarjeta en `SearchViewModel` refleja la nueva media/conteo sin necesidad de relanzar manualmente la búsqueda.

### Bloque B — Ordenación por Fecha y Valoraciones (`↓` / `↑`)

- [x] **5. `backend`: `sort` y `dir` con media bayesiana en `GET /api/courses` (deuda `II.1.5`)**
  - Añadir enum de criterio (`DATE`, `RATING`) y dirección (`DESC`, `ASC`) en dominio/aplicación; validar `sort` y `dir` en `SearchCourses` devolviendo `400 INVALID_PARAMETER` si no son válidos.
  - Actualizar `CourseRepository` / `JdbcCourseRepository` (`LEFT JOIN` agregado sobre `course_ratings`, media bayesiana, `NULLS LAST` en ambos sentidos, desempate `v.published_at DESC, c.id ASC`) y `InMemoryCourseRepository` con la misma especificación exacta.
  - Actualizar `backend/docs/api-cursos.md`.
  - **División (2026-12-13):**
    - [x] **5a. Dominio y aplicación** (revisión aprobada 2026-12-13; implementa `Sonnet 5.5` alto; revisa `Gemini Neon` medio): `CourseSort`, `SortDirection`, `CourseOrder`, `BayesianRating`; `SearchCoursesQuery.sort`/`dir` y su validación; puerto `search(CourseSearch, CourseOrder, PageRequest): Page<RatedCourse>`; `InMemoryCourseRepository` con valoraciones y los 4 órdenes; `JdbcCourseRepository` devuelve ya las valoraciones con el `LEFT JOIN` pero **sigue ordenando por fecha descendente** y el controlador aún pasa `sort`/`dir` nulos.
    - [x] **5b. SQL, HTTP y documentación** (revisión aprobada 2026-12-13; implementa `Sonnet 5.5` alto; revisa `Gemini Neon` alto): `ORDER BY` de los 4 órdenes en SQL con `NULLS LAST`, `sort`/`dir` en `CourseCatalogController`, `api-cursos.md`; `mvn test` completo.
  - **Aceptación:** `mvn test` en verde cubriendo los 4 órdenes, cursos sin valoraciones al final en `asc` y `desc`, caso bayesiano (pocos votos de 5★ vs muchos de 4,7★), desempates, paginación estable y `400` con parámetros inválidos.
- [x] **6. `sharedLogic`: ordenación en `CourseQuery`, HTTP y fake** *(revisión aprobada 2026-12-13)*
  - Añadir `CourseSort` (`DATE`, `RATING`) y `SortDirection` (`DESC`, `ASC`) a `CourseQuery` (por defecto `DATE` + `DESC`); actualizar `asksTheSameAs` y asegurar que `withoutFilters()` conserva el orden.
  - Enviar `sort` y `dir` en `HttpCourseGateway` **solo cuando no son los de defecto**, cada uno por separado (Fecha ↑ envía solo `dir=asc`), como `published=ANY` (acordado 2026-12-13), y soportar los 4 órdenes en `FakeCourseGateway`.
  - **Aceptación:** tests TDD en `sharedLogic` (`CourseQueryTest`, `HttpCourseGatewayTest`, `FakeCourseGatewayTest`) en verde.
- [x] **7. `app`: controles de ordenación en Buscar** *(revisión aprobada 2026-12-13)*
  - En `SearchResultsContent` (cabecera sobre la lista): `N resultados` a la izquierda; `Ordenar: Fecha ⌄` (desplegable con Fecha / Valoraciones) y botón de dirección `↓` / `↑` (48 dp) a la derecha.
  - Conectar `onSortChange` y `onToggleSortDirection` en `SearchViewModel` y `SearchActions` (reseteando a página 0 y subiendo scroll al cambiar orden).
  - Al cambiar de criterio la dirección vuelve a `↓`; elegir el criterio actual no hace nada (acordado 2026-12-13; la regla vive en `CourseQuery`, Paso 6).
  - Textos es/en, accesibilidad (anuncio claro de criterio y dirección actual en TalkBack) y previews claro/oscuro.
  - **Aceptación:** tests JVM de `SearchViewModel` + textos + previews claro/oscuro + prueba en emulador.

### Bloque C — Nueva sección «Etiquetas» en la hoja de filtros

- [x] **8. `backend`: endpoint `GET /api/courses/tags?q=…`**
  - Exponer etiquetas presentes en las últimas versiones de los cursos con su recuento de cursos, filtrables por subcadena `q` (normalizada con `TextNormalizer` y escapada con `LikePattern`), ordenadas por recuento descendente y alfabético, con límite de resultados.
  - Actualizar `backend/docs/api-cursos.md`.
  - **División (2026-12-13):**
    - [x] **8a. Dominio y aplicación** (revisión aprobada 2026-12-13; implementa `Sonnet 5.5` medio; revisa `Gemini Neon` medio): `TagQuery` (Specification con `LIMIT = 10`), `TagCount` (con `RANKING`), puerto segregado `CourseTagRepository`, caso de uso `SuggestCourseTags` e `InMemoryCourseRepository implements CourseTagRepository`.
    - [x] **8b. SQL, HTTP y documentación** (revisión aprobada 2026-12-13; implementa `Sonnet 5.5` alto; revisa `Gemini Neon` alto): `JdbcCourseTagRepository` (`unnest(v.search_tags)` sobre `CourseRows.FROM_LATEST`: se devuelve la forma normalizada, `v.tags` no hace falta), ruta en `CourseCatalogController` y `App.java` antes de `/{id}`, `api-cursos.md`, prueba en vivo contra PostgreSQL.
  - **Aceptación:** `mvn test` en verde cubriendo búsqueda vacía, subcadena, mayúsculas/espacios, caracteres `%`/`_`, recuento solo sobre última versión, orden y límite.
- [x] **9. `sharedLogic`: puerto de etiquetas y nuevo estado de `FilterSheetState`**
  - Añadir consulta de sugerencias de etiquetas (`suggestTags(query: String)`) al puerto correspondiente (`CourseGateway` o `CourseTagGateway`), adaptador HTTP (`MockEngine`) y fake.
  - Rediseñar `FilterSheetState` para gestionar: texto del campo `#`, estado de sugerencias (`Idle` / `Loading` / `Loaded(List<TagOption>)` / `Failed`), selección solo desde sugerencias o «Tus etiquetas», y lista de «Tus etiquetas» ocultando las ya seleccionadas.
  - **División (2026-12-13):**
    - [x] **9a. Puerto de etiquetas** (revisión aprobada 2026-12-13; implementa `Sonnet 5.5` medio; revisa `Gemini Neon` medio): subpaquete `course.tag` con `TagOption`, `CourseTagGateway` + `TagSuggestionsOutcome`, `CourseTagGateways.http`, `HttpCourseTagGateway` + DTOs y `FakeCourseTagGateway` (imita al servidor: subcadena con `searchKey`, orden por recuento y punto de código, máximo 10).
    - [x] **9b. Buscador de etiquetas en `FilterSheetState`** (revisión aprobada 2026-12-13; implementa `Sonnet 5.5` alto; revisa `Gemini Neon` alto): solo **añade** lo nuevo; `suggestions`, `showingAll` y `TagSuggestions` se quedan hasta el Paso 10 (la app los usa) y se quitan allí con permiso.
  - **Aceptación:** tests TDD en `sharedLogic` cubriendo cada estado y transición sin comas ni paréntesis en nombres.
- [x] **10. `app`: nueva `TagsSection`, «Tus etiquetas» y navegación a Ajustes**
  - Reescribir `TagsSection` según los dos mockups v2: chips seleccionados morados con `×`, campo `# Escribe una etiqueta`, lista desplegable (`+ etiqueta` · `N cursos`), y debajo «Tus etiquetas» (`+ chip`) o la tarjeta vacía con «Personalizar mis etiquetas ›».
  - Conectar `SettingsStore` y el debounce de búsqueda de etiquetas en `SearchViewModel` (manteniendo la clase contenida); cablear `onOpenPreferredTags` en `MainNavGraph` navegando a `Route.PreferredTags` sin cerrar la hoja.
  - Actualizar `R.string.tags_soon` (es/en) en Ajustes para quitar el «Pronto» y explicar su uso en los filtros de Buscar.
  - **División y detalles (aprobados 2026-12-13):**
    - [x] **10a. ViewModel y cableado** (revisión aprobada 2026-12-13; implementa `Sonnet 5.5` alto; revisa `Gemini Neon` alto): `AppContainer.courseTagGateway`, clase pequeña para debounce de 300 ms, petición y `cancelTagSearch(fragment)` fuera de `SearchViewModel`, `SearchViewModel.factory` con `CourseTagGateway` y `Flow<List<String>>` de preferidas desde `SettingsStore`, acciones nuevas en `SearchActions`, tests JVM. Sin cambios visibles.
    - [x] **10b. Interfaz de la sección** (revisión aprobada 2026-12-13; implementa `Gemini Neon` alto; revisa `Sonnet 5.5` alto): `TagFilterSection.kt` según los mockups v2 (chips con ×, campo `#`, desplegable con filas de sugerencia, cargando, sin coincidencias y error con «Reintentar», «Tus etiquetas» o tarjeta «Personalizar mis etiquetas ›»), textos es/en, TalkBack, previews y `FilterSheetTest`. Como la sección vieja desaparece aquí, el 10b quita también lo que es solo de la interfaz: `ShowAllChip`, `dashedBorder`, `NO_TAGS_TEXT`, `SHOW_ALL_TAGS_TEXT`, `TAGS_SECTION_HINT`, sus strings y los tests instrumentados de los chips viejos y de «Ver todas»; `onOpenPreferredTags` entra en `SearchActions` con `{}` por defecto.
    - [x] **10c. Navegación, Ajustes y limpieza** (revisión aprobada 2026-12-13; implementa `Sonnet 5.5` alto, por el pase instrumentado y el cambio de `FilterSheetState.open`; revisa `Gemini Neon` medio): `onOpenPreferredTags` → `Route.PreferredTags` sin cerrar la hoja (D5), `tags_soon` es/en, quitar `onShowAllTags`, `suggestions`, `showingAll`, `TagSuggestions` y lo que quede sin uso (`SelectableTagChip` si nadie lo usa) (**permiso dado para borrar** `TagSuggestions.kt` y `TagSuggestionsTest.kt` y los tests de «Ver todas»), pase instrumentado del Bloque C.
    - Detalle 1: si todas las preferidas ya están elegidas no se enseña nada; la tarjeta «Personalizar mis etiquetas ›» solo sale si no hay ninguna guardada.
    - Detalle 2: el desplegable solo aparece si hay algo que enseñar (cargando, lista, sin coincidencias o error); Intro en el teclado no añade nada (solo se elige tocando, D4). Los mensajes usan el fragmento de `Loaded`/`Failed`, no el texto del campo.
  - **Aceptación:** tests JVM de `SearchViewModel` y textos, previews claro/oscuro (con favoritas, sin favoritas, escribiendo con sugerencias, con chips seleccionados) y prueba en emulador (incluyendo teclado e ir y volver desde `Route.PreferredTags`).

### Cierre

- [x] **11. Batería completa, prueba manual y documentación**
  - Ejecutar `mvn test`, `./gradlew :sharedLogic:testAndroidHostTest :sharedLogic:compileKotlinIosSimulatorArm64`, `./gradlew :app:testDebugUnitTest :app:lintDebug` y tests instrumentados relevantes.
  - Prueba manual en emulador contra backend real (valoraciones, «Inscrito», refresco al volver de la ficha, los 4 órdenes, buscador de etiquetas, «Tus etiquetas» y enlace a «Personalizar mis etiquetas»).
  - Actualizar `docs/especificacion.md` (§5 Buscar) y marcar `docs/tareas/etiquetas-preferidas-buscar.md` como sustituida.

## Progreso

- **2026-12-13:** Definido el alcance, decisiones iniciales y desglose en 3 bloques (11 pasos) tras revisar las 3 capturas v2 y la deuda técnica vigente. Sin cambios en código.
- **2026-12-13:** Paso 1 implementado (CourseRating, CourseSummary.rating, CourseRatingDto, FakeCourseGateway.ratings). Revisión cruzada aprobada; `DemoSearchResults` pasa al Paso 2 (está en `app`).
- **2026-12-13:** Paso 2 implementado (CourseMetaLine, unratedMetaText, metaAfterRatingText, courseRatingCountText, course_no_ratings, course_meta_after_rating). Revisión cruzada aprobada. `:app:lintDebug` falla por un error previo ajeno (`NewApi` de `LocaleManager` en `LanguageSetting.kt`): hasta arreglarlo, cada paso comprueba solo que no hay avisos nuevos en sus ficheros.
- **2026-12-13:** Paso 3a implementado (EnrolledCourses.enrolledCourseIds, ProgressDao.watchEnrolledCourseIds, ProgressModule.enrolledCourses). Revisión cruzada aprobada (11 tests por almacén, incluido «la sesión se lee al empezar a escuchar»; `the_four_ports_are_the_same_object`).
- **2026-12-13:** Paso 3b implementado (EnrolledCourses.NONE, SearchViewModel.enrolledIds, EnrolledBadge, CourseCard.enrolled, spokenText(enrolled), course_enrolled). Revisión cruzada aprobada. Desvío aceptado: `modifier` va antes de `enrolled`/`enrolledIds` (lint `ModifierParameter`); `SearchViewModel.factory` exige el puerto sin valor por defecto.
- **2026-12-13:** Paso 4 implementado (CourseRatingUpdates, RatingSummary.toCourseRating, CourseSearchState.withRating, publicación en CourseOpinionsViewModel.loadFirstPage). Revisión cruzada aprobada (casos de concurrencia a–d correctos; `SearchViewModel` queda en 244 líneas). **Bloque A terminado.**
- **2026-12-13:** Pase único de tests instrumentados del Bloque A en el emulador (Pixel 9a): `RoomEnrollmentTest` 9, `RoomProgressFlowTest` 5, `RoomEnrolledCoursesTest` 11, `ProgressModuleTest` 8, `CourseCardTest` 21 y `ScreenSearchTest` 49; 103 en verde, sin fallos ni omitidos.
- **2026-12-13:** Decisiones del Bloque B aprobadas: prior fijo `m = 5`, `C = 3.5`; `search` devuelve `Page<RatedCourse>` en una consulta; valores por defecto fuera de la URL; volver a `↓` al cambiar de criterio; Paso 5 dividido en 5a y 5b.
- **2026-12-13:** Paso 5a implementado y con la revisión cruzada aprobada (CourseSort, SortDirection, CourseOrder, BayesianRating, SearchCoursesQuery.sort/dir, `search(CourseSearch, CourseOrder, PageRequest): Page<RatedCourse>`, `InMemoryCourseRepository(RatingRepository)` con los 4 órdenes, `CourseRows.ratedCourse` y `RATINGS_JOIN`). `mvn test` del backend: 1480 en verde. El `LEFT JOIN` de `JdbcCourseRepository` no se ejecuta en `mvn test` (no hay tests contra PostgreSQL): se probará contra la base en el 5b.
- **2026-12-13:** Paso 5b implementado y con la revisión cruzada aprobada (CourseOrderSql con los 4 `ORDER BY` y `SCORE` desde las constantes de BayesianRating, JdbcCourseRepository.search lo usa, `sort`/`dir` en CourseCatalogController, api-cursos.md; rojo verificado con 5 fallos, `mvn test` 1485 en verde). Prueba en vivo contra PostgreSQL local (10 cursos, 1 valorado): los 4 órdenes, sin parámetros = fecha `desc`, `sort` con espacios y `dir` en blanco toman el valor por defecto, paginación de 3 en 3 igual a la lista completa en los órdenes `rating` y `date asc`, y `400` con los cinco errores en el orden page, size, published, sort, dir. El caso bayesiano entre cursos valorados solo lo cubren los tests (la base tiene un único curso valorado). **Paso 5 terminado.**
- **2026-12-13:** Paso 6 implementado y con la revisión cruzada aprobada (CourseSort, SortDirection.reversed, CourseQuery.sort/direction con withSort y withReversedDirection, `withoutFilters` escribe lo que conserva, `sort`/`dir` solo si no son los de defecto en HttpCourseGateway, FakeCourseGateway ordena antes de paginar con la bayesiana; rojo con 22 fallos, 35 tests nuevos, `testAndroidHostTest` y `compileKotlinIosSimulatorArm64` sin fallos ni avisos).
- **2026-12-13:** Paso 7 implementado, pendiente de revisión (SearchSortControls con SearchResultsHeader, SortMenu y SortDirectionButton, SearchActions.onSortChange/onToggleSortDirection, SearchViewModel.onSortChange/onToggleSortDirection/searchNow, textos `search_sort_*` es/en, ic_arrow_downward; rojo con 15 fallos, 17 tests JVM nuevos y 4 de emulador compilados, `*.search.*` en verde, lint sin avisos nuevos salvo el `NewApi` previo).
- **2026-12-13:** Paso 7, corrección tras la revisión, pendiente de revisión: la lista vuelve arriba al cambiar el orden o repetir la búsqueda (`rememberSaveable(search.query, status is Loading)` en `ResultsList`), con `a_new_order_shows_its_first_result_at_the_top` y `repeating_the_same_search_starts_at_the_top` (rojo con 2 fallos, `ScreenSearchTest` 55/55 en el emulador, `*.search.*` en verde); acción «Invertir el orden» comprobada en `SemanticsActions.OnClick`, y la fila del orden pasa a un `Layout` propio (`FlowRow` pierde los hijos con `weight`).
- **2026-12-13:** Paso 7 aprobado en la segunda revisión (`ScreenSearchTest` 55/55 en el emulador, prueba manual contra el backend local superada: el curso valorado sube arriba, la lista vuelve arriba al cambiar el orden y conserva la posición al volver de un curso). **Bloque B terminado.**
- **2026-12-13:** Decisiones del Bloque C aprobadas (detalle en D4): recuento global, límite fijo 10, forma normalizada, `CourseTagGateway` segregado, estados del desplegable. Paso 8 dividido en 8a y 8b.
- **2026-12-13:** Paso 8a implementado, pendiente de revisión (TagQuery con `LIMIT = 10` y `of`/`matches` literales, TagCount con `RANKING` por punto de código, puerto segregado CourseTagRepository con el contrato en el javadoc, SuggestCourseTags, `InMemoryCourseRepository.countTags` con streams; rojo con 35 de 37 fallos, 37 tests nuevos, `mvn test` 1522 en verde). Ajuste: un curso admite como mucho 10 etiquetas y sin espacios en los extremos, así que el test del límite usa dos cursos.
- **2026-12-13:** Paso 8a aprobado en la revisión cruzada (37 tests nuevos, `mvn test` 1522 en verde, sin avisos de compilación).
- **2026-12-13:** Paso 8b implementado, pendiente de revisión (JdbcCourseTagRepository con `unnest(v.search_tags)` sobre `FROM_LATEST`, `COUNT(DISTINCT c.id)` y `COLLATE "C"`, CourseTagListResponse.Tag, `CourseCatalogController.tags`, ruta `/api/courses/tags` antes de `/{id}`, api-cursos.md; rojo sin compilar con 10 tests nuevos, `mvn test` 1532 en verde). Prueba en vivo contra PostgreSQL local con 5 cursos de prueba (autor «Prueba 8b», títulos «Prueba 8b · C1…C5»; los cursos no se pueden borrar): las llamadas dan lo esperado (orden, recuento, mayúsculas, tildes, `%`, `_` y `#` literales, solo la última versión, sin `q` las 10 más frecuentes), `GET /api/courses/{id}` sigue en 200 y la consulta de `psql` con `COUNT(DISTINCT)` coincide.
- **2026-12-13:** Paso 8b aprobado en la revisión cruzada (`mvn test` 1532 en verde, prueba en vivo repetida por el revisor). **Paso 8 terminado.** La ejecución real del SQL solo la cubre la prueba en vivo (sin tests de integración JDBC: deuda `II.1.3`, fuera de alcance).
- **2026-12-13:** Paso 9a implementado, pendiente de revisión (puerto segregado `CourseTagGateway` en `course.tag` con `TagSuggestionsOutcome` y `TagOption`, `HttpCourseTagGateway` que manda `q` recortado solo si no está en blanco y sin tocar la `#`, DTOs con Mapper y `decodeTagList`, `CourseTagGateways.http`, `FakeCourseTagGateway` que imita al servidor con límite 10 y guarda `requests`; rojo sin compilar, 22 tests nuevos en verde (21 + 1 tras la revisión), `testAndroidHostTest` completo (1913) e iOS sin fallos ni avisos).
- **2026-12-13:** Paso 9a aprobado en la segunda revisión cruzada, tras tres correcciones menores (comentario de nombres normalizados en el fake, texto con mayúsculas y doble espacio en el test literal de HTTP, test de copia de `requests`): 22 tests en `course.tag`, 1913 en total, iOS compila sin avisos.
- **2026-12-13:** Paso 9b implementado, pendiente de revisión (`TagSearch` con `TagSearchStatus` sellado y transiciones puras `withText`/`start`/`receive`/`retry`/`cancel`/`cleared`, `FilterSheetState.tagSearch` con `visibleSuggestions`, `noMatches`, `chooseSuggestion`, `choosePreferred`, `preferredToOffer(List<String>)` y `reset` que vacía el campo, `tagKey()` compartida con `PreferredTags`; rojo sin compilar, 68 tests nuevos en verde, `PreferredTagsTest` sin cambios; `FilterSheetState.kt` queda en 164 líneas). Correcciones tras la revisión: `cancel(fragment)` solo cancela la carga de ese fragmento (cancelar el viejo no borra la del nuevo) y queda documentado y probado que `receive` acepta la respuesta del texto viejo mientras se escribe más (`dat` → `datos`: `Loaded`/`Failed` del viejo y `searchNeeded` sigue pidiendo el nuevo); 72 tests nuevos (43 + 29), `sharedLogic` 1985.
- **2026-12-13:** Paso 9b aprobado en la segunda revisión cruzada. El revisor pidió descartar la respuesta de «dat» llegada mientras ya se ha escrito «datos»; el Planificador mantuvo el comportamiento (decisión acordada: se ve la última lista con su fragmento y `searchNeeded` pide el nuevo) y se documentó con comentario y tests. Se corrigió `cancel(fragment)` para que cancelar una petición vieja no borre la carga nueva. `sharedLogic` 1985 en verde, iOS sin avisos, app `*.search.*` 175. **Paso 9 terminado.**
- **2026-12-13:** Paso 10a implementado, pendiente de revisión (`TagSearchRunner` con la espera de 300 ms, la petición y `cancelTagSearch` fuera del ViewModel, `SearchViewModel.preferredTags` en vivo con `.catch { }`, `onTagTextChange`/`onChooseSuggestion`/`onChoosePreferred`/`onRetryTagSearch`, `tagRunner.stop()` también al restablecer, aplicar y cerrar, 4 acciones nuevas en `SearchActions`, `actions()` movida a `SearchViewModelActions.kt`, `AppContainer.courseTagGateway` y `preferredTagValues`, `DelayedCourseTagGateway`; rojo sin compilar, 31 tests nuevos en verde, `*.search.*` 206). Cambio de firma: `SearchViewModel.factory` no tiene valores por defecto, así que se amplió su llamada (`FakeCourseTagGateway(), emptyFlow()` + imports) en `SearchViewModelTest`, `SearchViewModelEnrolledTest` y `SearchViewModelRatingUpdatesTest`, sin tocar nada más de ellos.
- **2026-12-13:** Paso 10a, corrección tras la revisión, pendiente de revisión: `TagSearchRunner.retry()` solo pide si `retryTagSearch()` cambió la hoja (antes, un segundo toque en «Reintentar» durante `Loading` lanzaba otra petición que cancelaba la primera y su cancelación dejaba la nueva en `Idle`); tests nuevos: reintentar durante la carga (rojo con 1 fallo), reintentar con la espera de otro texto en marcha, vaciar el campo con una petición en camino y el `factory` conecta el gateway y las preferidas; `SearchViewModelTagSuggestionsTest` 35 tests.
- **2026-12-13:** Paso 10a aprobado en la segunda revisión cruzada (`retry` solo pide si la hoja cambió, para que un doble toque en «Reintentar» no pierda la respuesta; 35 tests en `SearchViewModelTagSuggestionsTest`, `*.search.*` 210, `testDebugUnitTest` 986 sin fallos). Se descartó, por no poder probarse bien, comprobar en el `catch` que el trabajo cancelado sigue siendo el actual.
- **2026-12-13:** Paso 10b implementado, pendiente de revisión (`TagSearchField` 79 líneas, `TagSuggestionList` 158 líneas, `TagFilterSection` 143 líneas; `RemovableFilterChip` con colores opcionales y `AddTagChip` en `FilterChips.kt`; `preferredTags` cableado desde `MainNavGraph` hasta `TagFilterSection`; `onOpenPreferredTags` en `SearchActions`; textos `filters_*` es/en nuevos y quitados los viejos de `TagsSection`/`ShowAllChip`/`dashedBorder`; ajustes tras la revisión: `SectionTitle` sin `hint`, `clearAndSetSemantics` en el indicador de `LoadingSuggestionsRow`, tests de «todas las sugerencias ya elegidas», espacio vertical 0 en ambos `FlowRow` y ausencia de `ProgressBarRangeInfo`; `FilterTextsTest` rojo→verde con 25 tests, `*.search.*` 213/213, `FilterSheetTest` 63 tests compilados, `lintDebug --rerun` regenerado sin avisos en nuestros ficheros ni recursos sin usar).

- **2026-12-13:** Paso 10b aprobado en la segunda revisión cruzada (sin `hint` en `SectionTitle`, test de todas las sugerencias elegidas = fila «Ninguna etiqueta coincide», tests de espacio vertical 0 en los dos `FlowRow`, indicador de carga fuera de la semántica fusionada). `*.search.*` 213 en verde; los instrumentados solo compilan (pase en el 10c). Lint comprobado por el Planificador: informe posterior a la última edición, sin avisos en las líneas ni ficheros del 10b; errores previos `LanguageSetting.kt:39` e `InSpanishTest.kt:36`.
- **2026-12-13:** Paso 10c implementado, pendiente de revisión (`onOpenPreferredTags` → `Route.PreferredTags` con la función recordada y protegida con `onlyWhenResumed`, sin cerrar la hoja; `actions(onOpenPreferredTags = {}, onCourseClick)` con `onCourseClick` el último; `tags_soon` → `tags_shown_in_search` es/en; quitados `TagSuggestions`, `showingAll`, `visibleTags`, `canShowAll`, `showAll`, `onShowAllTags` y `SelectableTagChip`, y `FilterSheetState.open(applied)`; `sharedLogic` 1960 y `testDebugUnitTest` 987 en verde; `lintDebug` solo con `LanguageSetting.kt:39` e `InSpanishTest.kt:36`; pase instrumentado: `FilterSheetTest` 63, `FilterChipsTest` 14, `ScreenSettingsTest` 18 y `ScreenSearchTest` 56, tras ajustar `the_sheet_reports_through_the_screen_actions` a la hoja nueva; falta la prueba manual en el emulador).
- **2026-12-13:** Paso 10c aprobado en la revisión cruzada (sin bloqueantes; los dos comentarios obsoletos «Pronto» de `SettingsContent` y `ScreenPreferredTags` ya corregidos). `sharedLogic` 1960 y `:app:testDebugUnitTest` 987 (la cifra prevista de 984 partía de una base sin los 3 tests de `FilterTextsTest` del 10b), lint sin avisos nuevos, pase instrumentado 151 en verde (`FilterSheetTest` 63, `ScreenSearchTest` 56, `FilterChipsTest` 14, `ScreenSettingsTest` 18). Paso 10 completo. Queda para el Paso 11 la prueba manual (a)–(d).
- **2026-12-14:** Paso 11 implementado, pendiente de revisión. Batería completa: `mvn test` 1532, `:sharedLogic:testAndroidHostTest` 1960, `compileKotlinIosSimulatorArm64` sin fallos ni avisos de código, `:app:testDebugUnitTest` 987, todos en verde con `--rerun`; `:app:lintDebug` solo con los dos errores previos (`LanguageSetting.kt:39` e `InSpanishTest.kt:36`) y sin avisos nuevos. Instrumentados sin repetir (Progreso): Bloque A 103, Bloque B `ScreenSearchTest` 55 y Bloque C 151. Prueba manual en el emulador contra el backend real (Bloques A, B y C, puntos (a)–(d)): superada por los estudiantes, todo funcionó. Documentación: `especificacion.md` §5 Buscar y la línea de Ajustes, `etiquetas-preferidas-buscar.md` como sustituida en Buscar, nota en la decisión N de `ajustes.md` y Relevo final. `[ ] 11` sin marcar.
- **2026-12-14:** Paso 11 aprobado en la revisión cruzada (solo documentación; código sin cambios). Corregida la cifra de `SearchViewModel` en el Relevo a 284 líneas reales tras el 10c. **Tarea terminada**: los 11 pasos aprobados.
- **2026-12-14:** Añadidas al workspace de Yaak (`backend/yaak/workspace/`, carpeta `fl_jjUAUPZHxR`) las 8 peticiones de `sort`/`dir` en `GET /api/courses` y `GET /api/courses/tags?q=`. Revisión cruzada aprobada (142 YAML válidos, IDs y `sortPriority` 23.0–30.0 únicos, formato de fechas sin `Z`).

## Siguiente paso

**PR de la rama `dev/improve-search-filter` a `develop`** (lo abrimos nosotros). Todos los pasos están aprobados.
