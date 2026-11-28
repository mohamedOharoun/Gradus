# Tarea — Valoraciones de cursos (backend)

Rama: `dev/course-ratings` (creada sobre `dev/course-inscription-frontend` con los commits de
`dev/backend-course-ratings`). Proyecto: `backend/` (Maven, Java 25, Javalin 7, PostgreSQL en Docker).
Especificación: [`docs/especificacion.md`](../../../docs/especificacion.md) §8 y §9 (el anillo 2 incluye
«valoraciones»); [`backend/docs/especificacion-cursos-v1.md`](../especificacion-cursos-v1.md) §8 las dejó
fuera de la v1, así que esta tarea las añade. Contrato para la app: [`backend/docs/api-cursos.md`](../api-cursos.md).
Diseño: en el Figma, la tarjeta de un curso muestra «★ 4,7 (32)» (ver `docs/tareas/buscar-cursos.md`).

## Objetivo

Que un usuario con sesión pueda valorar un curso de 0,5 a 5 estrellas, en pasos de 0,5, y que el catálogo
muestre de cada curso la **media** (que puede tener cualquier decimal, por ejemplo 4,33) y el **número** de
valoraciones. Es la base de «Mejor valorados» y de las opiniones, que llegarán en otras ramas.

## Punto de partida (lo que ya existe)

Rutas desde `backend/src/main/java/es/ulpgc/pamn/dominio/backend/` (los tests, en la misma ruta bajo
`src/test/java/`):

- Sesión: `web/RequireSession.around(AuthenticatedHandler)` entrega al handler el usuario autenticado
  (`AuthenticationResult.Authenticated`); sin token válido responde 401 `UNAUTHENTICATED`. Patrón de ruta
  «lo mío»: `GET /api/users/me`.
- Cursos: `application/course/CourseRepository` (puerto), `infrastructure/persistence/JdbcCourseRepository`,
  `CourseRows` (`SUMMARY_COLUMNS`, `FROM_LATEST`, alias `c`, `v`, `u`), `domain/course/CourseSummary`
  (metadatos sin contenido) y `web/course/CourseResponse` (los metadatos en JSON).
  `findLatest` carga también el contenido (hasta 2 MiB).
- Ids de la ruta: `web/course/PathIds` (delega en `web/CanonicalUuid.parse`; un `{id}` que no es UUID da 404).
- Validación: `domain/validation/Result`, `ValidationError` y `ErrorCode` (los códigos son contrato con la
  app: se añaden, no se renombran). Ejemplo de *value object* con *factory method*: `domain/TermsAcceptance.of`.
- Migraciones: `db/init/NNN_*.sql`, aplicadas en orden por `./gradus.sh db` (tabla `schema_migrations`).
  Tras integrar `dev/course-inscription-frontend`, las anteriores son hasta `006_create_enrollments.sql`, por
  lo que la de valoraciones es `007_create_course_ratings.sql`.
- También existe `GET /api/users/me/courses` (`application/course/ListMyCourses`, `web/course/MyCoursesController`
  y `web/course/CourseListResponse`), que devuelve metadatos con `CourseResponse`.
- Existe «Eliminar cuenta» (`DELETE /api/users/me`): `JdbcUserRepository.removeUnlessAuthor` borra de `users`
  y depende de `ON DELETE CASCADE` en las tablas dependientes (`sessions`, `submissions`, `enrollments` y
  `course_ratings`).
- Los cursos **no se borran** ni cambian de autor (no hay ruta para ello).
- Tests de repositorios y endpoints: no son automáticos (pendiente del CI/CD); el SQL se prueba a mano en un
  contenedor desechable y los endpoints con Yaak, como en `busqueda-autor-fecha.md`.

## Decisiones (aprobadas el 2026-11-24)

**A. Escala y representación.**

- De **0,5 a 5 estrellas en pasos de 0,5**. El 0 no existe, para no confundirlo con «sin valorar».
- En la base y en el dominio se guarda como **entero de medias estrellas, de 1 a 10** (4,5 ★ → 9). La regla
  «pasos de 0,5» pasa a ser «entero entre 1 y 10», que la base comprueba con un `CHECK`, y sumar enteros no
  tiene errores de coma flotante.
- La API habla en estrellas: `{ "stars": 4.5 }`. La conversión vive en el *value object* del dominio.
- Un valor fuera de la escala (`0`, `4.3`, `5.5`, `-1`, ausente) se rechaza con 400 y un código nuevo en el
  campo `stars` (nombre propuesto: `INVALID_RATING`).

**B. Una valoración por usuario y curso.** Clave primaria `(course_id, user_id)`. Valorar otra vez
**sustituye** la nota anterior con un *upsert* (`INSERT … ON CONFLICT (course_id, user_id) DO UPDATE`), que
es atómico: no hace falta `FOR UPDATE`. Se guarda el momento de la última valoración (`rated_at`).

**C. Por curso, no por versión.** Si fuera por versión, cada versión nueva dejaría el curso sin valoraciones.

**D. El autor no puede valorar su propio curso**: 403 con un código nuevo (nombre propuesto:
`CANNOT_RATE_OWN_COURSE`). Como los cursos no se borran ni cambian de autor, comprobar y después insertar
no tiene condición de carrera; la clave ajena sigue protegiendo frente a un curso inexistente.

**E. La media se calcula al leer, no se guarda.**

- `COUNT(*)` y `SUM(half_stars)` de las valoraciones del curso. En el dominio, un resumen con el número y la
  suma, y la media como función pura: suma / (2 × número).
- **Sin valoraciones no hay media**: `"average": null` y `"count": 0`. Nunca 0, que sería una nota.
- El backend **no redondea**: envía la media tal cual y la app decide cómo mostrarla («4,3»).
- Se descarta, de momento, guardar el número y la suma en `courses`: sería más rápido para ordenar, pero
  obliga a mantenerlos al día en cada transacción. Se puede añadir más adelante sin cambiar la API.

**F. API.**

| Método y ruta | Sesión | Respuestas |
|---|---|---|
| `PUT /api/courses/{id}/ratings/me` | sí | 200 · 400 · 401 · 403 · 404 |
| `GET /api/courses/{id}/ratings/me` | sí | 200 · 401 · 404 |

- `PUT` (y no `POST`) porque repetir la petición deja el mismo estado. Cuerpo: `{ "stars": 4.5 }`.
  Respuesta: `{ "stars": 4.5, "rating": { "average": 4.333333333333333, "count": 3 } }` (la media ya
  incluye la nota recién guardada).
- `GET`: `{ "stars": 4.5 }`, o `{ "stars": null }` si el usuario aún no ha valorado el curso. El 404 es solo
  para un curso que no existe (`COURSE_NOT_FOUND`), no para «no has valorado».
- Los **metadatos de un curso** (§4.4) ganan `"rating": { "average", "count" }`. Así lo llevan la búsqueda,
  «Mis cursos» (`GET /api/users/me/courses`), el 201 al publicar (siempre `null` y `0`) y los dos GET de un
  curso. Es la valoración del curso, también al pedir una versión antigua. Una sola forma de metadatos en toda
  la API.

**G. Opiniones: en una tabla aparte y en otra rama.** Una opinión podrá existir sin valoración. Por eso no
se mezclan: esta rama no añade ninguna columna de texto a las valoraciones, y la futura `course_opinions`
tendrá su propia clave `(course_id, user_id)`. Para mostrar «Ana ★ 4,5: "Muy claro"» bastará un
`LEFT JOIN` entre las dos tablas, y la media nunca contará opiniones sin nota.

**H. Requisito futuro: haber hecho el curso para valorarlo.** Desde el punto de vista de la valoración es
**trivial**: una comprobación más en el caso de uso de valorar, como la del autor, detrás de un puerto
(por ejemplo `hasCompleted(userId, courseId)`) y con un resultado nuevo (403). Lo que no es trivial es el
dato: hoy el backend no sabe quién ha descargado o terminado un curso (el progreso vive en la app). Al
activarlo habrá que decidir qué pasa con las valoraciones anteriores (se conservan o se borran).

**I. Capas y patrones (orientativo; el orquestador lo concreta).**

- Dominio: *value object* de la nota con *factory method* que devuelve `Result` (como `TermsAcceptance.of`)
  y el resumen (número, suma, media).
- Aplicación: caso de uso de valorar y de consultar la nota propia, puerto `RatingRepository` (patrón
  Repository: puerto y adaptador), resultados sellados (valorado, rechazado, curso inexistente, curso
  propio) y un repositorio en memoria para los tests.
- Infraestructura: `db/init/005_create_course_ratings.sql` y el repositorio JDBC.
- Web: controlador y DTOs; rutas en `App` (raíz de composición) envueltas con `requireSession.around`.

Borrador de la tabla (los nombres se pueden ajustar en su paso):

```sql
CREATE TABLE IF NOT EXISTS course_ratings (
    course_id  UUID        NOT NULL REFERENCES courses (id),
    user_id    UUID        NOT NULL REFERENCES users (id),
    half_stars SMALLINT    NOT NULL,
    rated_at   TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (course_id, user_id),
    CONSTRAINT course_ratings_half_stars_range CHECK (half_stars BETWEEN 1 AND 10)
);
```

## Alcance

- Valorar un curso y cambiar la nota (`PUT …/ratings/me`) y consultar la propia (`GET …/ratings/me`).
- `rating { average, count }` en los metadatos de todas las respuestas de cursos.
- Códigos de error nuevos (A y D).
- Tests JUnit (`mvn test`), SQL probado a mano en un PostgreSQL desechable y peticiones de Yaak.
- `api-cursos.md` (y la especificación de cursos, si cambia §4.4) al día.

## Fuera de alcance

- Opiniones (decisión G).
- Exigir haber hecho el curso (decisión H).
- Retirar una valoración (`DELETE`).
- «Mejor valorados» y el parámetro de orden en la búsqueda.
- Guardar la media o la suma en `courses` (decisión E).
- Medidas contra abusos (límites de peticiones, cuentas falsas).
- La app: mostrar y enviar valoraciones, y los códigos nuevos en `ApiErrorCode`.
- Tests automáticos de repositorios y endpoints (pendientes del CI/CD).

## Decisiones del orquestador (aprobadas el 2026-11-24)

**J. Leer `stars` del JSON.** El DTO lo declara como `Double` (ausente → `null`). `RatingScore.of(Double)` decide:
`null`, `0`, `-1`, `5.5` y `4.3` → `INVALID_RATING`. `4.50000000000000001` es 4,5 en `double` y se acepta
(inofensivo). `"4.5"` como texto lo convierte Jackson por defecto y se acepta, como en el resto de la API
(no hay mapper estricto en ningún sitio). `"abc"` → `MALFORMED_BODY` con el manejador existente. Lo que haga
Jackson en cada caso queda fijado con un test. Se descarta `BigDecimal`: exige configurar el mapper y las
medias estrellas ya son exactas en `double`.

**K. Códigos:** `INVALID_RATING` (400, campo `stars`) y `CANNOT_RATE_OWN_COURSE` (403).

**L. Existencia y autor sin cargar el contenido:** método nuevo en el puerto
`CourseRepository.findAuthorId(UUID) → Optional<UUID>` (`SELECT author_id FROM courses WHERE id = ?`).
Vacío = el curso no existe.

**M. El resumen en los metadatos, por composición:** `RatedCourse(CourseSummary, RatingSummary)`;
`CourseSummary` no cambia. La consulta de búsqueda **no se toca**: tras obtener la página, una segunda
consulta `… WHERE course_id = ANY(?) GROUP BY course_id` con sus ids. Paginación, total y
`CourseSearchSqlTest` quedan intactos. Coste: dos consultas por búsqueda; «Mejor valorados» (ordenar por
media) necesitará meter la agregación en la consulta o guardar los datos en `courses` (decisión E).

**N. Orden de las comprobaciones al valorar:** curso existe (404) → no es el autor (403) → nota válida (400),
como en `PublishCourseVersion`.

**O. Publicar v1 frente a publicar v2+ (aprobado el 2026-11-28):** `POST /api/courses` (curso nuevo, v1)
devuelve `RatingSummary.NONE` sin consultar `RatingRepository`. En cambio, `POST /api/courses/{id}/versions`
(versión nueva de un curso existente) consulta `ratings.summaryOf(courseId)` y devuelve la valoración real del
curso (coherente con la decisión C: las valoraciones son del curso, no de la versión). `Publication.Published`
lleva `RatedCourse` (o `CourseSummary` + `RatingSummary`).

## Tareas

Cada lista de tests es la **mínima**. Punto de partida: 579 tests en verde (2026-11-24).

Modelo y esfuerzo del chat implementador (el mínimo que mantiene la calidad):

| Paso | Modelo | Esfuerzo | Por qué |
|---|---|---|---|
| 1 | — | — | Ya hecho. |
| 2 | Sonnet 5.5 | medio | Casos de uso con un patrón ya existente; el riesgo es tocar un puerto con tres implementaciones. |
| 3 | Sonnet 5.5 | medio | SQL corto y prueba manual guiada por la lista del paso. |
| 4 | Sonnet 5.5 | alto | Contrato con la app y comportamiento de Jackson que hay que fijar con tests. |
| 5 | Opus 5.5 | alto | Cambia el contrato de todas las respuestas de cursos y toca la búsqueda. |
| 6 | Sonnet 5.5 | bajo | Ejecutar la batería y Yaak, y ordenar el documento. |

- [x] **1. Dominio** (paquete `domain/rating/`). Revisado el 2026-11-24.
  - `RatingScore` (*value object*): `halfStars` de 1 a 10 (el constructor lanza fuera de rango);
    `RatingScore.of(Double)` → `Result<RatingScore>` (*factory method*, como `TermsAcceptance.of`);
    `value()` en estrellas.
  - `RatingSummary(count, halfStarSum)`: `NONE`; invariantes `count ≥ 0` y `count ≤ sum ≤ 10·count`;
    `average()` → `OptionalDouble` = suma / (2 × número), vacío sin valoraciones.
  - `ErrorCode.INVALID_RATING` y `ErrorCodeTest` al día.
  - Tests: 0,5 y 5 se aceptan (bordes); 4,5 → 9 medias estrellas y `value()` 4,5; `0`, `-1`, `5.5`, `4.3` y
    `null` → `INVALID_RATING` en `stars`; constructor con 0 y con 11 lanza; (3, 26) → 4,333…; sin
    valoraciones no hay media; un test por invariante del resumen.
- [x] **2. Aplicación.** Revisado el 2026-11-24.
  - Puerto `RatingRepository`: `save(courseId, userId, RatingScore, ratedAt)` (*upsert*),
    `find(courseId, userId)` → `Optional<RatingScore>`, `summaryOf(courseId)` → `RatingSummary`.
  - `CourseRepository.findAuthorId` (decisión L) en el puerto, `InMemoryCourseRepository`, el falso de
    `PublishCourseVersionTest` y `JdbcCourseRepository` (va aquí porque si no no compila; su prueba manual,
    en el paso 3).
  - `RateCourse` → resultado sellado `Rated(RatingScore, RatingSummary)` · `CourseNotFound` · `OwnCourse` ·
    `Rejected(errores)`, con el orden de la decisión N y `Clock` para `ratedAt`.
  - `FindMyRating` → `Found(Optional<RatingScore>)` · `CourseNotFound`.
  - `InMemoryRatingRepository` en los tests.
  - Tests: el resumen devuelto incluye la nota recién guardada; valorar otra vez sustituye (el número no
    sube, la media cambia, `ratedAt` se actualiza: `AdjustableClock`); notas de usuarios distintos se suman;
    curso inexistente → `CourseNotFound`, propio → `OwnCourse`, nota inválida → `Rejected`, y en los tres no
    se guarda nada; precedencias (inexistente + nota inválida → `CourseNotFound`; propio + nota inválida →
    `OwnCourse`). `FindMyRating`: sin valorar → vacío; tras valorar → la nota; curso inexistente →
    `CourseNotFound`; el autor sobre su curso → vacío.
- [x] **3. Persistencia.** Revisado el 2026-11-24.
  - `db/init/005_create_course_ratings.sql` (borrador de arriba) y `JdbcRatingRepository`
    (`ON CONFLICT … DO UPDATE SET half_stars = EXCLUDED.half_stars, rated_at = EXCLUDED.rated_at`;
    resumen con `COUNT(*)` y `COALESCE(SUM(half_stars), 0)`).
  - Prueba a mano en un PostgreSQL **desechable** (nunca en la base de desarrollo sin permiso): el `CHECK`
    rechaza 0 y 11; el *upsert* sustituye; las claves ajenas rechazan curso o usuario inexistentes; curso sin
    valoraciones → (0, 0); `findAuthorId` con curso existente e inexistente. La salida, en «Progreso».
- [x] **4. Web.** Revisado el 2026-11-24 (con la corrección del cuerpo `null`).
  - Controlador, DTOs (`stars`, `rating { average, count }`), `ErrorCode.CANNOT_RATE_OWN_COURSE` y
    `ErrorCodeTest`, rutas en `App` con `requireSession.around`. Un `{id}` que no es UUID → 404 (`PathIds`).
  - Yaak: 200, 400, 401, 403, 404 e id no UUID, en `PUT` y `GET`.
  - `api-cursos.md`: sección de valoraciones.
  - Tests: forma JSON de cada respuesta; `"stars": null` y `"average": null` se escriben (no se omiten);
    lectura del cuerpo con `4.5`, ausente, `null`, `"4.5"`, `"abc"` y el texto JSON `4.50000000000000001`
    (decisión J; el test del paso 1 con ese literal solo lo documenta, porque el compilador de Java ya lo
    convierte en 4,5).
- [x] **5. `rating` en los metadatos** (aparte, revisión cuidadosa: cambia el contrato). Revisado el 2026-11-28
  (subpasos 5a, 5b y 5c):
  - **5a. Puerto y persistencia (`summariesOf`):** `RatingRepository.summariesOf(Collection<UUID>)` →
    `Map<UUID, RatingSummary>` (colección vacía devuelve `Map.of()` sin abrir conexión; todos los ids pedidos
    están en el mapa con `RatingSummary.NONE` si no tienen notas). `JdbcRatingRepository` con
    `WHERE course_id = ANY(?) GROUP BY course_id` (`connection.createArrayOf("uuid", ...)`). Tests en
    `InMemoryRatingRepository`, test con `NoConnectionDataSource` para colección vacía y prueba manual en
    PostgreSQL desechable.
  - **5b. Casos de uso (composición):** `RatedCourse(CourseSummary, RatingSummary)` y
    `RatedCourseVersion(CourseVersion, RatingSummary)` en `application/course/`. `SearchCourses` →
    `Page<RatedCourse>` (sin tocar `CourseRepository.search` ni `CourseSearchSql`; página vacía no consulta
    `summariesOf`), `ListMyCourses` → `List<RatedCourse>` (lista vacía no consulta), `FindCourse` →
    `Optional<RatedCourseVersion>` (`latest` y `version` llevan la valoración del curso), `PublishCourse` →
    `RatingSummary.NONE` sin depender de `RatingRepository`, `PublishCourseVersion` → `ratings.summaryOf(courseId)`.
  - **5c. Web, `App`, documentación y comprobación:** `CourseResponse` añade `RatingSummaryResponse rating` y
    elimina la fábrica de 1 parámetro para que el compilador señale las **6** rutas (`CourseVersionResponse`,
    `CoursePageResponse`, `CourseListResponse`, `PublishedCourseResponse`, `CourseCatalogController`,
    `MyCoursesController`, `CoursePublicationController`, `App`). Actualizar §4.4 en `api-cursos.md` y
    `especificacion-cursos-v1.md`, y probar con `curl` en servidor real sobre PostgreSQL desechable (búsqueda,
    detalle v1/v2, «Mis cursos» y publicar v1/v2).
- [x] **6. Cierre.** Revisado el 2026-11-28. Batería completa, Yaak completo, revisión final, «Pendiente» y
  «Relevo». Limpieza de esta tarea: `RatingEndpointsTest` pasa a usar `RatingTestServer`.

Reglas de cada paso: **tests primero** (en rojo, después en verde), `mvn test` en verde y sin avisos nuevos,
y una entrada en «Progreso». Cada comportamiento descrito aquí o en un comentario lleva su propio test,
aunque ya funcione. **La casilla `[x]` la marca quien revisa**; quien implementa deja «pendiente de
revisión».

## Progreso

- 2026-11-24: documento creado; decisiones A–I aprobadas en la discusión. Nada implementado.
- 2026-11-24: el orquestador resuelve las dudas (decisiones J–N, aprobadas) y detalla los pasos 1–6.
  `mvn test`: 579 tests en verde.
- 2026-11-24: **paso 1 (dominio) hecho y revisado.** `RatingScore` y `RatingSummary` en `domain/rating/`,
  `INVALID_RATING` en `ErrorCode`. 614 tests en verde (579 + 35), sin avisos; rojo comprobado antes.
  - **Nombre:** el *value object* se llama `RatingScore` y no `Stars` (decisión de los estudiantes):
    `Rating` se confundiría con el `rating { average, count }` del JSON y queda libre para la valoración
    completa (curso, usuario, nota y fecha). El campo del JSON sigue siendo `stars`.
  - `RatingSummary` usa `long` porque `COUNT` y `SUM` son `bigint` en PostgreSQL.
  - `of(Double)` también rechaza `NaN` y los infinitos, que sí pueden llegar desde JSON (`"NaN"` y `1e400`,
    ver paso 4).
  - Revisión: sin cambios pedidos. Nota menor: `everyHalfStepRoundTrips` calcula lo esperado con la misma
    fórmula que el código; lo que de verdad prueba es la ida y vuelta de `value()`.

- 2026-11-24: **paso 2 (aplicación) hecho y revisado.** `RatingRepository`, `RateCourse`, `FindMyRating` y sus
  resultados en `application/rating/`; `findAuthorId` en el puerto de cursos y sus tres implementaciones.
  654 tests en verde (614 + 40), sin avisos; rojo comprobado antes.
  - Los records de resultado viven en `RatingOutcome` (patrón de `Publication`): `CourseNotFound` implementa
    los dos resultados sellados, así que consultar no puede dar `OwnCourse` y el compilador lo sabe. `Found`
    lleva un `Optional` (decisión de los estudiantes).
  - `RateCourse` guarda y **después** lee el resumen, para que incluya la nota recién guardada.
  - `AdjustableClock` e `InMemoryCourseRepository` pasan a `public`: los tests de valoraciones están en otro
    paquete (`application/rating/`). Se descarta mover esos tests a `application/course/`, porque no
    coincidirían con el paquete de lo que prueban.
  - `JdbcCourseRepository.findAuthorId` está escrito pero **sin ejecutar** contra ninguna base: su prueba
    manual es del paso 3.
  - Revisión: `aCourseWithoutRatingsHasNoSummary` (en `RateCourseTest`) probaba el repositorio falso, no el
    caso de uso: eliminado. Que `summaryOf` da `NONE` sin valoraciones sigue cubierto de forma indirecta por
    `FindMyRatingTest.askingStoresNothingAndChangesNoSummary`.

- 2026-11-24: **paso 3 (persistencia) hecho y revisado.** `db/init/005_create_course_ratings.sql`
  (el borrador, con `IF NOT EXISTS` y comentarios al estilo de `004`) y `JdbcRatingRepository` en
  `infrastructure/persistence/`. No está conectado en `App` (paso 4). `mvn test`: **654** tests en verde, sin
  avisos (este paso no añade tests). Revisión: sin cambios pedidos; de acuerdo en no añadir tests unitarios,
  porque no hay lógica propia que probar sin base de datos.
  - **Cómo se probó:** contenedor `gradus-pg-scratch` (`postgres:18-alpine`, `127.0.0.1:55432`, sin volumen),
    migraciones 001–005 aplicadas con `psql` (no con `./gradus.sh db`, que apunta a la base de desarrollo, que no
    se tocó). El SQL, con `psql`; el Java, con `jshell` (`target/classes` y el driver) contra el puerto 55432.
    Contenedor borrado al terminar (`docker ps -a` ya no lo lista) y temporales de `/tmp` eliminados.
  - **`CHECK`, claves ajenas y migración repetida (SQL):**
    ```
    1a  half_stars = 0      → ERROR: violates check constraint "course_ratings_half_stars_range"
    1b  half_stars = 11     → ERROR: violates check constraint "course_ratings_half_stars_range"
    1c  half_stars = 1 y 10 → INSERT 0 1 (las dos)
    2a  curso inexistente   → ERROR: violates foreign key constraint "course_ratings_course_id_fkey"
    2b  usuario inexistente → ERROR: violates foreign key constraint "course_ratings_user_id_fkey"
    tras 1 y 2: count = 0 (no quedó ninguna fila)
    8   migración 005 otra vez → NOTICE: relation "course_ratings" already exists, skipping / CREATE TABLE
    ```
  - **Repositorios Java (salida real de `jshell`):**
    ```
    [5]  summaryOf curso sin valoraciones = RatingSummary[count=0, halfStarSum=0]
    [7a] find sin valorar                 = Optional.empty
    [7b] find tras save(9)                = Optional[RatingScore[halfStars=9]]
    [3a] summaryOf tras 1 nota            = RatingSummary[count=1, halfStarSum=9]
    [3b] find tras upsert(7)              = Optional[RatingScore[halfStars=7]]
    [3c] summaryOf tras upsert            = RatingSummary[count=1, halfStarSum=7]   (el número no sube)
    [4]  summaryOf con dos usuarios       = RatingSummary[count=2, halfStarSum=17] media=OptionalDouble[4.25]
    [4b] el otro curso sigue sin notas    = RatingSummary[count=0, halfStarSum=0]
    [6a] findAuthorId curso existente     = Optional[00000000-0000-0000-0000-0000000000a1]  (la autora)
    [6b] findAuthorId curso inexistente   = Optional.empty
    ```
    `rated_at` leído de la tabla tras el *upsert*: la nota de Bob pasó de 10:00 a `2026-11-24 11:30:00+00`
    (se actualiza la fecha además de la nota).
  - **Lo que no cuenta el diff:**
    - **Sin tests unitarios:** las consultas son constantes sin lógica, y la conversión de fila a dominio la
      hace el constructor de `RatingScore`, ya probado.
    - `save` usa `inTransaction` aunque sea una sola sentencia, para que el commit y el rollback sigan en
      `Transactions`; `find` y `summaryOf` usan `inSnapshot`.
    - `find` hidrata con `new RatingScore(int)`: una fila fuera de 1–10 (imposible por el `CHECK`) lanzaría
      `IllegalArgumentException` en vez de pasar en silencio.
    - No hay índice por `user_id`: la clave primaria `(course_id, user_id)` cubre `find` y `summaryOf`; solo
      haría falta para «mis valoraciones» (fuera de alcance).
    - La prueba de la migración repetida (comprobación 8) la añadí yo: no estaba en la lista mínima.
    - Con `jshell` no se probó concurrencia: la atomicidad del *upsert* es la garantía de `ON CONFLICT`, no algo
      medido aquí.

- 2026-11-24: **paso 4 (web) hecho — pendiente de revisión.** `RatingController` y los DTOs en `web/rating/`,
  `CANNOT_RATE_OWN_COURSE` en `ErrorCode`, las dos rutas en `App` y la sección de valoraciones en
  `api-cursos.md`. `mvn test`: **701** tests en verde (654 + 47), sin avisos; rojo comprobado antes (no
  compilaba) y repetido en los tres bloques de tests.
  - **Estado y cuerpo de cada resultado** (un `switch` sin `default` sobre `RateCourseResult` y sobre
    `FindMyRatingResult`): `Rated` → 200 `{stars, rating{average,count}}` · `Rejected` → 400 con los errores del
    dominio (`INVALID_RATING` en `stars`) · `OwnCourse` → 403 `CANNOT_RATE_OWN_COURSE` en el campo **`id`**
    (como `NOT_COURSE_AUTHOR`; la decisión K solo fijaba el código) · `CourseNotFound` → 404 en `id` · `Found` →
    200 `{stars}` o `{stars: null}`.
  - **Orden HTTP** (distinto del orden de decisión N, que es el del caso de uso): sesión (401) → `{id}` UUID
    (404, sin leer el cuerpo) → cuerpo legible (400 `MALFORMED_BODY`) → caso de uso. Consecuencia: un JSON roto
    sobre un curso inexistente o propio da **400**, no 404 ni 403, porque `bodyAsClass` va antes de llamar al caso
    de uso. Está fijado con un test y escrito en `api-cursos.md`.
  - **`ObjectMapper` (riesgo del Relevo):** el de Javalin 7.2.4 es `JavalinJackson.defaultMapper()`, un
    `new ObjectMapper()` al que solo se añaden módulos si están en el classpath (Kotlin, jsr310…), y no hay
    ninguno; `App` no toca `config.jsonMapper`. Por eso coincide con el de los tests de hoy. Aun así, los tests
    nuevos usan `new JavalinJackson()` (la clase del servidor), y un test fija «sin módulos registrados» para que
    avise si alguien añade uno. Contrastado con el servidor real (tabla de abajo): coincide en todo.
  - **Hallazgo:** el comentario de `RatingScore.isOnTheScale` dice que `NaN` e infinitos «no llegan desde JSON».
    Sí pueden: `"stars": "NaN"` llega como `NaN` y `1e400` como `Infinity`. El dominio los rechaza igual
    (`INVALID_RATING`), así que no hay fallo; quedan fijados en `RateCourseRequestTest`. El comentario sigue
    sin corregir (es del paso 1).
  - **Tests nuevos, todos en ficheros nuevos:** `RateCourseRequestTest` (17: los seis cuerpos de la decisión J, más
    `NaN`, `1e400`, campo desconocido, cuerpo vacío, raíz que no es objeto, array y booleano en `stars`, texto que
    no es JSON, mapper sin módulos), `RatingResponsesTest` (9: forma de cada cuerpo, `null` escrito y no omitido,
    `5.0`, media sin redondear, los dos errores nuevos) y `RatingEndpointsTest` (21). `ErrorCodeTest` (existente)
    incluye el código nuevo.
  - **`RatingEndpointsTest` es un patrón nuevo:** levanta un Javalin real en el puerto 0 (con
    `java.net.http.HttpClient`, sin dependencias nuevas ni base de datos) con casos de uso y `RequireSession` reales
    sobre repositorios en memoria. Cubre lo que ningún test cubría: el estado y el cuerpo de cada resultado y el
    orden de las comprobaciones HTTP. Las rutas se registran a mano en el test porque en `App` están dentro de
    `main`: **no prueba el cableado de `App`** (eso lo prueba la tabla de abajo). Apaga el banner de Javalin
    (`showJavalinBanner = false`) para no llenar la salida; los INFO de Jetty siguen saliendo.
  - **Cambios fuera de los ficheros nuevos** (todos mínimos): `PathIds` pasa a `public` (clase y `courseId`; `version`
    sigue de paquete) porque el controlador está en otro paquete; `InMemorySessionRepository`,
    `InMemoryUserRepository` e `InMemoryRatingRepository` pasan a `public` (solo la palabra), como en el paso 2.
  - **`RatingSummaryResponse(average, count)` está pensado para el paso 5:** el `rating` de los metadatos usará el
    mismo DTO. `api-cursos.md` **no** documenta aún `rating` en los metadatos (todavía no existe).
  - `courseNotFound` queda copiado en tres sitios (`CoursePublicationController`, `CourseCatalogController` y
    `RatingController`). No toqué los otros dos (no son de esta petición): candidato a refactor.
  - **No cubierto:** un cuerpo de más de 2 MiB da el 413 genérico de Javalin, no un `ErrorResponse` (pasa igual en
    `POST /api/users`); `DELETE` sobre la ruta (fuera de alcance); concurrencia (como en el paso 3, es la
    garantía de `ON CONFLICT`).
  - **Cómo se probó con Yaak — importante:** **no pude manejar Yaak** (es una aplicación gráfica). Escribí las
    peticiones en `backend/yaak/workspace/` (carpeta «Cursos · Valoraciones», prioridad 6, 17 peticiones, que
    reutilizan las cuentas, los tokens y el curso de «Cursos · Publicación») y lancé **las mismas peticiones con
    `curl`**; la salida de abajo es de `curl`, **no de Yaak**. Los YAML no se han abierto en Yaak: falta que los
    sincronicéis y los enviéis una vez (orden y requisitos, en la descripción de la carpeta).
  - **Entorno desechable (la base de desarrollo no se tocó):** contenedor `gradus-pg-scratch` (`postgres:18-alpine`,
    `127.0.0.1:55432`, sin volumen) con las migraciones 001–005 aplicadas con `psql`, y el servidor desde
    `target/classes` con `GRADUS_DB_PORT=55432` y `GRADUS_HTTP_PORT=7071`. Todo borrado al terminar (contenedor,
    proceso y `/tmp`); `gradus-postgres` (5432) quedó como estaba. Durante la sesión dejó de escuchar un proceso en
    el 7070 (el servidor de desarrollo, pid 37029): no fui yo, solo envié una señal al mío (el del 7071).
  - **Resultado de cada petición** (`curl`, servidor en el 7071; autora = dueña del curso, otra cuenta = lectora):
    ```
    1  GET  sin haber valorado (otra cuenta)   200 {"stars":null}
    2  PUT  {"stars": 4.5}                       200 {"stars":4.5,"rating":{"average":4.5,"count":1}}
    3  GET  tras valorar                         200 {"stars":4.5}
    4  PUT  {"stars": 3} (sustituye)             200 {"stars":3.0,"rating":{"average":3.0,"count":1}}
    5  GET  siendo la autora                     200 {"stars":null}
    6  PUT  {"stars": 4.3}                       400 INVALID_RATING en stars
    7  PUT  {}                                   400 INVALID_RATING en stars
    8  PUT  {"stars": "abc"}                     400 MALFORMED_BODY en body
    9  PUT  la autora valora su curso            403 CANNOT_RATE_OWN_COURSE en id
    10 PUT  UUID sin curso (…0ff)                404 COURSE_NOT_FOUND en id
    11 PUT  id "no-es-uuid"                      404 COURSE_NOT_FOUND en id
    12 PUT  sin token                            401 UNAUTHENTICATED
    13 PUT  token inventado                      401 UNAUTHENTICATED
    14 GET  UUID sin curso                       404 COURSE_NOT_FOUND en id
    15 GET  id "no-es-uuid"                      404 COURSE_NOT_FOUND en id
    16 GET  sin token                            401 UNAUTHENTICATED
    17 GET  token inventado                      401 UNAUTHENTICATED
    ```
    Cuerpos de la decisión J contra el servidor real (PUT de la otra cuenta): `"4.5"` → 200 (4,5) ·
    `4.50000000000000001` → 200 (4,5) · `null` → 400 · `0` → 400 · `5.5` → 400 · `-1` → 400 · `0.5` → 200 ·
    `5` → 200 (`5.0`) · `"NaN"` → 400 `INVALID_RATING` · `1e400` → 400 `INVALID_RATING` · campo desconocido →
    400 `MALFORMED_BODY` · cuerpo vacío → 400 `MALFORMED_BODY` · `4.5` suelto → 400 `MALFORMED_BODY`. Con dos
    lectoras (5 y 4): `{"stars":4.0,"rating":{"average":4.5,"count":2}}`, y la tabla guardó 10 y 8 medias
    estrellas con `rated_at` distinto.
- 2026-11-24: **revisión del paso 4: un cambio pedido.** 701 tests en verde y sin avisos; todo lo demás, aprobado.
  - **Fallo:** un cuerpo que es literalmente `null` da **500**. `JavalinJackson.fromJsonString("null", …)` lanza
    `NullPointerException: readValue(...) must not be null` (comprobado con `jshell`), no un `JacksonException`,
    así que no lo recoge `ExceptionHandlers.invalidJson`. Debe ser 400 `MALFORMED_BODY` en `body`, sin guardar
    nada, con su test. **No vale** un manejador global de `NullPointerException`: convertiría fallos del
    servidor en 400.
  - Lo mismo pasa en `POST /api/users` y `POST /api/sessions` (también usan `bodyAsClass`): no es de esta
    petición, queda en «Pendiente».
  - El «hallazgo» sobre `NaN` e infinitos era del documento, no del código: el comentario de
    `RatingScore.isOnTheScale` es correcto. Corregida la entrada del paso 1.
  - Falta que los estudiantes sincronicéis las 17 peticiones en Yaak y las enviéis una vez: la tabla de
    arriba es de `curl`.
- 2026-11-24: **corrección del paso 4 (cuerpo `null`) hecha — pendiente de revisión.** `PUT` con cuerpo `null` → 400
  `MALFORMED_BODY` en `body`. `mvn test`: **708** tests en verde (701 + 7), sin avisos; rojo comprobado antes (los
  tres tests del `null` daban 500, como en la revisión; los otros cuatro ya pasaban porque guardan el orden).
  - **Pieza reutilizable:** `web/RequestBody.read(ctx, Class)` → `Optional<T>` (vacío si el cuerpo es
    literalmente `null`) y `ExceptionHandlers.malformedBody(ctx)` (el 400 que ya daba `invalidJson`, extraído; este
    lo sigue usando). `RatingController` las usa; `UserController` y `SessionController` no se han tocado y
    podrán usarlas igual. La `NullPointerException` se recoge **solo alrededor de `bodyAsClass`**, no hay
    manejador global (el resto del controlador y del caso de uso siguen sin tragarse ninguna NPE).
  - **Desviación de la propuesta aprobada:** propuse un método privado en el controlador; lo subí a `RequestBody`
    pública porque el Relevo pedía una pieza reutilizable en los otros dos controladores.
  - **Tests:** `RatingNullBodyTest` (7, fichero nuevo y no `RatingEndpointsTest`, por la regla de ficheros nuevos):
    `null`, `null` con espacios y salto de línea, `null` sobre curso inexistente y sobre el propio (400, como
    cualquier JSON roto), `null` con id no UUID (404), sin token (401), no se guarda nada y un cuerpo válido
    después sigue dando 200. El montaje del servidor está en `RatingTestServer` (nuevo, reutilizable);
    **`RatingEndpointsTest` conserva su propia copia del montaje** (no lo toqué, está revisado): candidato a
    migrar a `RatingTestServer`.
  - `api-cursos.md` menciona el cuerpo `null` y lo distingue de `{"stars": null}` (objeto sin nota →
    `INVALID_RATING`).
  - **Yaak:** nueva petición «Valorar con el cuerpo null (400)» (18 en la carpeta; prioridad 7,5, entre la del
    `stars` no numérico y la del 403). Probada con `curl` en un contenedor desechable nuevo (la base de
    desarrollo no se tocó; contenedor, proceso y `/tmp` borrados después):
    ```
    PUT null                         400 MALFORMED_BODY en body
    PUT " null\n" (espacio y salto)   400 MALFORMED_BODY en body
    PUT null, curso inexistente      400 MALFORMED_BODY
    PUT null, siendo la autora       400 MALFORMED_BODY
    PUT null, id no UUID             404 COURSE_NOT_FOUND
    PUT null, sin token              401 UNAUTHENTICATED
    GET tras los null                200 {"stars":null}   (y la tabla sin filas)
    PUT {"stars": 4.5} después       200 {"stars":4.5,"rating":{"average":4.5,"count":1}}
    ```
    El `curl` se hizo **antes** de subir la lectura del cuerpo a `RequestBody` (mismo comportamiento: era mover
    el método); lo cubre `RatingNullBodyTest`, que corrió después con el servidor de Javalin real.
  - **Yaak no muestra las peticiones nuevas — sin resolver.** Comprobado: los 18 YAML se leen sin error, el `id`
    de cada uno coincide con su nombre de fichero y tienen exactamente las mismas claves que las 51 peticiones y
    las 5 carpetas anteriores. `yaak.log` muestra que Yaak vigila `backend/yaak/workspace` y que reacciona a los
    cambios (`Cancelling watch` → `Watching directory` a las 10:06:20, justo tras editar los ficheros), pero no
    registra ninguna sincronización de disco a la app (el único `Applying sync ops` del log, del 23-11, es
    `fs_create`, que es Yaak escribiendo ficheros). Hallé un defecto mío, corregido: puse `createdAt` y
    `updatedAt` a las 10:55 (una hora inventada, en el futuro) en lugar de la real (09:51). No sé si era la
    causa. No puedo ver la interfaz: si sigue sin aparecer, hay que comprobarlo a mano (abajo).
- 2026-11-24: **paso 4 revisado y aprobado.** 708 tests en verde, sin avisos. `RequestBody.read` recoge la
  `NullPointerException` solo alrededor de `bodyAsClass`, así que no oculta fallos del controlador ni del caso
  de uso; subirla a una pieza pública (en vez de un método privado) era lo que pedía el Relevo. Queda en manos
  de los estudiantes que Yaak muestre las 18 peticiones (el comportamiento ya está comprobado con `curl` contra
  el servidor real y con `RatingEndpointsTest`/`RatingNullBodyTest`).

- 2026-11-28: **integración sobre `dev/course-inscription-frontend` y paso puente.** Nueva rama
  `dev/course-ratings` creada desde `dev/course-inscription-frontend` con los 4 commits de valoraciones
  aplicados por `cherry-pick` (conflictos mecánicos resueltos en `ErrorCode`, `ErrorCodeTest`,
  `InMemoryCourseRepository`, `PathIds` delegando en `CanonicalUuid.parse`, y `App`).
  - Migración renombrada de `005_create_course_ratings.sql` a `007_create_course_ratings.sql` (005 y 006 ya
    eran `submissions` y `enrollments`).
  - Añadido `ON DELETE CASCADE` a `course_ratings.user_id` (coherente con `sessions`, `submissions` y
    `enrollments`, porque «Eliminar cuenta» ya existe) y el índice `course_ratings_user_id_idx (user_id)` para
    que el borrado en cascada no escanee toda la tabla (la clave primaria empieza por `course_id`).
  - Actualizada la referencia en el Javadoc de `JdbcRatingRepository` (`007_create_course_ratings.sql`) y la
    carpeta de Yaak (`yaak.fl_vR4kLm2QxN.yaml`: migración `007` y `sortPriority: 7.0`).
  - **Prueba en PostgreSQL desechable** (`gradus-pg-scratch`, `postgres:18-alpine`, `127.0.0.1:55432`,
    eliminado al terminar; base de desarrollo sin tocar):
    ```
    Migraciones 001..007          → aplicadas sin error
    Migración 007 repetida        → NOTICE already exists (tabla e índice), sin error
    before_delete (Bob 9, Carol 8) → cnt=2, sum=17
    DELETE Bob (DELETE_UNLESS_AUTHOR)   → DELETE 1 → after_bob_delete: cnt=1, sum=8
    DELETE Carol (DELETE_UNLESS_AUTHOR) → DELETE 1 → after_carol_delete: cnt=0, sum=0
    \di course_ratings_user_id_idx      → índice presente en course_ratings
    ```
  - `mvn test`: **1.097** tests en verde (0 fallos, 0 errores, sin avisos nuevos).

- 2026-11-28: **paso 5a (puerto y persistencia: `summariesOf`) hecho y revisado.** Añadido
  `Map<UUID, RatingSummary> summariesOf(Collection<UUID> courseIds)` a `RatingRepository`,
  `InMemoryRatingRepository` y `JdbcRatingRepository` (`WHERE course_id = ANY(?) GROUP BY course_id` con
  `connection.createArrayOf("uuid", ...)`).
  - Colección vacía devuelve `Map.of()` sin abrir conexión (fijado con `NoConnectionDataSource` en
    `JdbcEmptyInputTest`).
  - Todos los ids pedidos aparecen en el mapa devuelto (los cursos sin valoraciones con `RatingSummary.NONE`),
    se deduplican entradas repetidas y no se incluyen cursos no pedidos; el mapa devuelto es inmutable
    (`Map.copyOf`).
  - Tests nuevos (rojo comprobado antes con `mvn test`): `InMemoryRatingRepositoryTest` (6) y 1 caso nuevo en
    `JdbcEmptyInputTest`. `mvn test`: **1.104** tests en verde (1.097 + 7), 0 fallos, 0 errores, sin avisos.
  - **Prueba en PostgreSQL desechable** (`gradus-pg-scratch`, `postgres:18-alpine`, `127.0.0.1:55432`, sin
    volumen, migraciones 001..007 aplicadas con `psql`; contenedor eliminado al terminar y `docker ps -a`
    comprobado; base de desarrollo sin tocar). Salida real de `jshell` con `JdbcRatingRepository`:
    ```
    [1] summariesOf(vacio)           = {}
    [2] summariesOf sin notas        = {00000000-0000-0000-0000-0000000000c2=RatingSummary[count=0, halfStarSum=0], 00000000-0000-0000-0000-0000000000c1=RatingSummary[count=0, halfStarSum=0]}
    [3a] mix c1 (2 notas: 9+8)       = RatingSummary[count=2, halfStarSum=17] media=OptionalDouble[4.25]
    [3b] mix c2 (sin notas)          = RatingSummary[count=0, halfStarSum=0] media=OptionalDouble.empty
    [3c] mix ghost (no existe)       = RatingSummary[count=0, halfStarSum=0]
    [3d] mix contiene c3 no pedido?  = false (size=3)
    [4] duplicados [c1, c1]          = {00000000-0000-0000-0000-0000000000c1=RatingSummary[count=2, halfStarSum=17]} (size=1)
    [5a] tras upsert c1 (5+8=13)     = RatingSummary[count=2, halfStarSum=13] media=OptionalDouble[3.25]
    [5b] c3 (1 nota: 6)              = RatingSummary[count=1, halfStarSum=6] media=OptionalDouble[3.0]
    ```

- 2026-11-28: **paso 5b (composición en los casos de uso) hecho y revisado.**
  - Creados `RatedCourse(CourseSummary, RatingSummary)` (con *factory method* `RatedCourse.unrated(CourseSummary)`) y
    `RatedCourseVersion(CourseVersion, RatingSummary)` en `application/course/`, ambos con `Objects.requireNonNull`
    en los dos campos.
  - Casos de uso actualizados por composición (decisión M y decisión O):
    - `SearchCourses`: recibe `RatingRepository`, devuelve `SearchResult.Found(Page<RatedCourse>)`; no toca
      `CourseRepository.search` ni `CourseSearchSql`; si la página está vacía (o la búsqueda es inválida), no llama
      a `ratings.summariesOf(...)` y conserva `request` y `total`.
    - `ListMyCourses`: recibe `RatingRepository`, devuelve `List<RatedCourse>`; si la lista está vacía, no llama a
      `ratings.summariesOf(...)`.
    - `FindCourse`: recibe `RatingRepository`, devuelve `Optional<RatedCourseVersion>` en `latest` y `version`,
      consultando `ratings.summaryOf(courseId)` solo si existe (las versiones antiguas llevan la valoración del curso).
    - `Publication.Published` lleva `RatedCourse`: `PublishCourse` (v1) sigue sin depender de `RatingRepository` y
      devuelve `RatedCourse.unrated(...)` (`RatingSummary.NONE`); `PublishCourseVersion` (v2+) recibe
      `RatingRepository` y consulta `ratings.summaryOf(courseId)` solo cuando `appendVersion` guarda con éxito.
  - **Desacoplo lateral mínimo en `SubmitPhoto`:** antes construía `new FindCourse(courses)` solo para descartar
    versiones `< 1`. Para no acoplar las entregas de fotos a `RatingRepository` ni hacer una consulta extra de
    valoraciones al entregar una foto, ahora consulta directamente `courses.findVersion(...)` con la misma guarda
    `courseVersion < CourseSummary.FIRST_VERSION`. Su constructor y sus 19 tests no cambian.
  - **Ajuste temporal para compilar sin adelantar el paso 5c:** `App` pasa `ratingRepository` a los 4 casos de uso
    afectados y los controladores (`CourseCatalogController`, `MyCoursesController`, `CoursePublicationController`)
    desempaquetan `.course()`/`.version()` hacia los DTOs actuales. `CourseResponse` y todos los DTOs JSON siguen
    intactos.
  - **Tests (TDD: rojo comprobado antes de implementar → verde):** nuevo `RatedCourseTest` (3), nuevo doble
    `NoRatingQueries` (falla si se consulta el repositorio de valoraciones) y nuevos casos en `SearchCoursesTest`
    (+2), `ListMyCoursesTest` (+2), `FindCourseTest` (+3), `PublishCourseTest` (aserción de `NONE`) y
    `PublishCourseVersionTest` (+3). `CourseSearchSqlTest` sin cambios. `mvn test`: **1.117** tests en verde
    (1.104 + 13), 0 fallos, 0 errores, sin avisos nuevos.
  - Revisión: aprobada sin cambios pedidos (`CourseSearchSql`, `CourseSearchSqlTest` y `CourseResponse` sin
    tocar; invariantes, atajos con `NoRatingQueries` y carreras de `PublishCourseVersion` cubiertos; buen acierto
    el desacoplo de `SubmitPhoto`).

- 2026-11-28: **paso 5c (DTOs JSON con `rating`, controladores, documentación y comprobación) hecho y revisado.**
  - `CourseResponse` gana el campo `RatingSummaryResponse rating` (reutilizando `web/rating/RatingSummaryResponse`)
    y se elimina la fábrica de 1 parámetro `from(CourseSummary)` para que el compilador señale todos los puntos de construcción.
    Nuevas fábricas: `from(RatedCourse)` y `from(CourseSummary, RatingSummary)`.
  - Actualizados los DTOs de consulta y publicación: `CourseVersionResponse` (`from(RatedCourseVersion)`),
    `CoursePageResponse` (`from(Page<RatedCourse>)`), `CourseListResponse` (`from(List<RatedCourse>)`) y
    `PublishedCourseResponse` (`from(Publication.Published)` y `from(RatedCourse, CourseReport)`).
  - Eliminado el desempaquetado temporal (`.course()` / `.version()`) que dejó el paso 5b en `CourseCatalogController`,
    `MyCoursesController` y `CoursePublicationController`.
  - Actualizada la documentación del contrato (§4.4) en `backend/docs/api-cursos.md` y `backend/docs/especificacion-cursos-v1.md`.
  - **Tests (TDD):** rojo comprobado antes de cambiar producción (`mvn test-compile` falló con 15 errores de tipos).
    Nuevos tests unitarios en `CourseResponsesTest` y `CatalogResponsesTest` verificando:
    - Curso sin valorar (`"average": null` explícito, nunca omitido, y `"count": 0`).
    - Curso valorado con media decimal sin redondear (`4.333333333333333`).
    - `@JsonUnwrapped` en `CourseVersionResponse`: `"rating"` aparece en la raíz junto a `"id"` y `"content"` (nunca anidado dentro de `"course"`).
    - `CoursePageResponse`, `CourseListResponse` y `PublishedCourseResponse` (curso sin valorar y curso valorado).
  - `mvn test`: **1.120** tests en verde (1.117 + 3 netos nuevos), 0 fallos, 0 errores, sin avisos nuevos.
  - **Prueba real con `curl` sobre PostgreSQL desechable:**
    Contenedor `gradus-pg-scratch` (`postgres:18-alpine`, `127.0.0.1:55432`, sin volumen), migraciones `001..007` aplicadas con `psql`,
    y backend ejecutado en `7071` con `GRADUS_DB_PORT=55432` y `GRADUS_HTTP_PORT=7071`. Salidas comprobadas de las 6 rutas:
    ```
    1. POST /api/courses (v1): 201 CREATED
       {"course":{"id":"043813cf...","version":1,...,"rating":{"average":null,"count":0},...},"warnings":[]}
    2. PUT /api/courses/{id}/ratings/me (Bob valora 4.5 estrellas): 200 OK
       {"stars":4.5,"rating":{"average":4.5,"count":1}}
    3. GET /api/courses (búsqueda): 200 OK
       {"items":[{"id":"043813cf...","version":1,...,"rating":{"average":4.5,"count":1},...}],"page":0,"size":20,"total":1}
    4. GET /api/users/me/courses (mis cursos de Ana): 200 OK
       {"courses":[{"id":"043813cf...","version":1,...,"rating":{"average":4.5,"count":1},...}]}
    5. GET /api/courses/{id} (última versión con contenido): 200 OK
       Root keys: ['id', 'version', 'author', 'publishedAt', 'rating', 'formatVersion', 'title', 'description', 'language', 'tags', 'moduleCount', 'sha256', 'content']
       rating: {'average': 4.5, 'count': 1}
    6. POST /api/courses/{id}/versions (v2 de Ana): 201 CREATED
       {"course":{"id":"043813cf...","version":2,...,"rating":{"average":4.5,"count":1},...},"warnings":[]}
    7. GET /api/courses/{id}/versions/1 (versión 1 antigua): 200 OK
       version: 1, rating: {'average': 4.5, 'count': 1}
    ```
    Servidor detenido (`kill`), contenedor desechable detenido y eliminado (`docker ps -a` verificado; solo `gradus-postgres` en 5432) y temporales limpios.
  - Revisión: aprobada sin cambios pedidos (fábrica de 1 parámetro eliminada, 5 DTOs y 3 controladores limpios,
    `@JsonUnwrapped` y `"average": null` fijados con test, §4.4 al día, 1.120 tests en verde y sin contenedores
    pendientes). Paso 5 cerrado `[x]`.

- 2026-11-28: **paso 6 (cierre) hecho y revisado.**
  - **Limpieza en tests (`RatingEndpointsTest` → `RatingTestServer`):**
    - `RatingTestServer.Reply` añade el campo `contentType` (extraído de la cabecera `Content-Type` de la
      respuesta HTTP), único ajuste mínimo necesario para conservar `theAnswersAreJson()` sin romper
      `RatingNullBodyTest`.
    - `RatingEndpointsTest` elimina su copia duplicada del montaje de Javalin, usuarios, sesiones, cliente HTTP
      y helpers, reutilizando `RatingTestServer` (con `server.close()` en `@AfterEach`) y conservando intactos
      los 21 tests (estados, cuerpos, cabecera `Content-Type` y orden de comprobaciones HTTP).
  - **Revisión de coherencia de Yaak (`backend/yaak/workspace/`):** revisada la carpeta «Cursos · Valoraciones»
    (`yaak.fl_vR4kLm2QxN.yaml`, `sortPriority: 7.0`, referencia a la migración `007`) y sus 18 peticiones
    (`sortPriority` de `0.0` a `16.0`, con `7.5` para el cuerpo `null`). Todas las referencias cruzadas
    (`rq_jAYMWnPgxc`, `rq_ta4QvZtty8`, `rq_BidRTgEuwC`), rutas, códigos de error y respuestas JSON con `rating`
    son coherentes tras 5a–5c; no ha hecho falta modificar ningún YAML.
  - **Batería completa:** `mvn test` en `backend/` → **1.120** tests en verde (21 en `RatingEndpointsTest`, 7 en
    `RatingNullBodyTest`), 0 fallos, 0 errores, 0 omitidos y sin avisos de compilación. No se ha tocado la base
    de datos de desarrollo ni se han añadido dependencias.
  - Revisión: aprobada sin cambios pedidos (refactor limpio en `RatingTestServer` y `RatingEndpointsTest`,
    1.120 tests en verde sin avisos, Yaak y documento al día). Tarea completada `[x]`.

## Pendiente para más adelante

- Para «Mejor valorados»: con pocas valoraciones, un 5 de una sola persona quedaría por encima de un 4,8 de
  cien. Habrá que decidir un mínimo de valoraciones o una media ponderada.
- `UserController` (`POST /api/users`, `PATCH /api/users/me`, `PUT /api/users/me/password`, `DELETE /api/users/me`)
  y `SessionController` (`POST /api/sessions`) siguen usando `ctx.bodyAsClass(...)` y responden 500 a un cuerpo
  que es literalmente `null` (mismo fallo que el del paso 4). Cuando se corrija, reutilizar `web/RequestBody.read`
  y `ExceptionHandlers.malformedBody`, igual que `RatingController`.
- `courseNotFound` sigue duplicado en `CoursePublicationController`, `CourseCatalogController`, `RatingController`
  (y `SubmissionReplies`): candidato a refactor.
- Un cuerpo de más de 2 MiB da el 413 genérico de Javalin, sin `ErrorResponse` (en todas las rutas).

## Relevo

- **Estado:** **tarea completada** en `dev/course-ratings` (pasos 1–6 hechos y revisados; **1.120** tests en
  verde, 0 fallos, sin avisos; pendiente únicamente el commit de cierre del Paso 6 por los estudiantes).
- **Toca:** hacer el commit de cierre `(ratings task 6)` y, cuando proceda, integrar `dev/course-ratings` o
  empezar la parte de la app Android (mostrar y enviar valoraciones y añadir `INVALID_RATING` y
  `CANNOT_RATE_OWN_COURSE` en `ApiErrorCode`).
- **Dudas abiertas:** ninguna.
- **Riesgos:** ninguno en el código; queda en manos de los estudiantes abrir/sincronizar en la app de
  escritorio de Yaak las 18 peticiones de «Cursos · Valoraciones» si aún no lo han hecho (el comportamiento
  real está verificado en tests y con `curl`).
- **Acuerdos de proceso:** el commit y la fusión los hacen los estudiantes. No se ha tocado la base de datos
  de desarrollo ni `pom.xml`.

## Siguiente paso

Hacer el commit de cierre del Paso 6 (`(ratings task 6)`) y continuar con el frontend de valoraciones en la app
o fusionar `dev/course-ratings` cuando corresponda.

