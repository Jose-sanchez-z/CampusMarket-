-- Las publicaciones anteriores conservan la condición sin especificar.
ALTER TABLE productos
    ADD COLUMN condicion VARCHAR(5),
    ADD CONSTRAINT ck_productos_condicion CHECK (condicion IN ('NUEVO', 'USADO'));

COMMENT ON COLUMN productos.condicion IS 'Condición física indicada por el vendedor. NULL si aún no se especificó.';
