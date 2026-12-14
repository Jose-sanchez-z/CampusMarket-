-- Verifica que scripts/seed_demo.sql dejó el dataset oficial completo (criterios de S4-T14). SOLO LECTURA.
-- Lo corre ./scripts/smoke_test.sh --con-demo.
\set ON_ERROR_STOP on
DO $$
DECLARE n int;
BEGIN
  SELECT count(*) INTO n FROM usuarios WHERE correo LIKE 'demo.%@gmail.com' AND rol='ADMIN' AND estado='ACTIVA';
  IF n <> 1 THEN RAISE EXCEPTION 'demo: se esperaba 1 ADMIN activa y hay %', n; END IF;
  SELECT count(*) INTO n FROM usuarios WHERE correo LIKE 'demo.%@gmail.com' AND rol='ESTUDIANTE' AND estado='ACTIVA';
  IF n <> 3 THEN RAISE EXCEPTION 'demo: se esperaban 3 ESTUDIANTE activas y hay %', n; END IF;
  SELECT count(*) INTO n FROM usuarios WHERE correo LIKE 'demo.%@gmail.com' AND estado='PENDIENTE';
  IF n <> 1 THEN RAISE EXCEPTION 'demo: se esperaba 1 cuenta PENDIENTE y hay %', n; END IF;
  SELECT count(*) INTO n FROM categorias WHERE activa;
  IF n < 1 THEN RAISE EXCEPTION 'demo: no hay categorías activas'; END IF;
  SELECT count(*) INTO n FROM categorias WHERE NOT activa;
  IF n < 1 THEN RAISE EXCEPTION 'demo: no hay categorías inactivas'; END IF;

  SELECT count(*) INTO n FROM productos p JOIN usuarios u ON u.id=p.vendedor_id
   WHERE u.correo='demo.vendedor@gmail.com' AND p.estado='DISPONIBLE' AND NOT p.moderado;
  IF n < 8 THEN RAISE EXCEPTION 'demo: se esperaban 8+ productos DISPONIBLE y hay %', n; END IF;
  SELECT count(*) INTO n FROM productos p JOIN descuentos d ON d.producto_id=p.id WHERE p.estado='DISPONIBLE' AND p.titulo LIKE '%(demo)';
  IF n < 1 THEN RAISE EXCEPTION 'demo: no hay productos DISPONIBLE con descuento'; END IF;
  SELECT count(*) INTO n FROM productos p WHERE p.estado='DISPONIBLE' AND p.titulo LIKE '%(demo)'
     AND NOT EXISTS (SELECT 1 FROM descuentos d WHERE d.producto_id=p.id);
  IF n < 1 THEN RAISE EXCEPTION 'demo: no hay productos DISPONIBLE sin descuento'; END IF;
  SELECT count(*) INTO n FROM contactos c JOIN usuarios u ON u.id=c.usuario_id WHERE u.correo LIKE 'demo.%' AND c.es_publico;
  IF n < 1 THEN RAISE EXCEPTION 'demo: no hay contactos públicos'; END IF;
  SELECT count(*) INTO n FROM contactos c JOIN usuarios u ON u.id=c.usuario_id WHERE u.correo LIKE 'demo.%' AND NOT c.es_publico;
  IF n < 1 THEN RAISE EXCEPTION 'demo: no hay contactos privados'; END IF;
  SELECT count(DISTINCT i.producto_id) INTO n FROM intereses i JOIN productos p ON p.id=i.producto_id WHERE p.titulo LIKE '%(demo)';
  IF n < 1 THEN RAISE EXCEPTION 'demo: no hay producto con interés'; END IF;
  SELECT count(*) INTO n FROM ventas v JOIN productos p ON p.id=v.producto_id
   WHERE p.estado='VENDIDO' AND p.titulo LIKE '%(demo)'
     AND NOT EXISTS (SELECT 1 FROM calificaciones c WHERE c.venta_id=v.id);
  IF n < 1 THEN RAISE EXCEPTION 'demo: no hay VENDIDO listo para calificar'; END IF;
  SELECT count(*) INTO n FROM ventas v JOIN productos p ON p.id=v.producto_id
   JOIN calificaciones c ON c.venta_id=v.id WHERE p.estado='VENDIDO' AND p.titulo LIKE '%(demo)';
  IF n < 1 THEN RAISE EXCEPTION 'demo: no hay VENDIDO ya calificado'; END IF;
  SELECT count(*) INTO n FROM productos WHERE titulo LIKE 'Exámenes resueltos%(demo)' AND estado='DISPONIBLE' AND NOT moderado;
  IF n <> 1 THEN RAISE EXCEPTION 'demo: falta el producto inapropiado listo para moderar'; END IF;
  SELECT count(*) INTO n FROM productos p WHERE p.titulo LIKE '%(demo)' AND NOT EXISTS (SELECT 1 FROM imagenes i WHERE i.producto_id=p.id);
  IF n <> 0 THEN RAISE EXCEPTION 'demo: % producto(s) sin imagen', n; END IF;
  RAISE NOTICE 'OK    dataset demo completo';
END $$;
