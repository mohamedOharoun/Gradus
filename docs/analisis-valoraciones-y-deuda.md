# Análisis: valoraciones en la app Android y deuda técnica del proyecto

Fecha: 2026-11-30 · Rama de referencia: `dev/course-ratings` (backend de valoraciones cerrado, pasos 1–6 en `backend/docs/tareas/valoraciones-cursos.md`, 1.120 tests en verde).

Este documento recoge dos análisis complementarios pensados como base de planificación:

1. **Parte I:** qué falta para llevar la funcionalidad de **valoraciones de cursos** a la app Android (`sharedLogic` + `app`), capa por capa, con decisiones previas y riesgos.
2. **Parte II:** inventario detallado de la **deuda técnica** actual detectada en el código (`backend/`, `sharedLogic/`, `app/` y documentación), con su impacto y el momento óptimo para abordarla.
3. **Parte III:** **matriz de priorización** para decidir qué atacar antes, durante y después de implementar las valoraciones en la app.

---

## Parte I — Qué falta para implementar valoraciones en la app

### I.1. Contrato del backend ya disponible

El servidor ya expone todo lo necesario (contrato en `backend/docs/api-cursos.md`):

| Superficie | Método y ruta | Sesión | Qué devuelve relevante para valoraciones |
|---|---|---|---|
| Valorar / editar nota | `PUT /api/courses/{id}/ratings/me` | Sí | Cuerpo `{ "stars": 4.5 }`. Responde `200` con `{ "stars": 4.5, "rating": { "average": 4.333333333333333, "count": 3 } }`. |
| Consultar nota propia | `GET /api/courses/{id}/ratings/me` | Sí | `200` con `{ "stars": 4.5 }` o `{ "stars": null }` si el usuario (o el autor) no ha valorado. `404` solo si el curso no existe. |
| Búsqueda de cursos | `GET /api/courses?...` | No | Cada elemento de `items[]` incluye `"rating": { "average", "count" }`. |
| Ficha / descarga | `GET /api/courses/{id}` y `.../versions/{v}` | No | `"rating": { "average", "count" }` al nivel raíz junto a `"id"` y `"content"`. |
| Mis cursos | `GET /api/users/me/courses` | Sí | Cada elemento de `courses[]` incluye `"rating": { "average", "count" }`. |
| Publicar v1 / v2+ | `POST /api/courses` y `.../versions` | Sí | `course.rating`: `null`/`0` en v1; conserva la valoración acumulada del curso en v2+. |

Reglas del contrato que la app debe respetar:
- Escala: **0,5 a 5 estrellas en pasos de 0,5** (no existe el 0).
- Sin valoraciones: `"average": null` y `"count": 0` (nunca `0.0`).
- La media llega **sin redondear** (`Double?`); la app decide el formato visual (p. ej., `4,3` en español / `4.3` en inglés).
- Las valoraciones son **del curso entero**, no de una versión concreta.
- El autor **no puede valorar su propio curso** (`403 CANNOT_RATE_OWN_COURSE` en el campo `id`).
- Nota fuera de escala o ausente: `400 INVALID_RATING` en el campo `stars`.

---

### I.2. Capa compartida `sharedLogic` (Kotlin puro + TDD)

Toda la lógica de negocio, validaciones, formateo puro, DTOs y comunicación HTTP vive en `sharedLogic/src/commonMain/` sin dependencias de Android ni Java, probada con `kotlin.test` (`./gradlew :sharedLogic:testAndroidHostTest`).

#### 1. Modelo de dominio (`dominio/course/rating/` o `dominio/course/`)

- **`RatingScore` (*value object*):**
  - Representar la nota internamente como `halfStars: Int` (`1..10`), igual que en el backend, o como `enum` / `value class` con *factory method* `RatingScore.ofHalfStars(Int)` y `RatingScore.fromStars(Double): RatingScore?`.
  - Propiedad `stars: Double` (`halfStars / 2.0`).
  - *Ventaja:* por tipos resulta imposible construir una nota inválida (`0`, `4.3`, `5.5`) desde la UI o los tests.
- **`RatingSummary`:**
  - `data class RatingSummary(val average: Double?, val count: Long)` con invariantes en `init` (`count >= 0`, si `count == 0L` entonces `average == null`, si `count > 0L` entonces `average != null && average in 0.5..5.0`) y constante `RatingSummary.NONE = RatingSummary(average = null, count = 0)`.
  - Propiedad de conveniencia `val hasRatings: Boolean get() = count > 0L && average != null`.
- **Integración en el modelo existente de cursos:**
  - En `CourseSummary.kt`: añadir `val rating: RatingSummary = RatingSummary.NONE`. Al darle valor por defecto no rompe instantáneamente tests ni `DemoSearchResults` existentes, aunque conviene actualizar los datos de ejemplo para probar tarjetas con y sin valoración.
  - En `Course.kt`: decidir si `rating: RatingSummary = RatingSummary.NONE` vive directamente en `Course` o dentro de `Publication`.
    - *Recomendación:* en `Course` (o con valor por defecto `RatingSummary.NONE`), porque la valoración cambia de forma independiente a la publicación (una publicación es inmutable por versión; la valoración cambia cuando los estudiantes votan) y así se actualiza limpiamente con `course.copy(rating = newRating)`.
  - En `AuthorCourseItem.kt` («Mis cursos»): como ya envuelve `published: CourseSummary?`, hereda `published?.rating` automáticamente sin cambiar su estructura.

#### 2. Códigos de error (`ApiErrorCode.kt`)

- Añadir en `sharedLogic/.../account/ApiErrorCode.kt` (en el mismo orden que `ErrorCode.java` del backend):
  - `INVALID_RATING`
  - `CANNOT_RATE_OWN_COURSE`
- Actualizar los tests de `ApiErrorCode` para fijar su mapeo con `ApiErrorCode.fromName(...)`.

#### 3. DTOs, mappers y compatibilidad con copias offline (`course/http/`)

- **En `CourseDtos.kt`:**
  - Añadir `@Serializable internal data class RatingSummaryDto(val average: Double? = null, val count: Long = 0)`.
  - Añadir `val rating: RatingSummaryDto? = null` a `CourseSummaryDto` y a `CourseVersionDto`.
  - **Punto crítico de compatibilidad offline:** `OfflineCourseGateway` guarda `CourseVersionDto` serializado en la tabla Room `course_copies`. Los usuarios que ya tengan cursos guardados antes de esta actualización tienen JSON **sin el campo `rating`**. Declarar `rating: RatingSummaryDto? = null` garantiza que las copias antiguas sigan decodificándose sin fallo (mapeando `null` → `RatingSummary.NONE`).
- **En `CourseDtoMappers.kt`:**
  - Mapear `RatingSummaryDto?.toRatingSummary()`: si es `null` o inconsistente (defensivo ante respuestas inesperadas), devolver `RatingSummary.NONE` o marcar decodificación fallida según la política del mapper.
  - Propagar `rating` al construir `CourseSummary` (usado por búsqueda y «Mis cursos») y `Course` (usado por `GET /api/courses/{id}`).
- **En `CourseDtoEncoder.kt`:**
  - Incluir `rating = course.rating.toDto()` al codificar `CourseVersionDto` para que las copias offline recién guardadas conserven también la última valoración conocida.
  - Revisar los tests de ida y vuelta (*round-trip*) de `CourseDtoEncoder` / `CourseDtoMappers`.

#### 4. Puerto y adaptadores de valoraciones (`RatingGateway`)

Siguiendo el mismo patrón de `SubmissionGateway` y `CoursePublicationGateway`:

- **Resultados sellados (tipos suma):**
  - `MyRatingOutcome`:
    - `Found(val score: RatingScore?)` (`null` si aún no ha valorado)
    - `CourseNotFound` (`404`)
    - `SessionExpired` (`401`)
    - `Unreachable` (red / timeout)
    - `ServerFailure` (5xx / cuerpo inesperado)
  - `RateCourseOutcome`:
    - `Rated(val score: RatingScore, val summary: RatingSummary)` (`200`)
    - `OwnCourse` (`403 CANNOT_RATE_OWN_COURSE`)
    - `InvalidRating` (`400 INVALID_RATING`)
    - `CourseNotFound` (`404`)
    - `SessionExpired` (`401`)
    - `Unreachable`
    - `ServerFailure`
- **Puerto:**
  ```kotlin
  interface RatingGateway {
      suspend fun myRating(session: Session, courseId: String): MyRatingOutcome
      suspend fun rate(session: Session, courseId: String, score: RatingScore): RateCourseOutcome
  }
  ```
- **Adaptador HTTP (`HttpRatingGateway`):**
  - Reutiliza `gradusHttpClient()` y `callServer(...)`.
  - `GET $baseUrl/api/courses/{courseId}/ratings/me` con `bearerAuth(session.token)` y `appendPathSegments(..., encodeSlash = true)`.
  - `PUT $baseUrl/api/courses/{courseId}/ratings/me` con `bearerAuth(session.token)`, `ContentType.Application.Json` y cuerpo `RateCourseRequestDto(score.stars)`.
  - Traduce `400` inspeccionando `ErrorResponseDto` (`INVALID_RATING` → `InvalidRating`; otro 400 → `ServerFailure`) y `403` (`CANNOT_RATE_OWN_COURSE` → `OwnCourse`; otro 403 → `ServerFailure`).
  - Tests con `MockEngine` de Ktor cubriendo todos los códigos HTTP (`200` con nota y con `null`, `400`, `401`, `403`, `404`, `500`, JSON corrupto, `IOException` y `CancellationException`).
- **Fábrica y doble de pruebas:**
  - `RatingGateways.http(baseUrl)` (patrón Factory Method).
  - `FakeRatingGateway` (en `commonMain`, como `FakeCourseGateway` / `FakeSubmissionGateway`, para usar en previews y tests de ViewModel).

#### 5. Reglas puras de presentación y decisión

- **Elegibilidad en cliente (función pura comprobable):**
  - Dado un `Course` y un `Account?` (sesión actual), decidir si el usuario:
    - no tiene sesión (no puede valorar),
    - es el autor (`course.publication?.author?.id == account.id`, no puede valorar),
    - o es un usuario distinto (puede valorar).
- **Formateo de nota media:**
  - Redondeo visual a 1 decimal (p. ej. `4.3333...` → `4,3` en español / `4.3` en inglés, `4.0` → `4,0` o `4` según Figma). Conviene fijar el criterio con tests unitarios (incluido el caso límite `4.96` → `5,0` y cómo se separa decimal por locale).

---

### I.3. Capa de datos y coherencia de caché en `app/data/`

#### 1. Cableado en `AppContainer.kt`
- Añadir `val ratingGateway: RatingGateway by lazy { RatingGateways.http(BASE_URL) }`.
- Pasar `ratingGateway` y `sessionStore` (y el actualizador/invalidador de caché) a `CourseDetailDestination` → `CourseDetailViewModel.factory(...)`.

#### 2. Coherencia de caché tras valorar (punto sutil importante)
Hoy existen **tres sitios** donde un curso puede estar en memoria o disco al volver de valorar:
1. **`CachingCourseGateway` (memoria):** guarda `Map<String, Course>`. Si el usuario valora un curso en la ficha, el servidor devuelve el nuevo `RatingSummary`, pero si no actualizamos o invalidamos `CachingCourseGateway`, al cerrar y volver a abrir la ficha reaparecerá el `RatingSummary` viejo.
   - *Opciones:*
     - Mínima: llamar a `courseGateway.invalidate(courseId)` tras un `RateCourseOutcome.Rated` (fuerza recarga en la próxima apertura, pero requiere red).
     - Mejor: añadir un método `updateRating(courseId: String, rating: RatingSummary)` (o un pequeño bus/estado de cambios en caché) que actualice el `Course` en memoria y también refresque la copia local en `OfflineCourseGateway` si existiera.
2. **`SearchViewModel` (resultados en memoria):** si el usuario busca cursos, entra a la ficha de uno, lo valora y pulsa «Atrás», la tarjeta en `ScreenSearch` seguirá mostrando el `CourseSummary` viejo salvo que se refresque o escuche actualizaciones de valoraciones.
3. **`MyCoursesViewModel`:** el autor no puede valorarse a sí mismo, así que aquí el dato solo cambia cuando otros usuarios valoran (basta con el refresco normal de la pantalla).

---

### I.4. Capa de interfaz y estado en `app/ui/` (Compose + Material 3)

#### 1. Mostrar la valoración (solo lectura) en tres superficies

1. **Tarjetas del catálogo (`CourseCard.kt` + `CourseTexts.kt`):**
   - Según el Figma mencionado en `docs/tareas/buscar-cursos.md`, la tarjeta muestra algo como `★ 4,7 (32)`.
   - Actualizar `CourseCard` para mostrar la estrella + media + conteo cuando `course.rating.hasRatings` (y el texto o ausencia acordada cuando `count == 0`).
   - Actualizar `CourseSummary.spokenText()` en `CourseTexts.kt` para que **TalkBack** lea la valoración de forma natural (p. ej. «4,7 estrellas, 32 valoraciones», sin leer el carácter `★` como «estrella negra»).
   - Añadir previews en `CourseCardEdgeCasesPreview` (curso valorado con decimales, curso con 1 valoración en singular, curso sin valoraciones).
2. **Ficha del curso (`CourseDetailHeader.kt` / `CourseDetailContent.kt`):**
   - Hoy `CourseDetailHeader` tiene dos variantes:
     - **No inscrito (`UnenrolledStats`):** fila dividida con `StatColumn` (módulos | fecha de publicación). Aquí encaja de forma muy natural una tercera columna de valoración (`★ 4,7` / `32 valoraciones`, o `—` / `Sin valorar`) o un badge junto al autor.
     - **Inscrito (`EnrolledProgress`):** muestra fecha de publicación y barra de progreso; aquí habría que mostrar también el resumen de valoración del curso.
3. **Tarjetas de «Mis cursos» (`AuthorCourseCard.kt`):**
   - El backend ya envía `rating` en `GET /api/users/me/courses`. Mostrar `★ 4,7 (32)` en los cursos publicados permite al autor ver cómo está valorado su curso (sin permitirle valorarse).
   - *Resuelto en `dev/my-courses-polish` (2026-12-20).*

#### 2. Interactuar: ver tu nota, valorar y editar valoración (`CourseDetailViewModel` + `ScreenCourseDetail`)

- **Estado en `CourseDetailState.Ready`:**
  - Añadir un subestado dedicado (tipo suma), p. ej. `CourseRatingState`:
    - `Hidden` (el usuario es el autor o no tiene sesión — o un estado específico `SignInRequired` si queréis mostrar un aviso/botón para iniciar sesión)
    - `Loading` (cargando `GET …/ratings/me` en paralelo o justo tras cargar el curso)
    - `Ready(val myScore: RatingScore?, val saving: Boolean = false, val error: RatingError? = null)`
    - `LoadFailed` (falló al leer la nota propia; ofrece «Reintentar» sin bloquear la ficha del curso)
  - Con esto, el curso se puede leer, inscribirse y estudiar **aunque falle la petición de `GET …/ratings/me`**.
- **Flujo en `CourseDetailViewModel`:**
  - Al llegar a `CourseDetailState.Ready`:
    1. Comprueba la sesión actual (`sessionStore.current()`).
    2. Si hay sesión y `session.account.id != course.publication?.author?.id`, lanza `ratingGateway.myRating(session, courseId)`.
    3. Al elegir/confirmar una nota (`onRate(score: RatingScore)`):
       - Guardia contra doble toque (`if (saving) return`).
       - Pasa a `saving = true` y llama a `ratingGateway.rate(session, courseId, score)`.
       - Con `Rated(score, summary)`: actualiza `course = course.copy(rating = summary)` y `myScore = score`, limpia error y actualiza/invalida caché.
       - Con `SessionExpired`: limpia la sesión (como en `UnenrollFromCourse` / `SessionMonitor`) para disparar el flujo estándar de sesión caducada.
       - Con `OwnCourse` / `InvalidRating` / `CourseNotFound` / `Unreachable` / `ServerFailure`: muestra mensaje claro y permite reintentar cuando tenga sentido.
  - Añadir los eventos correspondientes a `CourseDetailActions` (*state hoisting*: la pantalla no toca el ViewModel directamente).

#### 3. Componente reutilizable de selector de estrellas (`ui/components/`)

- **Reto de UX y accesibilidad con medias estrellas (0,5 a 5):**
  - En una pantalla táctil, pulsar exactamente la mitad izquierda o derecha de 5 estrellas pequeñas suele ser incómodo y difícil de cumplir con la regla de **zonas táctiles ≥ 48 dp** (`AGENTS.md` §6).
  - **Alternativas de diseño a evaluar con el Figma:**
    - *Opción 1 (Selector con botones `-` / `+` de 0,5 o `Slider` con 9 pasos + estrellas visuales arriba):* zonas táctiles de 48 dp garantizadas, súper accesible en TalkBack y exacto para elegir `3,5` o `4,5` a la primera.
    - *Opción 2 (5 estrellas interactivas donde tocar la misma estrella alterna entre entera y media, o mitad izquierda/derecha en un diálogo/hoja ancho):* más visual si las estrellas miden al menos 48 dp, pero requiere buena explicación accesible.
  - Usar siempre colores del tema (`MaterialTheme.colorScheme` o un token nuevo en `Color.kt` si el Figma usa un color ámbar/dorado específico para la estrella, definiendo variantes claro y oscuro).
  - Incluir `@LightDarkPreviews` para vacío, media estrella (`3,5`), lleno (`5,0`) y deshabilitado/enviando.

#### 4. Internacionalización (`values/strings.xml` y `values-en/strings.xml`)

La app ya es bilingüe (español por defecto en `res/values/` e inglés en `res/values-en/`). Todos los textos visibles y de TalkBack deben añadirse en **ambos ficheros** (usando `UiText`, `R.string` y `R.plurals`):
- Etiquetas de resumen («Sin valoraciones» / «No ratings yet», plural «1 valoración / N valoraciones» / «1 rating / N ratings»).
- Acción de valorar («Valorar curso» / «Tu valoración» / «Cambiar valoración» / «Enviar»).
- Mensajes de error (sin conexión, error del servidor, no puedes valorar tu propio curso, curso no encontrado).
- Descripciones accesibles para TalkBack («4,5 de 5 estrellas», «Seleccionar valoración», etc.).

---

### I.5. Decisiones previas antes de empezar (para `docs/tareas/valoraciones-app.md`)

Antes de escribir código, conviene cerrar estas 5 decisiones concretas:
1. **Diseño visual (Figma):** dónde aparece la valoración en `CourseCard`, `CourseDetailHeader` (inscrito y no inscrito) y `AuthorCourseCard`, y qué se muestra cuando `count == 0` (ocultar vs «Sin valorar»).
2. **Interacción de valorar:** ¿control integrado en el cuerpo de la ficha o botón que abre un *bottom sheet* / diálogo? ¿Cómo se eligen las medias estrellas (slider/pasos vs toque en estrellas)?
3. **Usuario sin sesión en la ficha:** ¿ocultar el bloque de valorar o mostrar un aviso «Inicia sesión para valorar»?
4. **Refresco al volver atrás:** al valorar un curso y volver a `ScreenSearch`, ¿actualizamos la tarjeta en vivo o basta con la próxima búsqueda?
5. **Color de la estrella:** ¿usamos un color existente del `MaterialTheme.colorScheme` (p. ej. `primary` / `tertiary`) o definimos un token semántico nuevo en `Color.kt` (claro + oscuro) tomado del Figma?

#### Plan sugerido en pasos pequeños (cuando empecéis)
1. **Paso 1 (`sharedLogic` dominio + `ApiErrorCode`):** `RatingScore`, `RatingSummary`, `CourseSummary.rating`, `Course.rating`, `ApiErrorCode` y funciones puras de elegibilidad/formateo (TDD).
2. **Paso 2 (`sharedLogic` HTTP + offline):** `RatingSummaryDto` en `CourseDtos`/`CourseDtoMappers`/`CourseDtoEncoder` (verificando compatibilidad con copias antiguas sin `rating`), `RatingGateway`, `HttpRatingGateway` (`MockEngine`) y `FakeRatingGateway` (TDD).
3. **Paso 3 (`app` lectura en UI):** mostrar valoraciones en `CourseCard`, `CourseDetailHeader` y `AuthorCourseCard` + textos en español/inglés + TalkBack + previews.
4. **Paso 4 (`app` escritura en UI):** componente selector de medias estrellas, integración en `CourseDetailViewModel`/`ScreenCourseDetail`/`AppContainer` y actualización de caché + pruebas en emulador contra el backend real.

---

## Parte II — Deuda técnica del proyecto (para futuras ampliaciones o refactors)

Todos los puntos siguientes han sido verificados directamente en el estado actual del código.

### II.1. Backend (`backend/`)

#### 1. Cuerpo literal `null` devuelve HTTP 500 en usuarios y sesiones *(Severidad: Alta — bug de contrato)*
- **Ubicación:**
  - `backend/.../web/UserController.java` (líneas 36, 58, 73 y 92: `POST /api/users`, `PATCH /api/users/me`, `PUT /api/users/me/password`, `DELETE /api/users/me`).
  - `backend/.../web/SessionController.java` (línea 26: `POST /api/sessions`).
- **Qué ocurre hoy:** llaman directamente a `ctx.bodyAsClass(...)`. Cuando el cliente envía literalmente `null`, `JavalinJackson` lanza `NullPointerException`, que no captura `ExceptionHandlers::invalidJson` (`JacksonException`), devolviendo un **500 Internal Server Error** en lugar de `400 MALFORMED_BODY`.
- **Por qué importa:** rompe el contrato de errores de la API en 5 endpoints públicos/principales y genera trazas de error 500 en logs ante peticiones malformadas triviales.
- **Solución concreta:** la pieza reutilizable ya existe y está probada desde el paso 4 de valoraciones: sustituir `ctx.bodyAsClass(...)` por `RequestBody.read(ctx, ...)` y responder con `ExceptionHandlers.malformedBody(ctx)` si devuelve `Optional.empty()`, añadiendo tests de cuerpo `null` similares a `RatingNullBodyTest`.

#### 2. Respuesta `404 COURSE_NOT_FOUND` duplicada en varios controladores *(Severidad: Baja)*
- **Ubicación:**
  - `web/course/CourseCatalogController.java` (l. 60)
  - `web/course/CoursePublicationController.java` (l. 154)
  - `web/rating/RatingController.java` (l. 80)
  - `web/progress/ProgressController.java` (l. 59)
  - `web/submission/SubmissionReplies.java` (l. 63)
- **Qué ocurre hoy:** cada controlador construye por su cuenta el `404` con `ErrorCode.COURSE_NOT_FOUND` (con ligeras variaciones de campo `"id"` / `"version"` / `"courseId"` y mensaje).
- **Solución concreta:** extraer un helper pequeño en `web/course/` o `web/` (p. ej. `CourseErrors.notFound(ctx, field)` o similar) para mantener un único punto de verdad sin mezclar controladores.

#### 3. Falta de tests automatizados de integración JDBC y del cableado de `App.main` *(Severidad: Media-Alta)*
- **Ubicación:** `backend/.../App.java` (150 líneas) y `backend/.../infrastructure/persistence/Jdbc*.java`.
- **Qué ocurre hoy:**
  - Toda la lógica y los DTOs tienen una batería excelente (1.120 tests unitarios), pero los repositorios JDBC y las migraciones SQL (`001`..`007`) se verifican manualmente levantando un Docker desechable, y `App.java` construye y arranca Javalin directamente dentro de `main(...)`, por lo que tests como `RatingTestServer` tienen que volver a registrar a mano las rutas.
- **Por qué importa:** cada nueva tabla, índice, `ON DELETE CASCADE` o nueva ruta en `App` depende de comprobaciones manuales; un despiste en el orden de rutas, un `requireSession.around` olvidado o un cambio en un `JOIN` no lo detectaría `mvn test`.
- **Solución concreta (en dos niveles):**
  1. *Sin dependencias nuevas (bajo coste):* extraer un método de paquete `App.createServer(DataSource, Clock, ...)` o separar el registro de rutas (`Routes.register(config, controllers...)`) para que los tests de endpoints prueben el **cableado real** de `App` en memoria.
  2. *Cuando se introduzca CI/CD:* añadir un perfil Maven de tests de integración (`*IT.java` con Failsafe + Testcontainers o PostgreSQL en CI) que ejecute las migraciones y pruebe todos los `Jdbc*Repository`.

#### 4. Respuesta HTTP 413 sin `ErrorResponse` en rutas JSON *(Severidad: Baja-Media)*
- **Ubicación:** `backend/.../App.java` (`config.http.maxRequestSize = CourseContent.MAX_SIZE_BYTES`).
- **Qué ocurre hoy:** las rutas de subida de cursos/fotos controlan el tamaño explícitamente, pero en rutas JSON pequeñas (`POST /api/users`, `POST /api/sessions`, `PUT …/ratings/me`, etc.) superar los 2 MiB devuelve el `413` plano por defecto de Javalin sin formato `ErrorResponse`.
- **Solución concreta:** registrar un manejador de excepción para `HttpResponseException` / `ContentTooLargeResponse` o un error handler para el código 413 que devuelva `ErrorResponse` uniforme cuando el cuerpo de respuesta esté vacío.

#### 5. Escalabilidad de «Mejor valorados» y desempate de pocas valoraciones *(Severidad: Media — deuda deliberada)*
- **Ubicación:** `application/course/SearchCourses.java`, `infrastructure/persistence/CourseSearchSql.java` y `JdbcRatingRepository.java`.
- **Qué ocurre hoy:** la búsqueda hace 2 consultas (página de cursos ordenada por fecha + `summariesOf` por lote). Es limpio y óptimo para el orden actual (Decisión M), pero **no permite ordenar en SQL por media de valoración** sin cargar todos los cursos.
- **Cuando llegue «Mejor valorados»:** habrá que elegir entre:
  - `LEFT JOIN` / subconsulta agregada en `CourseSearchSql`, o
  - desnormalizar `rating_count` y `rating_half_star_sum` en la tabla `courses` actualizándolos dentro de la transacción de `save` (Decisión E).
  - Además, definir la regla de ranking (p. ej. mínimo de valoraciones o media bayesiana) para que un único voto de 5★ no supere a un curso con 100 votos de 4,8★.

#### 6. Sincronización pendiente en Yaak de escritorio *(Severidad: Baja — operativa)*
- **Ubicación:** `backend/yaak/workspace/` (carpeta `yaak.fl_vR4kLm2QxN.yaml` + 18 peticiones).
- **Qué ocurre hoy:** los YAML están validados sintácticamente y probados con `curl`, pero sigue pendiente confirmar desde la interfaz gráfica de Yaak que las 18 peticiones se sincronizan y pasan en verde.

---

### II.2. Lógica compartida (`sharedLogic/`)

#### 1. Infraestructura HTTP transversal viviendo en el paquete `account/http/` *(Severidad: Media)*
- **Ubicación:**
  - `sharedLogic/.../account/ApiErrorCode.kt`
  - `sharedLogic/.../account/http/GradusHttpClient.kt`
  - `sharedLogic/.../account/http/HttpAccountGateway.kt` (define la función compartida `internal suspend fun <T> callServer(...)`)
  - `sharedLogic/.../account/http/AccountDtos.kt` (define `ErrorResponseDto` y `FieldErrorDto`)
- **Qué ocurre hoy:** `course/http/`, `course/progress/http/`, `course/publication/http/` y `submission/http/` importan todos `callServer`, `gradusHttpClient`, `ErrorResponseDto` y `ApiErrorCode` desde `dominio.account.*`.
- **Por qué importa:** a medida que se añaden dominios nuevos (`rating`, futuras `opinions`), todos acaban dependiendo del paquete `account` por razones puramente técnicas, desdibujando las fronteras entre dominios.
- **Solución concreta:** mover `GradusHttpClient.kt`, `callServer`, `ErrorResponseDto` / `FieldErrorDto` y `ApiErrorCode` a un paquete transversal `dominio/http/` (o `dominio/network/`). Refactor mecánico y seguro con los tests de `sharedLogic`.

#### 2. `CachingCourseGateway` no propaga actualizaciones en caliente *(Severidad: Media)*
- **Ubicación:** `sharedLogic/.../course/CachingCourseGateway.kt`.
- **Qué ocurre hoy:** solo ofrece `cached(id): Course?` e `invalidate(courseId)`, sin un `Flow` observable ni actualización parcial de metadatos (como `rating`).
- **Por qué importa:** en cuanto una acción del usuario en una pantalla cambia metadatos que también se ven en otra pantalla viva en el *backstack* (valorar un curso en `ScreenCourseDetail` mientras `ScreenSearch` sigue debajo, o publicar una opinión en el futuro), la pantalla anterior queda mostrando datos obsoletos.
- **Solución concreta:** al implementar valoraciones en la app, valorar añadir un pequeño estado observable de resúmenes actualizados (p. ej. `ratingUpdates: StateFlow<Map<String, RatingSummary>>` o actualizar `CachingCourseGateway`) en lugar de forzar recargas completas de red.

#### 3. Restos de la plantilla KMP sin usar *(Severidad: Baja)*
- **Ubicación:** `sharedLogic/.../gradus/` (`Greeting.kt`, `GreetingUtil.kt`, `Platform.kt`), además de los módulos `sharedUI/`, `androidApp/` e `iosApp/`.
- **Qué ocurre hoy:** son archivos de arranque de la plantilla KMP que no se usan en `app/`.
- **Cuándo abordarlo:** decidir antes de la entrega final de la asignatura si eliminar el paquete `gradus/` de ejemplo (dejando limpio `sharedLogic`) y documentar el estado de `sharedUI`/`iosApp` en el README.

#### 4. Nombres de test con comas en ficheros antiguos de `sharedLogic` *(Severidad: Baja)*
- **Ubicación:** ficheros antiguos de `sharedLogic/src/commonTest/` (por ejemplo `LoginFormSubmissionTest`, `MasteryTestTest` y otros).
- **Qué ocurre hoy:** varios nombres de test con *backticks* incluyen comas (`,`), lo que incumple la regla del proyecto para compatibilidad con iOS en `kotlin.test` (detectado en la revisión del Paso 2 de `dev/reminders-settings-sync`).
- **Por qué importa:** **no se ha comprobado** compilando los tests para iOS (`compileKotlinIosSimulatorArm64` solo compila el código principal), pero esos nombres podrían bloquear la compilación o ejecución de la suite en iOS si se activa.
- **Solución concreta:** renombrar los tests afectados en un commit aparte eliminando comas y paréntesis de los nombres.

---

### II.3. App Android (`app/`)

#### 1. Dos bases de datos Room separadas con criterios distintos *(Severidad: Media)*
- **Ubicación:**
  - `app/.../data/notes/GradusDatabase.kt`: fichero `gradus.db`, versión 1, `exportSchema = false`, solo contiene `NoteEntity`.
  - `app/.../data/progress/ProgressDatabase.kt`: fichero `gradus-progress.db`, versión 4, `exportSchema = true` con esquemas congelados en `app/schemas/`, `MIGRATION_2_3` y `MIGRATION_3_4`, contiene `EnrollmentEntity`, `MasteredModuleEntity`, `CourseCopyEntity`, `CourseDraftEntity` y `CourseReminderEntity`.
  - Además coexisten `DataStoreSessionStore` (DataStore cifrado) y `SharedPreferencesSettingsStore` (SharedPreferences).
- **Qué ocurre hoy:** `GradusDatabase` quedó como base independiente de la primera iteración de notas, mientras todas las tablas posteriores (progreso, copias de cursos, borradores de publicación) fueron entrando en `ProgressDatabase` (cuyo nombre ya se ha quedado corto para lo que guarda).
- **Por qué importa:** gestionar dos bases SQLite complica las migraciones, la limpieza al cerrar sesión o eliminar cuenta (hoy las notas con cámara no se borran ni están vinculadas por `user_id` de la misma forma) y la comprensión para quien entra nuevo al código.
- **Solución concreta:** activar `exportSchema = true` en `GradusDatabase` si sigue separada, o planificar una unificación controlada en una sola base Room si se añaden más entidades locales (como notas por usuario o caché de valoraciones).

#### 2. Ficheros de UI demasiado largos respecto a `AGENTS.md` §6 *(Severidad: Media)*
- **Ubicación (líneas actuales):**
  - `ui/screens/mycourses/AuthorCourseCard.kt` — **535 líneas** *(resuelto en `dev/my-courses-polish`, 2026-12-20: dividido en `AuthorCourseCard.kt` 201 l., `AuthorCourseBody.kt` 142 l., `AuthorCourseActionsRow.kt` 117 l. y `AuthorCourseCardPreviews.kt` 265 l.)*
  - `ui/screens/mycourses/CourseReportSheet.kt` — **388 líneas**
  - `ui/screens/detail/CourseDetailHeader.kt` — **344 líneas**
  - `ui/screens/ScreenMyCourses.kt` — **262 líneas**
  - `ui/screens/mycourses/MyCoursesViewModel.kt` — **249 líneas**
  - `ui/components/MatchingBoard.kt` — **237 líneas**
  - `ui/screens/search/SearchViewModel.kt` — **217 líneas**
- **Por qué importa:** `AGENTS.md` prioriza clases pequeñas y separación de responsabilidades. Además, **`CourseDetailHeader.kt` (344 l.) y `AuthorCourseCard.kt` (535 l.) son justo dos de los ficheros que habrá que tocar al añadir valoraciones**; añadirles aún más UI sin dividirlos primero los hará difíciles de leer y mantener.
- **Solución concreta:** aplicar la regla del *boy scout* por partes (en commits separados de refactor antes de añadir nuevas features):
  - Extraer subcomponentes coherentes de `AuthorCourseCard.kt` (cabecera, estado/badges, acciones, previews en fichero aparte). *(Resuelto en `dev/my-courses-polish`, 2026-12-20.)*
  - Extraer las previews y los bloques `UnenrolledStats` / `EnrolledProgress` de `CourseDetailHeader.kt` antes de meterle el bloque de valoraciones.

#### 3. Crecimiento de `AppContainer.kt` y constructores de ViewModels *(Severidad: Media)*
- **Ubicación:** `app/.../data/AppContainer.kt` (**206 líneas**) y `ui/screens/detail/CourseDetailViewModel.kt` (7 parámetros de constructor hoy; pasaría a 9 al añadir `RatingGateway` y `SessionStore`).
- **Qué ocurre hoy:** la inyección manual sin Hilt/Koin es una gran decisión para aprender y evitar magia, pero `AppContainer` ya agrupa 8 dominios distintos (cuenta, sesión, catálogo, progreso, notas, entregas con foto, publicación y ajustes) y cada `Destination` / `ViewModel.factory` repite largas listas de parámetros.
- **Por qué importa:** añadir valoraciones, opiniones y futuras funcionalidades hará `AppContainer` y `CourseDetailViewModel` cada vez más verbosos.
- **Solución concreta:** seguir el buen patrón que ya iniciasteis con `ProgressModule`: agrupar en módulos ligeros por dominio (`PublicationModule`, `NotesModule`, `CourseDetailDependencies` o similar) dentro de `app/data/`, y evitar meter toda la lógica de valoraciones dentro de `CourseDetailViewModel` si crece demasiado (delegando la máquina de estados pura de valoraciones en un objeto/estado de `sharedLogic` o un coordinador pequeño).

#### 4. ~~Opción provisional «Pausar curso» sin implementar~~ *(Resuelto el 2026-12-16)*
- Implementada junto con los recordatorios de cursos (`docs/tareas/recordatorios.md`).

#### 5. ~~El próximo recordatorio solo se ve en la ficha del curso~~ *(Resuelto el 2026-12-20 en `dev/reminders-ux`)*
- Implementado en `docs/tareas/mejoras-recordatorios.md`: próximo recordatorio en «Continúa donde lo dejaste» en Inicio (`1111f96`) y botón `ⓘ` junto con la píldora de pausa/recordatorio en el camino del curso (`120875f`). Aparte, en `d053c65` se pulió la ficha del curso (icono de campana, «Cambiar en Ajustes ›» y «✓ Completado»).

#### 6. ~~Si falla la limpieza local al eliminar la cuenta, no se cierra la sesión~~ *(Resuelto el 2026-12-20 en `dev/reminders-ux`)*
- Aisladas `clearUserDrafts` y `clearUserReminders` en `DeleteAccountViewModel` (`e9c94ae`), relanzando siempre `CancellationException`, para que un fallo de limpieza local no impida cerrar la sesión.

#### 7. ~~Recordatorios y pausa no se sincronizan entre dispositivos~~ *(Completamente resuelto: `3a` el 2026-12-20 en `dev/reminders-sync`; `3b` en `dev/reminders-settings-sync`, 2026-12-21)*
- **Resuelto (`3a` — `dev/reminders-sync`, commits `998cf96`, `b634351`, `a7a9b05`, `24e8fae`, `4f72a59`, `6555898`):** pausa y recordatorios por curso (activado/desactivado, `nextDueAt` e historial SM-2/Leitner/FSRS) se sincronizan en `POST /api/progress/sync` con fusión LWW, `ProgressDatabase` v5 y reprogramación automática de `course-reminders` tras sincronizar (`docs/tareas/sincronizacion-recordatorios.md`).
- **Resuelto (`3b` — `dev/reminders-settings-sync`, pendiente de prueba E2E manual y merge):** algoritmo de repaso y hora preferida pasan a ser preferencias **por cuenta** en `user_reminder_settings` (PostgreSQL `011` + `ProgressDatabase` v6 / `MIGRATION_5_6`), sincronizadas en la raíz de `POST /api/progress/sync` (`reminderSettings`) con fusión LWW determinista y protección de ediciones en vuelo con `remoteWins` (`docs/tareas/sincronizacion-preferencias-recordatorios.md`). Tema oscuro, idioma y etiquetas preferidas siguen siendo del dispositivo.

#### 8. Contraste insuficiente (4.29:1) en `course_progress` de `CourseHeader.kt` *(Severidad: Baja — accesibilidad, preexistente)*
- **Ubicación:** `app/src/main/java/es/ulpgc/pamn/dominio/ui/screens/course/CourseHeader.kt`.
- **Qué ocurre hoy:** el texto `course_progress` sobre el fondo tintado de la cabecera del camino tiene una relación de contraste de 4.29:1, por debajo del mínimo de 4.5:1 para texto normal (detectado durante `dev/reminders-ux`, preexistente).
- **Solución concreta:** ajustar el color del texto o del fondo de la cabecera en el tema para superar 4.5:1 en claro y en oscuro.

#### 9. `watchForUser` lee la sesión una sola vez y no reacciona a cambios *(Severidad: Baja)*
- **Ubicación:** `app/.../data/session/SessionFlow.kt` (`watchForUser`).
- **Qué ocurre hoy:** `watchForUser` lee `sessions.current()` únicamente al empezar a colectar; si cambia la cuenta activa mientras el `Flow` sigue suscrito, no cambia al nuevo usuario.
- **Por qué importa:** cada consumidor tiene que rodear el límite por su cuenta (por ejemplo, `SettingsViewModel` mantiene un `activeUserId: MutableStateFlow<String?>` con `flatMapLatest` para aislar `reminderSettings.settings()` entre cuentas).
- **Solución concreta:** evaluar un *helper* que reaccione a cambios de `sessionUpdates` (o `Flow<Session?>`) si más pantallas necesitan escuchar datos por usuario con vida larga.

---

### II.4. Documentación y proceso

#### 1. Desfase menor en `AGENTS.md` §6 sobre textos visibles *(Severidad: Baja)*
- **Ubicación:** `AGENTS.md` §6: *«Textos visibles: de momento en el código. Cuando añadamos idiomas, pasarán a `strings.xml`.»*
- **Qué ocurre hoy:** desde la tarea de ajustes (`docs/tareas/ajustes.md`), la app ya es bilingüe (`res/values/strings.xml` y `res/values-en/strings.xml`) y usa `UiText` + `stringResource`.
- **Por qué importa:** un chat nuevo que lea `AGENTS.md` sin mirar las pantallas recientes podría escribir textos fijos en Kotlin en vez de añadirlos a ambos `strings.xml`.
- **Solución concreta:** actualizar esa línea de `AGENTS.md` (con vuestro permiso explícito) para reflejar el uso actual de `values/strings.xml`, `values-en/strings.xml` y `UiText`.

---

## Parte III — Matriz de priorización recomendada

| Prioridad | Momento recomendado | Punto | Coste estimado |
|---|---|---|---|
| **1** | **Ya / antes de nuevas features de backend** | Arreglar cuerpo literal `null` → 500 en `UserController` y `SessionController` usando `RequestBody.read` | Muy bajo (1 paso pequeño) |
| **2** | **Justo antes de empezar valoraciones en app** | Actualizar `AGENTS.md` §6 (textos en `strings.xml`) + mover infraestructura HTTP compartida fuera de `account/http/` a `dominio/http/` | Bajo (refactor mecánico) |
| **3** | **Antes de tocar `CourseDetailHeader` / `AuthorCourseCard`** | Partir `CourseDetailHeader.kt` (y `AuthorCourseCard.kt` — *resuelto en `dev/my-courses-polish`, 2026-12-20*) en piezas más pequeñas | Bajo-Medio |
| **4** | **Durante valoraciones en app** | Diseñar actualización/invalidación limpia de `CachingCourseGateway` + compatibilidad offline `rating = null` en `CourseVersionDto` | Incluido en la feature |
| **5** | **Antes de añadir más pantallas o entregar PAMN** | ~~Enseñar el próximo recordatorio en Inicio y en el camino (II.3.5)~~ y ~~cerrar la sesión aunque falle la limpieza al eliminar la cuenta (II.3.6)~~ *(resueltos en `dev/reminders-ux`, 2026-12-20)*; **pendiente:** agrupar `AppContainer` en módulos; revisar `GradusDatabase` (`exportSchema`) | Medio |
| **6** | **Al introducir CI/CD o antes de «Mejor valorados»** | Extraer montaje de rutas de `App.main` + tests de integración JDBC; decidir estrategia SQL/desnormalización para «Mejor valorados»; manejador uniforme 413 | Medio-Alto |
| **7** | **Limpieza puntual / cierre del proyecto** | Unificar `courseNotFound` en backend; limpiar plantilla KMP (`gradus/`); verificar sincronización visual en Yaak | Bajo |
| **8** | **Solo si hace falta usar varios móviles** | ~~Sincronizar recordatorios y pausa por curso (`3a`, resuelto en `dev/reminders-sync`, 2026-12-20) y algoritmo de repaso y hora preferida por cuenta (`3b`, resuelto en `dev/reminders-settings-sync`, 2026-12-21) (II.3.7)~~ | Completado |
