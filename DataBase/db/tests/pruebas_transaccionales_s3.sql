-- =====================================================================
-- CampusMarket - Pruebas transaccionales y restricciones Sprint 3 (S3-T14)
-- Todo corre dentro de una transacción que se REVIERTE: no deja basura.
-- Ejecutar con:  ./scripts/smoke_test.sh
-- =====================================================================
\set ON_ERROR_STOP on
\set QUIET on
BEGIN;
\o /dev/null

CREATE FUNCTION pg_temp.debe_fallar(nombre text, sentencia text, esperado text)
RETURNS void LANGUAGE plpgsql AS $$
BEGIN
  BEGIN
    EXECUTE sentencia;
  EXCEPTION WHEN OTHERS THEN
    IF SQLSTATE = esperado THEN
      RAISE NOTICE 'OK    %  (rechazado con %)', nombre, SQLSTATE;
      RETURN;
    END IF;
    RAISE EXCEPTION 'FALLO % : se esperaba % y llegó % (%)', nombre, esperado, SQLSTATE, SQLERRM;
  END;
  RAISE EXCEPTION 'FALLO % : la sentencia NO fue rechazada', nombre;
END $$;

CREATE FUNCTION pg_temp.afirmar(nombre text, condicion boolean)
RETURNS void LANGUAGE plpgsql AS $$
BEGIN
  IF condicion IS TRUE THEN
    RAISE NOTICE 'OK    %', nombre;
  ELSE
    RAISE EXCEPTION 'FALLO %', nombre;
  END IF;
END $$;

-- ---------------------------------------------------------------------
-- 1) Existencia de tablas del Sprint 3
-- ---------------------------------------------------------------------
SELECT pg_temp.afirmar('tabla descuentos existe',     to_regclass('public.descuentos')     IS NOT NULL);
SELECT pg_temp.afirmar('tabla intereses existe',      to_regclass('public.intereses')      IS NOT NULL);
SELECT pg_temp.afirmar('tabla ventas existe',         to_regclass('public.ventas')         IS NOT NULL);
SELECT pg_temp.afirmar('tabla calificaciones existe', to_regclass('public.calificaciones') IS NOT NULL);

-- ---------------------------------------------------------------------
-- 2) Datos base aislados para la prueba
-- ---------------------------------------------------------------------
INSERT INTO usuarios (correo, nombre, password_hash, estado) VALUES
  ('s3.vendedor@gmail.com',   'Vendedor S3',   '$2a$10$hashs3', 'ACTIVA'),
  ('s3.comprador1@gmail.com', 'Comprador Uno', '$2a$10$hashs3', 'ACTIVA'),
  ('s3.comprador2@gmail.com', 'Comprador Dos', '$2a$10$hashs3', 'ACTIVA');

INSERT INTO categorias (nombre) VALUES ('CatPruebaS3');

INSERT INTO productos (vendedor_id, categoria_id, titulo, descripcion, precio, estado)
SELECT u.id, c.id, v.titulo, 'Descripción válida S3', v.precio, 'DISPONIBLE'
  FROM (VALUES
    ('Prod S3 Venta Exitosa',   45000.00),
    ('Prod S3 Venta Rollback',  30000.00),
    ('Prod S3 Descuento',       60000.00)
  ) AS v(titulo, precio)
  JOIN usuarios u   ON u.correo = 's3.vendedor@gmail.com'
  JOIN categorias c ON c.nombre = 'CatPruebaS3';

-- ---------------------------------------------------------------------
-- 3) Restricciones de negocio Sprint 3 (HU-11, HU-12, HU-13, HU-14)
-- ---------------------------------------------------------------------
-- Descuentos: rango 1..99
SELECT pg_temp.debe_fallar(
  'S3 descuento = 0 falla ck_descuentos_porcentaje',
  $q$INSERT INTO descuentos (producto_id, porcentaje)
     SELECT id, 0 FROM productos WHERE titulo = 'Prod S3 Descuento'$q$,
  '23514');

SELECT pg_temp.debe_fallar(
  'S3 descuento = 110 falla ck_descuentos_porcentaje',
  $q$INSERT INTO descuentos (producto_id, porcentaje)
     SELECT id, 110 FROM productos WHERE titulo = 'Prod S3 Descuento'$q$,
  '23514');

INSERT INTO descuentos (producto_id, porcentaje)
SELECT id, 25 FROM productos WHERE titulo = 'Prod S3 Descuento';
SELECT pg_temp.afirmar('S3 descuento válido (25%) insertado',
  EXISTS (SELECT 1 FROM descuentos d JOIN productos p ON p.id = d.producto_id
           WHERE p.titulo = 'Prod S3 Descuento' AND d.porcentaje = 25));

-- Intereses: unicidad (producto_id, comprador_id)
INSERT INTO intereses (producto_id, comprador_id)
SELECT p.id, u.id
  FROM productos p, usuarios u
 WHERE p.titulo = 'Prod S3 Venta Exitosa' AND u.correo = 's3.comprador1@gmail.com';

SELECT pg_temp.debe_fallar(
  'S3 interés repetido falla uq_intereses_producto_comprador',
  $q$INSERT INTO intereses (producto_id, comprador_id)
     SELECT p.id, u.id
       FROM productos p, usuarios u
      WHERE p.titulo = 'Prod S3 Venta Exitosa' AND u.correo = 's3.comprador1@gmail.com'$q$,
  '23505');

-- ---------------------------------------------------------------------
-- 4) Pruebas transaccionales de venta (HU-13)
-- ---------------------------------------------------------------------
-- Caso A: Reversión ante error (atomicidad)
-- Se cambia el estado a VENDIDO y luego falla la inserción en ventas;
-- la subtransacción se revierte y el producto debe seguir DISPONIBLE sin venta.
DO $$
DECLARE
  v_prod bigint;
  v_vend bigint;
BEGIN
  SELECT id INTO v_prod FROM productos WHERE titulo = 'Prod S3 Venta Rollback';
  SELECT id INTO v_vend FROM usuarios  WHERE correo = 's3.vendedor@gmail.com';

  BEGIN
    UPDATE productos SET estado = 'VENDIDO', cantidad = 0 WHERE id = v_prod;
    -- Falla intencionalmente por ck_venta_partes (comprador = vendedor)
    INSERT INTO ventas (producto_id, comprador_id, vendedor_id)
    VALUES (v_prod, v_vend, v_vend);
    RAISE EXCEPTION 'Debió fallar ck_ventas_partes';
  EXCEPTION WHEN check_violation THEN
    -- El bloque BEGIN..EXCEPTION en PL/pgSQL revierte automáticamente el UPDATE anterior
    RAISE NOTICE 'OK    S3 transacción fallida revertida (ck_ventas_partes rechazada con 23514)';
  END;
END $$;

SELECT pg_temp.afirmar(
  'S3 reversión ante error: producto sigue DISPONIBLE y sin venta',
  EXISTS (SELECT 1 FROM productos WHERE titulo = 'Prod S3 Venta Rollback' AND estado = 'DISPONIBLE')
  AND NOT EXISTS (SELECT 1 FROM ventas v JOIN productos p ON p.id = v.producto_id
                   WHERE p.titulo = 'Prod S3 Venta Rollback'));

-- Caso B: Éxito atómico de venta (bloqueo FOR UPDATE + venta + estado VENDIDO)
DO $$
DECLARE
  v_prod   bigint;
  v_vend   bigint;
  v_comp1  bigint;
  v_estado text;
BEGIN
  SELECT id INTO v_prod  FROM productos WHERE titulo = 'Prod S3 Venta Exitosa';
  SELECT id INTO v_vend  FROM usuarios  WHERE correo = 's3.vendedor@gmail.com';
  SELECT id INTO v_comp1 FROM usuarios  WHERE correo = 's3.comprador1@gmail.com';

  SELECT estado INTO v_estado FROM productos WHERE id = v_prod FOR UPDATE;
  IF v_estado <> 'DISPONIBLE' THEN
    RAISE EXCEPTION 'El producto debía estar DISPONIBLE';
  END IF;

  INSERT INTO ventas (producto_id, comprador_id, vendedor_id)
  VALUES (v_prod, v_comp1, v_vend);

  UPDATE productos SET estado = 'VENDIDO', cantidad = 0 WHERE id = v_prod;

  RAISE NOTICE 'OK    S3 transacción de venta exitosa (venta creada y producto VENDIDO)';
END $$;

SELECT pg_temp.afirmar(
  'S3 venta exitosa: producto en estado VENDIDO con 1 venta',
  EXISTS (SELECT 1 FROM productos WHERE titulo = 'Prod S3 Venta Exitosa' AND estado = 'VENDIDO')
  AND (SELECT count(*) = 1 FROM ventas v JOIN productos p ON p.id = v.producto_id
        WHERE p.titulo = 'Prod S3 Venta Exitosa'));

-- Caso C: el comprador no se repite aunque haya más unidades.
SELECT pg_temp.debe_fallar('Venta repetida del mismo comprador',
  $q$INSERT INTO ventas (producto_id, comprador_id, vendedor_id)
     SELECT v.producto_id, v.comprador_id, v.vendedor_id FROM ventas v
       JOIN productos p ON p.id = v.producto_id WHERE p.titulo = 'Prod S3 Venta Exitosa'$q$, '23505');

-- Caso D: dos compradores distintos. Saldo conocido, sin reposiciones.
UPDATE productos SET cantidad = 5 WHERE titulo = 'Prod S3 Venta Rollback';
INSERT INTO ventas (producto_id, comprador_id, vendedor_id, cantidad)
SELECT p.id, u.id, p.vendedor_id, 2 FROM productos p CROSS JOIN usuarios u
WHERE p.titulo = 'Prod S3 Venta Rollback' AND u.correo IN ('s3.comprador1@gmail.com', 's3.comprador2@gmail.com');
UPDATE productos SET cantidad = cantidad - 4 WHERE titulo = 'Prod S3 Venta Rollback';
SELECT pg_temp.afirmar('Dos ventas parciales conservan el saldo inicial',
  (SELECT p.cantidad = 1 AND p.cantidad + sum(v.cantidad) = 5
   FROM productos p JOIN ventas v ON v.producto_id = p.id
   WHERE p.titulo = 'Prod S3 Venta Rollback' GROUP BY p.id));
SELECT pg_temp.debe_fallar('Venta sin unidades',
  $q$UPDATE ventas SET cantidad = 0 WHERE producto_id IN
      (SELECT id FROM productos WHERE titulo = 'Prod S3 Venta Rollback')$q$, '23514');

-- ---------------------------------------------------------------------
-- 5) Calificaciones (HU-14)
-- ---------------------------------------------------------------------
SELECT pg_temp.debe_fallar(
  'S3 calificación con 0 estrellas falla ck_calificaciones_estrellas',
  $q$INSERT INTO calificaciones (venta_id, estrellas, comentario)
     SELECT v.id, 0, 'Inválida'
       FROM ventas v JOIN productos p ON p.id = v.producto_id
      WHERE p.titulo = 'Prod S3 Venta Exitosa'$q$,
  '23514');

SELECT pg_temp.debe_fallar(
  'S3 calificación con 6 estrellas falla ck_calificaciones_estrellas',
  $q$INSERT INTO calificaciones (venta_id, estrellas, comentario)
     SELECT v.id, 6, 'Inválida'
       FROM ventas v JOIN productos p ON p.id = v.producto_id
      WHERE p.titulo = 'Prod S3 Venta Exitosa'$q$,
  '23514');

INSERT INTO calificaciones (venta_id, estrellas, comentario)
SELECT v.id, 5, 'Excelente vendedor'
  FROM ventas v JOIN productos p ON p.id = v.producto_id
 WHERE p.titulo = 'Prod S3 Venta Exitosa';

SELECT pg_temp.debe_fallar(
  'S3 segunda calificación de la misma venta falla uq_calificaciones_venta',
  $q$INSERT INTO calificaciones (venta_id, estrellas, comentario)
     SELECT v.id, 4, 'Duplicada'
       FROM ventas v JOIN productos p ON p.id = v.producto_id
      WHERE p.titulo = 'Prod S3 Venta Exitosa'$q$,
  '23505');

-- ---------------------------------------------------------------------
-- 6) Consultas de integridad (todas deben devolver cero filas)
-- ---------------------------------------------------------------------
SELECT pg_temp.afirmar(
  'S3 integridad: coherencia entre estado y saldo',
  NOT EXISTS (
    SELECT 1 FROM ventas v
     JOIN productos p ON p.id = v.producto_id
    WHERE (p.estado = 'VENDIDO') <> (p.cantidad = 0)
  ));

SELECT pg_temp.afirmar(
  'S3 integridad: ningún producto VENDIDO sin venta',
  NOT EXISTS (
    SELECT 1 FROM productos p
     LEFT JOIN ventas v ON v.producto_id = p.id
    WHERE p.estado = 'VENDIDO' AND v.id IS NULL
  ));

SELECT pg_temp.afirmar(
  'S3 integridad: ninguna calificación sin venta o duplicada por venta',
  NOT EXISTS (
    SELECT 1 FROM calificaciones c
     WHERE NOT EXISTS (SELECT 1 FROM ventas v WHERE v.id = c.venta_id)
  )
  AND NOT EXISTS (
    SELECT venta_id FROM calificaciones GROUP BY venta_id HAVING count(*) > 1
  ));

SELECT pg_temp.afirmar(
  'S3 integridad: ningún descuento sobre producto VENDIDO',
  NOT EXISTS (
    SELECT 1 FROM descuentos d
      JOIN productos p ON p.id = d.producto_id
     WHERE p.estado = 'VENDIDO'
  ));

-- V9 y V10 · resolución, privacidad referencial y saldo al vencer
INSERT INTO reportes (producto_id, reportante_id, motivo)
SELECT p.id, u.id, 'SPAM' FROM productos p, usuarios u
 WHERE p.titulo='Prod S3 Descuento' AND u.correo='s3.comprador1@gmail.com';
SELECT pg_temp.debe_fallar('Reporte duplicado',
  $q$INSERT INTO reportes (producto_id, reportante_id, motivo)
     SELECT producto_id, reportante_id, 'FRAUDE' FROM reportes
      WHERE producto_id=(SELECT id FROM productos WHERE titulo='Prod S3 Descuento')$q$, '23505');
SELECT pg_temp.debe_fallar('Otro sin descripción',
  $q$UPDATE reportes SET motivo='OTRO', descripcion='  '
      WHERE producto_id=(SELECT id FROM productos WHERE titulo='Prod S3 Descuento')$q$, '23514');
SELECT pg_temp.debe_fallar('Atendido sin fecha',
  $q$UPDATE reportes SET estado='ATENDIDO'
      WHERE producto_id=(SELECT id FROM productos WHERE titulo='Prod S3 Descuento')$q$, '23514');
UPDATE productos SET cantidad=4, fecha_renovacion=now()-interval '61 days' WHERE titulo='Prod S3 Descuento';
UPDATE productos SET estado='INACTIVO', caducado=true WHERE estado='DISPONIBLE'
  AND fecha_renovacion < now()-interval '60 days' AND titulo='Prod S3 Descuento';
SELECT pg_temp.afirmar('Caducidad conserva saldo',
  EXISTS (SELECT 1 FROM productos WHERE titulo='Prod S3 Descuento' AND caducado AND cantidad=4));
DELETE FROM productos WHERE titulo='Prod S3 Descuento';
SELECT pg_temp.afirmar('Borrado en cascada de reportes',
  NOT EXISTS (SELECT 1 FROM reportes r JOIN usuarios u ON u.id=r.reportante_id WHERE u.correo='s3.comprador1@gmail.com'));
ROLLBACK;
\o
\echo
\echo '==> PRUEBAS TRANSACCIONALES SPRINT 3 SUPERADAS: todas las comprobaciones pasaron.'
