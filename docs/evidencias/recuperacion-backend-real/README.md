# Evidencia · Recuperación de contraseña contra el backend real (HU-04)

Corrección del Sprint 2, sección 6 del *Plan de correcciones* (Camilo – E04).
Fecha de la corrida: 3 de diciembre de 2026.

## Entorno

| Pieza | Configuración usada |
|---|---|
| Base de datos | PostgreSQL 16, migraciones `V1` a `V5` de `DataBase/db/migration/` y semillas `S1_datos_prueba.sql` + `S2_datos_prueba.sql` |
| Backend | `java -jar target/demo-0.0.1-SNAPSHOT.jar` en `http://localhost:8080` (rama `Developers`) |
| Frontend | `npx vite` en `http://localhost:5173` con `VITE_API_URL=http://localhost:8080` y `VITE_API_SIMULADA=false` |
| Cuenta | `activa1@gmail.com` (estado `ACTIVA`, clave inicial `Campus123*`) y `activa2@gmail.com` para el caso 7 |
| Correo | **Servidor SMTP local de pruebas** (`127.0.0.1:1025`) en lugar de Gmail: se arrancó el backend con `--spring.mail.host=127.0.0.1 --spring.mail.port=1025` sin autenticación. Cada correo que envía `RecuperacionMailer` queda guardado como `.eml`, así se puede contar cuántos correos salen. |

> Nota: en el equipo con `SPRING_MAIL_PASSWORD` configurada el mismo flujo envía el correo a la bandeja real de
> Gmail; solo cambia el servidor SMTP de salida, no el código. La contraseña de Gmail **no** se sube al repositorio.

Las capturas se tomaron con Playwright (Chromium, 1280 px). La franja negra de abajo de cada captura es el
registro de red: método, ruta, código HTTP y cuerpo real de la respuesta del backend.

## Resultado de los 8 casos

| # | Caso | Esperado (plan) | Obtenido | Estado |
|---|---|---|---|---|
| 1 | Pedir código con correo existente | HTTP 200 genérico y llega correo | `200 {"mensaje":"Si el correo está registrado, te enviamos un token de recuperación"}`; llegó 1 correo con el token | ✅ |
| 2 | Pedir código con correo inexistente | Misma respuesta 200, sin correo | `200` con **el mismo cuerpo exacto** del caso 1; 0 correos | ✅ |
| 3 | Código válido + contraseña de 8 a 72 | Clave actualizada y login con la nueva | `200 {"mensaje":"Contraseña actualizada. Inicia sesión de nuevo"}` → `POST /auth/login 200` con `Nueva2026*` → catálogo | ✅ |
| 4 | Contraseña menor a 8 | HTTP 422 y el código sigue válido | La pantalla bloquea la clave `Ab1*` sin enviar nada. Enviada directo al backend: `422 {"mensaje":"La contraseña debe tener entre 8 y 72 caracteres"}`; en BD `tokens_recuperacion.usado = false` y el **mismo token** sirvió después en el caso 3 | ✅ |
| 5 | Reutilizar el mismo código | "Token inválido o vencido" | `400 {"mensaje":"Token inválido o vencido"}`; la pantalla muestra **Token inválido o vencido** | ✅ |
| 6 | Código alterado o vencido | "Token inválido o vencido" | Alterado (último carácter cambiado): `400`. Vencido (`vencimiento` movido al pasado en BD): `400`. Ambos con "Token inválido o vencido" | ✅ |
| 7 | Más de 3 códigos en 1 hora | Misma respuesta en UI, pero sin correo | 4 solicitudes seguidas para `activa2`: las 4 con `200` y la misma pantalla; correos enviados 1, 1, 1 y **0** | ✅ |
| 8 | Códigos incorrectos seguidos | HTTP 429 "Demasiados intentos" | Intentos 1 a 10: `400`; intento 11: `429 {"mensaje":"Demasiados intentos. Intenta de nuevo más tarde"}`, que la pantalla muestra tal cual | ⚠️ ver nota |

**Nota del caso 8.** El plan dice "más de 5 códigos incorrectos", pero el backend real
(`RecuperacionService.MAX_FALLOS_CONFIRMACION_IP = 10`, ventana de 15 minutos por IP) bloquea a partir del
**intento 11**. El frontend muestra correctamente el 429 cuando llega; el umbral es del backend
(`RecuperacionService`, dueño William), así que no se cambió desde el frontend. Si el equipo quiere el umbral
en 5, el cambio es esa constante.

**Nota del caso 1.** El plan habla de "código de 6 dígitos", pero el contrato real de S2-T09 envía un token de
**43 caracteres** base64 url-safe (32 bytes aleatorios; `token_hash` es `UNIQUE`). El frontend ya está alineado con
ese contrato (`utils/recuperacion.js → TOKEN_LARGO = 43`).

## Capturas

| Archivo | Qué muestra |
|---|---|
| `01-caso1-correo-existente.png` | Pantalla "¡Revisa tu correo electrónico!" + `POST /auth/recuperacion/solicitar → 200` |
| `01b-caso1-correo-recibido.png` | Correo recibido por `activa1@gmail.com` con el token y la vigencia de 30 min |
| `02-caso2-correo-inexistente.png` | Misma pantalla y mismo cuerpo 200 para `noexiste.campus@gmail.com` |
| `04a-caso4-clave-corta-bloqueada-en-cliente.png` | Validación del cliente: "mín. 8 caracteres", sin petición |
| `04b-caso4-backend-422.png` | Petición directa al backend con `Ab1*` → `422` |
| `03a-caso3-clave-actualizada.png` | "Contraseña restablecida con éxito" + `200` (con el mismo token del caso 4) |
| `03b-caso3-login-con-nueva-clave.png` | Login con la nueva clave → `200` y catálogo |
| `05-caso5-codigo-reutilizado.png` | Token ya usado → "Token inválido o vencido" (`400`) |
| `06-correo-token-2.png` | Segundo token pedido para el caso 6 |
| `06a-caso6-codigo-alterado.png` | Token alterado → `400` |
| `06b-caso6-codigo-vencido.png` | Token vencido → `400` |
| `07a-caso7-cuarta-solicitud.png` | Cuarta solicitud en la hora: la UI responde igual (`200`) |
| `07b-caso7-bandeja-solo-3-correos.png` | Bandeja de prueba: solo 3 correos para 4 solicitudes |
| `08a-caso8-sexto-intento-400.png` | Sexto código incorrecto → todavía `400` |
| `08b-caso8-intento-11-429.png` | Intento 11 → `429` "Demasiados intentos. Intenta de nuevo más tarde" |

## Cambio de código incluido en esta corrección

`frontend/src/views/NuevaContrasenaView.vue`:

- Con `400` la alerta muestra el mensaje exacto del backend (**"Token inválido o vencido"**) en vez de un texto propio.
- Con `429` se muestra el mensaje del backend (**"Demasiados intentos. Intenta de nuevo más tarde"**); el texto local
  queda solo como respaldo si la respuesta llega sin cuerpo.

## Cómo repetir la prueba

```bash
# 1. Base de datos limpia
psql -U postgres -c "CREATE DATABASE campusmarket"
for f in DataBase/db/migration/V*.sql DataBase/db/seeds/S1_datos_prueba.sql DataBase/db/seeds/S2_datos_prueba.sql; do
  psql -U postgres -d campusmarket -f "$f"; done

# 2. Backend (con Gmail real: exportar SPRING_MAIL_PASSWORD y no pasar los --spring.mail.*)
cd backend && ./mvnw -DskipTests package
java -jar target/demo-0.0.1-SNAPSHOT.jar

# 3. Frontend
cd frontend && npm ci && npx vite   # .env: VITE_API_URL=http://localhost:8080, VITE_API_SIMULADA=false
```

Orden recomendado: 1 → 2 → 4 → 3 → 5 → 6 → 7, y **reiniciar el backend antes del caso 8** (el limitador vive en
memoria y los fallos de los casos 5 y 6 cuentan dentro de la misma ventana de 15 minutos).

---

## Resumen para la sustentación (Camilo – E04)

### Vistas

| Vista | Ruta | Qué hace | Validaciones |
|---|---|---|---|
| `RegistroView.vue` | `/registro` | Crea la cuenta (`POST /auth/registro`). Con `202` va a `/verificacion` sin iniciar sesión; con `409` avisa que el correo ya existe. | Nombre (obligatorio, máx. 100), correo válido (máx. 150, dominio opcional por `VITE_DOMINIO_INSTITUCIONAL`), contraseña 8–72 con mayúscula, número y carácter especial, confirmación igual, términos aceptados. |
| `VerificacionView.vue` | `/verificacion` | Pantalla "¡Registro exitoso!": solo se muestra si se viene del registro (`?registro=ok`); si no, pasa al código. | — |
| `CodigoVerificacionView.vue` | `/verificacion/codigo` | 6 casillas para el código (`POST /auth/verificar`) y "Reenviar" (`POST /auth/reenviartoken`) con bloqueo temporal. | Solo dígitos, pegado del código completo, contador de 15 min; distingue "incorrecto" y "vencido" con el contador. |
| `LoginView.vue` | `/login` | `POST /auth/login`; la sesión va en cookie HttpOnly (nada en `localStorage`). | Correo y contraseña obligatorios. |
| `RecuperarContrasenaView.vue` | `/recuperar-contrasena` | Paso 1: pide el token (`POST /auth/recuperacion/solicitar`). Siempre muestra el mismo mensaje, exista o no el correo (CA-04-01). | Formato de correo; reenvío bloqueado 60 s. |
| `NuevaContrasenaView.vue` | `/recuperar-contrasena/nueva` | Paso 2: token + nueva clave (`POST /auth/recuperacion/confirmar`). Éxito → login (las sesiones se revocan). `400` → "Token inválido o vencido"; `422` → error bajo la contraseña (el token no se gasta); `429` → "Demasiados intentos". | Token de 43 caracteres `[A-Za-z0-9_-]`, clave 8–72 con las reglas del registro, confirmación igual, nivel de seguridad. |
| `PerfilView.vue` | `/perfil` | `GET/PATCH /usuarios/yo` y `POST/PATCH/DELETE /usuarios/yo/contactos`. Vista pública solo con contactos públicos (CA-05-02). | Nombre 1–120; formato por tipo de contacto (WhatsApp, teléfono, correo, Instagram, Telegram, otro) antes de enviar. |

### Utilidades (`frontend/src/utils/`)

| Archivo | Funciones principales |
|---|---|
| `validaciones.js` | `normalizarCorreo`, `validarNombre`, `validarCorreo`, `reglasPassword`, `validarPassword`, `validarConfirmacion`, `validarRegistro`, `formularioValido` |
| `codigo.js` | `soloDigitos`, `unirCodigo`, `codigoCompleto`, `repartirDigitos` (pegado), `tiempoRestante`, `formatearTiempo` |
| `recuperacion.js` | `TOKEN_LARGO = 43`, `normalizarToken`, `validarToken`, `validarNuevaContrasena`, `nivelPassword`, `reglasMovil` |
| `contactos.js` | `TIPOS_CONTACTO`, `normalizarValorContacto`, `validarContacto`, `validarNombrePerfil`, `formatearContacto`, `contactosPublicos`, `iniciales`, `dominioCorreo` |

### Pruebas del frontend

Son funciones puras (sin Vue), probadas con el runner nativo de Node (`node --test`):

```text
$ cd frontend && npm test
# tests 49
# pass 49
# fail 0
```

Archivos: `tests/validaciones.test.js` (16), `tests/contactos.test.js` (12), `tests/recuperacion.test.js` (9),
`tests/codigo.test.js` (6) y `tests/imagen.test.js` (6, de Jean Carlos). `npx vite build` también compila sin errores.
