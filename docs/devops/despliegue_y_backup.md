# Despliegue, respaldo y restauración — CampusMarket (S4-T14)

Responsable: E09 (BD / DevOps). Todos los comandos se ejecutan desde la carpeta **`DataBase/`** en Git Bash (Windows) o terminal (Linux/Mac).

**Listo cuando:** cualquier compañero puede desplegar desde cero, cargar `seed_demo.sql`, respaldar/restaurar la BD y correr el smoke test sin errores siguiendo esta guía.

## 0. Requisitos (una sola vez)

| Herramienta | Versión | Para qué |
|---|---|---|
| PostgreSQL (o Docker) | 16 | La base. Con Docker: `docker compose up -d` |
| `psql`, `pg_dump`, `pg_restore` en el PATH | 16 | Migraciones y respaldos. Windows: `C:\Program Files\PostgreSQL\16\bin` |
| Java | 17+ | Backend (Spring Boot, usa `backend/mvnw`) |
| Node | 20.19+ | Frontend (Vite) |
| `curl`, `tar`, `sha256sum` | — | Vienen con Git Bash |

### Variables de entorno
```bash
cp .env.example .env     # abre .env y completa DB_NAME, DB_USER, DB_PASSWORD
```
| Variable | Requerida | Qué es | Por defecto |
|---|---|---|---|
| `DB_NAME` | sí | Nombre de la base | — |
| `DB_USER` | sí | Usuario de PostgreSQL | — |
| `DB_PASSWORD` | sí | Clave (nunca va al repositorio) | — |
| `DB_HOST` / `DB_PORT` | no | Servidor y puerto | `localhost` / `5432` |
| `ENVIRONMENT` | no | `dev` o `prod` | `dev` |
| `BACKUP_DIR` / `BACKUP_RETENTION` | no | Carpeta de respaldos / cuántos conservar | `DataBase/backups` / `7` |
| `IMAGENES_DIR` | no | Carpeta de imágenes que sube el backend | `backend/uploads/imagenes` |
| `BACKEND_PORT` / `FRONTEND_PORT` | no | Puertos | `8080` / `5173` |
| `MAIL_USERNAME` / `MAIL_PASSWORD` | no | SMTP local. Define ambos para enviar correos por Gmail | — |

Si falta una requerida, **todos los scripts se detienen** y dicen cuál falta. `.env` está en `.gitignore`: no lo subas.
`deploy_local.sh` le pasa al backend esos valores como `SPRING_DATASOURCE_URL/USERNAME/PASSWORD`, que tienen prioridad sobre `application.properties`; así la base del backend y la de los scripts es siempre la misma.

> Si usas tu PostgreSQL de siempre (usuario `postgres`, base `CampusMarket-`), pon exactamente eso en `.env`.

## 1. Despliegue desde cero

```bash
docker compose up -d                                  # si usas Docker (lee .env)
./scripts/deploy_local.sh --desde-cero --demo         # pide escribir el nombre de la base para confirmar
```
Hace, en orden: (1) valida variables, herramientas y conexión → (2) recrea la base y aplica V1…V6 → (3) carga `seed_demo.sql` y copia sus imágenes → (4) levanta el backend y espera a que responda → (5) levanta el frontend → (6) corre el smoke test.
La primera vez Maven descarga dependencias y puede tardar varios minutos. Al terminar: frontend en <http://localhost:5173>, backend en <http://localhost:8080>.

| Quiero… | Comando |
|---|---|
| Solo migrar lo pendiente y levantar (sin borrar nada) | `./scripts/deploy_local.sh` |
| Solo la base (sin backend/frontend) | `./scripts/deploy_local.sh --solo-bd` |
| Ver / detener lo levantado | `./scripts/deploy_local.sh --estado` / `--parar` |
| Ver logs | `DataBase/.run/backend.log`, `frontend.log` |

**Importante:** el backend usa `ddl-auto=validate`; las migraciones (hasta **V6**) deben estar aplicadas *antes* de arrancarlo. `deploy_local.sh` ya lo garantiza. Si arrancas el backend desde el IDE, corre antes `./scripts/deploy.sh`.
Si el puerto 8080 o 5173 está ocupado (un backend abierto en el IDE, por ejemplo), el script se detiene y lo avisa: ciérralo primero.

### Migraciones (`deploy.sh`)
`./scripts/deploy.sh` aplica en orden las `db/migration/V<n>__*.sql` que falten, cada una en **una sola transacción** (si falla, se revierte y no se registra). Lo aplicado queda en la tabla `schema_migrations` con su huella. Se **niega** si una migración ya aplicada fue modificada (`MODIFICADA`), si aparece una versión menor a la última aplicada (`FUERA_ORDEN`), o si hay nombres/versiones inválidos. `--check` solo informa. **Nunca edites una migración ya mergeada: crea `V<n+1>`.**
Si tu base se creó antes de existir este registro: `./scripts/deploy.sh --registrar-existentes --confirmo`.

## 2. Dataset de demostración (`scripts/seed_demo.sql`)

Se carga con `--demo` (o a mano: `psql` sobre `scripts/seed_demo.sql`). Es re-ejecutable, no borra nada y es independiente de `db/seeds/S1..S3`.

| Cuenta | Clave | Papel |
|---|---|---|
| `demo.admin@gmail.com` | `Admin123*` | ADMIN activa |
| `demo.vendedor@gmail.com` | `Campus123*` | Vendedor |
| `demo.comprador@gmail.com` | `Campus123*` | Comprador |
| `demo.tercero@gmail.com` | `Campus123*` | Tercero |
| `demo.pendiente@gmail.com` | `Campus123*` | PENDIENTE (código de verificación `123456`, vigente 15 min desde la carga) |

Contenido: 10 productos DISPONIBLE (4 con descuento: Cálculo 20 %, Audífonos 15 %, Escritorio 10 %, Bicicleta 25 %), contactos públicos y privados, 1 producto con interés (Calculadora Casio: comprador y tercero), 1 VENDIDO listo para calificar (Teclado Redragon), 1 VENDIDO ya calificado (Mouse Logitech), 1 producto inapropiado para moderar en vivo (“Exámenes resueltos del parcial final”), categorías activas e inactivas y 13 imágenes (`DataBase/demo/imagenes/`, se copian a la carpeta de imágenes del backend).
> El listado exacto debe acordarse con E03 (S4-T02) y E06 (S4-T08); si cambia, se ajusta `seed_demo.sql` y `db/tests/con_demo/seed_demo_verificacion.sql`.
> Solo desarrollo: con `ENVIRONMENT=prod` no se carga.

## 3. Respaldo (base + imágenes)

```bash
./scripts/backup_bd.sh
```
Crea en `backups/` (todos con el mismo sello `<base>_<fecha>_<hora>`):
`.dump` (base, formato custom de `pg_dump`) · `.dump.sha256` · `.conteos.txt` (filas por tabla, restricciones e índices) · `.imagenes.tar.gz` y `.imagenes.manifest` (la carpeta de imágenes y el SHA-256 de cada archivo).
Conserva los últimos `BACKUP_RETENTION` (7) y borra los más viejos. **La base solo guarda los nombres de las imágenes: por eso se respaldan también los archivos.**
Los respaldos contienen correos y hashes de contraseña: no van a Git (`.gitignore`), el `.dump` queda con permisos 600; guarda una copia fuera de tu computador.

Programarlo (opcional) — Linux/Mac: `0 2 * * * cd /ruta/DataBase && ./scripts/backup_bd.sh >> backups/backup.log 2>&1`. Windows: Programador de tareas ejecutando `bash -lc "cd /c/ruta/DataBase && ./scripts/backup_bd.sh"`.

## 4. Probar que el respaldo sirve (sin tocar nada)

```bash
./scripts/restore_test.sh                       # el más reciente
./scripts/restore_test.sh backups/<archivo>.dump
```
Verifica las huellas, restaura en una **base temporal**, compara filas/restricciones/índices con lo guardado al respaldar, comprueba que `schema_migrations` está al día, descomprime las imágenes en una carpeta temporal y verifica cada archivo; después borra todo lo temporal. Debe terminar con `PRUEBA DE RESTAURACIÓN SUPERADA`. Requiere que el usuario pueda crear bases (`ALTER ROLE <usuario> CREATEDB;`).

## 5. Restaurar de verdad (recuperación)

⚠ Reemplaza el contenido de la base configurada en `.env`.
1. Detén el backend: `./scripts/deploy_local.sh --parar`
2. (Recomendado) respalda el estado actual: `./scripts/backup_bd.sh`
3. Restaura:
   ```bash
   ./scripts/restore_bd.sh backups/<archivo>.dump --confirmo
   # en producción además:  CONFIRMAR_BASE=<nombre de la base> ENVIRONMENT=prod ./scripts/restore_bd.sh backups/<archivo>.dump --confirmo
   ```
   Se niega si falta el `.sha256`, si alguna huella no coincide (base o imágenes), si falta `--confirmo` o, en prod, `CONFIRMAR_BASE`. Al terminar compara el contenido de la base con el respaldo y verifica cada imagen. Las imágenes actuales **no se borran**: se renombran a `<carpeta>.previo_<fecha>` por si hay que volver atrás (bórralas tú cuando estés seguro).
4. Verifica: `./scripts/smoke_test.sh --solo-bd`
5. Levanta de nuevo: `./scripts/deploy_local.sh`

### Prueba del ciclo completo (evidencia)
Backup → alterar/borrar datos → restaurar → verificar, ejecutado con el dataset demo (13 imágenes):
borrado de ventas, calificaciones e intereses; precios cambiados a 1 y títulos alterados; imágenes borradas y una corrupta; un usuario eliminado → `restore_bd.sh` → la huella de datos (`pg_dump --data-only`, ordenada) y las 13 imágenes quedaron **idénticas** a las del momento del respaldo. También se comprobó que un `.dump` alterado, un `.tar.gz` de imágenes alterado y un respaldo sin `.sha256` son rechazados sin tocar nada. Pueden repetirlo con los pasos 3, 4 y 5.

## 6. Smoke test

```bash
./scripts/smoke_test.sh                 # BD + endpoints (el backend debe estar levantado)
./scripts/smoke_test.sh --solo-bd       # sin backend
./scripts/smoke_test.sh --con-demo      # y verifica que el dataset demo está completo
```
No destruye nada (pruebas en transacciones con ROLLBACK): sirve también en producción. Comprueba: (1) la BD responde, (2) migraciones al día, (3) existen las 12 tablas del sistema y la moderación de V6, (4) pruebas SQL de `db/tests/` (cada flujo nuevo se suma dejando un `.sql` en `db/tests/flujos/`), (5) auditoría de integridad con 0 ERROR, (6) endpoints:

| Petición | Esperado |
|---|---|
| `GET /categorias` | 200 |
| `GET /productos` | 200 con `contenido`, `pagina`, `totalPaginas` |
| `GET /productos/{id}` (un producto sembrado) | 200 |
| `POST /auth/login` (cuenta demo) | 200 y cookie `CM_SESION` con `HttpOnly` |
| `GET /admin/productos` sin sesión | 401 |
| `GET /admin/productos` como estudiante | 403 |
| `GET /admin/productos` como ADMIN | 200 |

`--completo` (solo local) además borra la base, carga semillas S1–S3 y el demo y lo verifica todo. Si el backend usa otro puerto: `API_URL=http://localhost:9090 ./scripts/smoke_test.sh`.

> **Nota sobre la moderación:** el esquema actual (V6) guarda la moderación como columnas de `productos` (`moderado`, `motivo_moderacion`); **no existe una tabla `moderaciones`**. El smoke test comprueba esas columnas. Si se decide crear la tabla, se agrega a la lista del paso 3.

## 7. Problemas frecuentes

| Mensaje / síntoma | Causa y solución |
|---|---|
| `faltan variables de entorno requeridas` | No existe `DataBase/.env` o está incompleto: `cp .env.example .env` y complétalo |
| `No se encontró 'psql'` | Agrega la carpeta `bin` de PostgreSQL al PATH |
| `No se pudo conectar a PostgreSQL` | La base no está levantada (`docker compose up -d`) o `DB_HOST/DB_PORT/DB_USER/DB_PASSWORD` están mal |
| `MODIFICADA V<n>` | Alguien editó una migración ya aplicada. Revierte el cambio y crea `V<n+1>` |
| `FUERA_ORDEN` | Migración con versión menor a la última aplicada: renómbrala con el siguiente número |
| Backend: `Schema-validation: missing table/column` | Faltan migraciones (¿V6?): `./scripts/deploy.sh` |
| `El puerto 8080/5173 ya está ocupado` | Cierra el backend/frontend abierto en el IDE u otra terminal |
| `La huella SHA-256 NO coincide` | Respaldo dañado/modificado: usa otro |
| `No se pudo crear la base temporal` | Falta `CREATEDB` para el usuario |
| `bad interpreter` / `\r` | Finales de línea de Windows: `.gitattributes` fuerza LF en `*.sh`/`*.sql`; si pasa: `sed -i 's/\r$//' scripts/*.sh` |
| Las fotos no se ven en el demo | Falta copiar `demo/imagenes/` a la carpeta de imágenes del backend: usa `--demo` o revisa `IMAGENES_DIR` |

## 8. Pendientes que no son de BD (avisar a los dueños)

1. **Credenciales del backend.** Las contraseñas de PostgreSQL y Gmail ya se retiraron de `application.properties`. Rota ambas porque las versiones anteriores siguen en el historial público. Para uso local, `deploy_local.sh` toma `DB_*`, `MAIL_USERNAME` y `MAIL_PASSWORD` de tu entorno o de `DataBase/.env`. Si arrancas desde IntelliJ, abre **Run → Edit Configurations → Environment variables** y define `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME` y `SPRING_DATASOURCE_PASSWORD` antes de iniciar. Para SMTP añade `SPRING_MAIL_USERNAME` y `SPRING_MAIL_PASSWORD`. Guarda la configuración solo en tu equipo. Para Brevo y Neon sigue la [guía de nube](despliegue_nube.md).
2. El backend no usa Flyway (no está en `pom.xml`): las migraciones se aplican solo con `deploy.sh`/`deploy_local.sh`.
