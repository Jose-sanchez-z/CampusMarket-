# Pruebas Transaccionales, Integridad y Datos de Demostración — Sprint 3 (S3-T14)

Documento breve de evidencias para **HU-11, HU-12, HU-13 y HU-14**.

---

## 1. Cómo cargar y restablecer los datos de demostración

Desde la carpeta `DataBase/`:

```bash
# Levantar esquema limpio + migraciones (V1..V5) + semillas (S1 + S2 + S3)
./scripts/reset.sh --seed
```

Para **restablecer** la base después de hacer pruebas manuales o del Sprint Review, basta con volver a ejecutar `./scripts/reset.sh --seed`.

Los datos de [`S3_datos_prueba.sql`](../db/seeds/S3_datos_prueba.sql) cubren:
- **Usuarios activos:** vendedor (`activa1@gmail.com`), comprador (`activa2@gmail.com`) y un tercer usuario que solo mostró interés (`interesado3@gmail.com`, clave `Campus123*`).
- **Productos con y sin descuento:** `Cálculo de Stewart 8va Edición` (20 % de descuento) y productos sin descuento.
- **Producto `DISPONIBLE` con interés pendiente:** `Calculadora Científica Casio fx-991LAX` (con interés de `activa2` e `interesado3`).
- **Producto `VENDIDO` sin calificar:** `Teclado Mecánico Redragon`.
- **Producto `VENDIDO` y calificado:** `Mouse Inalámbrico Logitech` (5 estrellas).

---

## 2. Qué se probó y comandos para repetirlo

### A. Smoke test + restricciones + transacción de venta (`smoke_test.sh`)
```bash
./scripts/smoke_test.sh
```
Resultado: **`SMOKE TEST SUPERADO`** y **`PRUEBAS TRANSACCIONALES SPRINT 3 SUPERADAS`**:
- Existencia de las 12 tablas (Sprint 1, 2 y 3).
- Violaciones rechazadas por la BD: descuento `0` y `110` (`23514`), interés repetido (`23505`), venta con `comprador = vendedor` (`23514`), segunda venta del mismo producto (`23505`), calificación `0` y `6` (`23514`), segunda calificación (`23505`).
- Transacción de venta: éxito atómico (`ventas` + `VENDIDO`), reversión ante error (producto sigue `DISPONIBLE` y sin venta) y las **4 consultas de integridad** devolviendo **0 filas**.

### B. Concurrencia real — dos intentos simultáneos (`prueba_concurrencia_s3.sh`)
```bash
./scripts/prueba_concurrencia_s3.sh
```
Dos sesiones `psql` en paralelo ejecutan `SELECT ... FOR UPDATE` + `INSERT INTO ventas` + `UPDATE productos SET estado = 'VENDIDO'` sobre el mismo producto:
```text
>> Producto temporal creado con id=17 (estado=DISPONIBLE)
>> Lanzando 2 sesiones concurrentes para comprar id=17...
   [Sesión 1 (activa2)] EXITO -> venta confirmada
   [Sesión 2 (interesado3)] BLOQUEADA/RECHAZADA -> BEGIN ERROR:  RECHAZADA: producto en estado VENDIDO
>> Resultado final: ventas=1, estado=VENDIDO
OK    Concurrencia verificada: 2 intentos simultáneos -> exactamente 1 venta.
```

### C. Auditoría de integridad (`auditar.sh`)
```bash
./scripts/auditar.sh
```
Resultado: **`Resumen: 0 ERROR, 0 AVISO — AUDITORÍA SUPERADA (sin ERROR).`**

---

## 3. Análisis `EXPLAIN ANALYZE` con 1000 productos (consulta de S3-T11)

Se probaron las consultas de catálogo sobre 1000 productos generados (`generate_series(1, 1000)`) dentro de una transacción revertida:

1. **Catálogo general** (`WHERE estado = 'DISPONIBLE' ORDER BY fecha_creacion DESC, id DESC LIMIT 20`):
   - Plan: `Index Scan using idx_productos_estado_fecha on productos`
   - Tiempo de ejecución: **0.034 ms**
2. **Catálogo filtrado** (`WHERE estado = 'DISPONIBLE' AND categoria_id = 2 AND precio BETWEEN 20000 AND 80000 ORDER BY fecha_creacion DESC, id DESC LIMIT 20`):
   - Plan: `Index Scan using idx_productos_estado_fecha on productos` (`Rows Removed by Filter: 176`)
   - Tiempo de ejecución: **0.061 ms**

**Conclusión sobre índices:** con los índices ya existentes (`idx_productos_estado_fecha` de `V3` e `idx_productos_estado_categoria_precio` / `idx_productos_precio` de `V4`) **no hace falta agregar otro índice** para el volumen actual. Si en el futuro la búsqueda por texto (`titulo`) se mueve de memoria a SQL con `ILIKE '%texto%'` sobre decenas de miles de filas, se recomendaría un índice GIN con `pg_trgm`.
