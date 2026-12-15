# Imagen del servidor de Gradus para desplegarlo (Render) o probarlo en Docker. En local se sigue
# usando gradus.sh / gradus.ps1; esto no lo sustituye.
#
# Dos fases (multi-stage): la primera compila con Maven; la segunda solo lleva Java 25 (JRE), psql y
# lo compilado, así la imagen final es más pequeña y no lleva Maven ni el código fuente.
#
# Al arrancar: aplica las migraciones pendientes (db/migrate.sh) y después lanza el servidor. Si una
# migración falla, el servidor no arranca. Las variables GRADUS_DB_* las pone quien lo ejecuta
# (Render, docker run --env-file…): ninguna clave va dentro de la imagen.

# ── Fase 1: compilar ──
FROM maven:3-eclipse-temurin-25 AS build
WORKDIR /build
# Primero solo el pom: si no cambia, Docker reutiliza las dependencias ya descargadas.
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
# El jar del servidor y, en target/lib, las librerías que necesita para ejecutarse.
RUN mvn -B -q package -DskipTests \
    && mvn -B -q dependency:copy-dependencies -DincludeScope=runtime -DoutputDirectory=target/lib

# ── Fase 2: ejecutar ──
FROM eclipse-temurin:25-jre
# psql para las migraciones.
RUN apt-get update \
    && apt-get install -y --no-install-recommends postgresql-client \
    && rm -rf /var/lib/apt/lists/*
WORKDIR /app
COPY --from=build /build/target/lib ./lib
COPY --from=build /build/target/gradus-backend-*.jar ./gradus-backend.jar
COPY db ./db
# Desde Windows el script puede llegar con finales de línea CRLF, que bash no entiende.
RUN sed -i 's/\r$//' db/migrate.sh && chmod +x db/migrate.sh

# Sin permisos de administrador dentro del contenedor.
RUN useradd --system --no-create-home gradus
USER gradus

# Render dice el puerto en PORT; el servidor lo lee de GRADUS_HTTP_PORT (si no hay ninguno, 7070).
# MaxRAMPercentage: Java usa como mucho el 75 % de la memoria del contenedor (512 MB en Render gratis).
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75"
EXPOSE 7070
CMD ["bash", "-c", "db/migrate.sh && export GRADUS_HTTP_PORT=\"${GRADUS_HTTP_PORT:-${PORT:-7070}}\" && exec java -cp 'gradus-backend.jar:lib/*' es.ulpgc.pamn.dominio.backend.App"]
