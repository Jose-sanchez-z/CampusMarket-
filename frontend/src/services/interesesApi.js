// =====================================================================
// S3-T07 · Servicio de interés (HU-12) y venta (HU-13).
// Contratos: docs/api/intereses-contrato.yaml y docs/api/ventas-contrato.yaml
//   POST /productos/{id}/intereses            (sin cuerpo)  -> 201 { id, productoId, fecha }
//        · 403 VENDEDOR_NO_PUEDE_INTERESARSE · 409 INTERES_DUPLICADO · 409 PRODUCTO_NO_DISPONIBLE · 404
//   GET  /productos/{id}/intereses            (solo el dueño) -> 200 { items, total }
//   POST /productos/{id}/venta                { compradorId, cantidad } (solo el dueño) -> 201 { ventaId, ... }
//        · 409 PRODUCTO_YA_VENDIDO · 409 PRODUCTO_NO_DISPONIBLE · 422 COMPRADOR_SIN_INTERES
//        · 422 COMPRADOR_INVALIDO · 404
// El comprador del interés y el vendedor de la venta salen SIEMPRE de la sesión (cookie CM_SESION).
// Los errores son ApiError (api.js): status + datos = { codigo, mensaje }.
// =====================================================================
import { peticion } from './api'

/** Registra el interés del usuario en sesión. No lleva cuerpo. */
export async function mostrarInteres(productoId) {
  const { datos } = await peticion(`/productos/${productoId}/intereses`, { metodo: 'POST' })
  return datos
}

/** Interesados del producto (solo el dueño). Devuelve { items, total }. */
export async function listarInteresados(productoId) {
  const { datos } = await peticion(`/productos/${productoId}/intereses`)
  return { items: Array.isArray(datos?.items) ? datos.items : [], total: datos?.total ?? 0 }
}

/** Cierra la venta con el comprador elegido de la lista. */
export async function registrarVenta(productoId, compradorId, cantidad = 1) {
  const { datos } = await peticion(`/productos/${productoId}/venta`, {
    metodo: 'POST',
    cuerpo: { compradorId, cantidad },
  })
  return datos
}
