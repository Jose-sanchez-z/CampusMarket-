# CampusMarket — Base de datos (E09)

PostgreSQL 13+ · migraciones SQL V1 a V12 con `scripts/deploy.sh`.

## Levantar todo desde cero (S4-T14)

```bash
cp .env.example .env                 # y completa DB_NAME, DB_USER, DB_PASSWORD (no se sube a Git)
docker compose up -d                 # Postgres 16 con esas credenciales
./scripts/deploy_local.sh --desde-cero --demo   # migra, carga el demo, levanta backend y frontend, smoke test
```

Guía completa (backup, restauración, smoke test, problemas frecuentes): [`docs/devops/despliegue_y_backup.md`](../docs/devops/despliegue_y_backup.md).

| Script | Para qué |
|---|---|
| `deploy_local.sh` | Valida variables → migra → (demo) → levanta backend y frontend → smoke test. `--parar` / `--estado` |
| `deploy.sh` | Solo migraciones pendientes (sirve también en producción). `--check` solo informa |
| `reset.sh` | **Borra** el esquema y recrea desde las migraciones (solo local) |
| `seed_demo.sql` | Dataset oficial de demostración (lo carga `deploy_local.sh --demo`) |
| `backup_bd.sh` / `restore_bd.sh` | Respaldo y restauración de la base **y** de la carpeta de imágenes |
| `restore_test.sh` | Prueba que un respaldo se puede restaurar, sin tocar la base real |
| `smoke_test.sh` | BD + endpoints críticos. `--solo-bd`, `--con-demo`, `--completo` |
| `auditar.sh` | Auditoría de integridad (S4-T13) |

> `reset.sh` y `--completo` **borran la base**. Solo desarrollo; se niegan con `ENVIRONMENT=prod`.

## Estructura

```
db/migration/V1__usuarios_tokens_sesiones.sql   S1-T13  tablas base
db/migration/V2__sesiones_id_hash_token.sql     S1-T13  sesiones.id = hash SHA-256 (pedido de E08)
db/migration/V3__... a V8__...                 catálogo, ventas, moderación, fotos y existencias
db/migration/V9__reportes.sql                  reportes y gestión de moderación
db/migration/V10__caducidad_productos.sql      vigencia y avisos
db/migration/V11__favoritos.sql                listas privadas y publicaciones guardadas
db/migration/V12__condicion_producto.sql       condición física del producto
db/seeds/S5_favoritos.sql                      ejemplos de favoritos después de S1 a S4
db/seeds/S4_vigencia_reportes.sql              datos de prueba posteriores a S1, S2 y S3
db/seeds/S1_datos_prueba.sql                    S1-T14  datos de prueba
db/tests/smoke_test.sql                         S1-T14  restricciones + flujo HU-01..03
scripts/                                        despliegue, respaldo y smoke test (ver tabla arriba)
demo/imagenes/                                  imágenes del dataset de demostración
.env.example                                    variables requeridas (copiar como .env)
docker-compose.yml
```

Spring Boot comprueba el esquema con `ddl-auto=validate`. Aplica los archivos SQL con `deploy.sh` antes de arrancar el backend. Conserva las migraciones aplicadas sin cambios y usa una versión nueva para cada cambio de esquema.

## Modelo (Sprint 1)

```
usuarios 1 ───< tokens
    1 ───────< sesiones
```

| Tabla | Columnas clave | Reglas en la BD |
|---|---|---|
| `usuarios` | `id`, `correo`, `nombre`, `password_hash`, `estado`, `rol`, `fecha_creacion`, `fecha_actualizacion` | `correo` UNIQUE y siempre en minúsculas (CHECK) · formato de correo · `estado` ∈ {PENDIENTE, ACTIVA} (default PENDIENTE) · `rol` ∈ {ESTUDIANTE, ADMIN} (default ESTUDIANTE) |
| `tokens` | `id`, `usuario_id`, `token_hash`, `tipo`, `fecha_vencimiento`, `usado`, `fecha_uso`, `intentos_fallidos`, `fecha_creacion` | FK → usuarios (CASCADE) · `tipo` ∈ {VERIFICACION, RECUPERACION} · vencimiento > creación · `usado` ⇔ `fecha_uso` no nula |
| `sesiones` | `id` (VARCHAR(64) = SHA-256 hex del token de la cookie), `usuario_id`, `fecha_creacion`, `fecha_vencimiento`, `revocada`, `fecha_revocacion` (opcional) | FK → usuarios (CASCADE) · `id` debe ser hex minúsculas de 64 chars (CHECK) · vencimiento > creación |

Sesión válida = `NOT revocada AND fecha_vencimiento > now()`.
Token utilizable = `NOT usado AND fecha_vencimiento > now()`.

## Datos de prueba

Contraseñas: estudiantes `Campus123*`, admin `Admin123*`.

| Correo | Estado | Para probar |
|---|---|---|
| admin@gmail.com | ACTIVA / ADMIN | rol admin, sesión válida |
| activa1@gmail.com | ACTIVA | login OK, token ya usado, token de recuperación vigente |
| activa2@gmail.com | ACTIVA | sesión vencida y sesión revocada |
| pendiente1@gmail.com | PENDIENTE | verificar con token `111111` (vigente) |
| pendiente2@gmail.com | PENDIENTE | token `222222` con 4 intentos fallidos (límite) |
| vencido@gmail.com | PENDIENTE | token `333333` vencido (CA-02-02) |

`token_hash` en las semillas es SHA-256 hex del código de 6 dígitos.

## Decisiones que conviene confirmar con el equipo

1. **Tabla de tokens única con `tipo`.** Sirve para verificación (Sprint 1) y recuperación (HU-04, Sprint 2), lo que
   resuelve el punto abierto "¿quién crea la tabla de recuperación?". Si prefieren tablas separadas, se cambia en V2.
2. **Hash del token** (E07): las semillas asumen SHA-256 hex. Si usan BCrypt u otro, avisar y ajusto las semillas.
3. **Nombre de la cookie** lo define E08 (S1-T11); la BD solo guarda el hash SHA-256 del token (`sesiones.id`), nunca el token en claro.
4. **Rol:** `ESTUDIANTE` / `ADMIN` (el documento usa `ADMIN` en el Sprint 2).
5. **Correo en minúsculas:** el backend debe normalizar (`toLowerCase()`) antes de insertar; si no, la BD rechaza
   el insert (CHECK). Así `Ana@x.co` y `ana@x.co` no pueden coexistir.
6. **Duplicado concurrente:** capturar `DataIntegrityViolationException` (SQLSTATE 23505) y responder 409, además
   de la verificación previa.

## Actualización V7 y V8

- `db/migration/V7__foto_perfil_usuarios.sql` añade la referencia opcional de la foto del usuario.
- `db/migration/V8__cantidad_productos_ventas.sql` añade las existencias, las unidades vendidas y la unicidad por producto y comprador.

Con PostgreSQL en marcha y las variables de conexión configuradas, ejecuta `bash scripts/deploy.sh --check` y después `bash scripts/deploy.sh`. El script recorre V*.sql por versión, registra el checksum y usa una transacción por archivo. Docker Compose arranca PostgreSQL y no aplica las migraciones por sí mismo. Consulta [la guía](docs/GUIA_BD.md#7-actualizar-desde-v6) para bases existentes.

## Reportes y vigencia

- V9 crea `reportes`. La combinación producto y reportante es única. Desactivar por moderación resuelve los pendientes en la misma transacción.
- V10 añade `fecha_renovacion`, `caducado`, `aviso_caducidad_en` e índice parcial para el catálogo. La cantidad se conserva al caducar.
- La reputación se calcula a partir de ventas y calificaciones. Cada venta cuenta una operación.

Aplica las dos migraciones antes de actualizar Render siguiendo [la guía desde V8](docs/GUIA_BD.md#8-actualizar-desde-v8-en-neon). Las semillas de desarrollo S4 requieren V10. Usa un servidor de correo local de pruebas para impedir envíos externos a las cuentas de ejemplo.

## Favoritos

Aplica [V11 antes de actualizar el backend](docs/GUIA_BD.md#9-actualizar-desde-v10-en-neon). Los nombres de listas son únicos por usuario tras recortar espacios e ignorar mayúsculas. Cada usuario puede tener hasta 10 listas con hasta 100 productos distintos en cada una. El servicio comprueba los límites dentro de la transacción con bloqueos de fila.

En PostgreSQL local desechable, `bash scripts/deploy.sh --seed` carga también S5 con listas de activa1 y activa2, incluida una publicación vendida. La primera semilla reemplaza los datos. El conjunto de demostración de `scripts/seed_demo.sql` incluye listas para demo.comprador y demo.tercero.
