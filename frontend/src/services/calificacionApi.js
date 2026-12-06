// =====================================================================
// S3-T08 · Servicio de calificación de una compra (HU-14).
//   POST /ventas/{id}/calificacion   { estrellas, comentario }
//   201 { id, ventaId, estrellas, comentario, fecha | fechaCreacion }
//   409 VENTA_YA_CALIFICADA (o CALIFICACION_DUPLICADA) · 403 · 404 · 422
// La venta sale de miVenta.id del detalle; quién es el comprador lo decide el backend con la sesión.
// Los errores son ApiError (api.js): status + datos = { codigo, mensaje, campos? }.
// =====================================================================
import { peticion } from './api'

export async function calificarVenta(ventaId, { estrellas, comentario }) {
  const texto = (comentario ?? '').trim()
  const { datos } = await peticion(`/ventas/${ventaId}/calificacion`, {
    metodo: 'POST',
    cuerpo: { estrellas, comentario: texto },
  })
  return datos
}
