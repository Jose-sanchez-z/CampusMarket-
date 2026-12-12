# Evidencia S4-T04 · Pruebas de regresión de frontend (HU-01 a HU-15)

**Resultado:** 61 casos (46 en escritorio y 15 en celular) cubren las pantallas de las 15 historias. En la
**ejecución 1**, sobre `Developers` (`fc02504`), pasaron 51 y fallaron 10. Se corrigieron los fallos de frontend y
en la **ejecución 2** pasaron 60 y falló 1. El caso que falla (CR-06-02) es la pantalla de gestión de
categorías del ADMIN, que nunca se construyó en S2-T06. Queda reportado a su responsable. No hay fallos críticos
abiertos: los flujos de registro, compraventa, calificación y moderación pasan completos.

## Cómo se ejecutó

- **Contra el sistema real.** PostgreSQL 16 con `V1`–`V6` y las semillas `S1`–`S3` recién cargadas
  (`DataBase/scripts/reset.sh --seed` antes de cada ejecución). Backend de `Developers` con
  `mvn spring-boot:run` en `http://localhost:8080`, con el correo hacia un SMTP local que guarda los mensajes
  como `.eml`. Así el script lee los códigos de verificación y los tokens de recuperación. Frontend con
  `npx vite` en `http://localhost:5173` (`VITE_API_SIMULADA=false`).
- **Automatizada.** Script `frontend/tests/regresion/regresion-s4t04.cjs` (Playwright + Chromium). No se
  ejecuta con `npm test` porque necesita el backend, la base y el navegador.
- **Datos.** Usa las cuentas de las semillas (`activa1`, `activa2`, `interesado3`, `pendiente1`, `admin`) y
  registra una cuenta nueva en cada ejecución (`rita.<sello>@gmail.com`). Con esa cuenta recorre el ciclo
  completo: registro → verificación → login → recuperación → perfil → publicar → editar → descuento →
  interés de Carlos → venta → calificación.
- **Capturas** a 1280 px (escritorio) y 390 px (celular). La franja negra de abajo es el registro de red:
  método, ruta, cuerpo enviado (contraseñas ocultas), código HTTP y comienzo de la respuesta real.
- **Fotos de las semillas.** `S2_datos_prueba.sql` crea las filas de `imagenes` (`seed-prod-*.jpg`), pero no los
  archivos. Para las capturas se pusieron imágenes de color en la carpeta `app.imagenes.directorio`.

### Repetir

```bash
# 1. Base limpia (reemplaza el esquema de la base indicada)
DATABASE_URL=postgresql://usuario:clave@localhost:5432/base bash DataBase/scripts/reset.sh --seed
# 2. Backend con SMTP local (por ejemplo, aiosmtpd guardando .eml en /tmp/correos)
cd backend && mvn spring-boot:run -Dspring-boot.run.arguments="--spring.mail.host=127.0.0.1 --spring.mail.port=2525 --spring.mail.properties.mail.smtp.auth=false --spring.mail.properties.mail.smtp.starttls.enable=false"
# 3. Frontend
cd frontend && npx vite
# 4. Regresión (Playwright con Chromium instalado para Node)
cd frontend && CORREOS_DIR=/tmp/correos node tests/regresion/regresion-s4t04.cjs
```

Variables opcionales: `WEB_URL`, `API_URL`, `CORREOS_DIR`, `SALIDA` (carpeta de capturas) y `CHROMIUM`. La
salida es distinta de cero si algún caso falla. El detalle de cada caso queda en `resultados.json`.

## Resultado por historia

| Historia | Pantallas | Casos | Ejecución 1 | Ejecución 2 | Estado |
|---|---|---|---|---|---|
| HU-01 Registro | `/registro` | 4 | 4/4 | 4/4 | ✅ |
| HU-02 Verificación | `/verificacion`, `/verificacion/codigo` | 4 | 4/4 | 4/4 | ✅ |
| HU-03 Login y logout | `/login`, cabecera | 5 | 5/5 | 5/5 | ✅ |
| HU-04 Recuperación | `/recuperar-contrasena`, `/recuperar-contrasena/nueva` | 4 | 4/4 | 4/4 | ✅ |
| HU-05 Perfil y contactos | `/perfil` | 4 | 4/4 | 4/4 | ✅ |
| HU-06 Categorías | `/categorias` | 3 | 1/3 | 2/3 | ⚠️ falta la gestión ADMIN (H-01) |
| HU-07 Publicar | menú, `/productos/nuevo` | 4 | 2/4 | 4/4 | ✅ corregido |
| HU-08 Editar y retirar | `/productos/:id/editar`, catálogo | 4 | 1/4 | 4/4 | ✅ corregido |
| HU-09 Catálogo y filtros | `/catalogo` | 6 | 6/6 | 6/6 | ✅ |
| HU-10 Detalle y contacto | `/productos/:id` | 4 | 4/4 | 4/4 | ✅ |
| HU-11 Descuento | `/panel-vendedor/:id` | 4 | 4/4 | 4/4 | ✅ |
| HU-12 Interés | detalle (comprador y vendedor) | 3 | 3/3 | 3/3 | ✅ |
| HU-13 Venta | lista de interesados, diálogo de venta | 3 | 2/3 | 3/3 | ✅ corregido |
| HU-14 Calificación | detalle de producto vendido | 5 | 3/5 | 5/5 | ✅ corregido |
| HU-15 Moderación | `/admin/productos` | 4 | 4/4 | 4/4 | ✅ |
| **Total** | | **61** | **51/61** | **60/61** | |

## Lista de pruebas y resultado de cada caso

CR = escritorio (1280 px) · CM = celular (390 px).

| Caso | HU | Qué se prueba | Ejec. 1 | Ejec. 2 |
|---|---|---|---|---|
| CR-01-01 | HU-01 | Validaciones del registro en el cliente (dominio, coincidencia y términos) sin llamar a la API | ✅ | ✅ |
| CR-01-02 | HU-01 | Correo duplicado → 409 con mensaje comprensible (sin "HTTP") | ✅ | ✅ |
| CR-01-03 | HU-01 | Registro válido → 202 y pantalla "Registro exitoso" | ✅ | ✅ |
| CR-02-01 | HU-02 | Código incorrecto → 422 con mensaje | ✅ | ✅ |
| CR-02-02 | HU-02 | Reenviar código → 200 y llega un correo nuevo | ✅ | ✅ |
| CR-02-03 | HU-02 | Código correcto del correo → 200 y cuenta activada | ✅ | ✅ |
| CR-03-01 | HU-03 | Credenciales incorrectas → 401 sin códigos técnicos | ✅ | ✅ |
| CR-03-02 | HU-03 | Cuenta pendiente → 403 con "Verificar ahora" | ✅ | ✅ |
| CR-03-03 | HU-03 | Login de la cuenta recién verificada → 200 y catálogo con su nombre | ✅ | ✅ |
| CR-03-04 | HU-03 | Cerrar sesión → 200, vuelve al login y las rutas privadas piden sesión | ✅ | ✅ |
| CR-04-01 | HU-04 | Solicitar recuperación → 200 genérico y pantalla de correo enviado | ✅ | ✅ |
| CR-04-02 | HU-04 | Código de recuperación inválido → 400 con mensaje | ✅ | ✅ |
| CR-04-03 | HU-04 | Token del correo + nueva contraseña → 200 y login con la clave nueva | ✅ | ✅ |
| CR-05-01 | HU-05 | Editar el nombre → PATCH /usuarios/yo 200 y la cabecera se actualiza | ✅ | ✅ |
| CR-05-02 | HU-05 | Dato de contacto inválido → aviso en el campo, sin petición | ✅ | ✅ |
| CR-05-03 | HU-05 | Agregar WhatsApp público y correo privado → 201; la vista pública solo muestra el público | ✅ | ✅ |
| CR-06-01 | HU-06 | Categorías activas con su número de productos y enlace al catálogo filtrado | ✅ | ✅ |
| CR-07-01 | HU-07 | El menú "Publicar" abre el formulario de publicación | ❌ | ✅ |
| CR-07-02 | HU-07 | Publicar sin datos y con un archivo que no es imagen → avisos, sin petición | ✅ | ✅ |
| CR-07-03 | HU-07 | Publicar con foto → 201 DISPONIBLE y aparece en el catálogo | ❌ | ✅ |
| CR-08-01 | HU-08 | Editar el precio de la publicación propia → PUT 200 y se ve el nuevo precio | ❌ | ✅ |
| CR-08-02 | HU-08 | Abrir la edición de una publicación ajena → no deja editar | ❌ | ✅ |
| CR-08-03 | HU-08 | Retirar una publicación propia → PATCH estado INACTIVO 200 y sale del catálogo | ❌ | ✅ |
| CR-09-01 | HU-09 | Búsqueda por texto → solo coincidencias DISPONIBLE | ✅ | ✅ |
| CR-09-02 | HU-09 | Categoría + rango de precio (sobre precio final) → resultados correctos | ✅ | ✅ |
| CR-09-03 | HU-09 | Rango de precio invertido → aviso, sin resultados falsos | ✅ | ✅ |
| CR-09-04 | HU-09 | Búsqueda sin coincidencias → estado vacío | ✅ | ✅ |
| CR-09-05 | HU-09 | Paginación de 12 en 12 sin repetir artículos | ✅ | ✅ |
| CR-10-01 | HU-10 | Detalle con descuento: precio final 68.000, WhatsApp público y sin el correo privado | ✅ | ✅ |
| CR-10-02 | HU-10 | Detalle del producto nuevo: el comprador ve solo el contacto público de Rita | ✅ | ✅ |
| CR-10-03 | HU-10 | Producto inexistente → pantalla "no disponible" | ✅ | ✅ |
| CR-11-01 | HU-11 | Porcentaje fuera de 1–99 (110) → aviso, sin guardar | ✅ | ✅ |
| CR-11-02 | HU-11 | Descuento de 20 % → PUT 200; precio final 72.000 sin tocar el base (90.000) | ✅ | ✅ |
| CR-11-03 | HU-11 | Quitar el descuento → DELETE 204 y vuelve al precio base | ✅ | ✅ |
| CR-12-01 | HU-12 | "Estoy interesado" → 201 y el botón queda "Ya mostraste interés" | ✅ | ✅ |
| CR-12-02 | HU-12 | El vendedor ve a Carlos en "Interesados" y no tiene botón de interés | ✅ | ✅ |
| CR-13-01 | HU-13 | Marcar como vendido a Carlos → 201 y la publicación queda VENDIDO | ✅ | ✅ |
| CR-13-02 | HU-13 | El producto vendido sale del catálogo y su detalle muestra "Publicación cerrada" | ✅ | ✅ |
| CR-14-01 | HU-14 | Enviar la calificación sin estrellas → "Elige de 1 a 5", sin petición | ✅ | ✅ |
| CR-14-02 | HU-14 | Calificar con 5 estrellas y comentario → 201 y agradecimiento | ✅ | ✅ |
| CR-14-03 | HU-14 | Al volver a abrir una compra ya calificada → "Ya calificaste", sin formulario | ❌ | ✅ |
| CR-14-04 | HU-14 | Compra de las semillas ya calificada (Mouse, Luis) → "Ya calificaste" | ❌ | ✅ |
| CR-15-01 | HU-15 | Un estudiante no ve "Moderación" y /admin/productos lo devuelve al catálogo | ✅ | ✅ |
| CR-06-02 | HU-06 | ADMIN: controles para crear y desactivar categorías (POST/PATCH /admin/categorias, mockup HU-06 "Vista ADMIN") | ❌ | ❌ |
| CR-15-02 | HU-15 | ADMIN desactiva el Balón con motivo → 200 INACTIVO moderado y sale del catálogo | ✅ | ✅ |
| CR-15-03 | HU-15 | ADMIN reactiva el Balón → 200 DISPONIBLE | ✅ | ✅ |
| CM-01 | HU-01 | Celular · registro con validaciones | ✅ | ✅ |
| CM-02 | HU-02 | Celular · código de verificación | ✅ | ✅ |
| CM-03 | HU-03 | Celular · login con credenciales incorrectas | ✅ | ✅ |
| CM-04 | HU-04 | Celular · recuperar contraseña | ✅ | ✅ |
| CM-05 | HU-05 | Celular · perfil y contactos | ✅ | ✅ |
| CM-06 | HU-06 | Celular · menú y categorías | ❌ | ✅ |
| CM-07 | HU-07 | Celular · formulario de publicación | ✅ | ✅ |
| CM-08 | HU-08 | Celular · editar publicación | ✅ | ✅ |
| CM-09 | HU-09 | Celular · catálogo filtrado por categoría | ✅ | ✅ |
| CM-11 | HU-11 | Celular · panel del vendedor con descuento | ✅ | ✅ |
| CM-12 | HU-12 | Celular · vendedor con lista de interesados | ✅ | ✅ |
| CM-13 | HU-13 | Celular · compra ya calificada de las semillas (Mouse) | ❌ | ✅ |
| CM-10 | HU-10 | Celular · detalle con descuento y WhatsApp | ✅ | ✅ |
| CM-14 | HU-14 | Celular · calificar la compra pendiente (Teclado) | ✅ | ✅ |
| CM-15 | HU-15 | Celular · panel de moderación | ✅ | ✅ |

## Fallos encontrados, responsable y nueva prueba

| # | Fallo | Pantalla y responsable | Causa | Corrección | Nueva prueba |
|---|---|---|---|---|---|
| F-01 | El menú **Publicar** no llevaba a ningún lado (`href="#"`), ni en escritorio ni en celular | Cabecera · `PublicLayout.vue` (S1-T05/S2-T07) | El enlace buscaba la ruta `publicar`, pero la ruta se llama `nuevo-producto` | Se cambió el nombre de la ruta en el menú | CR-07-01 y CM-06 ✅ |
| F-02 | Al volver al catálogo ya no aparecían "Producto publicado", "Cambios guardados" ni "Publicación retirada" | Catálogo · `CatalogoView.vue` (S2-T06 → S3-T05) | Los avisos de S2-T07/S2-T08 (`?publicado=1`, `?aviso=…`) se perdieron al rehacer el catálogo en S2-T06 (`a1e6224`) | Se recuperaron en `utils/avisosCatalogo.js`, con botón para cerrarlos. Al paginar o cerrar se quitan de la dirección | CR-07-03, CR-08-01 y CR-08-03 ✅ |
| F-03 | Al abrir la edición de un producto ajeno se volvía al catálogo **sin explicar por qué** | Editar · catálogo (S2-T08) | Mismo origen que F-02: el aviso `ajeno` ya no se mostraba | Igual que F-02 | CR-08-02 ✅ |
| F-04 | Una compra **ya calificada** volvía a mostrar "Califica tu compra". Al enviar, el backend respondía 409 | Detalle · `FormularioCalificacion` (S3-T08) | El frontend leía `miVenta.yaCalifique`, pero el backend y el contrato envían `miVenta.calificada` (con `estrellas` y `comentario`) | Se lee `calificada` y se muestran las estrellas y el comentario que dejó el comprador | CR-14-03, CR-14-04 y CM-13 ✅ |
| F-05 | Si el archivo de una foto no existe, la tarjeta del catálogo mostraba el ícono de imagen rota con el texto encima | Catálogo · `ProductoCard.vue` | `<img>` sin manejo de error. Pasa con la base recién sembrada (H-03) | Si la foto no carga, queda el fondo de la tarjeta | Revisión visual en las capturas |

`npm test`: 100 pruebas, 0 fallas (6 nuevas: `avisosCatalogo.test.js` y 2 en `calificacion.test.js`).
`npx vite build`: sin errores.

## Hallazgos abiertos (fuera del alcance de E04)

| # | Hallazgo | Severidad | Responsable | Detalle |
|---|---|---|---|---|
| H-01 | **No existe la pantalla de gestión de categorías para ADMIN** (crear y desactivar) | Alta (no bloquea la demo de compraventa) | E05 · S2-T06 | El mockup `Diseno/Sprint2/HU-06_Categorias.png` tiene "Vista ADMIN (Gestión)" y la guía pide la pantalla con `POST/PATCH /admin/categorias`. En el historial del frontend nunca hubo llamadas a `/admin/categorias`. El backend sí funciona (CP-06 de la matriz de S4-T10). Caso CR-06-02 |
| H-02 | **El correo de recuperación no se envía si el backend se ejecuta con `java -jar`** | Alta para la demo si se usa el `.jar` | E07 · backend | `RecuperacionService` envía el correo en un hilo del `ForkJoinPool` común. Allí Thymeleaf no encuentra `templates/correos/recuperacion.html` dentro del jar (`TemplateInputException`), y el usuario recibe el 200 genérico pero ningún correo. Con `mvn spring-boot:run` sí llega. Se observó con el `.jar` de `fc02504` |
| H-03 | Las semillas registran fotos sin sus archivos | Baja | Base de datos · semillas S2 | `imagenes` tiene `seed-prod-*.jpg/png/webp`, pero los archivos no están en `uploads/imagenes`. Con base nueva las fotos dan 404 (el frontend ya no muestra el ícono roto, F-05) |
| H-04 | En celular, la tabla de moderación se desplaza a lo ancho y "Desactivar" queda fuera de la vista inicial | Baja | E05 · S4-T05 | Funciona: se puede desplazar y abrir el diálogo (CM-15). Sería más cómoda en tarjetas a 390 px |
| H-05 | Panel del vendedor con 110 %: el aviso aparece bajo el campo, pero igual se envía y el backend responde 422 | Baja | Panel vendedor (S3-T04) | No guarda nada y el mensaje es claro (CR-11-01). Solo sobra la petición |

## Capturas

| Archivo | Caso |
|---|---|
| `01-escritorio-HU01-registro-validaciones.png` | CR-01-01 · dominio y contraseñas distintas frenados en el cliente |
| `02-escritorio-HU01-registro-duplicado.png` | CR-01-02 · 409 sin códigos técnicos |
| `03-escritorio-HU01-registro-exitoso.png` | CR-01-03 · 202 y "Registro exitoso" |
| `04-escritorio-HU02-codigo-incorrecto.png` | CR-02-01 · código incorrecto (422) |
| `05-escritorio-HU02-cuenta-verificada.png` | CR-02-03 · cuenta verificada con el código del correo (200) |
| `06-escritorio-HU03-login-incorrecto.png` | CR-03-01 · login incorrecto (401) |
| `07-escritorio-HU03-login-catalogo.png` | CR-03-03 · login de la cuenta nueva → catálogo |
| `08-escritorio-HU04-recuperacion-enviada.png` | CR-04-01 · solicitud de recuperación (200 genérico) |
| `09-escritorio-HU04-codigo-invalido.png` | CR-04-02 · token inválido (400) |
| `10-escritorio-HU04-contrasena-cambiada.png` | CR-04-03 · contraseña cambiada con el token del correo |
| `11-escritorio-HU05-contacto-invalido.png` | CR-05-02 · dato de contacto inválido |
| `12-escritorio-HU05-perfil-contactos.png` | CR-05-03 · WhatsApp público y correo privado; la vista pública solo muestra el público |
| `13-escritorio-HU06-categorias.png` | CR-06-01 · categorías activas con su conteo |
| `14-escritorio-HU07-publicar-validaciones.png` | CR-07-02 · archivo que no es imagen, sin petición |
| `15-escritorio-HU07-publicar-formulario.png` | CR-07-03 · formulario con foto y vista previa |
| `16-escritorio-HU07-publicado-en-catalogo.png` | CR-07-03 · publicado (201) y aviso "Producto publicado" (F-02) |
| `17-escritorio-HU08-editado.png` | CR-08-01 · PUT 200 y aviso "Cambios guardados" (F-02) |
| `18-escritorio-HU08-ajeno-sin-permiso.png` | CR-08-02 · producto ajeno: "No tienes permiso…" (F-03) |
| `19-escritorio-HU08-retirado.png` | CR-08-03 · retirada (PATCH 200) y aviso (F-02) |
| `20-escritorio-HU09-filtros-combinados.png` | CR-09-02 · Libros + 60.000–70.000 → Stewart (precio final 68.000) |
| `21-escritorio-HU09-sin-resultados.png` | CR-09-04 · sin resultados |
| `22-escritorio-HU09-pagina-2.png` | CR-09-05 · página 2 sin repetidos |
| `23-escritorio-HU10-detalle-descuento-whatsapp.png` | CR-10-01 · detalle con descuento y WhatsApp público |
| `24-escritorio-HU10-no-encontrado.png` | CR-10-03 · producto inexistente |
| `25-escritorio-HU11-descuento-110.png` | CR-11-01 · 110 % rechazado (422 PORCENTAJE_INVALIDO) |
| `26-escritorio-HU11-descuento-20.png` | CR-11-02 · 20 % guardado (precio final 72.000, base 90.000) |
| `27-escritorio-HU12-interes-registrado.png` | CR-12-01 · interés registrado (201) |
| `28-escritorio-HU12-lista-interesados.png` | CR-12-02 · el vendedor ve a Carlos en Interesados |
| `29-escritorio-HU13-venta-confirmada.png` | CR-13-01 · venta confirmada (201) |
| `30-escritorio-HU14-calificacion-enviada.png` | CR-14-02 · calificación enviada (201) |
| `31-escritorio-HU14-ya-calificada.png` | CR-14-03 · al volver: "Ya calificaste" con estrellas y comentario (F-04) |
| `32-escritorio-HU14-semilla-ya-calificada.png` | CR-14-04 · compra de las semillas ya calificada (F-04) |
| `33-escritorio-HU15-panel-moderacion.png` | CR-15-02 · panel de moderación del ADMIN |
| `34-escritorio-HU15-desactivado.png` | CR-15-02 · Balón desactivado (INACTIVO, moderado) |
| `35-celular-HU01-registro-validaciones.png` | CM-01 · registro con validaciones |
| `36-celular-HU02-codigo-incorrecto.png` | CM-02 · código incorrecto |
| `37-celular-HU03-login-incorrecto.png` | CM-03 · login incorrecto |
| `38-celular-HU04-recuperacion-enviada.png` | CM-04 · recuperación enviada |
| `39-celular-HU05-perfil.png` | CM-05 · perfil y contactos |
| `40-celular-HU06-menu.png` | CM-06 · menú con "Publicar" funcionando (F-01) |
| `41-celular-HU06-categorias.png` | CM-06 · categorías |
| `42-celular-HU07-publicar.png` | CM-07 · publicar con foto |
| `43-celular-HU08-editar.png` | CM-08 · editar publicación |
| `44-celular-HU09-catalogo-filtrado.png` | CM-09 · catálogo filtrado |
| `45-celular-HU11-panel-vendedor.png` | CM-11 · panel del vendedor |
| `46-celular-HU12-HU13-interesados.png` | CM-12 · vendedor con 2 interesados y "Marcar como vendido" |
| `47-celular-HU13-HU14-ya-calificada.png` | CM-13 · compra ya calificada (F-04) |
| `48-celular-HU10-detalle.png` | CM-10 · detalle con descuento y WhatsApp |
| `49-celular-HU14-calificacion.png` | CM-14 · calificación de 4 estrellas (201) |
| `50-celular-HU15-moderacion.png` | CM-15 · moderación en celular |
| `51-celular-HU15-dialogo-desactivar.png` | CM-15 · diálogo de desactivación (H-04) |

`resultados-ejecucion-1.json` y `resultados-ejecucion-2.json` son los registros completos de cada ejecución, con el resultado, la nota del fallo y la duración de cada caso.
