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

---

## Corrección Sprint 2 · Persistencia y privacidad de contactos (3 de diciembre de 2026)

Pedido en la sección 6, tarea 3, del *Plan de correcciones*. Mismo entorno real: PostgreSQL 16 (migraciones
`V1`–`V5`, semillas `S1` + `S2`), backend en `http://localhost:8080`, frontend en `http://localhost:5173` con
`VITE_API_SIMULADA=false`. Capturas en `correcciones/`, tomadas con Playwright a 1280 px.

Punto de partida: se borraron los 2 contactos que trae la semilla S2 para `activa1@gmail.com`, así la prueba
empieza sin contactos.

| # | Paso | Resultado | Estado |
|---|---|---|---|
| 1 | Crear 1 contacto público y 1 privado (más un tercero privado para eliminarlo después) | `POST /usuarios/yo/contactos → 201` ×3: WhatsApp `+57 312 456 7890` (público), Teléfono `+57 300 123 4567` (privado), Otro "Biblioteca central, piso 2" (privado). La vista pública solo muestra el WhatsApp | ✅ |
| 2 | Recargar la página | `GET /usuarios/yo → 200`: los 3 contactos siguen con la misma visibilidad | ✅ |
| 3 | Cambiar visibilidad | Teléfono privado → público (`PATCH → 200`), recarga: la vista pública muestra WhatsApp + Teléfono. Luego vuelve a privado (`PATCH → 200`) | ✅ |
| 4 | Eliminar 1 contacto | `DELETE /usuarios/yo/contactos/{id} → 204` ("Otro"). Tras recargar quedan 2 y la **vista pública solo muestra el WhatsApp** | ✅ |
| 5 | Entrar con `activa2@gmail.com` | Su perfil solo trae sus propios contactos; ningún dato de `activa1` aparece en `GET /usuarios/yo`. Intentar modificar o borrar el contacto privado de `activa1` con la sesión de `activa2`: `PATCH → 404` y `DELETE → 404` `{"mensaje":"Contacto no encontrado"}` | ✅ |

Estado final en la base de datos:

```
 id |      correo       |   tipo    |     valor     | es_publico
----+-------------------+-----------+---------------+------------
  3 | activa2@gmail.com | TELEFONO  | 3109998877    | f
  4 | activa2@gmail.com | INSTAGRAM | @luis_campus  | t
  8 | activa1@gmail.com | WHATSAPP  | 573124567890  | t
  9 | activa1@gmail.com | TELEFONO  | +573001234567 | f
```

| Captura (`correcciones/`) | Qué muestra |
|---|---|
| `c01-inicio-sin-contactos.png` | `activa1` sin contactos (estado vacío) |
| `c02-creados-publico-y-privado.png` | Contactos creados; vista pública solo con el público |
| `c03-tras-recargar-persisten.png` | Después de recargar: todo persiste |
| `c04-visibilidad-telefono-publico.png` | Teléfono pasado a público y recargado: aparece en la vista pública |
| `c05-eliminado-y-vista-publica.png` | "Otro" eliminado, teléfono de nuevo privado: la vista pública solo muestra el WhatsApp |
| `c06-activa2-no-ve-privados-de-activa1.png` | Sesión de `activa2`: solo sus contactos; `PATCH`/`DELETE` al contacto de `activa1` → `404` |

**Decisión 4 (Sprint 3):** mostrar los contactos públicos en el detalle del producto queda diferido al Sprint 3.
Por ahora "otro estudiante" solo puede ver la *Vista Pública del Vendedor* de su propio perfil; la privacidad
entre cuentas se demuestra con la sesión de `activa2` (paso 5).
