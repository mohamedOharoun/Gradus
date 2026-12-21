# Especificación — Gradus

Borrador v0.1 · noviembre de 2026.

Este documento dice **qué** hace la app. El **cómo** trabajamos está en `../AGENTS.md` y cada
funcionalidad grande tiene su documento en `docs/tareas/`. Si algo cambia, se actualiza aquí.

## 1. Qué es Gradus

Una app Android para aprender por dominio. Los instructores publican cursos estructurados como
grafos de módulos; los estudiantes los descargan y los estudian sin conexión. Un módulo se
desbloquea cuando se dominan sus prerrequisitos, y los repasos espaciados evitan olvidar lo dominado.

## 2. Usuarios

- **Estudiante:** busca cursos, se inscribe, estudia respondiendo preguntas y repasa.
- **Instructor:** crea cursos (normalmente con ayuda de un LLM) y los sube.
- Una misma cuenta puede hacer las dos cosas.

## 3. Glosario

- **Curso:** conjunto de módulos, guardado como JSON (formato en §6).
- **Módulo:** unidad de aprendizaje; es un nodo del grafo. Tiene una parte formativa (lecciones y
  ejercicios intercalados) y una reserva de ejercicios de repaso.
- **Prerrequisito:** una arista A → B significa «hay que dominar A antes de B».
- **Prueba de dominio:** ejercicios sorteados de la reserva de un módulo; superarla lo da por dominado.
- **Estados de un módulo:**
  - **dominado:** el estudiante ya lo sabe.
  - **frontera:** desbloqueado pero sin dominar; es lo que toca estudiar.
  - **bloqueado:** le faltan prerrequisitos.
- **Repaso:** ejercicio de la reserva de un módulo ya dominado, programado para no olvidarlo.
- **Etiqueta:** palabra clave de un curso (por ejemplo, `#grafos`) para buscar y filtrar.

## 4. Reglas del motor de aprendizaje

1. El grafo de un curso no puede tener ciclos. Un curso con ciclos no se importa.
2. Un módulo se desbloquea cuando **todos** sus prerrequisitos están dominados.
3. Un módulo está dominado cuando se supera su **prueba de dominio**: se sortean `questions`
   ejercicios de su reserva y hay que acertar al menos `minCorrect`. Los valores los fija el curso
   (con un valor por defecto y, si hace falta, uno propio por módulo); ver §2.6 y §5 de
   `backend/docs/especificacion-cursos-v1.md`. El modelo va detrás de una interfaz para poder
   cambiarlo más adelante (por ejemplo, por BKT).
4. Hoy se guardan por cuenta en Room (`ProgressDatabase` v6) las inscripciones, el **hecho** «módulo
   dominado en la fecha Y» (no se recalcula si el autor cambia `minCorrect`), la pausa de cada
   curso, los recordatorios, las preferencias de recordatorios por cuenta (algoritmo y hora
   preferida) y los borradores locales de cursos; el progreso —incluidas la pausa, los
   recordatorios por curso y esas preferencias de recordatorios— se sincroniza con el servidor
   mediante `POST /api/progress/sync` y WorkManager en segundo plano, y la baja de un curso se
   ejecuta en línea con `DELETE /api/progress/enrollments/{courseId}`. Sigue pendiente el registro
   inmutable de cada respuesta individual (pregunta, acierto, fecha): servirá para los repasos por
   módulo, sin atarlo a SM-2 (ver `tareas/seguimiento-progreso.md`).
5. Si se falla el repaso de un módulo dominado, se marca como «necesita repaso», pero **no** se
   vuelven a bloquear los módulos que dependen de él. *(Decisión provisional.)*
6. Las tarjetas autoevaluadas (cuando existan, ver §7) cuentan para los repasos, pero no para
   desbloquear módulos.
7. Hoy hay recordatorios **por curso** y preferencias **por cuenta** (`tareas/recordatorios.md`,
   `tareas/sincronizacion-recordatorios.md` y
   `tareas/sincronizacion-preferencias-recordatorios.md`):
   - Los activa el estudiante y se sincronizan entre dispositivos junto con la pausa del curso y
     las preferencias de recordatorios (algoritmo y hora preferida) en `POST /api/progress/sync`
     (activado/desactivado, próxima fecha, historial SM-2/Leitner/FSRS, algoritmo y hora; fusión
     *last-write-wins*, donde algoritmo y hora viajan como una sola unidad y gana entera la edición
     más reciente).
   - El algoritmo (SM-2, Leitner o FSRS) y la hora preferida se eligen en Ajustes y se guardan por
     cuenta (se comparten entre dispositivos y no se mezclan entre cuentas en el mismo móvil).
   - Con el recordatorio activado, la fecha se recalcula sola al terminar un módulo (con prueba de
     dominio, se apruebe o no, o sin ella), sin botones de autoevaluación. Aprobar antes de que
     venza no la mueve (salvo en la primera práctica); suspender nunca la retrasa.
   - Cambiar de algoritmo no mueve las fechas ya programadas: se usa desde la siguiente práctica.
     Cambiar la hora sí mueve las que aún no han vencido.
   - Los repasos por módulo (puntos 5 y 6) siguen sin hacerse.

## 5. Pantallas

El diseño de referencia es el Figma «Dominio · Pantallas principales».

**Sin sesión:**

- **Bienvenida:** grafo de ejemplo, «Crear cuenta», «Iniciar sesión» y «Explorar cursos sin
  cuenta» (abre Buscar sin sesión para recorrer el catálogo).
- **Registro en tres pasos:**
  - **Nombre:** al menos 2 caracteres.
  - **Correo:** con formato válido.
  - **Contraseña:** mínimo 8 caracteres, con letra y número y con un carácter especial. Hay que
    escribirla dos veces y aceptar los términos.
  - Indicador de pasos con puntos y líneas.
  - Los datos ya añadidos aparecen como chips editables.
  - «Siguiente» en los pasos 1 y 2; deslizador «Desliza para registrarte» en el 3.
- **Inicio de sesión:** correo y contraseña, «¿Has olvidado tu contraseña?» y enlace a crear cuenta.

**Con sesión** (barra inferior: Inicio, Buscar, Mis cursos, Ajustes):

- **Inicio:** saludo, «Recordatorios de hoy» (solo los cursos que ya toca repasar), «Continúa donde
  lo dejaste» (con el próximo recordatorio del curso si está activo), «Tus cursos» con su
  porcentaje y «Cursos pausados». Un curso pausado abre su ficha; los demás, su camino.
- **Buscar:**
  - Búsqueda por título o descripción mientras se escribe, con el número de resultados.
  - Cada tarjeta muestra la valoración media y el número de valoraciones (o «Sin valoraciones»),
    el creador y la fecha de publicación, y el badge «Inscrito» si el usuario ya lo está. Si
    cambia la valoración en la ficha, Buscar la muestra actualizada al volver.
  - Orden por fecha o por valoración (media bayesiana; los cursos sin valoraciones van siempre
    al final), con dirección ↓/↑. Por defecto, los más recientes primero; no hay orden por
    relevancia.
  - Filtros en una hoja inferior: etiquetas (varias), creador y fecha de publicación
    (cualquiera, último mes, último año). «Restablecer» conserva el texto y el orden.
  - Etiquetas: un campo # con sugerencias del catálogo y su número de cursos (solo se pueden
    elegir etiquetas que existen), «Tus etiquetas» a un toque o, si no hay ninguna guardada, un
    enlace para personalizarlas que vuelve a la hoja abierta.
  - Los filtros activos se ven como chips que se pueden quitar.
  - **Sin cuenta** (`tareas/explorar-sin-cuenta.md`): se abre desde Bienvenida con botón atrás, sin
    barra inferior y sin «Tus etiquetas» ni el enlace para personalizarlas en filtros; la búsqueda,
    el orden y el resto de filtros funcionan igual.
- **Mis cursos** (`tareas/subida-cursos.md`, `tareas/mejoras-mis-cursos.md`):
  - Cursos **creados** por el usuario (publicados y borradores locales) ordenados por última
    actividad, con el más reciente arriba y una sola tarjeta por curso (si un curso publicado tiene
    borrador de nueva versión, muestra su estado y «Publicada: versión N»). Las tarjetas con curso
    publicado muestran su valoración («★ 4,6 (12)» / «Sin valoraciones») y el botón «Ver
    opiniones», que abre la ficha en la pestaña Opiniones.
  - «Subir curso» es la acción principal y «Ver la guía para crear cursos con IA >» un enlace
    secundario que abre la guía real sin barra inferior (pasos del flujo, prompt v1 listo para
    copiar y resumen de las reglas clave del formato).
  - Subida en dos pasos desde un fichero `.json` del móvil (selector del sistema, sin permisos,
    hasta 2 MiB): primero valida contra el servidor y, si no hay errores, habilita «Publicar».
    En una nueva versión, la validación muestra antes de publicar avisos como `REMOVED_IDS`
    (módulos o ejercicios eliminados).
  - Cuatro estados: **Publicado**, **Aceptado** (listo para publicar), **Pendiente** (en espera de
    red para validarse o publicarse en segundo plano) y **Rechazado** (con errores de validación).
  - Los borradores se guardan localmente por cuenta en Room (`ProgressDatabase` v6, con el JSON
    como fichero privado), se completan en segundo plano con WorkManager al recuperar la conexión
    (con aviso en pantalla si falta red o caduca la sesión) y se borran al eliminar la cuenta.
  - Filtro desplegable por estado con contadores (conservado entre pestañas), papelera con
    confirmación para descartar borradores y hoja inferior de motivos/avisos con «Copiar informe».
- **Ajustes:**
  - Perfil (nombre y correo) y cambio de contraseña.
  - Modo oscuro e idioma *(del dispositivo)*.
  - Etiquetas preferidas *(del dispositivo)*: se ofrecen a un toque en los filtros de Buscar.
  - Recordatorios *(por cuenta, sincronizados)*: algoritmo de repaso y hora preferida.
  - Cerrar sesión y eliminar cuenta.

**Dentro de un curso** (sin barra inferior; ver `tareas/ficha-e-inscripcion-curso.md`,
`tareas/camino-curso-y-ejercicios.md` y `tareas/cursos-backend-app.md`):

- **Ficha del curso** (`tareas/ficha-e-inscripcion-curso.md`):
  - Al pulsar un curso en **Buscar**, se abre su ficha con dos pestañas, «Sobre el curso» y
    «Opiniones», y tres estados:
    - **Sin cuenta** (`tareas/explorar-sin-cuenta.md`): botón inferior fijo **«Inicia sesión para
      inscribirte»** (lleva a Inicio de sesión; volver atrás regresa a la ficha y, tras iniciar
      sesión, se entra en Inicio sin volver al curso), pestaña «Opiniones» en solo lectura y sin
      menú `⋮`, recordatorio ni tarjeta de valoración.
    - **No inscrito:** cabecera tintada con título, autor, número de módulos y fecha de
      publicación; cuerpo con descripción, lista «Qué aprenderás» (módulos en orden de aprendizaje)
      y etiquetas del curso como chips al final; y botón inferior fijo **«Inscribirse al curso»**.
      Al inscribirse se guarda en Room, se solicita sincronización y precarga de la copia local, y
      la pantalla cambia automáticamente al estado inscrito.
    - **Ya inscrito:** cabecera tintada con menú `⋮`, fecha de publicación y bloque de progreso
      (porcentaje, barra lineal y «X de Y módulos dominados»; si el curso tiene al menos un módulo y
      todos están dominados, muestra **«✓ Completado»**), mismo cuerpo y botón inferior fijo
      **«Ir al curso →»** (también cuando está completado).
  - El menú `⋮` ofrece **«Pausar curso»** y **«Darse de baja»**. Pausar silencia sus recordatorios y
    lo mueve a «Cursos pausados» sin perder progreso; la opción pasa a **«Reanudar curso»** y la ficha
    muestra «Pausado».
  - Tarjeta **«Recordarme este curso»** (con icono de campana), solo si está inscrito, con la
    próxima fecha y, cuando muestra una fecha (pendiente o programado), la línea **«Cambiar en
    Ajustes ›»** para ir a la pestaña Ajustes. En Android 13 o posterior pide permiso de
    notificaciones al activarla; sin permiso, el recordatorio sigue activo y se ve en Inicio.
  - **«Darse de baja»** (en línea, con diálogo destructivo de confirmación): confirma contra el
    servidor (`DELETE /api/progress/enrollments/{courseId}`), borra la inscripción, los módulos
    dominados, la pausa y el recordatorio de esa cuenta en servidor y móvil (sin borrar notas con
    cámara, entregas con foto ni la copia local del curso) y devuelve la ficha al estado no
    inscrito. Si no hay conexión o el servidor falla, avisa dentro del diálogo y no borra nada.
- **Camino del curso:**
  - Para empezar a estudiar hace falta inscribirse desde la ficha del curso. Sin inscripción, el
    camino sirve solo de vista previa (tocar un módulo avisa y no abre la práctica).
  - El curso se descarga del servidor al abrirlo (y en segundo plano al inscribirse) y se guarda una
    copia local en Room; con red siempre prevalece el servidor, y sin conexión se abre desde la copia.
    Mientras carga, una rueda; si falla y no hay copia, el motivo (no existe, sin conexión, formato
    más nuevo que la app o fallo del servidor) y, si sirve, «Reintentar».
  - Los módulos, de arriba abajo, unidos por líneas a sus prerrequisitos. Si una fila solo
    tiene un módulo, el camino hace zigzag; como mucho caben 3 por fila.
  - Cada módulo tiene color e icono según su estado: dominado (morado, ✓), frontera (naranja, ▶)
    y bloqueado (gris, 🔒). Las líneas hacia un módulo desbloqueado son llenas y moradas; hacia
    uno bloqueado, discontinuas y grises.
  - Cabecera con el título, el progreso («3 de 10 dominados»), un botón `ⓘ` para abrir la ficha del
    curso y una píldora clicable (que también abre la ficha) con el estado de pausa o el próximo
    recordatorio: la pausa manda sobre el recordatorio y, si el curso no está pausado y el
    recordatorio está desactivado, la píldora no aparece.
  - Tocar un módulo bloqueado dice qué falta para desbloquearlo. Tocar uno de la frontera o
    dominado abre su **hoja**: su título, su estado, «Estudiar» (o «Repasar» si ya está dominado) y
    «Mis notas · N». Al dominar un módulo o guardar una nota, el camino se actualiza solo.
- **Estudiar un módulo:**
  - **Parte formativa:** sus pasos en orden, con una barra de progreso («Paso 2 de 5»).
    - Lección: texto en Markdown básico (negrita, cursiva, código, párrafos y listas) y «Continuar».
    - Ejercicio: «Comprobar»; después, el resultado (con la solución si se falla), la
      **explicación** del autor y «Continuar». Fallar aquí no impide seguir.
    - Tarea con foto: se resuelve en papel y se entrega una foto (ver «Ejercicio con foto» abajo).
  - **Prueba de dominio:** una pantalla dice cuántas preguntas hay y cuántas hay que acertar
    («Empezar la prueba» o «Ahora no»). Las preguntas se sortean de la reserva y se responden igual
    que los ejercicios.
  - **Resultado:** «¡Módulo dominado!» (y se desbloquea lo que dependía de él) o «Te faltó 1 para
    aprobar», con «Repetir la prueba» (otro sorteo, sin repetir las lecciones) y «Volver al camino».
  - Un módulo sin reserva termina tras sus pasos, sin prueba.
  - Tipos de ejercicio: opción única, selección múltiple, emparejar y, solo en la parte formativa,
    la tarea con foto (§7).

- **Notas con cámara** (`tareas/notas-camara.md`): fotos de los apuntes de papel, guardadas junto al
  módulo al que pertenecen.
  - «Mis notas» de un módulo: las fotos en cuadrícula, la más reciente primero, con su fecha
    («24 nov»). «Hacer foto» y «De la galería» (el selector de fotos de Android, sin permisos).
  - Hacer foto: la cámara dentro de la app (CameraX). El permiso se pide al pulsar; si se deniega,
    se explica para qué hace falta y, si ya no se puede volver a pedir, se ofrece abrir los ajustes.
    Después se revisa la foto: «Repetir» o «Guardar», con un pie opcional de hasta 100 caracteres.
  - Ver una nota: a pantalla completa, con zoom (pellizcar o doble toque), su fecha y su pie.
    «Eliminar» pide confirmación; no hay papelera.
  - Las fotos se quedan en el móvil (no se suben al servidor) y son del móvil, no de la cuenta.
    TalkBack lee cada foto con su fecha y su pie.

- **Ejercicio con foto** (`tareas/ejercicio-foto.md`; contrato en `backend/docs/api-entregas.md`): un
  paso del módulo que se resuelve en papel; el alumno le hace una foto y la **entrega** al servidor,
  donde queda **pendiente de revisión** (la revisión por el autor del curso es la fase 2).
  - «Hacer foto» (la cámara de la app, sin pie: «Repetir» o «Usar foto») o «De la galería». La foto se
    endereza, se reduce a 2000 px de lado y se envía en JPEG; antes de entregarla se puede cambiar o quitar.
  - «Entregar»: al entregarla se ve «Entregada · pendiente de revisión» y la **solución** del autor, y
    se sigue sin esperar a la revisión. «Entregar otra vez» hace una entrega nueva (cuenta la última).
  - Sin conexión: aviso y «Reintentar» con la misma foto. Si la sesión ha caducado, se pide volver a
    iniciar sesión. Una foto que el servidor no acepta pide otra.
  - «Entregar más tarde»: no bloquea el módulo (sin sesión, sin cámara o en un curso que no está en el
    servidor). La prueba de dominio no depende de la foto: nunca incluye tareas con foto.
  - Las fotos son temporales en el móvil: se borran al entregarlas o al salir del paso. En el servidor
    solo las puede ver quien las subió y se borran con su cuenta.

- **Aviso de recordatorio:** llega hacia la hora preferida. Si toca un solo curso, al tocarlo se
  abre su camino y «atrás» vuelve a Inicio. Si tocan varios, es un solo aviso con la lista y solo
  abre la app.

**Pendiente de diseñar:** repasos por módulo.

## 6. Formato de los cursos

- La definición completa está en `backend/docs/especificacion-cursos-v1.md` (semántica) y en
  `backend/src/main/resources/schemas/course-v1.schema.json` (estructura).
- JSON con un campo `formatVersion` desde la primera versión (hoy, `1`).
- Contiene módulos (id, título, prerrequisitos `requires` y prueba de dominio opcional). Cada módulo
  tiene una parte formativa (`steps`: lecciones y ejercicios) y una reserva (`review`: solo
  ejercicios). Los textos largos admiten Markdown.
- El **validador** es la única fuente de verdad del formato. Comprueba, en este orden:
  1. Sintaxis: UTF-8 y JSON válidos, sin claves repetidas.
  2. Versión del formato y estructura (el schema).
  3. Identidad y referencias: ids únicos, prerrequisitos y opciones que existen.
  4. Grafo: sin ciclos.
  5. Dominio y pedagogía: pruebas de dominio realizables y difíciles de aprobar adivinando.
- **Errores** (bloquean la publicación): por ejemplo, un ciclo o un prerrequisito inexistente.
- **Avisos** (se publica igualmente): por ejemplo, aristas redundantes o una reserva demasiado
  pequeña para reintentar la prueba sin repetir preguntas.
- Los mensajes del validador deben ser claros, para poder pegarlos en un LLM y que corrija el curso.
- Una guía en Markdown, con un curso de ejemplo, explica el formato a los instructores y a sus LLM.

## 7. Tipos de pregunta (primera versión)

Formato v1:

- **Opción única** (`singleChoice`), **selección múltiple** (`multipleChoice`) y **unir parejas**
  (`matching`). En la app, unir parejas se hace tocando uno de cada lado (aparece una flecha entre
  los dos), sin arrastrar; solo es correcta si están bien todas las parejas. Ver
  `tareas/camino-curso-y-ejercicios.md`.
- **Tarea con foto** (`photo`): no se corrige en la app; se entrega como foto pendiente de revisión.
  Solo en la parte formativa (`steps`): en la reserva el validador la rechaza (`PHOTO_IN_REVIEW`). Ver
  `tareas/ejercicio-foto.md`.

Previstos para versiones posteriores del formato:

- **Respuesta corta:** se normaliza quitando espacios, ignorando mayúsculas y unificando Unicode,
  y se compara con una lista de respuestas aceptadas.
- **Numérica:** con tolerancia; acepta tanto «0,5» como «0.5».
- **Ordenar**, incluido Parsons: las líneas se ordenan tocándolas en orden, sin arrastrar.
- **Tarjeta autoevaluada:** para los repasos.

## 8. Requisitos de la asignatura

| Requisito | Cómo lo cumple Gradus |
|---|---|
| Kotlin nativo | App en Kotlin con Jetpack Compose; la lógica, en Kotlin puro |
| API del dispositivo | Cámara (CameraX, dentro de la app) para fotografiar apuntes y asociarlos a módulos, y para entregar los ejercicios con foto |
| SQLite | Room: `ProgressDatabase` v6 (`gradus-progress.db`) para inscripciones, pausa de cursos, recordatorios, preferencias de recordatorios por cuenta (`user_reminder_settings`: algoritmo y hora preferida, con cola de sincronización), módulos dominados por cuenta, copias locales de cursos sin conexión y borradores locales de cursos (con el JSON como fichero privado), y `GradusDatabase` (`gradus.db`) para las notas con cámara (fotos como ficheros; en la base de datos, su ruta, curso, módulo, fecha y pie). Pendiente: registro de respuestas. Además, la sesión se guarda cifrada con DataStore y Android Keystore |
| Backend | Anillo 2: servidor Javalin (Java) con PostgreSQL: cuentas, catálogo, subida validada, descarga, entregas con foto, progreso —inscripciones, módulos dominados, pausa, recordatorios por curso y preferencias de recordatorios por cuenta— (`POST /api/progress/sync` y `DELETE /api/progress/enrollments/{courseId}`) y valoraciones. La app lo llama con Ktor Client desde `sharedLogic` y sincroniza en segundo plano con WorkManager |

## 9. Plan por anillos

1. **Núcleo sin conexión** (compromiso):
   - Registro e inicio de sesión (solo interfaz).
   - Motor de aprendizaje y vista del grafo.
   - Práctica de preguntas.
   - Notas con cámara.
   - Recordatorios.
   - Importar cursos desde un fichero.
2. **Backend mínimo** (objetivo): cuentas reales, catálogo y búsqueda, subida, descarga y valoraciones.
3. **Chat:** fuera de alcance.

## 10. Decisiones abiertas

- ¿Los cursos llevan imágenes (paquete `.zip`) o solo JSON?
- ¿El fallo en un repaso se queda en «necesita repaso» o vuelve a bloquear lo que depende de él?
- ~~¿Cuentas reales con nuestro servidor o con Firebase Authentication?~~ Resuelto: con nuestro
  servidor Javalin (ver `backend/docs/tareas/registro-usuario.md` e `inicio-sesion.md`).
- ~~¿Las etiquetas son una lista cerrada o libres, normalizadas a minúsculas?~~ Resuelto: **libres**.
  Cada curso lleva de 1 a 10, de 1 a 32 caracteres, y se guardan y se muestran tal como las escribió
  el autor. Solo para comparar (repetidas y búsqueda) se normalizan: Unicode NFC, espacios recortados
  y agrupados, y minúsculas. Dos etiquetas que coinciden así dan el aviso `DUPLICATE_TAG`, y filtrar
  por «Grafos» encuentra los cursos con «grafos» (ver `backend/docs/especificacion-cursos-v1.md`
  §2.2 y §3.4).

## 11. Fuera de alcance

- Chat entre estudiantes e instructores.
- Ejecutar código enviado por instructores dentro de la app.
- Versión para iOS, de momento. Es una posibilidad futura: la lógica vive en el módulo
  multiplataforma `sharedLogic` (Kotlin Multiplatform) para poder llevarla a iOS si decidimos hacerla.
