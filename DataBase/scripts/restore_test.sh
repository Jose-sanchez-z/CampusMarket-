#!/usr/bin/env bash
# Prueba que un respaldo SE PUEDE RESTAURAR, sin tocar la base real (S4-T14).
#   ./scripts/restore_test.sh                 usa el respaldo más reciente de BACKUP_DIR
#   ./scripts/restore_test.sh <archivo.dump>  usa uno concreto
#
# Qué hace: verifica la huella SHA-256, crea una base TEMPORAL, restaura ahí, compara filas por tabla,
# restricciones e índices contra lo guardado al respaldar, comprueba que el registro de migraciones
# quedó consistente, descomprime las imágenes en una carpeta temporal y verifica cada archivo, y borra todo
# lo temporal (aunque algo falle).
# Requiere que el usuario de la BD pueda crear bases (CREATEDB).
set -euo pipefail
# shellcheck disable=SC1091
source "$(dirname "${BASH_SOURCE[0]}")/lib.sh"
need psql; need pg_restore; need sha256sum

ARCHIVO="${1:-}"
if [[ -z "$ARCHIVO" ]]; then
  BASE="$(db_name)"
  ARCHIVO="$(ls -1t "$BACKUP_DIR/${BASE}"_*.dump 2>/dev/null | head -n 1 || true)"
  [[ -n "$ARCHIVO" ]] || die "No hay respaldos en $BACKUP_DIR. Corre primero ./scripts/backup.sh"
fi
[[ -f "$ARCHIVO" ]] || die "No existe el archivo: $ARCHIVO"
ARCHIVO="$(cd "$(dirname "$ARCHIVO")" && pwd)/$(basename "$ARCHIVO")"   # ruta absoluta
info "Probando restauración de: $(basename "$ARCHIVO")"

[[ -f "$ARCHIVO.sha256" ]] || die "Falta $ARCHIVO.sha256"
[[ "$(sha256sum "$ARCHIVO" | cut -d' ' -f1)" == "$(cat "$ARCHIVO.sha256")" ]] \
  || die "La huella SHA-256 NO coincide: el respaldo está dañado."
info "1/5 Huella SHA-256 correcta."

TMP="restore_test_$(date +%s)_$$"
psql_q -c "CREATE DATABASE $TMP" || die "No se pudo crear la base temporal (¿el usuario tiene permiso CREATEDB?)."
limpiar() { psql_q -c "DROP DATABASE IF EXISTS $TMP" >/dev/null 2>&1 || echo "Aviso: borra a mano la base temporal $TMP" >&2; }
trap limpiar EXIT
URL_TMP="$(url_con_base "$TMP")"

pg_restore --no-owner --no-privileges --exit-on-error -d "$URL_TMP" "$ARCHIVO" \
  || die "pg_restore falló: este respaldo NO se puede restaurar."
info "2/5 pg_restore terminó sin errores en la base temporal."

CONTEOS="${ARCHIVO%.dump}.conteos.txt"
[[ -f "$CONTEOS" ]] || die "Falta $CONTEOS: no hay con qué comparar el contenido."
if ! diff <(conteos "$URL_TMP") "$CONTEOS" >/dev/null; then
  echo "DIFERENCIAS (< restaurado | > respaldo):" >&2
  diff <(conteos "$URL_TMP") "$CONTEOS" >&2 || true
  die "El contenido restaurado NO coincide con el del respaldo."
fi
info "3/5 Filas por tabla, restricciones e índices coinciden con el respaldo."

# El registro de migraciones debe haber viajado en el respaldo y verse al día.
if DATABASE_URL="$URL_TMP" "$ROOT/scripts/deploy.sh" --check >/dev/null 2>&1; then
  info "4/5 El registro de migraciones restaurado está al día."
else
  die "La base restaurada no coincide con las migraciones del repositorio (¿respaldo de otra versión?)."
fi

P="${ARCHIVO%.dump}"
if [[ -f "$P.imagenes.tar.gz" ]]; then
  TMPI="$(mktemp -d)"; trap 'limpiar; rm -rf "$TMPI"' EXIT
  tar -xzf "$P.imagenes.tar.gz" -C "$TMPI" || die "El archivo de imágenes no se puede descomprimir."
  ( cd "$TMPI" && sha256sum --quiet -c "$P.imagenes.manifest" ) >/dev/null 2>&1 \
    || die "Las imágenes restauradas NO coinciden con el manifiesto del respaldo."
  info "5/5 Imágenes: $(wc -l < "$P.imagenes.manifest" | tr -d ' ') archivo(s) restaurados e intactos."
else
  info "5/5 Este respaldo no incluye imágenes (se omite)."
fi

echo
echo "PRUEBA DE RESTAURACIÓN SUPERADA: $(basename "$ARCHIVO") se puede restaurar sin pérdida."
