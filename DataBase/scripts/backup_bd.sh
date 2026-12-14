#!/usr/bin/env bash
# Respaldo de la base de datos Y de la carpeta de imágenes subidas (S4-T14). Solo LEE; no modifica la base.
#   ./scripts/backup_bd.sh
#
# Genera en BACKUP_DIR (por defecto DataBase/backups/), con el mismo sello <base>_<AAAAMMDD_HHMMSS>:
#   .dump                 base comprimida (formato custom de pg_dump)         + .dump.sha256
#   .conteos.txt          filas por tabla + restricciones/índices al respaldar (para comparar al restaurar)
#   .imagenes.tar.gz      carpeta de imágenes (IMAGENES_DIR)                  + .imagenes.manifest (SHA-256 de cada archivo)
# Conserva los últimos BACKUP_RETENTION respaldos (7 por defecto) y borra los más viejos.
#
# OJO: el respaldo contiene correos y hashes de contraseña. No se sube a Git (backups/ está en .gitignore)
# y el .dump queda con permisos 600.
set -euo pipefail
# shellcheck disable=SC1091
source "$(dirname "${BASH_SOURCE[0]}")/lib.sh"
need psql; need pg_dump; need sha256sum; need tar

[[ "$BACKUP_RETENTION" =~ ^[0-9]+$ && "$BACKUP_RETENTION" -ge 1 ]] || die "BACKUP_RETENTION debe ser un número >= 1"
psql_q -c "SELECT 1" >/dev/null 2>&1 || die "No se pudo conectar a la base. Revisa las variables de .env y que PostgreSQL esté levantado."

BASE="$(db_name)"
SELLO="$(date +%Y%m%d_%H%M%S)"
PREFIJO="$BACKUP_DIR/${BASE}_${SELLO}"
mkdir -p "$BACKUP_DIR"
[[ ! -e "$PREFIJO.dump" ]] || die "Ya existe $PREFIJO.dump (dos respaldos en el mismo segundo). Intenta de nuevo."
borrar_parcial() { rm -f "$PREFIJO.dump" "$PREFIJO.dump.sha256" "$PREFIJO.conteos.txt" "$PREFIJO.imagenes.tar.gz" "$PREFIJO.imagenes.manifest"; }

info "Guardando huella de contenido (filas por tabla)..."
conteos "$DATABASE_URL" > "$PREFIJO.conteos.txt"

info "Generando respaldo de la base '$BASE'..."
pg_dump "$DATABASE_URL" -Fc --no-owner --no-privileges -f "$PREFIJO.dump" \
  || { borrar_parcial; die "pg_dump falló; no se dejó ningún respaldo a medias."; }
chmod 600 "$PREFIJO.dump" 2>/dev/null || true
sha256sum "$PREFIJO.dump" | cut -d' ' -f1 > "$PREFIJO.dump.sha256"

# Imágenes: la base solo guarda los nombres de archivo; sin los archivos el catálogo se vería sin fotos.
if [[ -d "$IMAGENES_DIR" ]] && [[ -n "$(ls -A "$IMAGENES_DIR" 2>/dev/null)" ]]; then
  info "Respaldando imágenes de $IMAGENES_DIR ..."
  ( cd "$IMAGENES_DIR" && find . -type f -print0 | sort -z | xargs -0 sha256sum ) > "$PREFIJO.imagenes.manifest" \
    || { borrar_parcial; die "No se pudo leer la carpeta de imágenes."; }
  tar -czf "$PREFIJO.imagenes.tar.gz" -C "$IMAGENES_DIR" . \
    || { borrar_parcial; die "No se pudo comprimir la carpeta de imágenes."; }
  info "   $(wc -l < "$PREFIJO.imagenes.manifest" | tr -d ' ') archivo(s) de imagen respaldados."
else
  info "AVISO: no hay imágenes en $IMAGENES_DIR; se respalda solo la base. (Si tus imágenes están en otra ruta, define IMAGENES_DIR en .env)"
fi

# Rotación: conserva los N más recientes de ESTA base.
mapfile -t TODOS < <(ls -1t "$BACKUP_DIR/${BASE}"_*.dump 2>/dev/null || true)
if (( ${#TODOS[@]} > BACKUP_RETENTION )); then
  for viejo in "${TODOS[@]:$BACKUP_RETENTION}"; do
    info "Rotación: borrando respaldo antiguo $(basename "$viejo")"
    p="${viejo%.dump}"
    rm -f "$viejo" "$viejo.sha256" "$p.conteos.txt" "$p.imagenes.tar.gz" "$p.imagenes.manifest"
  done
fi

info "Respaldo listo: $PREFIJO.dump ($(du -h "$PREFIJO.dump" | cut -f1))"
info "Para comprobar que se puede restaurar:  ./scripts/restore_test.sh"
