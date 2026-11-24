# Tarea — Valoraciones de cursos (backend)

Rama: `dev/backend-course-ratings`. Proyecto: `backend/` (Maven, Java 25, Javalin 7, PostgreSQL en Docker).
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
- Ids de la ruta: `web/course/PathIds` (un `{id}` que no es UUID da 404).
- Validación: `domain/validation/Result`, `ValidationError` y `ErrorCode` (los códigos son contrato con la
  app: se añaden, no se renombran). Ejemplo de *value object* con *factory method*: `domain/TermsAcceptance.of`.
- Migraciones: `db/init/NNN_*.sql`, aplicadas en orden por `./gradus.sh db` (tabla `schema_migrations`).
  La última es `004_create_courses.sql`.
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
  el 201 al publicar (siempre `null` y `0`) y los dos GET de un curso. Es la valoración del curso, también
  al pedir una versión antigua. Una sola forma de metadatos en toda la API.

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
- [ ] **4. Web.**
  - Controlador, DTOs (`stars`, `rating { average, count }`), `ErrorCode.CANNOT_RATE_OWN_COURSE` y
    `ErrorCodeTest`, rutas en `App` con `requireSession.around`. Un `{id}` que no es UUID → 404 (`PathIds`).
  - Yaak: 200, 400, 401, 403, 404 e id no UUID, en `PUT` y `GET`.
  - `api-cursos.md`: sección de valoraciones.
  - Tests: forma JSON de cada respuesta; `"stars": null` y `"average": null` se escriben (no se omiten);
    lectura del cuerpo con `4.5`, ausente, `null`, `"4.5"`, `"abc"` y el texto JSON `4.50000000000000001`
    (decisión J; el test del paso 1 con ese literal solo lo documenta, porque el compilador de Java ya lo
    convierte en 4,5).
- [ ] **5. `rating` en los metadatos** (aparte, revisión cuidadosa: cambia el contrato).
  - `RatingRepository.summariesOf(ids)` → `Map` (en JDBC, `= ANY(?)` y `GROUP BY`); `RatedCourse` en la
    búsqueda y en los dos GET; al publicar, `RatingSummary.NONE` sin consulta.
  - `CourseResponse.from(summary, rating)` sin sobrecarga de un parámetro, para que el compilador señale
    todas las respuestas.
  - Documentos: §4.4 en `api-cursos.md` y en la especificación de cursos.
  - Tests: página con cursos con y sin valoraciones; el orden y el total no cambian; una versión antigua
    lleva la valoración del curso; el 201 lleva `null` y `0`; JSON con `rating`; la batería de búsqueda,
    intacta. Prueba manual de `ANY` en el contenedor desechable y Yaak de búsqueda y detalle.
- [ ] **6. Cierre.** Batería completa, Yaak completo, revisión final, «Pendiente» y «Relevo».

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
  - `of(Double)` también rechaza `NaN` y los infinitos (no llegan desde JSON, pero el dominio no se fía).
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

## Pendiente para más adelante

- Cuando exista «Eliminar cuenta»: qué pasa con sus valoraciones. Hoy la clave ajena a `users` no tiene
  `ON DELETE` y bloquearía el borrado.
- Para «Mejor valorados»: con pocas valoraciones, un 5 de una sola persona quedaría por encima de un 4,8 de
  cien. Habrá que decidir un mínimo de valoraciones o una media ponderada.

## Relevo

- **Estado:** pasos 1–3 hechos y revisados (dominio, casos de uso y persistencia). 654 tests en verde.
- **Toca:** paso 4 (web). El implementador propone primero; el orquestador revisa.
- **Dudas abiertas:** ninguna. Los nombres de clases de los pasos son orientativos: se fijan en la propuesta
  de cada paso.
- **Riesgos:**
  - Probar con Yaak exige la migración `005` en la base de desarrollo (`./gradus.sh db`) y crear
    valoraciones en ella: **es escribir en la base de desarrollo y hay que pedir permiso antes**. Alternativa
    sin permiso: levantar el servidor contra el contenedor desechable.
  - Los tests JSON pueden usar un `ObjectMapper` distinto del de Javalin. Si la configuración difiere (nulos,
    conversión de `"4.5"`), los tests pasarían y la API real haría otra cosa. Hay que comprobarlo con Yaak.
  - El paso 5 cambia el contrato de todas las respuestas de cursos; la decisión M evita tocar la consulta de
    búsqueda, pero hay que revisar que ninguna respuesta se quede sin `rating`.
- **Qué mirar en la próxima revisión (paso 4):** cada resultado sellado con su estado y código (200, 400
  `INVALID_RATING` en `stars`, 403 `CANNOT_RATE_OWN_COURSE`, 404 `COURSE_NOT_FOUND`), con un `switch` sin
  `default` para que el compilador avise si falta uno; las dos rutas detrás de `requireSession.around`;
  `{id}` no UUID → 404 con `PathIds`; `"stars": null` y `"average": null` presentes en el JSON; los seis
  cuerpos de la decisión J con su test; `CANNOT_RATE_OWN_COURSE` en `ErrorCodeTest`; `api-cursos.md` (rutas,
  cuerpos y códigos nuevos para `ApiErrorCode`); peticiones de Yaak guardadas en `backend/yaak/` y su
  resultado en «Progreso».
- **Acuerdos de proceso:** el orquestador indica el modelo y el esfuerzo de cada paso (tabla de «Tareas») y,
  al aprobar un paso, propone su mensaje de commit (estilo del repositorio: `add:`/`fix:`/`test:`/`docs:`,
  en inglés, terminado en `(ratings task N)`); el commit lo hacéis vosotros. Pedir primero una
  **propuesta** al implementador (ficheros, forma y tests) y esperar el OK; nada de escribir en la base de desarrollo sin permiso; no hacen falta dependencias nuevas
  (si apareciera alguna, se pregunta antes de tocar `pom.xml`).

## Siguiente paso

Abrir un chat implementador para el paso 4 (Sonnet 5.5, esfuerzo alto) con el mensaje que prepara el
orquestador.
