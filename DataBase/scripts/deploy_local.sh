#!/usr/bin/env bash
# Despliegue LOCAL completo de CampusMarket (S4-T14): valida variables, migra la base y levanta backend y frontend.
#   ./scripts/deploy_local.sh                 valida → migra lo pendiente → levanta backend y frontend → smoke test
#   ./scripts/deploy_local.sh --desde-cero    además BORRA la base y la recrea desde las migraciones (pide confirmar)
#   ./scripts/deploy_local.sh --demo          además carga el dataset oficial seed_demo.sql y sus imágenes
#   ./scripts/deploy_local.sh --solo-bd       solo valida y migra (no levanta backend ni frontend)
#   ./scripts/deploy_local.sh --sin-smoke     no corre el smoke test al final
#   ./scripts/deploy_local.sh --si            no pregunta confirmaciones (para --desde-cero)
#   ./scripts/deploy_local.sh --estado        muestra si backend y frontend están corriendo
#   ./scripts/deploy_local.sh --parar         detiene backend y frontend levantados por este script
#
# Combinaciones típicas:  primera vez/demo  →  ./scripts/deploy_local.sh --desde-cero --demo
# Variables (DataBase/.env, ver .env.example): DB_NAME DB_USER DB_PASSWORD [DB_HOST DB_PORT] ENVIRONMENT
#   IMAGENES_DIR  BACKEND_PORT  FRONTEND_PORT  ARRANQUE_TIMEOUT  y, opcional, MAIL_USERNAME / MAIL_PASSWORD.
# La clave de la BD NO se escribe en ningún archivo del repo: se pasa al backend por variables de entorno
# (SPRING_DATASOURCE_*), que tienen prioridad sobre application.properties.
# Logs y PIDs en DataBase/.run/ (ignorado por Git).
set -euo pipefail
# --estado y --parar no necesitan la base: no exigen variables.
for a in "$@"; do [[ "$a" == --estado || "$a" == --parar ]] && export LIB_SIN_DB=1; done
# shellcheck disable=SC1091
source "$(dirname "${BASH_SOURCE[0]}")/lib.sh"      # falla aquí, con mensaje claro, si faltan variables requeridas

DESDE_CERO=no; DEMO=no; SOLO_BD=no; SMOKE=si; SI=no; ACCION=desplegar
for arg in "$@"; do
  case "$arg" in
    --desde-cero) DESDE_CERO=si ;;
    --demo) DEMO=si ;;
    --solo-bd) SOLO_BD=si ;;
    --sin-smoke) SMOKE=no ;;
    --si) SI=si ;;
    --estado) ACCION=estado ;;
    --parar) ACCION=parar ;;
    -h|--help) sed -n '2,18p' "${BASH_SOURCE[0]}" | sed 's/^# \{0,1\}//'; exit 0 ;;
    *) die "Opción desconocida: $arg (usa --help)" ;;
  esac
done

REPO="$(cd "$ROOT/.." && pwd)"
RUN="$ROOT/.run"; mkdir -p "$RUN"
BACKEND_PORT="${BACKEND_PORT:-8080}"
FRONTEND_PORT="${FRONTEND_PORT:-5173}"        # el CORS del backend espera 5173 (app.cors.origen)
ARRANQUE_TIMEOUT="${ARRANQUE_TIMEOUT:-240}"   # segundos máximos esperando que arranque cada servicio

pid_vivo() { [[ -f "$RUN/$1.pid" ]] && kill -0 "$(cat "$RUN/$1.pid")" 2>/dev/null; }

detener() {  # detener <backend|frontend>
  local n="$1" pid
  pid_vivo "$n" || { rm -f "$RUN/$n.pid"; return 0; }
  pid="$(cat "$RUN/$n.pid")"
  if command -v taskkill >/dev/null 2>&1; then   # Git Bash (Windows): hay que usar el PID de Windows y matar el árbol
    taskkill //PID "$(cat "/proc/$pid/winpid" 2>/dev/null || echo "$pid")" //T //F >/dev/null 2>&1 || true
  else kill -- "-$pid" 2>/dev/null || kill "$pid" 2>/dev/null || true; pkill -P "$pid" 2>/dev/null || true; fi
  rm -f "$RUN/$n.pid"; info "$n detenido."
}

if [[ "$ACCION" == estado ]]; then
  for n in backend frontend; do
    if pid_vivo "$n"; then echo "$n: corriendo (pid $(cat "$RUN/$n.pid"))"; else echo "$n: detenido"; fi
  done
  exit 0
fi
if [[ "$ACCION" == parar ]]; then detener frontend; detener backend; exit 0; fi

# ---------------------------------------------------------------- 1) Validaciones
info "1/6 Validando entorno..."
[[ "$ENVIRONMENT" != prod ]] || die "deploy_local.sh es solo para desarrollo local (ENVIRONMENT=prod). En producción usa ./scripts/deploy.sh para migrar."
need psql; need curl
if [[ "$SOLO_BD" == no ]]; then
  need java; need node; need npm
  JLINEA="$(java -version 2>&1 | grep -m1 ' version "' || true)"
  JV="$(sed -E 's/.*version "([0-9]+)[."].*/\1/' <<<"$JLINEA")"
  [[ "$JV" =~ ^[0-9]+$ && "$JV" -ge 17 ]] || die "Se necesita Java 17 o superior (tienes: ${JLINEA:-no se pudo leer la versión})."
  NV="$(node -v | sed -E 's/v([0-9]+).*/\1/')"
  [[ "$NV" -ge 20 ]] || die "Se necesita Node 20 o superior (tienes $(node -v))."
  [[ -f "$REPO/backend/mvnw" ]] || die "No se encontró backend/mvnw (¿ejecutas desde el repositorio completo?)."
  [[ -f "$REPO/frontend/package.json" ]] || die "No se encontró frontend/package.json."
fi
psql_q -c "SELECT 1" >/dev/null 2>&1 || die "No se pudo conectar a PostgreSQL con las variables de .env (host=$DB_HOST puerto=$DB_PORT usuario=${DB_USER:-?}). ¿Está levantado? (docker compose up -d)"
info "    Variables OK · base '$(db_name)' en $DB_HOST:$DB_PORT · ENVIRONMENT=$ENVIRONMENT"

# ---------------------------------------------------------------- 2) Migraciones
if [[ "$DESDE_CERO" == si ]]; then
  echo "⚠ Se va a BORRAR todo el contenido de la base '$(db_name)' y recrearla desde las migraciones."
  if [[ "$SI" != si ]]; then
    read -r -p "  Escribe el nombre de la base para confirmar: " RESP
    [[ "$RESP" == "$(db_name)" ]] || die "Cancelado."
  fi
  info "2/6 Base desde cero (reset + migraciones)..."
  "$ROOT/scripts/reset.sh"
else
  info "2/6 Migraciones pendientes..."
  "$ROOT/scripts/deploy.sh"
fi

# ---------------------------------------------------------------- 3) Demo
if [[ "$DEMO" == si ]]; then
  info "3/6 Cargando dataset de demostración..."
  psql "$DATABASE_URL" -v ON_ERROR_STOP=1 -q -f "$ROOT/scripts/seed_demo.sql"
  mkdir -p "$IMAGENES_DIR"
  cp -f "$ROOT"/demo/imagenes/*.png "$IMAGENES_DIR"/
  info "    Datos demo cargados · imágenes copiadas a $IMAGENES_DIR"
else
  info "3/6 Sin dataset de demostración (usa --demo para cargarlo)."
fi

if [[ "$SOLO_BD" == si ]]; then
  info "Listo (solo base de datos)."
  [[ "$SMOKE" == si ]] && "$ROOT/scripts/smoke_test.sh" --solo-bd $([[ "$DEMO" == si ]] && echo --con-demo)
  exit 0
fi

# ---------------------------------------------------------------- 4) Backend
esperar() {  # esperar <nombre> <url> <código esperado>
  local t=0 c
  while (( t < ARRANQUE_TIMEOUT )); do
    c="$(curl -s -m 5 -o /dev/null -w '%{http_code}' "$2" 2>/dev/null || true)"
    [[ "$c" == "$3" ]] && return 0
    pid_vivo "$1" || die "$1 se detuvo al arrancar. Revisa el log: $RUN/$1.log"
    sleep 3; t=$((t+3))
  done
  die "$1 no respondió en ${ARRANQUE_TIMEOUT}s. Revisa el log: $RUN/$1.log"
}
puerto_ocupado() { curl -s -m 2 -o /dev/null "http://localhost:$1" 2>/dev/null; }

arrancar() {  # arrancar <nombre> <directorio> <comando...>
  # El envoltorio guarda su propio PID ($$) y luego se reemplaza por el comando (exec): el PID guardado
  # es el del servicio real (y, con setsid, el de su grupo de procesos, para poder detener todo el árbol).
  local n="$1" dir="$2"; shift 2
  local usar_setsid=""; command -v setsid >/dev/null 2>&1 && usar_setsid="setsid"
  ( cd "$dir" && nohup $usar_setsid bash -c 'echo $$ > "$1"; shift; exec "$@"' _ "$RUN/$n.pid" "$@" >"$RUN/$n.log" 2>&1 & )
  local t=0; while [[ ! -s "$RUN/$n.pid" && $t -lt 20 ]]; do sleep 0.2; t=$((t+1)); done
}

info "4/6 Backend (Spring Boot) en el puerto $BACKEND_PORT..."
detener backend
puerto_ocupado "$BACKEND_PORT" && die "El puerto $BACKEND_PORT ya está ocupado por otro proceso (¿un backend abierto desde el IDE?). Ciérralo e intenta de nuevo."
IMG_ABS="$(mkdir -p "$IMAGENES_DIR" && cd "$IMAGENES_DIR" && pwd)"
export SPRING_DATASOURCE_URL="jdbc:postgresql://${DB_HOST}:${DB_PORT}/$(db_name)"
export SPRING_DATASOURCE_USERNAME="${DB_USER:-$(psql_q -c 'SELECT current_user')}"
[[ -n "${DB_PASSWORD:-}" ]] && export SPRING_DATASOURCE_PASSWORD="$DB_PASSWORD"
export SERVER_PORT="$BACKEND_PORT"
export APP_IMAGENES_DIRECTORIO="$IMG_ABS"
[[ -n "${MAIL_USERNAME:-}" ]] && export SPRING_MAIL_USERNAME="$MAIL_USERNAME"
[[ -n "${MAIL_PASSWORD:-}" ]] && export SPRING_MAIL_PASSWORD="$MAIL_PASSWORD"
arrancar backend "$REPO/backend" bash ./mvnw -q spring-boot:run
info "    Esperando al backend (la primera vez descarga dependencias y puede tardar varios minutos)..."
esperar backend "http://localhost:$BACKEND_PORT/categorias" 200
info "    Backend listo."

# ---------------------------------------------------------------- 5) Frontend
info "5/6 Frontend (Vue + Vite) en el puerto $FRONTEND_PORT..."
detener frontend
puerto_ocupado "$FRONTEND_PORT" && die "El puerto $FRONTEND_PORT ya está ocupado (el backend solo acepta CORS desde 5173). Cierra el otro proceso."
[[ -d "$REPO/frontend/node_modules" ]] || { info "    Instalando dependencias del frontend (npm ci)..."; ( cd "$REPO/frontend" && npm ci --no-audit --no-fund >"$RUN/npm.log" 2>&1 ) || die "npm ci falló. Revisa $RUN/npm.log"; }
arrancar frontend "$REPO/frontend" npm run dev -- --host 127.0.0.1
esperar frontend "http://127.0.0.1:$FRONTEND_PORT/" 200
info "    Frontend listo."

# ---------------------------------------------------------------- 6) Smoke
if [[ "$SMOKE" == si ]]; then
  info "6/6 Smoke test..."
  API_URL="http://localhost:$BACKEND_PORT" "$ROOT/scripts/smoke_test.sh" $([[ "$DEMO" == si ]] && echo --con-demo)
else
  info "6/6 Smoke test omitido (--sin-smoke)."
fi

echo
echo "CampusMarket está corriendo:"
echo "   Frontend: http://localhost:$FRONTEND_PORT"
echo "   Backend:  http://localhost:$BACKEND_PORT"
[[ "$DEMO" == si ]] && echo "   Cuentas demo: demo.admin@gmail.com (Admin123*) · demo.vendedor / demo.comprador / demo.tercero @gmail.com (Campus123*)"
echo "   Detener:  ./scripts/deploy_local.sh --parar      Logs: DataBase/.run/"
