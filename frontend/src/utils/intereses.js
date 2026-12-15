// =====================================================================
// S3-T07 · Reglas puras (sin Vue) del flujo interés → selección → venta.
// Se pueden probar con `npm test`.
// Los errores llegan como ApiError (services/api.js): { status, datos: { codigo, mensaje } }.
// =====================================================================

export const ESTADO_DISPONIBLE = 'DISPONIBLE'

/** CA-12-02: el botón no existe para el dueño ni si el producto no está disponible. */
export function puedeVerBotonInteres({ esPropietario, estado }) {
  return !esPropietario && estado === ESTADO_DISPONIBLE
}

/** La lista de interesados es solo del dueño y solo con el producto DISPONIBLE. */
export function puedeVerLista({ esPropietario, estado }) {
  return Boolean(esPropietario) && estado === ESTADO_DISPONIBLE
}

function leer(err) {
  return {
    status: err?.status,
    codigo: err?.datos?.codigo,
    mensaje: err?.datos?.mensaje || (err?.status === 0 ? err?.message : ''),
  }
}

/**
 * Qué hace el botón de interés ante un error.
 * -> { registrado, aviso, refrescar }
 *  - registrado: se deja el botón como "Ya mostraste interés" (CA-12-01).
 *  - refrescar: hay que volver a pedir el detalle (el aviso se muestra en la vista).
 */
export function resolverErrorInteres(err) {
  const { status, codigo, mensaje } = leer(err)
  if (status === 409 && codigo === 'INTERES_DUPLICADO') {
    return { registrado: true, aviso: '', refrescar: true }
  }
  if (status === 403 && codigo === 'VENDEDOR_NO_PUEDE_INTERESARSE') {
    return { registrado: false, aviso: mensaje || 'No puedes mostrar interés en tu propio producto.', refrescar: true }
  }
  if (status === 409 && codigo === 'PRODUCTO_NO_DISPONIBLE') {
    return { registrado: false, aviso: mensaje || 'Este producto ya no está disponible.', refrescar: true }
  }
  if (status === 404) {
    return { registrado: false, aviso: 'Este producto ya no existe.', refrescar: true }
  }
  if (status === 401) {
    return { registrado: false, aviso: 'Inicia sesión para mostrar interés.', refrescar: false }
  }
  return { registrado: false, aviso: mensaje || 'No se pudo registrar tu interés. Inténtalo de nuevo.', refrescar: false }
}

/**
 * Qué hace el diálogo de venta ante un error.
 * -> { aviso, refrescar }
 *  - refrescar true: se cierra el diálogo, se avisa en la vista y se vuelve a pedir el detalle.
 *  - refrescar false: el aviso se queda dentro del diálogo.
 */
export function resolverErrorVenta(err) {
  const { status, codigo, mensaje } = leer(err)
  if (status === 409 && codigo === 'CANTIDAD_INSUFICIENTE') {
    return { aviso: mensaje || 'No quedan suficientes unidades.', refrescar: true }
  }
  if (status === 409 && codigo === 'COMPRADOR_YA_COMPRO') {
    return { aviso: mensaje || 'Este comprador ya adquirió el producto.', refrescar: true }
  }
  if (status === 409 && codigo === 'PRODUCTO_YA_VENDIDO') {
    // CA-13-02: se comunica claramente y la pantalla se refresca sin romperse.
    return { vendido: true, aviso: mensaje || 'Este producto ya fue vendido.', refrescar: true }
  }
  if (status === 409 && codigo === 'PRODUCTO_NO_DISPONIBLE') {
    return { aviso: mensaje || 'El producto no está disponible para la venta.', refrescar: true }
  }
  if (status === 422 && codigo === 'COMPRADOR_SIN_INTERES') {
    return { aviso: mensaje || 'El comprador elegido no mostró interés en este producto.', refrescar: false }
  }
  if (status === 422 && codigo === 'COMPRADOR_INVALIDO') {
    return { aviso: mensaje || 'El comprador elegido no es válido.', refrescar: false }
  }
  if (status === 404) {
    return { aviso: 'El producto ya no está entre tus publicaciones.', refrescar: true }
  }
  if (status === 401) {
    return { aviso: 'Tu sesión venció. Inicia sesión de nuevo.', refrescar: false }
  }
  return { aviso: mensaje || 'No se pudo confirmar la venta. Inténtalo de nuevo.', refrescar: false }
}

export function textoConfirmacion(nombre) {
  return `¿Confirmas que le vendiste este producto a ${nombre}? Esta acción no se puede deshacer.`
}

export function formatearFecha(iso) {
  const d = new Date(iso)
  if (Number.isNaN(d.getTime())) return ''
  return d.toLocaleString('es-CO', { dateStyle: 'medium', timeStyle: 'short' })
}
