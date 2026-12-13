# Demo de CampusMarket · entorno, datos y guion (S4-T08)

Guía para montar la demo y repetirla sin sorpresas. Se ensayó de punta a punta el 2026-12-13 sobre `Developers`
(`15d9bfe`) y pasaron los 16 pasos. La evidencia está en [`docs/evidencias/S4-T08`](../evidencias/S4-T08/README.md).

## 1. Qué se necesita

| Pieza | Versión usada en el ensayo |
|---|---|
| PostgreSQL | 16 |
| Java + Maven | Java 17 o superior (ensayo con 21), Maven 3.9 (`mvn spring-boot:run`) |
| Node.js | 22 (mínimo 20.19) |
| Navegador | Chrome o Chromium en el computador; cualquier navegador en el celular |

El computador y el celular deben estar en la **misma red wifi**.

## 2. Datos de la demo

Un solo comando deja la base como nueva y copia las fotos de los productos de las semillas:

```bash
# Desde la raíz del repositorio. BORRA el esquema de la base indicada.
DATABASE_URL=postgresql://postgres:<clave>@localhost:5432/CampusMarket- bash docs/demo/preparar-demo.sh
```

Hace tres cosas: aplica `V1`–`V6` y las semillas `S1`–`S3` (con `DataBase/scripts/reset.sh --seed`), copia
`docs/demo/fotos-semillas/seed-prod-*` a `backend/uploads/imagenes` (la carpeta de `app.imagenes.directorio` cuando el
backend arranca desde `backend/`) y comprueba que no falte ninguna foto. Si el backend usa otra carpeta, se indica con
`IMAGENES_DIR=/ruta`.

### Cuentas

| Rol en la demo | Correo | Contraseña | Qué tiene |
|---|---|---|---|
| Administrador | `admin@gmail.com` | `Admin123*` | Panel de moderación y gestión de categorías |
| Vendedora con historial | `activa1@gmail.com` (Ana) | `Campus123*` | Stewart (‑20 %), Casio con 2 interesados, 2 ventas |
| Comprador | `activa2@gmail.com` (Luis) | `Campus123*` | Interesado en el Stewart y la Casio; compró el Mouse (calificado) y el Teclado (sin calificar) |
| Segundo comprador | `interesado3@gmail.com` (Carlos) | `Campus123*` | Interesado en la Casio y el Balón |
| Cuenta sin verificar | `pendiente1@gmail.com` | `Campus123*` | Para mostrar el bloqueo de login; su código `111111` vence 30 min después de cargar las semillas |

Catálogo inicial: 4 productos disponibles con foto (Stewart, Casio, Balón y Lámpara), 2 retirados y 2 vendidos.

## 3. Entorno de la demo

### Backend

```bash
cd backend
mvn spring-boot:run
```

Usar `mvn spring-boot:run`, **no** `java -jar`: con el `.jar` el correo de recuperación no sale (hallazgo H-02, abierto
para backend). Toda propiedad de `application.properties` se puede cambiar con una variable de entorno, sin tocar el
archivo (Spring convierte `app.cors.origen` en `APP_CORS_ORIGEN`):

| Variable | Valor en el repositorio | Para qué |
|---|---|---|
| `SPRING_DATASOURCE_URL` / `_USERNAME` / `_PASSWORD` | `jdbc:postgresql://localhost:5432/CampusMarket-` · `postgres` | Base de la demo |
| `SPRING_MAIL_PASSWORD` | (la del archivo) | Contraseña de aplicación de Gmail. Debe venir de aquí y no del archivo (H-08) |
| `APP_CORS_ORIGEN` | `http://localhost:5173` | Solo hace falta si **no** se usa `npm run demo` |
| `APP_COOKIE_SECURE` | `false` | `true` solo si la demo se sirve por HTTPS |
| `APP_COOKIE_SAMESITE` | `Lax` | Con `npm run demo` todo es del mismo sitio y `Lax` funciona |
| `APP_IMAGENES_DIRECTORIO` | `uploads/imagenes` | Si se cambia, pasar la misma ruta en `IMAGENES_DIR` al preparar los datos |

### Frontend

```bash
cd frontend
npm install      # la primera vez
npm run demo     # Vite en modo demo, escuchando en la red local
```

Vite muestra dos direcciones: `Local` (para el computador) y `Network` (por ejemplo `http://192.168.1.20:5173`, para el
celular).

**Por qué `npm run demo` y no `npm run dev`.** Con `npm run dev` el navegador llama directo a `http://localhost:8080`.
En el celular eso no funciona: allí `localhost` es el propio teléfono, y si se apunta a la IP del computador el backend
rechaza el origen con `403 Invalid CORS request`, porque solo acepta `http://localhost:5173`. En el ensayo el login desde
la IP quedó en "Sin conexión" (captura `00-celular-ANTES-…`).

`npm run demo` usa `frontend/.env.demo`: `VITE_API_URL=/api`. El navegador solo habla con el origen del frontend y Vite
reenvía `/api/...` al backend (`VITE_PROXY_API`, por defecto `http://localhost:8080`) quitando el prefijo y la cabecera
`Origin`. Resultado:

- no hace falta tocar CORS del backend, se abra desde donde se abra;
- la cookie `CM_SESION` (HttpOnly, `SameSite=Lax`) queda en el mismo origen que la página;
- las fotos se piden por `/api/imagenes/...` y cargan también en el celular.

Para servir la versión compilada: `npm run build:demo` y luego `npm run preview:demo` (mismo reenvío).

## 4. Guion de la demo (orden, cuenta y resultado esperado)

| # | Equipo | Cuenta | Acción | Resultado esperado |
|---|---|---|---|---|
| 1 | Celular | Luis | Abrir `http://<IP>:5173`, iniciar sesión | Catálogo con 4 productos y sus fotos |
| 2 | Computador | nueva | Registrarse con un `@gmail.com` real | "Registro exitoso" y llega el código al correo |
| 3 | Computador | nueva | Escribir el código | Cuenta verificada |
| 4 | Computador | nueva | Iniciar sesión | Catálogo con su nombre en la cabecera |
| 5 | Computador | nueva | Mi Perfil → WhatsApp público | Se ve en la "Vista pública del vendedor" |
| 6 | Computador | nueva | Publicar con foto (ej. audífonos, 120.000) | "Producto publicado" y aparece en el catálogo con su foto |
| 7 | Computador | nueva | Panel Vendedor → 20 % | Precio final 96.000, base 120.000 |
| 8 | Celular | Luis | Buscar el producto (Enter) y abrir el detalle | 96.000 tachando 120.000 y el WhatsApp público |
| 9 | Celular | Luis | "Estoy interesado" | Botón "Ya mostraste interés" |
| 10 | Computador | nueva | Abrir su producto → Interesados → "Marcar como vendido" | Venta confirmada |
| 11 | Celular | Luis | Volver al detalle y calificar 5 estrellas | "Gracias por tu calificación" |
| 12 | Computador | admin | Moderación → desactivar la Lámpara con motivo | Estado Inactivo (moderado) |
| 13 | Celular | Carlos | Catálogo | La Lámpara ya no aparece |
| 14 | Celular | nueva | "¿Olvidaste tu contraseña?" → código del correo → clave nueva | Entra con la clave nueva |

El mismo guion está automatizado en `frontend/tests/regresion/ensayo-demo-s4t08.cjs` (ver la evidencia para repetirlo).

## 5. Plan B

- **Falla la red wifi o el celular no abre la IP:** hacer los pasos del celular en el computador con las herramientas
  de desarrollo en modo celular (390 px). Revisar que el firewall del computador permita el puerto 5173.
- **No llega el correo (Gmail bloquea la contraseña de aplicación):** usar las cuentas ya activas de la tabla y saltar
  los pasos 2–3 y 14. Para mostrar la verificación, `pendiente1@gmail.com` con `111111` justo después de preparar los
  datos.
- **Algo se rompe a mitad:** `bash docs/demo/preparar-demo.sh` deja todo como al principio en segundos.
- **Respaldo visual:** las capturas del ensayo en `docs/evidencias/S4-T08` cubren cada paso en escritorio y celular.
