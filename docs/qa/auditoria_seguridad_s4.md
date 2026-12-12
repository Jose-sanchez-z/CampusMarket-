# Auditoría de seguridad · Sprint 4 · S4-T09

**Responsable:** E07 (William) · **Rama sugerida:** `feature/S4-T09-william` · **Estado:** EJECUTADO (40 pruebas: 0 fallos, 3 omitidas esperando S4-T11)

> Resultado de `.\mvnw.cmd test "-Dtest=Seguridad*Test"`: **Tests run: 40, Failures: 0, Errors: 0, Skipped: 3 · BUILD SUCCESS**
> (Autorización 18 con 3 omitidas, Sesión 9, Tokens 13). Los hallazgos de la sección 3 salen de leer el código.

## 1. Alcance

Pruebas negativas de tokens (HU-02, HU-04), sesión (HU-03, HU-04), autorización horizontal (IDOR) y vertical (HU-06, HU-15)
y privacidad de contactos (HU-05, HU-10). Convención de severidad: **Crítica**, **Media**, **Baja**.
Regla: cualquier fuga de contacto privado o salto de rol ADMIN es Crítica y se avisa de inmediato.

## 2. Matriz de casos

| # | Caso | Clase de prueba | Esperado | Resultado |
|---|------|-----------------|----------|-----------|
| T-01 | Verificación con token vencido | SeguridadTokensNegativoTest | 4xx, cuenta sigue PENDIENTE | ✅ PASS |
| T-02 | Verificación con token ya usado | ídem | 4xx, sigue PENDIENTE | ✅ PASS |
| T-03 | Verificación con token de otro usuario | ídem | 4xx, ninguna cuenta activada | ✅ PASS |
| T-04 | Verificación con caracteres alterados / inyección | ídem | 4xx | ✅ PASS |
| T-05 | Correo inexistente vs existente | ídem | mismo código (no revela cuentas) | ✅ PASS |
| T-06 | 5 fallos y luego token correcto | ídem | 429 | ✅ PASS |
| T-07 | 4.º reenvío consecutivo | ídem | 429 | ✅ PASS |
| T-08 | Recuperación: token vencido | ídem | 400, clave igual | ✅ PASS |
| T-09 | Recuperación: token usado | ídem | 400, clave igual | ✅ PASS |
| T-10 | Recuperación: token de otro usuario | ídem | solo cambia la clave de su dueño | ✅ PASS |
| T-11 | Recuperación: token alterado | ídem | 400 | ✅ PASS |
| T-12 | Recuperación: reutilizar token | ídem | 2.º intento 400 | ✅ PASS |
| T-13 | Recuperación: 10 fallos y luego token correcto | ídem | 429 | ✅ PASS |
| S-01 | Rutas protegidas sin cookie | SeguridadSesionNegativoTest | 401 | ✅ PASS |
| S-02 | Cookie alterada | ídem | 401 | ✅ PASS |
| S-03 | Cookie tras `logout` | ídem | 401 | ✅ PASS |
| S-04 | Cookie tras recuperar la clave (todas las sesiones) | ídem | 401 | ✅ PASS |
| S-05 | Recuperación fallida no revoca sesiones | ídem | sesión sigue activa | ✅ PASS |
| S-06 | Sesión vencida | ídem | 401 | ✅ PASS |
| S-07 | Cookie HttpOnly | ídem | HttpOnly | ✅ PASS |
| S-08 | Intentos de login fallidos ilimitados | ídem | documenta H-02 | ✅ PASS |
| A-01 | B edita producto de A | SeguridadAutorizacionNegativoTest | 403/404, sin cambios | ✅ PASS |
| A-02 | B retira producto de A | ídem | 403/404 | ✅ PASS |
| A-03 | B aplica descuento a producto de A | ídem | 403/404 | ✅ PASS |
| A-04 | B quita descuento a producto de A | ídem | 403/404 | ✅ PASS |
| A-05 | B ve intereses de producto de A | ídem | 403/404 | ✅ PASS |
| A-06 | B registra venta de producto de A | ídem | 403/404 | ✅ PASS |
| A-07 | B califica venta ajena; A se auto-califica | ídem | 403/404 | ✅ PASS |
| A-08 | Sin sesión sobre todo lo anterior | ídem | 401 | ✅ PASS |
| V-01 | Estudiante en `/admin/categorias` (GET/POST/PATCH) | ídem | 403 | ✅ PASS |
| V-02 | Sin sesión en `/admin/categorias` | ídem | 401 | ✅ PASS |
| V-03 | Estudiante en `GET /admin/productos` | ídem (`@Disabled`) | 403 | espera S4-T11 |
| V-04 | Estudiante/dueño en `PATCH /admin/productos/{id}/estado` | ídem (`@Disabled`) | 403 | ⏳ endpoint ya en Developers: activar y re-ejecutar |
| V-05 | Dueño reactiva producto moderado | ídem (`@Disabled`) | 409 `PRODUCTO_MODERADO` | espera S4-T11 |
| P-01 | Contacto privado en `GET /productos/{id}` (dueña, otro, anónimo) | ídem | nunca aparece | ✅ PASS |
| P-02 | Contacto privado del interesado en la lista de intereses | ídem | nunca aparece | ✅ PASS |
| P-03 | Contacto privado en listados | ídem | nunca aparece | ✅ PASS |

## 3. Hallazgos (por lectura de código; confirmar al ejecutar)

| ID | Sev. | Hallazgo | Recomendación |
|----|------|----------|---------------|
| H-01 | **Crítica** (disponibilidad) · **CERRADO** | `Developers` tenía dos entidades `Interes` y dos `InteresRepository` (`interes/` y `venta/`). Se eliminaron las de `venta/` y se apuntaron `ProductoService` y `DetalleCalificacionTest` a `interes.*`. Verificado: 84 tests en verde en la rama con el arreglo; el arreglo ya está en `Developers`. | Nada pendiente. |
| H-08 | **Crítica** (credencial) · **ABIERTO** | El historial de Git (commit `774f907`, S1-T08) toca `spring.mail.password` con un valor no vacío; se trata como filtrada. `Developers` hoy tiene el valor vacío. Borrar el archivo no la elimina del historial. | Revocar la contraseña de aplicación de `campusmarket84@gmail.com`, crear una nueva y leerla de `SPRING_MAIL_PASSWORD`. Pendiente del dueño de la cuenta (S4-T10). |
| H-02 | Media | `POST /auth/login` no limita intentos fallidos (fuerza bruta de contraseñas). Documentado en S-08. | Limitador por correo + IP con 429, como en verificación. |
| H-03 | Media | `IntentosLimiter` es en memoria y se indexa por `getRemoteAddr()`. Tras un proxy inverso todos comparten IP (un atacante bloquea a todos) y con varias instancias el límite se multiplica. | Usar `X-Forwarded-For` de proxy confiable y almacén compartido (BD/Redis). |
| H-04 | Baja | Bloqueo de verificación por correo permite a un tercero bloquear la verificación de una víctima (5 fallos/15 min). | Aceptado como compromiso; valorar CAPTCHA. |
| H-05 | Baja | Productos ajenos: unos endpoints dan 403 (editar, retirar) y otros 404 (descuento). Inconsistencia que, además, permite distinguir "existe pero ajeno" de "no existe". | Unificar en 404 (o en 403) para todos los endpoints de propietario. |
| H-06 | Baja | Códigos distintos para token inválido: verificación 422 y recuperación 400. | Unificar en el contrato. |
| H-09 | Baja | `CategoriaProductoTest` (línea 141) está desactualizado: `GET /productos` devuelve ahora un objeto paginado (`contenido`, `pagina`, ...) y el test cuenta `$.length()`. No es una vulnerabilidad, es una prueba rota. | Cambiar a `$.contenido.length()`. Lo corrige su autor. |
| H-10 | Baja | **Código distinto según la capa.** La evidencia de E08 indica que una imagen de más de 5 MiB da 422 en MockMvc, pero en HTTP real el servidor puede aplicar el límite multipart y responder 413 antes de llegar al servicio. El contrato dice 422. | Alinear contrato y comportamiento real (o documentar el 413). Verificar con una prueba HTTP real. |
| H-07 | Baja | Umbral de fallos en recuperación es 10/IP, el plan de correcciones decía 5. | Decisión pendiente con José. |

## 4. Conclusión

- **No se encontró** fuga de contactos privados, IDOR ni salto del rol ADMIN en lo probado.
- **Abierto:** H-08 (Crítica, credencial) hasta rotar la contraseña de aplicación. H-02 y H-03 (Media) son recomendaciones para S4-T10.
- **Pendiente de S4-T11:** `GET /admin/productos`, el error `PRODUCTO_MODERADO` y el campo `moderado` en `GET /productos/{id}` aún no están en `Developers`; sus pruebas siguen con `@Disabled`.
- Las pruebas de IDOR aceptan 403 o 404 (ver H-05): el contrato permite ambos, pero conviene unificar.

## 5. Cómo ejecutar

```powershell
cd backend
.\mvnw.cmd test "-Dtest=Seguridad*Test"
```

Los tres `@Disabled` se activan quitando la anotación cuando S4-T11 esté en `Developers`.
