#!/usr/bin/env bash
# Deja la base DESDE CERO con un solo comando (borra TODO y vuelve a desplegar).
#   ./scripts/reset.sh            -> esquema limpio + migraciones
#   ./scripts/reset.sh --seed     -> además carga datos de prueba
#
# Solo para desarrollo. Se niega a correr con ENVIRONMENT=prod o contra un servidor que no sea local
# (para forzarlo a propósito: FORCE_RESET=si).
# Conexión (por defecto la del docker-compose):
#   DATABASE_URL="postgresql://usuario:clave@host:5432/base" ./scripts/reset.sh
set -euo pipefail
# shellcheck disable=SC1091
source "$(dirname "${BASH_SOURCE[0]}")/lib.sh"
need psql

[[ "$ENVIRONMENT" == prod ]] && die "reset.sh borra toda la base; no se permite con ENVIRONMENT=prod."
if [[ "${FORCE_RESET:-no}" != si && ! "$DATABASE_URL" =~ (localhost|127\.0\.0\.1|host=/) ]]; then
  die "La base no parece local. reset.sh la borraría por completo. Si es a propósito: FORCE_RESET=si ./scripts/reset.sh"
fi

info "Borrando esquema public..."
psql_q -c "DROP SCHEMA public CASCADE; CREATE SCHEMA public;"

exec "$ROOT/scripts/deploy.sh" "$@"
