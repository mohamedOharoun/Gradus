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
  ven el resumen y la lista, sin la tarjeta «¿Qué te está pareciendo el curso?». El backend **no** exige
  inscripción: se comprueba solo en la app (la inscripción llega al servidor con retraso y exigirla daría
  403 a recién inscritos). Ver «Pendiente».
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

- Quitar la propia nota (no hay `DELETE ratings/me`).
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
- [ ] **7. ViewModel de la pestaña** (`app`). Sonnet · esfuerzo alto.
  - `CourseOpinionsViewModel` y su estado: carga inicial, cambio de orden (vuelve a la página 0), páginas
    sin duplicar peticiones, mi valoración y permisos (D1), reintento, refresco tras publicar.
  - Tests de JVM del ViewModel con el gateway falso.
- [ ] **8. Pestañas y contenido** (`app/ui/screens/detail/`). Sonnet · esfuerzo medio.
  📎 `Opiniones-inscrito.png` (y `course-already-inscripted.png` como referencia de «Sobre el curso»).
  - Pestañas «Sobre el curso» / «Opiniones (N)»; tarjeta de valorar o «Tu valoración» (D5); desplegable de
    orden (D6); estados de D7; previews claro/oscuro de cada estado.
- [ ] **9. Hoja «Valora el curso»** (`app`). Sonnet · esfuerzo alto. 📎 `hoja-para-valorar.png`.
  - `ModalBottomSheet`: estrellas pulsables de 48 dp con etiqueta, campo con contador y recorte (D8),
    Cancelar / Publicar, estado enviando, errores (campo, 403, sin red, parcial).
  - Al tocar una estrella de la tarjeta, la hoja se abre con esa nota preseleccionada.
- [ ] **10. Cierre.** Sonnet · esfuerzo bajo.
  - Prueba completa en el emulador contra el backend (inscrito, no inscrito, autor, sin opiniones, sin red);
    batería completa de tests; Relevo y «Pendiente» al día.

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

## Pendiente

- Backend: decidir si `PUT ratings/me` y `PUT opinions/me` deben exigir inscripción (D1). Si se hace, la app
  tendría que mapear el nuevo 403 y esperar a que la inscripción esté sincronizada.

## Relevo

- **Estado:** pasos 1 a 6 revisados y aprobados el 2026-12-12. `./gradlew :sharedLogic:testAndroidHostTest`
  y `./gradlew :app:testDebugUnitTest` en verde (`OpinionTextsTest`, 19 tests). El paso 6 dejó en
  `app/ui/components/` los componentes de solo lectura (`StarRow`, `RatingHistogram`, `RatingSummaryHeader`,
  `OpinionItem`, `InitialsAvatar`) y `OpinionTexts`. **Su revisión visual está pendiente** (ver «Progreso ·
  Paso 6»): las previews se capturan antes o durante la revisión del paso 8.
- **Toca:** paso 7, `CourseOpinionsViewModel` y su estado en `app/ui/screens/detail/`, junto a
  `CourseDetailViewModel`. Sonnet · esfuerzo alto. Sin interfaz nueva: solo el ViewModel, el estado y los
  tests de JVM con `FakeCourseOpinionGateway`. Para el reloj de pruebas, seguir `SearchViewModelTest`
  (`StandardTestDispatcher` con `setMain`/`resetMain`).
- **Disponible para el ViewModel:**
  - `CourseOpinionGateway`: `opinions(courseId, sort, page)` → `OpinionsOutcome` (`Found(CourseOpinions(summary,
    page))` · `NotFound` · `Unreachable` · …); `myRating`/`myOpinion(session, courseId)`; las escrituras las
    ejecuta `SubmitCourseReview(gateway)` → `ReviewSubmission` (`Published` · `PartiallyPublished` · `Failed`).
  - `OpinionPage`: `items`, `page`, `size`, `total` y `hasMore`; `OpinionPage.DEFAULT_SIZE` = 20 (D6).
  - `ReviewEligibility.of(sessionUserId, enrolled, authorId)` con `canReview` (D1);
    `EnrollmentStore.enrolled(courseId)`: `Flow<Boolean>` que emite el valor actual y cada cambio. **Sin sesión
    emite `false` y termina.**
  - Para el estado que pintarán los componentes: `VisibleAverage.of`, `RatingBars.fractions`, `RelativeAge.between`
    y `ReviewDraft` (pasos 7 y 9).
  - Falsa: lambdas por llamada, registro de peticiones (`OpinionsRequest`, público) y escrituras registradas
    también cuando fallan.
- **Riesgos:**
  - **Peticiones duplicadas al paginar:** «llegar al final» se dispara varias veces seguidas. Con una página en
    vuelo no se pide otra, y con `hasMore == false` no se pide nada. El test cuenta las peticiones en el registro
    de la falsa.
  - **Cambio de orden con una página en vuelo:** el cambio cancela la carga anterior (o descarta su respuesta) y
    vuelve a la página 0. Una respuesta tardía del orden viejo no debe mezclarse con la lista nueva. Probarlo con
    `StandardTestDispatcher`, haciendo que la respuesta vieja llegue después de la nueva.
  - **Permisos con el Flow de `EnrollmentStore`:** escucharlo en `viewModelScope` y recalcular
    `ReviewEligibility` con cada emisión (inscribirse o darse de baja desde la misma pantalla). Que el Flow
    termine sin sesión no es un error. `myRating`/`myOpinion` solo se piden si hay sesión. Si `canReview` pasa de
    `false` a `true`, hay que pedirlas sin duplicarlas.
  - **Cancelación:** no atrapar `Exception` ni `Throwable` (se tragaría la `CancellationException`), igual que en
    el paso 3.
  - **Hora:** `RelativeAge` necesita un «ahora». Inyectar un reloj (`Clock`), no llamar a `Clock.System`
    dentro, para que los tests sean deterministas. Proponer si la antigüedad se calcula en el estado o al pintar.
  - **Contadores (D4):** el número de la pestaña usa el `total` de la página; la cabecera usa el `count` del
    resumen. No confundirlos.
  - **Refresco tras publicar:** con `Published` o `PartiallyPublished` se recargan el resumen, la página 0 (con
    el orden actual) y mi valoración. `PartiallyPublished` también refresca, porque la nota sí se guardó.
- **Qué mirar en la revisión del paso 7:** un test por comportamiento (carga inicial con éxito, sin red y
  `NotFound`; reintento; cambio de orden que vuelve a la página 0 y descarta la respuesta tardía; ninguna
  petición duplicada al paginar ni más allá de `hasMore`; permisos para sin sesión, autor, no inscrito e
  inscrito; cambio de permisos al emitir el Flow; mi valoración; refresco tras publicar y tras publicación
  parcial). Además: estado inmutable, sin `catch (e: Exception)`, reloj inyectado, factoría del ViewModel
  como la de `CourseDetailViewModel`, ficheros pequeños (estado y ViewModel separados) y ningún cálculo de
  dominio que debería estar en `sharedLogic`.
- **Acuerdos de proceso:** cada implementador propone primero (ficheros, forma, tests) y espera el OK; la
  casilla la marca el revisor; los commits los hacen los estudiantes; no se añaden dependencias sin preguntar;
  la base de desarrollo no se toca sin permiso. En los tests de `app` se aceptan comas en los nombres (en
  `sharedLogic`, no). El cambio de `AGENTS.md` (textos en `strings.xml`) no es de este trabajo: dejarlo fuera
  de los commits de los pasos.
