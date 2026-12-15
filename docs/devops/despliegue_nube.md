# Desplegar CampusMarket en la nube

Usa la misma revisión del repositorio para ambos servicios. Los comandos de Git Bash parten de la raíz del repositorio. Las credenciales van en los paneles de los proveedores o en variables de sesión. Todo lo que empiece por `VITE_` será visible para el navegador.

**Antes de publicar**, cambia la contraseña de PostgreSQL que se usaba en local y revoca la contraseña de aplicación antigua de Gmail. Ambas estuvieron en el historial público de Git. Si sigues usando SMTP local, genera una contraseña de aplicación nueva. Actualiza también las configuraciones locales del equipo.

## 1. Neon · PostgreSQL

1. En [Neon](https://console.neon.tech/) crea el proyecto `campusmarket` en el plan gratuito, región **AWS US East 1 (N. Virginia)**. Selecciona la rama `production` y la base predeterminada, normalmente `neondb`.
2. Pulsa **Connect**, selecciona el rol propietario y desactiva **Connection pooling**. Comprueba que el host sea directo, sin `-pooler`.
3. Conserva por separado host, base, usuario y contraseña. Para los scripts usa la URI con la forma `postgresql://USUARIO:CLAVE@HOST/DB?sslmode=require`. Copia los valores codificados de la URI de Neon, especialmente si la contraseña tiene caracteres reservados. Deja solo `sslmode=require` en la consulta.
4. Para Render usa `jdbc:postgresql://HOST/DB?sslmode=require`. Sustituye HOST y DB. El usuario y la contraseña original, sin codificación de URL, van en dos variables independientes. Omite `channel_binding`.

### Aplicar V1 a V10 y cargar la demostración

Para una base existente en V8, sigue [la secuencia de actualización en Neon](../../DataBase/docs/GUIA_BD.md#8-actualizar-desde-v8-en-neon). Comprueba el historial antes de aplicar V9 y V10. Despliega Render antes de Vercel.

Si la base ya contiene datos de V6, sigue [la guía de actualización](../../DataBase/docs/GUIA_BD.md#7-actualizar-desde-v6) antes de desplegar. Omite las semillas en producción.

En Windows instala las herramientas de consola de PostgreSQL y comprueba `psql --version`. Si falta el comando, añade al PATH la carpeta `bin` de tu instalación y abre otra terminal. Usa una copia limpia del proyecto sin `DataBase/.env` local porque `lib.sh` lo carga al iniciar. Una URI completa basta para los scripts de migración y respaldo.

En Git Bash pega la URI cuando se solicite. El texto queda oculto. Verifica la base y el usuario antes de seguir.

```bash
cd DataBase
read -rs -p 'URI directa de Neon: ' DATABASE_URL
echo
export DATABASE_URL
export ENVIRONMENT=prod
psql "$DATABASE_URL" -X -v ON_ERROR_STOP=1 -c 'SELECT current_database(), current_user;'
```

Si coinciden con la rama y el rol elegidos, ejecuta lo siguiente.

```bash
bash scripts/deploy.sh && bash scripts/deploy.sh --check
```

Deben aparecer V1 a V10 como APLICADA. Cada archivo y su huella quedan registrados en `schema_migrations`. En despliegues posteriores repite el comando para aplicar solo lo pendiente. Si aparece MODIFICADA, recupera la versión original de la migración antes de continuar.

Para la sustentación, carga el conjunto de demostración solo en una base destinada a esa actividad. La opción `--seed` de `deploy.sh` corresponde a las semillas de desarrollo. Usa el archivo específico de demo y comprueba las 13 imágenes.

```bash
psql "$DATABASE_URL" -X -v ON_ERROR_STOP=1 -f scripts/seed_demo.sql
psql "$DATABASE_URL" -X -c "SELECT nombre_archivo FROM imagenes WHERE nombre_archivo LIKE 'demo-%.png' ORDER BY 1;"
unset DATABASE_URL ENVIRONMENT
cd ..
```

Si ya configuraste `DATABASE_URL` en el entorno de PowerShell 5.1 y tienes Git Bash en el PATH, desde la raíz puedes ejecutar cada paso por separado. Continúa únicamente si `$LASTEXITCODE` vale 0 después de cada comando.

```powershell
$env:ENVIRONMENT = 'prod'
psql $env:DATABASE_URL -X -c 'SELECT current_database(), current_user;'
bash DataBase/scripts/deploy.sh
bash DataBase/scripts/deploy.sh --check
psql $env:DATABASE_URL -X -v ON_ERROR_STOP=1 -f DataBase/scripts/seed_demo.sql
Remove-Item Env:DATABASE_URL, Env:ENVIRONMENT
```

**Nunca ejecutes `reset.sh` ni `deploy_local.sh --desde-cero` contra Neon.** Borran el esquema.

### Alternativa sin psql

En **SQL Editor** verifica rama y base. En una base vacía, abre los archivos de `DataBase/db/migration` en orden V1, V2, V3, V4, V5, V6, V7, V8, V9 y V10. Copia un archivo completo por ejecución y detente ante cualquier error. Para la demo pega después `DataBase/scripts/seed_demo.sql`, omitiendo la línea `\set ON_ERROR_STOP on`, exclusiva de psql. Conserva `BEGIN` y `COMMIT` de la semilla.

El editor deja las migraciones sin registrar en `schema_migrations`. Antes de pasar a los scripts, verifica que las diez migraciones aplicadas coincidan exactamente con los archivos de esa revisión. Con psql disponible y la URI configurada, ejecuta desde `DataBase` una sola vez `bash scripts/deploy.sh --registrar-existentes --confirmo` y luego `bash scripts/deploy.sh --check`. Registrar solo guarda las huellas. Evita registrar archivos que todavía falten por aplicar.

### Respaldos

Desde `DataBase`, con la URI exportada, ejecuta `bash scripts/backup_bd.sh`. Compara `pg_dump --version` con `psql "$DATABASE_URL" -c 'SHOW server_version;'`. Si la versión principal de pg_dump es anterior a la del servidor, el volcado puede fallar. Instala un cliente de la misma versión o posterior, o usa las opciones de recuperación disponibles en tu plan de Neon. El respaldo de la base conserva las URL de Cloudinary. Las fotos remotas se respaldan desde ese proveedor. Para restauración consulta la [guía de respaldos](despliegue_y_backup.md).

## 2. Brevo · Correo transaccional

1. En [Brevo](https://app.brevo.com/) comprueba que el remitente `campusmarket84@gmail.com` siga verificado. Si eliges otro, verifícalo y actualiza la variable de remitente en Render.
2. En **SMTP y API → Claves API**, genera una clave API y guárdala en el gestor de credenciales. Render Free bloquea SMTP en los puertos 25, 465 y 587. El backend usará HTTPS cuando tenga la clave de Brevo.
3. Si Brevo rechaza el envío transaccional porque la cuenta está pendiente, solicita su activación a soporte. Con Gmail es normal que la dirección visible pase a un dominio `brevosend.com`.

Para desarrollar en local puedes dejar la clave de Brevo vacía y configurar SMTP con `SPRING_MAIL_USERNAME` y `SPRING_MAIL_PASSWORD`.

## 3. Cloudinary · Imágenes persistentes

Crea una cuenta gratuita en [Cloudinary](https://console.cloudinary.com/). En **API Keys** copia la URL de configuración completa con la forma `cloudinary://API_KEY:API_SECRET@CLOUD_NAME`. Guárdala solo en Render. El backend firma las subidas y eliminaciones de la carpeta `campusmarket`.

El disco del servicio gratuito es efímero. Configura Cloudinary antes de permitir publicaciones. Las fotos demo `demo-01.png` a `demo-13.png` se incluyen en cada imagen Docker. En local, dejar `CLOUDINARY_URL` vacía activa el almacenamiento en disco.

## 4. Render · API

En [Render](https://dashboard.render.com/) elige **New → Web Service**, conecta GitHub y selecciona la rama que contenga estos cambios. Usa **Docker**, región **Virginia** y plan **Free**.

| Ajuste | Valor |
|---|---|
| Root Directory | Vacío |
| Dockerfile Path | `./backend/Dockerfile` |
| Docker Build Context Directory | `.` |

El contexto debe incluir tanto `backend` como `DataBase/demo/imagenes`. En **Environment** agrega las variables de esta tabla, reemplazando los marcadores. Usa el dominio previsto de Vercel y corrígelo en el paso 6.

| Variable | Valor |
|---|---|
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://HOST/DB?sslmode=require` |
| `SPRING_DATASOURCE_USERNAME` | Rol de Neon |
| `SPRING_DATASOURCE_PASSWORD` | Contraseña de ese rol |
| `CAMPUSMARKET_BREVO_API_KEY` | Clave API de Brevo |
| `CAMPUSMARKET_CORREO_REMITENTE` | `campusmarket84@gmail.com` |
| `CAMPUSMARKET_CORREO_DOMINIO` | `gmail.com` por defecto |
| `CLOUDINARY_URL` | URL privada completa del paso 3 |
| `APP_CORS_ORIGEN` | `https://TU-APP.vercel.app` exacto, sin barra final |
| `APP_COOKIE_SECURE` | `true` |
| `APP_COOKIE_SAMESITE` | `Lax` |
| `SERVER_FORWARD_HEADERS_STRATEGY` | Opcional. Deja `none` salvo que el proxy de confianza sustituya las cabeceras de origen. Confiar en un `X-Forwarded-For` enviado por el cliente permitiría falsificar la IP usada por el limitador de intentos. |

Render asigna `PORT` automáticamente. Guarda, despliega y espera a que el servicio esté activo. Abre `https://TU-BACKEND.onrender.com/categorias` y comprueba que obtienes JSON. Conserva el dominio real del servicio.

## 5. Vercel · Frontend

1. Verifica que la primera regla de `frontend/vercel.json` reenvíe `/api/:path*` a `https://campusmarket-orn6.onrender.com/:path*`. Si cambias de servicio, actualiza el dominio. Mantén esta regla antes del fallback de Vue.
2. En [Vercel](https://vercel.com/new) importa el repositorio. Selecciona **Root Directory** `frontend` y **Framework Preset** Vite. Usa `npm run build` y la salida `dist`.
3. En **Environment Variables** define `VITE_API_URL=/api` y `VITE_API_TIEMPO_MAXIMO_MS=60000`. Deja `VITE_API_SIMULADA` y `VITE_ADMIN_SIMULADO` sin definir o en `false`. Puedes consultar `frontend/.env.production.example`.
4. Pulsa **Deploy** y copia el origen HTTPS de producción. Cada cambio en variables de Vite requiere volver a compilar y desplegar.

## 6. Cierre de la configuración

Vuelve a Render, ajusta `APP_CORS_ORIGEN` al origen real de Vercel y guarda los cambios. Si también usas una vista previa, añade su origen exacto separado por coma, sin comodines. El navegador envía `Origin` a través del rewrite y Spring lo valida.

En el modo predeterminado el navegador llama a `/api` en Vercel y la regla reenvía cada petición a Render. La cookie `CM_SESION` queda en el dominio de Vercel con `Secure` y `SameSite=Lax`. Las respuestas personales de la API deben quedar fuera de la caché compartida.

**Alternativa entre sitios.** Si el proxy falla por tamaño o tiempo, configura en Vercel `VITE_API_URL=https://TU-BACKEND.onrender.com`, sin `/api` ni barra final. En Render usa `APP_COOKIE_SAMESITE=None`, `APP_COOKIE_SECURE=true` y el mismo origen exacto de Vercel en CORS. Despliega los dos servicios, inicia sesión de nuevo y prueba la recarga. Algunos navegadores bloquean las cookies de terceros en este modo.

## 7. Pruebas de producción

Render Free se duerme tras unos 15 minutos de inactividad. El arranque puede tardar un minuto. Neon suspende el cómputo a los 5 minutos y la primera consulta puede tardar varios segundos. La documentación de Vercel indica límites de proxy de 30 o 120 segundos según el caso. Abre el sitio unos minutos antes de la sustentación y comprueba el catálogo.

- [ ] Abre `https://TU-APP.vercel.app/api/categorias`. Debe devolver JSON y no el HTML del frontend. En PowerShell 5.1 puedes usar `Invoke-RestMethod https://TU-APP.vercel.app/api/categorias`.
- [ ] Registra una cuenta con correo real, recibe el código y verifica la cuenta. Solicita también la recuperación de contraseña.
- [ ] Inicia sesión, recarga una ruta de detalle y comprueba que la sesión continúa activa. Revisa que el navegador conserve `CM_SESION`.
- [ ] Publica por el rewrite con una foto de 4 a 5 MB. Si el proxy rechaza el tamaño, prueba el modo entre sitios.
- [ ] Comprueba que la URL de la imagen sea de Cloudinary, reinicia el servicio de Render y confirma que la foto sigue visible.
- [ ] Comprueba que se vean las fotos demo y que `/api/imagenes/demo-01.png` responda como imagen.

**Al terminar la sustentación**, desactiva todas las cuentas demo o cambia sus claves antes de mantener abierta la URL. Las credenciales de `demo.admin@gmail.com`, vendedor, comprador y tercero son públicas en la semilla. Restringe el acceso durante las pruebas mientras sigan activas con esas claves.

## 8. Caducidad en Render

| Propiedad de Spring | Valor predeterminado |
|---|---|
| campusmarket.caducidad.habilitada | true |
| campusmarket.caducidad.dias | 60 |
| campusmarket.caducidad.aviso-dias | 7 |
| campusmarket.frontend.url | app.cors.origen, primer origen si hay varios |

No se requieren variables nuevas. Coloca el origen de producción primero para que el correo enlace a `/panel-vendedor/{id}`. El aviso usa el transporte configurado para verificación, con HTML y alternativa de texto.

El plazo comienza al crear, editar por PUT, aplicar o retirar un descuento, reactivar o renovar. El interés de un comprador y las ventas parciales conservan la fecha. Editar o cambiar un descuento reinicia el reloj pero mantiene el estado de una publicación inactiva. Para volver al catálogo debe renovarse o reactivarse. La moderación prevalece. La caducidad conserva las unidades y solo retira artículos disponibles.

La revisión automática se ejecuta cada hora. Cuando Render Free duerme, se interrumpe el temporizador. La primera consulta del catálogo o de publicaciones propias desencadena la revisión, como máximo una vez cada cinco minutos por instancia. La retirada se hace en línea y los avisos se envían en segundo plano en lotes de hasta 50. Un fallo deja el aviso pendiente. Si Render duerme durante toda la ventana de aviso, el artículo caduca al despertar sin correo anticipado.

Con sesión ADMIN, `POST /admin/productos/caducidad/ejecutar` ejecuta ambas operaciones y devuelve los totales. Tiene efectos reales incluso cuando se desactivan las tareas automáticas. Un lote en curso devuelve 409. El guardia es local a la instancia. El correo y la actualización del indicador de envío no forman una transacción distribuida. Un reinicio después de entregar un mensaje podría hacer que se repita.
