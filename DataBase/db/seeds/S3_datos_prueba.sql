-- =====================================================================
-- CampusMarket - Datos de prueba Sprint 3 (S3-T14)
-- SOLO para desarrollo/pruebas. Se ejecuta después de S1 y S2.
-- Re-ejecutable sin TRUNCATE ... CASCADE: usa ON CONFLICT DO NOTHING y
-- comprobaciones de existencia para no duplicar datos.
--
-- Cubre:
--   - Descuentos activos (HU-11)
--   - Intereses de compradores en productos (HU-12)
--   - Venta completada con producto en estado VENDIDO (HU-13)
--   - Calificación asociada a la venta (HU-14)
-- =====================================================================

-- ---------------------------------------------------------------------
-- 1) DESCUENTOS (HU-11)
-- ---------------------------------------------------------------------
INSERT INTO descuentos (producto_id, porcentaje)
SELECT p.id, 20
  FROM productos p
 WHERE p.titulo = 'Cálculo de Stewart 8va Edición'
ON CONFLICT (producto_id) DO NOTHING;

-- ---------------------------------------------------------------------
-- 2) INTERESES (HU-12)
-- ---------------------------------------------------------------------
INSERT INTO intereses (producto_id, comprador_id)
SELECT p.id, u.id
  FROM (VALUES
    ('Cálculo de Stewart 8va Edición',         'activa2@gmail.com'),
    ('Calculadora Científica Casio fx-991LAX', 'activa2@gmail.com'),
    ('Balón de Baloncesto Molten #7',          'activa1@gmail.com')
  ) AS v(titulo, correo)
  JOIN productos p ON p.titulo = v.titulo
  JOIN usuarios  u ON u.correo = v.correo
ON CONFLICT (producto_id, comprador_id) DO NOTHING;

-- ---------------------------------------------------------------------
-- 3) PRODUCTO VENDIDO + VENTA + CALIFICACIÓN (HU-13 y HU-14)
--    Coherencia garantizada: el producto nace VENDIDO con su venta.
-- ---------------------------------------------------------------------
INSERT INTO productos (vendedor_id, categoria_id, titulo, descripcion, precio, estado)
SELECT u.id, c.id, 'Mouse Inalámbrico Logitech',
       'Entregado en biblioteca central.', 40000.00, 'VENDIDO'
  FROM usuarios u, categorias c
 WHERE u.correo = 'activa1@gmail.com' AND c.nombre = 'Electrónica'
   AND NOT EXISTS (
       SELECT 1 FROM productos p
        WHERE p.vendedor_id = u.id AND p.titulo = 'Mouse Inalámbrico Logitech'
   );

INSERT INTO ventas (producto_id, comprador_id, vendedor_id)
SELECT p.id, comp.id, p.vendedor_id
  FROM productos p
  JOIN usuarios comp ON comp.correo = 'activa2@gmail.com'
 WHERE p.titulo = 'Mouse Inalámbrico Logitech'
ON CONFLICT (producto_id) DO NOTHING;

INSERT INTO calificaciones (venta_id, estrellas, comentario)
SELECT v.id, 5, 'Excelente entrega en el campus, muy recomendado.'
  FROM ventas v
  JOIN productos p ON p.id = v.producto_id
 WHERE p.titulo = 'Mouse Inalámbrico Logitech'
ON CONFLICT (venta_id) DO NOTHING;
