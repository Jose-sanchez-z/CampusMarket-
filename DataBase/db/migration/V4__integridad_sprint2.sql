-- =====================================================================
-- CampusMarket - Migración V4 (S2-T14)
-- Integridad referencial y optimización de índices del Sprint 2.
-- Nota: No modifica V1, V2 ni V3.
-- =====================================================================

-- 1) Asegurar ON DELETE RESTRICT en productos.vendedor_id (en V3 nació CASCADE).
--    productos.categoria_id ya tiene ON DELETE RESTRICT desde V3.
--    Se mantiene ON DELETE CASCADE únicamente en imagenes.producto_id.
ALTER TABLE productos
    DROP CONSTRAINT fk_productos_usuario,
    ADD CONSTRAINT fk_productos_usuario
        FOREIGN KEY (vendedor_id) REFERENCES usuarios (id) ON DELETE RESTRICT;

-- 2) Índices de catálogo para Sprint 2 (los índices de apoyo de todas las FKs
--    ya existen desde V3: idx_tokens_rec_usuario, idx_contactos_usuario,
--    idx_productos_vendedor, idx_productos_categoria, idx_imagenes_producto).

-- Catálogo filtrado por estado + categoría + rango/orden de precio.
CREATE INDEX idx_productos_estado_categoria_precio
    ON productos (estado, categoria_id, precio);

-- Índice parcial por precio para publicaciones DISPONIBLE sin filtro de categoría.
CREATE INDEX idx_productos_precio
    ON productos (precio)
    WHERE estado = 'DISPONIBLE';
