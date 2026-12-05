# Evidencia S3-T03 · Vista detalle y acceso a contacto público (HU-10)

Prueba contra el **backend real con el detalle completo de S3-T12** (PR #107, rama `feature/S3-T12-sergio`)
y **PostgreSQL 16** con las migraciones `V1`–`V5` y las semillas `S1_datos_prueba.sql` + `S2_datos_prueba.sql`.
Frontend: `npx vite` en `http://localhost:5173` con `VITE_API_URL=http://localhost:8080` y `VITE_API_SIMULADA=false`.
Cuenta compradora: `activa2@gmail.com` / `Campus123*`.
Capturas con Playwright (Chromium) a 1280 px (escritorio) y 390 px (celular). La franja negra de abajo es el
registro de red: método, ruta, código HTTP y cuerpo real de la respuesta (el tramo del medio se recorta con "…"
para que se vea `contactosPublicos`).

> **Nota sobre el PR #107:** tal como está en su rama, el backend **no arranca**: después de mezclar `Developers`
> quedaron dos entidades `Interes` (`interes.Interes` y `venta.Interes`) y dos beans `interesRepository`
> (`DuplicateMappingException`). Para esta prueba, solo en local, se quitaron `venta/Interes.java` y
> `venta/InteresRepository.java` y `ProductoService` usó `interes.InteresRepository` (tiene el mismo método
> `existsByProductoIdAndCompradorId`). Ese arreglo le corresponde a E07 en el PR #107; este PR no toca el backend.

Preparación de datos para la prueba: se subieron 4 fotos al producto 2 con `POST /productos/2/imagenes`, se le
puso 20 % con `PUT /productos/2/descuento` (sesión de `activa1`) y el producto 3 se marcó `VENDIDO` por SQL.

## Qué se construyó

| Pieza | Archivo |
|---|---|
| Pantalla `/productos/:id` (nombre de ruta `detalle-producto`, la que ya usa el catálogo al pulsar una tarjeta) | `frontend/src/views/DetalleProductoView.vue` |
| `obtenerDetalleProducto(id)` → `GET /productos/{id}` (completa las URL de las fotos; modo simulado) | `frontend/src/services/productosService.js` |
| Reglas: contactos públicos, enlaces (wa.me, tel:, mailto:…), descuento, ahorro, variantes, "publicado hace…" | `frontend/src/utils/detalleProducto.js` |
| Pruebas (`npm test`) | `frontend/tests/detalleProducto.test.js` |

## Contrato usado (`ProductoController.detalle` → `ProductoDetalleResponse`, S3-T12)

```
GET /productos/{id} -> 200 { id, titulo, descripcion, precio, precioFinal, descuentoPorcentaje, estado,
                             categoriaId, categoriaNombre, vendedorId, vendedorNombre,
                             imagenPrincipal, imagenes: [{ id, url, tipoMime, tamanoBytes }], fechaCreacion,
                             contactosPublicos: [{ id, tipo, valor }],   // solo es_publico = TRUE y solo con sesión
                             esPropietario, yaMostreInteres, miVenta }
                    -> 404 {"codigo":"RECURSO_NO_ENCONTRADO"}  (no existe, o está INACTIVO y no eres el dueño)
```

La vista muestra el botón de contacto **solo** con lo que llega en `contactosPublicos`; si la lista llega vacía
muestra el mensaje alternativo. La variante del dueño usa `esPropietario`.

## Casos probados

| # | Caso | Resultado | Estado |
|---|---|---|---|
| 1 | Detalle con contacto público (CA-10-01) | `GET /productos/2 → 200` con `"contactosPublicos":[{"id":2,"tipo":"WHATSAPP","valor":"+573001112233"}]`: nombre, 4 fotos, descripción, precio final **$52.000 COP** (base **$65.000 COP** tachado, "Ahorras $13.000 COP"), vendedor y botón **"Contactar por WhatsApp"** → `https://wa.me/573001112233`; el número se ve como **+57 300 111 2233** | ✅ |
| 2 | Contacto privado (CA-10-02) | El correo privado de `activa1` (`ana.personal@gmail.com`, `es_publico = FALSE`) no viene en la respuesta y no aparece en pantalla | ✅ |
| 3 | Sin contacto público | `activa1` marca su WhatsApp como privado (`PATCH /usuarios/yo/contactos/2 {esPublico:false} → 200`); `contactosPublicos` llega `[]` → mensaje "El vendedor no tiene un contacto público". Se dejó público de nuevo al final | ✅ |
| 4 | Galería | Al pulsar la miniatura 3 cambia la foto grande y el contador ("3 de 4 fotos" / "3 / 4") | ✅ |
| 5 | Producto vendido (variante 1) | `GET /productos/3 → 200 "estado":"VENDIDO"`: "Publicación cerrada", sin contacto, botón "Explorar productos similares" al catálogo filtrado por la categoría | ✅ |
| 6 | Vista del propietario (variante 2) | `activa2` abre su producto 5 (`"esPropietario":true`): etiqueta "Tu publicación", botones "Administrar en Panel Vendedor" y "Editar publicación", sin botón de contacto | ✅ |
| 7 | No encontrado (variante 3) | `/productos/1` (INACTIVO de otro usuario) y `/productos/999` → `404` → "Producto no encontrado" con "Volver al catálogo" | ✅ |
| 8 | Cargando | Esqueleto animado mientras llega la respuesta | ✅ |
| 9 | Celular (390 px) | Una columna como el mockup móvil: galería con contador "1 / 4", insignia de estado junto a la categoría, precio tachado arriba del final, botón de WhatsApp a todo el ancho y tarjeta del vendedor con su contacto | ✅ |

`npm test`: 68 pruebas, 0 fallas (9 en `detalleProducto.test.js`). `npx vite build`: sin errores.

El botón "Estoy interesado" y la lista de interesados del mockup son de **S3-T07** (E06); `yaMostreInteres`
ya viene en la respuesta para cuando se conecte. Los datos del mockup que la API no tiene (calificación del
vendedor, ventas, especificaciones técnicas, lugar habitual) no se inventan.

## Capturas

| Archivo | Qué muestra |
|---|---|
| `01-escritorio-detalle-contacto-whatsapp.png` | Detalle real con descuento, galería y botón de WhatsApp |
| `02-escritorio-galeria-foto-3.png` | Galería después de elegir la tercera foto |
| `03-escritorio-producto-vendido.png` | Variante 1: publicación cerrada |
| `04-escritorio-vista-propietario.png` | Variante 2: vista del dueño |
| `05-escritorio-no-encontrado-retirado.png` | Variante 3: producto retirado de otro usuario → 404 |
| `06-escritorio-cargando.png` | Estado de carga |
| `07-escritorio-sin-contacto-publico.png` | `contactosPublicos: []` → mensaje alternativo |
| `08-celular-detalle-contacto-whatsapp.png` | Celular: detalle real con botón de WhatsApp |
| `09-celular-producto-vendido.png` | Celular: producto vendido |
| `10-celular-vista-propietario.png` | Celular: vista del dueño |
| `11-celular-no-encontrado.png` | Celular: `/productos/999 → 404` |
| `12-celular-sin-contacto-publico.png` | Celular: sin contacto público |
