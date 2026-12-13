#!/usr/bin/env bash
# =====================================================================
# S4-T08 · Prepara los DATOS de la demo de CampusMarket.
#
#   1. Deja la base como nueva: migraciones V1–V6 + semillas S1–S3
#      (usa DataBase/scripts/reset.sh --seed, que BORRA el esquema public).
#   2. Copia las fotos de las semillas (seed-prod-*.jpg/png/webp) a la carpeta
#      de imágenes del backend. Sin este paso el catálogo de la demo sale sin fotos
#      porque las semillas solo crean las filas de `imagenes` (hallazgo H-03 de S4-T04).
#
# Uso (desde la raíz del repositorio):
#   DATABASE_URL=postgresql://postgres:clave@localhost:5432/CampusMarket- bash docs/demo/preparar-demo.sh
#
# Variables:
#   DATABASE_URL   Base de la demo (obligatoria: se pide explícita para no borrar otra base por error).
#   IMAGENES_DIR   Carpeta de imágenes del backend. Por defecto backend/uploads/imagenes, que es
#                  `app.imagenes.directorio=uploads/imagenes` cuando el backend se arranca desde backend/.
# =====================================================================
set -euo pipefail

RAIZ="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
FOTOS="$RAIZ/docs/demo/fotos-semillas"
IMAGENES_DIR="${IMAGENES_DIR:-$RAIZ/backend/uploads/imagenes}"

if [[ -z "${DATABASE_URL:-}" ]]; then
  echo "Falta DATABASE_URL (ejemplo: postgresql://postgres:clave@localhost:5432/CampusMarket-)." >&2
  echo "Ojo: este script reemplaza el esquema de esa base." >&2
  exit 1
fi

echo ">> 1/3 Base de datos: migraciones + semillas"
DATABASE_URL="$DATABASE_URL" bash "$RAIZ/DataBase/scripts/reset.sh" --seed

echo ">> 2/3 Fotos de las semillas -> $IMAGENES_DIR"
mkdir -p "$IMAGENES_DIR"
cp -f "$FOTOS"/seed-prod-* "$IMAGENES_DIR"/

echo ">> 3/3 Comprobación"
psql "$DATABASE_URL" -At -c "SELECT count(*) FROM usuarios WHERE estado = 'ACTIVA'" | xargs echo "   Cuentas activas:"
psql "$DATABASE_URL" -At -c "SELECT count(*) FROM productos WHERE estado = 'DISPONIBLE'" | xargs echo "   Productos disponibles en el catálogo:"
faltan=0
for archivo in $(psql "$DATABASE_URL" -At -c "SELECT nombre_archivo FROM imagenes"); do
  if [[ ! -f "$IMAGENES_DIR/$archivo" ]]; then echo "   Falta la foto $archivo"; faltan=1; fi
done
[[ $faltan -eq 0 ]] && echo "   Todas las fotos de las semillas están en su carpeta."

echo ">> Listo. Cuentas de la demo: ver docs/demo/README.md"
