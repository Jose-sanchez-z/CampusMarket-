// =====================================================================
// S3-T04 · Servicio del panel de descuentos del vendedor (HU-11).
// Contrato del backend (ProductoController, S3-T11):
//   GET    /productos/mios                 -> 200 [ProductoResponse] (solo con sesión)
//   PUT    /productos/{id}/descuento       { porcentaje } -> 200 ProductoResponse
//                                          · 422 PORCENTAJE_INVALIDO (fuera de 1-99)
//                                          · 409 PRODUCTO_YA_VENDIDO · 404 (no existe o no es tuyo)
//   DELETE /productos/{id}/descuento       -> 204 · 404 DESCUENTO_NO_ENCONTRADO · 409 · 404
// ProductoResponse trae: precio (base, nunca cambia), precioFinal y descuentoPorcentaje.
// =====================================================================
import { peticion } from './api'

/** Publicaciones del usuario en sesión (todas sus publicaciones, en cualquier estado). */
export async function listarMisProductos() {
  const { datos } = await peticion('/productos/mios')
  return Array.isArray(datos) ? datos : []
}

/** Crea o actualiza el descuento. Devuelve el producto con el precioFinal calculado por el backend. */
export async function guardarDescuento(id, porcentaje) {
  const { datos } = await peticion(`/productos/${id}/descuento`, { metodo: 'PUT', cuerpo: { porcentaje } })
  return datos
}

/** Retira el descuento vigente (204 sin cuerpo). */
export async function quitarDescuento(id) {
  await peticion(`/productos/${id}/descuento`, { metodo: 'DELETE' })
}
