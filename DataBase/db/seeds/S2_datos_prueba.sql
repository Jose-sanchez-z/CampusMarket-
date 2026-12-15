-- =====================================================================
-- CampusMarket - Datos de prueba Sprint 2 (S2-T14)
-- SOLO para desarrollo/pruebas. Se ejecuta después de S1_datos_prueba.sql.
-- Re-ejecutable sin TRUNCATE ... CASCADE: usa ON CONFLICT DO NOTHING y
-- comprobaciones de existencia para no duplicar datos.
--
-- Tokens de recuperación (SHA-256 hex de 6 dígitos):
--   777777 -> vigente  (activa1@gmail.com)
--   888888 -> vencido  (activa2@gmail.com)
--   999999 -> ya usado (activa1@gmail.com)
-- =====================================================================

-- ---------------------------------------------------------------------
-- CONTACTOS (públicos y privados)
-- ---------------------------------------------------------------------
INSERT INTO contactos (usuario_id, tipo, valor, es_publico)
SELECT u.id, v.tipo, v.valor, v.es_publico
  FROM usuarios u
  JOIN (VALUES
    ('activa1@gmail.com', 'WHATSAPP',  '+573001112233',          TRUE),
    ('activa1@gmail.com', 'CORREO',    'ana.personal@gmail.com', FALSE),
    ('activa2@gmail.com', 'INSTAGRAM', '@luis_campus',           TRUE),
    ('activa2@gmail.com', 'TELEFONO',  '3109998877',             FALSE)
  ) AS v(correo, tipo, valor, es_publico) ON u.correo = v.correo
 WHERE NOT EXISTS (
    SELECT 1 FROM contactos c
     WHERE c.usuario_id = u.id AND c.tipo = v.tipo AND c.valor = v.valor
 );

-- ---------------------------------------------------------------------
-- CATEGORÍAS INACTIVAS ADICIONALES (las 6 activas vienen de V3)
-- ---------------------------------------------------------------------
INSERT INTO categorias (nombre, activa) VALUES
    ('Tutorías',  FALSE),
    ('Servicios', FALSE)
ON CONFLICT DO NOTHING;

-- ---------------------------------------------------------------------
-- PRODUCTOS (DISPONIBLE e INACTIVO)
-- ---------------------------------------------------------------------
INSERT INTO productos (vendedor_id, categoria_id, titulo, descripcion, precio, estado, cantidad)
SELECT u.id, c.id, v.titulo, v.descripcion, v.precio, v.estado,
       CASE WHEN v.estado = 'VENDIDO' THEN 0 WHEN v.titulo LIKE 'Cálculo de Stewart%' THEN 4 ELSE 1 END
  FROM (VALUES
    ('activa1@gmail.com', 'Libros',      'Cálculo de Stewart 8va Edición',         'Libro en excelente estado, sin rayones ni hojas sueltas.',     85000.00, 'DISPONIBLE'),
    ('activa1@gmail.com', 'Electrónica', 'Calculadora Científica Casio fx-991LAX', 'Incluye tapa protectora y batería nueva.',                    65000.00, 'DISPONIBLE'),
    ('activa2@gmail.com', 'Deportes',    'Balón de Baloncesto Molten #7',          'Uso moderado en cancha cubierta.',                            55000.00, 'DISPONIBLE'),
    ('activa2@gmail.com', 'Muebles',     'Lámpara LED de Escritorio',              '3 niveles de intensidad, conexión USB.',                      32000.00, 'DISPONIBLE'),
    ('activa1@gmail.com', 'Ropa',        'Sudadera Universitaria Talla M',         'Publicación pausada temporalmente por el vendedor.',          45000.00, 'INACTIVO'),
    ('activa2@gmail.com', 'Otros',       'Audífonos Inalámbricos',                 'Pausado mientras se confirma entrega.',                       70000.00, 'INACTIVO')
  ) AS v(correo, categoria, titulo, descripcion, precio, estado)
  JOIN usuarios   u ON u.correo = v.correo
  JOIN categorias c ON c.nombre = v.categoria
 WHERE NOT EXISTS (
    SELECT 1 FROM productos p
     WHERE p.vendedor_id = u.id AND p.titulo = v.titulo
 );

-- ---------------------------------------------------------------------
-- IMÁGENES DE PRODUCTOS (nombre_archivo es UNIQUE)
-- ---------------------------------------------------------------------
INSERT INTO imagenes (producto_id, nombre_archivo, tipo_mime, tamano_bytes)
SELECT p.id, v.archivo, v.mime, v.tamano
  FROM (VALUES
    ('Cálculo de Stewart 8va Edición',         'seed-prod-1-calculo.jpg',  'image/jpeg', 142800),
    ('Calculadora Científica Casio fx-991LAX', 'seed-prod-2-casio.png',    'image/png',   98400),
    ('Balón de Baloncesto Molten #7',          'seed-prod-3-balon.jpg',    'image/jpeg', 185200),
    ('Lámpara LED de Escritorio',              'seed-prod-4-lampara.webp', 'image/webp',  76300),
    ('Sudadera Universitaria Talla M',         'seed-prod-5-sudadera.jpg', 'image/jpeg', 120500)
  ) AS v(titulo, archivo, mime, tamano)
  JOIN productos p ON p.titulo = v.titulo
ON CONFLICT (nombre_archivo) DO NOTHING;

-- ---------------------------------------------------------------------
-- TOKENS DE RECUPERACIÓN (vigente, vencido, usado; token_hash es UNIQUE)
-- ---------------------------------------------------------------------
INSERT INTO tokens_recuperacion (usuario_id, token_hash, vencimiento, usado, fecha_creacion)
SELECT u.id, v.token_hash, v.vencimiento, v.usado, v.fecha_creacion
  FROM (VALUES
    ('activa1@gmail.com', '4ba499fd929c2ef6f648e954f620aa1542bd8c95817a907d7bc7eb43bbafbe07', now() + interval '15 minutes', FALSE, now() - interval '1 minute'),
    ('activa2@gmail.com', '270d2e83c2661b4f1b4c2d5c4e2444d936c3e268c8b67b1d452c5f93c5425148', now() - interval '1 hour',     FALSE, now() - interval '75 minutes'),
    ('activa1@gmail.com', '888df25ae35772424a560c7152a1de794440e0ea5cfee62828333a456a506e05', now() - interval '2 days' + interval '15 minutes', TRUE, now() - interval '2 days')
  ) AS v(correo, token_hash, vencimiento, usado, fecha_creacion)
  JOIN usuarios u ON u.correo = v.correo
ON CONFLICT (token_hash) DO NOTHING;
