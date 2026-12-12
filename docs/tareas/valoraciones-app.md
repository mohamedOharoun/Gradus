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
- [ ] **2. Lógica de pintado y permisos** (`sharedLogic`). Sonnet · esfuerzo medio.
  - Relleno de 5 estrellas (llena, media, vacía) para una nota o media (la media se redondea al 0,5 más
    cercano para pintar); media a un decimal para el número grande (4,333 → 4,3; `null` → sin número).
  - Fracción de cada barra del histograma (0 si `count` es 0).
  - Antigüedad relativa entre dos `Instant`: hoy, días, semanas, meses, años (tipo suma con el número).
  - Etiqueta de la nota entera (1–5 → enum para Muy malo…Excelente).
  - `ReviewEligibility` (D1): sin sesión, no inscrito, autor → no puede; inscrito y no autor → puede.
  - Tests mínimos: cada caso anterior, incluidos límites (0,25 → media o vacía según la regla, 6 días vs
    1 semana, fechas futuras por reloj desajustado → «hoy»).
- [ ] **3. Puerto y lecturas** (`course/opinion/` + `course/opinion/http/`). Sonnet · esfuerzo alto.
  - `CourseOpinionGateway` con desenlaces sellados (sin excepciones, como `CourseGateway`).
  - Lecturas: `opinions(courseId, sort, page, size)` → resumen + página; `myRating(courseId)`;
    `myOpinion(courseId)` (con los tres campos a `null` = sin opinión).
  - DTOs, conversores, `HttpCourseOpinionGateway`, `FakeCourseOpinionGateway`, factoría `CourseOpinionGateways`.
  - Tests con MockEngine: ruta y parámetros, cabecera `Authorization` en las de sesión, `average` `null`,
    `stars` `null`, 404, 401, sin red, cuerpo ilegible.
- [ ] **4. Escrituras y códigos de error** (`sharedLogic`). Sonnet · esfuerzo alto.
  - `rate(courseId, StarRating)`, `saveOpinion(courseId, OpinionText)`, `deleteOpinion(courseId)`.
  - `ApiErrorCode`: `INVALID_RATING`, `CANNOT_RATE_OWN_COURSE`, `INVALID_OPINION`, `CANNOT_OPINE_OWN_COURSE`,
    en el mismo orden que `ErrorCode.java`.
  - Desenlaces: guardado (con el resumen nuevo en `rate`), 400 con campo, 403 autor, 404, 401, sin red, fallo.
  - Tests con MockEngine: cuerpo JSON enviado, 200/204 y cada error de la tabla.
- [ ] **5. Caso de uso de publicar y borrador de la hoja** (`sharedLogic`). Opus · esfuerzo medio.
  - `ReviewDraft`: valores iniciales (mi nota y mi opinión), estrellas y texto actuales, `canPublish`,
    qué ha cambiado.
  - `SubmitCourseReview` (D3): secuencia de llamadas, nada si no hay cambios, fallo parcial (nota guardada,
    opinión no), errores de campo para la hoja.
  - Tests con el gateway falso: cada rama de D3, orden de las llamadas, fallo en la primera (no se hace la
    segunda), fallo en la segunda (parcial), 403 y 401.
- [ ] **6. Componentes** (`app/ui/components/`). Sonnet · esfuerzo medio. 📎 `Opiniones-inscrito.png`.
  - Fila de estrellas de solo lectura (medias), histograma 5→1, cabecera del resumen, elemento de opinión
    (iniciales, nombre, estrellas, «hace…», texto).
  - Previews claro y oscuro; `contentDescription` de las estrellas («4,5 de 5 estrellas»).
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

## Pendiente

- Backend: decidir si `PUT ratings/me` y `PUT opinions/me` deben exigir inscripción (D1). Si se hace, la app
  tendría que mapear el nuevo 403 y esperar a que la inscripción esté sincronizada.

## Relevo

- **Estado:** paso 1 revisado y aprobado el 2026-12-12 (73 tests en `course.opinion`, módulo en verde). Pasos
  2 a 10 sin empezar.
- **Toca:** paso 2 (lógica de pintado y permisos en `sharedLogic`). Se apoya en `StarRating.halves` (1..10) y
  `RatingSummary`; `kotlin.time.Instant` ya se usa sin `@OptIn`.
- **Riesgos:**
  - En `commonMain` no hay `String.format`, `Locale` ni `java.*`: la media a un decimal («4,3») debe
    calcularse con aritmética propia, y el separador decimal lo pondrá la capa de `app`.
  - Redondeos en los empates: 4,25 → ¿4,5 o 4,0? y 4,95 → ¿5,0? Decidir la regla, escribirla y probarla; evitar
    que `Double` falle por precisión (4,35 se guarda como 4,3499…).
  - Antigüedad: los límites (6 días vs 1 semana, 29/30 días vs 1 mes, 364/365 días vs 1 año) y las fechas
    futuras («hoy») necesitan test cada uno; el tipo suma lleva el número para los plurales.
  - Nombres de test sin comas en `sharedLogic` (iOS).
- **Qué mirar en la revisión del paso 2:** que cada regla de redondeo y cada límite de fecha tenga su propio
  test (también los empates); que ninguna cadena visible quede en `sharedLogic` (devuelve enums y tipos suma,
  no texto); que `ReviewEligibility` cubra sin sesión, no inscrito, autor e inscrito no autor, y el caso de
  autor que además esté inscrito; sin dependencias nuevas ni cambios en Gradle.
- **Acuerdos de proceso:** cada implementador propone primero (ficheros, forma, tests) y espera el OK; la
  casilla la marca el revisor; los commits los hacen los estudiantes; no se añaden dependencias sin preguntar;
  la base de desarrollo no se toca sin permiso.
