# API de progreso — contrato entre el backend y la app

Estado: **congelado** (2026-11-24 para `POST /api/progress/sync`, 16 escenarios reales en PostgreSQL;
ampliado y congelado el **2026-11-28** con `DELETE /api/progress/enrollments/{courseId}`, 7 escenarios
reales en PostgreSQL en la Parte A de `docs/tareas/ficha-e-inscripcion-curso.md`). Cualquier cambio
posterior se propone primero a los usuarios y se avisa en el Relevo general del índice de tarea
correspondiente antes de aplicarlo.

Ampliado el **2026-12-20** con `pause` y `reminder` en `POST /api/progress/sync`
(`docs/tareas/sincronizacion-recordatorios.md`, decisiones D1–D3). No hay compatibilidad con clientes
anteriores.

Mismas convenciones que `api-cursos.md`: base `http://localhost:7070`, sesión con
`Authorization: Bearer <token>`, errores con `{ "errors": [ { "field", "code", "message" } ] }`.

## Rutas

| Método y ruta | Sesión | Respuestas |
|---|---|---|
| `POST /api/progress/sync` | sí | 200 estado completo · 400 `MALFORMED_BODY` · 401 `UNAUTHENTICATED` · 413 cuerpo > 2 MiB |
| `DELETE /api/progress/enrollments/{courseId}` | sí | 204 baja confirmada (sin cuerpo) · 401 `UNAUTHENTICATED` · 404 `COURSE_NOT_FOUND` |

### Sincronización (`POST /api/progress/sync`)

Una sola ruta para subir y bajar: el móvil manda lo que tiene pendiente y recibe **todo** el progreso
del usuario en el servidor. Mandar `{ "enrollments": [], "reminderSettings": null }` sirve para solo leer.

- **400:** `{ "errors": [ { "field": "body", "code": "MALFORMED_BODY", "message": … } ] }`. Indica un
  error de la app (el cuerpo no tiene la forma de abajo); no se guarda nada.
- **401:** formato de errores con `field` `authorization`, y la cabecera `WWW-Authenticate: Bearer`.
- **413:** lo responde Javalin con `text/plain` y el cuerpo `Content Too Large`, **no** con el formato de
  errores JSON. No debería ocurrir: el límite es de 2 MiB y una cuenta muy activa (unos 2 000 módulos)
  ocupa unos 130 KB. No hay otro límite de inscripciones ni de módulos por petición.
- La app trata cualquier estado que no sea 200 ni 401 (400, 413, 5xx) como fallo del servidor.

## Cuerpo de la petición

```json
{ "enrollments": [
    { "courseId": "0b8f6d2e-…", "enrolledAt": "2026-11-24T10:00:00Z",
      "mastered": [ { "moduleId": "bfs", "masteredAt": "2026-11-24T10:20:00Z" } ],
      "pause": { "paused": true, "updatedAt": "2026-11-24T10:30:00Z" },
      "reminder": {
        "enabled": true,
        "nextDueAt": "2026-11-30T09:00:00Z",
        "lastReviewedAt": "2026-11-24T10:20:00Z",
        "repetitions": 1, "lapses": 0, "intervalDays": 6, "easeFactor": 2.5, "leitnerBox": 1,
        "fsrsStability": null, "fsrsDifficulty": null,
        "updatedAt": "2026-11-24T10:20:00Z" } } ],
  "reminderSettings": { "algorithm": "SM2", "hour": 9, "minute": 0, "updatedAt": "2026-11-24T10:30:00Z" } }
```

- `courseId`: UUID del curso. `moduleId`: id de módulo del curso (texto, como en el JSON del curso).
- **Todas las claves son obligatorias**, también `reminderSettings` en la raíz (sin retrocompatibilidad v1.0),
  `mastered` (puede ser `[]`), `pause` y `reminder`. Los módulos dominados, la pausa y el recordatorio van
  **dentro** de su inscripción: ninguno existe sin ella.
- Solo pueden valer `null`: `reminderSettings`, `pause`, `reminder` y, dentro de `reminder`, `lastReviewedAt`,
  `fsrsStability` y `fsrsDifficulty`.
- `reminderSettings`: `null` (sin preferencias o sin cambio pendiente que subir) u objeto **completo** con
  `algorithm` (`"SM2"`, `"LEITNER"` o `"FSRS"`), `hour` (entero `0..23`), `minute` (entero `0..59`) y
  `updatedAt` (cuándo se cambió). Se puede enviar con `enrollments: []`.
- `pause`: `null` (sin pausa o sin cambio de pausa que subir) u objeto con `paused` (booleano) y
  `updatedAt` (cuándo se cambió).
- `reminder`: `null` (sin recordatorio o sin cambio que subir) u objeto **completo**, con las claves del
  ejemplo. `repetitions`, `lapses`, `intervalDays` y `leitnerBox` son enteros; `easeFactor`,
  `fsrsStability` y `fsrsDifficulty`, números. Sus rangos están en la regla 10.
- Un `null` **nunca borra** lo que el servidor tenga guardado.
- **Fechas** (`enrolledAt`, `masteredAt`, `pause.updatedAt`, `reminderSettings.updatedAt` y, del
  recordatorio, `nextDueAt`, `lastReviewedAt` y `updatedAt`): texto ISO-8601, las del reloj del móvil.
  - La app manda UTC con `Z` (`2026-11-24T10:00:00Z`). Se acepta también un desfase (`+01:00`), que se
    convierte al instante UTC equivalente.
  - Año entre 0001 y 9999, contado en UTC. Sin espacios alrededor.
  - Se admite fracción de segundo; se guarda con precisión de **microsegundos**, truncando
    (`.123456789Z` vuelve como `.123456Z`).
- **Campos desconocidos se ignoran** en todos los niveles. El usuario es siempre el de la sesión: un
  `userId` en el cuerpo no se lee.
- **Codificación:** UTF-8 válido y **sin BOM**.

## Respuesta 200

```json
{ "enrollments": [
    { "courseId": "0b8f6d2e-…", "enrolledAt": "2026-11-24T10:00:00Z",
      "mastered": [ { "moduleId": "bfs", "masteredAt": "2026-11-24T10:20:00Z" } ],
      "pause": { "paused": true, "updatedAt": "2026-11-24T10:30:00Z" },
      "reminder": null } ],
  "reminderSettings": { "algorithm": "SM2", "hour": 9, "minute": 0, "updatedAt": "2026-11-24T10:30:00Z" },
  "skipped": [ { "courseId": "9a1c…", "code": "COURSE_NOT_FOUND" },
               { "courseId": "0b8f6d2e-…", "moduleId": " ", "code": "REQUIRED" } ] }
```

- `enrollments`: **todo** el progreso del usuario tras fusionar (no solo lo enviado).
  - `courseId` en forma canónica (UUID en minúsculas).
  - `pause` y `reminder` aparecen **siempre**: `null` si el servidor no tiene ninguno guardado, o el
    objeto completo (con las mismas claves que en la petición) tras fusionar.
  - Fechas en ISO-8601 UTC con `Z`: sin fracción si es cero; si la hay, con 3 o 6 decimales
    (`.500Z`, `.123456Z`). La app debe aceptar los tres formatos.
  - **Orden:** inscripciones por `enrolledAt` y después `courseId`; módulos por `moduleId`. Es el orden
    de PostgreSQL: `courseId` se compara como bytes sin signo (no coincide con `UUID.compareTo` de
    Java) y `moduleId` según la *collation* de la base de datos. Es determinista para una misma base,
    pero **la app no depende del orden**.
- `reminderSettings`: aparece **siempre** en la raíz tras fusionar: `null` si el usuario nunca las ha
  fijado en el servidor, o el objeto completo con `algorithm`, `hour`, `minute` y `updatedAt`.
- `skipped`: entradas enviadas que no se guardaron, con el motivo. El móvil las quita de su cola de
  pendientes (no las reintenta). El resto de la petición sí se guarda.
  - Orden: primero lo omitido al validar (reglas 4 con UUID inválido y 7) y después los cursos
    inexistentes (regla 4); dentro de cada grupo, en el orden de la petición. La app no depende del
    orden; solo sirve para que la respuesta sea determinista.
  - `courseId`: en lo omitido al validar, tal como llegó (texto, aunque no sea un UUID). En los cursos
    inexistentes, en forma canónica (UUID en minúsculas), y **una sola vez** aunque la petición lo
    repita (la regla 9 ya los ha fusionado). La app usa los ids que le da el servidor, que ya van en
    minúsculas.
  - Sin `moduleId` (la clave no aparece, no vale `null`): se omitió la **inscripción entera** con sus
    módulos. Con `moduleId` (tal como llegó): se omitió **solo ese módulo**; la inscripción y sus otros
    módulos sí se guardaron.

## Reglas

1. **Fusión = unión.** Lo enviado se añade a lo que ya hay; nunca se borra nada. `pause`, `reminder` y
   `reminderSettings` son un solo valor (por inscripción o por usuario): se sustituyen según las reglas 11,
   12 y 13.
2. **Idempotente:** mandar lo mismo dos veces deja el mismo estado (y la misma respuesta).
3. **Gana la fecha más antigua** (`enrolledAt` y cada `masteredAt`): es cuándo pasó por primera vez,
   desde cualquier móvil.
4. **Curso inexistente o `courseId` que no es un UUID** → la inscripción entera va a `skipped` con
   `COURSE_NOT_FOUND`; no bloquea lo demás.
5. **El `moduleId` no se comprueba** contra el contenido del curso: los ids son estables entre
   versiones, y uno que el autor haya quitado (`REMOVED_IDS`) simplemente deja de contar en la app.
6. **400 `MALFORMED_BODY`** solo si el cuerpo no tiene la forma de arriba: cuerpo vacío o JSON roto;
   texto sobrante tras el JSON; una clave repetida en cualquier objeto (también en un campo ignorado);
   falta `enrollments`, `reminderSettings` o una clave de una entrada, o vale `null` sin poder (ver «Cuerpo
   de la petición»); tipos equivocados (un número donde va texto, un texto o decimal donde va entero, un
   objeto donde va una lista…); una fecha que no cumple lo de «Cuerpo de la petición»; UTF-8 inválido o con
   BOM; un `reminderSettings` con algoritmo desconocido u hora/minuto fuera de rango; o un recordatorio que
   incumple la regla 10, aunque su curso fuera a ir a `skipped`. Los problemas de valor de las reglas 4 y 7
   van a `skipped`.
7. **`moduleId` vacío o solo espacios** → ese módulo va a `skipped` con `REQUIRED` (y su `moduleId`);
   el resto de la inscripción se guarda.
8. **Fechas pasadas por naturaleza** (`enrolledAt`, `masteredAt`, `pause.updatedAt`,
   `reminderSettings.updatedAt`, `reminder.lastReviewedAt` y `reminder.updatedAt`): si llegan en el futuro
   (reloj del móvil adelantado) se recortan a la hora del servidor y **después** se truncan a microsegundos,
   todo ello **antes** de fusionar. **`reminder.nextDueAt` no se recorta**: es futura por diseño. No hay
   regla para un `masteredAt` anterior a `enrolledAt`: se guardan tal cual.
9. **Repetidos en la misma petición** (inscripción o módulo) se fusionan con las reglas 3, 11 y 12, sin
   error.
10. **Rangos del recordatorio** (los mismos en el servidor, en los `CHECK` de la base de datos y en la
    app): `repetitions >= 0`; `lapses >= 0`; `intervalDays` de 1 a 36 500; `easeFactor >= 1.3` y finito;
    `leitnerBox` de 0 a 4; `fsrsStability` y `fsrsDifficulty` los dos `null` o los dos presentes, con
    `fsrsStability` de 0.01 a 36 500, y `fsrsDifficulty` de 1.0 a 10.0.
11. **Pausa: gana el cambio más reciente.** Cualquier pausa gana a ninguna. Entre dos, la de `updatedAt`
    mayor; en empate exacto queda `paused = true` si alguna de las dos lo es.
12. **Recordatorio: gana el cambio más reciente.** Cualquier recordatorio gana a ninguno. Entre dos, el
    de `updatedAt` mayor; en empate, el de mayor `repetitions + lapses`; si sigue el empate, el que tenga
    `enabled = true`. El recordatorio gana entero: no se mezclan campos de los dos.
    - **Limitación conocida:** si empatan en las tres cosas pero difieren en otros campos, gana el que ya
      estaba (el guardado o, entre repetidos, el primero). En ese caso la fusión **no es conmutativa**.
13. **Preferencias de recordatorios (`reminderSettings`): gana el cambio más reciente.** Cualquier valor
    gana a `null`, y `null` frente a `null` da `null`. Entre dos ajustes, gana el de `updatedAt` mayor (`>`).
    En empate exacto de `updatedAt`, desempata la clave natural `(algorithm, hour, minute)` ganando la mayor:
    `algorithm` en orden lexicográfico (`"SM2" > "LEITNER" > "FSRS"`), y `hour` y `minute` numéricamente.
    Al ser un orden total sobre todos los campos, la fusión es determinista, conmutativa e idempotente.

**En la app (ediciones en vuelo):** un cambio local hecho mientras viaja la petición queda pendiente para
el siguiente `sync`. La app solo quita la marca de pendiente si el `updatedAt` local sigue siendo el que
envió. Si lo que devuelve el servidor gana según las reglas 11, 12 o 13, sobrescribe el valor local y quita
la marca; si gana el local, no toca ni el valor ni la marca.

## Baja de un curso (`DELETE /api/progress/enrollments/{courseId}`)

Ruta independiente para darse de baja explícitamente de un curso; `POST /api/progress/sync` mantiene
intacta su semántica de unión sin borrados.

- **Petición:** cabecera obligatoria `Authorization: Bearer <token>`. Sin cuerpo (si se enviara
  alguno, el servidor no lo lee). `{courseId}` debe ser un UUID en forma canónica
  (`8-4-4-4-12` dígitos hexadecimales, mayúsculas o minúsculas; formas abreviadas como `1-2-3-4-5`
  se rechazan).
- **`204 No Content`** (cuerpo vacío): la inscripción del usuario autenticado en `{courseId}` y
  todos sus módulos dominados (`mastered_modules`), su pausa y su recordatorio (`course_reminders`)
  han quedado eliminados. PostgreSQL borra en cascada lo que cuelga de la inscripción.
- **`401 Unauthorized`:** mismo formato de errores que `sync` (`field: "authorization"`,
  `code: "UNAUTHENTICATED"` y cabecera `WWW-Authenticate: Bearer`).
- **`404 Not Found`:** `{ "errors": [ { "field": "courseId", "code": "COURSE_NOT_FOUND", "message": … } ] }`
  cuando `{courseId}` **no es un UUID canónico**.
- La app trata cualquier estado que no sea `204` ni `401` (`404`, `5xx`, …) como fallo del servidor.

### Reglas de la baja

1. **Idempotente:** si el usuario ya no estaba inscrito en `{courseId}` —o si el UUID válido no
   corresponde a ningún curso existente— responde igualmente `204 No Content` y no modifica nada.
2. **Aislamiento estricto por usuario y curso:** el usuario es siempre el de la sesión. Solo borra la
   fila `(user_id, course_id)` de ese usuario y ese curso; nunca afecta a otros cursos del mismo
   usuario ni a las inscripciones de otros usuarios en ese curso.
3. **Alcance del borrado:** borra únicamente `enrollments` y, por `ON DELETE CASCADE`, sus
   `mastered_modules` y `course_reminders` (la pausa son columnas de `enrollments`). No borra entregas
   con foto (`submissions`), cursos ni usuarios.
4. **Reinscripción limpia:** tras la baja, volver a sincronizar ese curso con
   `POST /api/progress/sync` empieza desde cero, sin módulos dominados, pausa, recordatorio ni fechas
   anteriores.

## Decisiones (antes «abierto»)

- **Pausa y recordatorios (2026-12-20):** viajan dentro de cada inscripción, en la misma ruta y la misma
  transacción (D1); rangos y fechas, reglas 8 y 10 (D2); fusión, reglas 11 y 12 (D3). Las fechas pasan de
  redondearse a truncarse a microsegundos.
- **Tarea 1 (2026-11-24):** UUID inválido y `moduleId` vacío (reglas 4, 6 y 7, y la forma de
  `skipped`), fechas futuras (regla 8) y repetidos en la misma petición (regla 9).
- **Tarea 3 (2026-11-24):**
  - Límites: ninguno propio; basta el de 2 MiB (413). Un máximo que rechazara la petición entera
    bloquearía la cola de pendientes de la app.
  - Orden de la respuesta: el de «Respuesta 200»; la app no depende de él.
  - Sin códigos de error nuevos: `MALFORMED_BODY`, `UNAUTHENTICATED`, `COURSE_NOT_FOUND` y `REQUIRED`
    ya existían.
  - Lectura estricta del cuerpo (regla 6): campos desconocidos ignorados, `mastered` obligatorio, año
    0001–9999, clave repetida y BOM rechazados.
- **Parte A · Baja de curso (2026-11-28):**
  - `POST /api/progress/sync` no cambia; la baja se añade como `DELETE /api/progress/enrollments/{courseId}`
    en línea (ver `docs/tareas/ficha-e-inscripcion-curso.md`, decisiones 2, 3 y 5).
  - `{courseId}` fuera del formato UUID canónico (`8-4-4-4-12` hex) responde `404` con
    `field: "courseId"` y `code: "COURSE_NOT_FOUND"` (coherente con las rutas de cursos y sin
    códigos de error nuevos).
  - Un UUID canónico válido no inscrito o de un curso inexistente responde `204` (idempotente).
