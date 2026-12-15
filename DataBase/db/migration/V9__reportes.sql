-- =====================================================================
-- CampusMarket - Migración V9 · Reportes privados de publicaciones
-- PostgreSQL 13+ · La recepción nunca cambia el estado del producto.
-- =====================================================================
CREATE TABLE reportes (
    id BIGSERIAL PRIMARY KEY,
    producto_id BIGINT NOT NULL,
    reportante_id BIGINT NOT NULL,
    motivo VARCHAR(25) NOT NULL,
    descripcion VARCHAR(500),
    estado VARCHAR(12) NOT NULL DEFAULT 'PENDIENTE',
    nota_admin VARCHAR(300),
    atendido_por BIGINT,
    fecha_atencion TIMESTAMPTZ,
    fecha_creacion TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT fk_reportes_producto FOREIGN KEY (producto_id) REFERENCES productos(id) ON DELETE CASCADE,
    CONSTRAINT fk_reportes_reportante FOREIGN KEY (reportante_id) REFERENCES usuarios(id) ON DELETE CASCADE,
    CONSTRAINT fk_reportes_admin FOREIGN KEY (atendido_por) REFERENCES usuarios(id) ON DELETE SET NULL,
    CONSTRAINT uq_reportes_producto_reportante UNIQUE (producto_id, reportante_id),
    CONSTRAINT ck_reportes_motivo CHECK (motivo IN ('SPAM','FRAUDE','INFORMACION_FALSA',
        'CONTENIDO_INAPROPIADO','PRODUCTO_PROHIBIDO','OTRO')),
    CONSTRAINT ck_reportes_descripcion CHECK (motivo <> 'OTRO' OR length(btrim(coalesce(descripcion,''))) > 0),
    CONSTRAINT ck_reportes_estado CHECK (estado IN ('PENDIENTE','ATENDIDO','DESCARTADO')),
    CONSTRAINT ck_reportes_atencion CHECK (estado = 'PENDIENTE' OR fecha_atencion IS NOT NULL)
);
CREATE INDEX idx_reportes_estado_fecha ON reportes (estado, fecha_creacion DESC);
CREATE INDEX idx_reportes_producto ON reportes (producto_id);
CREATE INDEX idx_reportes_reportante_fecha ON reportes (reportante_id, fecha_creacion);
CREATE INDEX idx_reportes_admin ON reportes (atendido_por);

COMMENT ON TABLE reportes IS 'Solicitudes privadas de revisión de publicaciones.';
COMMENT ON COLUMN reportes.id IS 'Identificador del reporte.';
COMMENT ON COLUMN reportes.producto_id IS 'Publicación reportada.';
COMMENT ON COLUMN reportes.reportante_id IS 'Usuario de la sesión que reportó.';
COMMENT ON COLUMN reportes.motivo IS 'Categoría del problema.';
COMMENT ON COLUMN reportes.descripcion IS 'Detalle en texto plano, obligatorio para OTRO.';
COMMENT ON COLUMN reportes.estado IS 'Pendiente de revisión, atendido o descartado.';
COMMENT ON COLUMN reportes.nota_admin IS 'Nota interna de resolución.';
COMMENT ON COLUMN reportes.atendido_por IS 'Administrador que resolvió el reporte, si conserva su cuenta.';
COMMENT ON COLUMN reportes.fecha_atencion IS 'Instante de resolución del reporte.';
COMMENT ON COLUMN reportes.fecha_creacion IS 'Instante de recepción para el límite de 24 horas.';
