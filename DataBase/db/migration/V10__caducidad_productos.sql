-- =====================================================================
-- CampusMarket - Migración V10 · Vigencia de publicaciones
-- PostgreSQL 13+ · También concede un plazo completo a las filas existentes.
-- =====================================================================
ALTER TABLE productos
    ADD COLUMN fecha_renovacion TIMESTAMPTZ NOT NULL DEFAULT now(),
    ADD COLUMN caducado BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN aviso_caducidad_en TIMESTAMPTZ,
    ADD CONSTRAINT ck_productos_caducado_inactivo CHECK (NOT caducado OR estado = 'INACTIVO'),
    ADD CONSTRAINT ck_productos_caducado_no_moderado CHECK (NOT (caducado AND moderado));

CREATE INDEX idx_productos_vigencia ON productos (fecha_renovacion) WHERE estado = 'DISPONIBLE';

COMMENT ON COLUMN productos.fecha_renovacion IS 'Inicio del plazo actual de publicación.';
COMMENT ON COLUMN productos.caducado IS 'Retirada por vencimiento del plazo, renovable por el vendedor.';
COMMENT ON COLUMN productos.aviso_caducidad_en IS 'Último aviso enviado con éxito en el plazo actual.';
COMMENT ON CONSTRAINT ck_productos_caducado_inactivo ON productos IS 'Una publicación caducada está inactiva y conserva su saldo.';
COMMENT ON CONSTRAINT ck_productos_caducado_no_moderado ON productos IS 'La moderación prevalece sobre la caducidad.';
COMMENT ON INDEX idx_productos_vigencia IS 'Búsqueda de publicaciones disponibles por antigüedad.';
