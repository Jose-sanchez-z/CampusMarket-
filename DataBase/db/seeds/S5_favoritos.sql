-- Entorno local, después de S1–S4. Incluye una publicación que dejó de estar disponible.
INSERT INTO listas_favoritos (usuario_id, nombre, es_predeterminada)
SELECT u.id, l.nombre, l.predeterminada FROM usuarios u
CROSS JOIN (VALUES ('Favoritos', true), ('Para el semestre', false)) AS l(nombre, predeterminada)
WHERE u.correo IN ('activa1@gmail.com', 'activa2@gmail.com')
ON CONFLICT DO NOTHING;

INSERT INTO favoritos (lista_id, producto_id)
SELECT l.id, p.id
FROM (VALUES
    ('activa1@gmail.com', 'Favoritos', 'Manual de física'),
    ('activa1@gmail.com', 'Para el semestre', 'Lámpara LED de Escritorio'),
    ('activa2@gmail.com', 'Favoritos', 'Cálculo de Stewart 8va Edición')
) AS v(correo, lista, titulo)
JOIN usuarios u ON u.correo = v.correo
JOIN listas_favoritos l ON l.usuario_id = u.id AND l.nombre = v.lista
JOIN productos p ON p.titulo = v.titulo AND p.vendedor_id <> u.id
ON CONFLICT (lista_id, producto_id) DO NOTHING;
