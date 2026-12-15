-- Solo lectura, inmediatamente después de cargar S1 a S4 en desarrollo.
\set ON_ERROR_STOP on
DO $$
BEGIN
  IF (SELECT count(DISTINCT v.vendedor_id) FROM ventas v JOIN calificaciones c ON c.venta_id = v.id) < 2 THEN
    RAISE EXCEPTION 'Faltan vendedores con calificaciones';
  END IF;
  IF (SELECT count(*) FROM productos WHERE caducado AND estado = 'INACTIVO' AND cantidad > 0) < 2 THEN
    RAISE EXCEPTION 'Faltan publicaciones caducadas para la prueba de renovación';
  END IF;
  IF NOT EXISTS (SELECT 1 FROM productos WHERE estado = 'DISPONIBLE'
                 AND fecha_renovacion BETWEEN now() - interval '60 days' AND now() - interval '53 days') THEN
    RAISE EXCEPTION 'Falta una publicación en el plazo de aviso';
  END IF;
  IF NOT EXISTS (SELECT 1 FROM reportes r JOIN productos p ON p.id = r.producto_id
                 WHERE r.estado = 'PENDIENTE' AND p.vendedor_id <> r.reportante_id
                 GROUP BY r.producto_id HAVING count(*) >= 2) THEN
    RAISE EXCEPTION 'Falta un producto con varios reportes pendientes';
  END IF;
  RAISE NOTICE 'OK    reputación, vigencia y reportes de S4';
END $$;
