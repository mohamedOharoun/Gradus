# Valoraciones y opiniones de cursos en la app

Rama: `dev/frontend-course-opinions`. Módulos: `sharedLogic/` (KMP) y `app/` (Compose + Material 3).
Contrato del servidor: [`backend/docs/api-cursos.md`](../../backend/docs/api-cursos.md) (secciones
«Valoraciones», «Opiniones» y tabla de códigos de error). Tarea del backend:
[`backend/docs/tareas/opiniones-cursos.md`](../../backend/docs/tareas/opiniones-cursos.md).

Mockups: `assets/mockups/Opiniones-inscrito.png` (pestaña) y `assets/mockups/hoja-para-valorar.png` (hoja).
Los chats no pueden ver los PNG: los estudiantes los adjuntan cuando un paso lo pide.

## Objetivo

En la ficha de curso, una pestaña «Opiniones» con la nota media, el histograma y la lista de opiniones
(ordenable y paginada), y la hoja «Valora el curso» para publicar o editar la nota y la opinión propias,
conectadas al backend real.

## Punto de partida (lo que ya existe)

- Ficha: `app/.../ui/screens/detail/` (`ScreenCourseDetail`, `CourseDetailState`, `CourseDetailViewModel`,
  `CourseDetailContent`, `CourseDetailHeader`). Sin pestañas todavía; barra inferior con «Ir al curso».
- Red: `CourseGateway` + `HttpCourseGateway` (Ktor) + `FakeCourseGateway`, factoría `CourseGateways`;
  cliente `gradusHttpClient()`; tests con MockEngine en `commonTest/.../course/http/`.
- Errores: `account/ApiErrorCode.kt` (espejo de `ErrorCode.java`, mismo orden).
- Inscripción: `course/progress/EnrollmentStore` (`enrolled(courseId): Flow<Boolean>`), local primero y
  sincronizada después.
- Autor del curso: `Course.publication?.author`. Usuario de la sesión: `Session.account`.
- Utilidades: `Validation.lengthOf` (cuenta *code points*), `initialsOf` (`account/Initials.kt`).
- Color de estrellas: `MaterialTheme.colorScheme.tertiary` (ámbar `EstadoFrontera`); no hace falta tocar el tema.

## Decisiones aprobadas (2026-12-12)

- **D1. Quién valora u opina:** con sesión, **inscrito** (según `EnrollmentStore`) y **no autor**. Los demás
  ven el resumen y la lista, sin la tarjeta «¿Qué te está pareciendo el curso?». **Actualizado en el paso 12
  (2026-12-12):** el backend **también** exige inscripción en `PUT ratings/me` y `PUT opinions/me` (403
  `NOT_ENROLLED`, campo `id`, después del 403 del autor y antes del 400). Como la inscripción llega al servidor con
  retraso, un recién inscrito puede recibir ese 403: la app lo traduce y pide una sincronización en el paso 13.
  `DELETE opinions/me` y las lecturas no la exigen. Ver «Pendiente».
- **D2. Estrellas en la hoja:** enteras de 1 a 5, con etiqueta: Muy malo · Malo · Normal · Bueno · Excelente.
  La media y las notas ajenas se pintan con medias estrellas. Si `ratings/me` devolviera una media estrella
  (de otro cliente), la hoja preselecciona la entera superior.
- **D3. «Publicar»:** las estrellas son obligatorias; la opinión, opcional. Orden: `PUT ratings/me`; después,
  con texto → `PUT opinions/me`; con texto vacío y opinión previa → `DELETE opinions/me`; sin texto ni opinión
  previa → nada más. Si la nota se guarda y la opinión falla, se avisa de ese fallo parcial (la nota queda).
  No se envía lo que no ha cambiado.
- **D4. Contadores:** bajo la media, «N valoraciones» (`rating.count`); en la pestaña, «Opiniones (N)» con
  `total` (opiniones con texto). Se aparta del texto del mockup a propósito.
- **D5. Tarjeta tras valorar:** «Tu valoración» con tus estrellas y «Editar», que abre la hoja rellena. La
  opinión se borra vaciando el texto al editar. La nota no se puede quitar (no hay endpoint).
- **D6. Orden y páginas:** desplegable Más recientes (`recent`) · Mejor valoradas (`highest`) · Peor valoradas
  (`lowest`); páginas de 20, la siguiente se pide al llegar al final.
- **D7. Estados sin mockup:** sin valoraciones (barras a 0 y «Sin valoraciones todavía»), sin opiniones con
  texto, cargando y sin conexión con «Reintentar».
- **D8. Pintado:** fecha relativa desde `updatedAt` («hace 3 días», con plurales); iniciales con `initialsOf`;
  contador «69 / 500» en *code points*; al escribir de más se recorta sin partir un emoji.

## Alcance

- Lógica pura (modelo, validación, pintado, permisos, caso de uso de publicar) en `sharedLogic` con TDD.
- Puerto `CourseOpinionGateway` con implementación Ktor y falsa; 4 códigos nuevos en `ApiErrorCode`.
- Pestañas «Sobre el curso» / «Opiniones» en la ficha, contenido de la pestaña y hoja «Valora el curso».
- Textos en `values/strings.xml` y `values-en/strings.xml`; previews claro/oscuro.

## Fuera de alcance

- Medias estrellas al valorar.
- Valorar u opinar sin conexión (cola o reintento en segundo plano).
- Moderar, denunciar o responder opiniones.
- Exigir la inscripción en el backend.

## Tareas

Cada paso: quien implementa deja «pendiente de revisión» en «Progreso»; la casilla la marca el revisor.
Los tests de `sharedLogic` usan `kotlin.test`, sin comas en los nombres, y se ejecutan con
`./gradlew :sharedLogic:testAndroidHostTest`. Las listas de tests son la mínima, no la única.

- [x] **1. Objetos de valor** (`sharedLogic/.../course/opinion/`). Sonnet · esfuerzo medio.
  - `StarRating`: de 0,5 a 5 en pasos de 0,5; factoría que devuelve `null` (o un resultado) si no es válida;
    `fromWhole(1..5)` para la hoja.
  - `OpinionText`: recorta extremos; válido de 1 a 500 *code points* y sin U+0000; error tipado
    (vacío, demasiado largo, carácter no permitido); `codePointLength`; recorte a 500 sin partir un par
    sustituto (reutilizar `Validation.lengthOf` o su idea).
  - `OpinionSort` (`RECENT`, `HIGHEST`, `LOWEST`) con su nombre en la API (`recent`…); por defecto `RECENT`.
  - `RatingSummary(average: Double?, count: Int, distribution: Map<Int, Int>)` con las claves 1–5 siempre
    presentes (las que falten valen 0) y `CourseOpinion` (autor id y nombre, `stars: StarRating?`, texto,
    `createdAt`, `updatedAt` como `kotlin.time.Instant`); `OpinionPage` (items, page, size, total, `hasMore`).
  - Tests mínimos: escala válida e inválida (0, 0,25, 4,3, 5,5, negativos); recorte de espacios y saltos;
    emoji cuenta uno; 500 vale y 501 no; U+0000 rechazado; recorte que no parte un emoji en el límite;
    nombres de la API de `OpinionSort`; `distribution` con claves ausentes; `hasMore` en última página,
    página intermedia y página más allá del final.
- [x] **2. Lógica de pintado y permisos** (`sharedLogic`). Sonnet · esfuerzo medio.
  - Relleno de 5 estrellas (llena, media, vacía) para una nota o media (la media se redondea al 0,5 más
    cercano para pintar); media a un decimal para el número grande (4,333 → 4,3; `null` → sin número).
  - Fracción de cada barra del histograma (0 si `count` es 0).
  - Antigüedad relativa entre dos `Instant`: hoy, días, semanas, meses, años (tipo suma con el número).
  - Etiqueta de la nota entera (1–5 → enum para Muy malo…Excelente).
  - `ReviewEligibility` (D1): sin sesión, no inscrito, autor → no puede; inscrito y no autor → puede.
  - Tests mínimos: cada caso anterior, incluidos límites (una **media** de 0,25 → 3 décimas → media estrella, 6 días vs
    1 semana, fechas futuras por reloj desajustado → «hoy»).
  - **Reglas fijadas por el orquestador (2026-12-12):**
    - **Media visible:** décimas enteras (`tenths: Int`), redondeo «mitad hacia arriba» con una tolerancia
      pequeña contra la precisión de `Double` (4,35 → 44; 4,25 → 43; 4,95 → 50; 4,333 → 43). `sharedLogic`
      no formatea: la `app` escribe «4,3» o «4.3» según el idioma.
    - **Estrellas de la media:** se calculan **desde la media visible**, al 0,5 más cercano, para que número y
      estrellas cuadren: medias estrellas = `(tenths + 2) / 5` en enteros (4,2 → 4; 4,3 → 4,5; 4,7 → 4,5;
      4,8 → 5). Con décimas no hay empates. Una `StarRating` se pinta directamente desde `halves`.
    - **Relleno:** lista de 5 `StarFill` (`FULL`, `HALF`, `EMPTY`) a partir de medias estrellas 0..10.
    - **Barras:** fracción = votos de la barra / suma de las cinco barras (no `count`, que puede ir un
      instante desfasado); suma 0 → todas 0. Siempre entre 0 y 1, de la 5 a la 1.
    - **Antigüedad** (por tiempo transcurrido, en bloques de 24 h; sin zona horaria): < 1 día o en el futuro →
      `Today`; 1–6 días → `Days(n)`; 7–29 → `Weeks(días / 7)`; 30–364 → `Months(días / 30)` (de 1 a 12);
      ≥ 365 → `Years(días / 365)`.
    - **Etiqueta:** `RatingLabel` `VERY_BAD`, `BAD`, `OKAY`, `GOOD`, `EXCELLENT`, desde una `StarRating`
      redondeando las medias hacia arriba (D2).
    - **`ReviewEligibility`:** recibe el id del usuario de la sesión (o `null`), `enrolled` y el id del autor
      (o `null` si el curso no trae `publication`). Resultado en este orden: `NoSession` → `OwnCourse` (aunque
      esté inscrito) → `NotEnrolled` → `CanReview`. Autor desconocido = no es el autor.
- [x] **3. Puerto y lecturas** (`course/opinion/` + `course/opinion/http/`). Sonnet · esfuerzo alto.
  - `CourseOpinionGateway` con desenlaces sellados (sin excepciones, como `CourseGateway`).
  - Lecturas: `opinions(courseId, sort, page, size)` → resumen + página; `myRating(courseId)`;
    `myOpinion(courseId)` (con los tres campos a `null` = sin opinión).
  - DTOs, conversores, `HttpCourseOpinionGateway`, `FakeCourseOpinionGateway`, factoría `CourseOpinionGateways`.
  - Tests con MockEngine: ruta y parámetros, cabecera `Authorization` en las de sesión, `average` `null`,
    `stars` `null`, 404, 401, sin red, cuerpo ilegible.
  - **Reglas fijadas por el orquestador (2026-12-12):**
    - **Firmas** (patrón de `CoursePublicationGateway`): `opinions(courseId, sort = RECENT, page = 0)` sin
      sesión; `myRating(session: Session, courseId)` y `myOpinion(session: Session, courseId)` con
      `bearerAuth(session.token)`. `size` no es parámetro: siempre `OpinionPage.DEFAULT_SIZE` (20), una sola
      fuente. El id va con `encodeSlash = true`.
    - **Desenlaces:** `OpinionsOutcome` = `Found(CourseOpinions(summary, page))` · `NotFound` · `Unreachable` ·
      `ServerFailure` (un 400 también: la app solo manda parámetros válidos). `MyRatingOutcome` =
      `Found(StarRating?)` · `NotFound` · `SessionExpired` · `Unreachable` · `ServerFailure`.
      `MyOpinionOutcome` = `Found(OwnOpinion?)` · los mismos cuatro. `OwnOpinion(text: OpinionText,
      createdAt, updatedAt)` es un tipo nuevo. Todo con `callServer`, sin excepciones.
    - **Lector tolerante por elemento:** en el listado, un elemento cuyo `comment` no pasa `OpinionText.parse`
      (el servidor acepta textos solo de NBSP), cuyo `stars` no es una `StarRating`, cuyas fechas no se
      leen o que no se puede leer en absoluto (falta `author`, tipo equivocado) se **descarta** sin tumbar la
      página; `total` sigue siendo el del servidor. Si falla la envoltura (`rating`, `page`, `size`, `total`, JSON
      ilegible, o el `IllegalArgumentException` de `RatingSummary`/`OpinionPage`) → `ServerFailure`.
    - **`ratings/me`:** `{"stars": null}` → `Found(null)`; una nota fuera de escala → `ServerFailure`.
    - **`opinions/me`:** los tres campos a `null` → `Found(null)`; un `comment` que no pasa `parse` → también
      `Found(null)` (se trata como ausente); campos a medias (texto sin fechas o al revés) o fechas
      ilegibles → `ServerFailure`.
    - **Falsa:** `FakeCourseOpinionGateway` con respuestas configurables por lambda y registro de peticiones,
      como `FakeCourseGateway`. **Factoría:** `CourseOpinionGateways.http(baseUrl)`.
- [x] **4. Escrituras y códigos de error** (`sharedLogic`). Sonnet · esfuerzo alto.
  - `rate(courseId, StarRating)`, `saveOpinion(courseId, OpinionText)`, `deleteOpinion(courseId)`.
  - `ApiErrorCode`: `INVALID_RATING`, `CANNOT_RATE_OWN_COURSE`, `INVALID_OPINION`, `CANNOT_OPINE_OWN_COURSE`,
    en el mismo orden que `ErrorCode.java`.
  - Desenlaces: guardado (sin datos: ver reglas), 400 con campo, 403 autor, 404, 401, sin red, fallo.
  - Tests con MockEngine: cuerpo JSON enviado, 200/204 y cada error de la tabla.
  - **Reglas fijadas por el orquestador (2026-12-12):**
    - **Firmas:** `rate(session: Session, courseId, stars: StarRating)`, `saveOpinion(session, courseId,
      text: OpinionText)`, `deleteOpinion(session, courseId)`; `bearerAuth`, id con `encodeSlash = true`.
    - **Cuerpos:** `{"stars": <StarRating.value>}` y `{"comment": <OpinionText.value>}` con DTO
      `@Serializable` y `Content-Type: application/json`, sin campos de más; mismo mecanismo de envío que
      `HttpAccountGateway`. `DELETE` sin cuerpo.
    - **El éxito no lee el cuerpo:** cualquier 2xx en las tres escrituras es éxito aunque la respuesta
      no se pueda leer (lo enviado ya está guardado; el ViewModel vuelve a pedir el resumen, paso 7). Así un
      fallo al leer no hace creer al usuario que no se guardó.
    - **Desenlaces:** `RateOutcome` = `Rated` · `Rejected(errors: List<ServerFieldError>)` (400) · `OwnCourse`
      (cualquier 403) · `NotFound` · `SessionExpired` · `Unreachable` · `ServerFailure`. `SaveOpinionOutcome`
      = `Saved` y los mismos seis. `DeleteOpinionOutcome` = `Deleted` · `NotFound` · `SessionExpired` ·
      `Unreachable` · `ServerFailure`. Un 400 con cuerpo ilegible → `ServerFailure`. Los 400 se leen con
      `ErrorResponseDto.toServerFieldErrors()` (ya existe en `account/http/`).
    - **`ApiErrorCode`:** `INVALID_RATING`, `CANNOT_RATE_OWN_COURSE`, `INVALID_OPINION`,
      `CANNOT_OPINE_OWN_COURSE` justo después de `NOT_SUBMISSION_OWNER` y antes de `UNKNOWN` (comprobado contra
      `ErrorCode.java` el 2026-12-12).
    - **Falsa:** respuestas por lambda (por defecto, éxito) y registro de `(courseId, stars)`,
      `(courseId, text)` y `courseId`, sin la sesión.
- [x] **5. Caso de uso de publicar y borrador de la hoja** (`sharedLogic`). Opus · esfuerzo medio.
  - `ReviewDraft`: valores iniciales (mi nota y mi opinión), estrellas y texto actuales, `canPublish`,
    qué ha cambiado.
  - `SubmitCourseReview` (D3): secuencia de llamadas, nada si no hay cambios, fallo parcial (nota guardada,
    opinión no), errores de campo para la hoja.
  - Tests con el gateway falso: cada rama de D3, orden de las llamadas, fallo en la primera (no se hace la
    segunda), fallo en la segunda (parcial), 403 y 401.
  - **Reglas fijadas por el orquestador (2026-12-12):**
    - **`ReviewDraft`** (valor inmutable): `initialRating: StarRating?`, `initialOpinion: OwnOpinion?`,
      `selected: Int?` (estrellas enteras 1..5) y `text: String` (en bruto, como está en el campo).
      Factoría `start(initialRating, initialOpinion, preselected: Int? = null)`: `selected` = `preselected` o,
      si no hay, la entera superior de la nota inicial (D2); `text` = el de la opinión inicial o vacío.
      `withStars(n)` y `withText(raw)` devuelven otro borrador; `withText` pasa siempre por `OpinionText.clip`.
    - **Contador:** `textLength` = *code points* del texto en bruto (`Validation.lengthOf`). Como `withText`
      recorta a 500 en bruto y `parse` valida el texto recortado (más corto o igual), nunca hay `TOO_LONG`
      desde la hoja: contador, recorte y `canPublish` no se contradicen.
    - **Qué ha cambiado:** la nota cambia si `selected` ≠ entera superior de `initialRating` (así, con 3,5 en el
      servidor, publicar sin tocar las estrellas **no** sustituye 3,5 por 4; elegir 4 a mano tampoco: se
      acepta). El texto se compara ya recortado: válido y distinto de `initialOpinion.text` → guardar; vacío
      (o solo espacios) con opinión previa → borrar; vacío sin opinión previa → nada.
    - **`textError`:** el `OpinionTextError` del texto recortado salvo `EMPTY` (vacío es «sin opinión»), o `null`.
    - **`canPublish`** = hay estrellas, no hay `textError` y algo ha cambiado. **`plan()`** devuelve
      `ReviewPlan(rate: StarRating?, opinion: OpinionAction)` con `OpinionAction` = `Keep` · `Save(OpinionText)`
      · `Delete`, o `null` si no se puede publicar (patrón Command: la hoja decide, el caso de uso ejecuta).
    - **`SubmitCourseReview(gateway)`**: `suspend operator fun invoke(session, courseId, plan): ReviewSubmission`.
      Orden fijo: `rate` (si el plan la trae) → `saveOpinion` o `deleteOpinion` (si la trae). Si la primera
      llamada falla, no se hace la segunda. Sin `try/catch` (la cancelación se propaga).
    - **`ReviewSubmission`** = `Published` · `PartiallyPublished(failure)` (nota guardada, opinión no; solo si el
      plan traía las dos) · `Failed(failure)` (no se guardó nada). **`ReviewFailure`** = `RatingRejected`
      (400 con `stars`/`INVALID_RATING`) · `OpinionRejected` (400 con `comment`/`INVALID_OPINION`) · `OwnCourse`
      · `CourseNotFound` · `SessionExpired` · `Unreachable` · `ServerFailure`. Un `Rejected` con otro campo,
      otro código o la lista vacía → `ServerFailure` (fallo de la app, no del usuario; como `ProfileApplyingOutcome`).
    - **Reintento tras un fallo parcial:** `ReviewDraft.withSavedRating()` toma la nota elegida como inicial, para
      que el siguiente `plan()` solo traiga la opinión y el texto no se pierda.
- [x] **6. Componentes** (`app/ui/components/`). Sonnet · esfuerzo medio. 📎 `Opiniones-inscrito.png`.
  - Fila de estrellas de solo lectura (medias), histograma 5→1, cabecera del resumen, elemento de opinión
    (iniciales, nombre, estrellas, «hace…», texto).
  - Previews claro y oscuro; `contentDescription` de las estrellas («4,5 de 5 estrellas»).
  - **Reglas fijadas por el orquestador (2026-12-12):**
    - **Ficheros** en `ui/components/`: `StarRow.kt` (recibe `List<StarFill>`, tamaño de estrella y la
      descripción ya resuelta), `RatingHistogram.kt` (recibe las cinco fracciones y los cinco recuentos, de la
      5 a la 1), `RatingSummaryHeader.kt` (recibe `VisibleAverage?` y `count`), `OpinionItem.kt` (recibe
      `CourseOpinion` y el `RelativeAge` ya calculado), `InitialsAvatar.kt` y `OpinionTexts.kt` (funciones
      puras que devuelven `UiText`, como `CourseDetailTexts.kt`, con su test de JVM en `app/src/test/`).
      Ningún componente calcula redondeos, fechas ni fracciones: los reciben.
    - **Iconos:** no hay librería de iconos; se añaden tres vectores en `res/drawable/` (`ic_star`,
      `ic_star_half`, `ic_star_outline`, trazados de Material Symbols), como los `ic_*.xml` existentes. No es
      una dependencia.
    - **Colores:** estrella llena y media y barra rellena → `colorScheme.tertiary`; estrella vacía →
      `colorScheme.outline`; fondo de la barra → `colorScheme.outlineVariant` (decidido por los estudiantes el
      2026-12-12: en oscuro `surfaceVariant` es igual que `surface`); avatar → `secondaryContainer` /
      `onSecondaryContainer` para todos los autores (el mockup varía el color por persona; no se replica).
    - **Media con el separador del idioma:** cadena con formato (`%1$.1f`) y `stringResource`, que formatea con el
      idioma de la configuración; nunca `Locale` fijo ni `String.format` sin idioma. El número es `tenths / 10.0`.
    - **Textos** (en `values/` y `values-en/`): «N valoraciones» (plural), «Sin valoraciones todavía», «hoy» y
      «hace N días/semanas/meses/años» (plurales), «%1$.1f de 5 estrellas», «%1$d de 5 estrellas» (descripción
      hablada de las notas enteras: «5 de 5 estrellas», no «cinco coma cero») y la descripción de cada barra.
    - **Sin valoraciones** (`VisibleAverage` `null`): sin número grande, cinco estrellas vacías y «Sin
      valoraciones todavía»; el histograma con las barras a 0.
    - **Opinión sin nota** (`stars` `null`): sin fila de estrellas, solo «hace…».
    - **Accesibilidad:** la fila de estrellas es un solo elemento con su descripción; cada barra se lee como una
      frase (estrellas y votos); el avatar no se lee (`clearAndSetSemantics`); el elemento de opinión agrupa
      sus partes (`mergeDescendants`). Son de solo lectura: sin zonas táctiles.
    - **Avatar:** `InitialsAvatar(initials, size, modifier, containerColor, contentColor, textStyle)` sale del
      `Avatar` privado de `ProfileRow.kt`, que pasa a usarlo con los valores por defecto (los suyos), sin
      cambio visible. Extracción autorizada por los estudiantes (2026-12-12).
    - Separadores y lista no son de este paso (paso 8).
- [x] **7. ViewModel de la pestaña** (`app`). Sonnet · esfuerzo alto.
  - `CourseOpinionsViewModel` y su estado: carga inicial, cambio de orden (vuelve a la página 0), páginas
    sin duplicar peticiones, mi valoración y permisos (D1), reintento, refresco tras publicar.
  - Tests de JVM del ViewModel con el gateway falso.
  - **Reglas fijadas por el orquestador (2026-12-12):**
    - **Constructor:** `courseId`, `authorId: String?` (del `Course` ya cargado: la pestaña solo existe con la
      ficha en `Ready`), `CourseOpinionGateway`, `EnrollmentStore`, `SessionStore` y `clock: Clock`
      (`kotlin.time.Clock`, como `RoomProgressStore`). Factoría `factory(...)` como la de `CourseDetailViewModel`.
      El cableado en `AppContainer` y en la ficha es del paso 8.
    - **Estado** (`CourseOpinionsState.kt`, inmutable, separado del ViewModel): `sort`, `content`,
      `eligibility: ReviewEligibility` y `mine`.
      - `content` = `Loading` · `Problem(reason)` (`FailureReason` para sin red / fallo; `NotFound` aparte, sin
        reintento) · `Ready(summary, average: VisibleAverage?, bars: List<Float>, rows: List<OpinionRow>, total,
        hasMore, loadingMore, loadMoreFailed)`. `OpinionRow(opinion, age: RelativeAge)`: la antigüedad se
        calcula **en el ViewModel** con el reloj inyectado al llegar cada página (los componentes la reciben).
      - `mine` = `NotApplicable` (no puede valorar) · `Loading` · `Loaded(rating: StarRating?, opinion:
        OwnOpinion?)` · `Failed`. Es lo que usan la tarjeta (D5) y `ReviewDraft.start` (paso 9).
    - **Carga de la página 0** (inicial, `onRetry`, `onSortChange`, `refresh`): un solo `Job`; empezar una nueva
      cancela la anterior **y** cualquier «cargar más» en vuelo. Cambiar de orden pone `content = Loading` y
      pide la página 0 con el orden nuevo; el mismo orden no hace nada.
    - **`onLoadMore`:** no hace nada si `content` no es `Ready`, si `!hasMore` o si ya hay una en vuelo. Pide
      `page + 1` con el orden actual y añade los elementos. Si falla: `loadMoreFailed = true` sin perder la
      lista; el siguiente `onLoadMore` reintenta. La página siguiente sale del último `OpinionPage.page`
      recibido, no de contar elementos (pueden venir descartados, paso 3).
    - **Permisos:** `combine` del Flow `enrolled(courseId)` con la sesión (`SessionStore.current()` leída al
      empezar) y `authorId` → `ReviewEligibility.of`. Que el Flow termine sin sesión no es un error. Cuando
      `canReview` pasa a `true`, se piden `myRating` y `myOpinion` (en paralelo, una vez por cambio); cuando
      pasa a `false`, `mine = NotApplicable`.
    - **`refresh()`** (lo llamará la hoja del paso 9 tras `Published` o `PartiallyPublished`): recarga la página
      0 con el orden actual (sin pasar por `Loading`: el contenido viejo se queda hasta que llega el nuevo) y
      vuelve a pedir `myRating`/`myOpinion`. La hoja y `SubmitCourseReview` no son de este paso.
    - **401** en `myRating`/`myOpinion`: hacer lo mismo que el resto de ViewModel con `SessionExpired` (mirar
      cómo lo hace `MyCoursesViewModel`), y `mine = NotApplicable`.
    - **Pruebas:** la falsa responde al instante; para respuestas tardías (orden viejo que llega después del
      nuevo, dos «cargar más» seguidos) usar en el test un `CourseOpinionGateway` propio con
      `CompletableDeferred`. `StandardTestDispatcher` con `setMain`/`resetMain`, como `SearchViewModelTest`.
- [x] **8. Pestañas y contenido** (`app/ui/screens/detail/`). Sonnet · esfuerzo medio.
  📎 `Opiniones-inscrito.png` (y `course-already-inscripted.png` como referencia de «Sobre el curso»).
  - Pestañas «Sobre el curso» / «Opiniones (N)»; tarjeta de valorar o «Tu valoración» (D5); desplegable de
    orden (D6); estados de D7; previews claro/oscuro de cada estado.
  - **Reglas fijadas por el orquestador (2026-12-12):**
    - **Estructura:** `ReadyContent` cambia su `Column` + `verticalScroll` por **una sola `LazyColumn`**: ítem
      cabecera (`CourseDetailHeader`), ítem pestañas (`PrimaryTabRow`), y después el contenido de la pestaña.
      «Sobre el curso» = un ítem con `CourseDetailBody` sin cambios. La barra inferior («Ir al curso») sigue en
      las dos pestañas. Ancho máximo 560 dp como hoy.
    - **Pestaña elegida:** `enum DetailTab { ABOUT, OPINIONS }`, guardada con `rememberSaveable` en
      `CourseDetailDestination` y pasada a la pantalla (`selectedTab` + `onSelectTab`): la pantalla no guarda
      estado y las previews eligen pestaña.
    - **Etiqueta de la pestaña (D4):** «Opiniones (N)» con `Ready.total`; en cualquier otro estado, «Opiniones».
    - **ViewModel:** se crea en el destino solo con la ficha en `Ready` (`authorId =
      course.publication?.author?.id`), con `key` por `courseId`. Se carga al crearse (aunque se esté en «Sobre el
      curso»), para que la pestaña tenga su número. `AppContainer.courseOpinionGateway` (`by lazy`,
      `CourseOpinionGateways.http(BASE_URL)`).
    - **Acciones:** `CourseOpinionsActions(onSortChange, onLoadMore, onRetry, onReview: (stars: Int?) -> Unit)`.
      `onReview(n)` al tocar la estrella n; `onReview(null)` con «Editar». En este paso `onReview` no hace nada
      (comentario «paso 9»).
    - **Contenido de la pestaña (ítems de la misma `LazyColumn`):** `Loading` → indicador; `Problem` → mensaje
      según `FailureReason` (textos existentes de `FieldErrorMessages.kt`) + «Reintentar»; `NotFound` → mensaje
      sin botón. `Ready` → resumen (`RatingSummaryHeader` + `RatingHistogram` en fila, como la captura) ·
      tarjeta · cabecera de la lista con el desplegable de orden (oculto si `total == 0`) · filas `OpinionItem`
      con `key = authorId` · pie.
    - **Sin datos (D7):** `summary.count == 0` → cabecera «Sin valoraciones todavía» y un texto que invita a
      valorar, sin lista; `count > 0` y `total == 0` → «Nadie ha escrito una opinión todavía».
    - **Pie:** con `hasMore` y sin fallo, un indicador que llama a `onLoadMore()` al aparecer (`LaunchedEffect`
      con clave en el número de filas). `loadingMore` → indicador; `loadMoreFailed` → texto + botón «Reintentar»
      que llama a `onLoadMore()` (sin disparo automático).
    - **Tarjeta (D5), decidida por una función pura `reviewCard(eligibility, mine): ReviewCard`** (`None`,
      `Loading`, `Rate`, `Mine(rating, opinion)`) en `detail/opinions/`, con test de JVM: `!canReview` o
      `NotApplicable` → `None`; `Loading` → `Loading`; `Failed` o `Loaded(null, _)` → `Rate`;
      `Loaded(rating, opinion)` → `Mine`. `Rate`: «¿Qué te está pareciendo el curso?», cinco estrellas tocables
      de 48 dp (cada una con su `contentDescription`, «Valorar con N estrellas») y «Toca una estrella para
      valorarlo». `Mine`: «Tu valoración», `StarRow` con `StarFill.row(rating.halves)` (las medias se ven
      medias), el texto si hay, y «Editar».
    - **Textos** nuevos con `UiText` y test de JVM (etiqueta de la pestaña, vacíos, pie, tarjeta, desplegable con
      los tres órdenes).
    - **Ajustes tras ver las capturas (2026-12-12, sustituyen a lo anterior donde choquen):**
      `SecondaryTabRow` (subrayado a todo el ancho), como `stickyHeader`; en ese mismo `stickyHeader`, una barra
      compacta (flecha, título, ⋮) visible solo con la cabecera fuera de pantalla (`derivedStateOf` sobre
      `firstVisibleItemIndex > 0`, con `statusBarsPadding`), reutilizando `BackButton` y `CourseOptionsMenu` de
      `CourseDetailHeader.kt` (pasan de `private` a `internal`, sin otro cambio). `ScreenCourseDetail` recibe
      pestaña, `CourseOpinionsState` y acciones **sin valores por defecto** (las previews existentes se
      actualizan). Se hace en sub-pasos 8a (lógica y textos) → 8b (interfaz) → 8c (cableado) → 8d, seguidos y con
      una sola revisión al final.
    - **8d · línea «★ 4,5 (18)» de la cabecera** (captura «Sobre el curso»): `VisibleAverage` + `summary.count`
      (D4) desde el estado de opiniones; oculta si no está `Ready` o `count == 0`. Tocarla llama a
      `onSelectTab(OPINIONS)` (sin lambda nueva); un solo elemento accesible de 48 dp con descripción
      («4,5 de 5 estrellas, 18 valoraciones. Ver opiniones»).
    - **Previews** en un fichero propio (`detail/opinions/…Previews.kt`), claro y oscuro: con valoraciones, sin
      valoraciones, sin opiniones con texto, cargando, sin red, curso inexistente, «cargar más» en vuelo y
      fallido, tarjeta `Rate`, `Mine` con 3,5 y opinión, sin tarjeta (autor/no inscrito), y la ficha con la
      pestaña «Sobre el curso».
- [x] **9. Hoja «Valora el curso»** (`app`). Sonnet · esfuerzo alto. 📎 `hoja-para-valorar.png`.
  - `ModalBottomSheet`: estrellas pulsables de 48 dp con etiqueta, campo con contador y recorte (D8),
    Cancelar / Publicar, estado enviando, errores (campo, 403, sin red, parcial).
  - Al tocar una estrella de la tarjeta, la hoja se abre con esa nota preseleccionada.
  - **Reglas fijadas por el orquestador (2026-12-12):**
    - **Dueño del estado:** `CourseReviewSheetViewModel` propio en `detail/review/` (no en
      `CourseOpinionsViewModel`), con `factory(courseId, gateway, sessions)` que crea `SubmitCourseReview`; `key`
      por `courseId`. Estado en su fichero: `Closed` | `Open(draft: ReviewDraft, sending: Boolean, failure:
      ReviewFailure?, partial: Boolean)`. El título del curso no va en el estado: lo pasa la pantalla.
    - **Abrir:** `open(rating: StarRating?, opinion: OwnOpinion?, preselected: Int?)` crea **siempre** un
      borrador nuevo con `ReviewDraft.start` (no se arrastra el de otra apertura). El destino lo llama desde
      `onReview(stars)` con lo que haya en `MyReview.Loaded` (o nulos). Con un envío en vuelo, `open` no hace nada.
    - **Publicar:** `onPublish(onPublished: () -> Unit)`. Sin `plan()` o con `sending`, no hace nada (sin doble
      envío). Sin sesión → `Closed`. El envío corre en `viewModelScope`. Desenlaces:
      `Published` → `Closed` + `onPublished()`; `PartiallyPublished(f)` → sigue abierta con
      `draft.withSavedRating()`, `failure = f`, `partial = true` + `onPublished()`; `Failed(SESSION_EXPIRED)` →
      `sessions.clearIfCurrent(session)` y `Closed`, sin error ni `onPublished`; otro `Failed(f)` → abierta con
      `failure = f`. `onPublished` (= `CourseOpinionsViewModel::refresh` en el destino) se llama **una vez** por
      envío. Editar estrellas o texto borra `failure`.
    - **Cerrar:** `close()`; mientras `sending`, la hoja **no se cierra** por ningún camino (gesto, atrás,
      Cancelar o toque fuera): `close()` no hace nada y la hoja lo impide en la interfaz.
    - **Interfaz** (captura): título «Valora el curso», subtítulo con el título del curso, cinco estrellas de 48 dp
      (`contentDescription` «N estrellas», la elegida anunciada como seleccionada), etiqueta de `RatingLabel`
      debajo, campo «Tu opinión (opcional)» con contador `textLength / 500` y su error (`textError` o
      `OPINION_REJECTED`) bajo el campo, Cancelar / Publicar (Publicar activo con `canPublish && !sending`, con
      indicador al enviar). Los demás fallos y el parcial («Tu nota se ha guardado, pero tu opinión no») en un
      texto encima de los botones. `imePadding`; patrón de hoja de `CourseReportSheet.kt`.
    - **Textos** con `UiText` y test de JVM: etiquetas de `RatingLabel`, contador, cada `ReviewFailure` (reusando
      sin red / servidor ya existentes), parcial y `textError`.
    - **Tests de JVM del ViewModel** (falsa con `CompletableDeferred`): cada regla de arriba, incluidos: reabrir
      descarta el borrador anterior; `open` y `close` ignorados con envío en vuelo; doble `onPublish`; parcial y
      reintento que solo envía la opinión; `onPublished` una vez (y ninguna en `Failed` y 401).
    - **Previews** claro/oscuro: vacía, como la captura (4 estrellas y texto), enviando, error de campo,
      parcial, sin red y propio curso.
- [x] **10. Cierre.** Sonnet · esfuerzo medio (sube de bajo por las deudas: tests instrumentados y dos listas heredadas).
  - Prueba completa en el emulador contra el backend (inscrito, no inscrito, autor, sin opiniones, sin red);
    batería completa de tests; Relevo y «Pendiente» al día.
  - **Heredado del paso 8** (aprobado sin emulador): sin sesión; scroll hasta el final con «cargar más» y su fallo
    (cortar la red); barra compacta sin saltos al aparecer, con flecha y «Darse de baja»; cambio de orden (vuelve
    arriba); cambiar de pestaña sin repetir la carga; giro de pantalla (se mantiene la pestaña); tocar «(18)» lleva
    a «Opiniones»; curso sin valoraciones sin título «Opiniones»; 401 (sin tarjeta mientras se va a Login);
    TalkBack (línea de la cabecera, estrellas de la tarjeta, `OpinionItem` y `RatingSummaryHeader`); la coma en
    «4,5» en español; pestañas del mismo color que la lista en claro y oscuro.
  - **Reglas fijadas por el orquestador (2026-12-12):**
    - **Orden:** (a) arreglar los 3 tests instrumentados → (b) batería completa → (c) prueba en el emulador →
      (d) documento. Cada arreglo, mínimo; si un defecto pide más, a «Pendiente» y se pregunta.
    - **(a) Tests instrumentados:** solo se añaden los argumentos nuevos (`DetailTab.ABOUT`, `{}`,
      `CourseOpinionsState()`, acciones vacías); no se cambia lo que comprueban. Si hay una función de ayuda
      común en `androidTest`, se usa; si no, se repite lo mínimo.
    - **(c) Antes de empezar**, proponer el plan de datos y esperar el OK: qué cuentas y cursos se usan (autor,
      inscrito, no inscrito, curso sin opiniones), qué se escribe en la base local y cómo se limpia. El backend lo
      levantan los estudiantes; `adb reverse tcp:7070 tcp:7070` (la app usa `localhost:7070`).
    - **Comprobar barato:** textos y semántica con `adb shell uiautomator dump` + `grep` (text, content-desc,
      selected) en vez de capturas; capturas solo para lo visual (barra compacta, colores claro/oscuro, hoja), y
      reducidas. Red con `svc wifi/data disable`, tema con `cmd uimode night yes|no`, giro con
      `settings put system user_rotation`. TalkBack: el árbol de accesibilidad cuenta como prueba; lo que solo se
      puede oír se marca «pendiente de oír» para los estudiantes.
    - **401 real:** si no se puede provocar sin tocar la base, se marca «cubierto por tests» y se anota.
    - **Campo vacío sin nombre** (riesgo del paso 9): si el árbol no da «Tu opinión» con el campo vacío, se le da
      nombre con la etiqueta o el placeholder del propio campo, nunca con `contentDescription` (taparía el texto).
    - **(d) Documento:** una tabla en «Progreso · Paso 10» con cada punto de las dos listas heredadas y de la
      prueba: probado / defecto (y qué se hizo) / pendiente de oír / cubierto por tests. «Pendiente» al día.

- [x] **11. Backend: el 500 al borrar un usuario con valoraciones** (`backend/`). Sonnet · esfuerzo medio.
  Añadido el 2026-12-12 por decisión de los estudiantes (con 12 y 13).
  - **Diagnóstico primero, solo lectura y con permiso:** el log del servidor al reproducirlo y `\d course_ratings`
    y `\d course_opinions` con `psql` dentro del contenedor (como `psql_in_container` de `gradus.sh`). Hipótesis:
    la tabla de la base de desarrollo es anterior a `007_…` y su clave ajena no tiene `ON DELETE CASCADE`
    (`CREATE TABLE IF NOT EXISTS` no la corrige).
  - **Si es eso:** migración nueva `009_…sql`, idempotente (`DROP CONSTRAINT IF EXISTS` + `ADD CONSTRAINT … ON DELETE
    CASCADE`) para las tablas afectadas; no se edita `007` ni `008`. Se aplica con `./gradus.sh db` (con permiso).
    Si la causa es otra (código), arreglo mínimo con su test JUnit.
  - **Comprobación:** `DELETE /api/users/me` de `qa-1` → 204 y la media de «Introducción a los grafos» vuelve a
    «sin valoraciones». Después, limpieza de los `qa-*` que se puedan borrar por la API (con permiso);
    `qa-autor` y «QA Opiniones» no se pueden borrar por diseño (autor): se pregunta qué hacer, sin SQL por defecto.
    Quitar la contraseña de las cuentas de «Pendiente».
  - `mvn test` en verde. «Pendiente» al día.
- [x] **12. Backend: exigir inscripción para valorar y opinar (D1)** (`backend/`). Sonnet · esfuerzo medio.
  - `PUT ratings/me` y `PUT opinions/me` responden **403 `NOT_ENROLLED`** si quien escribe no está inscrito. El
    autor sigue recibiendo su 403 propio (`CANNOT_RATE_OWN_COURSE` / `CANNOT_OPINE_OWN_COURSE`): la comprobación
    de inscripción va justo después de la del autor, respetando el orden actual frente a la validación (400).
    `DELETE opinions/me` y las lecturas no cambian; darse de baja no borra valoraciones ni opiniones ya hechas.
  - `EnrollmentRepository` gana una consulta de existencia (sin traer todas las inscripciones); JDBC y la falsa.
  - `ErrorCode.NOT_ENROLLED` al final del enum (después de `CANNOT_OPINE_OWN_COURSE`).
  - Contrato: `backend/docs/api-cursos.md` («Valoraciones», «Opiniones», tabla de códigos) y la nota de D1 en este
    documento.
  - Tests JUnit: inscrito → guarda; no inscrito → 403 `NOT_ENROLLED` (nota y opinión); autor no inscrito → su 403
    propio; `DELETE` sin inscripción → sigue funcionando; orden frente a 400 y 404 fijado.
- [x] **13. App: el nuevo 403 `NOT_ENROLLED`** (`sharedLogic` + `app`). Sonnet · esfuerzo medio.
  - `ApiErrorCode.NOT_ENROLLED` (test espejo). En `rate` y `saveOpinion`: 403 con código `NOT_ENROLLED` →
    desenlace nuevo `NotEnrolled`; cualquier otro 403 (también ilegible) sigue siendo `OwnCourse`.
  - `ReviewFailure.NOT_ENROLLED` y su traducción en `SubmitCourseReview` (por llamada, como las demás).
  - Hoja: con `Failed(NOT_ENROLLED)` (o parcial con ese motivo) pide `ProgressSyncRequester.requestSync()` una vez y
    muestra «Tu inscripción aún se está sincronizando. Inténtalo en un momento.»; la hoja sigue abierta y se puede
    reintentar. Inyectado en la factoría, sin `AppContainer` dentro del ViewModel.
  - Tests: TDD en `sharedLogic` (sin comas) y JVM en `app` para cada regla; prueba en el emulador: inscribirse sin
    red, volver la red y valorar al momento (o el caso más cercano que se pueda reproducir).

- [x] **14. Backend: `DELETE ratings/me`** (`backend/`). Sonnet · esfuerzo medio.
  Añadido el 2026-12-12 por decisión de los estudiantes (con 15 y 16). **Decisión A:** en la app, «Eliminar
  valoración» borra la nota y la opinión. El backend mantiene los dos recursos separados: este paso solo borra la nota.
  - `DELETE /api/courses/{id}/ratings/me`: **204 idempotente** (hubiera nota o no), 404 si el curso no existe o el id
    no es un UUID, 401 sin sesión. Sin cuerpo. Copia exacta de `DELETE opinions/me`: no exige inscripción (se puede
    quitar tras darse de baja) y no mira al autor (nunca tiene nota). No borra la opinión.
  - `RatingRepository.delete(courseId, userId)` (JDBC + `InMemoryRatingRepository`), caso de uso `DeleteMyRating`
    con `DeleteMyRatingResult permits RatingOutcome.Deleted, RatingOutcome.CourseNotFound` (record `Deleted` nuevo),
    `RatingController.deleteMine` y la ruta en `App.java`. Patrón: `DeleteMyOpinion`, `OpinionController.deleteMine`.
  - Contrato `backend/docs/api-cursos.md`: fila en la tabla de rutas y párrafo en «Valoraciones»; la media y la
    distribución dejan de contarla al momento.
  - Tests JUnit: borra la nota; idempotente (sin nota → 204); 404; solo borra la de ese usuario y ese curso; la
    opinión se queda; el resumen se recalcula; nulos; JDBC como `JdbcOpinionRepositoryTest`; endpoints como
    `RatingEndpointsTest` (204, 204 sin nota, 204 sin inscripción, 404, id no UUID, 401).
  - Comprobación en vivo solo sin datos: curl sin sesión (401) y con un curso inexistente (404), tras reiniciar el
    servidor (permiso de los estudiantes).
- [x] **15. sharedLogic: quitar la valoración** (`sharedLogic`). Sonnet · esfuerzo medio.
  - Gateway: `deleteRating(session, courseId): DeleteRatingOutcome` (`Deleted`, `NotFound`, `SessionExpired`,
    `Unreachable`, `ServerFailure`), mismo mapeo que `deleteOpinion` (200/204 → `Deleted`, 400/403 →
    `ServerFailure`). Falsa con lambda y registro.
  - Caso de uso `RemoveCourseReview(gateway)`: `invoke(session, courseId, hasOpinion: Boolean): ReviewRemoval`.
    **Orden: primero `deleteOpinion` (solo si `hasOpinion`), después `deleteRating`.** Así un fallo a medias deja
    «nota sin opinión», que es un estado válido (`ReviewCard.Mine`); al revés quedaría una opinión sin nota.
  - `ReviewRemoval`: `Removed` · `PartiallyRemoved(failure)` (opinión borrada, nota no; solo si hubo dos llamadas) ·
    `Failed(failure)` (falla la primera llamada; si falla `deleteOpinion` no se llama a `deleteRating`). `failure` es
    `ReviewFailure`, reutilizando `COURSE_NOT_FOUND`, `SESSION_EXPIRED`, `UNREACHABLE`, `SERVER_FAILURE`.
  - `ReviewDraft.withDeletedOpinion()`: `initialOpinion` = null y `text` = "" (tras un parcial, el siguiente plan no
    vuelve a guardar la opinión borrada). Como `withSavedRating`.
  - Tests TDD sin comas: mapeo del adaptador (ruta, método, sin cuerpo, Bearer, cada estado), orden de llamadas en la
    falsa, cada desenlace, sin opinión → una sola llamada, `withDeletedOpinion` y su plan.
- [x] **16. App: «Eliminar valoración»** (`app`). Sonnet · esfuerzo alto. 📎 `hoja-para-valorar.png` (no hay diseño
  del botón: el implementador propone sitio y estilo antes de pintar).
  - Hoja: botón de texto «Eliminar valoración» en color `error`, **solo si `draft.initialRating != null`**, a la
    izquierda de la fila de botones (Cancelar/Publicar a la derecha). 48 dp. Deshabilitado mientras `sending`.
  - Confirmación (acción irreversible): `AlertDialog` «¿Eliminar tu valoración?» / «Se borrarán tu nota y tu opinión.
    No se puede deshacer.» con «Eliminar» y «Cancelar». El estado del diálogo vive en el ViewModel
    (`Open.confirmingRemoval`) para sobrevivir al giro.
  - ViewModel: `onRemoveRequest`, `onRemoveDismiss`, `onRemoveConfirm(onRemoved)`. Usa `sending` (bloquea cerrar y
    editar, como al publicar). `Removed` → `Closed` + `onRemoved` una vez; `PartiallyRemoved` → hoja abierta,
    borrador con `withDeletedOpinion()`, banner «Tu opinión se ha borrado, pero tu nota no.» + motivo y `onRemoved`
    una vez; `Failed` → hoja abierta con el banner, sin refresco; 401 → `clearIfCurrent` + `Closed`, como al publicar.
    Parcial con 401 (decisión del orquestador, 2026-12-13): `clearIfCurrent` + `Closed` **y** `onRemoved` una vez (la
    opinión sí se borró y la lista es pública).
    `onRemoved` = `opinionsViewModel::refresh`. `RemoveCourseReview` se crea en la factoría.
  - Textos es/en, previews claro/oscuro (botón visible, diálogo, eliminando, parcial), tests JVM de cada regla.
  - Emulador (con permiso de los estudiantes para la cuenta de prueba): valorar y opinar, eliminar → la tarjeta vuelve a
    «Valora este curso», el recuento baja y la opinión desaparece de la lista; primera valoración → sin botón.

- [x] **17. Refactor: `PartialKind` en la hoja** (`app/.../detail/review/`). Sonnet · esfuerzo bajo.
  Añadido el 2026-12-13 por decisión de los estudiantes. **Sin cambio de comportamiento visible.**
  - `CourseReviewSheetState.Open`: `partial: Boolean` y `opinionRemoved: Boolean` pasan a un solo
    `partial: PartialKind? = null`, con `enum class PartialKind { RATING_SAVED, OPINION_DELETED }` (la nota se guardó y la
    opinión no; la opinión se borró y la nota no). En el mismo fichero o en uno propio pequeño.
  - ViewModel: publicar a medias → `RATING_SAVED`; eliminar a medias → `OPINION_DELETED`; un `Failed` conserva el
    `partial` que hubiera; editar lo pone a `null`. **Gana el último parcial**: en los estados alcanzables equivale a
    la prioridad actual de `opinionRemoved` (tras eliminar a medias no se puede publicar sin editar, y editar lo borra).
  - `reviewBannerText(failure, partial: PartialKind?)` con `when` exhaustivo sobre `partial`, sin el parámetro por
    defecto. Mismos textos y mismas reglas (OPINION_REJECTED con `RATING_SAVED` → solo la frase).
  - Hoja y previews: solo adaptar los argumentos.
  - Tests: los mismos nombres y la misma cantidad; solo se reescriben aserciones y construcciones. Única excepción:
    el test «`opinionRemoved` manda sobre `partial`» ya no se puede expresar y pasa a «el último parcial sustituye al
    anterior» (ViewModel: publicar a medias y después eliminar a medias → `OPINION_DELETED`).
  - No se toca `sharedLogic`, ni textos, ni el emulador. `./gradlew -q :app:testDebugUnitTest :app:compileDebugKotlin`
    y, si algún test instrumentado construye `Open`, `:app:compileDebugAndroidTestKotlin`.

## Progreso

- **Paso 1 — revisado (2026-12-12).** Seis tipos en `sharedLogic/.../course/opinion/`, con sus tests
  (`./gradlew :sharedLogic:testAndroidHostTest` en verde). Decisiones que condicionan pasos posteriores:
  - `OpinionText.clip` cuenta el texto **en bruto**, con los espacios de los extremos. El contador de la
    hoja se decide en los pasos 5 y 9.
  - `OpinionText.parse` comprueba en el mismo orden que el backend: vacío, demasiado largo, U+0000.
  - `trim()` de Kotlin quita también NBSP (U+00A0); el `strip()` del backend no. Un texto solo de NBSP es
    `EMPTY` en la app y el backend lo aceptaría. Es inofensivo (la app envía el texto ya recortado).
  - `RatingSummary` y `OpinionPage` lanzan `IllegalArgumentException` con datos imposibles (negativos,
    `size` fuera de 1..100): el conversor del paso 3 lo traducirá a «respuesta ilegible».
  - Los valores por defecto de las peticiones (`page` 0, `size` 20) se deciden en el paso 3.
- **Paso 2 — revisado (2026-12-12).** Seis ficheros nuevos en `course/opinion/` (`VisibleAverage`,
  `StarFill`, `RatingBars`, `RelativeAge`, `RatingLabel`, `ReviewEligibility`) y sus seis tests (95 tests;
  `./gradlew :sharedLogic:testAndroidHostTest` en verde). Decisiones que no se ven en el código:
  - `VisibleAverage` tiene `halves` (derivada de `tenths`, `(tenths + 2) / 5`) y `starFill`; las estrellas
    de la media salen del número visible. Tolerancia `1e-9` sobre las décimas.
  - `StarFill.row` tiene dos sobrecargas (`Int` en medias estrellas y `StarRating`) y limita a 0..10.
  - `RatingBars.fractions` devuelve `List<Float>` de la barra 5 a la 1; usa `getValue` porque
    `RatingSummary` garantiza las claves 1–5.
  - `RelativeAge.between` usa `inWholeDays` (trunca): 23 h 59 min → `Today`; el futuro también.
  - `ReviewEligibility` lleva `canReview`; `NO_SESSION` gana a `OWN_COURSE`, y este a `NOT_ENROLLED`.
  - Los tests del histograma están en `RatingBarsTest`, como en la propuesta aprobada.
  - `StarFill.STARS` (5) es público y lo reutiliza `RatingBars`; `RatingSummary` guarda su propio conjunto de
    claves 1–5 privado.
- **Paso 3 — revisado (2026-12-12).** Puerto, adaptador, falsa y factoría en `course/opinion/` y
  `course/opinion/http/`; `./gradlew :sharedLogic:testAndroidHostTest` en verde (1567 tests, 124 nuevos).
  Decisiones que no se ven en el código:
  - Cada `decodeX` devuelve directamente su desenlace (`Found` o `ServerFailure`), no un nullable: así
    `Found(null)` y «ilegible» no se confunden. Solo se atrapa `IllegalArgumentException` (la heredan
    `SerializationException` e `Instant.parse`); atrapar `Exception` se tragaría la cancelación.
  - Elemento descartado del listado: `comment` que no pasa `parse` (NBSP, largo, U+0000), `stars` fuera de
    escala, fecha ilegible, y también `author` ausente o de tipo equivocado, `stars` de tipo equivocado o
    un elemento que no es objeto. `total` es el del servidor aunque se descarte alguno: `hasMore` no cambia.
  - Los DTO no tienen valores por defecto en los campos que el servidor escribe como `null` (`average`,
    `stars`, `comment`, fechas): si faltan, la respuesta no es la del contrato → `ServerFailure`
    (`{}` en `ratings/me` u `opinions/me` también).
  - `opinions/me`: primero la forma, después el texto. Tres `null` → `Found(null)`; solo una parte presente →
    `ServerFailure`; con los tres, fecha ilegible → `ServerFailure` y texto que no pasa `parse` → `Found(null)`.
    Un NBSP sin fechas es `ServerFailure` (el test lo documenta).
  - `opinions` (ruta pública) con 401 → `ServerFailure`, no `SessionExpired`. `size` sale de
    `OpinionPage.DEFAULT_SIZE` (no hay constante nueva); `sort`, `page` y `size` se mandan siempre.
  - `FakeCourseOpinionGateway`: las lambdas de `myRating` y `myOpinion` reciben solo `courseId`, y el registro
    guarda solo `courseId` (la sesión lleva el token). `OpinionsRequest` es público para los tests de la app.
    Con `page` negativa la falsa devuelve `ServerFailure` (lo que haría el adaptador ante un 400) en vez de
    lanzar el `require` de `OpinionPage`: el puerto no lanza excepciones.
  - Los tests de la petición reutilizan `testSession` y `TEST_TOKEN` de `course/progress/http/` y `json` de
    `account/http/`.
- **Paso 4 — revisado (2026-12-12).** `rate`, `saveOpinion` y `deleteOpinion` en el puerto, el
  adaptador y la falsa; cuatro códigos nuevos en `ApiErrorCode`. `./gradlew :sharedLogic:testAndroidHostTest` en
  verde (1639 tests, 72 nuevos). Decisiones que no se ven en el código:
  - **Éxito = cualquier 2xx** (`status.isSuccess()`), también un 204 en los `PUT` y un 200 en el `DELETE`
    (decisión del 2026-12-12); no se lee el cuerpo, así que un cuerpo ilegible no cambia el resultado.
  - **403:** en `rate` y `saveOpinion` cualquier 403 es `OwnCourse`, con el cuerpo legible o no. En
    `deleteOpinion` (que no tiene `OwnCourse`) un 400 o un 403 son `ServerFailure`; los tests lo fijan.
  - Un 400 se lee con `ErrorResponseDto.toServerFieldErrors()`; si el cuerpo no se entiende lanza y
    `callServer` lo deja en `ServerFailure`. Un `Rejected` puede llevar cualquier código (también
    `MALFORMED_BODY` en `body`), no solo `INVALID_RATING` o `INVALID_OPINION`.
  - En el adaptador, `ownResource` (ruta del curso y `bearerAuth`) la comparten `getOwn`, `putOwn` y el
    `DELETE`; solo `putOwn` pone `Content-Type` y cuerpo. `getOwn` pasó a usarla (cambio sin efecto).
  - `ApiErrorCode`: sin fichero de test nuevo; el test espejo de `RegisterProblemTest` lleva ahora los cuatro
    nombres en su orden, y se han añadido dos casos (`UNKNOWN` sigue el último; `fromName` reconoce los cuatro).
  - Falsa: lambdas `rateAnswer`, `saveOpinionAnswer` y `deleteOpinionAnswer` (éxito por defecto); registros
    `rateRequests` (`RatedRequest(courseId, stars)`), `saveOpinionRequests` (`SavedOpinionRequest(courseId,
    text)`) y `deleteOpinionRequests` (ids), sin la sesión. Una escritura que falla también queda registrada.
  - Tests de las escrituras en seis ficheros nuevos (petición y desenlaces de cada una) más
    `OpinionWritesTestSupport.kt` y `FakeCourseOpinionGatewayWritesTest`.
- **Paso 5 — revisado (2026-12-12).** `ReviewDraft`, `ReviewPlan`/`OpinionAction`,
  `SubmitCourseReview`, `ReviewSubmission`/`ReviewFailure` y `ReviewFailureMapping` en `course/opinion/`, con
  cuatro ficheros de test (99 tests) y `ReviewDraftTestSupport.kt`. `./gradlew :sharedLogic:testAndroidHostTest`
  en verde y sin avisos nuevos. Decisiones que no se ven en el código:
  - Una tabla de `Rejected` **por llamada** (decisión del 2026-12-12): `rate` solo reconoce `stars`/`INVALID_RATING`
    y `saveOpinion` solo `comment`/`INVALID_OPINION`; los cruces dan `SERVER_FAILURE`. Si hay varios errores,
    gana el primero reconocido.
  - `withStars` y `preselected` fuera de 1..5 se ignoran sin lanzar: `withStars` con un número fuera de 1..5 y
    `withSavedRating` sin estrellas elegidas devuelven el mismo objeto.
  - `ReviewFailure` es un `enum` (estilo de `OpinionTextError`): los nombres reales son `RATING_REJECTED`,
    `OPINION_REJECTED`, `OWN_COURSE`, `COURSE_NOT_FOUND`, `SESSION_EXPIRED`, `UNREACHABLE` y `SERVER_FAILURE`.
  - `ReviewDraft` tiene equals, hashCode y toString a mano sobre sus cuatro campos (el estado del ViewModel
    del paso 7 lo contendrá y se comparará con `assertEquals`).
  - Volver a elegir a mano la entera superior de la nota inicial (4 con 3,5) no es un cambio: no se publica.
  - La traducción de desenlaces va en su propio fichero (`ReviewFailureMapping.kt`, funciones `internal`), no al
    lado de `ReviewFailure` como se propuso, para que cada fichero haga una sola cosa.
- **Paso 6 — revisado (2026-12-12), con la revisión visual pendiente.** Componentes de solo lectura en `app/ui/components/`:
  `StarRow`, `RatingHistogram`, `RatingSummaryHeader`, `OpinionItem`, `InitialsAvatar` (extraído de
  `ProfileRow`, que lo usa) y `OpinionTexts` (funciones puras que devuelven `UiText`, con
  `OpinionTextsTest`, 19 tests); tres vectores (`ic_star`, `ic_star_half`, `ic_star_outline`) y los textos en
  `values/` y `values-en/`. `:app:compileDebugKotlin` sin avisos nuevos; `:app:testDebugUnitTest` y
  `:sharedLogic:testAndroidHostTest` en verde. Decisiones que no se ven en el código:
  - `InitialsAvatar` admite `containerColor`, `contentColor` y `textStyle` (por defecto, los de `ProfileRow`,
    cuya preview no cambia); `StarRow.description` admite `null` (decorativa). Aprobado.
  - La cabecera no lleva el histograma: el paso 8 los junta en una fila (hay una preview privada que lo muestra).
  - Vectores dibujados a mano, de puntas rectas, **no** los trazados oficiales de Material Symbols Rounded.
    La estrella interior es la exterior escalada al 81 % (con un anillo mayor, la media estrella se lee mal).
    `ic_star_half` lleva `autoMirrored`.
  - El número grande de la cabecera usa `titleLarge.copy(fontSize = 48.sp)`: el tema no tiene un estilo sans
    de ese tamaño (`display*` y `headline*` son serif).
  - Decisiones de los estudiantes (2026-12-12), tras la revisión:
    - D-a. Fondo de la barra del histograma: `outlineVariant` (en oscuro `surfaceVariant` es igual que
      `surface` y la barra vacía desaparece).
    - D-b. Estrella vacía: se queda con `outline`. Desviación aceptada: contraste ≈ 1,6:1 en claro (igual que
      el mockup) y ≈ 2,8:1 en oscuro; la media en número y la descripción hablada ya dan la nota.
    - D-c. Vectores de puntas rectas dibujados a mano: aceptados tal como están.
    - D-d. Número grande de la cabecera con `titleLarge.copy(fontSize = 48.sp, lineHeight = 52.sp)`: aceptado
      (un solo uso; el tema no se toca).
  - Ajustes de medidas frente al mockup: barra del histograma de 6 dp, números del histograma con
    `bodyMedium` y filas sin espacio extra, estrellas de la cabecera de 16 dp y avatar de 36 dp.
  - Descripción hablada de las notas enteras: «5 de 5 estrellas» (cadena `%1$d`) en vez de «5,0»; con media
    estrella sigue «4,5 de 5 estrellas». Se elige en `OpinionTexts.kt` con `tenths`/`halves`, sin redondear.
    El número grande visible sigue con un decimal («5,0»).
  - Los tests de `OpinionTextsTest` resuelven con `Locale.US`: fijan que se pasa un `Double` con un decimal,
    no la coma; la coma la pone Android y se comprueba en el emulador en el paso 8.
  - **Pendiente del paso 8:** comprobar con TalkBack que en `OpinionItem` y en `RatingSummaryHeader` se oyen
    tanto la descripción de las estrellas como los textos agrupados (nombre, «hace…», texto y «N valoraciones»).
  - Patrones usados (AGENTS.md §6): extracción de componente reutilizable (`InitialsAvatar`); correspondencia
    enum → recurso con `when` exhaustivo (`StarFill.icon`/`tint`, `RelativeAge.text`); `UiText` como texto que
    se resuelve más tarde (al pintar o en el test); y state hoisting en todos los componentes.
  - **Revisión visual pendiente:** el código se revisó contra el mockup, pero las previews no se han visto (los
    estudiantes no tenían acceso a ellas). Se revisan en claro y oscuro antes o durante la revisión del paso 8:
    `StarRowPreview`, `RatingHistogramPreview`, `RatingSummaryHeaderPreview`, `RatingSummaryWithHistogramPreview`,
    `OpinionItemCasesPreview`, `OpinionItemShortAgesPreview`, `OpinionItemLongAgesPreview`,
    `InitialsAvatarPreview` y `ProfileRowPreview`. Lo que salga se corrige como parte del paso 8.
- **Paso 7 — revisado (2026-12-12).** `CourseOpinionsViewModel`, `CourseOpinionsState` y
  `CourseOpinionsMapping` (funciones puras `internal`) en `app/ui/screens/detail/opinions/`, con cinco ficheros de
  test más `CourseOpinionsTestSupport.kt` (87 tests nuevos en `app`) y `newOpinions` en `sharedLogic` (7 tests).
  `./gradlew :app:testDebugUnitTest` (731 tests) y `./gradlew :sharedLogic:testAndroidHostTest` (1749) en verde;
  `:app:compileDebugKotlin` y la compilación de los tests de `app` sin avisos nuevos. Tras la revisión se añadieron
  los cuatro tests que faltaban (más tres de apoyo) y las dos sugerencias del revisor (ver las dos últimas viñetas de
  «Filas repetidas» y «401»). Decisiones que no se ven en el código (aprobadas el 2026-12-12):
  - **Un solo `listJob`** para la página 0 y «cargar más». Empezar la página 0 cancela el anterior;
    `onLoadMore` no hace nada mientras esté activo, también durante un refresh. `mineJob` aparte.
  - **Permisos con `map`, no `combine`:** la sesión (`current()` al empezar) y `authorId` no cambian mientras dura el
    Flow, así que `combine` no añadiría nada. Con `distinctUntilChanged`; mine se pide solo al pasar `canReview`
    de `false` a `true`.
  - **`Ready.page`** guarda el último `OpinionPage.page` recibido; la página siguiente sale de ahí.
  - **Si un refresh falla se conserva el contenido viejo** (también con `NotFound`): son datos algo antiguos pero
    válidos. Un refresh desde `Problem` o `Loading` sí pasa por `Loading`.
  - **`mine` se queda `Loaded` durante un refresh;** solo pasa a `Loading` si no había nada cargado. `Failed` no
    tiene reintento propio: `refresh()` lo vuelve a pedir y el paso 8 decide qué muestra la tarjeta.
  - **Filas repetidas por autor:** al añadir una página se quitan las que ya estaban (se queda la primera fila) y
    `total` no se corrige (es el del servidor). **El paso 8 usará `authorId` como clave de la `LazyColumn`.**
    La regla vive en `sharedLogic` (`newOpinions(shown, incoming)`, `course/opinion/NewOpinions.kt`, Kotlin puro y
    reutilizable en iOS); `appending` solo la llama. Hecho a petición de los estudiantes tras la revisión.
  - Al añadir una página, `summary`, `average` y `bars` son los de la página 0 (la cabecera no cambia al hacer
    scroll); `total`, `hasMore` y `page` son los de la página nueva. La antigüedad de cada fila se calcula con el
    reloj en el momento en que llega su página.
  - **401:** una sola `clearIfCurrent` aunque fallen las dos lecturas (`combineMine` da un único `SessionExpired`) y
    `mine = NotApplicable`; `eligibility` no cambia (`GradusNavHost` lleva a Login). No borra una sesión nueva.
    Tras un 401 el ViewModel olvida la sesión (`session = null`): un `refresh()` antes de llegar a Login ya no vuelve
    a pedir `myRating`/`myOpinion` con el token caducado (hay test). Queda para el paso 9 decidir qué hace la hoja
    con `PartiallyPublished` si la sesión caduca.
  - Reloj sin valor por defecto en el constructor; `Clock.System` solo en `factory`. Estado y desenlaces sin
    `catch` de `Exception`.
  - Tests: `MainDispatcherRule` (`StandardTestDispatcher`), `PendingOpinionsGateway` (respuestas con
    `CompletableDeferred`), `GatedRatingGateway` (`myRating` retenido), `FakeEnrollmentStore` (Flow que mueve el
    test) y `CountingSessionStore`. Patrones: State (`sealed interface`), Factory Method, puertos inyectados y
    funciones puras para las traducciones.
- **Paso 8 — revisado (2026-12-12).** Hecho en cuatro sub-pasos seguidos (8a lógica y textos, 8b interfaz,
  8c cableado, 8d línea «★ 4,5 (18)» de la cabecera). La casilla del paso 8 sigue sin marcar. Ficheros:
  - `detail/`: `DetailTab`, `DetailTabRow` (`DetailStickyHeader` + barra compacta), `HeaderRatingLine` (`HeaderRating`,
    `headerRatingOf`); `ScreenCourseDetail` pasa a una sola `LazyColumn` y `CourseDetailHeader` recibe `rating` y
    `onOpenOpinions` (sin valores por defecto); `CourseOptionsMenu` pasa a `internal`.
  - `detail/opinions/`: `ReviewCard` (`reviewCard`), `CourseOpinionsTexts`, `CourseOpinionsActions` (con `Empty`),
    `OpinionsTabItems` (`LazyListScope.opinionsTabItems`), `ReviewCards` (`RateCourseCard`, `MyReviewCard`,
    `ReviewCardLoading`), `OpinionSortMenu`, `RatingVotes`, `CourseOpinionsPreviews`.
  - Cableado: `AppContainer.courseOpinionGateway`; `CourseDetailDestination` con `rememberSaveable` de la pestaña y el
    ViewModel de opiniones con `key = "opinions-<courseId>"`, solo con la ficha en `Ready`.
  - Tests nuevos de JVM (33): `ReviewCardTest` (8), `CourseOpinionsTextsTest` (15), `RatingVotesTest` (3),
    `HeaderRatingTest` (7). `:app:compileDebugKotlin` sin avisos y `:app:testDebugUnitTest` en verde (ejecutado con
    `--rerun-tasks`, sin caché).
  - Correcciones tras la primera revisión: el separador «  ·  » de la cabecera ahora es un string
    (`detail_header_rating_published`, con su test); el pie pide la página siguiente con clave `(rows.size, page)`
    para no quedarse girando si una página llega sin filas nuevas; sin valoraciones ni opiniones (`count == 0` y
    `total == 0`) no se pinta el título «Opiniones», solo el texto que invita a valorar; test de `headerRatingOf`
    con `average == null`.
  - Decisiones que no se ven en el código:
    - `SecondaryTabRow` (no `PrimaryTabRow`): el subrayado ocupa toda la pestaña, como las capturas. Pestañas y barra
      compacta en un `stickyHeader`; la barra sale con `derivedStateOf { firstVisibleItemIndex > 0 }`.
    - Color de la tarjeta: `surfaceContainer` (lavanda en claro, tono elevado en oscuro). Estrellas de la tarjeta:
      `onSurfaceVariant` (con `outline` casi no se ven en claro; las de solo lectura siguen con `outline`).
    - `RateCourseCard`, `MyReviewCard` y `OpinionSortMenu` están en `detail/opinions/` (no en `ui/components/`): usan
      textos de esa carpeta y así los componentes no dependen de las pantallas.
    - `BackButton` ya era público; solo `CourseOptionsMenu` cambió de visibilidad.
    - La lista se pinta si `total > 0` aunque `summary.count == 0` (una opinión puede no llevar nota); el texto que
      invita a valorar sale solo con `total == 0` y `count == 0`, y entonces no hay título de lista.
    - Línea de la cabecera: `★ media (count)` con zona táctil de 48 dp; inscrito, comparte línea con «Publicado en…».
    - Tab row a todo el ancho (como la captura); el contenido, a 560 dp y 20 dp de margen.
  - Patrones: State (`ReviewCard`), función pura (`reviewCard`, `headerRatingOf`), state hoisting, extensión de
    `LazyListScope` como builder de ítems, Factory Method (la del ViewModel) y `UiText`.
  - **Revisión:** aprobado sin prueba en el emulador por decisión de los estudiantes; esa prueba pasa al paso 10
    («Heredado del paso 8»). El revisor renderizó las previews en claro y oscuro (pestaña, tarjetas, barra fija,
    sin valoraciones, «cargar más» fallido) y, dentro de ellas, los componentes del paso 6: su revisión visual queda
    hecha (TalkBack, en el paso 10). Cambios tras la revisión: separador «  ·  » en `strings.xml`
    (`detail_header_rating_published`), clave del pie `(rows.size, page)` (una página sin filas nuevas no deja el
    indicador parado), sin título de lista con `total == 0` y `count == 0`, test de `headerRatingOf` con
    `average == null`, y pestañas y barra compacta con `colorScheme.background` (el color de la lista). Se quedan
    `onSurfaceVariant` en las estrellas de la tarjeta y los 48 dp de la línea de la nota. 33 tests nuevos;
    `:app:testDebugUnitTest` 764 en verde.
- **Paso 9 — revisado (2026-12-12).** Implementado en tres bloques seguidos (textos → ViewModel →
  interfaz y cableado). Ficheros nuevos en `detail/review/`:
  `CourseReviewSheetState` (`Closed` | `Open`), `CourseReviewSheetViewModel` (con `factory`), `ReviewSheetTexts`,
  `ReviewStarPicker`, `ReviewOpinionField`, `CourseReviewSheet` (ventana modal y `CourseReviewSheetContent`),
  `CourseReviewSheetActions` (con `Empty`) y `CourseReviewSheetPreviews`. Tocados: `CourseDetailDestination`
  (ViewModel con `key = "review-<courseId>"`, `onReview` abre la hoja, `onPublish` llama a
  `CourseOpinionsViewModel.refresh`) y `strings.xml` (es y en).
  - Tests: JVM 74 nuevos (`ReviewSheetTextsTest` 25, `CourseReviewSheetViewModelTest` 49, con
    `PendingWritesGateway` y `CompletableDeferred`); `:app:testDebugUnitTest` 838 en verde, sin avisos. Instrumentados
    21 en el emulador (`CourseReviewSheetTest` 17 y `CourseReviewSheetHostTest` 4): gesto, atrás, toque fuera y Cancelar
    no cierran mientras se envía (cada uno con su control sin envío), `Publicar` por indicador, estrella elegida como
    seleccionada, 48 dp, etiqueta y contador, campo sin `ContentDescription`, contador como nodo propio, y la hoja se
    quita tras `Closed` aunque siguiera con `sending = true`.
  - Decisiones que no se ven en el código:
    - Mientras se envía tampoco se editan estrellas ni texto (`onStars`/`onText` no hacen nada).
    - Editar borra `failure` **y** `partial`. Tras un parcial, un reintento que falla conserva `partial` (la nota sigue
      guardada) y cambia `failure`; el aviso dice la frase + el nuevo motivo.
    - `PartiallyPublished(SESSION_EXPIRED)` (nota guardada y 401 en la opinión) se trata como el 401 normal: se borra la
      sesión, `Closed`, sin error y **sin** `onPublished` (la app va a Login). Las reglas del paso no lo pedían.
    - `onPublished` se llama una vez por envío: un parcial y su reintento correcto dan dos `refresh()` en total.
    - Sin estrella elegida, bajo las estrellas va la pista «Elige una nota»; con nota, la etiqueta de `RatingLabel`
      (Muy malo, Malo, Normal, Bueno, Excelente).
    - Textos de sin red, servidor y curso inexistente reutilizados (`error_unreachable`, `error_server_failure`,
      `opinions_not_found`). Aviso parcial con `OPINION_REJECTED`: solo la frase; el motivo, bajo el campo.
    - Cierre bloqueado: `confirmValueChange` rechaza solo `Hidden` (leyendo `sending` con `rememberUpdatedState`),
      `shouldDismissOnBackPress = !sending`, Cancelar desactivado. No hizo falta `BackHandler`: el test de atrás pasa sin
      él. La mutación (leer `open.sending` sin `rememberUpdatedState`) también pasa los tests: el test comprueba el
      comportamiento, no distingue esa variante.
  - **Cierres de los hallazgos de la revisión (2026-12-12, antes del paso 10):**
    - Animación al publicar/401: nuevo `CourseReviewSheetHost` recuerda el último `Open` y dibuja la hoja con
      `visible = false` mientras baja; `onHidden` lo olvida. `CourseReviewSheet` gana `visible` y `onHidden`, y
      `confirmValueChange` permite `Hidden` si `!visible` (el cierre lo hace la app, no el usuario). El destino usa el
      anfitrión.
    - TalkBack en el campo: se quitó el `contentDescription` del campo y, además, el error y el contador salieron de
      `supportingText` a una fila hermana: el test mostró que la descripción del contador se fusionaba hacia el nodo
      del campo (`ContentDescription = «Has escrito 9 caracteres…»`), que habría tapado el texto escrito. Sigue sin
      comprobarse con TalkBack real (ver «Pendiente»).
    - Estrella vacía: `onSurfaceVariant` (como la de la tarjeta) en vez de `outline`.
    - Título: `titleLarge` en negrita (sans, como la captura) en vez de `headlineSmall`; el tema no se toca.
    - Test de «toque fuera» con control: añadido.
  - Patrones: State (`Closed`/`Open`), Factory Method, state hoisting, objeto de acciones, funciones puras para los
    textos y delegación `by` en la doble de test.
  - Sin probar contra el backend: no estaba levantado y habría escrito datos en la base local. Queda para el paso 10.
  - **Revisión:** aprobado. `onPublish` sin doble envío, `onPublished` una vez (ninguna en `Failed` ni 401), parcial
    con `withSavedRating`, 401 con `clearIfCurrent`, y `open`/`close`/edición ignorados en vuelo: cada regla con su
    test. Se aceptan las tres decisiones del implementador (parcial con 401 = 401; el reintento fallido conserva
    `partial`; sin edición en vuelo). El revisor renderizó «como la captura» (claro) y «parcial» (oscuro): fieles a la
    captura. Todo lo siguiente se cerró después (ver «Cierres de los hallazgos»), salvo la prueba con TalkBack real: (1) `ReviewOpinionField.kt:141` pone `contentDescription` en el
    campo y TalkBack podría leer «Tu opinión (opcional)» en vez del texto escrito: comprobarlo con TalkBack; (2) no
    hay test instrumentado de «toque fuera» con envío en vuelo (lo cubren `confirmValueChange` y la guarda de
    `onDismissRequest`); (3) la estrella vacía usa `outline`, más pálida que en la captura; (4) el título sale con la
    serif de `headlineSmall` del tema (la captura es sans): es del tema, no se toca aquí; (5) la hoja desaparece sin
    animación al publicar (conocido).

## Progreso · Paso 10 (cierre) — revisado (2026-12-12)

- **Tests instrumentados:** los tres rotos (`CourseInEnglishTest` ×2 llamadas, `ScreenCourseDetailTest.show`,
  `UnenrollCourseDialogTest`) compilan con `selectedTab = DetailTab.ABOUT`, `onSelectTab = {}`,
  `opinions = CourseOpinionsState()` y `opinionsActions = CourseOpinionsActions.Empty`. No cambia lo que comprueban.
- **Batería (2026-12-12):** `:sharedLogic:testAndroidHostTest` y `:app:testDebugUnitTest` sin fallos ni avisos (la
  ejecución salió «al día», no se tocó código de esos módulos); `:app:connectedDebugAndroidTest`: 688 tests, 0 fallos;
  tras el arreglo del campo se repitió `CourseReviewSheetTest` (18 tests, 0 fallos, incluido el nuevo).
- **Defecto y arreglo:** el campo de opinión vacío no tenía nombre (EditText sin texto ni pista en el árbol).
  `ReviewOpinionField.kt`: `placeholder = { Text(label) }` (nombre con el placeholder del propio campo, no con
  `contentDescription`). Desaparece al escribir, así que no tapa el texto. Test nuevo
  `the_empty_opinion_field_is_named_and_the_written_text_is_not_covered`. Efecto visual: mientras está vacío se ve
  «Tu opinión» también dentro del campo (repite el título de arriba); decidan si les gusta.
- **Datos de prueba:** ver «Pendiente». Backend en `localhost:7070` con `adb reverse`; cuentas `qa-*`.

| Punto | Resultado |
|---|---|
| Inscrito: tarjeta «¿Qué te está pareciendo?» con 5 estrellas | Probado |
| No inscrito: sin tarjeta; cabecera, histograma y lista | Probado |
| Autor: sin tarjeta | Probado |
| Curso sin opiniones («Aún sin valoraciones», «Sé la primera…») | Probado |
| Sin sesión | Cubierto por tests: «Explorar sin cuenta» es un stub (`GradusNavHost.kt:72`), no se llega sin sesión |
| «Cargar más» y su fallo | Cubierto por tests: borrar un usuario con valoración da 500 (ver «Pendiente»), no se crearon 21 usuarios |
| Barra compacta | Probado (horizontal, oscuro): atrás, título, menú y pestañas fijas |
| Cambio de orden | Probado el menú y la etiqueta («Más baja»); con una sola opinión el orden real es de los tests |
| Cambiar de pestaña sin recargar | Cambio probado; que no recargue, cubierto por tests |
| Giro (pestaña) | Probado: sigue en «Opiniones» |
| «(18)» lleva a «Opiniones» | Probado (la línea «3,5 … Ver opiniones» abre la pestaña) |
| Sin valoraciones sin título | Probado |
| 401 en la pestaña | Cubierto por tests (el 401 real se probó en la hoja) |
| Árbol de accesibilidad (cabecera, tarjeta, `OpinionItem`, `RatingSummaryHeader`, estrellas) | Probado con `uiautomator`: «3.7 out of 5 stars, 3 ratings», «5 stars: 1 vote», «Rate with N stars», «4 out of 5 stars» |
| «4,5» en español | Pendiente de oír/ver: el emulador estaba en inglés, no se cambió el idioma |
| Colores de pestañas claro y oscuro | Probado en capturas |
| Sin red en la lista (pestaña) | Cubierto por tests; en el emulador solo se probó sin red dentro de la hoja |
| Hoja: estrella preseleccionada y «Editar» con lo guardado | Probado |
| Publicar: se recargan lista y «Tu valoración» | Probado (cabecera 3,5→3,7, «Opiniones (2)», «Tu valoración» con el texto); «una sola recarga», de los tests |
| Borrar el texto elimina la opinión | Probado (`GET opinions/me` → `comment: null`; «Opiniones (1)») |
| Contador y recorte a 500 | Probado (520 → «500 / 500»; descripción «Has escrito 500 caracteres de 500») |
| Sin red con la hoja abierta y reintento | Probado (banner, texto conservado, publica al volver la red) |
| Parcial (nota guardada, opinión no) | Cubierto por tests: no se pudo provocar un rechazo de la opinión |
| Envío frenado: ni gesto, ni atrás, ni toque fuera, ni Cancelar la cierran | Probado con un servidor que acepta y no responde. Salvedad: en una prueba suelta el toque fuera cerró la hoja pasados unos 6 s; lo más probable es que el envío ya hubiera fallado, pero no lo comprobé |
| 401 real | Probado: con la hoja abierta como `qa-401`, `DELETE /api/users/me` (204) y «Publicar» → 401, la hoja se cierra y se va a «Iniciar sesión»; no se escribió la valoración |
| Giro con la hoja abierta | Probado: conserva estrella y texto |
| Campo vacío sin nombre (riesgo del paso 9) | Defecto, arreglado (ver arriba) |
| TalkBack real: campo, estrellas («N estrellas», «seleccionado») y contador | Pendiente de oír |

## Progreso · Paso 11 — revisado (2026-12-12)

- **Causa:** la base de desarrollo tenía `course_ratings` creada por una `005_create_course_ratings.sql` antigua (consta
  en `schema_migrations`, ya no está en el repositorio) cuya clave ajena a `users` no tenía `ON DELETE CASCADE`.
  `007` usa `CREATE TABLE IF NOT EXISTS`, así que no la corrigió. Log de PostgreSQL al reproducirlo: `DELETE FROM users`
  viola `course_ratings_user_id_fkey`. `course_opinions`, `enrollments` y `submissions` ya tenían la cascada: no se tocan.
- **Arreglo:** `backend/db/init/009_course_ratings_user_cascade.sql` (idempotente): un bloque `DO` busca en
  `pg_constraint` la clave ajena de `course_ratings` hacia `users` sin cascada y la recrea con `ON DELETE CASCADE`.
  En una base nueva no hace nada. Aplicada con `./gradus.sh db`. `007` y `008` sin editar.
- **`\d course_ratings`, claves ajenas, antes:**
  ```
  "course_ratings_course_id_fkey" FOREIGN KEY (course_id) REFERENCES courses(id)
  "course_ratings_user_id_fkey" FOREIGN KEY (user_id) REFERENCES users(id)
  ```
  **Después:**
  ```
  "course_ratings_course_id_fkey" FOREIGN KEY (course_id) REFERENCES courses(id)
  "course_ratings_user_id_fkey" FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
  ```
- **Comprobado:** antes, `DELETE /api/users/me` de `qa-1` → 500. Después → 204 y «Introducción a los grafos» vuelve a
  `rating: {average: null, count: 0}`. Borrados por la API `qa-2`, `qa-3` y `qa-lector` (204). `mvn -q test` en verde.
  No hay test nuevo: es solo SQL y los tests del backend no usan PostgreSQL real.

## Progreso · Paso 12 — revisado (2026-12-12)

- **Cambio:** `PUT ratings/me` y `PUT opinions/me` responden 403 `NOT_ENROLLED` (campo `id`) a quien no está inscrito.
  Orden fijado en los dos casos de uso: curso (404) → autor (403 propio) → inscripción (403) → validación (400) →
  guardar. `DELETE opinions/me`, `GET ratings/me`, `GET opinions/me` y `GET opinions` no cambian y no reciben el
  `EnrollmentRepository` (`FindMyRating`, `FindMyOpinion`, `DeleteMyOpinion`, `ListCourseOpinions` intactos).
- **Ficheros:** `EnrollmentRepository.isEnrolled(userId, courseId)`; `JdbcEnrollmentRepository` con
  `SELECT EXISTS (SELECT 1 FROM enrollments WHERE user_id = ? AND course_id = ?)` (una fila, sin módulos);
  `RatingOutcome.NotEnrolled` y `OpinionOutcome.NotEnrolled` (en los `permits`); `RateCourse` y `PublishOpinion`
  reciben el repositorio; los dos controladores traducen a 403; `ErrorCode.NOT_ENROLLED` al final; `App.java` crea el
  repositorio de inscripciones antes y lo comparte.
- **Contrato:** `backend/docs/api-cursos.md` («Valoraciones», «Opiniones», orden de comprobaciones y tabla de códigos).
- **Tests:** guardas de `RateCourse` y `PublishOpinion` (no inscrito, inscrito en otro curso, autor no inscrito, 404 y
  400 frente a la inscripción, nada guardado, la baja no borra lo hecho); HTTP en `RatingEndpointsTest` y
  `OpinionEndpointsTest` (403 con `id`, orden frente a 400/404/cuerpo ilegible, `DELETE` y lecturas sin inscripción);
  `JdbcEnrollmentRepositoryIsEnrolledTest` (SQL, parámetros, true/false, error SQL, nulos); `ErrorCodeTest` con el
  código nuevo; `InMemoryEnrollmentRepository` ahora pública con `enroll`. Otras tres falsas de `EnrollmentRepository`
  (`SyncProgressMergeTest`, `UnenrollCourseTest`, `ProgressControllerTest`) solo implementan `isEnrolled`.
  `mvn -q test` en verde.
- **Curl en vivo: no hecho.** No hay contraseña de `qa-autor` (el paso 11 la quitó de «Pendiente») y el servidor en
  marcha (puerto 7070) no se ha reiniciado con este código; no se han creado cuentas. Lo cubren los tests HTTP.
  Para probarlo a mano: reiniciar el servidor, iniciar sesión con `qa-autor` y `PUT .../ratings/me` con
  `{"stars":0}` sobre un curso de moha → 403 `NOT_ENROLLED`.

## Progreso · Paso 13 — revisado (2026-12-12)

- **Cambio:** la app traduce el 403 `NOT_ENROLLED`. `ApiErrorCode.NOT_ENROLLED` (al final, antes de `UNKNOWN`);
  `RateOutcome.NotEnrolled` y `SaveOpinionOutcome.NotEnrolled`; `ReviewFailure.NOT_ENROLLED` y su traducción por
  llamada. En el adaptador, un 403 lee su cuerpo como texto y `isNotEnrolled(body)` (en `CourseOpinionDtoMappers`)
  busca el código exacto en cualquier campo; cualquier otro 403, con cuerpo vacío o ilegible, sigue siendo
  `OwnCourse`. Solo se atrapa `IllegalArgumentException` (la de la decodificación): un corte de red al leer el cuerpo
  llega a `callServer` y da `Unreachable`. `DELETE` no cambia (un 403 ahí sigue siendo `ServerFailure`).
- **Hoja:** `CourseReviewSheetViewModel` recibe `ProgressSyncRequester` por la factoría (`CourseDetailDestination`
  pasa `AppContainer.progressSync`) y llama a `requestSync()` una vez por envío que acaba en `NOT_ENROLLED`
  (`Failed` o `PartiallyPublished`); no al abrir ni al editar. Texto `review_failure_not_enrolled` (es/en) y una preview
  más (claro y oscuro). El banner reutiliza `reviewBannerText` sin cambios.
- **Tests:** `sharedLogic` (`RegisterProblemTest`, `SubmitCourseReviewFailuresTest` con el parcial, y los tres
  `HttpCourseOpinionGateway*OutcomeTest`: código en otro campo, tras otro error, código parecido en minúsculas,
  cuerpo vacío e ilegible, cuerpo que se corta al leer → `Unreachable`, `DELETE`); `app`
  (`CourseReviewSheetViewModelTest` 59 tests: una sync por envío fallido, parcial, reintento, ninguna al abrir/editar
  ni con otros fallos; `ReviewSheetTextsTest`). Ambos bloques de Gradle en verde. El test de `sharedLogic` se escribió
  antes (no compilaba sin los tipos nuevos); no se ejecutó una pasada en rojo aparte.
- **Curl:** `qa-13` sin inscribir, `PUT ratings/me` con `{"stars":0}` → 403 `NOT_ENROLLED` (campo `id`).
- **Emulador** (`uiautomator dump`, sin capturas; la app estaba en inglés, así que se leyó el texto en inglés):
  - *a) Determinista:* qa-13 se inscribió en la app con red y sincronizó; se borró la inscripción en el servidor con
    `DELETE /api/progress/enrollments/{id}` (204); al valorar salió «Your enrollment is still syncing. Try again in a
    moment.», la hoja siguió abierta y logcat mostró un `ProgressSyncWorker` encolado. **Al reintentar vuelve a fallar**
    con el mismo aviso y se pide otra sincronización (una por envío): la inscripción ya no está pendiente en el
    móvil y `requestSync` no la sube. **Es el comportamiento esperado, no un defecto.**
  - *b) Carrera:* modo avión, inscripción en «QA Opiniones», estrellas elegidas, modo avión fuera y Publicar justo
    después: salió el aviso, el worker terminó con SUCCESS al cabo de ~1,3 s y el reintento publicó la nota (el
    servidor devolvió `{"stars":4.0}`). Nota: el modo avión del emulador no corta `adb reverse`, así que la petición
    de valorar sí llega al servidor; solo se retrasa la sincronización (restricción de red de WorkManager).
- **Datos de prueba:** `qa-13` creada, usada y borrada por la API (`DELETE /api/users/me`, 204); su nota se fue con
  ella (la media de «QA Opiniones» vuelve a `null`, `count` 0). No queda nada en el servidor. En el emulador queda su
  sesión local (ya inválida) y sus inscripciones locales (no comprobado cómo reacciona la app al abrirla ahora).

## Progreso · Paso 14 — revisado (2026-12-12)

- `DELETE /api/courses/{id}/ratings/me`: 204 sin cuerpo, 404 y 401, copia de `DELETE opinions/me`. Solo borra la nota;
  no recibe `OpinionRepository`, y el test SQL exacto de `JdbcRatingRepositoryDeleteTest` fija que solo se toca
  `course_ratings`. `RatingRepository.delete(courseId, userId)` (orden curso, usuario como `save`) hace
  `requireNonNull` en JDBC.
- `RatingOutcome.Deleted` es nuevo y `CourseNotFound` pasa a implementar también `DeleteMyRatingResult`.
- Hubo que añadir `delete` al doble `NoRatingQueries` (falla si se llama), que también implementa el puerto.
- `theOpinionOfTheUserStays` va en `DeleteMyRatingTest` con `InMemoryOpinionRepository` (ya público): comprueba que la
  opinión sigue, sin cambiar ninguna visibilidad.
- Contrato `api-cursos.md`: fila en la tabla y párrafo en «Valoraciones».
- **Tests:** `mvn test` en verde, 1449 tests, 0 fallos. No se hizo una pasada aparte en rojo: `mvn` se ejecutó una
  sola vez al final (la primera vez no compilaba por `NoRatingQueries`, y se repitió tras arreglarlo).
- **Curl en vivo: no hecho.** No hay servidor en el puerto 7070 (el 8080 es Adminer, no el backend) y no se arranca.
  Falta, tras reiniciarlo: sin sesión → 401, y con sesión y un curso inexistente → 404. El 404 necesita un token, así
  que lo hacen los estudiantes con una sesión suya.

## Progreso · Paso 15 — revisado (2026-12-13)

- Nuevos: `RemoveCourseReview.kt`, `ReviewRemoval.kt` y seis ficheros de test. Tocados: `CourseOpinionGateway.kt`
  (`deleteRating` y `DeleteRatingOutcome`), `HttpCourseOpinionGateway.kt`, `FakeCourseOpinionGateway.kt`,
  `ReviewFailureMapping.kt` y `ReviewDraft.kt`. `deleteOpinion` y `SubmitCourseReview` no se han tocado.
- `deleteRating` copia `deleteOpinion` sobre `ratings/me` (cualquier 2xx → `Deleted`; 400, 403 y 5xx → `ServerFailure`).
- El orden de las llamadas se prueba con un `Recorder` compartido entre las lambdas de la falsa, como en
  `SubmitCourseReviewTest`; la falsa solo suma su propio registro `deleteRatingRequests`.
- `NOT_ENROLLED` no sale de ninguna combinación de desenlaces: lo fija un test que las recorre todas.
- El `copy` privado de `ReviewDraft` ahora también recibe `initialOpinion`; no cambia el comportamiento anterior.
- **Tests:** `./gradlew -q :sharedLogic:testAndroidHostTest` en verde, 1813 tests y 0 fallos (47 nuevos), sin avisos.
  `:app:compileDebugUnitTestKotlin` compila: los dobles de `app/src/test` delegan con `by fake`. `app/` sin tocar.

## Progreso · Paso 16 — revisado (2026-12-13)

- **Nuevos:** `ReviewRemoveButton.kt`, `ReviewRemoveDialog.kt`, `CourseReviewSheetRemovalPreviews.kt` y
  `CourseReviewSheetViewModelRemovalTest.kt`. **Tocados:** `strings.xml` (es/en), `ReviewSheetTexts.kt`,
  `CourseReviewSheetState.kt`, `CourseReviewSheetViewModel.kt`, `CourseReviewSheetActions.kt`, `CourseReviewSheet.kt`,
  `CourseDetailDestination.kt`, `ReviewSheetTextsTest.kt`, `ReviewSheetTestSupport.kt` (ahora tiene `Harness`,
  `SyncCounter` y `ratingDeletes`, sacados del test de publicar) y `CourseReviewSheetPreviews.kt` (`SheetPreview`,
  `COURSE_TITLE` y `SAMPLE_TEXT` pasan de `private` a `internal` para reutilizarlos). `sharedLogic`, Gradle y el tema, sin tocar.
- **Diseño (sin maqueta, decidido con los estudiantes):** el botón no cabe en la fila de Cancelar/Publicar, así que va
  en una línea propia alineada al inicio, encima de esa fila. `TextButton` en `error`, 48 dp, con indicador en `error`
  y «Eliminando…» mientras elimina.
- **Estado:** `Open` gana `confirmingRemoval`, `removing`, `opinionRemoved` y `hasSavedOpinion` (derivado de
  `draft.initialOpinion`; lo usan el ViewModel y el diálogo, así hay una sola fuente). `onRemoveConfirm` exige que se
  haya pedido antes (`confirmingRemoval`). Eliminar nunca pide sincronizar el progreso (el servidor no comprueba la
  inscripción al borrar).
- **Mensaje del diálogo:** con opinión guardada dice «nota y opinión»; sin ella (incluido el reintento tras un parcial)
  solo «nota». En inglés la opinión se llama *review* y la valoración completa *rating*, como el resto de la app
  («Delete rating», «Your review was deleted, but your rating wasn't.»).
- **Mejora futura:** sustituir `partial` y `opinionRemoved` (dos booleanos excluyentes) por un `enum PartialKind`;
  se dejó para no reescribir los tests del paso 10.
- **Correcciones tras la primera revisión (2026-12-13):**
  - Mientras se eliminaba salen dos indicadores y TalkBack decía «Publicando…»: `ReviewSheetButtons` pintaba el suyo con
    `sending`. Ahora `Open.publishing` (`sending && !removing`) decide el de Publicar; al eliminar, Publicar sigue
    deshabilitado con su texto y el único indicador es el de «Eliminar valoración» («Eliminando…»).
  - El texto del botón quedaba 12 dp dentro del borde del campo: `contentPadding = PaddingValues(start = 0.dp, end = 12.dp)`.
  - Diálogo visto en el emulador, en claro y en oscuro (con y sin `cmd uimode night`): título, mensaje y botones se leen
    bien, «Eliminar» en `error`, y el diálogo sobrevive también al cambio de tema. Eliminar con la versión corregida
    funciona (cuenta `qa-16b`, borrada después: 204; login 401; media del curso `b436d4a9-…` en `null` con 0 votos).
- **Tests:** `./gradlew -q :app:testDebugUnitTest :app:compileDebugKotlin :app:compileDebugAndroidTestKotlin` en verde, sin
  avisos: 906 tests en `app`, 0 fallos (56 nuevos: 47 del ViewModel de eliminar y 9 de textos). Tests de interfaz de la
  hoja en el emulador (`CourseReviewSheetTest`): 23 en verde, 5 nuevos (botón oculto en la primera valoración, visible con
  nota, deshabilitado al publicar, un solo indicador al eliminar y ninguno de eliminar al publicar).
- **Emulador (cuenta `qa-16`, borrada después):** primera valoración → sin botón; valorar y opinar → «Editar» →
  botón visible; diálogo con el mensaje de nota y opinión; el diálogo sobrevive al giro; Cancelar no borra nada
  (el servidor sigue con nota y opinión); Eliminar → la tarjeta vuelve a «Valora este curso», «Opiniones (0)» y la
  opinión desaparece de la lista; sin opinión → mensaje «Se borrará tu nota» y borrado correcto. Cuenta borrada por
  la API (204), login y token dan 401, y la media del curso `b436d4a9-…` sigue en `null` con 0 votos. Sin comprobar
  en el emulador: el parcial, el fallo de red y el 401 al eliminar (solo con tests).

## Pendiente

- **Paso 16:** en el emulador, volver a entrar con vuestra cuenta `moha`: tuve que cerrar su sesión para probar y se
  queda en la pantalla de bienvenida. La app aparece ahora en inglés (probablemente porque los tests de
  interfaz reinstalan la app y se pierde el ajuste de idioma; no lo he comprobado): cambiarlo en Ajustes. Las previews de `CourseReviewSheetRemovalPreviews.kt` se ven en
  Studio generando antes una de `CourseReviewSheetPreviews.kt` (caché del visor).
- D1 en el backend: hecho (pasos 12 y 13, revisados el 2026-12-12).
- TalkBack real sin comprobar en la hoja «Valora el curso»: oír el campo (vacío debería decir «Tu opinión»; con
  texto, el texto), las estrellas y el contador. La semántica está comprobada con tests y con `uiautomator`.
  También ver en español el «4,5» de la cabecera. El placeholder visible «Tu opinión» se queda: es el nombre accesible
  del campo vacío (decisión de los estudiantes, 2026-12-12).
- `DELETE ratings/me`: hecho (pasos 14 a 16, revisados el 2026-12-12 y el 2026-12-13; opción A: borra nota y opinión).
- **Datos de prueba que quedan en la base de desarrollo:** el usuario `qa-autor` (`qa-autor@qa.test`) y el curso
  «QA Opiniones» (`afcd4278-…`), que no se pueden borrar por la API porque un autor no se puede borrar (decisión de
  los estudiantes: se quedan, sin SQL). Borrados: `qa-0`, `qa-401`, `qa-1`, `qa-2`, `qa-3` y `qa-lector`; la media de
  «Introducción a los grafos» de `moha` vuelve a estar sin valoraciones.
- **Otra valoración en la base, que no es de las pruebas de este trabajo:** la de la cuenta «Otra Cuenta» (3 estrellas,
  `half_stars` = 6) en el curso `2c57fa5b-…`, del 2026-11-24 (anterior a este trabajo). Es la única fila de
  `course_ratings` además de las de arriba ya borradas. Se queda; si los estudiantes la quieren fuera, que decidan
  ellos cómo (hoy solo borrando la cuenta).
- **Progreso · Paso 17 — revisado (2026-12-13).** `PartialKind { RATING_SAVED, OPINION_DELETED }` en `PartialKind.kt`; `Open.partial: PartialKind?` y `reviewBannerText(failure, partial)` exhaustivo. 142 tests, sin cambio de cantidad; Gradle (tests, `compileDebugKotlin`, `compileDebugAndroidTestKotlin`) en verde.
  Renombrados: `removal_banner_wins_over_the_publication_notice` → `the last partial replaces the previous one` (pasa al ViewModel) y `banner_without_the_removal_flag_is_the_same_as_before` → `the_same_failure_gives_a_different_notice_for_each_partial_kind` (snake_case, como el resto de ese fichero).

## Relevo

- **Funcionalidad cerrada (2026-12-13).** Pasos 1 a 17 revisados y aprobados. La app enseña la pestaña «Opiniones»
  (cabecera con la media, lista paginada, la propia opinión), deja valorar y opinar desde la hoja «Valora el curso»
  (con el 403 `NOT_ENROLLED` traducido) y, desde el paso 16, eliminar la propia valoración con confirmación: borra la
  opinión y la nota (`RemoveCourseReview`), avisa si solo se borró la opinión y refresca la pestaña una vez por acción.
  El backend exige inscripción para escribir (D1) y tiene `DELETE ratings/me`. El paso 17 (refactor) deja un solo
  `partial: PartialKind?` en la hoja, sin cambio de comportamiento.
- **Para los estudiantes (ver «Pendiente»):**
  - Emulador: volver a entrar con la cuenta `moha` y poner la app otra vez en español (los tests de interfaz la
    reinstalan).
  - Previews de `CourseReviewSheetRemovalPreviews.kt` en Studio: si salen con `IllegalAccessError` o con el aspecto
    antiguo, es la caché del visor; generar antes una de `CourseReviewSheetPreviews.kt` o reconstruir el proyecto. El
    diálogo no sale en las capturas de la herramienta de previews (se abre en otra ventana); se vio en el emulador.
  - Sin probar en el emulador, solo con tests: eliminar a medias, el fallo de red y el 401 al eliminar.
  - TalkBack real en la hoja «Valora el curso»; ver en español el «4,5» de la cabecera y el aviso de `NOT_ENROLLED`.
  - Curl en vivo de los pasos 12 y 14 tras reiniciar el servidor: `DELETE ratings/me` sin sesión → 401 y, con una
    sesión vuestra, sobre un curso inexistente → 404.
  - Datos que quedan en la base: `qa-autor`, «QA Opiniones» y la valoración anterior de «Otra Cuenta».
- **Acuerdos de proceso:** los commits los hacen los estudiantes. Los pasos 1 a 13 están en `dev/frontend-course-opinions` y en `develop`;
  los pasos 14 a 17 solo en `develop` (local, sin subir). El cambio de `AGENTS.md` no es de este trabajo: dejarlo fuera del commit.
