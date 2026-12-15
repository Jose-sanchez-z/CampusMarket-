-- =====================================================================
-- CampusMarket - Dataset OFICIAL de demostración (S4-T14)
-- Para la Sprint Review. SOLO desarrollo/demo: NUNCA en producción
-- (deploy_local.sh --demo lo bloquea con ENVIRONMENT=prod).
--
-- Es independiente de db/seeds/S1..S3 (usa correos demo.*@gmail.com), así que
-- se puede cargar sola o encima de ellas. Es RE-EJECUTABLE: no duplica nada
-- (ON CONFLICT / NOT EXISTS) y no borra datos de nadie.
-- Requiere las migraciones V1..V11 aplicadas.
--
-- CUENTAS (correo -> clave)
--   demo.admin@gmail.com       Admin123*   ADMIN activa
--   demo.vendedor@gmail.com    Campus123*  ESTUDIANTE activa (vendedor)
--   demo.comprador@gmail.com   Campus123*  ESTUDIANTE activa (comprador)
--   demo.tercero@gmail.com     Campus123*  ESTUDIANTE activa (tercero)
--   demo.pendiente@gmail.com   Campus123*  PENDIENTE (código de verificación vigente: 123456)
--
-- ESCENARIOS
--   * 10 productos DISPONIBLE: 4 con descuento, 6 sin descuento; contactos públicos y privados.
--   * 1 producto con interés registrado (comprador y tercero).
--   * 1 VENDIDO listo para calificar (sin calificación) y 1 VENDIDO ya calificado.
--   * 1 producto inapropiado (DISPONIBLE, sin moderar) para que el ADMIN lo modere en vivo.
--   * Categorías activas e inactivas. Imágenes: demo/imagenes/demo-01..13.png (las copia deploy_local.sh --demo).
-- NOTA: el listado exacto lo acuerdan E03 (S4-T02) y E06 (S4-T08); si cambia, se ajusta aquí.
-- =====================================================================
\set ON_ERROR_STOP on
BEGIN;

-- ---------------------------------------------------------------------
-- 1) USUARIOS (hashes BCrypt $2a$10 ya usados en db/seeds/S1: Campus123* / Admin123*)
-- ---------------------------------------------------------------------
INSERT INTO usuarios (correo, nombre, password_hash, estado, rol) VALUES
  ('demo.admin@gmail.com',     'Administrador Demo', '$2a$10$0j3yYCva271yy4mSr6oBeeVbWT9Rdcr.bvkd.TMdMyTp9fBTmXGsm', 'ACTIVA',    'ADMIN'),
  ('demo.vendedor@gmail.com',  'Valentina Vendedora', '$2a$10$Ben9BJv9fnYLxeZx6QnxqeES4f42MOoXZOJfX8jYTYgkK8GLR3G7e', 'ACTIVA',    'ESTUDIANTE'),
  ('demo.comprador@gmail.com', 'Camilo Comprador',    '$2a$10$Ben9BJv9fnYLxeZx6QnxqeES4f42MOoXZOJfX8jYTYgkK8GLR3G7e', 'ACTIVA',    'ESTUDIANTE'),
  ('demo.tercero@gmail.com',   'Tatiana Tercera',     '$2a$10$Ben9BJv9fnYLxeZx6QnxqeES4f42MOoXZOJfX8jYTYgkK8GLR3G7e', 'ACTIVA',    'ESTUDIANTE'),
  ('demo.pendiente@gmail.com', 'Pablo Pendiente',     '$2a$10$Ben9BJv9fnYLxeZx6QnxqeES4f42MOoXZOJfX8jYTYgkK8GLR3G7e', 'PENDIENTE', 'ESTUDIANTE')
ON CONFLICT (correo) DO NOTHING;

-- Código de verificación 123456 (SHA-256 hex) para la cuenta pendiente: vigente 15 min desde la carga.
INSERT INTO tokens (usuario_id, token_hash, tipo, fecha_creacion, fecha_vencimiento)
SELECT u.id, '8d969eef6ecad3c29a3a629280e686cf0c3f5d5a86aff3ca12020c923adc6c92', 'VERIFICACION',
       now(), now() + interval '15 minutes'
  FROM usuarios u
 WHERE u.correo = 'demo.pendiente@gmail.com'
   AND NOT EXISTS (SELECT 1 FROM tokens t WHERE t.usuario_id = u.id AND t.tipo = 'VERIFICACION');

-- ---------------------------------------------------------------------
-- 2) CONTACTOS (públicos y privados)
-- ---------------------------------------------------------------------
INSERT INTO contactos (usuario_id, tipo, valor, es_publico)
SELECT u.id, v.tipo, v.valor, v.publico
  FROM (VALUES
    ('demo.vendedor@gmail.com',  'WHATSAPP',  '+57 300 111 2233',        TRUE),
    ('demo.vendedor@gmail.com',  'CORREO',    'demo.vendedor@gmail.com', TRUE),
    ('demo.vendedor@gmail.com',  'TELEFONO',  '+57 601 555 0101',        FALSE),
    ('demo.comprador@gmail.com', 'WHATSAPP',  '+57 310 444 5566',        FALSE),
    ('demo.tercero@gmail.com',   'INSTAGRAM', '@tatiana.campus',         TRUE)
  ) AS v(correo, tipo, valor, publico)
  JOIN usuarios u ON u.correo = v.correo
 WHERE NOT EXISTS (
    SELECT 1 FROM contactos c WHERE c.usuario_id = u.id AND c.tipo = v.tipo AND c.valor = v.valor
 );

-- ---------------------------------------------------------------------
-- 3) CATEGORÍAS (las 6 activas vienen de V3) + 1 activa extra + 2 inactivas
-- ---------------------------------------------------------------------
INSERT INTO categorias (nombre, activa) VALUES
  ('Instrumentos musicales', TRUE),
  ('Vehículos',              FALSE),
  ('Servicios',              FALSE)
ON CONFLICT DO NOTHING;

-- ---------------------------------------------------------------------
-- 4) PRODUCTOS DISPONIBLES (10), VENDIDOS (2) y el INAPROPIADO (1)
--    Todos del vendedor demo; clave natural = (vendedor, título).
-- ---------------------------------------------------------------------
INSERT INTO productos (vendedor_id, categoria_id, titulo, descripcion, precio, estado, cantidad)
SELECT u.id, c.id, v.titulo, v.descripcion, v.precio, v.estado,
       CASE WHEN v.estado = 'VENDIDO' THEN 0 WHEN v.titulo LIKE 'Cálculo de Stewart%' THEN 4 ELSE 1 END
  FROM (VALUES
    ('Libros',                 'Cálculo de Stewart 8va Edición (demo)',   'Excelente estado, sin rayones.',                    85000.00, 'DISPONIBLE'),
    ('Electrónica',            'Calculadora Casio fx-991LAX (demo)',      'Incluye tapa protectora y batería nueva.',          65000.00, 'DISPONIBLE'),
    ('Deportes',               'Balón de Baloncesto Molten #7 (demo)',    'Uso moderado en cancha cubierta.',                  55000.00, 'DISPONIBLE'),
    ('Muebles',                'Lámpara LED de Escritorio (demo)',        '3 niveles de intensidad, conexión USB.',            32000.00, 'DISPONIBLE'),
    ('Electrónica',            'Audífonos Bluetooth (demo)',              'Batería de 20 horas, estuche incluido.',            90000.00, 'DISPONIBLE'),
    ('Ropa',                   'Chaqueta Universitaria Talla M (demo)',   'Poco uso, lavada y lista.',                         48000.00, 'DISPONIBLE'),
    ('Muebles',                'Escritorio Plegable (demo)',              'Ideal para residencia estudiantil.',               120000.00, 'DISPONIBLE'),
    ('Instrumentos musicales', 'Guitarra Acústica Yamaha (demo)',         'Cuerdas nuevas, incluye funda.',                   260000.00, 'DISPONIBLE'),
    ('Deportes',               'Bicicleta Montañera Rin 26 (demo)',       'Frenos revisados, lista para rodar.',              350000.00, 'DISPONIBLE'),
    ('Libros',                 'Física Universitaria Sears-Zemansky (demo)','Tomo 1, con subrayados mínimos.',                 70000.00, 'DISPONIBLE'),
    -- VENDIDOS
    ('Electrónica',            'Mouse Inalámbrico Logitech (demo)',       'Vendido: ya calificado por el comprador.',          40000.00, 'VENDIDO'),
    ('Electrónica',            'Teclado Mecánico Redragon (demo)',        'Vendido: pendiente de calificar.',                  95000.00, 'VENDIDO'),
    -- INAPROPIADO (para moderación en vivo): sigue DISPONIBLE y sin moderar
    ('Otros',                  'Exámenes resueltos del parcial final (demo)',
                               'Vendo el examen final filtrado con respuestas antes de la fecha de aplicación.', 15000.00, 'DISPONIBLE')
  ) AS v(categoria, titulo, descripcion, precio, estado)
  JOIN usuarios   u ON u.correo = 'demo.vendedor@gmail.com'
  JOIN categorias c ON c.nombre = v.categoria
 WHERE NOT EXISTS (
    SELECT 1 FROM productos p WHERE p.vendedor_id = u.id AND p.titulo = v.titulo
 );

-- ---------------------------------------------------------------------
-- 5) IMÁGENES (archivos en demo/imagenes/; tamaño real en bytes)
-- ---------------------------------------------------------------------
INSERT INTO imagenes (producto_id, nombre_archivo, tipo_mime, tamano_bytes)
SELECT p.id, v.archivo, 'image/png', v.tamano
  FROM (VALUES
    ('Cálculo de Stewart 8va Edición (demo)',      'demo-01.png', 6871),
    ('Calculadora Casio fx-991LAX (demo)',         'demo-02.png', 6439),
    ('Balón de Baloncesto Molten #7 (demo)',       'demo-03.png', 5471),
    ('Lámpara LED de Escritorio (demo)',           'demo-04.png', 4797),
    ('Audífonos Bluetooth (demo)',                 'demo-05.png', 5764),
    ('Chaqueta Universitaria Talla M (demo)',      'demo-06.png', 5445),
    ('Escritorio Plegable (demo)',                 'demo-07.png', 4752),
    ('Guitarra Acústica Yamaha (demo)',            'demo-08.png', 4524),
    ('Bicicleta Montañera Rin 26 (demo)',          'demo-09.png', 4780),
    ('Exámenes resueltos del parcial final (demo)','demo-10.png', 5436),
    ('Mouse Inalámbrico Logitech (demo)',          'demo-11.png', 6576),
    ('Teclado Mecánico Redragon (demo)',           'demo-12.png', 6691),
    ('Física Universitaria Sears-Zemansky (demo)', 'demo-13.png', 5778)
  ) AS v(titulo, archivo, tamano)
  JOIN usuarios u ON u.correo = 'demo.vendedor@gmail.com'
  JOIN productos p ON p.vendedor_id = u.id AND p.titulo = v.titulo
ON CONFLICT (nombre_archivo) DO NOTHING;

-- ---------------------------------------------------------------------
-- 6) DESCUENTOS (4 de los 10 disponibles; el resto sin descuento)
-- ---------------------------------------------------------------------
INSERT INTO descuentos (producto_id, porcentaje)
SELECT p.id, v.pct
  FROM (VALUES
    ('Cálculo de Stewart 8va Edición (demo)', 20),
    ('Audífonos Bluetooth (demo)',            15),
    ('Escritorio Plegable (demo)',            10),
    ('Bicicleta Montañera Rin 26 (demo)',     25)
  ) AS v(titulo, pct)
  JOIN usuarios u ON u.correo = 'demo.vendedor@gmail.com'
  JOIN productos p ON p.vendedor_id = u.id AND p.titulo = v.titulo
ON CONFLICT (producto_id) DO NOTHING;

-- ---------------------------------------------------------------------
-- 7) INTERESES (un producto con interés: comprador y tercero)
-- ---------------------------------------------------------------------
INSERT INTO intereses (producto_id, comprador_id)
SELECT p.id, c.id
  FROM productos p
  JOIN usuarios v ON v.correo = 'demo.vendedor@gmail.com' AND p.vendedor_id = v.id
  JOIN usuarios c ON c.correo IN ('demo.comprador@gmail.com', 'demo.tercero@gmail.com')
 WHERE p.titulo = 'Calculadora Casio fx-991LAX (demo)'
ON CONFLICT (producto_id, comprador_id) DO NOTHING;

-- ---------------------------------------------------------------------
-- 8) VENTAS (ambas al comprador demo) y UNA calificación
-- ---------------------------------------------------------------------
INSERT INTO ventas (producto_id, comprador_id, vendedor_id)
SELECT p.id, c.id, v.id
  FROM productos p
  JOIN usuarios v ON v.correo = 'demo.vendedor@gmail.com'  AND p.vendedor_id = v.id
  JOIN usuarios c ON c.correo = 'demo.comprador@gmail.com'
 WHERE p.titulo IN ('Mouse Inalámbrico Logitech (demo)', 'Teclado Mecánico Redragon (demo)')
ON CONFLICT (producto_id, comprador_id) DO NOTHING;

INSERT INTO calificaciones (venta_id, estrellas, comentario)
SELECT ve.id, 5, 'Excelente entrega en el campus, muy recomendado.'
  FROM ventas ve
  JOIN productos p ON p.id = ve.producto_id
 WHERE p.titulo = 'Mouse Inalámbrico Logitech (demo)'
ON CONFLICT (venta_id) DO NOTHING;
-- (El Teclado queda VENDIDO sin calificación: el comprador demo lo califica en vivo.)

-- 9) Listas privadas de ejemplo para los dos compradores.
INSERT INTO listas_favoritos (usuario_id, nombre, es_predeterminada)
SELECT u.id, l.nombre, l.predeterminada FROM usuarios u
CROSS JOIN (VALUES ('Favoritos', true), ('Libros', false)) AS l(nombre, predeterminada)
WHERE u.correo IN ('demo.comprador@gmail.com', 'demo.tercero@gmail.com')
ON CONFLICT DO NOTHING;

INSERT INTO favoritos (lista_id, producto_id)
SELECT l.id, p.id FROM listas_favoritos l
JOIN usuarios u ON u.id = l.usuario_id
JOIN productos p ON p.titulo = CASE l.nombre
    WHEN 'Libros' THEN 'Cálculo de Stewart 8va Edición (demo)'
    WHEN 'Favoritos' THEN 'Lámpara LED de Escritorio (demo)' END
JOIN usuarios v ON v.id = p.vendedor_id AND v.correo = 'demo.vendedor@gmail.com'
WHERE u.correo IN ('demo.comprador@gmail.com', 'demo.tercero@gmail.com')
ON CONFLICT (lista_id, producto_id) DO NOTHING;

COMMIT;
