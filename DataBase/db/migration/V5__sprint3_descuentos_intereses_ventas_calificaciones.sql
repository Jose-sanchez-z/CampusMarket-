-- =====================================================================
-- CampusMarket - Migración V5 (S3-T13)
-- Tablas del Sprint 3: descuentos, intereses, ventas y calificaciones.
-- Motor: PostgreSQL 13+ · Compatible con Flyway.
-- HU relacionadas: HU-11 (descuentos), HU-12 (intereses),
--                  HU-13 (ventas), HU-14 (calificaciones).
-- Nota: Las tablas de los Sprints 1 y 2 NO se modifican.
-- =====================================================================

-- ---------------------------------------------------------------------
-- DESCUENTOS (HU-11)
-- Una fila por producto (producto_id es PK y FK). Porcentaje entre 1 y 99.
-- ---------------------------------------------------------------------
CREATE TABLE descuentos (
    producto_id         BIGINT      PRIMARY KEY,
    porcentaje          SMALLINT    NOT NULL,
    fecha_creacion      TIMESTAMPTZ NOT NULL DEFAULT now(),
    fecha_actualizacion TIMESTAMPTZ NOT NULL DEFAULT now(),

    CONSTRAINT fk_descuentos_producto   FOREIGN KEY (producto_id)
        REFERENCES productos (id) ON DELETE CASCADE,
    CONSTRAINT ck_descuentos_porcentaje CHECK (porcentaje BETWEEN 1 AND 99)
);

COMMENT ON TABLE  descuentos            IS 'Descuento vigente por producto (máximo uno por producto).';
COMMENT ON COLUMN descuentos.porcentaje IS 'Porcentaje de descuento entero entre 1 y 99.';

-- ---------------------------------------------------------------------
-- INTERESES (HU-12)
-- Un usuario solo puede marcar interés una vez por producto.
-- ---------------------------------------------------------------------
CREATE TABLE intereses (
    id              BIGSERIAL   PRIMARY KEY,
    producto_id     BIGINT      NOT NULL,
    comprador_id    BIGINT      NOT NULL,
    fecha_creacion  TIMESTAMPTZ NOT NULL DEFAULT now(),

    CONSTRAINT fk_intereses_producto           FOREIGN KEY (producto_id)
        REFERENCES productos (id) ON DELETE CASCADE,
    CONSTRAINT fk_intereses_comprador          FOREIGN KEY (comprador_id)
        REFERENCES usuarios (id) ON DELETE RESTRICT,
    CONSTRAINT uq_intereses_producto_comprador UNIQUE (producto_id, comprador_id)
);

COMMENT ON TABLE intereses IS 'Registro de interés de un comprador en un producto (único por producto y comprador).';

CREATE INDEX idx_intereses_producto
    ON intereses (producto_id);

CREATE INDEX idx_intereses_comprador
    ON intereses (comprador_id);

-- ---------------------------------------------------------------------
-- VENTAS (HU-13)
-- Un producto solo puede venderse una vez; comprador distinto al vendedor.
-- ---------------------------------------------------------------------
CREATE TABLE ventas (
    id           BIGSERIAL   PRIMARY KEY,
    producto_id  BIGINT      NOT NULL,
    comprador_id BIGINT      NOT NULL,
    vendedor_id  BIGINT      NOT NULL,
    fecha        TIMESTAMPTZ NOT NULL DEFAULT now(),

    CONSTRAINT fk_ventas_producto  FOREIGN KEY (producto_id)
        REFERENCES productos (id) ON DELETE RESTRICT,
    CONSTRAINT fk_ventas_comprador FOREIGN KEY (comprador_id)
        REFERENCES usuarios (id) ON DELETE RESTRICT,
    CONSTRAINT fk_ventas_vendedor  FOREIGN KEY (vendedor_id)
        REFERENCES usuarios (id) ON DELETE RESTRICT,
    CONSTRAINT uq_ventas_producto  UNIQUE (producto_id),
    CONSTRAINT ck_ventas_partes    CHECK (comprador_id <> vendedor_id)
);

COMMENT ON TABLE ventas IS 'Registro único de venta por producto (comprador distinto al vendedor).';

CREATE INDEX idx_ventas_comprador
    ON ventas (comprador_id);

CREATE INDEX idx_ventas_vendedor
    ON ventas (vendedor_id);

-- ---------------------------------------------------------------------
-- CALIFICACIONES (HU-14)
-- Una calificación por venta; estrellas entre 1 y 5.
-- ---------------------------------------------------------------------
CREATE TABLE calificaciones (
    id              BIGSERIAL    PRIMARY KEY,
    venta_id        BIGINT       NOT NULL,
    estrellas       SMALLINT     NOT NULL,
    comentario      VARCHAR(500),
    fecha_creacion  TIMESTAMPTZ  NOT NULL DEFAULT now(),

    CONSTRAINT fk_calificaciones_venta     FOREIGN KEY (venta_id)
        REFERENCES ventas (id) ON DELETE RESTRICT,
    CONSTRAINT uq_calificaciones_venta     UNIQUE (venta_id),
    CONSTRAINT ck_calificaciones_estrellas CHECK (estrellas BETWEEN 1 AND 5)
);

COMMENT ON TABLE  calificaciones           IS 'Calificación del comprador tras una venta (máximo una por venta).';
COMMENT ON COLUMN calificaciones.estrellas IS 'Puntuación entera entre 1 y 5.';
