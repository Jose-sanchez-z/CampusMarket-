// S3-T07 · Reglas puras (sin Vue) del flujo interés → selección → venta.

export const ESTADO_DISPONIBLE = 'DISPONIBLE'

/** CA-12-02: el botón no existe para el dueño ni si el producto no está disponible. */
export function puedeVerBotonInteres({ esPropietario, estado }) {
  return !esPropietario && estado === ESTADO_DISPONIBLE
}

/** La lista es solo del dueño y solo con el producto DISPONIBLE. */
export function puedeVerLista({ esPropietario, estado }) {
  return Boolean(esPropietario) && estado === ESTADO_DISPONIBLE
}

/**
 * Qué hace el botón de interés ante un error.
 * -> { registrado, aviso, refrescar }
 */
export function resolverErrorInteres(err) {
  const { status, codigo, message } = err ?? {}
  if (status === 409 && codigo === 'INTERES_DUPLICADO') {
    return { registrado: true, aviso: '', refrescar: false }
  }
  if (status === 403 && codigo === 'VENDEDOR_NO_PUEDE_INTERESARSE') {
    return { registrado: false, aviso: message || 'No puedes mostrar interés en tu propio producto.', refrescar: true }
  }
  if (status === 409 && codigo === 'PRODUCTO_NO_DISPONIBLE') {
    return { registrado: false, aviso: message || 'Este producto ya no está disponible.', refrescar: true }
  }
  if (status === 404) {
    return { registrado: false, aviso: 'Este producto ya no existe.', refrescar: true }
  }
  if (status === 401) {
    return { registrado: false, aviso: 'Inicia sesión para mostrar interés.', refrescar: false }
  }
  return { registrado: false, aviso: message || 'No se pudo registrar tu interés. Inténtalo de nuevo.', refrescar: false }
}

/**
 * Qué hace el diálogo de venta ante un error.
 * -> { aviso, refrescar }
 */
export function resolverErrorVenta(err) {
  const { status, codigo, message } = err ?? {}
  if (status === 409 && codigo === 'PRODUCTO_YA_VENDIDO') {
    // CA-13-02: se comunica y se refresca el detalle; no se rompe la pantalla.
    return { aviso: message || 'Este producto ya fue vendido.', refrescar: true }
  }
  if (status === 422 && codigo === 'COMPRADOR_SIN_INTERES') {
    return { aviso: message || 'El comprador elegido no mostró interés en este producto.', refrescar: true }
  }
  if (status === 409 && codigo === 'PRODUCTO_NO_DISPONIBLE') {
    return { aviso: message || 'El producto no está disponible para la venta.', refrescar: true }
  }
  if (status === 422 && codigo === 'COMPRADOR_INVALIDO') {
    return { aviso: message || 'El comprador elegido no es válido.', refrescar: false }
  }
  if (status === 404) {
    return { aviso: 'El producto ya no está entre tus publicaciones.', refrescar: true }
  }
  if (status === 401) {
    return { aviso: 'Tu sesión venció. Inicia sesión de nuevo.', refrescar: false }
  }
  return { aviso: message || 'No se pudo confirmar la venta. Inténtalo de nuevo.', refrescar: false }
}

export function textoConfirmacion(nombre) {
  return `¿Confirmas que le vendiste este producto a ${nombre}? Esta acción no se puede deshacer.`
}

export function formatearFecha(iso) {
  const d = new Date(iso)
  if (Number.isNaN(d.getTime())) return ''
  return d.toLocaleString('es-CO', { dateStyle: 'medium', timeStyle: 'short' })
}

const ETIQUETAS = {
  WHATSAPP: 'WhatsApp', TELEFONO: 'Teléfono', CORREO: 'Correo',
  INSTAGRAM: 'Instagram', TELEGRAM: 'Telegram', OTRO: 'Otro'
}

/** El backend ya envía solo los contactos públicos (CA-05-02); aquí solo se da formato. */
export function etiquetaContacto(c) {
  return `${ETIQUETAS[c?.tipo] ?? c?.tipo}: ${c?.valor ?? ''}`
}
