#!/usr/bin/env bash
# Aplica las migraciones pendientes de db/init contra cualquier PostgreSQL (Neon, el de Docker…),
# no solo el contenedor local como gradus.sh. Lo usa el Dockerfile al arrancar, antes del servidor.
#
# Lee las mismas variables que el servidor (DatabaseConfig):
#   GRADUS_DB_HOST (localhost), GRADUS_DB_PORT (5432), GRADUS_DB_NAME, GRADUS_DB_USER,
#   GRADUS_DB_PASSWORD y, opcional, GRADUS_DB_SSLMODE (en Neon, «require»).
# Uso: db/migrate.sh   Necesita psql. Nunca imprime la contraseña.
#
# Misma lógica que migrate() de gradus.sh: la tabla schema_migrations lleva la cuenta, y cada
# migración va en una transacción junto con su anotación (si falla, no queda ni a medias ni anotada).
set -euo pipefail

readonly MIGRATIONS_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/init"
# Nombre de las migraciones: 001_lo_que_hace.sql (tres cifras para que se ordenen bien).
readonly MIGRATION_NAME='^[0-9]{3}_[a-z0-9_]+\.sql$'

info() { printf '==> %s\n' "$*"; }
fail() { printf 'Error: %s\n' "$*" >&2; exit 1; }

require() { [[ -n "${!1:-}" ]] || fail "Falta la variable de entorno $1"; }
require GRADUS_DB_NAME
require GRADUS_DB_USER
require GRADUS_DB_PASSWORD
command -v psql >/dev/null || fail "Falta psql (cliente de PostgreSQL)."

# psql lee la conexión de sus variables PG*: así la contraseña no aparece en la línea de órdenes.
export PGHOST="${GRADUS_DB_HOST:-localhost}"
export PGPORT="${GRADUS_DB_PORT:-5432}"
export PGDATABASE="$GRADUS_DB_NAME"
export PGUSER="$GRADUS_DB_USER"
export PGPASSWORD="$GRADUS_DB_PASSWORD"
if [[ -n "${GRADUS_DB_SSLMODE:-}" ]]; then export PGSSLMODE="$GRADUS_DB_SSLMODE"; fi
# Oculta avisos como «already exists, skipping»; los errores sí salen.
export PGOPTIONS='-c client_min_messages=warning'

run_psql() { psql -X -q -v ON_ERROR_STOP=1 "$@"; }

info "Buscando migraciones pendientes en $PGHOST/$PGDATABASE…"
run_psql -c "CREATE TABLE IF NOT EXISTS schema_migrations (
    filename   TEXT        PRIMARY KEY,
    applied_at TIMESTAMPTZ NOT NULL DEFAULT now())"

applied=$(run_psql -At -c "SELECT filename FROM schema_migrations")
pending=0
for file in "$MIGRATIONS_DIR"/*.sql; do
    name=$(basename "$file")
    [[ "$name" =~ $MIGRATION_NAME ]] || fail "Nombre de migración no válido: $name (formato: 001_lo_que_hace.sql)."
    grep -qxF "$name" <<<"$applied" && continue

    info "  Aplicando $name"
    { cat "$file"; printf "\nINSERT INTO schema_migrations (filename) VALUES ('%s');\n" "$name"; } \
        | run_psql --single-transaction -f -
    pending=$((pending + 1))
done

if ((pending == 0)); then
    info "No hay migraciones pendientes."
else
    info "$pending migración(es) aplicada(s)."
fi
