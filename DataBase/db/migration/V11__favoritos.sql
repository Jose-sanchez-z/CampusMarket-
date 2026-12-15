-- =====================================================================
-- CampusMarket - Migración V11 · Listas privadas de favoritos
-- PostgreSQL 13+ · La aplicación crea la lista predeterminada al usarla.
-- =====================================================================
CREATE TABLE listas_favoritos (
    id BIGSERIAL PRIMARY KEY,
    usuario_id BIGINT NOT NULL,
    nombre VARCHAR(40) NOT NULL,
    es_predeterminada BOOLEAN NOT NULL DEFAULT FALSE,
    fecha_creacion TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT fk_listas_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios(id) ON DELETE CASCADE,
    CONSTRAINT ck_listas_nombre CHECK (length(btrim(nombre)) BETWEEN 1 AND 40)
);
CREATE UNIQUE INDEX uq_listas_usuario_nombre ON listas_favoritos (usuario_id, lower(btrim(nombre)));
CREATE UNIQUE INDEX uq_listas_una_predeterminada ON listas_favoritos (usuario_id) WHERE es_predeterminada;

CREATE TABLE favoritos (
    id BIGSERIAL PRIMARY KEY,
    lista_id BIGINT NOT NULL,
    producto_id BIGINT NOT NULL,
    fecha_agregado TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT fk_favoritos_lista FOREIGN KEY (lista_id) REFERENCES listas_favoritos(id) ON DELETE CASCADE,
    CONSTRAINT fk_favoritos_producto FOREIGN KEY (producto_id) REFERENCES productos(id) ON DELETE CASCADE,
    CONSTRAINT uq_favoritos_lista_producto UNIQUE (lista_id, producto_id)
);
CREATE INDEX idx_favoritos_producto ON favoritos (producto_id);
CREATE INDEX idx_favoritos_lista_fecha ON favoritos (lista_id, fecha_agregado DESC);

COMMENT ON TABLE listas_favoritos IS 'Listas privadas del comprador.';
COMMENT ON COLUMN listas_favoritos.id IS 'Identificador de la lista.';
COMMENT ON COLUMN listas_favoritos.usuario_id IS 'Único usuario que puede consultar y gestionar esta lista.';
COMMENT ON COLUMN listas_favoritos.nombre IS 'Nombre único por usuario sin distinguir mayúsculas ni espacios extremos.';
COMMENT ON COLUMN listas_favoritos.es_predeterminada IS 'Lista Favoritos, protegida contra cambio de nombre y eliminación.';
COMMENT ON COLUMN listas_favoritos.fecha_creacion IS 'Instante de creación de la lista.';
COMMENT ON TABLE favoritos IS 'Publicaciones guardadas en cada lista, incluidas las retiradas de la venta.';
COMMENT ON COLUMN favoritos.id IS 'Identificador del favorito.';
COMMENT ON COLUMN favoritos.lista_id IS 'Lista privada a la que pertenece.';
COMMENT ON COLUMN favoritos.producto_id IS 'Publicación guardada, única dentro de la lista.';
COMMENT ON COLUMN favoritos.fecha_agregado IS 'Instante en que se guardó el producto en esta lista.';
