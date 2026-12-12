# Evidencia S4-T03 · Corregir formularios y errores de autenticación (HU-01/HU-04)

Prueba de punta a punta contra el **backend real** (rama `Developers`) y **PostgreSQL 16** con las migraciones
`V1`–`V6` y las semillas `S1_datos_prueba.sql` + `S2_datos_prueba.sql`.
Backend: `java -jar target/demo-0.0.1-SNAPSHOT.jar` en `http://localhost:8080` (correo hacia un servidor SMTP local
de pruebas para leer los códigos). Frontend: `npx vite` en `http://localhost:5173` con `VITE_API_SIMULADA=false`.
Cuentas: `activa1@gmail.com`, `pendiente1@gmail.com`, `pendiente2@gmail.com` (clave `Campus123*`).
Capturas con Playwright (Chromium) a 1280 px (escritorio) y 390 px (celular). La franja negra de abajo es el
registro de red: método, ruta, cuerpo enviado (contraseña oculta), código HTTP y cuerpo real de la respuesta.

## Incidencias encontradas y corregidas

Se revisaron las pantallas de registro, verificación, login y recuperación contra el backend real, los mockups
(`frontend/Diseno`) y la revisión UX de S2-T02 (`frontend/Diseno/Sprint2/S2-T02`, regla "Errores comprensibles —
Cero HTTP").

| # | Incidencia | Antes | Corrección |
|---|---|---|---|
| 1 | Errores por campo del registro nunca se pintaban | El frontend leía `datos.errores`, pero `ErroresApi` responde `campos` (y en inglés: `must not be blank`) | `utils/erroresAuth.js` lee `campos` y los traduce a mensajes en español por campo |
| 2 | Registro con correo que no es Gmail | El cliente lo aceptaba (`VITE_DOMINIO_INSTITUCIONAL` vacío) y el backend respondía 400 "Debes usar un correo válido de gmail.com" en una alerta general | `.env` con `gmail.com` (igual que `campusmarket.correo.dominio`); el error sale bajo el campo correo |
| 3 | Contraseñas largas con tildes o ñ | 43 letras con ñ pasan el límite de 72 **caracteres**, pero BCrypt cuenta **bytes**: el backend respondía 400 `password cannot be more than 72 bytes` (en inglés) | `validarPassword` también revisa los bytes UTF-8 (registro y nueva contraseña) |
| 4 | Nueva contraseña: cualquier 400 se mostraba como "código vencido" | Un 400 por la contraseña (bytes) decía "Token inválido o vencido" aunque el código estaba bien | Solo `codigo: TOKEN_INVALIDO` es código vencido; los demás 400 van al campo correspondiente |
| 5 | Login con cuenta pendiente (403) | "Verificar mi cuenta" abría la pantalla del código **sin el correo** ("No sabemos a qué correo enviamos tu código") | "Verificar ahora" y "Reenviar" (mockup ERR_UNVERIFIED) llevan el correo |
| 6 | Doble clic en "Iniciar sesión" | No había bloqueo: dos `POST /auth/login` | Se ignora el segundo envío (registro, verificación y recuperación ya lo hacían) |
| 7 | Pérdida de conexión | Tres textos distintos según la pantalla; recuperación decía "interrupción de conexión" también para los 500; sin límite de espera (el botón podía quedar cargando para siempre) | Mensajes únicos en `utils/erroresAuth.js`; `api.js` avisa al instante sin red (`navigator.onLine`) y corta a los 15 s (`VITE_API_TIEMPO_MAXIMO_MS`) |
| 8 | Códigos técnicos en pantalla | "Conflicto de Registro (HTTP 409 Conflict)", "Ocurrió un error inesperado (código 500)" | Títulos y mensajes sin códigos HTTP |
| 9 | Botones de la verificación sin estilo | `.cm-boton` dejó de ser global en S1-T07 y los botones de `CodigoVerificacionView` se veían grises del navegador | Estilo recuperado dentro de la vista |
| 10 | Login sin los estados del mockup | Alerta plana, sin iconos, sin aviso de Bloq Mayús, sin estado "pendiente" | Login según "errores al iniciar sesion.png" (escritorio) y "iniciar sesio modo claro.png" (celular) |
| 11 | Espacios y mayúsculas | El login enviaba el correo sin pasarlo a minúsculas; una contraseña de solo espacios llegaba al backend (400) | Correo sin espacios y en minúsculas; contraseña de solo espacios = vacía |
| 12 | Volver de la verificación o de la recuperación al login | El correo no venía escrito y no había confirmación | El login trae el correo y avisa "Tu cuenta quedó verificada" / "Tu contraseña se actualizó" |
| 13 | "¿Olvidaste tu contraseña?" del conflicto 409 | Llevaba al login (comentario de antes de S2-T03) | Lleva a la recuperación con el correo escrito |

## Casos límite probados

| # | Caso | Resultado | Estado |
|---|---|---|---|
| 1 | Credenciales incorrectas | `POST /auth/login → 401 CREDENCIALES_INVALIDAS`: "Fallo de autenticación", campos en rojo y aviso de Bloq Mayús | ✅ |
| 2 | Cuenta pendiente | `→ 403 CUENTA_PENDIENTE`: caja ámbar "Verificar ahora"; abre `/verificacion/codigo?correo=pendiente1@gmail.com` | ✅ |
| 3 | Pérdida de conexión | Red desconectada: no se envía la petición y se muestra "Sin conexión" al instante | ✅ |
| 4 | Espacios en blanco | `"   ACTIVA1@Gmail.com   "` → se envía `activa1@gmail.com` → 200; nombre `"   Laura    Gómez  "` → `Laura Gómez` | ✅ |
| 5 | Contraseña larga | 43 caracteres con ñ (83 bytes) → aviso bajo el campo, sin petición; 72 letras sin tildes sí pasan | ✅ |
| 6 | Doble clic en enviar | Registro: 1 `POST /auth/registro → 202`; login: 1 `POST /auth/login → 200` | ✅ |
| 7 | Correo duplicado (`ACTIVA1@gmail.com `) | `→ 409 CORREO_DUPLICADO`; "Este correo ya tiene una cuenta" sin "HTTP 409" | ✅ |
| 8 | Demasiados intentos | 5 códigos incorrectos (422) y el sexto `→ 429`: "Hiciste demasiados intentos. Espera unos minutos…" | ✅ |
| 9 | Verificar y volver al login | `POST /auth/verificar → 200` (código leído del correo); el login trae el correo y el aviso | ✅ |

`npm test`: 77 pruebas, 0 fallas (9 nuevas en `erroresAuth.test.js`). `npx vite build`: sin errores.

## Capturas

| Archivo | Qué muestra |
|---|---|
| `01-escritorio-login-credenciales-incorrectas.png` | 401 con la alerta, campos en rojo y aviso de Bloq Mayús |
| `02-escritorio-login-cuenta-pendiente.png` | 403: caja "Cuenta pendiente de verificación" con "Verificar ahora" y "Reenviar" |
| `03-escritorio-verificar-ahora-con-correo.png` | "Verificar ahora" abre el código con el correo (antes llegaba vacío) |
| `04-escritorio-login-sin-conexion.png` | Sin red: mensaje unificado, sin petición |
| `05-escritorio-registro-validaciones.png` | Correo @hotmail.com y contraseña con ñ de más de 72 bytes frenados en el cliente |
| `06-escritorio-registro-correo-duplicado.png` | 409 sin códigos técnicos |
| `07-escritorio-registro-doble-clic.png` | Doble clic: una sola petición de registro (202) |
| `08-escritorio-verificacion-demasiados-intentos.png` | 429 con el mensaje unificado; botones de la verificación con su estilo |
| `09-escritorio-login-espacios-doble-clic.png` | Correo con espacios y mayúsculas + doble clic: una sola petición, entra al catálogo |
| `10-celular-login-credenciales-incorrectas.png` | Celular: ERR_AUTH_FAIL del mockup |
| `11-celular-login-cuenta-pendiente.png` | Celular: ERR_UNVERIFIED del mockup (botón de entrar deshabilitado) |
| `12-celular-verificar-ahora-con-correo.png` | Celular: código con el correo |
| `13-celular-login-sin-conexion.png` | Celular: sin conexión |
| `14-celular-registro-validaciones.png` | Celular: dominio y bytes de la contraseña |
| `15-celular-registro-correo-duplicado.png` | Celular: 409 |
| `16-celular-login-tras-verificar.png` | Celular: cuenta verificada y vuelta al login con el correo y el aviso |

## Notas

- **Sin "intentos restantes".** El mockup del login muestra "3 intentos restantes", pero el backend no limita el
  login (hallazgo H-02 de S4-T09, pendiente para S4-T10). Mostrar un contador inventado confundiría; cuando exista
  el 429 del login, la pantalla ya lo muestra con el mensaje unificado.
- **Sin "(HTTP 401)" ni "(HTTP 409 Conflict)".** Los mockups los traen, pero la revisión UX de S2-T02 prohíbe
  códigos técnicos en pantalla.
- **Recordar dispositivo.** El mockup de escritorio tiene "Recordar en este dispositivo (30 días)"; el backend no
  tiene ese parámetro (la cookie dura `app.sesion.horas=24`), así que no se agregó.
- **Bloq Mayús.** El aviso "Bloq Mayús está activada" aparece al escribir con la tecla activa (no se puede simular en
  el navegador de pruebas); tras un 401 siempre se recuerda revisarla, como en el mockup.
