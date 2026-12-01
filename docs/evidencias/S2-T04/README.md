# Evidencia S2-T04 · Pantalla de perfil y medios de contacto (HU-05)

Prueba de punta a punta contra el **backend real** (Spring Boot, `java -jar target/demo-0.0.1-SNAPSHOT.jar`)
y **PostgreSQL 16** con las migraciones V1–V3 y la semilla `DataBase/db/seeds/S1_datos_prueba.sql`.
Frontend con `VITE_API_URL=http://localhost:8080` en `http://localhost:5173` (origen CORS del backend).
Usuario: `activa1@gmail.com` / `Campus123*`.

## Flujo probado (peticiones reales)

```
GET    /usuarios/yo                -> 200  (perfil sin contactos)
       WhatsApp "123-formato-invalido" -> bloqueado en el cliente, NO se envía
POST   /usuarios/yo/contactos      -> 201  WhatsApp "+57 312 456 7890" (público) -> se guarda 573124567890
POST   /usuarios/yo/contactos      -> 201  Instagram "@ana_activa" (público)
POST   /usuarios/yo/contactos      -> 201  Teléfono "+57 300 123 4567" (privado) -> +573001234567
POST   /usuarios/yo/contactos      -> 201  Correo "Ana.Contacto@Gmail.com" (privado) -> en minúsculas
PATCH  /usuarios/yo/contactos/4    -> 200  privado -> público
PATCH  /usuarios/yo/contactos/4    -> 200  público -> privado
       Nombre vacío -> bloqueado en el cliente
PATCH  /usuarios/yo                -> 200  "  Nicoll   Arias " -> "Nicoll Arias"
       Telegram "ab" -> bloqueado en el cliente
POST   /usuarios/yo/contactos      -> 201  Otro "Biblioteca central"
DELETE /usuarios/yo/contactos/5    -> 204
(recarga del navegador)
GET    /usuarios/yo                -> 200  nombre y 4 contactos persisten; vista pública solo WhatsApp e Instagram
```

Estado final en la base de datos:

```
 id |   tipo    |         valor          | es_publico
----+-----------+------------------------+------------
  1 | WHATSAPP  | 573124567890           | t
  2 | INSTAGRAM | @ana_activa            | t
  3 | TELEFONO  | +573001234567          | f
  4 | CORREO    | ana.contacto@gmail.com | f
usuarios.id = 2 -> nombre = 'Nicoll Arias'
```

## Capturas

| Archivo | Estado |
|---|---|
| `01-escritorio-normal.png` | Después de recargar: datos traídos del backend; la vista pública solo muestra los públicos (CA-05-02). |
| `02-escritorio-error-formato.png` | WhatsApp con formato inválido: no se envía y se muestra el error. |
| `03-escritorio-exito.png` | Contactos agregados (201). |
| `04-escritorio-editar-nombre.png` | Validación del nombre (obligatorio, máx. 120). |
| `05-escritorio-sin-contactos.png` | Estado vacío (usuario sin contactos). |
| `06-celular-menu.png` | Celular (390 px): acceso a "Mi Perfil" desde el menú ☰. |
| `07-celular-normal.png` | Celular: pantalla completa en una sola columna. |
| `08-celular-error-formato.png` | Celular: error de formato al agregar un contacto. |
