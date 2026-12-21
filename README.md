<!--suppress ALL -->
<p align="center">
  <img src="assets/branding/png/icono/gradus-icono-app-circular.png" alt="Logo de Gradus" width="160" />
</p>

<h1 align="center">Gradus</h1>

<p align="center">
  Aplicación Android para aprender por dominio: cada concepto se desbloquea cuando dominas los anteriores.
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Kotlin-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin" />
  <img src="https://img.shields.io/badge/Android-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Android" />
  <img src="https://img.shields.io/badge/Jetpack%20Compose-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose" />
  <img src="https://img.shields.io/badge/Java%2025-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white" alt="Java 25" />
  <img src="https://img.shields.io/badge/PostgreSQL-4169E1?style=for-the-badge&logo=postgresql&logoColor=white" alt="PostgreSQL" />
</p>

<p align="center">
  <a href="https://github.com/mohamedOharoun/Gradus/actions/workflows/ci.yml">
    <img src="https://github.com/mohamedOharoun/Gradus/actions/workflows/ci.yml/badge.svg?branch=main" alt="Tests" />
  </a>
</p>

---

## Índice

1. [Descripción y objetivos](#descripción-y-objetivos)
2. [Autores](#autores)
3. [Distribución de tareas y aportaciones individuales](#distribución-de-tareas-y-aportaciones-individuales)
4. [Funcionalidades](#funcionalidades)
5. [Capturas](#capturas)
6. [Tecnologías](#tecnologías)
7. [Arquitectura](#arquitectura)
8. [Configuración, compilación y ejecución](#configuración-compilación-y-ejecución)
9. [Servicios y despliegue](#servicios-y-despliegue)
10. [Demostración](#demostración)
11. [Valoración del trabajo realizado](#valoración-del-trabajo-realizado)
12. [Documentación](#documentación)
13. [Recursos, librerías y licencias](#recursos-librerías-y-licencias)

---

## Descripción y objetivos

Gradus aplica el **aprendizaje por dominio** (*mastery learning*): no se avanza a un tema nuevo hasta
dominar los que necesita. Cada curso es un **grafo de módulos**; un módulo se desbloquea cuando se
superan las **pruebas de dominio** de todos sus prerrequisitos.

**Público objetivo:** estudiantes que quieren aprender un tema paso a paso, sin lagunas, y autores
(profesores o compañeros) que quieren publicar cursos con esa estructura.

**Objetivos:**

- Ofrecer un recorrido completo: descubrir un curso, inscribirse, estudiar sus módulos en orden y
  demostrar que se dominan.
- Hacer visible el progreso: el camino del curso enseña qué está dominado, qué toca y qué falta.
- Permitir que cualquiera publique cursos, validados en el servidor para que siempre se puedan
  completar (sin ciclos, con preguntas suficientes y difíciles de aprobar al azar).
- Funcionar también sin conexión con lo ya descargado.

## Autores

Grupo de la asignatura *Programación de Aplicaciones Móviles Nativas* (ULPGC, curso 2026-27):

- **Mohamed O. Haroun Zarkik** · [@mohamedOharoun](https://github.com/mohamedOharoun)
- **Joel Santana Alemán** · [@JoelSantanaAleman](https://github.com/JoelSantanaAleman)

## Distribución de tareas y aportaciones individuales

El trabajo se repartió por funcionalidades completas, de modo que cada integrante se encargaba de
una funcionalidad de principio a fin (servidor, lógica y pantallas) cuando era posible. Las
decisiones de cada tarea se acordaban entre los dos antes de implementarlas.

### Mohamed O. Haroun Zarkik

- Estructura del proyecto con Kotlin Multiplatform y el módulo de lógica compartida.
- Servidor: registro, inicio de sesión y sesiones; validación, publicación, catálogo y búsqueda de
  cursos; progreso y sincronización; valoraciones y opiniones. Colección de pruebas de la API.
- Aplicación: búsqueda con filtros y su mejora posterior; inscripción, progreso sin conexión y
  sincronización con WorkManager; sesión cifrada; pestaña «Mis cursos», subida de cursos,
  valoraciones, «Ver opiniones» y guía real de IA; ficha del curso con inscripción y baja;
  valoraciones y opiniones; recordatorios, pausa de cursos, sus mejoras de interfaz y su
  sincronización por cuenta (Room v5 y v6); corrección del cierre de sesión al eliminar cuenta y
  exploración sin cuenta (modo invitado).
- Especificación del formato de los cursos, contratos de la API y la mayoría de los documentos de
  tarea.

### Joel Santana Alemán

- Diseño visual: tema, colores, tipografía, modo oscuro y logotipo.
- Pantallas de bienvenida, registro e inicio de sesión, y su conexión real con el servidor.
- Barra de navegación, pantalla de Inicio y primera versión de la ficha del curso.
- Ajustes: idioma, modo oscuro, edición del perfil, cambio de contraseña, cierre de sesión y
  eliminación de la cuenta.
- Notas con la cámara (CameraX) y ejercicios con foto, incluidas las entregas en el servidor y su
  contrato de API.
- Versión para Windows del script que arranca el entorno local, integración continua con GitHub
  Actions, imagen Docker del servidor y despliegue en Render (desde `main`) con la base de datos en
  Neon.
- Curso de ejemplo para la demostración, nombre e icono definitivos de la aplicación y README del
  repositorio.

### Trabajo conjunto

Ambos integrantes participaron en la especificación general de la aplicación, en las normas del
proyecto, en las decisiones de cada tarea, en las pruebas manuales en el emulador y en las fusiones
de las ramas.


## Funcionalidades

| Área | Qué se puede hacer |
|---|---|
| Cuenta | Registro en tres pasos, inicio de sesión, editar el nombre, cambiar la contraseña y eliminar la cuenta. La sesión se guarda cifrada |
| Descubrir | Buscar cursos por texto, filtrar por etiquetas y fecha, ordenar, y explorar el catálogo sin cuenta |
| Ficha del curso | Descripción, módulos, etiquetas, valoraciones y opiniones de otros alumnos |
| Inscripción | Inscribirse y darse de baja; el curso se descarga para usarlo sin conexión |
| Camino del curso | Grafo de módulos con su estado: dominado, frontera o bloqueado. Al tocar uno bloqueado, dice qué falta |
| Estudiar | Lecciones en Markdown y ejercicios de elección única, elección múltiple y emparejar, con explicación tras cada respuesta |
| Prueba de dominio | Preguntas sorteadas de la reserva del módulo; al superarla se desbloquea lo que dependía de él |
| Ejercicio con foto | Se resuelve en papel y se entrega una foto (cámara o galería) para que la revise el profesor |
| Notas con cámara | Fotos de los apuntes de cada módulo, con pie, zoom y borrado |
| Inicio y Mis cursos | «Continúa donde lo dejaste», progreso de cada curso y cursos en pausa |
| Recordatorios | Notificaciones por curso, con hora preferida y algoritmo de repaso (SM-2, Leitner o FSRS) |
| Publicar cursos | Subir un curso en JSON desde la app; el servidor lo valida y explica cada error o aviso |
| Ajustes | Modo oscuro, idioma (español o inglés) y etiquetas preferidas |
| Sin conexión | Lo descargado se sigue pudiendo estudiar; los errores de red ofrecen «Reintentar» |

## Capturas

| Bienvenida | Inicio | Buscar |
|:---:|:---:|:---:|
| <img src="docs/capturas/bienvenida.png" alt="Pantalla de bienvenida" width="220" /> | <img src="docs/capturas/inicio.png" alt="Inicio con un curso en curso" width="220" /> | <img src="docs/capturas/buscar.png" alt="Búsqueda de cursos" width="220" /> |

| Camino del curso | Lección | Ajustes (modo oscuro) |
|:---:|:---:|:---:|
| <img src="docs/capturas/camino.png" alt="Camino de módulos de un curso" width="220" /> | <img src="docs/capturas/leccion.png" alt="Lección de un módulo" width="220" /> | <img src="docs/capturas/ajustes-oscuro.png" alt="Ajustes en modo oscuro" width="220" /> |

## Tecnologías

### App Android

| Herramienta | Versión |
|---|---|
| Kotlin (con Kotlin Multiplatform para la lógica) | 2.4.21 |
| Android Gradle Plugin / Gradle | 9.5.3 / 9.6.0 |
| `minSdk` / `targetSdk` / `compileSdk` | 29 (Android 10) / 37 / 37 |
| Jetpack Compose (BOM) + Material 3 | 2026.02.01 |
| Navigation Compose | 2.10.2 |
| Lifecycle (ViewModel) | 2.11.0 |
| Kotlin Coroutines / Serialization | 1.11.0 / 1.11.0 |
| Ktor Client (red) | 3.6.1 |
| Room (SQLite) | 2.8.5 |
| DataStore + Android Keystore (sesión cifrada) | 1.3.0 |
| WorkManager (recordatorios y sincronización) | 2.12.0 |
| CameraX | 1.7.0 |

### Servidor

| Herramienta | Versión |
|---|---|
| Java | 25 |
| Maven | 3.9 o superior |
| Javalin (HTTP) | 7.2.4 |
| Jackson | 2.22.4 |
| networknt json-schema-validator | 2.0.8 |
| PostgreSQL (driver JDBC 42.7.14) | 18 |
| JUnit Jupiter | 6.1.3 |
| Docker y Docker Compose v2 | — |

## Arquitectura

```mermaid
flowchart LR
    subgraph app["app (Android)"]
        UI["Pantallas Compose<br/>ui/screens, ui/components"]
        VM["ViewModels<br/>StateFlow"]
        DATA["data/<br/>Room, DataStore, WorkManager, CameraX"]
    end
    subgraph shared["sharedLogic (Kotlin Multiplatform)"]
        DOM["Dominio en Kotlin puro<br/>modelo, reglas, casos de uso"]
        PORTS["Puertos<br/>interfaces"]
        NET["Cliente HTTP<br/>Ktor"]
    end
    subgraph backend["backend (Java 25)"]
        WEB["web<br/>Javalin"]
        APP["application<br/>casos de uso"]
        BDOM["domain<br/>validación de cursos"]
        INFRA["infrastructure<br/>JDBC"]
    end
    DB[("PostgreSQL")]

    UI -- eventos --> VM
    VM -- estado --> UI
    VM --> DOM
    DOM --> PORTS
    DATA -. implementa .-> PORTS
    NET -. implementa .-> PORTS
    NET -- "HTTPS / JSON" --> WEB
    WEB --> APP --> BDOM
    APP --> INFRA --> DB
```

- **app**: la interfaz en Jetpack Compose sigue **MVVM**. Cada pantalla recibe el estado y avisa de
  los eventos con lambdas (*state hoisting*); el ViewModel expone un `StateFlow` y llama a la lógica.
  `data/` contiene las implementaciones de Android (Room, DataStore, WorkManager, CameraX) y
  `AppContainer` las conecta (inyección de dependencias manual).
- **sharedLogic**: toda la lógica en Kotlin puro (validaciones, grafo de módulos, prueba de dominio,
  progreso y sincronización), sin dependencias de Android, para poder probarla en la JVM y
  reutilizarla en iOS. Define **puertos** (interfaces como `EnrollmentStore` o `ProgressStore`) que la
  app implementa con Room y el cliente Ktor implementa contra el servidor: **puertos y adaptadores**.
- **backend**: servidor REST por capas (`web` → `application` → `domain` ← `infrastructure`). El
  dominio no depende de Javalin ni de la base de datos; la validación de cursos va en cinco capas
  (sintaxis, formato, referencias, grafo y pedagogía).
- **Asincronía**: corrutinas y `Flow` en toda la app; las operaciones de red y de base de datos se
  ejecutan fuera del hilo principal, y WorkManager se encarga de lo que debe sobrevivir al cierre de la app.

La estructura detallada y los patrones de cada pieza están en [`docs/`](docs/).

```
Gradus_PAMN/
├── app/            App Android (Compose): ui/, data/, MainActivity
├── sharedLogic/    Lógica compartida (KMP): commonMain/ y sus tests en commonTest/
├── backend/        Servidor Java 25 + Javalin + PostgreSQL (Docker)
├── docs/           Especificación, arquitectura, documentos de tarea y capturas
├── assets/         Kit de marca: logos e icono de la app
└── .github/        CI con GitHub Actions
```

> `androidApp/`, `iosApp/` y `sharedUI/` vienen de la plantilla de Kotlin Multiplatform y todavía no se usan.

## Configuración, compilación y ejecución

### Requisitos

- **Android Studio** compatible con AGP 9.5 y un emulador o un móvil con **Android 10 o superior**.
- **JDK 25** (Gradle y Maven lo usan; revisa `JAVA_HOME`).
- **Maven 3.9** o superior.
- **Docker** con Compose v2, para la base de datos local.

### 1. Clonar

```bash
git clone https://github.com/mohamedOharoun/Gradus.git
cd Gradus
```

### 2. Servidor en local

```bash
cd backend
cp .env.example .env     # solo la primera vez: pon tu usuario y contraseña de la base de datos local
./gradus.sh              # Linux y macOS
.\gradus.ps1             # Windows (PowerShell)
```

El script arranca PostgreSQL en Docker, aplica las migraciones pendientes (`backend/db/init/`),
conecta el emulador con `adb reverse tcp:7070 tcp:7070` y deja el servidor en
`http://localhost:7070`. Otros comandos: `db` (solo la base de datos), `test` y `reset`.
Más detalles en [`backend/README.md`](backend/README.md).

### 3. App

Abre la carpeta del proyecto en Android Studio y elige la variante en
**Build → Select Build Variant**:

| Variante | Servidor | Para qué |
|---|---|---|
| `debug` | `http://localhost:7070` (el servidor del paso 2) | Desarrollar |
| `release` | `https://gradus-backend-7xfh.onrender.com` | Probar la app publicada, sin servidor local |

Desde la terminal:

```bash
./gradlew :app:installDebug        # instala la versión debug en el emulador o móvil conectado
./gradlew :app:assembleRelease     # genera app/build/outputs/apk/release/app-release.apk
```

La versión `release` se firma con la clave de depuración para poder instalarla en cualquier móvil;
no está pensada para Google Play.

### 4. Tests

```bash
./gradlew :sharedLogic:testAndroidHostTest   # lógica compartida (kotlin.test)
./gradlew :app:testDebugUnitTest             # tests JVM de la app
./gradlew :app:connectedDebugAndroidTest     # tests de interfaz (necesita emulador)
cd backend && mvn test                       # servidor (JUnit)
```

GitHub Actions pasa en cada push y pull request los de `sharedLogic`, los JVM de la app y los del
servidor. Los de interfaz necesitan emulador y se pasan a mano.

## Servicios y despliegue

| Servicio | Uso |
|---|---|
| [Render](https://render.com) (plan gratuito) | Ejecuta el servidor en Docker (`backend/Dockerfile`) |
| [Neon](https://neon.tech) (plan gratuito) | PostgreSQL gestionado, con SSL |
| GitHub Actions | Tests en cada push y pull request; despliegue desde `main` ([`ci.yml`](.github/workflows/ci.yml)) |

**Flujo de despliegue:** un push a `main` pasa los tests; si cambia algo de `backend/`, GitHub
Actions avisa a Render con su *deploy hook*. Render construye la imagen y, al arrancar, el contenedor
aplica las migraciones pendientes (`backend/db/migrate.sh`) antes de levantar el servidor.

**Variables de entorno del servidor** (valores de ejemplo, no reales):

```dotenv
GRADUS_DB_HOST=ep-ejemplo-123456.eu-central-1.aws.neon.tech
GRADUS_DB_PORT=5432
GRADUS_DB_NAME=neondb
GRADUS_DB_USER=usuario_ejemplo
GRADUS_DB_PASSWORD=contraseña_de_ejemplo
GRADUS_DB_SSLMODE=require     # opcional; en local no hace falta
# GRADUS_HTTP_PORT=7070       # opcional; en Render se usa la variable PORT
```

En local se copian de [`backend/.env.example`](backend/.env.example) a `backend/.env`, que git ignora.
En Render se definen en *Environment* y la URL del *deploy hook* se guarda en el secret
`RENDER_DEPLOY_HOOK_URL` de GitHub. **El repositorio no contiene ninguna contraseña ni clave.**

> El plan gratuito de Render duerme el servidor tras 15 minutos sin uso: la primera petición después
> puede tardar entre 30 y 60 segundos.

## Demostración

1. Instala la APK de la release (adjunta en la [página de releases](https://github.com/mohamedOharoun/Gradus/releases))
   o genérala con `./gradlew :app:assembleRelease`.
2. Crea una cuenta desde la app o entra con una existente.
3. En **Buscar**, abre un curso, inscríbete y pulsa **Ir al curso**.
4. Estudia el primer módulo y supera su prueba: los módulos siguientes se desbloquean.
5. Para probar un error, quita la conexión: Inicio y Buscar ofrecen **Reintentar**.

Cursos de ejemplo listos para publicar desde **Mis cursos**:
[`ejemplo-grafos.json`](backend/src/test/resources/courses/valid/ejemplo-grafos.json) y
[`defensa.json`](backend/src/test/resources/courses/valid/defensa.json). El formato está explicado en
[`backend/docs/especificacion-cursos-v1.md`](backend/docs/especificacion-cursos-v1.md).


## Valoración del trabajo realizado

Cada integrante valora por su cuenta el trabajo realizado.

### Joel Santana Alemán

Me he encargado de la base de la interfaz (tema, colores, tipografía y barra de navegación), de las
pantallas de cuenta (registro, inicio de sesión y Ajustes con modo oscuro, idioma, cambio de
contraseña y eliminación de la cuenta), de Inicio, de los ejercicios con foto y su envío, y de la
puesta en producción: integración continua con GitHub Actions, el servidor en Render, la base de
datos en Neon y la APK de la versión entregada. Lo que más me ha costado ha sido conectar la app
con el servidor y desplegarlo, porque los errores aparecen fuera del código: red, certificados,
variables de entorno. He aprendido Kotlin y Compose desde cero y a trabajar con IA revisando y
entendiendo cada cambio.

### Mohamed O. Haroun Zarkik

La realización de este trabajo mediante el uso de agentes me ha resultado sumamente interesante. En primer lugar, ha sido la primera vez que he aplicado la IA con agentes, saltando del uso desde solo un chat. Esto me ha permitido no solo interactuar con LLMs en una nueva interfaz, sino en hacer uso de nuevas dinámicas: uso de archivos markdown para definir las reglas y tareas; pensar en cómo distribuir las tareas en diferentes subagentes; y, por último, cómo optimizar en el coste de tokens, creando prompts con instrucciones concretas y delimitando los archivos a leer. Asimismo, el uso de agentes me ha permitido crear un proyecto bastante ambicioso y grande. Por último, solo mencionar que me hubiese gustado empezar primero con las clases de Android, Kotlin y similares, para tener una mejor idea de cómo abordar el proyecto al principio, dejando los detalles de accesibilidad más adelante, comparando así lo hecho en mi trabajo.


## Documentación

| Documento | Contenido |
|---|---|
| [`docs/especificacion.md`](docs/especificacion.md) | Especificación funcional de la app |
| [`docs/arquitectura-progreso.md`](docs/arquitectura-progreso.md) | Piezas del progreso, puertos y patrones |
| [`docs/tareas/`](docs/tareas/) | Un documento por funcionalidad: objetivo, alcance, tareas, criterios y progreso |
| [`backend/docs/`](backend/docs/) | Contratos de la API (cursos, progreso, entregas) y formato de curso v1 |
| [`AGENTS.md`](AGENTS.md) | Normas de trabajo con el asistente de IA |

## Recursos, librerías y licencias

**Recursos gráficos**

- **Logo, icono y símbolo** ([`assets/branding/`](assets/branding/)): diseño propio del equipo.
- **Fuentes** (`app/src/main/res/font/`): *Source Sans 3* y *Source Serif 4*, de Adobe, publicadas en
  Google Fonts con licencia [SIL Open Font License 1.1](https://openfontlicense.org).
- **Iconos de la interfaz**: Material Symbols de Google ([Apache 2.0](https://www.apache.org/licenses/LICENSE-2.0)).

**Librerías**

| Librería | Licencia |
|---|---|
| Kotlin, Kotlin Coroutines, Kotlinx Serialization, Ktor, Compose Multiplatform | Apache 2.0 |
| AndroidX: Compose, Material 3, Navigation, Lifecycle, Room, DataStore, WorkManager, CameraX | Apache 2.0 |
| Javalin, Jackson, networknt json-schema-validator | Apache 2.0 |
| PostgreSQL JDBC Driver | BSD 2-Clause |
| SLF4J | MIT |
| JUnit 4 / JUnit Jupiter | EPL 1.0 / EPL 2.0 |

**Uso de IA generativa:** el proyecto se ha desarrollado con ayuda de un asistente de IA (Claude Code)
en programación en pareja, con las normas de [`AGENTS.md`](AGENTS.md). Su uso, con ejemplos y cómo se
revisó, se detalla en la memoria.
