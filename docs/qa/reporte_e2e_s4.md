# S4-T07 · Publicación a calificación

**Resultado: dos escenarios aprobados y uno bloqueado en la interfaz.** Se ejecutó en Chromium contra Vue/Vite, Spring Boot y PostgreSQL 16 reales en una base exclusiva de QA. Revisión de aplicación `1c37377` de main (incluye el PR #140 de Developers). Se aplicaron V1–V6 y las semillas S1–S3 con el script de E09. Se usaron cuatro cuentas activadas en sesiones de navegador independientes y un contexto anónimo.

| Escenario | Resultado observado |
|---|---|
| 1 · Compraventa | Ana publicó con foto a 50.000 COP, editó la descripción y aplicó 20 %. Luis filtró por título y abrió el detalle, con 40.000 COP y el contacto público de WhatsApp. Registró interés (201), Ana lo seleccionó y confirmó la venta (201). Luis calificó con cinco estrellas y comentario (201). |
| 2 · Moderación | El panel ADMIN redirigió al catálogo. Por API, el administrador encontró y desactivó el artículo (200). El catálogo filtrado quedó vacío, el detalle anónimo respondió 404 y el intento del dueño de reactivar respondió 409 con código PRODUCTO_MODERADO. |
| 3 · Negativos | Repetir la venta con el mismo comprador devolvió 409. Calificar como tercero devolvió 403. Desactivar el segundo artículo como estudiante devolvió 403. |

## Defecto que impide cerrar el escenario 2

**Responsable funcional: E05 (S4-T05, #48).** Iniciar sesión con la cuenta de demostración ADMIN y abrir `/admin/productos`. Se espera el listado con acción de desactivación. La navegación del frontend termina en `/catalogo`. La ruta solicitada es un GET sin cuerpo al frontend; Vite sirve la aplicación y Vue redirige antes de que se solicite el listado. [Captura del resultado](s4-t07/defecto-panel-admin.png)

En la ejecución, el producto de moderación fue el 12. La alternativa por API fue `PATCH /admin/productos/12/estado` con `{"estado":"INACTIVO","motivo":"Prueba de moderación"}`. Respondió 200 con estado INACTIVO y moderado verdadero. Repetir el recorrido en la interfaz cuando se integre el panel.

## Material para E04

[CP-07 · Publicación con foto](s4-t07/CP-07.png) · [CP-08 · Edición persistida](s4-t07/CP-08.png) · [CP-12 · Interés registrado](s4-t07/CP-12.png) · [CP-13 · Venta confirmada](s4-t07/CP-13.png) · [CP-14 · Calificación registrada](s4-t07/CP-14.png).

## Repetición

1. Crear una base PostgreSQL exclusiva de QA. Desde la raíz ejecutar `DATABASE_URL=postgresql://usuario:clave@localhost:5432/base_qa bash DataBase/scripts/reset.sh --seed`. Este comando reemplaza el esquema de la base indicada.
2. Arrancar el backend contra esa misma base y Vite con `VITE_API_URL` apuntando al backend. Configurar el origen CORS de Vite.
3. En un entorno Python instalar Playwright con `pip install playwright` y Chromium con `python -m playwright install chromium`.
4. Ejecutar `python docs/qa/s4-t07/recorrido.py`. Las variables opcionales WEB_URL y API_URL permiten cambiar los puertos 5173 y 8080. CHROMIUM permite seleccionar un ejecutable instalado. El script crea publicaciones con nombres únicos y guarda las capturas junto al script.

La salida distinta de cero señala el bloqueo del panel incluso si pasa la alternativa por API. La interacción con el futuro panel deberá verificarse cuando se integre S4-T05.
