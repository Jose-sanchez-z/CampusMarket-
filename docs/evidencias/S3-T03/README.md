# Evidencia S3-T03 · Vista detalle y acceso a contacto público (HU-10)

Prueba contra el **backend real** (rama `Developers`) y **PostgreSQL 16** con las migraciones `V1`–`V5` y las
semillas `S1_datos_prueba.sql` + `S2_datos_prueba.sql`.
Backend: `java -jar target/demo-0.0.1-SNAPSHOT.jar` en `http://localhost:8080`.
Frontend: `npx vite` en `http://localhost:5173` con `VITE_API_URL=http://localhost:8080` y `VITE_API_SIMULADA=false`.
Cuenta compradora: `activa2@gmail.com` / `Campus123*`.
Capturas con Playwright (Chromium) a 1280 px (escritorio) y 390 px (celular). La franja negra de abajo es el
registro de red: método, ruta, código HTTP y cuerpo real de la respuesta.

Preparación de datos para la prueba: se subieron 4 fotos al producto 2 con `POST /productos/2/imagenes`, se le
puso 20 % con `PUT /productos/2/descuento` (sesión de `activa1`) y el producto 3 se marcó `VENDIDO` por SQL
(el backend no permite pasar a VENDIDO por `PATCH /estado`; eso lo hará la venta de S3-T07/S3-T10).

## Qué se construyó

| Pieza | Archivo |
|---|---|
| Pantalla `/productos/:id` (nombre de ruta `detalle-producto`, la que ya usa el catálogo al pulsar una tarjeta) | `frontend/src/views/DetalleProductoView.vue` |
| `obtenerDetalleProducto(id)` → `GET /productos/{id}` (completa las URL de las fotos; modo simulado) | `frontend/src/services/productosService.js` |
| Reglas: contactos públicos, enlaces (wa.me, tel:, mailto:…), descuento, ahorro, variantes, "publicado hace…" | `frontend/src/utils/detalleProducto.js` |
| Pruebas (`npm test`) | `frontend/tests/detalleProducto.test.js` |

## Contrato usado (`ProductoController.detalle` / `ProductoService.obtenerPorId`)

```
GET /productos/{id} -> 200 { id, titulo, descripcion, precio, precioFinal, descuentoPorcentaje, estado,
                             categoriaId, categoriaNombre, vendedorId, vendedorNombre,
                             imagenPrincipal, imagenes: [{ id, url, tipoMime, tamanoBytes }], fechaCreacion }
                    -> 404 {"codigo":"RECURSO_NO_ENCONTRADO"}  (no existe, o está INACTIVO y no eres el dueño)
```

### Pendiente del backend (E07): contactos públicos en el detalle

Hoy `ProductoResponse` **no trae contactos** (quedó diferido al Sprint 3, "Decisión 4" del contrato de productos).
La vista ya lee el campo **`contactosVendedor: [{ tipo, valor }]`**, el mismo formato de
`PerfilService.ContactoPublico` que ya usa la lista de interesados, y que debe llenarse con
`perfil.contactosPublicos(vendedorId)` (solo `es_publico = TRUE`, CA-05-02).
Mientras el backend no lo envíe, el detalle muestra el mensaje alternativo "El vendedor no tiene un contacto
público" (regla de la tarea: no se deduce ningún contacto). En cuanto el campo llegue, el botón aparece sin
cambiar el frontend. El botón con contacto se probó con el modo simulado (`VITE_API_SIMULADA=true`).

## Casos probados

| # | Caso | Resultado | Estado |
|---|---|---|---|
| 1 | Detalle de un producto disponible (CA-10-01) | `GET /productos/2 → 200`: nombre, galería de 4 fotos, descripción, precio final **$52.000 COP** con el base **$65.000 COP** tachado, "Ahorras $13.000 COP (20 %)", vendedor y categoría | ✅ |
| 2 | Sin contacto público en la respuesta (CA-10-02) | La respuesta real no trae `contactosVendedor` → mensaje alternativo; no se muestra el WhatsApp público ni el correo privado que `activa1` tiene en su perfil, porque la API no los devuelve | ✅ |
| 3 | Con contacto público (modo simulado) | `contactosVendedor` con WhatsApp público y un teléfono `esPublico:false`: botón "Contactar por WhatsApp" → `https://wa.me/573124567890` y el número **+57 312 456 7890**; el teléfono privado no aparece | ✅ |
| 4 | Galería | Al pulsar la miniatura 3 cambia la foto grande y el contador ("3 de 4 fotos" / "3 / 4") | ✅ |
| 5 | Producto vendido (variante 1) | `GET /productos/3 → 200 "estado":"VENDIDO"`: "Publicación cerrada", sin contacto, botón "Explorar productos similares" al catálogo filtrado por la categoría | ✅ |
| 6 | Vista del propietario (variante 2) | `activa2` abre su producto 5: etiqueta "Tu publicación", botones "Administrar en Panel Vendedor" y "Editar publicación", sin botón de contacto | ✅ |
| 7 | No encontrado (variante 3) | `/productos/1` (INACTIVO de otro usuario) y `/productos/999` → `404` → "Producto no encontrado" con "Volver al catálogo" | ✅ |
| 8 | Cargando | Esqueleto animado mientras llega la respuesta | ✅ |
| 9 | Celular (390 px) | Una columna como el mockup móvil: galería con contador "1 / 4", insignia de estado junto a la categoría, precio tachado arriba del final, tarjeta del vendedor con "Entrega presencial en puntos seguros" | ✅ |

`npm test`: 68 pruebas, 0 fallas (9 nuevas en `detalleProducto.test.js`). `npx vite build`: sin errores.

El botón "Estoy interesado" y la lista de interesados del mockup son de **S3-T07** (E06); la vista deja el espacio
listo en la columna de acciones. Los datos del mockup que la API no tiene (calificación del vendedor, ventas,
especificaciones técnicas, lugar habitual) no se inventan: se muestra únicamente lo que devuelve la API.

## Capturas

| Archivo | Qué muestra |
|---|---|
| `01-escritorio-detalle-sin-contacto-publico.png` | Detalle real con descuento, galería y mensaje alternativo de contacto |
| `02-escritorio-galeria-foto-3.png` | Galería después de elegir la tercera foto |
| `03-escritorio-producto-vendido.png` | Variante 1: publicación cerrada |
| `04-escritorio-vista-propietario.png` | Variante 2: vista del dueño |
| `05-escritorio-no-encontrado-retirado.png` | Variante 3: producto retirado de otro usuario → 404 |
| `06-escritorio-cargando.png` | Estado de carga |
| `07-escritorio-contacto-whatsapp-simulado.png` | Modo simulado: botón de WhatsApp; el teléfono privado no aparece |
| `08-celular-detalle-sin-contacto-publico.png` | Celular: detalle real |
| `09-celular-producto-vendido.png` | Celular: producto vendido |
| `10-celular-vista-propietario.png` | Celular: vista del dueño |
| `11-celular-no-encontrado.png` | Celular: `/productos/999 → 404` |
| `12-celular-contacto-whatsapp-simulado.png` | Celular, modo simulado: botón de WhatsApp |
