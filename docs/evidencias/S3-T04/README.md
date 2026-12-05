# Evidencia S3-T04 · Panel de descuentos del vendedor (HU-11)

Prueba de punta a punta contra el **backend real** (rama `Developers`, con S3-T11 de descuentos) y
**PostgreSQL 16** con las migraciones `V1`–`V5` y las semillas `S1_datos_prueba.sql` + `S2_datos_prueba.sql`.
Backend: `java -jar target/demo-0.0.1-SNAPSHOT.jar` en `http://localhost:8080`.
Frontend: `npx vite` en `http://localhost:5173` con `VITE_API_URL=http://localhost:8080` y `VITE_API_SIMULADA=false`.
Cuenta: `activa1@gmail.com` / `Campus123*` (dueña de los productos 1, 2 y 3).
Capturas con Playwright (Chromium) a 1280 px (escritorio) y 390 px (celular). La franja negra de abajo es el
registro de red: método, ruta, código HTTP y cuerpo real de la respuesta.

## Qué se construyó

| Pieza | Archivo |
|---|---|
| Pantalla `/panel-vendedor/:id?` (enlace "Panel Vendedor" en la cabecera) | `frontend/src/views/PanelVendedorView.vue` |
| Llamadas `GET /productos/mios`, `PUT` y `DELETE /productos/{id}/descuento` | `frontend/src/services/descuentosApi.js` |
| Reglas: rango 1–99, precio final (misma fórmula y redondeo HALF_UP del backend), mensajes de error | `frontend/src/utils/descuentos.js` |
| Pruebas (`npm test`) | `frontend/tests/descuentos.test.js` |

## Contrato usado (backend S3-T11, `ProductoController` / `ProductoService`)

```
GET    /productos/mios               -> 200 [ProductoResponse]  (precio, precioFinal, descuentoPorcentaje)
PUT    /productos/{id}/descuento     { "porcentaje": 20 }  -> 200 ProductoResponse
                                     · 422 {"codigo":"PORCENTAJE_INVALIDO"}  (fuera de 1..99)
                                     · 409 PRODUCTO_YA_VENDIDO · 404 si el producto no es tuyo
DELETE /productos/{id}/descuento     -> 204 · 404 DESCUENTO_NO_ENCONTRADO
```

## Casos probados

| # | Caso | Resultado | Estado |
|---|---|---|---|
| 1 | Panel visible solo para el dueño | El panel se arma con `GET /productos/mios`: solo aparecen publicaciones propias. Abrir `/panel-vendedor/5` (producto de `activa2`) muestra "Esta publicación no está entre las tuyas" y no hay controles. Directo al backend: `PUT /productos/5/descuento → 404 {"mensaje":"Producto no encontrado"}` | ✅ |
| 2 | Vista previa con 20 % (CA-11-01) | Al escribir 20, sin enviar nada: **$52.000 COP** y el precio base **$65.000 COP** tachado | ✅ |
| 3 | Guardar 20 % | `PUT /productos/2/descuento → 200` con `"precio":65000.00,"precioFinal":52000.00,"descuentoPorcentaje":20`. El precio base no cambia | ✅ |
| 4 | Recargar | `GET /productos/mios → 200`: el campo trae 20 y la lista muestra $52.000 COP con la insignia -20% | ✅ |
| 5 | 110 % (CA-11-02) | Aviso inmediato bajo el campo y, al guardar, `PUT → 422 {"codigo":"PORCENTAJE_INVALIDO","mensaje":"El porcentaje de descuento debe ser un entero entre 1 y 99"}`; la pantalla muestra ese mensaje. El descuento guardado (20 %) no cambia | ✅ |
| 6 | Quitar descuento | `DELETE /productos/2/descuento → 204`; el precio vuelve a $65.000 COP y "Quitar descuento" queda desactivado | ✅ |
| 7 | Celular (390 px) | Menú ☰ con "Panel Vendedor"; panel en una columna como el mockup móvil; guardar 20 % (200) y 110 % (422) | ✅ |

Estado final en la base de datos (después de la corrida en celular, que dejó 20 % en el producto 2):

```
 producto_id |                 titulo                 | precio_base | porcentaje
-------------+----------------------------------------+-------------+------------
           2 | Calculadora Científica Casio fx-991LAX |    65000.00 |         20
```

`npm test`: 59 pruebas, 0 fallas (10 nuevas en `descuentos.test.js`). `npx vite build`: sin errores.

## Capturas

| Archivo | Qué muestra |
|---|---|
| `01-escritorio-panel-inicial.png` | Entrada desde "Panel Vendedor": abre la primera publicación disponible del usuario |
| `02-escritorio-vista-previa-20.png` | Vista previa en tiempo real con 20 % (sin peticiones) |
| `03-escritorio-guardado-20.png` | `PUT → 200`, precio final $52.000 calculado por el backend |
| `04-escritorio-tras-recargar.png` | Después de recargar: el descuento persiste |
| `05-escritorio-error-422-110.png` | 110 % → `422` con el mensaje del backend |
| `06-escritorio-quitar-descuento.png` | `DELETE → 204`, vuelve al precio base |
| `07-escritorio-producto-ajeno.png` | Producto de otro usuario: no se muestra el panel |
| `08-celular-menu.png` | Celular: acceso a "Panel Vendedor" desde el menú ☰ |
| `09-celular-guardado-20.png` | Celular: descuento del 20 % guardado |
| `10-celular-error-422-110.png` | Celular: error 422 con 110 % |

## Notas

- **Rango 1–99.** El mockup dice "entre 0 % y 90 %", pero el backend real (`ProductoService.aplicarDescuento`)
  acepta enteros de 1 a 99 (punto pendiente del Product Owner en la guía). La pantalla sigue al backend.
- **Por qué se envía el 110.** El campo avisa al instante que está fuera de rango, pero no bloquea el envío: así
  el backend es la única fuente de la regla y se ve el 422 que pide la tarea. Lo que no es un número entero
  (vacío, `12.5`, letras) no se envía.
- **Secciones 02 y 03 del mockup.** La lista de interesados y la confirmación de venta son de S3-T07 (E06). En su
  lugar, el panel muestra la lista de publicaciones propias para elegir cuál gestionar; el componente deja marcado
  dónde se agregan las secciones de S3-T07.
- **Barra inferior del mockup móvil.** Es parte del layout general (cabecera/pie), que no es de esta tarea; en
  celular se entra por el menú ☰.
- Las fotos de las semillas no existen en el disco del backend (404), por eso se ve el icono 🛍️ de respaldo.
