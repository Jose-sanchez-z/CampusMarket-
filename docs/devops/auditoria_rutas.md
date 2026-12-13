# CampusMarket · Auditoría de rutas

Base revisada en main, ae5833d. El cliente es Vue 3 con Vite.
Las líneas originales de frontend/src/services/api.js (10, 52 y 54) concatenaban la base y la ruta
con credenciales. Al configurar la URL absoluta de Render terminada en /api, la solicitud
omitía Vercel y llegaba a Spring con un segmento adicional. No hay un segundo /api en los servicios.
frontend/vercel.json (3) también contenía un dominio de ejemplo que afectaba al modo proxy.

El dominio confirmado por Render es `campusmarket-orn6.onrender.com`. El proxy anterior usaba por error un cero al final del subdominio.

## Comparación antes del ajuste

La primera columna representa peticiones directas al dominio inicialmente reportado con la variable reportada.
Tras el ajuste, la base directa pierde /api. Con VITE_API_URL=/api, el navegador usa la primera columna
en Vercel y la reescritura envía la segunda a Render. En ambos casos coinciden método y ruta.
Los parámetros de consulta se omiten. Las referencias Java son relativas a backend/src/main/java/com/campusmarket/demo/.

| Ruta llamada por frontend | Ruta real en Spring Boot | Estado antes → después | Controlador |
|---|---|---|---|
| `POST /api/auth/login` | `POST /auth/login` | Discrepancia → Coincide | `auth/AuthController.java:54` |
| `POST /api/auth/logout` | `POST /auth/logout` | Discrepancia → Coincide | `auth/AuthController.java:89` |
| `GET /api/auth/yo` | `GET /auth/yo` | Discrepancia → Coincide | `auth/AuthController.java:99` |
| `POST /api/auth/recuperacion/solicitar` | `POST /auth/recuperacion/solicitar` | Discrepancia → Coincide | `auth/RecuperacionController.java:31` |
| `POST /api/auth/recuperacion/confirmar` | `POST /auth/recuperacion/confirmar` | Discrepancia → Coincide | `auth/RecuperacionController.java:38` |
| `POST /api/auth/registro` | `POST /auth/registro` | Discrepancia → Coincide | `auth/RegistroController.java:22` |
| `POST /api/auth/verificar` | `POST /auth/verificar` | Discrepancia → Coincide | `auth/VerificacionController.java:21` |
| `POST /api/auth/reenviartoken` | `POST /auth/reenviartoken` | Discrepancia → Coincide | `auth/VerificacionController.java:29` |
| `GET /api/categorias` | `GET /categorias` | Discrepancia → Coincide | `categoria/CategoriaController.java:38` |
| `GET /api/admin/categorias` | `GET /admin/categorias` | Discrepancia → Coincide | `categoria/CategoriaController.java:45` |
| `POST /api/admin/categorias` | `POST /admin/categorias` | Discrepancia → Coincide | `categoria/CategoriaController.java:52` |
| `PATCH /api/admin/categorias/{id}` | `PATCH /admin/categorias/{id}` | Discrepancia → Coincide | `categoria/CategoriaController.java:60` |
| `POST /api/productos/{id}/intereses` | `POST /productos/{id}/intereses` | Discrepancia → Coincide | `interes/InteresController.java:24` |
| `GET /api/productos/{id}/intereses` | `GET /productos/{id}/intereses` | Discrepancia → Coincide | `interes/InteresController.java:29` |
| `GET /api/usuarios/yo` | `GET /usuarios/yo` | Discrepancia → Coincide | `perfil/PerfilController.java:34` |
| `PATCH /api/usuarios/yo` | `PATCH /usuarios/yo` | Discrepancia → Coincide | `perfil/PerfilController.java:39` |
| `POST /api/usuarios/yo/contactos` | `POST /usuarios/yo/contactos` | Discrepancia → Coincide | `perfil/PerfilController.java:45` |
| `DELETE /api/usuarios/yo/contactos/{id}` | `DELETE /usuarios/yo/contactos/{id}` | Discrepancia → Coincide | `perfil/PerfilController.java:51` |
| `PATCH /api/usuarios/yo/contactos/{id}` | `PATCH /usuarios/yo/contactos/{id}` | Discrepancia → Coincide | `perfil/PerfilController.java:57` |
| `GET /api/admin/productos` | `GET /admin/productos` | Discrepancia → Coincide | `producto/ModeracionProductoController.java:22` |
| `PATCH /api/admin/productos/{id}/estado` | `PATCH /admin/productos/{id}/estado` | Discrepancia → Coincide | `producto/ModeracionProductoController.java:29` |
| `GET /api/productos` | `GET /productos` | Discrepancia → Coincide | `producto/ProductoController.java:55` |
| `GET /api/productos/mios` | `GET /productos/mios` | Discrepancia → Coincide | `producto/ProductoController.java:74` |
| `GET /api/productos/{id}` | `GET /productos/{id}` | Discrepancia → Coincide | `producto/ProductoController.java:80` |
| `POST /api/productos` | `POST /productos` | Discrepancia → Coincide | `producto/ProductoController.java:87` |
| `PUT /api/productos/{id}` | `PUT /productos/{id}` | Discrepancia → Coincide | `producto/ProductoController.java:101` |
| `PATCH /api/productos/{id}/estado` | `PATCH /productos/{id}/estado` | Discrepancia → Coincide | `producto/ProductoController.java:110` |
| `PUT /api/productos/{id}/descuento` | `PUT /productos/{id}/descuento` | Discrepancia → Coincide | `producto/ProductoController.java:120` |
| `DELETE /api/productos/{id}/descuento` | `DELETE /productos/{id}/descuento` | Discrepancia → Coincide | `producto/ProductoController.java:131` |
| `POST /api/productos/{id}/imagenes` | `POST /productos/{id}/imagenes` | Discrepancia → Coincide | `producto/ProductoController.java:139` |
| `DELETE /api/productos/{id}/imagenes/{imagenId}` | `DELETE /productos/{id}/imagenes/{imagenId}` | Discrepancia → Coincide | `producto/ProductoController.java:149` |
| `POST /api/ventas/{id}/calificacion` | `POST /ventas/{id}/calificacion` | Discrepancia → Coincide | `venta/VentaCalificacionController.java:26` |
| `GET /api/ventas/mis-compras` | `GET /ventas/mis-compras` | Discrepancia → Coincide | `venta/VentaController.java:25` |
| `POST /api/productos/{id}/venta` | `POST /productos/{id}/venta` | Discrepancia → Coincide | `venta/VentaController.java:31` |
| `GET /api/imagenes/{archivo}` | `GET /imagenes/{archivo}` | Discrepancia → Coincide | `config/WebConfig.java:55` |

Spring también publica GET /productos/compras (ProductoController.java, línea 67).
La interfaz consulta GET /ventas/mis-compras. Las URL externas de imágenes mantienen su origen.

## Sesión y CORS

- backend/pom.xml (47) incluye spring-security-crypto. La autorización usa Spring MVC y
  @RequiereSesion en sesion/SesionInterceptor.java (36–63). OPTIONS pasa sin consultar sesión.
  /error y los métodos públicos sin anotación quedan accesibles. /auth/yo exige sesión.
- config/WebConfig.java (26–33, 43–48) acepta orígenes exactos separados por coma y credenciales.
  La lista explícita de cabeceras cubre el cliente actual. Spring ya admitía cabeceras por defecto.
- backend/src/main/resources/application.properties (19–21) y auth/AuthController.java (43–44,
  83–84, 94, 105–112) controlan CM_SESION, HttpOnly, Path=/, Secure y SameSite.
  Local usa localhost:5173 y localhost:8080 con false/Lax. En HTTPS directo se requiere true/None
  y el navegador puede bloquear cookies de terceros. Con proxy se recomienda true/Lax.
- Tras desplegar, comprobar que OPTIONS /auth/registro directo con Origin de Vercel y
  Access-Control-Request-Method POST responde 2xx y permite el origen y las credenciales.
  GET /auth/yo sin cookie debe devolver 401 JSON. Tras iniciar sesión debe devolver 200 incluso al recargar.
