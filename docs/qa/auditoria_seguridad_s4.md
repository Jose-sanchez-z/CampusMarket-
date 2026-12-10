# Auditoría de seguridad · Sprint 4 · S4-T09

**Responsable:** E07 (William) · **Rama sugerida:** `feature/S4-T09-william` · **Estado:** BORRADOR (pruebas escritas, aún sin ejecutar)

> ⚠️ Las pruebas se escribieron sin poder compilarlas. Los resultados de la columna "Resultado" se completan
> tras ejecutar `.\mvnw.cmd test` en `backend/`. Los hallazgos de abajo salen de **leer el código**, no de ejecutarlo.

## 1. Alcance

Pruebas negativas de tokens (HU-02, HU-04), sesión (HU-03, HU-04), autorización horizontal (IDOR) y vertical (HU-06, HU-15)
y privacidad de contactos (HU-05, HU-10). Convención de severidad: **Crítica**, **Media**, **Baja**.
Regla: cualquier fuga de contacto privado o salto de rol ADMIN es Crítica y se avisa de inmediato.

## 2. Matriz de casos

| # | Caso | Clase de prueba | Esperado | Resultado |
|---|------|-----------------|----------|-----------|
| T-01 | Verificación con token vencido | SeguridadTokensNegativoTest | 4xx, cuenta sigue PENDIENTE | ☐ |
| T-02 | Verificación con token ya usado | ídem | 4xx, sigue PENDIENTE | ☐ |
| T-03 | Verificación con token de otro usuario | ídem | 4xx, ninguna cuenta activada | ☐ |
| T-04 | Verificación con caracteres alterados / inyección | ídem | 4xx | ☐ |
| T-05 | Correo inexistente vs existente | ídem | mismo código (no revela cuentas) | ☐ |
| T-06 | 5 fallos y luego token correcto | ídem | 429 | ☐ |
| T-07 | 4.º reenvío consecutivo | ídem | 429 | ☐ |
| T-08 | Recuperación: token vencido | ídem | 400, clave igual | ☐ |
| T-09 | Recuperación: token usado | ídem | 400, clave igual | ☐ |
| T-10 | Recuperación: token de otro usuario | ídem | solo cambia la clave de su dueño | ☐ |
| T-11 | Recuperación: token alterado | ídem | 400 | ☐ |
| T-12 | Recuperación: reutilizar token | ídem | 2.º intento 400 | ☐ |
| T-13 | Recuperación: 10 fallos y luego token correcto | ídem | 429 | ☐ |
| S-01 | Rutas protegidas sin cookie | SeguridadSesionNegativoTest | 401 | ☐ |
| S-02 | Cookie alterada | ídem | 401 | ☐ |
| S-03 | Cookie tras `logout` | ídem | 401 | ☐ |
| S-04 | Cookie tras recuperar la clave (todas las sesiones) | ídem | 401 | ☐ |
| S-05 | Recuperación fallida no revoca sesiones | ídem | sesión sigue activa | ☐ |
| S-06 | Sesión vencida | ídem | 401 | ☐ |
| S-07 | Cookie HttpOnly | ídem | HttpOnly | ☐ |
| S-08 | Intentos de login fallidos ilimitados | ídem | documenta H-02 | ☐ |
| A-01 | B edita producto de A | SeguridadAutorizacionNegativoTest | 403/404, sin cambios | ☐ |
| A-02 | B retira producto de A | ídem | 403/404 | ☐ |
| A-03 | B aplica descuento a producto de A | ídem | 403/404 | ☐ |
| A-04 | B quita descuento a producto de A | ídem | 403/404 | ☐ |
| A-05 | B ve intereses de producto de A | ídem | 403/404 | ☐ |
| A-06 | B registra venta de producto de A | ídem | 403/404 | ☐ |
| A-07 | B califica venta ajena; A se auto-califica | ídem | 403/404 | ☐ |
| A-08 | Sin sesión sobre todo lo anterior | ídem | 401 | ☐ |
| V-01 | Estudiante en `/admin/categorias` (GET/POST/PATCH) | ídem | 403 | ☐ |
| V-02 | Sin sesión en `/admin/categorias` | ídem | 401 | ☐ |
| V-03 | Estudiante en `GET /admin/productos` | ídem (`@Disabled`) | 403 | espera S4-T11 |
| V-04 | Estudiante/dueño en `PATCH /admin/productos/{id}/estado` | ídem (`@Disabled`) | 403 | espera S4-T11 |
| V-05 | Dueño reactiva producto moderado | ídem (`@Disabled`) | 409 `PRODUCTO_MODERADO` | espera S4-T11 |
| P-01 | Contacto privado en `GET /productos/{id}` (dueña, otro, anónimo) | ídem | nunca aparece | ☐ |
| P-02 | Contacto privado del interesado en la lista de intereses | ídem | nunca aparece | ☐ |
| P-03 | Contacto privado en listados | ídem | nunca aparece | ☐ |

## 3. Hallazgos (por lectura de código; confirmar al ejecutar)

| ID | Sev. | Hallazgo | Recomendación |
|----|------|----------|---------------|
| H-01 | **Crítica** (disponibilidad) | `Developers` tiene dos entidades `Interes` y dos beans `interesRepository` (`interes/` y `venta/`). Lo esperable es que la aplicación y todos los `@SpringBootTest` fallen al arrancar. **Por confirmar** con `.\mvnw.cmd test`. | Borrar `venta/Interes.java` y `venta/InteresRepository.java`, y apuntar `ProductoService` y `DetalleCalificacionTest` a `interes.*`. |
| H-02 | Media | `POST /auth/login` no limita intentos fallidos (fuerza bruta de contraseñas). Documentado en S-08. | Limitador por correo + IP con 429, como en verificación. |
| H-03 | Media | `IntentosLimiter` es en memoria y se indexa por `getRemoteAddr()`. Tras un proxy inverso todos comparten IP (un atacante bloquea a todos) y con varias instancias el límite se multiplica. | Usar `X-Forwarded-For` de proxy confiable y almacén compartido (BD/Redis). |
| H-04 | Baja | Bloqueo de verificación por correo permite a un tercero bloquear la verificación de una víctima (5 fallos/15 min). | Aceptado como compromiso; valorar CAPTCHA. |
| H-05 | Baja | Productos ajenos: unos endpoints dan 403 (editar, retirar) y otros 404 (descuento). Inconsistencia que, además, permite distinguir "existe pero ajeno" de "no existe". | Unificar en 404 (o en 403) para todos los endpoints de propietario. |
| H-06 | Baja | Códigos distintos para token inválido: verificación 422 y recuperación 400. | Unificar en el contrato. |
| H-07 | Baja | Umbral de fallos en recuperación es 10/IP, el plan de correcciones decía 5. | Decisión pendiente con José. |

Pendiente de revisar al llegar S4-T11: `moderado` en `GET /productos/{id}`, 403 para estudiantes y regla `PRODUCTO_MODERADO`.

## 4. Cómo ejecutar

```powershell
cd backend
.\mvnw.cmd test "-Dtest=Seguridad*Test"
```

Los tres `@Disabled` se activan quitando la anotación cuando S4-T11 esté en `Developers`.
