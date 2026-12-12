-- Comprueba que las semillas db/seeds/S1..S3 están completas. SOLO LECTURA.
-- Lo corre ./scripts/smoke_test.sh --completo justo después de cargarlas (antes de seed_demo.sql).
\set ON_ERROR_STOP on
DO $$
DECLARE n int;
BEGIN
  SELECT count(*) INTO n FROM usuarios WHERE estado='PENDIENTE';
  IF n <> 3 THEN RAISE EXCEPTION 'se esperaban 3 usuarios PENDIENTE y hay %', n; END IF;
  SELECT count(*) INTO n FROM usuarios WHERE estado='ACTIVA';
  IF n < 4 THEN RAISE EXCEPTION 'se esperaban al menos 4 usuarios ACTIVA y hay %', n; END IF;
  SELECT count(*) INTO n FROM tokens WHERE NOT usado AND fecha_vencimiento > now();
  IF n < 1 THEN RAISE EXCEPTION 'no hay tokens vigentes'; END IF;
  SELECT count(*) INTO n FROM tokens WHERE NOT usado AND fecha_vencimiento <= now();
  IF n < 1 THEN RAISE EXCEPTION 'no hay tokens vencidos'; END IF;
  SELECT count(*) INTO n FROM tokens WHERE usado;
  IF n < 1 THEN RAISE EXCEPTION 'no hay tokens usados'; END IF;
  SELECT count(*) INTO n FROM sesiones WHERE revocada;
  IF n < 1 THEN RAISE EXCEPTION 'no hay sesiones revocadas'; END IF;
  SELECT count(*) INTO n FROM contactos WHERE es_publico;
  IF n < 1 THEN RAISE EXCEPTION 'no hay contactos públicos'; END IF;
  SELECT count(*) INTO n FROM contactos WHERE NOT es_publico;
  IF n < 1 THEN RAISE EXCEPTION 'no hay contactos privados'; END IF;
  SELECT count(*) INTO n FROM categorias WHERE activa;
  IF n < 6 THEN RAISE EXCEPTION 'se esperaban al menos 6 categorías activas y hay %', n; END IF;
  SELECT count(*) INTO n FROM categorias WHERE NOT activa;
  IF n < 1 THEN RAISE EXCEPTION 'no hay categorías inactivas'; END IF;
  SELECT count(*) INTO n FROM productos WHERE estado='DISPONIBLE';
  IF n < 1 THEN RAISE EXCEPTION 'no hay productos DISPONIBLE'; END IF;
  SELECT count(*) INTO n FROM productos WHERE estado='INACTIVO';
  IF n < 1 THEN RAISE EXCEPTION 'no hay productos INACTIVO'; END IF;
  SELECT count(*) INTO n FROM tokens_recuperacion WHERE NOT usado AND vencimiento > now();
  IF n < 1 THEN RAISE EXCEPTION 'no hay tokens de recuperación vigentes'; END IF;
  SELECT count(*) INTO n FROM tokens_recuperacion WHERE NOT usado AND vencimiento <= now();
  IF n < 1 THEN RAISE EXCEPTION 'no hay tokens de recuperación vencidos'; END IF;
  SELECT count(*) INTO n FROM tokens_recuperacion WHERE usado;
  IF n < 1 THEN RAISE EXCEPTION 'no hay tokens de recuperación usados'; END IF;
  SELECT count(*) INTO n FROM descuentos;
  IF n < 1 THEN RAISE EXCEPTION 'no hay descuentos sembrados'; END IF;
  SELECT count(*) INTO n FROM intereses;
  IF n < 1 THEN RAISE EXCEPTION 'no hay intereses sembrados'; END IF;
  SELECT count(*) INTO n FROM ventas;
  IF n < 1 THEN RAISE EXCEPTION 'no hay ventas sembradas'; END IF;
  SELECT count(*) INTO n FROM calificaciones;
  IF n < 1 THEN RAISE EXCEPTION 'no hay calificaciones sembradas'; END IF;
  RAISE NOTICE 'OK    semillas cubren Sprint 1, Sprint 2 y Sprint 3';
END $$;
