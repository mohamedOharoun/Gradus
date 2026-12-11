# Tarea — Opiniones de cursos y distribución de valoraciones (backend)

Rama: `dev/backend-course-opinions` (creada sobre `dev/course-ratings`). Proyecto: `backend/` (Maven,
Java 25, Javalin 7, PostgreSQL en Docker).
Referencia previa: [`backend/docs/tareas/valoraciones-cursos.md`](valoraciones-cursos.md) (Decisión G) y
[`docs/analisis-valoraciones-y-deuda.md`](../../../docs/analisis-valoraciones-y-deuda.md). Contrato para la
app: [`backend/docs/api-cursos.md`](../api-cursos.md).
Diseño: capturas de Figma de la pestaña **Opiniones (18)** (media + histograma `5..1` + selector de orden
«Más recientes» + lista paginada) y del *bottom sheet* **Valora el curso** (campo «Tu opinión (opcional)»,
límite 500 caracteres).

## Objetivo

Que un usuario con sesión pueda publicar, editar, consultar y borrar su **opinión de texto** sobre un curso
(1 a 500 caracteres), y que cualquier persona pueda consultar el **listado paginado y ordenable de opiniones**
de un curso junto con el **resumen y la distribución de valoraciones por estrellas (`5..1`)**. Así la app
Android podrá implementar el diseño completo de Figma de una sola vez.

## Punto de partida (lo que ya existe)

- Backend de valoraciones terminado en `dev/course-ratings`: **1.120** tests en verde (`mvn test`).
- Migraciones hasta `backend/db/init/007_create_course_ratings.sql` (`008_create_course_opinions.sql` será la
  siguiente).
- `domain/rating/RatingScore` (`halfStars` 1..10) y `RatingSummary` (`count`, `halfStarSum`, `average()`).
- `application/rating/RatingRepository` (`save`, `find`, `summaryOf`, `summariesOf`) y
  `CourseRepository.findAuthorId(UUID)`.
- `web/RequestBody.read(ctx, Class)` y `web/ExceptionHandlers.malformedBody(ctx)` para rechazar cuerpos
  literales `null` con `400 MALFORMED_BODY` en lugar de `500`.
- `web/RequireSession.around(...)` y `web/course/PathIds` (UUID no válido → `404`).

## Decisiones aprobadas (2026-12-11)

**O1. Modelo y tabla `course_opinions` (Decisión G).**

- Tabla independiente `course_opinions` (`008_create_course_opinions.sql`), clave primaria `(course_id, user_id)`
  con `ON DELETE CASCADE` hacia `courses(id)` y `users(id)`.
- Columnas: `comment TEXT NOT NULL`, `created_at TIMESTAMPTZ NOT NULL`, `updated_at TIMESTAMPTZ NOT NULL`.
- Reglas del texto (`OpinionComment`): se recortan espacios en los extremos (`strip()`). Debe tener entre
  **1 y 500 caracteres** (ni vacío ni solo espacios). En la base se protege con
  `CHECK (char_length(comment) BETWEEN 1 AND 500 AND btrim(comment) <> '')`.
- Editar una opinión sustituye `comment` y actualiza `updated_at`, **conservando el `created_at` original**.
- El autor no puede opinar sobre su propio curso: `403` con código `CANNOT_OPINE_OWN_COURSE` en el campo `id`.
- Comentario ausente, vacío o mayor de 500 caracteres: `400` con código `INVALID_OPINION` en el campo `comment`.

**O2. Endpoints de la opinión propia (sesión obligatoria).**

- Se mantienen intactos `GET /api/courses/{id}/ratings/me` y `PUT /api/courses/{id}/ratings/me`.
- Se añaden los endpoints simétricos para opiniones:
  - `GET /api/courses/{id}/opinions/me` → `200 { "comment": "…", "createdAt": "…", "updatedAt": "…" }` o
    `200 { "comment": null, "createdAt": null, "updatedAt": null }` si el usuario (o el autor) no ha opinado.
    *(Alternativa mínima si se prefiere: `{ "comment": "…" }` / `{ "comment": null }`; se concreta en Paso 4.)*
  - `PUT /api/courses/{id}/opinions/me` → cuerpo `{ "comment": "…" }`. Responde `200` con
    `{ "comment": "…", "createdAt": "…", "updatedAt": "…" }`.
  - `DELETE /api/courses/{id}/opinions/me` → borra la opinión propia si existe (permite vaciar el texto al
    editar manteniendo las estrellas en `course_ratings`). Idempotente: `204 No Content` si el curso existe
    (haya opinión previa o no).
- Orden de comprobaciones HTTP en `PUT` (igual que `RatingController`): sesión (`401`) → `{id}` UUID (`404`)
  → cuerpo JSON legible vía `RequestBody.read` (`400 MALFORMED_BODY`) → curso existe (`404`) → no es el autor
  (`403 CANNOT_OPINE_OWN_COURSE`) → comentario válido (`400 INVALID_OPINION`).

**O3. Listado público e histograma `5..1`.**

- `GET /api/courses/{id}/opinions?sort=recent&page=0&size=20` (pública, sin sesión).
- Respuesta `200`:
  ```json
  {
    "rating": {
      "average": 4.5,
      "count": 18,
      "distribution": { "1": 0, "2": 1, "3": 1, "4": 4, "5": 12 }
    },
    "items": [
      {
        "author": { "id": "…", "name": "Laura M." },
        "stars": 5.0,
        "comment": "Por fin entiendo Dijkstra…",
        "createdAt": "2026-11-28T10:00:00Z",
        "updatedAt": "2026-11-28T10:00:00Z"
      }
    ],
    "page": 0,
    "size": 20,
    "total": 12
  }
  ```
- `distribution` siempre incluye las cinco claves `"1"` a `"5"` (con `0` si no hay votos).
- **Agrupación de medias estrellas en 5 barras (`RatingDistribution`):** se mantiene la escala `0,5..5,0` de
  `course_ratings` y cada nota entra en su banda entera superior: `bucket = (half_stars + 1) / 2`
  (`0,5` y `1,0` → `1`; `1,5` y `2,0` → `2`; `2,5` y `3,0` → `3`; `3,5` y `4,0` → `4`; `4,5` y `5,0` → `5`).
  La suma de las 5 bandas coincide siempre con `rating.count`.
- `rating.average` sigue siendo la media exacta sin redondear (`null` explícito cuando `count == 0`).
- `total` es el total de **opiniones con texto** del curso (puede diferir de `rating.count`).
- No se añade `distribution` a `GET /api/courses` (búsqueda) ni a `GET /api/users/me/courses`.

**O4. Contenido del listado y ordenación (`sort`).**

- `items[]` lista **solo filas de `course_opinions`** (opiniones con texto), haciendo `LEFT JOIN course_ratings`
  por `(course_id, user_id)` para adjuntar `stars` (`Double?`, explícito como `null` si opinó sin valorar) y
  `JOIN users` para `author { id, name }`.
- Valores válidos de `sort` (exactos en minúsculas; ausente o en blanco equivale a `recent`):
  - `recent`: `o.updated_at DESC, o.user_id ASC`.
  - `highest`: `r.half_stars DESC NULLS LAST, o.updated_at DESC, o.user_id ASC`.
  - `lowest`: `r.half_stars ASC NULLS LAST, o.updated_at DESC, o.user_id ASC`.
- `page` desde `0` (defecto `0`); `size` de `1` a `100` (defecto `20`).
- Orden HTTP en `GET …/opinions`: `{id}` UUID (`404`) → parámetros `sort`, `page`, `size` (`400 INVALID_PARAMETER`,
  devolviendo todos los errores juntos en ese orden) → curso existe (`404 COURSE_NOT_FOUND`).

**O5. Opinar sin haber valorado con estrellas.**

- Permitido en el backend (tablas independientes, Decisión G): un usuario puede tener opinión sin fila en
  `course_ratings`, en cuyo caso su opinión aparece en `items[]` con `"stars": null` y no altera `rating`.

## Alcance

- **Deuda técnica acotada (bajo coste):**
  - **Paso 0:** arreglar el fallo de contrato `null` → 500 en `UserController` y `SessionController` usando
    `RequestBody.read` y `ExceptionHandlers.malformedBody` (II.1.1 de `analisis-valoraciones-y-deuda.md`).
  - **En el Paso 4:** extraer un helper común para `404 COURSE_NOT_FOUND` y reutilizarlo en los controladores
    de cursos, valoraciones, progreso y opiniones (II.1.2).
- **Opiniones y distribución:**
  - Dominio (`OpinionComment`, `OpinionSort`, `RatingDistribution`, nuevos códigos de error).
  - Aplicación (`OpinionRepository`, ampliación de `RatingRepository.distributionOf`, casos de uso de publicar,
    consultar propia, borrar propia y listar opiniones con histograma).
  - Persistencia (`008_create_course_opinions.sql`, `JdbcOpinionRepository`, `JdbcRatingRepository.distributionOf`).
  - Web (`OpinionController`, DTOs, rutas en `App`, `api-cursos.md` al día).
  - Tests JUnit (`mvn test`, TDD), prueba manual en PostgreSQL desechable, prueba con `curl` y peticiones Yaak.

## Fuera de alcance

- Moderación, denuncias, respuestas del autor o «útil / me gusta» en opiniones.
- Exigir inscripción o haber completado el curso para opinar (igual que en valoraciones, Decisión H).
- «Mejor valorados» en la búsqueda de cursos (II.1.5).
- Tests automáticos de integración JDBC / refactor de `App.main` (II.1.3) y manejador uniforme 413 (II.1.4).
- Cambios en `sharedLogic/` o `app/` (irán después, en `docs/tareas/valoraciones-app.md`).

## Tareas

Cada lista de tests es la **mínima** (TDD: rojo → verde → refactor). Punto de partida: **1.120** tests en verde.
**La casilla `[x]` la marca quien revisa**; quien implementa deja «pendiente de revisión» y añade su entrada en
«Progreso».

- [x] **0. Deuda técnica II.1.1 — Cuerpo `null` en usuarios y sesiones** *(bajo coste, severidad alta)*.
  - Sustituir `ctx.bodyAsClass(...)` por `RequestBody.read(ctx, ...)` + `ExceptionHandlers.malformedBody(ctx)`
    en `UserController` (`POST /api/users`, `PATCH /api/users/me`, `PUT /api/users/me/password`,
    `DELETE /api/users/me`) y `SessionController` (`POST /api/sessions`).
  - Tests: un test por cada uno de los 5 endpoints verificando que enviar el cuerpo literal `null` devuelve
    `400` con `MALFORMED_BODY` en el campo `body` (y nunca `500`).

- [x] **1. Dominio** (`domain/opinion/`, `domain/rating/` y `domain/validation/`).
  - `OpinionComment` (*value object*): `MAX_LENGTH = 500`; `OpinionComment.of(String)` recorta con `strip()` y
    devuelve `Result<OpinionComment>` (`null`, vacío, solo espacios o > 500 → `ErrorCode.INVALID_OPINION` en
    `comment`); constructor compacto valida invariantes.
  - `OpinionSort` (`RECENT`, `HIGHEST`, `LOWEST`): `OpinionSort.parse(String)` → `Result<OpinionSort>`
    (`null` o en blanco → `RECENT`; `"recent"`, `"highest"`, `"lowest"` exactos; otro valor →
    `ErrorCode.INVALID_PARAMETER` en `sort`).
  - `RatingDistribution` en `domain/rating/`: conteos `stars1..stars5` (`long`, invariantes `≥ 0`), `EMPTY`,
    `total()`, `countOf(int star)` y función pura `RatingDistribution.bucketFor(RatingScore)` (`(halfStars + 1) / 2`)
    + factoría desde lista/mapa de conteos.
  - `ErrorCode.INVALID_OPINION` y `ErrorCode.CANNOT_OPINE_OWN_COURSE` + `ErrorCodeTest` al día.
  - Tests: bordes de `OpinionComment` (1 char, 500 chars, 501 chars, vacío, espacios/saltos de línea, `null`,
    recorte `strip()` que hace válido un texto de 502 chars con espacios exteriores, constructor fuera de
    invariante); `OpinionSort` (los 3 valores, `null`, blanco, mayúsculas rechazadas `"Recent"`, valor inválido);
    `RatingDistribution` (mapeo de los 10 `halfStars` 1..10 a bandas 1..5, `EMPTY`, `total()`, invariantes
    negativas rechazadas).

- [x] **2. Aplicación** (`application/opinion/` y ampliación de `application/rating/`).
  - Ampliar `RatingRepository` con `RatingDistribution distributionOf(UUID courseId)` (en `InMemoryRatingRepository`
    y stub/implementación compilable en `JdbcRatingRepository`, probada en Paso 3).
  - Puerto `OpinionRepository` y modelos de lectura/escritura (`SavedOpinion`, `CourseOpinion`):
    - `save(courseId, userId, OpinionComment, Instant now)` → `SavedOpinion` (preserva `createdAt` al editar).
    - `find(courseId, userId)` → `Optional<SavedOpinion>`.
    - `delete(courseId, userId)`.
    - `list(courseId, OpinionSort, int page, int size)` → `Page<CourseOpinion>`.
  - Casos de uso con resultados sellados en `OpinionOutcome`:
    - `PublishOpinion`: `Published(SavedOpinion)` · `CourseNotFound` · `OwnCourse` · `Rejected(errors)`
      (orden: curso existe → no es autor → comentario válido; usa `Clock`).
    - `FindMyOpinion`: `Found(Optional<SavedOpinion>)` · `CourseNotFound`.
    - `DeleteMyOpinion`: `Deleted` · `CourseNotFound`.
    - `ListCourseOpinions`: `Listed(RatingSummary, RatingDistribution, Page<CourseOpinion>)` · `CourseNotFound` ·
      `InvalidQuery(errors)` (valida `sort`, `page`, `size` antes de consultar el curso; reutiliza validación
      de `page`/`size` coherente con búsqueda).
  - `InMemoryOpinionRepository` en tests (compartiendo notas con `InMemoryRatingRepository` para probar el
    `LEFT JOIN` y el orden `highest`/`lowest` con `NULLS LAST`).
  - Tests: publicar nueva opinión; editar sustituye texto, conserva `createdAt` y actualiza `updatedAt`
    (`AdjustableClock`); autor no puede opinar (`OwnCourse`) y precedencia con texto inválido; curso inexistente
    (`CourseNotFound`) y precedencia con texto inválido; `FindMyOpinion` (sin opinar, tras opinar, autor, curso
    inexistente); `DeleteMyOpinion` (borra opinión existente, idempotente si no había opinión, curso inexistente);
    `ListCourseOpinions` (curso sin opiniones ni votos, mezcla de opiniones con y sin nota, orden `recent`,
    `highest` y `lowest` con `NULLS LAST` y desempates, paginación y `total` distinto de `rating.count`,
    parámetros inválidos combinados `sort`+`page`+`size`, curso inexistente).

- [x] **3. Persistencia** (`backend/db/init/008_create_course_opinions.sql` y `infrastructure/persistence/`).
  - Migración `008_create_course_opinions.sql`: tabla `course_opinions` con `PRIMARY KEY (course_id, user_id)`,
    claves ajenas con `ON DELETE CASCADE`, `CHECK` de longitud 1..500 y `btrim(comment) <> ''`, e índice por
    `(course_id, updated_at DESC, user_id ASC)`.
  - `JdbcOpinionRepository`:
    - `save`: `INSERT … ON CONFLICT (course_id, user_id) DO UPDATE SET comment = EXCLUDED.comment, updated_at = EXCLUDED.updated_at RETURNING created_at, updated_at` (conserva `created_at`).
    - `find`, `delete` y `list` (`JOIN users`, `LEFT JOIN course_ratings`, `COUNT(*)` para `total`, las 3 cláusulas
      `ORDER BY` con `NULLS LAST` y desempates deterministas).
  - `JdbcRatingRepository.distributionOf(UUID)`: `SELECT (half_stars + 1) / 2 AS bucket, COUNT(*) FROM course_ratings WHERE course_id = ? GROUP BY bucket`.
  - Prueba manual en PostgreSQL **desechable** (`gradus-pg-scratch`, nunca tocar la base de desarrollo):
    `CHECK` rechaza vacío, solo espacios y 501 chars; *upsert* preserva `created_at` y actualiza `updated_at`;
    `ON DELETE CASCADE` al borrar usuario; `delete` idempotente; `list` en los 3 órdenes con usuarios con y sin
    estrellas + paginación; `distributionOf` con medias estrellas (`0.5`, `1.0`, `4.5`, `5.0`) y curso vacío;
    migración idempotente. Guardar salida en «Progreso» y destruir el contenedor al terminar.

- [x] **4. Web, helper `courseNotFound` y documentación** (`web/opinion/`, `web/course/`, `App`, `api-cursos.md`).
  - Extraer helper común para `404 COURSE_NOT_FOUND` (deuda II.1.2, p. ej. `CourseErrors.notFound(ctx, field)`)
    y aplicarlo en los controladores existentes sin cambiar contratos ni tests.
  - `OpinionController` y DTOs en `web/opinion/`:
    - `PUT /api/courses/{id}/opinions/me` (usa `RequestBody.read`; `401` → `404` UUID → `400` JSON/null → caso de uso).
    - `GET /api/courses/{id}/opinions/me` (`comment`, `createdAt`, `updatedAt` explícitos como `null` si no existe).
    - `DELETE /api/courses/{id}/opinions/me` (`204` o `404`).
    - `GET /api/courses/{id}/opinions` (pública; `distribution` siempre con `"1".."5"`, `average: null` explícito,
      `stars: null` explícito en opiniones sin valoración).
  - Registrar las 4 rutas en `App` (las `/me` con `requireSession.around`).
  - Actualizar `backend/docs/api-cursos.md` con las 4 rutas, ejemplos JSON, reglas y códigos `INVALID_OPINION`
    y `CANNOT_OPINE_OWN_COURSE`.
  - Tests: serialización JSON de todos los DTOs (incluidos campos `null` explícitos y las 5 claves del
    histograma), lectura de cuerpo válido/ausente/`null`/malformado, y tests de endpoints con servidor en memoria
    (`OpinionTestServer`) cubriendo todos los códigos (`200`, `204`, `400`, `401`, `403`, `404`), orden HTTP,
    `sort`, `page`, `size` y `Content-Type`.

- [x] **5. Cierre, prueba real con `curl` y Yaak.**
  - Carpeta nueva «Cursos · Opiniones» en `backend/yaak/workspace/` con peticiones para las 4 rutas y casos de
    error (`200`, `204`, `400`, `401`, `403`, `404`, ordenaciones).
  - Prueba real con `curl` contra servidor local + PostgreSQL desechable (flujo completo: publicar curso,
    valorar, opinar, editar, listar en los 3 órdenes comprobando histograma, borrar opinión verificando que la
    valoración sigue intacta) y limpieza del contenedor.
  - `mvn test` completo en verde y sin avisos nuevos; actualizar «Progreso», «Pendiente» y «Relevo».

## Progreso

- 2026-12-11: documento creado tras aprobar decisiones O1–O5 y acordar incluir los dos ajustes acotados de deuda
  técnica (Paso 0: II.1.1; Paso 4: II.1.2). Nada implementado aún.
- 2026-12-11: **Paso 0 aprobado.** `UserController` (4 endpoints) y `SessionController`
  (`POST /api/sessions`) leen el cuerpo con `RequestBody.read` y responden `400 MALFORMED_BODY` al `null` literal
  (antes `500`). Tests nuevos en `web/AccountBodyTest` con `web/AccountTestServer`: `null`, `null` con espacios,
  cuerpo vacío, JSON roto, `[]`, cuerpo válido tras un `null`, `401` antes de leer el cuerpo y que un `null` no
  registra ni borra cuentas. En rojo fallaban 10 casos (`null` → `500`); el resto ya pasaba. `FakePasswordHasher`
  y `hashOf` pasan a `public` para reutilizarlos desde `web`. `mvn clean test`: **1.155** en verde (1.120 + 35),
  sin avisos.
- 2026-12-11: **Paso 1 (Dominio) aprobado.** Nuevos `domain/opinion/OpinionComment`
  y `OpinionSort`, `domain/rating/RatingDistribution` y los códigos `INVALID_OPINION` y
  `CANNOT_OPINE_OWN_COURSE`. Detalles que no fijaba la tarea: la longitud se cuenta en *code points* (como
  `char_length`); el constructor de `OpinionComment` también aplica `strip()`, como `UserName`; `sort` no
  recorta espacios (`" recent "` se rechaza, a diferencia de `published`); la factoría
  `RatingDistribution.of(Map)` rellena con 0 las bandas que faltan y rechaza claves fuera de `1..5`.
  `mvn clean test`: **1.222** en verde (1.155 + 67), sin avisos.
- 2026-12-11: **Paso 2 (Aplicación) aprobado.** `RatingRepository.distributionOf` y el paquete
  `application/opinion/` (puerto `OpinionRepository`, modelos, `OpinionOutcome` y los casos de uso
  `PublishOpinion`, `FindMyOpinion`, `DeleteMyOpinion` y `ListCourseOpinions`), con `InMemoryOpinionRepository`
  en tests. Detalles que no fijaba la tarea:
  - La validación de `page`/`size` sale de `SearchCourses` a `application/course/PageParameters`, que usan la
    búsqueda y el listado (sin cambiar mensajes ni tests de búsqueda).
  - Enviar el mismo texto otra vez también actualiza `updatedAt`.
  - `JdbcRatingRepository.distributionOf` lanza `UnsupportedOperationException` hasta el Paso 3.
  - **A decidir en el Paso 3:** `summaryOf` y `distributionOf` son dos lecturas separadas; con votos
    simultáneos, la suma de las barras podría no coincidir un instante con `rating.count` (O3).

  `mvn clean test`: **1.301** en verde (1.222 + 79), sin avisos.
- 2026-12-11: **Paso 3 (Persistencia) aprobado.** Nueva migración
  `db/init/008_create_course_opinions.sql`; en `infrastructure/persistence/`, `JdbcOpinionRepository`,
  `OpinionRows`, `OpinionOrderSql` y `JdbcRatingRepository.distributionOf`; quitado el `import` sin usar de
  `CourseOpinion`. Aún no está conectado en `App` (Paso 4). Detalles:
  - `summaryOf` y `distributionOf` siguen separados (decidido): con votos simultáneos, la suma de las barras
    puede no coincidir un instante con `rating.count`.
  - Tests nuevos sin base de datos: `OpinionOrderSqlTest` (las 3 ordenaciones), `OpinionRowsTest` (con
    `FakeRow`; `half_stars` `NULL` → sin nota) y `JdbcOpinionRepositoryTest` (`page`/`size` inválidos no abren
    conexión). Primero en rojo (8 fallos con esqueletos) y después `mvn clean test`: **1.309** en verde
    (1.301 + 8), sin avisos.
  - **Cómo se probó:** contenedor `gradus-pg-scratch` (`postgres:18-alpine`, `127.0.0.1:55432`, datos en
    `tmpfs`), migraciones 001–008 con `psql` (la base de desarrollo no se tocó). El `CHECK`, con SQL; los
    repositorios Java, con un programa temporal sobre `target/classes` y el driver. Contenedor destruido al
    terminar (`docker ps -a` ya no lo lista).
    ```
    008 por segunda vez   → NOTICE: relation "course_opinions" already exists, skipping (y el índice igual)
    1. CHECK              vacío, solo espacios y 501 caracteres → violates "course_opinions_comment_length"
                          500 emojis y 1 carácter → INSERT 0 1
    2. upsert             createdAt intacto (…10:00:00.123456Z), updatedAt nuevo, una sola fila
    3. cascada            borrar usuario: sus opiniones 2 → 0; borrar curso: sus opiniones → 0
    4. delete             con opinión, repetido y sin opinión previa: sin error; la valoración sigue (7)
    5. list (6 opiniones; U1/U4 = 10, U2/U6 = 2, U3/U5 sin nota; además un voto sin opinión)
       recent             U3 U5 U2 U6 U4 U1
       highest            U4 U1 U2 U6 U3 U5
       lowest             U2 U6 U4 U1 U3 U5
       páginas de 4       4, 2 y 0 elementos; total = 6 en todas; encadenadas = el orden completo
    6. distributionOf     curso vacío → EMPTY; 0,5 1,0 4,5 5,0 → stars1=2, stars5=2 (suma = count = 4);
                          las 10 notas → 2 por barra, igual que bucketFor
    FALLOS: 0 (40 comprobaciones Java)
    ```
  - **A decidir en el Paso 4:**
    - Un comentario con el carácter `U+0000` pasa `OpinionComment`, pero PostgreSQL lo rechaza
      (`invalid byte sequence`): una vez conectado el endpoint sería un `500`. Conviene que el dominio lo
      rechace con `INVALID_OPINION`.
    - El `CHECK` usa `btrim`, que solo recorta espacios: un texto de solo saltos de línea lo pasaría en SQL
      directo (el dominio ya lo rechaza).
    - No hay índice por `user_id` (007 sí lo tiene para la cascada desde `users`); si se quiere, iría en una
      migración nueva si 008 ya se ha aplicado.
- 2026-12-11: **Paso 4 (Web, helper `courseNotFound` y documentación) aprobado.** Nuevo paquete
  `web/opinion/` (`OpinionController` y DTOs), las 4 rutas registradas en `App`, `web/course/CourseErrors` y
  `docs/api-cursos.md` al día. Detalles:
  - `OpinionComment` rechaza `U+0000` con `INVALID_OPINION` y un mensaje propio, también en el constructor.
  - `GET` y `PUT …/opinions/me` usan la forma de tres campos (O2), no la alternativa mínima.
  - `CourseErrors` lo usan los controladores de catálogo, publicación, valoraciones, progreso y opiniones, con
    los mismos cuerpos que antes. `SubmissionReplies` mantiene su respuesta propia (otro mensaje y es una función
    que no toca el `Context`).
  - Un `comment` numérico se convierte en texto (comportamiento por defecto de Jackson, como en el resto de la API).
  - TDD: primero en rojo (5 fallos en `OpinionCommentTest`; 63 entre fallos y errores en los tests web con
    esqueletos). `mvn clean test`: **1.391** en verde (1.309 + 82), sin avisos.
  - Comprobado además que `App` arranca con las rutas registradas, apuntando a un puerto de base de datos cerrado:
    `404`, `400` y `401` responden como deben. Los `200`/`204` contra PostgreSQL quedan para el Paso 5.
  - Siguen abiertos, sin cambios: `btrim` en el `CHECK` y el índice por `user_id` (Paso 3).
  - Sin comprobar: qué hace PostgreSQL con un *surrogate* suelto (`\ud800` en el JSON). Probarlo en el Paso 5.
- 2026-12-11: **Paso 5 (Cierre, `curl` y Yaak) aprobado.** Sin cambios en código Java.
  - **Yaak:** carpeta «Cursos · Opiniones» (`yaak.fl_Op1n10nsQ4.yaml`) con 29 peticiones para las 4 rutas
    (`200`, `204`, `400`, `401`, `403`, `404`, las 3 ordenaciones y paginación). Usa las cuentas y el curso de
    «Cursos · Publicación» y crea una tercera cuenta para tener dos opiniones. Las 29 se enviaron al servidor
    local con un script temporal que resuelve las plantillas de los YAML, y todas dieron el estado de su nombre.
    **No se han abierto en la aplicación Yaak.**
  - **Prueba real con `curl`:** `gradus-pg-scratch` (`postgres:18-alpine`, `127.0.0.1:55432`, `tmpfs`),
    migraciones 001–008 y `App` en el puerto 7799. **57 comprobaciones, 0 fallos:**
    - Curso vacío: `average: null`, `count: 0`, las 5 barras a 0, `items: []`, `total: 0`; `mine` con sus 3
      campos a `null`.
    - 5 valoraciones (4,5 · 1,5 · 5,0 · 3,0 · 0,5) y 4 opiniones (una sin nota): `average` 2,9, `count` 5,
      `total` 4, barras `1:1 2:1 3:1 4:0 5:2`.
    - Editar conserva `createdAt` y cambia `updatedAt`. `recent`, `highest` y `lowest` en el orden esperado, con
      la opinión sin nota al final en las dos últimas; páginas de 3 y una fuera de rango.
    - Borrar: `204` y `204` al repetir, `mine` vuelve a `null`; `ratings/me` y el histograma no cambian.
    - Errores: `401`, `403 CANNOT_OPINE_OWN_COURSE`, `400` (`INVALID_OPINION`, `MALFORMED_BODY`,
      `INVALID_PARAMETER`) y `404 COURSE_NOT_FOUND`. 500 emojis entran.
  - ***Surrogate* suelto: no da `500`**, así que no se ha tocado `OpinionComment`. Responde `200` y **guarda `?`**
    en su lugar (en la base, `a\ud800b` → bytes `61 3f 62`; igual con uno bajo o con la pareja invertida). El
    carácter se sustituye antes de llegar a la tabla, sin avisar. Los bytes UTF-8 de un *surrogate*
    (`ED A0 80`) se guardan como U+FFFD. Una pareja válida se guarda bien.
  - **Limpieza:** servidor detenido y `gradus-pg-scratch` destruido (`docker ps -a` ya no lo lista; puertos 7799
    y 55432 libres). La base de desarrollo no se tocó.
  - `mvn clean test`: **1.391** en verde, 0 fallos, sin avisos.

## Pendiente

- **A decidir:** rechazar con `INVALID_OPINION` un *surrogate* suelto, como `U+0000`, en lugar de guardar `?`.
- El `CHECK` usa `btrim`, que no recorta saltos de línea (el dominio sí los rechaza).
- `course_opinions` no tiene índice por `user_id`; si se quiere, en una migración nueva.
- Abrir la carpeta «Cursos · Opiniones» en la aplicación Yaak.

## Relevo

- **Estado:** pasos 0–5 revisados y aprobados (todas las casillas `[x]`). **1.391** tests
  en verde. Todo el trabajo de opiniones sigue **sin commit** en `dev/backend-course-opinions`.
- **Toca:** hacer los commits en `dev/backend-course-opinions` y pasar a la **app Android** (pestaña
  «Opiniones» y hoja «Valora el curso»), en `docs/tareas/valoraciones-app.md`, que aún no existe.
- **Para la app:** el contrato está en [`api-cursos.md`](../api-cursos.md). Códigos nuevos: `INVALID_OPINION` y
  `CANNOT_OPINE_OWN_COURSE`. El límite de 500 cuenta *code points*, no `String.length`: al recortar el campo no
  hay que partir un emoji por la mitad, porque el servidor guardaría `?`.
- **Acuerdos de proceso:** la casilla la marca quien revisa; los commits los hacen los estudiantes; la base de
  desarrollo no se toca sin permiso.
