-- =====================================================================
-- CampusMarket - Smoke test de base de datos (S1-T14)
-- Verifica que (1) las tablas existen, (2) las restricciones protegen los
-- datos por sí solas y (3) el flujo básico registro -> verificación ->
-- sesión -> logout funciona a nivel de datos.
-- Todo corre dentro de una transacción que se REVIERTE: no deja basura.
-- Ejecutar con:  ./scripts/smoke_test.sh
-- =====================================================================
\set ON_ERROR_STOP on
\set QUIET on
BEGIN;
\o /dev/null

-- Helper: ejecuta una sentencia que DEBE fallar con un SQLSTATE concreto.
--   23505 unique_violation | 23503 foreign_key_violation | 23514 check_violation
CREATE FUNCTION pg_temp.debe_fallar(nombre text, sentencia text, esperado text)
RETURNS void LANGUAGE plpgsql AS $$
BEGIN
  BEGIN
    EXECUTE sentencia;
  EXCEPTION WHEN OTHERS THEN
    IF SQLSTATE = esperado THEN
      RAISE NOTICE 'OK    %  (rechazado con %)', nombre, SQLSTATE;
      RETURN;
    END IF;
    RAISE EXCEPTION 'FALLO % : se esperaba % y llegó % (%)', nombre, esperado, SQLSTATE, SQLERRM;
  END;
  RAISE EXCEPTION 'FALLO % : la sentencia NO fue rechazada', nombre;
END $$;

-- Helper: aserción simple.
CREATE FUNCTION pg_temp.afirmar(nombre text, condicion boolean)
RETURNS void LANGUAGE plpgsql AS $$
BEGIN
  IF condicion IS TRUE THEN
    RAISE NOTICE 'OK    %', nombre;
  ELSE
    RAISE EXCEPTION 'FALLO %', nombre;
  END IF;
END $$;

-- ---------------------------------------------------------------------
-- 1) Existencia de tablas (Sprint 1 y Sprint 2)
-- ---------------------------------------------------------------------
SELECT pg_temp.afirmar('tabla usuarios existe',            to_regclass('public.usuarios')            IS NOT NULL);
SELECT pg_temp.afirmar('tabla tokens existe',              to_regclass('public.tokens')              IS NOT NULL);
SELECT pg_temp.afirmar('tabla sesiones existe',            to_regclass('public.sesiones')            IS NOT NULL);
SELECT pg_temp.afirmar('tabla tokens_recuperacion existe', to_regclass('public.tokens_recuperacion') IS NOT NULL);
SELECT pg_temp.afirmar('tabla contactos existe',           to_regclass('public.contactos')           IS NOT NULL);
SELECT pg_temp.afirmar('tabla categorias existe',          to_regclass('public.categorias')          IS NOT NULL);
SELECT pg_temp.afirmar('tabla productos existe',           to_regclass('public.productos')           IS NOT NULL);
SELECT pg_temp.afirmar('tabla imagenes existe',            to_regclass('public.imagenes')            IS NOT NULL);
SELECT pg_temp.afirmar('tabla descuentos existe',          to_regclass('public.descuentos')          IS NOT NULL);
SELECT pg_temp.afirmar('tabla intereses existe',           to_regclass('public.intereses')           IS NOT NULL);
SELECT pg_temp.afirmar('tabla ventas existe',              to_regclass('public.ventas')              IS NOT NULL);
SELECT pg_temp.afirmar('tabla calificaciones existe',      to_regclass('public.calificaciones')      IS NOT NULL);

-- Para no chocar con datos sembrados, el test usa correos propios.
-- ---------------------------------------------------------------------
-- 2) Restricciones de USUARIOS
-- ---------------------------------------------------------------------
INSERT INTO usuarios (correo, nombre, password_hash)
VALUES ('smoke.base@gmail.com', 'Smoke Base', '$2a$10$hashdeprueba');

SELECT pg_temp.debe_fallar('correo duplicado exacto (CA-01-02)',
  $q$INSERT INTO usuarios (correo, nombre, password_hash)
     VALUES ('smoke.base@gmail.com', 'Otro', 'x')$q$, '23505');

SELECT pg_temp.debe_fallar('correo con mayúsculas es rechazado',
  $q$INSERT INTO usuarios (correo, nombre, password_hash)
     VALUES ('Smoke.Base@gmail.com', 'Otro', 'x')$q$, '23514');

SELECT pg_temp.debe_fallar('correo con formato inválido',
  $q$INSERT INTO usuarios (correo, nombre, password_hash)
     VALUES ('no-es-correo', 'Otro', 'x')$q$, '23514');

SELECT pg_temp.debe_fallar('estado inválido',
  $q$INSERT INTO usuarios (correo, nombre, password_hash, estado)
     VALUES ('smoke.estado@gmail.com', 'X', 'x', 'BANEADA')$q$, '23514');

SELECT pg_temp.debe_fallar('rol inválido',
  $q$INSERT INTO usuarios (correo, nombre, password_hash, rol)
     VALUES ('smoke.rol@gmail.com', 'X', 'x', 'SUPERUSUARIO')$q$, '23514');

SELECT pg_temp.debe_fallar('nombre vacío',
  $q$INSERT INTO usuarios (correo, nombre, password_hash)
     VALUES ('smoke.nombre@gmail.com', '   ', 'x')$q$, '23514');

SELECT pg_temp.afirmar('usuario nuevo nace PENDIENTE y ESTUDIANTE',
  (SELECT estado = 'PENDIENTE' AND rol = 'ESTUDIANTE'
     FROM usuarios WHERE correo = 'smoke.base@gmail.com'));

-- ---------------------------------------------------------------------
-- 3) Restricciones de TOKENS
-- ---------------------------------------------------------------------
SELECT pg_temp.debe_fallar('token con usuario inexistente (FK)',
  $q$INSERT INTO tokens (usuario_id, token_hash, fecha_vencimiento)
     VALUES (999999999, 'h', now() + interval '30 minutes')$q$, '23503');

SELECT pg_temp.debe_fallar('token que vence antes de crearse',
  $q$INSERT INTO tokens (usuario_id, token_hash, fecha_creacion, fecha_vencimiento)
     SELECT id, 'h', now(), now() - interval '1 minute'
       FROM usuarios WHERE correo = 'smoke.base@gmail.com'$q$, '23514');

SELECT pg_temp.debe_fallar('token usado sin fecha_uso',
  $q$INSERT INTO tokens (usuario_id, token_hash, fecha_vencimiento, usado)
     SELECT id, 'h', now() + interval '30 minutes', TRUE
       FROM usuarios WHERE correo = 'smoke.base@gmail.com'$q$, '23514');

SELECT pg_temp.debe_fallar('tipo de token inválido',
  $q$INSERT INTO tokens (usuario_id, token_hash, tipo, fecha_vencimiento)
     SELECT id, 'h', 'OTRO', now() + interval '30 minutes'
       FROM usuarios WHERE correo = 'smoke.base@gmail.com'$q$, '23514');

-- ---------------------------------------------------------------------
-- 4) Restricciones de SESIONES
-- ---------------------------------------------------------------------
SELECT pg_temp.debe_fallar('sesión con usuario inexistente (FK)',
  $q$INSERT INTO sesiones (id, usuario_id, fecha_vencimiento)
     VALUES (encode(sha256('x'::bytea), 'hex'), 999999999, now() + interval '7 days')$q$, '23503');

SELECT pg_temp.debe_fallar('sesión con id que no es SHA-256 (ej. UUID)',
  $q$INSERT INTO sesiones (id, usuario_id, fecha_vencimiento)
     SELECT gen_random_uuid()::text, id, now() + interval '7 days'
       FROM usuarios WHERE correo = 'smoke.base@gmail.com'$q$, '23514');

SELECT pg_temp.debe_fallar('sesión con id en mayúsculas (debe ser hex minúsculas)',
  $q$INSERT INTO sesiones (id, usuario_id, fecha_vencimiento)
     SELECT upper(encode(sha256('y'::bytea), 'hex')), id, now() + interval '7 days'
       FROM usuarios WHERE correo = 'smoke.base@gmail.com'$q$, '23514');

-- ---------------------------------------------------------------------
-- 5) Flujo básico a nivel de datos (HU-01 -> HU-02 -> HU-03)
-- ---------------------------------------------------------------------
-- HU-01: registro deja cuenta PENDIENTE + token vigente
INSERT INTO tokens (usuario_id, token_hash, fecha_vencimiento)
SELECT id, 'hash-smoke', now() + interval '30 minutes'
  FROM usuarios WHERE correo = 'smoke.base@gmail.com';

SELECT pg_temp.afirmar('registro: cuenta PENDIENTE con 1 token vigente',
  (SELECT u.estado = 'PENDIENTE' AND count(t.*) = 1
     FROM usuarios u JOIN tokens t ON t.usuario_id = u.id
    WHERE u.correo = 'smoke.base@gmail.com' AND NOT t.usado AND t.fecha_vencimiento > now()
    GROUP BY u.estado));

-- HU-02: verificar = activar cuenta + inutilizar token (CA-02-01)
UPDATE tokens SET usado = TRUE, fecha_uso = now()
 WHERE token_hash = 'hash-smoke' AND NOT usado AND fecha_vencimiento > now();
UPDATE usuarios SET estado = 'ACTIVA'
 WHERE correo = 'smoke.base@gmail.com';

SELECT pg_temp.afirmar('verificación: cuenta ACTIVA y token inutilizado',
  (SELECT u.estado = 'ACTIVA' AND t.usado
     FROM usuarios u JOIN tokens t ON t.usuario_id = u.id
    WHERE u.correo = 'smoke.base@gmail.com'));

-- HU-03: login crea sesión; logout la revoca (CA-03-03)
-- Inserta exactamente como lo hace la entidad JPA de E08 (id, usuario_id, vencimiento).
INSERT INTO sesiones (id, usuario_id, fecha_vencimiento)
SELECT encode(sha256('token-smoke'::bytea), 'hex'), id, now() + interval '7 days'
  FROM usuarios WHERE correo = 'smoke.base@gmail.com';

SELECT pg_temp.afirmar('login: sesión válida (no revocada, no vencida)',
  (SELECT count(*) = 1 FROM sesiones s JOIN usuarios u ON u.id = s.usuario_id
    WHERE u.correo = 'smoke.base@gmail.com'
      AND NOT s.revocada AND s.fecha_vencimiento > now()));

-- Logout como lo hace E08: solo revocada = true (sin fecha_revocacion).
UPDATE sesiones SET revocada = TRUE
 WHERE id = encode(sha256('token-smoke'::bytea), 'hex');

SELECT pg_temp.afirmar('logout: ya no quedan sesiones válidas',
  (SELECT count(*) = 0 FROM sesiones s JOIN usuarios u ON u.id = s.usuario_id
    WHERE u.correo = 'smoke.base@gmail.com'
      AND NOT s.revocada AND s.fecha_vencimiento > now()));

-- ---------------------------------------------------------------------
-- 6) Borrado en cascada: al borrar el usuario no quedan huérfanos
-- ---------------------------------------------------------------------
DELETE FROM usuarios WHERE correo = 'smoke.base@gmail.com';
SELECT pg_temp.afirmar('cascada: sin tokens ni sesiones huérfanos',
  (SELECT count(*) = 0 FROM tokens   WHERE usuario_id NOT IN (SELECT id FROM usuarios))
  AND
  (SELECT count(*) = 0 FROM sesiones WHERE usuario_id NOT IN (SELECT id FROM usuarios)));

-- ---------------------------------------------------------------------
-- 7) Restricciones, integridad y recuperación del Sprint 2 (S2-T14)
-- ---------------------------------------------------------------------
INSERT INTO usuarios (correo, nombre, password_hash, estado)
VALUES ('smoke.s2@gmail.com', 'Smoke S2', '$2a$10$hashs2', 'ACTIVA');

INSERT INTO categorias (nombre) VALUES ('CatSmokeS2');

INSERT INTO productos (vendedor_id, categoria_id, titulo, descripcion, precio)
SELECT u.id, c.id, 'Prod Smoke S2', 'Descripción válida S2', 15000.00
  FROM usuarios u, categorias c
 WHERE u.correo = 'smoke.s2@gmail.com' AND c.nombre = 'CatSmokeS2';

INSERT INTO imagenes (producto_id, nombre_archivo, tipo_mime, tamano_bytes)
SELECT p.id, 'smoke-s2-img.jpg', 'image/jpeg', 20480
  FROM productos p WHERE p.titulo = 'Prod Smoke S2';

-- (1) precio = 0 falla ck_productos_precio
SELECT pg_temp.debe_fallar('S2 (1) precio = 0 falla ck_productos_precio',
  $q$INSERT INTO productos (vendedor_id, categoria_id, titulo, descripcion, precio)
     SELECT u.id, c.id, 'P0', 'Desc', 0
       FROM usuarios u, categorias c
      WHERE u.correo = 'smoke.s2@gmail.com' AND c.nombre = 'CatSmokeS2'$q$,
  '23514');

-- (2) estado inválido falla ck_productos_estado
SELECT pg_temp.debe_fallar('S2 (2) estado inválido falla ck_productos_estado',
  $q$INSERT INTO productos (vendedor_id, categoria_id, titulo, descripcion, precio, estado)
     SELECT u.id, c.id, 'Pest', 'Desc', 1000, 'ELIMINADO'
       FROM usuarios u, categorias c
      WHERE u.correo = 'smoke.s2@gmail.com' AND c.nombre = 'CatSmokeS2'$q$,
  '23514');

-- (3) categoría duplicada por mayúsculas/minúsculas falla uq_categorias_nombre_ci
SELECT pg_temp.debe_fallar('S2 (3) categoría duplicada case-insensitive falla uq_categorias_nombre_ci',
  $q$INSERT INTO categorias (nombre) VALUES ('catsmokes2')$q$,
  '23505');

-- (4) borrar categoría con productos falla por RESTRICT (fk_productos_categoria)
SELECT pg_temp.debe_fallar('S2 (4) borrar categoría con productos falla por RESTRICT',
  $q$DELETE FROM categorias WHERE nombre = 'CatSmokeS2'$q$,
  '23503');

-- (4b) borrar vendedor con productos falla por RESTRICT (fk_productos_usuario en V4)
SELECT pg_temp.debe_fallar('S2 (4b) borrar vendedor con productos falla por RESTRICT',
  $q$DELETE FROM usuarios WHERE correo = 'smoke.s2@gmail.com'$q$,
  '23503');

-- (5) borrar producto elimina imágenes por CASCADE
DELETE FROM productos WHERE titulo = 'Prod Smoke S2';
SELECT pg_temp.afirmar('S2 (5) borrar producto elimina imágenes por CASCADE',
  NOT EXISTS (SELECT 1 FROM imagenes WHERE nombre_archivo = 'smoke-s2-img.jpg'));

-- (6) contacto con tipo inválido falla ck_contactos_tipo
SELECT pg_temp.debe_fallar('S2 (6) contacto con tipo inválido falla ck_contactos_tipo',
  $q$INSERT INTO contactos (usuario_id, tipo, valor)
     SELECT id, 'FAX', '123456' FROM usuarios WHERE correo = 'smoke.s2@gmail.com'$q$,
  '23514');

-- (7) hash de token duplicado falla uq_tokens_rec_token_hash
INSERT INTO tokens_recuperacion (usuario_id, token_hash, vencimiento)
SELECT id, 'hash_smoke_duplicado_s2', now() + interval '15 minutes'
  FROM usuarios WHERE correo = 'smoke.s2@gmail.com';

SELECT pg_temp.debe_fallar('S2 (7) hash de token duplicado falla uq_tokens_rec_token_hash',
  $q$INSERT INTO tokens_recuperacion (usuario_id, token_hash, vencimiento)
     SELECT id, 'hash_smoke_duplicado_s2', now() + interval '15 minutes'
       FROM usuarios WHERE correo = 'smoke.s2@gmail.com'$q$,
  '23505');

-- (8) imagen con tamaño 0 falla ck_imagenes_tamano
INSERT INTO productos (vendedor_id, categoria_id, titulo, descripcion, precio)
SELECT u.id, c.id, 'Prod Img Cero', 'Desc', 5000.00
  FROM usuarios u, categorias c
 WHERE u.correo = 'smoke.s2@gmail.com' AND c.nombre = 'CatSmokeS2';

SELECT pg_temp.debe_fallar('S2 (8) imagen con tamaño 0 falla ck_imagenes_tamano',
  $q$INSERT INTO imagenes (producto_id, nombre_archivo, tipo_mime, tamano_bytes)
     SELECT id, 'img-cero.jpg', 'image/jpeg', 0
       FROM productos WHERE titulo = 'Prod Img Cero'$q$,
  '23514');

-- Flujo de recuperación (HU-04): token usado no reutilizable + revocación de sesiones
INSERT INTO sesiones (id, usuario_id, fecha_vencimiento)
SELECT 'bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb', id, now() + interval '7 days'
  FROM usuarios WHERE correo = 'smoke.s2@gmail.com';

UPDATE tokens_recuperacion SET usado = TRUE
 WHERE token_hash = 'hash_smoke_duplicado_s2' AND NOT usado AND vencimiento > now();

UPDATE sesiones SET revocada = TRUE
 WHERE usuario_id = (SELECT id FROM usuarios WHERE correo = 'smoke.s2@gmail.com') AND NOT revocada;

SELECT pg_temp.afirmar('S2 recuperación: token usado no reutilizable y sesiones revocadas',
  NOT EXISTS (SELECT 1 FROM tokens_recuperacion
               WHERE token_hash = 'hash_smoke_duplicado_s2' AND NOT usado AND vencimiento > now())
  AND NOT EXISTS (SELECT 1 FROM sesiones s JOIN usuarios u ON u.id = s.usuario_id
                   WHERE u.correo = 'smoke.s2@gmail.com' AND NOT s.revocada AND s.fecha_vencimiento > now()));

SELECT pg_temp.debe_fallar('Producto sin existencias disponible',
  $q$UPDATE productos SET cantidad = 0 WHERE titulo = 'Prod Img Cero'$q$, '23514');
SELECT pg_temp.debe_fallar('Vendido con existencias',
  $q$UPDATE productos SET estado = 'VENDIDO' WHERE titulo = 'Prod Img Cero'$q$, '23514');
SELECT pg_temp.debe_fallar('Existencias superiores al máximo',
  $q$UPDATE productos SET cantidad = 1000 WHERE titulo = 'Prod Img Cero'$q$, '23514');
SELECT pg_temp.debe_fallar('Foto de perfil demasiado larga',
  $q$UPDATE usuarios SET foto_perfil = repeat('a',501) WHERE correo = 'smoke.s2@gmail.com'$q$, '22001');
SELECT pg_temp.afirmar('V10 concede un plazo completo sin aviso',
  EXISTS (SELECT 1 FROM productos WHERE titulo='Prod Img Cero' AND fecha_renovacion=now()
           AND NOT caducado AND aviso_caducidad_en IS NULL));
SELECT pg_temp.debe_fallar('Disponible caducado',
  $q$UPDATE productos SET caducado=true WHERE titulo='Prod Img Cero'$q$, '23514');
SELECT pg_temp.debe_fallar('Caducado y moderado',
  $q$UPDATE productos SET estado='INACTIVO', caducado=true, moderado=true WHERE titulo='Prod Img Cero'$q$, '23514');
SELECT pg_temp.afirmar('Existe la tabla de reportes', to_regclass('public.reportes') IS NOT NULL);
-- V11 · La lista y su contenido solo duran esta transacción.
INSERT INTO listas_favoritos (usuario_id, nombre, es_predeterminada)
SELECT id, 'Favoritos', true FROM usuarios WHERE correo='smoke.s2@gmail.com';
SELECT pg_temp.debe_fallar('Lista repetida tras normalizar',
  $q$INSERT INTO listas_favoritos(usuario_id,nombre)
     SELECT id,'  FAVORITOS ' FROM usuarios WHERE correo='smoke.s2@gmail.com'$q$, '23505');
SELECT pg_temp.debe_fallar('Una predeterminada por usuario',
  $q$INSERT INTO listas_favoritos(usuario_id,nombre,es_predeterminada)
     SELECT id,'Otra',true FROM usuarios WHERE correo='smoke.s2@gmail.com'$q$, '23505');
INSERT INTO favoritos (lista_id, producto_id)
SELECT l.id, p.id FROM listas_favoritos l JOIN usuarios u ON u.id=l.usuario_id
CROSS JOIN productos p WHERE u.correo='smoke.s2@gmail.com' AND p.titulo='Prod Img Cero';
SELECT pg_temp.afirmar('Existe el favorito de prueba',
  EXISTS (SELECT 1 FROM favoritos f JOIN productos p ON p.id=f.producto_id WHERE p.titulo='Prod Img Cero'));
SELECT pg_temp.debe_fallar('Favorito repetido',
  $q$INSERT INTO favoritos(lista_id,producto_id) SELECT lista_id,producto_id FROM favoritos LIMIT 1$q$, '23505');
DELETE FROM listas_favoritos WHERE usuario_id=(SELECT id FROM usuarios WHERE correo='smoke.s2@gmail.com');
SELECT pg_temp.afirmar('Eliminar una lista borra sus favoritos',
  NOT EXISTS (SELECT 1 FROM favoritos f JOIN productos p ON p.id=f.producto_id WHERE p.titulo='Prod Img Cero'));
SELECT pg_temp.afirmar('Condición sin especificar para clientes anteriores',
  EXISTS (SELECT 1 FROM productos WHERE titulo='Prod Img Cero' AND condicion IS NULL));
UPDATE productos SET condicion='NUEVO' WHERE titulo='Prod Img Cero';
UPDATE productos SET condicion='USADO' WHERE titulo='Prod Img Cero';
SELECT pg_temp.debe_fallar('Condición desconocida',
  $q$UPDATE productos SET condicion='OTRO' WHERE titulo='Prod Img Cero'$q$, '23514');
ROLLBACK;
\o
\echo
\echo '==> SMOKE TEST SUPERADO: todas las comprobaciones pasaron.'
