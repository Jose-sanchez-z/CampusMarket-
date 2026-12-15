-- Solo desarrollo después de S1–S3. Dos caducadas permiten probar ambas resoluciones de pantalla.
INSERT INTO productos (vendedor_id, categoria_id, titulo, descripcion, precio, cantidad, estado, caducado, fecha_creacion, fecha_renovacion)
SELECT u.id, c.id, v.titulo, 'Ejemplo de vigencia', 22000, v.saldo, v.estado, v.caducado, now() - v.edad, now() - v.edad
FROM (VALUES
    ('activa1@gmail.com', 'Atlas de botánica', 2, 'INACTIVO', true, interval '64 days'),
    ('activa1@gmail.com', 'Manual de álgebra', 3, 'INACTIVO', true, interval '62 days'),
    ('activa2@gmail.com', 'Manual de física', 0, 'VENDIDO', false, interval '85 days')
) AS v(correo, titulo, saldo, estado, caducado, edad)
JOIN usuarios u ON u.correo = v.correo
JOIN categorias c ON c.nombre = 'Libros'
WHERE NOT EXISTS (SELECT 1 FROM productos p WHERE p.titulo=v.titulo AND p.vendedor_id=u.id);

-- Mantener los cuatro artículos disponibles del ensayo S4-T08.
UPDATE productos SET fecha_renovacion = now() - interval '54 days', aviso_caducidad_en = NULL
WHERE titulo='Balón de Baloncesto Molten #7' AND estado='DISPONIBLE';

INSERT INTO ventas (producto_id, comprador_id, vendedor_id)
SELECT p.id, u.id, p.vendedor_id FROM productos p
JOIN usuarios u ON u.correo='activa1@gmail.com'
WHERE p.titulo='Manual de física'
ON CONFLICT (producto_id, comprador_id) DO NOTHING;

INSERT INTO calificaciones (venta_id, estrellas, comentario)
SELECT v.id, 4, 'Entrega puntual' FROM ventas v JOIN productos p ON p.id=v.producto_id
WHERE p.titulo='Manual de física'
ON CONFLICT (venta_id) DO NOTHING;

INSERT INTO reportes (producto_id, reportante_id, motivo, descripcion)
SELECT p.id, u.id, 'INFORMACION_FALSA', 'Revisar el contenido de la descripción'
FROM productos p JOIN usuarios u ON u.correo IN ('activa1@gmail.com','interesado3@gmail.com')
WHERE p.titulo='Lámpara LED de Escritorio'
ON CONFLICT (producto_id, reportante_id) DO NOTHING;
