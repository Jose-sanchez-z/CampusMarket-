#!/usr/bin/env bash
# Smoke test AMPLIADO (S4-T14): BD + endpoints críticos del backend.
#   ./scripts/smoke_test.sh                  BD + API (el backend debe estar levantado)
#   ./scripts/smoke_test.sh --solo-bd        solo la parte de BD (sin backend)
#   ./scripts/smoke_test.sh --con-demo       además verifica que seed_demo.sql dejó el dataset completo
#   ./scripts/smoke_test.sh --completo       SOLO desarrollo local: reset + semillas S1-S4 + seed_demo + todo lo anterior
#                                            (BORRA la base; se niega en prod o en servidores no locales)
#
# Es NO destructivo salvo --completo: las pruebas SQL corren dentro de transacciones con ROLLBACK.
# Pasos: 1) la BD responde · 2) migraciones al día · 3) existen todas las tablas (y la moderación)
#        4) pruebas SQL (db/tests/*.sql) · 5) auditoría de integridad (0 ERROR) · 6) endpoints HTTP.
# Variables: API_URL (por defecto http://localhost:8080). Cuentas de demo: DEMO_ADMIN / DEMO_ESTUDIANTE (correo)
# y DEMO_CLAVE_ADMIN / DEMO_CLAVE_ESTUDIANTE.  Sale con código 0 solo si TODO pasó.
set -euo pipefail
# shellcheck disable=SC1091
source "$(dirname "${BASH_SOURCE[0]}")/lib.sh"
need psql

SOLO_BD=no; CON_DEMO=no; COMPLETO=no
for arg in "$@"; do
  case "$arg" in
    --solo-bd) SOLO_BD=si ;;
    --con-demo) CON_DEMO=si ;;
    --completo) COMPLETO=si; CON_DEMO=si ;;
    -h|--help) sed -n '2,15p' "${BASH_SOURCE[0]}" | sed 's/^# \{0,1\}//'; exit 0 ;;
    *) die "Opción desconocida: $arg (usa --help)" ;;
  esac
done

API_URL="${API_URL:-http://localhost:8080}"; API_URL="${API_URL%/}"
DEMO_ADMIN="${DEMO_ADMIN:-demo.admin@gmail.com}";           DEMO_CLAVE_ADMIN="${DEMO_CLAVE_ADMIN:-Admin123*}"
DEMO_ESTUDIANTE="${DEMO_ESTUDIANTE:-demo.vendedor@gmail.com}"; DEMO_CLAVE_ESTUDIANTE="${DEMO_CLAVE_ESTUDIANTE:-Campus123*}"

FALLOS=0
paso() { echo; echo "== $* =="; }
ok()   { echo "   OK    $*"; }
mal()  { echo "   FALLO $*" >&2; FALLOS=$((FALLOS+1)); }

# --- Modo completo: base desde cero (peligroso: solo local) ---------------------------------------
if [[ "$COMPLETO" == si ]]; then
  paso "0/6 Base desde cero + semillas + demo (--completo)"
  "$ROOT/scripts/reset.sh" --seed
fi

correr_sql() {  # $1 = archivo .sql de db/tests; en Windows (Git Bash) \o /dev/null se cambia por NUL
  local f="$1" salida
  if [[ "${OSTYPE:-}" == msys* || "${OSTYPE:-}" == cygwin* ]]; then
    salida="$(sed 's|\\o /dev/null|\\o NUL|g' "$f" | psql "$DATABASE_URL" -v ON_ERROR_STOP=1 -q -At 2>&1)" && { ok "$(basename "$f")"; return; }
  else
    salida="$(psql "$DATABASE_URL" -v ON_ERROR_STOP=1 -q -At -f "$f" 2>&1)" && { ok "$(basename "$f")"; return; }
  fi
  mal "$(basename "$f")"; echo "$salida" | tail -n 8 | sed 's/^/         /' >&2
}

paso "1/6 La base responde"
if VER="$(psql_q -c 'SHOW server_version' 2>&1)"; then ok "PostgreSQL ${VER%% *}, base '$(db_name)', ENVIRONMENT=$ENVIRONMENT"
else echo "   FALLO no se pudo conectar: $VER" >&2; echo; echo "SMOKE TEST: FALLÓ" >&2; exit 1; fi

paso "2/6 Migraciones al día"
if "$ROOT/scripts/deploy.sh" --check >/dev/null 2>&1; then ok "base al día con db/migration/ ($(ls "$ROOT"/db/migration/V*.sql | wc -l | tr -d ' ') migraciones)"
else mal "migraciones pendientes o inconsistentes (mira el detalle con ./scripts/deploy.sh --check)"; fi

paso "3/6 Existen todas las tablas del sistema"
TABLAS="usuarios tokens sesiones tokens_recuperacion contactos categorias productos imagenes descuentos intereses ventas calificaciones reportes listas_favoritos favoritos"
FALTAN=""
for t in $TABLAS; do
  [[ "$(psql_q -c "SELECT to_regclass('public.$t') IS NOT NULL")" == t ]] || FALTAN="$FALTAN $t"
done
if [[ -z "$FALTAN" ]]; then ok "las $(wc -w <<<"$TABLAS" | tr -d ' ') tablas existen"; else mal "faltan tablas:$FALTAN"; fi
# Moderación (V6): el esquema NO tiene una tabla 'moderaciones'; la moderación vive en columnas de productos.
if [[ "$(psql_q -c "SELECT count(*) FROM information_schema.columns WHERE table_schema='public' AND table_name='productos' AND column_name IN ('moderado','motivo_moderacion')")" == 2 ]]; then
  ok "moderación: productos.moderado y productos.motivo_moderacion (V6)"
else mal "falta la moderación de V6 (columnas productos.moderado / motivo_moderacion): ¿aplicaste V6?"; fi

paso "4/6 Pruebas SQL (transaccionales, no dejan datos)"
shopt -s nullglob
for f in "$ROOT"/db/tests/*.sql "$ROOT"/db/tests/flujos/*.sql; do correr_sql "$f"; done
if [[ "$COMPLETO" == si ]]; then
  correr_sql "$ROOT/db/tests/con_semillas/semillas_s1_s3.sql"
  correr_sql "$ROOT/db/tests/con_semillas/semillas_s4.sql"
fi
if [[ "$CON_DEMO" == si ]]; then
  if [[ "$ENVIRONMENT" == prod ]]; then mal "no se verifica el dataset demo con ENVIRONMENT=prod"
  else
    if [[ "$COMPLETO" == si ]]; then psql "$DATABASE_URL" -v ON_ERROR_STOP=1 -q -f "$ROOT/scripts/seed_demo.sql" >/dev/null && ok "seed_demo.sql cargado"; fi
    correr_sql "$ROOT/db/tests/con_demo/seed_demo_verificacion.sql"
  fi
fi

paso "5/6 Auditoría de integridad"
AUD="$(mktemp)"
if "$ROOT/scripts/auditar.sh" >"$AUD" 2>&1; then ok "0 ERROR en la auditoría"
else mal "la auditoría reportó ERROR:"; grep -E "^ERROR" "$AUD" | head -n 10 | sed 's/^/         /' >&2; fi
rm -f "$AUD"

paso "6/6 Endpoints críticos ($API_URL)"
if [[ "$SOLO_BD" == si ]]; then
  echo "   (omitido: --solo-bd)"
else
  need curl
  TMP="$(mktemp -d)"; trap 'rm -rf "$TMP"' EXIT

  # http <nombre> <código esperado> <curl args...>  -> guarda cuerpo en $TMP/cuerpo y cabeceras en $TMP/cab
  http() {
    local nombre="$1" esperado="$2" codigo; shift 2
    codigo="$(curl -s -m 15 -o "$TMP/cuerpo" -D "$TMP/cab" -w '%{http_code}' "$@" 2>/dev/null || true)"
    if [[ "$codigo" == "$esperado" ]]; then ok "$nombre -> $codigo"; return 0; fi
    mal "$nombre -> se esperaba $esperado y llegó ${codigo:-sin respuesta}"; return 1
  }

  if ! curl -s -m 10 -o /dev/null "$API_URL/categorias"; then
    mal "el backend no responde en $API_URL. Levántalo con ./scripts/deploy_local.sh (o usa --solo-bd)"
  else
    http "GET /categorias" 200 "$API_URL/categorias" || true
    if http "GET /productos" 200 "$API_URL/productos" ; then
      for campo in contenido pagina totalPaginas; do
        grep -q "\"$campo\"" "$TMP/cuerpo" && ok "   /productos incluye '$campo'" || mal "   /productos no incluye '$campo'"
      done
    fi
    PID="$(psql_q -c "SELECT min(id) FROM productos WHERE estado='DISPONIBLE' AND NOT moderado")"
    if [[ -n "$PID" ]]; then http "GET /productos/$PID (producto sembrado)" 200 "$API_URL/productos/$PID" || true
    else mal "no hay productos DISPONIBLE sembrados para probar el detalle (carga el demo: ./scripts/deploy_local.sh --demo)"; fi

    login() {  # login <correo> <clave> <archivo de cookies>  -> 0 si 200 y cookie HttpOnly
      local cuerpo; cuerpo="$(printf '{"correo":"%s","password":"%s"}' "$1" "$2")"
      http "POST /auth/login ($1)" 200 -c "$3" -X POST -H 'Content-Type: application/json' -d "$cuerpo" "$API_URL/auth/login" || return 1
      if grep -i '^set-cookie: *CM_SESION=' "$TMP/cab" | grep -qi 'HttpOnly'; then ok "   cookie CM_SESION con HttpOnly"
      else mal "   la respuesta no trae la cookie CM_SESION con HttpOnly"; return 1; fi
    }
    login "$DEMO_ESTUDIANTE" "$DEMO_CLAVE_ESTUDIANTE" "$TMP/est.jar" || echo "         (¿cargaste el demo? ./scripts/deploy_local.sh --demo)" >&2
    login "$DEMO_ADMIN" "$DEMO_CLAVE_ADMIN" "$TMP/adm.jar" || true

    http "GET /admin/productos sin sesión" 401 "$API_URL/admin/productos" || true
    http "GET /admin/productos como estudiante" 403 -b "$TMP/est.jar" "$API_URL/admin/productos" || true
    http "GET /admin/productos como ADMIN" 200 -b "$TMP/adm.jar" "$API_URL/admin/productos" || true
  fi
fi

echo
if (( FALLOS == 0 )); then echo "SMOKE TEST: TODO OK"; else echo "SMOKE TEST: $FALLOS FALLO(S)" >&2; exit 1; fi
