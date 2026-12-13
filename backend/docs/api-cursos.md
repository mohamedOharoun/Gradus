# API de cursos — contrato para la app

Resumen de lo que implementa el backend (detalle completo en `especificacion-cursos-v1.md` §4; formato
del curso en `src/main/resources/schemas/course-v1.schema.json`). Base en desarrollo:
`http://localhost:7070`, también desde el emulador: `gradus.sh up` hace `adb reverse tcp:7070 tcp:7070`.
No se usa `10.0.2.2`: con `targetSdk` 37 (Android 17), la red local exige el permiso
`ACCESS_LOCAL_NETWORK` (ver `docs/tareas/registro-cuentas-reales.md`).

## Rutas

| Método y ruta | Sesión | Respuestas |
|---|---|---|
| `POST /api/courses/validate` | sí | 200 informe (válido o no) · 401 · 413 |
| `POST /api/courses` | sí | 201 publicado · 400 · 401 · 413 · 422 |
| `POST /api/courses/{id}/versions/validate` | sí | 200 informe (válido o no) · 401 · 403 · 404 · 409 · 413 |
| `POST /api/courses/{id}/versions` | sí | 201 · 400 · 401 · 403 · 404 · 409 · 413 · 422 |
| `GET /api/users/me/courses` | sí | 200 cursos propios · 401 |
| `GET /api/courses?q=&tag=&language=&author=&published=&sort=&dir=&page=&size=` | no | 200 página · 400 |
| `GET /api/courses/tags?q=` | no | 200 lista |
| `GET /api/courses/{id}` | no | 200 última versión con contenido · 404 |
| `GET /api/courses/{id}/versions/{version}` | no | 200 versión con contenido · 404 |
| `PUT /api/courses/{id}/ratings/me` | sí | 200 · 400 · 401 · 403 · 404 |
| `GET /api/courses/{id}/ratings/me` | sí | 200 · 401 · 404 |
| `DELETE /api/courses/{id}/ratings/me` | sí | 204 · 401 · 404 |
| `PUT /api/courses/{id}/opinions/me` | sí | 200 · 400 · 401 · 403 · 404 |
| `GET /api/courses/{id}/opinions/me` | sí | 200 · 401 · 404 |
| `DELETE /api/courses/{id}/opinions/me` | sí | 204 · 401 · 404 |
| `GET /api/courses/{id}/opinions?sort=&page=&size=` | no | 200 página · 400 · 404 |

- Sesión: cabecera `Authorization: Bearer <token>` (la del inicio de sesión). Sin ella, 401 `UNAUTHENTICATED`.
- Publicar: el cuerpo es el JSON del curso **tal cual** (no va dentro de otro objeto), hasta 2 MiB. El
  autor es siempre el usuario de la sesión.
- Un `{id}` que no es un UUID, o una `{version}` que no es un entero positivo, da 404.

## Cuerpos

**Informe** (200 de validar curso o nueva versión; 400, 413 y 422 de publicar):

```json
{ "valid": false,
  "errors":   [ { "code": "UNKNOWN_PREREQUISITE", "path": "/modules/1/requires/0", "message": "El módulo «bfs» requiere «colas»…" } ],
  "warnings": [ { "code": "DUPLICATE_TAG", "path": "/tags/1", "message": "…" } ] }
```

`valid` es verdadero si y solo si `errors` está vacío. `path` es un JSON Pointer dentro del curso
(`""` = la raíz). Los mensajes están en español y pensados para el autor; la app puede mostrarlos tal cual.
En `POST /api/courses/{id}/versions/validate` se comprueba primero que el curso exista (404) y que el
usuario de la sesión sea su autor (403); no guarda nada. Si el curso es válido e idéntico a la última
versión devuelve 409 `IDENTICAL_TO_LATEST`; si es válido y distinto, incluye el aviso `REMOVED_IDS`
comparando contra la última versión.

**Metadatos de una versión** (cada elemento de la búsqueda y `course` del 201):

```json
{ "id": "0b8f…", "version": 2, "author": { "id": "5c1d…", "name": "Ana" },
  "publishedAt": "2026-11-18T08:35:00Z",
  "rating": { "average": 4.333333333333333, "count": 3 },
  "formatVersion": 1,
  "title": "Introducción a los grafos", "description": "…", "language": "es",
  "tags": ["grafos", "algoritmos"], "moduleCount": 2, "sha256": "9c1e…" }
```

- `rating`: `{ "average", "count" }` refleja la valoración acumulada del curso (las valoraciones son del curso entero, no de una versión).
  - Si el curso no tiene valoraciones (por ejemplo, en un curso nuevo v1 recién publicado con `POST /api/courses`): `"average": null` y `"count": 0`. `"average": null` se escribe explícitamente (nunca se omite).
  - Si tiene valoraciones, `average` es la media de todas las notas **sin redondear** (la app decide cómo mostrarla, por ejemplo «4,3»).
  - Al publicar una versión v2+ (`POST /api/courses/{id}/versions`) o al consultar una versión antigua (`GET /api/courses/{id}/versions/{version}`), `rating` conserva las valoraciones acumuladas del curso.

**201 al publicar**: `{ "course": { …metadatos… }, "warnings": [ …como en el informe… ] }`.
Al publicar una versión nueva puede venir el aviso `REMOVED_IDS` (ids de módulos, lecciones o ejercicios
que ya no existen: el progreso de los alumnos sobre ellos se pierde).

**Versión con contenido** (los dos GET de un curso): los metadatos más `"content"`, que es el JSON del
autor **sin modificar**:

```json
{ "id": "…", "version": 1, …resto de metadatos…, "content": { "formatVersion": 1, "title": "…", "modules": [ … ] } }
```

Para comprobar la descarga: el SHA-256 de los bytes de `content`, tal como vienen en la respuesta, es
`sha256`. Si se parsea y se vuelve a serializar, ya no coincide.

**Página de la búsqueda**: `{ "items": [ …metadatos… ], "page": 0, "size": 20, "total": 37 }`.

**Cursos propios** (`GET /api/users/me/courses`): `{ "courses": [ …metadatos… ] }` — últimas versiones de
los cursos publicados por el usuario de la sesión, ordenados por `publishedAt` descendente (desempate por
`id`), sin paginación; lista vacía si no tiene cursos publicados.

**Otros errores** (como en cuentas y sesiones): `{ "errors": [ { "field": "…", "code": "…", "message": "…" } ] }`.

## Valoraciones

Un usuario con sesión valora un curso de 0,5 a 5 estrellas, en pasos de 0,5 (0,5 · 1 · 1,5 … 5). Hay una
valoración por usuario y curso: valorar otra vez **sustituye** la nota anterior. Es del curso entero, no de
una versión. El autor no puede valorar su propio curso y hay que estar **inscrito** en el curso (la inscripción
llega al servidor con `POST /api/progress/sync` y se retira con la baja
(`DELETE /api/progress/enrollments/{courseId}`); darse de baja no borra la nota ya hecha).

**`PUT /api/courses/{id}/ratings/me`**: cuerpo `{ "stars": 4.5 }`. Respuesta 200, con la nota guardada y la
valoración del curso, que ya la incluye:

```json
{ "stars": 4.5, "rating": { "average": 4.333333333333333, "count": 3 } }
```

- `average` es la media de todas las notas, **sin redondear** (la app decide cómo mostrarla, por ejemplo
  «4,3»). Los números enteros salen con decimal (`5.0`).
- `stars` ausente, `null`, `0`, `-1`, `5.5` o `4.3` (fuera de la escala o no es un paso de 0,5): 400
  `INVALID_RATING` en `stars`. Un número entre comillas (`"4.5"`) se acepta, como en el resto de la API.
- Un cuerpo que no es JSON, está vacío, es literalmente `null`, no es un objeto, trae un campo desconocido o un
  `stars` que no es un número (`"abc"`): 400 `MALFORMED_BODY` en `body`. (`{"stars": null}` es otra cosa: un
  objeto sin nota, 400 `INVALID_RATING`.)
- Orden de las comprobaciones: sesión (401) → `{id}` es un UUID (404) → cuerpo legible (400
  `MALFORMED_BODY`) → el curso existe (404) → no eres el autor (403 `CANNOT_RATE_OWN_COURSE`) → estás inscrito (403
  `NOT_ENROLLED`, en `id`) → nota válida (400 `INVALID_RATING`). Un cuerpo que no es JSON da 400 aunque el curso
  no exista. Un autor sin inscripción recibe su 403 propio.
- Repetir la misma petición deja el mismo estado.

**`GET /api/courses/{id}/ratings/me`**: la nota del usuario, `{ "stars": 4.5 }`, o `{ "stars": null }` si aún
no ha valorado el curso (también el autor sobre su propio curso). El 404 es solo para un curso que no existe.

**`DELETE /api/courses/{id}/ratings/me`**: borra la nota propia. 204 sin cuerpo, hubiera nota o no (repetirlo deja
el mismo estado). El 404 es solo para un curso que no existe o un `{id}` que no es un UUID. No exige inscripción (se
puede quitar tras darse de baja) ni mira al autor, y **no borra la opinión**: son dos recursos separados. La media
y la distribución del curso dejan de contarla al momento.

## Opiniones

Un usuario con sesión escribe **una opinión de texto** por curso, de **1 a 500 caracteres**. Es independiente de
las estrellas: se puede opinar sin valorar, valorar sin opinar, y borrar una cosa deja la otra intacta. El autor
no puede opinar sobre su propio curso y hay que estar **inscrito** en él (darse de baja no borra la opinión ya
publicada). Es del curso entero, no de una versión. Borrar la opinión (`DELETE`) y las lecturas no exigen
inscripción.

**`PUT /api/courses/{id}/opinions/me`** (publicar o editar): cuerpo `{ "comment": "Por fin entiendo Dijkstra." }`.
Respuesta 200:

```json
{ "comment": "Por fin entiendo Dijkstra.", "createdAt": "2026-11-28T10:00:00Z", "updatedAt": "2026-11-28T10:00:00Z" }
```

- Se quitan los espacios y saltos de línea de los extremos antes de contar y de guardar. Los caracteres se
  cuentan como *code points* (un emoji vale uno; en Kotlin, `codePointCount` y no `length`).
- Editar sustituye el texto, conserva `createdAt` y actualiza `updatedAt` (aunque el texto sea el mismo).
- `comment` ausente, `null`, vacío, solo espacios, de más de 500 caracteres o con el carácter nulo (U+0000):
  400 `INVALID_OPINION` en `comment`. Un número (`5`) se acepta como texto, como en el resto de la API.
- Un cuerpo que no es JSON, está vacío, es literalmente `null`, no es un objeto, trae un campo desconocido o un
  `comment` que es una lista o un objeto: 400 `MALFORMED_BODY` en `body`.
- Orden de las comprobaciones: sesión (401) → `{id}` es un UUID (404) → cuerpo legible (400
  `MALFORMED_BODY`) → el curso existe (404) → no eres el autor (403 `CANNOT_OPINE_OWN_COURSE`) → estás
  inscrito (403 `NOT_ENROLLED`, en `id`) → comentario válido (400 `INVALID_OPINION`).

**`GET /api/courses/{id}/opinions/me`**: la opinión del usuario, con la misma forma que la respuesta del `PUT`. Si
no ha opinado (también el autor sobre su propio curso), 200 con los tres campos a `null`:

```json
{ "comment": null, "createdAt": null, "updatedAt": null }
```

**`DELETE /api/courses/{id}/opinions/me`**: borra la opinión propia (las estrellas se quedan). 204 sin cuerpo,
hubiera opinión o no. El 404 es solo para un curso que no existe. Como el `PUT` no admite texto vacío, así es
como se vacía la opinión al editar.

**`GET /api/courses/{id}/opinions?sort=recent&page=0&size=20`** (pública, sin sesión): la valoración del curso con
su histograma y una página de opiniones.

```json
{
  "rating": {
    "average": 4.5,
    "count": 18,
    "distribution": { "1": 0, "2": 1, "3": 1, "4": 4, "5": 12 }
  },
  "items": [
    {
      "author": { "id": "5c1d…", "name": "Laura M." },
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

- `rating.average` es la media **sin redondear**, o `null` (se escribe) si `count` es 0.
- `rating.distribution` tiene **siempre** las claves `"1"` a `"5"`, con 0 si no hay votos. Las medias estrellas
  suben a la barra siguiente (0,5 y 1 → `"1"`; 4,5 y 5 → `"5"`). Las barras suman `count`, salvo un instante si
  entran votos a la vez que la consulta. La app las pinta de la 5 a la 1.
- `items` solo trae opiniones **con texto**. `stars` es la nota de quien opina, o `null` (se escribe) si no ha
  valorado. `total` cuenta las opiniones con texto, así que puede no coincidir con `rating.count`.
- `sort`: `recent` (por defecto; última edición primero), `highest` o `lowest` (por la nota; las opiniones sin
  nota van al final en los dos sentidos). Los empates se resuelven por fecha de edición, la más reciente primero.
  Se escriben exactamente así, en minúsculas; ausente o en blanco equivale a `recent`.
- `page` desde 0 (por defecto 0); `size` entre 1 y 100 (por defecto 20). Una página más allá del final devuelve
  `items: []` con el `total` real.
- Si `sort`, `page` o `size` no son válidos: 400 `INVALID_PARAMETER`, con todos los errores juntos y en ese orden.
- Orden de las comprobaciones: `{id}` es un UUID (404) → parámetros (400) → el curso existe (404).

## Búsqueda

- Solo últimas versiones.
- `sort=date|rating` y `dir=desc|asc`, por defecto `date` y `desc`; ausentes o en blanco, el valor por defecto;
  otro valor (incluidas las mayúsculas) da 400 `INVALID_PARAMETER` en `sort` y/o `dir`.
  - `date`: fecha de publicación, con desempate por id.
  - `rating`: media bayesiana con un prior de 5 votos de 3,5★; los cursos sin valoraciones siempre al final,
    en los dos sentidos; a igual puntuación, el más reciente primero y después por id.
- `q`: subcadena en título o descripción. Sin distinguir mayúsculas ni espacios repetidos; `%` y `_` son literales.
- `tag`: repetible (`?tag=grafos&tag=algoritmos`). El curso debe tener **todas** las etiquetas pedidas.
- `language`: exacto (`es`, `en`, `es-ES`).
- `author`: subcadena del nombre del autor. Sin distinguir mayúsculas ni espacios repetidos en lo pedido;
  **no** quita tildes («angel» no encuentra a «Ángel»); `%` y `_` son literales.
- `published`: `month` (último mes) o `year` (último año), desde la misma hora de hace un mes o un año, en el
  calendario y en UTC, con el límite incluido. «Cualquier fecha» = no enviar el parámetro. Otro valor (`week`,
  `Month`, `any`…): 400 `INVALID_PARAMETER` en `published`.
- `q`, `tag`, `language`, `author` y `published` ausentes o en blanco no filtran; los presentes se combinan con Y.
- `page` desde 0 (por defecto 0); `size` entre 1 y 100 (por defecto 20). Si no son válidos: 400
  `INVALID_PARAMETER` en `page` y/o `size`.

## Etiquetas

`GET /api/courses/tags?q=` sugiere etiquetas existentes para el campo `#` de los filtros.

- Solo cuentan las últimas versiones. El recuento es global: no depende de los demás filtros de la búsqueda.
- Cada curso cuenta una sola vez por etiqueta, aunque la repita.
- Se devuelve la forma normalizada (minúsculas y espacios agrupados; las tildes se conservan), que es la que
  usa `tag` en la búsqueda: «Grafos» y «grafos» son una sola.
- `q` es una subcadena **literal** de la etiqueta: `%`, `_` y `#` no tienen significado especial (la app quita
  la `#` inicial; el servidor no). Se normaliza igual que las etiquetas.
- `q` ausente o en blanco no da error: devuelve las 10 más frecuentes.
- Orden: más cursos primero y, a igualdad, alfabético por punto de código (`COLLATE "C"`). Máximo 10, sin
  parámetro para cambiarlo.
- Nunca da 400.

```json
{"tags": [{"name": "estructuras de datos", "courseCount": 1}]}
```

Sin coincidencias: `{"tags": []}`.

## Códigos de error nuevos (para `ApiErrorCode` de la app)

| `code` | Estado | `field` | Cuándo |
|---|---|---|---|
| `COURSE_NOT_FOUND` | 404 | `id` o `version` | No existe el curso o la versión |
| `NOT_COURSE_AUTHOR` | 403 | `id` | Publica o valida una versión quien no es el autor |
| `IDENTICAL_TO_LATEST` | 409 | `body` | Al publicar o validar una versión, el contenido es igual al de la última versión |
| `INVALID_PARAMETER` | 400 | `page`, `size`, `published`, `sort` o `dir` | Parámetro de la búsqueda o del listado de opiniones no válido (si hay varios, todos: en la búsqueda `page`, `size`, `published`, `sort`, `dir`; en opiniones `sort`, `page`, `size`) |
| `INVALID_RATING` | 400 | `stars` | La nota no está en la escala de 0,5 a 5 en pasos de 0,5, o falta |
| `CANNOT_RATE_OWN_COURSE` | 403 | `id` | El autor intenta valorar su propio curso |
| `INVALID_OPINION` | 400 | `comment` | El comentario falta, está vacío, pasa de 500 caracteres o contiene U+0000 |
| `CANNOT_OPINE_OWN_COURSE` | 403 | `id` | El autor intenta opinar sobre su propio curso |
| `NOT_ENROLLED` | 403 | `id` | Valora u opina quien no está inscrito en el curso (el autor recibe antes su 403 propio) |

Los códigos de los problemas del curso (`errors`/`warnings` del informe) están en §3.3 de la
especificación; la app no necesita traducirlos.

## Formato del curso (resumen)

`formatVersion` (1), `title`, `description`, `language`, `tags`, `defaults.mastery {questions, minCorrect}`
y `modules[]`. Cada módulo: `id`, `title`, `requires[]` (ids de módulos), `mastery` opcional, `steps[]`
(lecciones `lesson` y ejercicios) y `review[]` (solo ejercicios, la reserva de la prueba de dominio).
Ejercicios: `singleChoice` (`options`, `answer`), `multipleChoice` (`options`, `correct[]`) y `matching`
(`pairs[] {left, right}`), todos con `prompt` y `explanation`. Los textos largos son Markdown. Los ids de
módulos, lecciones y ejercicios son únicos en el curso y estables entre versiones. Ejemplo pequeño
publicable: ver las peticiones de Yaak «Cursos · Publicación».
