#!/usr/bin/env bash
# Despliegue de la base de datos (S4-T14).
# Aplica las migraciones db/migration/V*.sql que falten, EN ORDEN, cada una en una transacción.
# Es repetible: si no hay nada pendiente, no hace nada.
#
#   ./scripts/deploy.sh                       aplica lo pendiente
#   ./scripts/deploy.sh --check               solo muestra el estado (no modifica nada)
#   ./scripts/deploy.sh --seed                además carga db/seeds (SOLO desarrollo)
#   ./scripts/deploy.sh --registrar-existentes --confirmo
#                                             marca como aplicadas las migraciones de una base creada
#                                             antes de existir este script (no ejecuta nada)
#
# Reglas que hace cumplir (las "duras" del proyecto):
#   - Una migración ya aplicada NO se puede modificar: si su huella cambió, se aborta (MODIFICADA).
#   - No se aplican migraciones fuera de orden (una V3 nueva con una V4 ya aplicada).
#   - Si una migración falla, se revierte completa y se detiene el despliegue.
#   - Con ENVIRONMENT=prod no se cargan semillas.
#
# Salida de --check: 0 todo aplicado · 1 hay MODIFICADA o FUERA DE ORDEN · 2 solo hay PENDIENTES.
set -euo pipefail
# shellcheck disable=SC1091
source "$(dirname "${BASH_SOURCE[0]}")/lib.sh"
need psql

MODO=aplicar; SEED=no; CONFIRMO=no
for arg in "$@"; do
  case "$arg" in
    --check) MODO=check ;;
    --seed) SEED=si ;;
    --registrar-existentes) MODO=registrar ;;
    --confirmo) CONFIRMO=si ;;
    -h|--help) sed -n '2,20p' "${BASH_SOURCE[0]}" | sed 's/^# \{0,1\}//'; exit 0 ;;
    *) die "Opción desconocida: $arg (usa --help)" ;;
  esac
done

[[ "$SEED" == si && "$ENVIRONMENT" == prod ]] && die "Las semillas no se cargan con ENVIRONMENT=prod."
psql_q -c "SELECT 1" >/dev/null 2>&1 || die "No se pudo conectar a la base. Revisa DATABASE_URL y que la BD esté levantada."

TABLA_OK="$(psql_q -c "SELECT to_regclass('public.schema_migrations') IS NOT NULL")"
if [[ "$TABLA_OK" != "t" && "$MODO" != check ]]; then
  psql_q -c "CREATE TABLE schema_migrations (
               version     INTEGER      PRIMARY KEY,
               archivo     VARCHAR(255) NOT NULL UNIQUE,
               checksum    CHAR(64)     NOT NULL,
               aplicada_en TIMESTAMPTZ  NOT NULL DEFAULT now())"
  TABLA_OK="t"
fi

checksum_registrado() {
  [[ "$TABLA_OK" == "t" ]] || { echo ""; return; }
  psql_q -c "SELECT checksum FROM schema_migrations WHERE version = $1"
}
max_aplicada() {
  [[ "$TABLA_OK" == "t" ]] || { echo 0; return; }
  psql_q -c "SELECT coalesce(max(version), 0) FROM schema_migrations"
}

shopt -s nullglob
ARCHIVOS=("$ROOT"/db/migration/V*.sql)
[[ ${#ARCHIVOS[@]} -gt 0 ]] || die "No hay migraciones en $ROOT/db/migration"
mapfile -t ARCHIVOS < <(printf '%s\n' "${ARCHIVOS[@]}" | sort -V)

declare -A VISTAS=()
PEND=(); NPEND=0; NMOD=0; NORDEN=0
MAX="$(max_aplicada)"
printf '%-12s %-9s %s\n' "ESTADO" "VERSION" "ARCHIVO"
for f in "${ARCHIVOS[@]}"; do
  base="$(basename "$f")"
  ver="${base#V}"; ver="${ver%%__*}"
  [[ "$ver" =~ ^[0-9]+$ ]] || die "Nombre inválido: $base (debe ser V<número>__descripcion.sql)"
  [[ -z "${VISTAS[$ver]:-}" ]] || die "Versión duplicada V$ver: ${VISTAS[$ver]} y $base"
  VISTAS[$ver]="$base"
  ver=$((10#$ver))
  suma="$(sha_sin_cr "$f")"
  reg="$(checksum_registrado "$ver")"
  if [[ -z "$reg" ]]; then
    if (( ver < MAX )); then estado="FUERA_ORDEN"; NORDEN=$((NORDEN+1))
    else estado="PENDIENTE"; NPEND=$((NPEND+1)); PEND+=("$f|$ver|$suma|$base"); fi
  elif [[ "$reg" == "$suma" ]]; then estado="APLICADA"
  else estado="MODIFICADA"; NMOD=$((NMOD+1)); fi
  printf '%-12s %-9s %s\n' "$estado" "V$ver" "$base"
done

if (( NMOD > 0 )); then
  echo
  echo "Hay migraciones MODIFICADAS después de aplicarse. Nunca se edita una migración ya aplicada:" >&2
  echo "restaura el archivo original (git checkout) y pon el cambio en una migración nueva." >&2
  exit 1
fi
if (( NORDEN > 0 )); then
  echo
  echo "Hay migraciones nuevas con una versión MENOR que la última aplicada (V$MAX)." >&2
  echo "Renómbralas con un número mayor y vuelve a intentar." >&2
  exit 1
fi

if [[ "$MODO" == check ]]; then
  echo
  (( NPEND == 0 )) && { echo "Base al día: todas las migraciones están aplicadas."; exit 0; }
  echo "Hay $NPEND migración(es) PENDIENTE(S)."; exit 2
fi

if [[ "$MODO" == registrar ]]; then
  [[ "$CONFIRMO" == si ]] || die "Esto registra migraciones como aplicadas SIN ejecutarlas. Repite con --confirmo si la base ya coincide con los archivos."
  for item in "${PEND[@]:-}"; do
    [[ -n "$item" ]] || continue
    IFS='|' read -r _ ver suma base <<<"$item"
    psql_q -c "INSERT INTO schema_migrations (version, archivo, checksum) VALUES ($ver, '$base', '$suma')"
  done
  info "Registradas $NPEND migración(es) como aplicadas."
  exit 0
fi

echo
APLICADAS=0
for item in "${PEND[@]:-}"; do
  [[ -n "$item" ]] || continue
  IFS='|' read -r f ver suma base <<<"$item"
  info "Aplicando $base ..."
  # -1: una sola transacción (migración + registro). Si algo falla, no queda nada a medias.
  # El candado asesor evita que dos despliegues corran a la vez.
  if ! psql "$DATABASE_URL" -v ON_ERROR_STOP=1 -q -1 \
        -c "SELECT pg_advisory_xact_lock(727274)" \
        -f "$f" \
        -c "INSERT INTO schema_migrations (version, archivo, checksum) VALUES ($ver, '$base', '$suma')" \
        >/dev/null; then
    die "Falló $base. Se revirtió completa; la base quedó como estaba antes de esa migración."
  fi
  APLICADAS=$((APLICADAS+1))
done

if [[ "$SEED" == si ]]; then
  info "Cargando datos de prueba (solo desarrollo)..."
  for s in $(ls "$ROOT"/db/seeds/*.sql 2>/dev/null | sort -V); do
    echo "   - $(basename "$s")"
    psql "$DATABASE_URL" -v ON_ERROR_STOP=1 -q -1 -f "$s" >/dev/null
  done
fi

TOTAL="$(psql_q -c "SELECT count(*) FROM schema_migrations")"
info "Despliegue terminado: $APLICADAS migración(es) aplicada(s) ahora, $TOTAL registradas en total."
