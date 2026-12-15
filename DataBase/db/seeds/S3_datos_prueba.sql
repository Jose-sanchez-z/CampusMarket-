-- =====================================================================
-- CampusMarket - Datos de demostración Sprint 3 (S3-T14)
-- SOLO para desarrollo/pruebas. Se ejecuta después de S1 y S2.
-- Re-ejecutable sin TRUNCATE ... CASCADE: usa ON CONFLICT DO NOTHING y
-- comprobaciones de existencia para no duplicar datos.
--
-- Escenarios cubiertos (para Sprint Review y pruebas de E03):
--   - Vendedor activo (activa1@gmail.com), comprador activo (activa2@gmail.com)
--     y un tercer usuario activo que solo mostró interés (interesado3@gmail.com, clave Campus123*)
--   - Productos con descuento (Cálculo de Stewart) y sin descuento
--   - Producto DISPONIBLE con interés pendiente
--   - Producto VENDIDO sin calificar (Teclado Mecánico Redragon)
--   - Producto VENDIDO y calificado (Mouse Inalámbrico Logitech)
-- =====================================================================

-- ---------------------------------------------------------------------
-- 0) Tercer usuario activo que solo muestra interés (clave: Campus123*)
-- ---------------------------------------------------------------------
INSERT INTO usuarios (correo, nombre, password_hash, estado, rol) VALUES
  ('interesado3@gmail.com', 'Carlos Interesado Tres',
   '$2a$10$Ben9BJv9fnYLxeZx6QnxqeES4f42MOoXZOJfX8jYTYgkK8GLR3G7e', 'ACTIVA', 'ESTUDIANTE')
ON CONFLICT (correo) DO NOTHING;

-- ---------------------------------------------------------------------
-- 1) DESCUENTOS (HU-11): solo en productos DISPONIBLE
-- ---------------------------------------------------------------------
INSERT INTO descuentos (producto_id, porcentaje)
SELECT p.id, 20
  FROM productos p
 WHERE p.titulo = 'Cálculo de Stewart 8va Edición'
ON CONFLICT (producto_id) DO NOTHING;

-- ---------------------------------------------------------------------
-- 2) INTERESES (HU-12): incluye interés de comprador y del 3er usuario
-- ---------------------------------------------------------------------
INSERT INTO intereses (producto_id, comprador_id)
SELECT p.id, u.id
  FROM (VALUES
    ('Cálculo de Stewart 8va Edición',         'activa2@gmail.com'),
    ('Calculadora Científica Casio fx-991LAX', 'activa2@gmail.com'),
    ('Calculadora Científica Casio fx-991LAX', 'interesado3@gmail.com'),
    ('Balón de Baloncesto Molten #7',          'interesado3@gmail.com')
  ) AS v(titulo, correo)
  JOIN productos p ON p.titulo = v.titulo
  JOIN usuarios  u ON u.correo = v.correo
ON CONFLICT (producto_id, comprador_id) DO NOTHING;

-- ---------------------------------------------------------------------
-- 3) PRODUCTO VENDIDO Y CALIFICADO (HU-13 y HU-14)
-- ---------------------------------------------------------------------
INSERT INTO productos (vendedor_id, categoria_id, titulo, descripcion, precio, estado, cantidad)
SELECT u.id, c.id, 'Mouse Inalámbrico Logitech',
       'Entregado en biblioteca central.', 40000.00, 'VENDIDO', 0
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
ON CONFLICT (producto_id, comprador_id) DO NOTHING;

INSERT INTO calificaciones (venta_id, estrellas, comentario)
SELECT v.id, 5, 'Excelente entrega en el campus, muy recomendado.'
  FROM ventas v
  JOIN productos p ON p.id = v.producto_id
 WHERE p.titulo = 'Mouse Inalámbrico Logitech'
ON CONFLICT (venta_id) DO NOTHING;

-- ---------------------------------------------------------------------
-- 4) PRODUCTO VENDIDO SIN CALIFICAR (HU-13 pendiente de HU-14)
-- ---------------------------------------------------------------------
INSERT INTO productos (vendedor_id, categoria_id, titulo, descripcion, precio, estado, cantidad)
SELECT u.id, c.id, 'Teclado Mecánico Redragon',
       'Vendido en cafetería, pendiente por calificar.', 95000.00, 'VENDIDO', 0
  FROM usuarios u, categorias c
 WHERE u.correo = 'activa1@gmail.com' AND c.nombre = 'Electrónica'
   AND NOT EXISTS (
       SELECT 1 FROM productos p
        WHERE p.vendedor_id = u.id AND p.titulo = 'Teclado Mecánico Redragon'
   );

INSERT INTO ventas (producto_id, comprador_id, vendedor_id)
SELECT p.id, comp.id, p.vendedor_id
  FROM productos p
  JOIN usuarios comp ON comp.correo = 'activa2@gmail.com'
 WHERE p.titulo = 'Teclado Mecánico Redragon'
ON CONFLICT (producto_id, comprador_id) DO NOTHING;
