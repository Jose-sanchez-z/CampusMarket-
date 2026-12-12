#!/usr/bin/env bash
# Restaura un respaldo (base + imágenes) SOBRE la base configurada en .env (S4-T14).
#   ./scripts/restore_bd.sh backups/<base>_20261212_101500.dump --confirmo
#
# ⚠ DESTRUCTIVO: reemplaza el contenido de la base destino por el del respaldo.
# Antes de restaurar:
#   1) verifica la huella SHA-256 (si el archivo está dañado, se niega);
#   2) exige --confirmo (y CONFIRMAR_BASE=<nombre> si ENVIRONMENT=prod).
# Después compara las filas por tabla con las del momento del respaldo y, si hay imágenes, las restaura y
# verifica cada archivo con su SHA-256. La carpeta de imágenes actual NO se borra: se renombra a
# <IMAGENES_DIR>.previo_<fecha> por si hace falta volver atrás.
#
# Para ENSAYAR sin tocar nada usa  ./scripts/restore_test.sh  (restaura en una base temporal).
set -euo pipefail
# shellcheck disable=SC1091
source "$(dirname "${BASH_SOURCE[0]}")/lib.sh"
need psql; need pg_restore; need sha256sum; need tar

ARCHIVO=""; CONFIRMO=no
for arg in "$@"; do
  case "$arg" in
    --confirmo) CONFIRMO=si ;;
    -h|--help) sed -n '2,14p' "${BASH_SOURCE[0]}" | sed 's/^# \{0,1\}//'; exit 0 ;;
    -*) die "Opción desconocida: $arg" ;;
    *) ARCHIVO="$arg" ;;
  esac
done
[[ -n "$ARCHIVO" ]] || die "Falta el archivo. Uso: ./scripts/restore_bd.sh <archivo.dump> --confirmo"
[[ -f "$ARCHIVO" ]] || die "No existe el archivo: $ARCHIVO"
ARCHIVO="$(cd "$(dirname "$ARCHIVO")" && pwd)/$(basename "$ARCHIVO")"   # ruta absoluta
psql_q -c "SELECT 1" >/dev/null 2>&1 || die "No se pudo conectar a la base. Revisa las variables de .env y que PostgreSQL esté levantado."
P="${ARCHIVO%.dump}"

# 1) Integridad de los archivos (todo antes de tocar nada)
[[ -f "$ARCHIVO.sha256" ]] || die "Falta $ARCHIVO.sha256: no se puede verificar que el respaldo esté íntegro."
[[ "$(sha256sum "$ARCHIVO" | cut -d' ' -f1)" == "$(cat "$ARCHIVO.sha256")" ]] \
  || die "La huella SHA-256 NO coincide: el respaldo está dañado o fue modificado. No se restauró nada."
CON_IMAGENES=no
if [[ -f "$P.imagenes.tar.gz" ]]; then
  [[ -f "$P.imagenes.manifest" ]] || die "Falta $P.imagenes.manifest: no se pueden verificar las imágenes."
  TMPV="$(mktemp -d)"; trap 'rm -rf "$TMPV"' EXIT
  tar -xzf "$P.imagenes.tar.gz" -C "$TMPV" || die "El archivo de imágenes está dañado (no se pudo descomprimir). No se restauró nada."
  ( cd "$TMPV" && sha256sum --quiet -c "$P.imagenes.manifest" ) >/dev/null 2>&1 \
    || die "Las imágenes del respaldo NO coinciden con su manifiesto (dañadas). No se restauró nada."
  CON_IMAGENES=si
fi
info "Huellas SHA-256 correctas."

# 2) Confirmación explícita
BASE="$(db_name)"
echo "Se va a REEMPLAZAR el contenido de la base '$BASE' (ENVIRONMENT=$ENVIRONMENT) con: $(basename "$ARCHIVO")"
[[ "$CON_IMAGENES" == si ]] && echo "y de la carpeta de imágenes: $IMAGENES_DIR"
[[ "$CONFIRMO" == si ]] || die "Operación cancelada. Repite el comando con --confirmo si estás seguro."
# En producción hace falta además escribir el nombre de la base (evita restaurar en el servidor equivocado).
if [[ "$ENVIRONMENT" == prod && "${CONFIRMAR_BASE:-}" != "$BASE" ]]; then
  die "ENVIRONMENT=prod: repite con  CONFIRMAR_BASE='$BASE' ./scripts/restore_bd.sh <archivo> --confirmo"
fi

# 3) Restaurar la base
info "Restaurando la base..."
pg_restore --clean --if-exists --no-owner --no-privileges --exit-on-error -d "$DATABASE_URL" "$ARCHIVO"

# 4) Verificar contra la huella de contenido del respaldo
if [[ -f "$P.conteos.txt" ]]; then
  if diff <(conteos "$DATABASE_URL") "$P.conteos.txt" >/dev/null; then
    info "Base verificada: filas por tabla, restricciones e índices coinciden con el respaldo."
  else
    echo "DIFERENCIAS contra lo guardado en el respaldo (< restaurado | > respaldo):" >&2
    diff <(conteos "$DATABASE_URL") "$P.conteos.txt" >&2 || true
    die "La restauración terminó pero el contenido de la base NO coincide con el respaldo."
  fi
else
  info "No hay archivo .conteos.txt; se restauró sin verificación de contenido."
fi

# 5) Imágenes
if [[ "$CON_IMAGENES" == si ]]; then
  if [[ -d "$IMAGENES_DIR" && -n "$(ls -A "$IMAGENES_DIR" 2>/dev/null)" ]]; then
    PREVIO="${IMAGENES_DIR}.previo_$(date +%Y%m%d_%H%M%S)"
    mv "$IMAGENES_DIR" "$PREVIO"
    info "Las imágenes actuales se conservaron en: $PREVIO"
  fi
  mkdir -p "$IMAGENES_DIR"
  tar -xzf "$P.imagenes.tar.gz" -C "$IMAGENES_DIR"
  ( cd "$IMAGENES_DIR" && sha256sum --quiet -c "$P.imagenes.manifest" ) >/dev/null 2>&1 \
    || die "Las imágenes restauradas NO coinciden con el manifiesto del respaldo."
  info "Imágenes verificadas: $(wc -l < "$P.imagenes.manifest" | tr -d ' ') archivo(s) intactos en $IMAGENES_DIR"
else
  info "Este respaldo no incluye imágenes."
fi
info "Restauración terminada. Reinicia el backend si estaba levantado."
