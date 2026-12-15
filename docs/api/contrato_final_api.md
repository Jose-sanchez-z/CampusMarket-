# Contrato final de la API de CampusMarket

Contrato HTTP de HU-01 a HU-15 para Sprint 4. Las rutas son relativas a la URL del backend. Los ejemplos usan identificadores de muestra. Los cuerpos son JSON salvo las dos operaciones de carga de archivos. Las respuestas con fechas usan ISO 8601 UTC.

El login entrega la cookie HttpOnly `CM_SESION`. El cliente web envía `credentials: 'include'`. **Sesión** exige una cuenta activa. **Dueño**, **comprador** y **ADMIN** exigen además la relación o rol indicado. En rutas protegidas, una sesión ausente, revocada o vencida devuelve 401. Las rutas ADMIN devuelven 403 a los demás roles.

## Errores comunes

Todos los errores de los controladores incluyen `codigo`, `mensaje` y `campos`. El cliente puede mostrar `mensaje` y usar `codigo` para distinguir casos. `campos` es un objeto vacío cuando el error no procede de la validación de campos del DTO.

```json
{"codigo":"PRODUCTO_MODERADO","mensaje":"Esta publicación fue desactivada por un administrador.","campos":{}}
```

Un cuerpo ilegible o un parámetro de tipo incorrecto da 400. Los campos inválidos del DTO dan 400 con un mapa campo → mensaje. Un tipo de contenido no admitido da 415, un método no admitido da 405 y un fallo interno da 500 con un mensaje genérico. Las tablas muestran los resultados específicos de cada operación, además de estas reglas comunes.

## Identidad y sesión · HU-01 a HU-04

| Método y ruta | Acceso | Ejemplo de cuerpo | Respuestas |
|---|---|---|---|
| POST `/auth/registro` | Público | `{"nombre":"Ana","correo":"ana@gmail.com","password":"Campus123!"}` | 202 `{mensaje}` y cuenta pendiente. 400 datos o dominio inválidos. 409 correo duplicado. |
| POST `/auth/verificar` | Público | `{"correo":"ana@gmail.com","token":"123456"}` | 200 `{mensaje}`. 400 si el código no tiene seis dígitos. 422 código inválido, vencido o usado. 429 límite de intentos. |
| POST `/auth/reenviartoken` | Público | `{"correo":"ana@gmail.com"}` | 200 `{mensaje}`. 429 límite de reenvíos. |
| POST `/auth/login` | Público | `{"correo":"ana@gmail.com","password":"Campus123!"}` | 200 `{id,nombre,rol,fotoUrl}` y cookie. 401 credenciales incorrectas. 403 cuenta pendiente. |
| GET `/auth/yo` | Sesión | — | 200 `{id,nombre,correo,rol,fotoUrl}`. |
| POST `/auth/logout` | Sesión | — | 200 `{mensaje}`, revoca la sesión y caduca la cookie. |
| POST `/auth/recuperacion/solicitar` | Público | `{"correo":"ana@gmail.com"}` | 200 `{mensaje}` genérico, incluso para una cuenta inexistente o una solicitud limitada. |
| POST `/auth/recuperacion/confirmar` | Público | `{"token":"codigo-del-enlace","nuevaContrasena":"OtraClave123!"}` | 200 `{mensaje}`. 400 token inválido. 422 longitud de contraseña inválida. 429 límite de intentos. |

El registro valida el dominio configurado, nombre de hasta 100 caracteres y contraseña de 8 a 72 caracteres.

## Perfil y contactos · HU-05

| Método y ruta | Acceso | Ejemplo de cuerpo | Respuestas |
|---|---|---|---|
| GET `/usuarios/yo` | Sesión | — | 200 perfil propio con `id,nombre,correo,fotoUrl,contactos`. |
| POST `/usuarios/yo/foto` | Sesión | Multipart `archivo` | 200 perfil actualizado. 400 archivo ausente, 413 exceso de tamaño, 422 imagen inválida. |
| DELETE `/usuarios/yo/foto` | Sesión | — | 204 incluso si ya estaba sin foto. |
| PATCH `/usuarios/yo` | Sesión | `{"nombre":"Ana Pérez"}` | 200 perfil. 422 nombre inválido, más de 120 caracteres o campo ajeno al contrato. |
| POST `/usuarios/yo/contactos` | Sesión | `{"tipo":"WHATSAPP","valor":"573001234567","esPublico":true}` | 201 contacto. 422 tipo o valor inválido. |
| PATCH `/usuarios/yo/contactos/{id}` | Dueño del contacto | `{"esPublico":false}` | 200 contacto. 404 inexistente o ajeno. 422 visibilidad ausente. |
| DELETE `/usuarios/yo/contactos/{id}` | Dueño del contacto | — | 204 sin cuerpo. 404 inexistente o ajeno. |

El contacto propio contiene `id,tipo,valor,esPublico`. Los tipos son WHATSAPP, TELEFONO, CORREO, INSTAGRAM, TELEGRAM y OTRO. En la creación, la visibilidad predeterminada es privada.

## Categorías, publicación y catálogo · HU-06 a HU-11

| Método y ruta | Acceso | Parámetros o ejemplo de cuerpo | Respuestas |
|---|---|---|---|
| GET `/categorias` | Público | — | 200 lista de categorías activas con `id,nombre,activa`. |
| GET `/admin/categorias` | ADMIN | — | 200 lista de todas las categorías. |
| POST `/admin/categorias` | ADMIN | `{"nombre":"Libros"}` | 201 categoría. 400 nombre inválido. 409 nombre repetido. |
| PATCH `/admin/categorias/{id}` | ADMIN | `{"activa":false,"nombre":"Libros usados"}` | 200 categoría. Se puede enviar cualquiera de los dos campos. 400 cambio inválido, 404 inexistente, 409 duplicada. |
| POST `/productos` | Sesión | Multipart con parte `producto` de tipo application/json (ejemplo debajo) y de una a cinco partes `archivo` en orden | 201 producto disponible. 400 datos/parte ausente, 404 categoría inexistente, 413 límite de carga, 422 categoría inactiva o imagen inválida. |
| GET `/productos/mios` | Sesión | — | 200 lista de productos propios, incluidos inactivos y vendidos. |
| PUT `/productos/{id}` | Dueño | `{"titulo":"Manual","descripcion":"Bueno","categoriaId":3,"precio":50000,"cantidad":3}` | 200 producto. 400 datos inválidos, 403 ajeno, 404 inexistente, 422 vendido o categoría inactiva. |
| PATCH `/productos/{id}/estado` | Dueño | `{"estado":"INACTIVO"}` o `{"estado":"DISPONIBLE"}` | 200 producto. 400 estado desconocido, 403 ajeno, 404 inexistente, 409 PRODUCTO_MODERADO. 422 TRANSICION_INVALIDA al solicitar VENDIDO o PRODUCTO_YA_VENDIDO al intentar modificar una venta cerrada. |
| POST `/productos/{id}/imagenes` | Dueño | Multipart, parte binaria `archivo` | 201 imagen. 403 ajeno, 404 inexistente, 413 límite de carga, 422 imagen inválida o límite de cinco imágenes. |
| DELETE `/productos/{id}/imagenes/{imagenId}` | Dueño | — | 204. 403 ajeno, 404 producto/imagen inexistente o imagen ajena al producto, 422 última imagen. |
| GET `/productos` | Público | `?busqueda=manual&categoria=3&precioMin=100&precioMax=50000&pagina=0&tamano=12` | 200 página. 422 PAGINACION_INVALIDA o RANGO_PRECIO_INVALIDO. |
| GET `/productos/{id}` | Público, con detalle adicional según sesión | — | 200 detalle. 404 inexistente o inactivo para cualquiera salvo dueño y ADMIN. |
| PUT `/productos/{id}/descuento` | Dueño | `{"porcentaje":20}` | 200 producto. 404 ajeno/inexistente, 409 vendido, 422 PORCENTAJE_INVALIDO fuera de 1 a 99. |
| DELETE `/productos/{id}/descuento` | Dueño | — | 204. 404 ajeno, inexistente o sin descuento. 409 vendido. |

La parte JSON de la publicación tiene los mismos cinco campos que el PUT. El precio mínimo es 0.01. Las imágenes admitidas son JPG, PNG y WEBP de hasta 5 MiB cada una.

En el catálogo todos los filtros son opcionales. La búsqueda usa título y descripción. El precio se filtra después del descuento. Solo cuentan los productos disponibles de categorías activas. La primera página es 0, el tamaño predeterminado es 12 y el máximo es 48. La respuesta contiene `contenido,pagina,tamano,totalElementos,totalPaginas,ultima`. Una página sin coincidencias devuelve una lista vacía.

Cada producto contiene `id,titulo,descripcion,cantidad,precio,precioFinal,descuentoPorcentaje,estado,moderado,categoriaId,categoriaNombre,vendedorId,vendedorNombre,imagenPrincipal,imagenes,fechaCreacion`. Las imágenes incluyen `id,url,tipoMime,tamanoBytes`. Las URL relativas de imagen se resuelven contra el backend.

El detalle añade `vendedorFotoUrl,contactosPublicos,esPropietario,yaMostreInteres,miVenta`. Sin sesión, la lista de contactos está vacía. Cada contacto público del detalle tiene `id,tipo,valor`. Solo el comprador ve su `miVenta` con `id,fecha,cantidad,calificada,estrellas,comentario`. Para los demás es null.

## Interés, venta y calificación · HU-12 a HU-14

| Método y ruta | Acceso | Ejemplo de cuerpo | Respuestas |
|---|---|---|---|
| POST `/productos/{id}/intereses` | Sesión | — | 201 `{id,productoId,fecha}`. 403 sobre producto propio. 404 inexistente/inactivo. 409 interés duplicado o producto vendido. |
| GET `/productos/{id}/intereses` | Dueño | — | 200 `{items,total}`. Cada ítem contiene `interesId,comprador,contactos,fecha`. Comprador contiene `id,nombre` y sus contactos públicos contienen `tipo,valor`. 404 inexistente o ajeno. |
| POST `/productos/{id}/venta` | Dueño | `{"compradorId":10,"cantidad":2}` | 201 `{ventaId,productoId,compradorId,vendedorId,fecha,cantidad,cantidadRestante}`. 404 inexistente o ajeno. 409 vendido/inactivo. 422 comprador inválido o sin interés previo. |
| POST `/ventas/{id}/calificacion` | Comprador de la venta | `{"estrellas":5,"comentario":"Todo bien"}` | 201 `{id,ventaId,estrellas,comentario,fechaCreacion}`. 403 tercero o vendedor. 404 venta inexistente. 409 CALIFICACION_DUPLICADA, incluso con solicitudes simultáneas. 422 estrellas fuera de 1–5 o comentario de más de 500 caracteres. |

Los historiales `GET /ventas/mis-compras` y `GET /productos/compras` incluyen la cantidad adquirida. La cantidad de la venta por defecto es 1. Si se exceden las existencias o se repite comprador se devuelve 409. Solo agotar el saldo cambia el producto a VENDIDO. La creación de la venta y el cambio de estado se confirman en una transacción.

## Moderación · HU-15

| Método y ruta | Acceso | Parámetros o ejemplo de cuerpo | Respuestas |
|---|---|---|---|
| GET `/admin/productos` | ADMIN | `?busqueda=manual&estado=INACTIVO&pagina=0&tamano=15` | 200 página de productos, incluidos vendidos, inactivos y moderados. Todos los filtros son opcionales. 422 filtro de estado o paginación inválidos. |
| PATCH `/admin/productos/{id}/estado` | ADMIN | `{"estado":"INACTIVO","motivo":"Contenido inapropiado"}` o `{"estado":"DISPONIBLE"}` | 200 producto. 404 inexistente. 409 PRODUCTO_YA_VENDIDO o PRODUCTO_NO_MODERADO al reactivar. 422 ESTADO_INVALIDO o MOTIVO_INVALIDO. |

El listado administrativo usa los mismos campos de paginación que el catálogo, con tamaño predeterminado 15 y máximo 48. El motivo es opcional y admite hasta 300 caracteres. La desactivación marca `moderado=true` y oculta la publicación del catálogo y de las búsquedas públicas. La reactivación administrativa limpia el motivo y la marca.
