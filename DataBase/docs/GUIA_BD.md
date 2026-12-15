# Guía de Base de Datos — CampusMarket (E09)

PostgreSQL 16 · pgAdmin 4 · migraciones V1 a V12 con `scripts/deploy.sh`.
Para Neon con datos existentes en V8, consulta la [sección 8](#8-actualizar-desde-v8-en-neon).

---

## 1. Conectar pgAdmin 4

1. En desarrollo, levanta PostgreSQL con `docker compose up -d` y aplica las migraciones con `bash scripts/deploy.sh`. Usa `--seed` únicamente en una base desechable, porque reemplaza los datos.
2. En pgAdmin 4: clic derecho en **Servers → Register → Server…**
   - **General → Name:** `CampusMarket local`
   - **Connection → Host:** `localhost` · **Port:** `5432`
   - **Maintenance database:** `campusmarket` · **Username:** `campus` · **Password:** `campus`
3. Ver las tablas: `Servers → CampusMarket local → Databases → campusmarket → Schemas → public → Tables`.
4. Consultar: clic derecho en `campusmarket` → **Query Tool** (o `Alt+Shift+Q`).
5. Ver el plan de una consulta: en el Query Tool, botón **Explain Analyze** (`Shift+F7`).

> ⚠️ **Regla de oro:** pgAdmin es para **mirar y consultar**. No crees ni modifiques tablas con el menú
> *Create / Properties* de pgAdmin. Todo cambio de estructura va en un archivo de migración, si no los demás
> no podrán reproducir tu base y se rompe el trabajo.

---

## 2. Reglas duras (no negociables)

1. **Nunca editar una migración ya mergeada.** Añade un archivo con el siguiente número libre. `deploy.sh` compara las huellas con `schema_migrations` y rechaza archivos modificados.
2. **Todo cambio de estructura = migración.** Nada a mano en pgAdmin.
3. **La BD protege las reglas por sí sola:** PK, FK, UNIQUE, CHECK y NOT NULL. No depender solo del backend.
4. **Backend con `ddl-auto=validate`** (nunca `update` ni `create`): Hibernate no debe tocar el esquema.
5. **Sin datos reales** en semillas ni en el repo. Las semillas son solo para desarrollo.
6. **Contraseñas y tokens nunca en texto plano:** solo hash.
7. **Cada migración es repetible desde cero:** `./scripts/reset.sh` debe funcionar siempre en una base vacía.
8. **Probar antes del PR:** `./scripts/smoke_test.sh` debe terminar con `SMOKE TEST: TODO OK`.

---

## 3. Cómo hacer commit y PR de la base de datos (por separado)

La BD va en **sus propias ramas y PR**, separada del código de backend y frontend. Así E07/E08 pueden
revisarla rápido y, si algo falla, se revierte sin tocar su trabajo.

### 3.1 Una rama por tarea
```bash
git checkout develop
git pull origin develop
git checkout -b feat/S1-T13-migracion-inicial        # T13: migración
# más adelante, rama aparte:
# git checkout -b feat/S1-T14-semillas-smoke-test    # T14: semillas + smoke test
```

### 3.2 Qué archivos entran en cada rama
| Rama | Archivos |
|---|---|
| `feat/S1-T13-...` | `db/migration/V1__usuarios_tokens_sesiones.sql`, `docker-compose.yml`, `scripts/reset.sh`, `README.md` |
| `feat/S1-T14-...` | `db/seeds/S1_datos_prueba.sql`, `db/tests/smoke_test.sql`, `scripts/smoke_test.sh` |

> La ubicación exacta dentro del repo se ajusta a la estructura de carpetas que acordó el equipo
> (ver sección 6).

### 3.3 Commit
```bash
git status                                  # revisa que SOLO aparezcan archivos de BD
git add db/ scripts/ docker-compose.yml README.md      # agrega por carpeta, NO "git add ." a ciegas
git diff --staged                           # relee lo que vas a subir
git commit -m "feat(S1-T13): migración inicial de usuarios, tokens y sesiones"
git push -u origin feat/S1-T13-migracion-inicial
```

Prefijos de mensaje: `feat` (algo nuevo), `fix` (corrección), `test` (pruebas), `docs` (documentación),
`chore` (scripts/configuración). Siempre con el código de la tarea: `feat(S1-T14): ...`.

### 3.4 Pull Request
- Destino: `develop`. Nunca a `main`, nunca push directo a `develop`.
- Descripción obligatoria: `Closes #<número-del-issue>`.
- Agrega a **E07 y E08** como revisores (son quienes usan las tablas).
- Cuando se haga merge:
```bash
git checkout develop
git pull origin develop
git branch -d feat/S1-T13-migracion-inicial
```

### 3.5 Si te equivocas
- **Antes del merge:** corriges el archivo, `git add` + `git commit` (o `git commit --amend` si aún no hiciste push).
- **Después del merge:** **no** edites la migración. Creas `V2__correccion_xxx.sql` en una rama nueva.

---

## 4. Lo que deben hacer los demás (E07 y E08)

**Configuración de Spring Boot** (`application.properties`):
```properties
spring.datasource.url=jdbc:postgresql://localhost:5432/campusmarket
spring.datasource.username=campus
spring.datasource.password=
# Define SPRING_DATASOURCE_PASSWORD en el entorno antes de iniciar.

spring.jpa.hibernate.ddl-auto=validate
```
La aplicación usa el driver PostgreSQL y el historial externo de `scripts/deploy.sh`.

**Mapeo de columnas (para evitar errores de tipos):**
| Columna | Tipo en BD | Tipo Java sugerido |
|---|---|---|
| `usuarios.id`, `tokens.id`, `*_id` | `BIGINT` | `Long` |
| `sesiones.id` | `VARCHAR(64)` (SHA-256 hex minúsculas del token de la cookie) | `String` |
| `fecha_*` | `TIMESTAMPTZ` | `Instant` o `OffsetDateTime` |
| `estado`, `rol`, `tipo` | `VARCHAR` + CHECK | `enum` con `@Enumerated(EnumType.STRING)` |

**Reglas que el backend debe respetar:**
- Guardar el **correo en minúsculas** (`correo.trim().toLowerCase()`); si no, la BD rechaza el insert.
- Duplicado de correo: además de verificar antes, capturar `DataIntegrityViolationException` y responder **409**.
- Marcar un token como usado: `usado = true` **y** `fecha_uso = now()` juntos (la BD exige que vayan a la par).
- Revocar sesión: basta `revocada = true`; `fecha_revocacion` es opcional.
- `sesiones.id` = SHA-256 en **hex minúsculas** (64 caracteres) del token de la cookie. El token en claro solo vive en la cookie.
- Nombres de columna exactos (`CLAUDE.md`): la fecha de expiración es `fecha_vencimiento` en `sesiones` y `tokens`; mapear con `@Column(name = "fecha_vencimiento")`.
- Sesión válida = `NOT revocada AND fecha_vencimiento > now()`.

**Mensaje listo para avisar al equipo cuando se haga merge:**
> La migración V1 (usuarios, tokens, sesiones) ya está en `develop`. Para levantar la BD: `docker compose up -d`
> y `./scripts/reset.sh --seed`. Config en la guía `docs/GUIA_BD.md` sección 4. Ojo: `ddl-auto=validate`, correo
> en minúsculas, y el token se guarda como hash (las semillas asumen SHA-256 hex).

---

## 5. Optimización (nivel Sprint 1)

Índices creados en V1 y para qué sirven:
| Índice | Consulta que acelera |
|---|---|
| `uq_usuarios_correo` (UNIQUE) | login, registro, buscar por correo |
| `idx_tokens_usuario_tipo_creacion` | último token de un usuario (verificar / reenviar) |
| `idx_tokens_vigentes` (parcial) | tokens aún utilizables / limpieza |
| `idx_sesiones_usuario` | revocar o listar sesiones de un usuario |
| `idx_sesiones_activas` (parcial) | validación del middleware |

Cómo comprobar un índice en pgAdmin: Query Tool → escribe la consulta con `EXPLAIN ANALYZE` delante.
Con pocas filas (como las semillas) Postgres usa *Seq Scan* aunque exista el índice; **es normal**. Para ver el
índice en acción hay que probar con miles de filas.

---

## 6. Pendiente

- **Ubicación definitiva de los archivos en el repo:** falta la estructura de carpetas del equipo (monorepo,
  repos separados, carpeta del backend). Con esa estructura se ajustan las rutas de la sección 3.2.
- **Pruebas manuales en pgAdmin:** se agregan a esta guía una vez confirmadas.
- **Decisiones por confirmar:** hash del token (SHA-256), tabla única de tokens con `tipo`, nombre de la cookie (E08).

## 7. Actualizar desde V6

1. Confirma la rama de Neon y la base. Crea una rama de respaldo antes de migrar. Pausa las escrituras hasta actualizar los dos servicios.
2. Comprueba `SELECT to_regclass('public.schema_migrations');`. Si existe y contiene V1–V6, desde DataBase con `DATABASE_URL` de PostgreSQL y `ENVIRONMENT=prod`, usa `bash scripts/deploy.sh --check`. Para este paso utiliza la revisión V8. Deben quedar pendientes solo V7 y V8. Ejecuta `bash scripts/deploy.sh` y repite la comprobación.
3. Si V1–V6 se aplicaron manualmente, verifica que existen `productos.moderado` y `uq_ventas_producto`, y que las columnas nuevas todavía no existen. En el editor SQL ejecuta en un solo bloque `BEGIN;`, el contenido de V7, el de V8 y `COMMIT;`. Consulta el paso 3 de la sección 8 para pasar de una instalación manual a `deploy.sh`.
4. V7 deja la foto vacía. V8 asigna una unidad a cada venta anterior y una a cada producto salvo los vendidos, que reciben cero. Comprueba que la consulta siguiente devuelve cero filas y compara los recuentos de usuarios, productos, ventas y calificaciones con los anteriores.

```sql
SELECT id, estado, cantidad FROM productos
WHERE (estado = 'VENDIDO') <> (cantidad = 0)
   OR cantidad NOT BETWEEN 0 AND 999;
```

5. Arranca el backend con `ddl-auto=validate` y actualiza el frontend antes de reabrir las escrituras. En producción evita reset, semillas y registro manual de migraciones pendientes.
6. En pruebas, H2 usa `create-drop` a partir de las entidades. Las restricciones y la actualización de datos se comprueban por separado en PostgreSQL con las migraciones, `db/tests/smoke_test.sql`, `db/tests/pruebas_transaccionales_s3.sql` y la auditoría.

## 8. Actualizar desde V8 en Neon

V9 crea `reportes` con su historial de atención. V10 añade los campos de vigencia a `productos`. Todas las filas existentes reciben la hora de migración y comienzan sin aviso ni caducidad, incluso si fueron publicadas hace años. Las nuevas columnas tienen valores predeterminados o admiten nulos. El backend V8 puede seguir trabajando durante la actualización. El cambio de esquema puede bloquear escrituras brevemente. Antes de volver a V8 después de expirar artículos, revisa los caducados. Esa versión desconoce la marca y sus intentos de reactivarlos o moderarlos pueden violar las nuevas restricciones.

1. Crea una rama de respaldo en Neon. Verifica la rama de producción, base, usuario y host directo (pooling desactivado). Usa Git Bash, psql y una copia de esta revisión sin `DataBase/.env`. Desde la raíz ejecuta lo siguiente. La URI debe ser PostgreSQL con `sslmode=require`.

```bash
cd DataBase
read -rs -p 'URI directa de Neon: ' DATABASE_URL
echo
export DATABASE_URL ENVIRONMENT=prod
psql "$DATABASE_URL" -X -v ON_ERROR_STOP=1 -c "SELECT current_database(), current_user, to_regclass('public.schema_migrations'); SELECT count(*) AS productos_antes FROM productos;"
bash scripts/deploy.sh --check
```

2. **Comprueba el resultado antes de aplicar.** V1–V8 deben aparecer como APLICADA, y únicamente V9 y V10 como PENDIENTE (salida 2). Con MODIFICADA, FUERA_ORDEN, versiones inesperadas o historial ausente, detente. Si ya están las diez aplicadas, omite la aplicación.
3. Para una instalación V8 **manual sin historial**, contrasta primero el esquema completo con V1–V8. Verifica que falten V9 y V10. Solo si coincide, en una copia separada de la revisión V8 (`5d4f129`) sin .env y con esas mismas variables, ejecuta `bash DataBase/scripts/deploy.sh --registrar-existentes --confirmo` desde su raíz. Esto registra todos los archivos presentes en esa copia. Nunca lo hagas desde una copia que ya incluya V9 y V10 pendientes. Regresa al paso 1 con la revisión nueva.
4. Aplica los archivos pendientes. Cada migración se confirma en una transacción con su huella. El segundo control debe dar diez APLICADA y salida 0.

```bash
bash scripts/deploy.sh && bash scripts/deploy.sh --check
bash scripts/auditar.sh
psql "$DATABASE_URL" -X -v ON_ERROR_STOP=1 -c "SELECT count(*) AS productos, count(*) FILTER (WHERE caducado) AS caducados FROM productos; SELECT count(*) AS reportes FROM reportes;"
unset DATABASE_URL ENVIRONMENT
```

5. Comprueba que se mantienen los totales previos y que al migrar por primera vez hay cero caducados y cero reportes. Despliega el backend en Render con `ddl-auto=validate`, comprueba el catálogo y luego despliega el frontend en Vercel. En producción evita las semillas y los scripts de reinicio. Spring Boot no ejecuta las migraciones.

### Pruebas locales

En una base desechable y con SMTP local, ejecuta `bash scripts/deploy.sh --seed` y `bash scripts/smoke_test.sh --solo-bd`. S4 agrega otro vendedor calificado, reportes y dos publicaciones caducadas. La semilla S1 vacía los datos. La primera consulta de catálogo puede generar un correo para el balón que está próximo a vencer.

## 9. Actualizar desde V10 en Neon

V11 crea `listas_favoritos` y `favoritos`, sus índices y las referencias hacia usuarios y productos.
Conserva las tablas anteriores. La aplicación crea la predeterminada al primer uso.
La actualización se puede hacer mientras el backend V10 sigue atendiendo tráfico.
La creación de claves externas puede bloquear escrituras brevemente.

1. Haz una rama de respaldo de Neon. Confirma el proyecto, rama, base, usuario y host directo sin pooling. En una copia de esta revisión sin `DataBase/.env`, usa Bash y psql con la URI PostgreSQL directa y `sslmode=require`. Desde la raíz del repositorio ejecuta lo siguiente.

```bash
cd DataBase
read -rs -p 'URI directa de Neon: ' DATABASE_URL
echo
export DATABASE_URL ENVIRONMENT=prod
psql "$DATABASE_URL" -X -v ON_ERROR_STOP=1 -c "SELECT current_database(), current_user, to_regclass('public.schema_migrations'); SELECT count(*) FROM productos;"
bash scripts/deploy.sh --check
```

2. Si V1 a V10 aparecen como APLICADA y únicamente V11 aparece PENDIENTE, la salida esperada es 2. Si ya están aplicadas las once, omite la aplicación. Ante MODIFICADA, FUERA_ORDEN, otra migración pendiente o un historial ausente, detente y revisa la base con el responsable.
3. Aplica V11 y comprueba las once huellas. El último control debe devolver 0.

```bash
bash scripts/deploy.sh && bash scripts/deploy.sh --check
bash scripts/auditar.sh
psql "$DATABASE_URL" -X -v ON_ERROR_STOP=1 -c "SELECT count(*) FROM productos; SELECT count(*) FROM listas_favoritos; SELECT count(*) FROM favoritos;"
unset DATABASE_URL ENVIRONMENT
```

4. Antes del primer uso ambas tablas nuevas están vacías. Comprueba que el catálogo y la sesión siguen funcionando. Despliega el backend con `ddl-auto=validate`, prueba `GET /favoritos/listas` con sesión y despliega el frontend. No se requieren variables nuevas. Para volver a la versión anterior conserva las tablas, así se mantienen las listas del usuario.

En producción evita reset, semillas y registro manual de versiones. La sección 8 describe la actualización histórica con la revisión V10 (`4ca079f`). En pruebas, H2 genera las tablas desde las entidades con `create-drop`. Los índices parciales, las expresiones de PostgreSQL y las cascadas se comprueban con PostgreSQL 16 y `bash scripts/smoke_test.sh --solo-bd`.

## 10. Actualizar desde V11 en Neon

Crea un respaldo y verifica que estás en la base correcta. En `DataBase`, con la URI directa en `DATABASE_URL`, `ENVIRONMENT=prod` y sin un archivo .env que las sobrescriba, ejecuta `bash scripts/deploy.sh --check`. Si V1–V11 aparecen aplicadas y solo V12 está pendiente, ejecuta `bash scripts/deploy.sh && bash scripts/deploy.sh --check`. Deben figurar doce migraciones aplicadas. Si usas una base manual sin historial, comprueba primero que V11 ya está aplicada y ejecuta una sola vez el archivo V12 en el editor SQL de Neon.

V12 añade `productos.condicion` con valores NUEVO, USADO o NULL. Las publicaciones existentes quedan sin especificar. Despliega primero el backend y luego el frontend. El backend anterior sigue siendo compatible.
