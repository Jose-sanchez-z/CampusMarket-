#!/usr/bin/env bash
# Prueba de concurrencia real (S3-T14): dos sesiones psql simultáneas intentan
# comprar el mismo producto al mismo tiempo. Solo UNA debe lograr la venta.
set -euo pipefail

export PGCLIENTENCODING=UTF8
DATABASE_URL="${DATABASE_URL:-postgresql://campus:campus@localhost:5432/campusmarket}"
PSQL=(psql "$DATABASE_URL" -v ON_ERROR_STOP=1 -q -At)

# 1) Crear producto temporal DISPONIBLE para la prueba
PROD_ID="$("${PSQL[@]}" -c "
  INSERT INTO productos (vendedor_id, categoria_id, titulo, descripcion, precio, estado)
  SELECT u.id, c.id, 'Prod Concurrencia S3', 'Prueba 2 sesiones simultaneas', 50000.00, 'DISPONIBLE'
    FROM usuarios u, categorias c
   WHERE u.correo = 'activa1@gmail.com' AND c.nombre = 'Otros'
  RETURNING id;
")"

echo ">> Producto temporal creado con id=$PROD_ID (estado=DISPONIBLE)"
echo ">> Lanzando 2 sesiones concurrentes para comprar id=$PROD_ID..."

intentar_compra() {
  local etiqueta="$1"
  local correo_comprador="$2"
  local salida
  set +e
  salida="$(psql "$DATABASE_URL" -v ON_ERROR_STOP=1 -At <<SQL 2>&1
BEGIN;
DO \$\$
DECLARE
  v_estado text;
  v_vend   bigint;
  v_comp   bigint;
BEGIN
  SELECT estado, vendedor_id INTO v_estado, v_vend
    FROM productos WHERE id = $PROD_ID FOR UPDATE;
  SELECT id INTO v_comp FROM usuarios WHERE correo = '$correo_comprador';

  IF v_estado <> 'DISPONIBLE' THEN
    RAISE EXCEPTION 'RECHAZADA: producto en estado %', v_estado;
  END IF;

  -- Simula breve procesamiento dentro de la transacción para forzar contención
  PERFORM pg_sleep(0.3);

  INSERT INTO ventas (producto_id, comprador_id, vendedor_id)
  VALUES ($PROD_ID, v_comp, v_vend);

  UPDATE productos SET estado = 'VENDIDO' WHERE id = $PROD_ID;
END \$\$;
COMMIT;
SQL
)"
  local rc=$?
  set -e
  if [[ $rc -eq 0 ]]; then
    echo "   [$etiqueta] EXITO -> venta confirmada"
  else
    echo "   [$etiqueta] BLOQUEADA/RECHAZADA -> $(echo "$salida" | tr '\n' ' ')"
  fi
}

intentar_compra "Sesión 1 (activa2)"     "activa2@gmail.com"     &
PID1=$!
intentar_compra "Sesión 2 (interesado3)" "interesado3@gmail.com" &
PID2=$!

wait "$PID1" "$PID2"

VENTAS_COUNT="$("${PSQL[@]}" -c "SELECT count(*) FROM ventas WHERE producto_id = $PROD_ID;")"
ESTADO_FINAL="$("${PSQL[@]}" -c "SELECT estado FROM productos WHERE id = $PROD_ID;")"

echo ">> Resultado final: ventas=$VENTAS_COUNT, estado=$ESTADO_FINAL"

# Limpieza del producto temporal (orden seguro por FK RESTRICT en ventas)
"${PSQL[@]}" -c "DELETE FROM ventas WHERE producto_id = $PROD_ID; DELETE FROM productos WHERE id = $PROD_ID;" >/dev/null

if [[ "$VENTAS_COUNT" != "1" || "$ESTADO_FINAL" != "VENDIDO" ]]; then
  echo "FALLO: se esperaba exactamente 1 venta y estado VENDIDO."
  exit 1
fi
echo "OK    Concurrencia verificada: 2 intentos simultáneos -> exactamente 1 venta."
