ALTER TABLE productos
    ADD COLUMN moderado BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN motivo_moderacion VARCHAR(300),
    ADD CONSTRAINT ck_productos_moderado_inactivo CHECK (NOT moderado OR estado = 'INACTIVO');
