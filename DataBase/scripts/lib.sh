#!/usr/bin/env bash
# Funciones comunes de los scripts de BD de CampusMarket (S4-T14).
# No se ejecuta solo; los demás scripts lo cargan con:
#   source "$(dirname "${BASH_SOURCE[0]}")/lib.sh"

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

# --- Variables de entorno -------------------------------------------------------------
# Orden: lo que ya venga del entorno > DataBase/.env (si existe). NO hay clave por defecto en el código:
# si falta algo requerido, los scripts se detienen y dicen qué falta (ver .env.example).
if [[ -f "$ROOT/.env" ]]; then
  set -a
  # shellcheck disable=SC1091
  . "$ROOT/.env"
  set +a
fi
ENVIRONMENT="${ENVIRONMENT:-dev}"                 # dev | prod
BACKUP_DIR="${BACKUP_DIR:-$ROOT/backups}"
BACKUP_RETENTION="${BACKUP_RETENTION:-7}"         # cuántos respaldos conservar
# Carpeta de imágenes subidas por los usuarios (backend: app.imagenes.directorio; por defecto backend/uploads/imagenes).
IMAGENES_DIR="${IMAGENES_DIR:-$ROOT/../backend/uploads/imagenes}"
DB_HOST="${DB_HOST:-localhost}"
DB_PORT="${DB_PORT:-5432}"

# Si no viene DATABASE_URL completa, se arma con DB_NAME / DB_USER / DB_PASSWORD (la clave va por PGPASSWORD,
# así no aparece en la lista de procesos ni en los logs).
if [[ -z "${DATABASE_URL:-}" && -z "${LIB_SIN_DB:-}" ]]; then
  _falta=()
  [[ -n "${DB_NAME:-}" ]]     || _falta+=("DB_NAME")
  [[ -n "${DB_USER:-}" ]]     || _falta+=("DB_USER")
  [[ -n "${DB_PASSWORD:-}" ]] || _falta+=("DB_PASSWORD")
  if (( ${#_falta[@]} )); then
    echo "ERROR: faltan variables de entorno requeridas: ${_falta[*]}" >&2
    echo "       Copia DataBase/.env.example como DataBase/.env y complétalo (o define DATABASE_URL)." >&2
    exit 1
  fi
  DATABASE_URL="postgresql://${DB_USER}@${DB_HOST}:${DB_PORT}/${DB_NAME}"
  export PGPASSWORD="$DB_PASSWORD"
fi
export DATABASE_URL ENVIRONMENT

die()  { echo "ERROR: $*" >&2; exit 1; }
info() { echo ">> $*"; }

need() {
  command -v "$1" >/dev/null 2>&1 || die "No se encontró '$1' en el PATH. Instala PostgreSQL client tools" \
    "o agrega su carpeta bin al PATH (Windows: C:\\Program Files\\PostgreSQL\\16\\bin)."
}

# psql silencioso, sin formato, que se detiene ante el primer error.
psql_q() { psql "$DATABASE_URL" -v ON_ERROR_STOP=1 -q -At "$@"; }

db_name() { psql_q -c "SELECT current_database()"; }

# Devuelve DATABASE_URL pero apuntando a otra base ($1). Sirve para la base temporal de las pruebas.
url_con_base() {
  local actual
  actual="$(db_name)"
  sed -E "s#/${actual}(\?|\$)#/$1\1#" <<<"$DATABASE_URL"
}

# Huella de contenido de una base ($1 = URL): filas por tabla + total de restricciones e índices.
# Se guarda al hacer el respaldo y se compara después de restaurar.
conteos() {
  local url="$1" consulta
  consulta="$(psql "$url" -v ON_ERROR_STOP=1 -q -At -c "
    SELECT coalesce(
      string_agg(format('SELECT %L AS t, count(*)::bigint AS n FROM public.%I', tablename, tablename),
                 ' UNION ALL ' ORDER BY tablename),
      'SELECT ''-''::text AS t, 0::bigint AS n WHERE false')
    FROM pg_tables WHERE schemaname = 'public'")"
  psql "$url" -v ON_ERROR_STOP=1 -q -At -F '|' -c "$consulta ORDER BY 1"
  psql "$url" -v ON_ERROR_STOP=1 -q -At -F '|' \
    -c "SELECT '#constraints', count(*) FROM pg_constraint WHERE connamespace = 'public'::regnamespace" \
    -c "SELECT '#indices', count(*) FROM pg_indexes WHERE schemaname = 'public'"
}

# SHA-256 de un archivo ignorando los retornos de carro (\r): así Windows (CRLF) y Linux (LF)
# dan la misma huella para la misma migración.
sha_sin_cr() { tr -d '\r' < "$1" | sha256sum | cut -d' ' -f1; }
