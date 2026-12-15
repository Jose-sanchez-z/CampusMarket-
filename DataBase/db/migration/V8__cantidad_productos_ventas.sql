-- =====================================================================
-- CampusMarket - Migración V8 · Existencias y ventas parciales
-- PostgreSQL 13+ · Compatible con Flyway.
-- Cada venta histórica representa una unidad. No se altera su identidad.
-- =====================================================================
ALTER TABLE productos ADD COLUMN cantidad INTEGER NOT NULL DEFAULT 1;
UPDATE productos SET cantidad = 0 WHERE estado = 'VENDIDO';
ALTER TABLE productos
    ADD CONSTRAINT ck_productos_cantidad CHECK (cantidad BETWEEN 0 AND 999),
    ADD CONSTRAINT ck_productos_disponible_con_stock CHECK (estado <> 'DISPONIBLE' OR cantidad > 0),
    ADD CONSTRAINT ck_productos_vendido_sin_stock CHECK (estado <> 'VENDIDO' OR cantidad = 0);

ALTER TABLE ventas
    ADD COLUMN cantidad INTEGER NOT NULL DEFAULT 1,
    ADD CONSTRAINT ck_ventas_cantidad CHECK (cantidad > 0),
    DROP CONSTRAINT uq_ventas_producto,
    ADD CONSTRAINT uq_ventas_producto_comprador UNIQUE (producto_id, comprador_id);
CREATE INDEX idx_ventas_producto ON ventas (producto_id);

COMMENT ON COLUMN productos.cantidad IS 'Unidades restantes de la publicación.';
COMMENT ON COLUMN ventas.cantidad IS 'Unidades adquiridas en esta venta.';
COMMENT ON CONSTRAINT ck_productos_cantidad ON productos IS 'Existencias entre 0 y 999.';
COMMENT ON CONSTRAINT ck_productos_disponible_con_stock ON productos IS 'Solo se ofrecen productos con existencias.';
COMMENT ON CONSTRAINT ck_productos_vendido_sin_stock ON productos IS 'Un producto vendido queda agotado.';
COMMENT ON CONSTRAINT ck_ventas_cantidad ON ventas IS 'Cada venta incluye al menos una unidad.';
COMMENT ON CONSTRAINT uq_ventas_producto_comprador ON ventas IS 'Una venta por comprador y producto.';
COMMENT ON INDEX idx_ventas_producto IS 'Consulta de ventas por producto.';
