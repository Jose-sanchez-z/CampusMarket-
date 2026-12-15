# CampusMarket — Frontend

Vue 3 + Vite + Vue Router. Corre en `http://localhost:5173` y consume la API de Spring Boot en `http://localhost:8080`.

## Requisitos

- Node.js 20.19 o superior (recomendado: LTS 22).
- npm (viene con Node).

## Cómo ejecutarlo

```bash
cd frontend
npm install       # solo la primera vez
npm run dev       # abre http://localhost:5173
```

Otros comandos:

| Comando | Qué hace |
|---|---|
| `npm test` | Ejecuta las pruebas de validaciones del registro |
| `npm run build` | Genera la versión de producción en `dist/` |
| `npm run preview` | Sirve localmente la versión compilada |

## Variables de entorno (`.env`)

| Variable | Valor por defecto | Para qué sirve |
|---|---|---|
| `VITE_API_URL` | `http://localhost:8080` | URL base de la API. En Vercel usa `/api` y configura el destino de `vercel.json` |
| `VITE_API_TIEMPO_MAXIMO_MS` | `15000` | Tiempo máximo por petición. En Render Free usa `60000` |
| `VITE_ADMIN_SIMULADO` | `false` | Simula la moderación. En producción deja ambos modos simulados desactivados |
| `VITE_DOMINIO_INSTITUCIONAL` | *(vacío)* | Vacío = acepta cualquier correo válido (Gmail, Hotmail…). Si se pone un dominio, solo acepta ese |
| `VITE_PASSWORD_MIN` | `8` | Longitud mínima de la contraseña |
| `VITE_API_SIMULADA` | `false` | `true` para probar las pantallas sin backend |
| `VITE_TOKEN_MINUTOS` | `15` | Vigencia del código de verificación (igual al backend) |
| `VITE_REENVIO_SEGUNDOS` | `60` | Segundos que se bloquea "Reenviar código" tras usarlo |

Para valores personales crea un `.env.local` (no se sube a git).

**Modo demo (S4-T08):** `npm run demo` carga además `.env.demo` (`VITE_API_URL=/api`, `VITE_PROXY_API=http://localhost:8080`).
El navegador llama a `/api/...` en el mismo origen y Vite lo reenvía al backend, así la app funciona también desde un
celular en la misma red (`http://<IP>:5173`) sin tocar CORS ni cookies. Guía completa en `docs/demo/README.md`.

| Comando | Qué hace |
|---|---|
| `npm run demo` | Vite en modo demo, escuchando en la red local |
| `npm run build:demo` / `npm run preview:demo` | Compila y sirve la versión de la demo con el mismo reenvío |

**Modo simulado:** con `VITE_API_SIMULADA=true` no se llama a la API. Registro: responde `202` y, si el correo empieza por `duplicado` (por ejemplo `duplicado@gmail.com`), responde `409`. Verificación: el código `123456` activa la cuenta, `999999` simula demasiados intentos (`429`) y cualquier otro es incorrecto (`422`). Sirve para maquetar mientras el backend no está listo. La evidencia final de la tarea se toma con la API real.

## Estructura

```
frontend/
├── index.html
├── vite.config.js
├── .env                      # variables compartidas (sin secretos)
├── public/                   # archivos estáticos (favicon)
├── src/
│   ├── main.js               # arranque de la app
│   ├── App.vue               # componente raíz (el layout lo agrega S1-T05)
│   ├── router/index.js       # rutas: /registro, /verificar, /login
│   ├── services/
│   │   ├── api.js            # cliente HTTP (credentials: 'include')
│   │   └── authService.js    # llamadas de autenticación
│   ├── utils/validaciones.js # validaciones del cliente
│   ├── views/                # pantallas
│   └── assets/               # estilos base y logos
├── tests/                    # pruebas (node --test)
└── Diseno/                   # bocetos de diseño (S1-T01)
```

## Reglas del Sprint 1

- **Vista de celular (≤ 767 px):** registro y "¡Registro exitoso!" siguen `Diseno/boceto cel blanco.png` (P1.3 y Grupo 3). Para probarla: en Chrome presiona `F12` y luego `Ctrl + Shift + M`, y elige un teléfono (por ejemplo iPhone 12 Pro). Para verla en tu propio celular (misma red WiFi): `npm run dev -- --host` y abre en el teléfono la dirección `Network` que muestra la terminal.
- La pantalla de registro replica los mockups de `Diseno/` ("crear cuenta pantalla compu.png" y "error al crear cuenta.png"). Los textos están juntos en la constante `TEXTOS` de `RegistroView.vue`.
- La tipografía Inter y los iconos Material Symbols se cargan desde Google Fonts (`index.html`), igual que en el diseño: se necesita internet para verlos.
- La interfaz usa siempre el **modo claro**. Los colores del modo oscuro quedan definidos en `base.css` bajo `:root[data-tema='oscuro']` por si más adelante se agrega un botón para cambiar de tema.

- La sesión viaja **solo** en la cookie HttpOnly del servidor. Nunca guardes tokens en `localStorage` ni `sessionStorage`.
- Todas las peticiones salen con `credentials: 'include'`.
- El backend debe habilitar CORS para `http://localhost:5173` con `allowCredentials = true`.

## Estado de las pantallas

| Ruta | Tarea | Estado |
|---|---|---|
| `/registro` | S1-T03 (E04) | Listo |
| `/verificar?registro=ok` | S1-T03 (E04) | "¡Registro exitoso!" |
| `/verificar/codigo` | S1-T04 (E04) | Listo: código de 6 dígitos, contador de 15 min, reenvío con bloqueo, estados de error y éxito |
| `/login` | S1-T06 (E05) | Inicio de sesión y recuperación |

## Fotos y cantidades

La creación envía una parte JSON `producto` y entre una y cinco partes `archivo`. La primera foto es la portada. La creación y edición requieren `cantidad` entera de 1 a 999. Una venta parcial conserva la publicación y permite calificar la compra desde Mi Perfil. Cada comprador puede adquirir varias unidades en una sola venta por producto.

`src/components/AvatarUsuario.vue` recibe `nombre`, `url` y `tamano`. Muestra las iniciales si falta la foto o falla su carga. El menú autenticado vive en `PublicLayout.vue`. La portada usa `BarraPrincipal.vue`.

Para probar en una base **local desechable** con V1–V12 y semillas S1–S4, inicia el backend y Vite, instala Playwright con Chromium y ejecuta `node tests/regresion/fotos-perfil-cantidad.cjs`. Acepta `WEB_URL` y `CHROMIUM`. Cambia la foto de la cuenta de prueba y crea publicaciones, ventas y calificaciones en 390 y 1280 px.

## Reputación, reportes y caducidad

`ReputacionVendedor.vue` recibe `datos` y la opción `compacta`. Muestra solo el promedio, las opiniones y el número de operaciones. El catálogo, la ficha y el Panel Vendedor comparten el componente.

En el detalle de otra persona, un estudiante puede abrir `ReportarDialogo.vue`. El enlace Reportes con el número de pendientes es exclusivo de ADMIN y lleva a `/admin/reportes`. Allí se revisan los reportes por estado y se puede desactivar la publicación. El panel del vendedor permite reiniciar el plazo de cada artículo disponible o caducado. El detalle propio también permite renovar un artículo caducado.

Con la API real, Chromium, Playwright y una base local desechable V12 recién sembrada con S1–S4, ejecuta `node tests/regresion/reputacion-reportes-caducidad.cjs`. Acepta WEB_URL y CHROMIUM. Prueba a 390 y 1280 px, modifica los reportes y renueva dos publicaciones. Vuelve a preparar los datos antes de repetir la prueba. Usa SMTP de prueba para los avisos de vencimiento.

## Favoritos y acceso

La ruta privada `/favoritos` abre la lista Favoritos. El parámetro `?lista=ID` mantiene la selección al recargar. Un corazón vacío guarda en la lista predeterminada y uno lleno abre el diálogo para administrar pertenencias. Crear una lista desde ese diálogo también guarda el producto. Crear una lista en la vista de favoritos la deja vacía.

- `BotonFavorito.vue` se oculta en publicaciones propias. `GuardarEnListaDialogo.vue` se monta una vez en el layout autenticado y usa el diálogo modal nativo.
- `ProductoCard.vue` admite `mostrarFavorito`, `noDisponible` y el slot `acciones`. Las tarjetas retiradas no abren el detalle. Conservan la opción de quitar el producto.
- `stores/favoritos.js` consulta los identificadores al iniciar o restaurar la sesión, revierte cambios fallidos y limpia la memoria al salir. El servicio usa la cookie de sesión con la [API de favoritos](../docs/api/favoritos-contrato.yaml).
- `VolverInicio.vue` siempre lleva a la portada desde login y registro. El correo duplicado permite recuperar la contraseña debajo del campo de correo. En login el enlace sigue debajo de la contraseña y de sus avisos.

Para probar en una base desechable con V12, semillas S1 a S5 recién cargadas, SMTP de prueba, backend y Vite en ejecución, instala Playwright y Chromium y ejecuta desde frontend lo siguiente.

```bash
npm test
npm run build
node tests/regresion/navegacion.cjs
node tests/regresion/favoritos-y-acceso.cjs
```

Los recorridos aceptan `WEB_URL` y `CHROMIUM`. Las pantallas de acceso simulan los códigos 401 y 409 para repetir los tres anchos sin consumir intentos. Favoritos utiliza la API real en 390 y 1280 px. El paginador muestra la primera página como 1 y la API recibe 0.
