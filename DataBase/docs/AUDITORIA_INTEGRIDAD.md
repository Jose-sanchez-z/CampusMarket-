# Auditoría de integridad SQL — S2-T14 / S3-T14 / S4-T13 (E09)

**Estado: Sprints 1, 2 y 3 auditados (0 ERROR, 0 AVISO).** Los resultados de este informe cubren todas
las tablas del sistema: Sprint 1 (`usuarios`, `tokens`, `sesiones`), Sprint 2 (`tokens_recuperacion`,
`contactos`, `categorias`, `productos`, `imagenes`) y Sprint 3 (`descuentos`, `intereses`, `ventas`,
`calificaciones`), incluyendo la verificación de coherencia `VENDIDO ⇔ cantidad = 0`.

## 1. Cómo correrla

```bash
./DataBase/scripts/reset.sh --seed       # opcional: base limpia con datos de prueba
./DataBase/scripts/auditar.sh            # solo LEE; sale con código 1 si hay ERROR
```
Archivos: `DataBase/db/audit/auditoria_integridad.sql` y `DataBase/scripts/auditar.sh`.
Conexión por defecto: la del `docker-compose` (`DATABASE_URL` para cambiarla).

## 2. Qué revisa

| # | Chequeo | Severidad | Por qué |
|---|---|---|---|
| 01 | Toda tabla tiene PK | ERROR | identidad de cada fila |
| 02 | `estado` / `rol` / `tipo` con CHECK de valores válidos | ERROR | estados inválidos imposibles |
| 03 | Columnas de rango (precio, porcentaje, estrellas, intentos…) con CHECK | ERROR | reglas de negocio en la BD |
| 04 | Contraseñas solo como `*_hash` | ERROR | nunca texto plano |
| 05 | Fechas con zona horaria (`TIMESTAMPTZ`) | AVISO | convención del proyecto |
| 06 | FK con índice de apoyo | AVISO | rendimiento de JOIN y DELETE |
| 07 | Nombres `fk_` / `uq_` / `ck_` / `idx_` | AVISO | trazabilidad en errores |
| 08 | Regla `ON DELETE` de cada FK | INFO | revisar que sea la deseada |
| 09 | Inventario de PK / FK / UNIQUE / CHECK por tabla | INFO | para el informe |
| 10 | Restricciones de negocio que **deben** existir (lista por nombre) | ERROR | detecta si alguien borró una |
| 11 | Datos incoherentes (sesión vigente de cuenta PENDIENTE, token usado con cuenta pendiente, tokens vigentes duplicados) | ERROR / AVISO | estados que la app nunca debería producir |

## 3. Prueba de que la auditoría detecta fallos

Se creó una tabla mal hecha a propósito (sin PK, `estado` sin CHECK, `precio` sin rango, columna `password`,
`TIMESTAMP` sin zona, FK sin índice y sin nombre estándar), datos incoherentes y se borró la restricción
`uq_usuarios_correo`. Resultado: **7 ERROR y 5 AVISO detectados, código de salida 1**. Después se restauró la base.

## 4. Resultado sobre el esquema completo (V1–V5 y datos de prueba S1–S3)

**0 ERROR, 0 AVISO. Auditoría superada.**

| Tabla | PK | FK | UNIQUE | CHECK |
|---|---|---|---|---|
| `usuarios` | `usuarios_pkey (id)` | — | `uq_usuarios_correo (correo)` | 5: formato de correo, correo en minúsculas, estado, nombre no vacío, rol |
| `tokens` | `tokens_pkey (id)` | `fk_tokens_usuario → usuarios` | — | 4: intentos ≥ 0, tipo válido, `usado ⇔ fecha_uso`, vencimiento > creación |
| `sesiones` | `sesiones_pkey (id)` | `fk_sesiones_usuario → usuarios` | — | 2: `id` = SHA-256 hex, vencimiento > creación |
| `tokens_recuperacion` | `tokens_recuperacion_pkey (id)` | `fk_tokens_rec_usuario → usuarios (CASCADE)` | `uq_tokens_rec_token_hash` | 1: vencimiento > creación |
| `contactos` | `contactos_pkey (id)` | `fk_contactos_usuario → usuarios (CASCADE)` | — | 2: `tipo` válido, `valor` no vacío |
| `categorias` | `categorias_pkey (id)` | — | `uq_categorias_nombre` (+ índice `uq_categorias_nombre_ci`) | 1: `nombre` no vacío |
| `productos` | `productos_pkey (id)` | `fk_productos_usuario (RESTRICT)`, `fk_productos_categoria (RESTRICT)` | — | 8: moderación, rango y coherencia de cantidad, título/descripción no vacíos, `precio > 0`, `estado` válido |
| `imagenes` | `imagenes_pkey (id)` | `fk_imagenes_producto → productos (CASCADE)` | `uq_imagenes_nombre_archivo` | 3: nombre/MIME no vacíos, `tamano_bytes > 0` |
| `descuentos` | `descuentos_pkey (producto_id)` | `fk_descuentos_producto → productos (CASCADE)` | — | 1: `porcentaje BETWEEN 1 AND 99` |
| `intereses` | `intereses_pkey (id)` | `fk_intereses_producto (CASCADE)`, `fk_intereses_comprador (RESTRICT)` | `uq_intereses_producto_comprador` | — |
| `ventas` | `ventas_pkey (id)` | `fk_ventas_producto (RESTRICT)`, `fk_ventas_comprador (RESTRICT)`, `fk_ventas_vendedor (RESTRICT)` | `uq_ventas_producto_comprador` | 2: `comprador_id <> vendedor_id` y cantidad positiva |
| `calificaciones` | `calificaciones_pkey (id)` | `fk_calificaciones_venta → ventas (RESTRICT)` | `uq_calificaciones_venta` | 1: `estrellas BETWEEN 1 AND 5` |

**Reglas `ON DELETE` verificadas (V4–V5):**
- `productos.fk_productos_categoria` → `ON DELETE RESTRICT` (impide borrar categoría con productos).
- `productos.fk_productos_usuario` → `ON DELETE RESTRICT` (impide borrar usuario con productos).
- `imagenes.fk_imagenes_producto` → `ON DELETE CASCADE` (al borrar un producto, se eliminan sus imágenes).
- `ventas` (`producto_id`, `comprador_id`, `vendedor_id`) y `calificaciones` (`venta_id`) → `ON DELETE RESTRICT`.

**Salida de consola (`./DataBase/scripts/auditar.sh`):**
```text
SEVERIDAD | CHEQUEO | OBJETO | DETALLE
----------------------------------------
INFO | 08_FK_ON_DELETE | calificaciones.fk_calificaciones_venta | ON DELETE RESTRICT -> ventas
INFO | 08_FK_ON_DELETE | contactos.fk_contactos_usuario | ON DELETE CASCADE -> usuarios
INFO | 08_FK_ON_DELETE | descuentos.fk_descuentos_producto | ON DELETE CASCADE -> productos
INFO | 08_FK_ON_DELETE | imagenes.fk_imagenes_producto | ON DELETE CASCADE -> productos
INFO | 08_FK_ON_DELETE | intereses.fk_intereses_comprador | ON DELETE RESTRICT -> usuarios
INFO | 08_FK_ON_DELETE | intereses.fk_intereses_producto | ON DELETE CASCADE -> productos
INFO | 08_FK_ON_DELETE | productos.fk_productos_categoria | ON DELETE RESTRICT -> categorias
INFO | 08_FK_ON_DELETE | productos.fk_productos_usuario | ON DELETE RESTRICT -> usuarios
INFO | 08_FK_ON_DELETE | sesiones.fk_sesiones_usuario | ON DELETE CASCADE -> usuarios
INFO | 08_FK_ON_DELETE | tokens.fk_tokens_usuario | ON DELETE CASCADE -> usuarios
INFO | 08_FK_ON_DELETE | tokens_recuperacion.fk_tokens_rec_usuario | ON DELETE CASCADE -> usuarios
INFO | 08_FK_ON_DELETE | ventas.fk_ventas_comprador | ON DELETE RESTRICT -> usuarios
INFO | 08_FK_ON_DELETE | ventas.fk_ventas_producto | ON DELETE RESTRICT -> productos
INFO | 08_FK_ON_DELETE | ventas.fk_ventas_vendedor | ON DELETE RESTRICT -> usuarios
INFO | 09_TABLA | calificaciones | 1 PK, 1 FK, 1 UNIQUE, 1 CHECK
INFO | 09_TABLA | categorias | 1 PK, 0 FK, 1 UNIQUE, 1 CHECK
INFO | 09_TABLA | contactos | 1 PK, 1 FK, 0 UNIQUE, 2 CHECK
INFO | 09_TABLA | descuentos | 1 PK, 1 FK, 0 UNIQUE, 1 CHECK
INFO | 09_TABLA | imagenes | 1 PK, 1 FK, 1 UNIQUE, 3 CHECK
INFO | 09_TABLA | intereses | 1 PK, 2 FK, 1 UNIQUE, 0 CHECK
INFO | 09_TABLA | productos | 1 PK, 2 FK, 0 UNIQUE, 8 CHECK
INFO | 09_TABLA | sesiones | 1 PK, 1 FK, 0 UNIQUE, 2 CHECK
INFO | 09_TABLA | tokens | 1 PK, 1 FK, 0 UNIQUE, 4 CHECK
INFO | 09_TABLA | tokens_recuperacion | 1 PK, 1 FK, 1 UNIQUE, 1 CHECK
INFO | 09_TABLA | usuarios | 1 PK, 0 FK, 1 UNIQUE, 5 CHECK
INFO | 09_TABLA | ventas | 1 PK, 3 FK, 1 UNIQUE, 2 CHECK
----------------------------------------
Resumen: 0 ERROR, 0 AVISO
AUDITORÍA SUPERADA (sin ERROR).
```

**Hallazgos y decisiones del Sprint 1**
1. `ck_sesiones_rev_coherente` (V1) rechazaba el logout del backend, que solo marca `revocada = true`. Se eliminó
   en la migración V2. La validez de una sesión depende de `revocada`; `fecha_revocacion` es informativa.
2. `sesiones.id` pasó de UUID a hash SHA-256 (V2): si alguien lee la tabla no obtiene cookies utilizables.
3. Las PK conservan el nombre por defecto de PostgreSQL (`<tabla>_pkey`); la auditoría las excluye de la convención.

## 5. Cierre de S4-T13 (Sprint 4)

- [x] En `auditoria_integridad.sql`, chequeo 10: activadas todas las restricciones de Sprint 1, 2 y 3 (`ck_productos_precio`, `ck_descuentos_porcentaje`, `uq_ventas_producto_comprador`, `uq_calificaciones_venta`, `ck_calificaciones_estrellas`, etc.).
- [x] Chequeo 11: activados los chequeos de datos (`11_DATOS_VENDIDO_SIN_VENTA`, `11_DATOS_STOCK`, `11_DATOS_SALDO`, `11_DATOS_DESCUENTO_EN_VENDIDO`).
- [x] Ejecutado `./scripts/auditar.sh` sobre las 12 tablas completas (`V1`–`V5` + semillas `S1`–`S3`): **0 ERROR, 0 AVISO**.
- [x] Revisadas las reglas `ON DELETE` de todas las FK (`RESTRICT` en categorías con productos, vendedores con productos, ventas y calificaciones; `CASCADE` en tokens, sesiones, contactos, imágenes, descuentos e intereses por producto).
- [x] Confirmado rango de descuento `BETWEEN 1 AND 99` (`ck_descuentos_porcentaje` en `V5`).
- [x] Documento actualizado con el resultado final de la auditoría.


## V8 · Ventas parciales

Un producto DISPONIBLE necesita cantidad positiva. VENDIDO equivale a saldo cero y requiere al menos una venta. El control de datos también señala un INACTIVO con cero unidades. Una venta parcial permite que queden unidades disponibles o retiradas. Cada comprador aparece una vez por producto y puede calificar su propia venta.

El esquema conserva el saldo actual. Si se conoce el saldo inicial y no hubo ajustes, se puede contrastar con el saldo más la suma de unidades vendidas. En la misma sesión de psql, para un producto de ejemplo con id 42 y saldo inicial 5, ejecuta desde DataBase:

```sql
BEGIN;
SET LOCAL campusmarket.stock_inicial = '{"42":5}';
\i db/audit/auditoria_integridad.sql
ROLLBACK;
```

Sin ese dato, la auditoría omite la comparación histórica. Una reposición o una edición manual del saldo impide inferir el inventario inicial a partir de las ventas.

## V9 y V10 · Reportes y vigencia

El control 10 comprueba las restricciones por nombre, incluidas las tres claves externas de reportes, los motivos, la descripción obligatoria para OTRO, el estado, la fecha de atención y la unicidad por publicación y reportante.

| Control 11 | Condición de error |
|---|---|
| 11_DATOS_CADUCIDAD | Un producto caducado tiene estado distinto de INACTIVO o está moderado. |
| 11_DATOS_REPORTE_HUERFANO | Falta el producto, el reportante o el administrador referenciado. Al borrar al administrador se admite atendido_por nulo. |
| 11_DATOS_REPORTE_SIN_FECHA | Un reporte atendido o descartado carece de fecha_atencion. |

La eliminación de producto o reportante borra los reportes en cascada. El retiro por vigencia y la desactivación administrativa conservan las referencias. El control de nomenclatura puede generar dos avisos por el índice y la restricción automáticos `schema_migrations_archivo_key` del historial de deploy.sh.

## V11 · Listas privadas y favoritos

El control 10 verifica las claves externas de listas y favoritos, el nombre no vacío y la unicidad de producto por lista. El control 11 incorpora dos errores.

| Control | Condición |
|---|---|
| 11_LISTA_PREDETERMINADA | Un usuario con listas debe tener exactamente una predeterminada. Se admite que aún no tenga listas. |
| 11_FAVORITO_HUERFANO | Falta la lista, su propietario o el producto guardado. |

`db/tests/smoke_test.sql` comprueba en una transacción la unicidad del nombre normalizado, de la predeterminada y del producto por lista, además del borrado en cascada. Retirar, vender o moderar una publicación conserva la referencia. Eliminarla físicamente borra sus favoritos.
