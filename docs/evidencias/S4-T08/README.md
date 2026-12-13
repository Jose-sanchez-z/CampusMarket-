# Evidencia S4-T08 · Corrección de integración y preparación de la demo

**Resultado:** el ensayo de punta a punta de la demo pasó completo: **16 de 16 pasos**, con el computador (1280 px)
y un celular (390 px) que entra por la IP de la red, sobre el sistema real (PostgreSQL 16, Spring Boot y Vue/Vite)
de `Developers` (`15d9bfe`). Antes de los cambios, el celular no podía ni iniciar sesión y el catálogo de la demo
salía sin fotos. Además, la regresión de S4-T04 sigue en **61 de 61** y las pruebas unitarias del frontend en
**107 de 107**.

## Qué se corrigió

| # | Fallo de integración | Cómo se vio | Corrección |
|---|---|---|---|
| I-01 | **El celular no puede usar la app.** Con `npm run dev` el navegador llama a `http://localhost:8080`; en el teléfono eso es el propio teléfono, y con la IP del computador el backend rechaza el origen (`403 Invalid CORS request`) | Captura `00`: login desde `http://<IP>:5173` → "Sin conexión" (`net::ERR_FAILED`) | `npm run demo` (`frontend/.env.demo` + `vite.config.js`): el navegador llama a `/api/...` en su mismo origen y Vite lo reenvía al backend sin la cabecera `Origin`. Sin cambios de CORS ni cookies en el backend |
| I-02 | **Catálogo de la demo sin fotos** (H-03 de S4-T04): las semillas crean las filas de `imagenes` pero no los archivos | Con base nueva, todas las fotos de las semillas daban 404 | Fotos en `docs/demo/fotos-semillas` y `docs/demo/preparar-demo.sh`, que prepara la base y copia las fotos a la carpeta del backend |
| I-03 | **Búsqueda del catálogo sin nombre accesible en celular**: a menos de 600 px se oculta la etiqueta visible y el campo quedaba sin nombre para lectores de pantalla | El ensayo no encontraba el campo "Búsqueda rápida" a 390 px | `aria-label="Búsqueda rápida"` en el campo (`FiltrosCatalogo.vue`). El diseño no cambia |

## Entorno y datos de la demo

Todo está en [`docs/demo/README.md`](../../demo/README.md): requisitos, el comando de datos, las cuentas de prueba,
las variables de entorno del backend (base, correo, CORS, cookies, imágenes), el guion paso a paso con el resultado
esperado y el plan B. La guía de S4-T02 que hay en el repositorio es la guía visual; no trae checklist de demo, así
que el guion se armó con las historias HU-01 a HU-15 y las cuentas de las semillas.

## Ensayo de punta a punta

- **Cómo:** `frontend/tests/regresion/ensayo-demo-s4t08.cjs` (Playwright + Chromium). El computador abre
  `http://localhost:5173` y el celular abre la IP de la red (`http://192.0.2.2:5173` en el ensayo), las dos con
  `npm run demo`. El correo va a un SMTP local para leer el código de verificación y el token de recuperación.
- **Datos:** `bash docs/demo/preparar-demo.sh` antes de empezar. Se registra una cuenta nueva en cada ensayo
  (`marta.demo.<sello>@gmail.com`).
- **Capturas:** la franja negra de abajo dice desde qué equipo y con qué ancho se tomó, y las últimas llamadas a la API
  (método, ruta `/api/...`, código HTTP y comienzo de la respuesta real).

| Paso | Equipo | Qué se comprueba | Resultado |
|---|---|---|---|
| E-01 | Celular | Login de Luis desde la IP → 200 y cookie `CM_SESION` HttpOnly, `SameSite=Lax`, en el origen de la página | ✅ |
| E-02 | Celular | Catálogo con los 4 productos de las semillas y sus 4 fotos cargadas por `/api/imagenes` | ✅ |
| E-03 | Escritorio | Registro de una cuenta nueva → 202 | ✅ |
| E-04 | Escritorio | Verificación con el código que llegó al correo → 200 | ✅ |
| E-05 | Escritorio | Login → 200, cookie de sesión y nombre en la cabecera | ✅ |
| E-06 | Escritorio | Perfil: WhatsApp público → 201 | ✅ |
| E-07 | Escritorio | Publicar con foto → 201 y aparece en el catálogo con su foto | ✅ |
| E-08 | Escritorio | Panel del vendedor: 20 % → 200, precio final 96.000 | ✅ |
| E-09 | Celular | Buscar "Sony" (Enter) → aparece el producto | ✅ |
| E-10 | Celular | Detalle: 96.000 sobre 120.000, WhatsApp público y "Estoy interesado" → 201 | ✅ |
| E-11 | Escritorio | La vendedora ve a Luis en "Interesados" y confirma la venta → 201 | ✅ |
| E-12 | Celular | Luis califica con 5 estrellas → 201 | ✅ |
| E-13 | Celular | Cerrar sesión → 200; `/perfil` pide sesión | ✅ |
| E-14 | Escritorio | ADMIN desactiva la Lámpara con motivo → 200, Inactivo y Moderado | ✅ |
| E-15 | Celular | Carlos ya no ve la Lámpara en el catálogo | ✅ |
| E-16 | Celular | Recuperar contraseña: llega el token, se cambia la clave y entra con la nueva | ✅ |

Detalle en `resultados-ensayo.json` (ensayo) y `resultados-antes.json` (fallo I-01 reproducido).

### Repetir

```bash
# 1. Datos de demo (BORRA el esquema de la base indicada)
DATABASE_URL=postgresql://usuario:clave@localhost:5432/base bash docs/demo/preparar-demo.sh
# 2. Backend con SMTP local (por ejemplo aiosmtpd guardando .eml en /tmp/correos)
cd backend && mvn spring-boot:run -Dspring-boot.run.arguments="--spring.mail.host=127.0.0.1 --spring.mail.port=2525 --spring.mail.properties.mail.smtp.auth=false --spring.mail.properties.mail.smtp.starttls.enable=false"
# 3. Frontend en modo demo
cd frontend && npm run demo
# 4. Ensayo (WEB_LAN = la dirección "Network" que muestra Vite)
cd frontend && WEB_LAN=http://<IP>:5173 CORREOS_DIR=/tmp/correos node tests/regresion/ensayo-demo-s4t08.cjs
# Opcional: reproducir el fallo I-01 con `npm run dev -- --host` en lugar del paso 3
cd frontend && MODO=antes WEB_LAN=http://<IP>:5173 node tests/regresion/ensayo-demo-s4t08.cjs
```

## Otras pruebas ejecutadas

| Prueba | Resultado |
|---|---|
| Regresión de frontend S4-T04 (`regresion-s4t04.cjs`, 61 casos, con `npm run dev`) | 61/61, antes y después de los cambios |
| Recorrido E2E S4-T07 (`docs/qa/s4-t07/recorrido.py`) | Pasa completo, incluido el panel de moderación por la interfaz (el bloqueo que reportó S4-T07 ya está resuelto en `Developers`) |
| Pruebas unitarias del frontend (`npm test`) | 107/107 |
| Compilación del frontend en modo demo (`npm run build:demo`) | Sin errores |
| Pruebas del backend (`mvn test`) | De 138: 134 pasan, 3 omitidas y 1 falla (ver P-02) |

## Problemas anotados en el ensayo (para backend, no corregidos aquí)

Esta tarea solo cambió frontend y documentación. Estos puntos quedan para sus responsables:

| # | Problema | Severidad para la demo | Responsable | Detalle |
|---|---|---|---|---|
| P-01 | **Con `java -jar` el correo de recuperación no sale** (H-02 de S4-T04, sigue abierto) | Alta si se usa el `.jar` | E07 | Reproducido de nuevo con el `.jar` de `15d9bfe`: `POST /auth/recuperacion/solicitar` responde 200 y el log dice `No se pudo enviar el correo de recuperación (MailPreparationException)`. `RecuperacionService` envía con `CompletableFuture.runAsync` (hilos del `ForkJoinPool` común), que con el `.jar` no ven las plantillas de Thymeleaf. Arreglo sugerido: conservar el cargador de clases del hilo de la petición dentro de la tarea o usar un `Executor` de Spring. Mientras tanto la demo usa `mvn spring-boot:run` |
| P-02 | `EdicionImagenesProductoTest.transicionesDeEstadoPermitidasYBloqueadas` falla (espera 200 y recibe 422) | Ninguna (la app se comporta bien) | E08 | La prueba marca VENDIDO con `PATCH /productos/{id}/estado`, pero la regla actual exige registrar la venta (`TRANSICION_INVALIDA`, "Registra la venta para marcar el producto como vendido"). La prueba está desactualizada |
| P-03 | La contraseña de aplicación de Gmail vuelve a estar escrita en `backend/src/main/resources/application.properties` | Seguridad (H-08 de S4-T10) | Dueño de la cuenta + E09 | Se recomienda rotarla y pasarla con `SPRING_MAIL_PASSWORD`, como indica la guía de la demo |

## Capturas

| Archivo | Paso |
|---|---|
| `00-celular-ANTES-sin-proxy-login-bloqueado.png` | I-01 · con `npm run dev`, login desde la IP → "Sin conexión" |
| `01-celular-catalogo-con-fotos.png` | E-02 · catálogo del celular con las fotos de los datos de demo |
| `02-escritorio-registro-exitoso.png` | E-03 · registro (202) |
| `03-escritorio-cuenta-verificada.png` | E-04 · cuenta verificada con el código del correo |
| `04-escritorio-login-catalogo.png` | E-05 · login y catálogo con su nombre |
| `05-escritorio-perfil-whatsapp-publico.png` | E-06 · WhatsApp público en el perfil |
| `06-escritorio-publicado-en-catalogo.png` | E-07 · producto publicado con foto en el catálogo |
| `07-escritorio-panel-vendedor-descuento-20.png` | E-08 · descuento de 20 % (96.000) |
| `08-celular-busqueda-sony.png` | E-09 · búsqueda en el celular |
| `09-celular-detalle-interes-registrado.png` | E-10 · detalle con descuento, WhatsApp e interés registrado |
| `10-escritorio-lista-interesados.png` | E-11 · Luis en la lista de interesados |
| `11-escritorio-venta-confirmada.png` | E-11 · venta confirmada (201) |
| `12-celular-calificacion-enviada.png` | E-12 · calificación de 5 estrellas (201) |
| `13-escritorio-panel-moderacion.png` | E-14 · panel de moderación |
| `14-escritorio-producto-desactivado.png` | E-14 · Lámpara desactivada (Inactivo, Moderado) |
| `15-celular-catalogo-sin-desactivado.png` | E-15 · catálogo sin la Lámpara |
| `16-celular-contrasena-cambiada.png` | E-16 · contraseña cambiada con el token del correo |
