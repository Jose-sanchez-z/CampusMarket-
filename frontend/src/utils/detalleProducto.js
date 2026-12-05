// =====================================================================
// S3-T03 · Reglas de la vista de detalle y contacto público (HU-10).
// Funciones puras (sin Vue) para poder probarlas con `npm test`.
//
// Regla que no se puede saltar (CA-10-01, CA-10-02): se muestra ÚNICAMENTE
// lo que devuelve GET /productos/{id}. Los contactos del vendedor se leen del
// campo `contactosPublicos` ([{ id, tipo, valor }], ContactoPublicoDto del backend
// S3-T12; el backend solo envía los es_publico = TRUE y solo con sesión).
// Nunca se deducen: si el campo no llega o está vacío, se muestra el mensaje
// alternativo. Si por error llegara un contacto con esPublico === false, tampoco se muestra.
// =====================================================================
import { formatearContacto, infoTipo } from './contactos.js'

/** Estados de la publicación (ck_productos_estado de la migración V3). */
export const ESTADO_DISPONIBLE = 'DISPONIBLE'
export const ESTADO_VENDIDO = 'VENDIDO'
export const ESTADO_INACTIVO = 'INACTIVO'

/**
 * Contactos que se pueden mostrar al comprador: solo los que trae la API.
 * Se descartan los que no tienen tipo o valor y los marcados como privados.
 */
export function contactosPublicosDelProducto(producto) {
  const lista = producto?.contactosPublicos
  if (!Array.isArray(lista)) return []
  return lista.filter(
    (c) => c && c.esPublico !== false && String(c.tipo ?? '').trim() && String(c.valor ?? '').trim()
  )
}

/**
 * Enlace para abrir el contacto (WhatsApp, llamada, correo, Instagram o Telegram).
 * Devuelve '' si el tipo no tiene enlace (OTRO) o el valor no sirve para armarlo.
 */
export function enlaceContacto(tipo, valor) {
  const texto = String(valor ?? '').trim()
  if (!texto) return ''
  switch (String(tipo ?? '').toUpperCase()) {
    case 'WHATSAPP': {
      const digitos = texto.replace(/\D/g, '')
      return digitos ? `https://wa.me/${digitos}` : ''
    }
    case 'TELEFONO': {
      const numero = (texto.startsWith('+') ? '+' : '') + texto.replace(/\D/g, '')
      return numero.replace('+', '') ? `tel:${numero}` : ''
    }
    case 'CORREO':
      return `mailto:${texto}`
    case 'INSTAGRAM':
      return `https://instagram.com/${texto.replace(/^@/, '')}`
    case 'TELEGRAM':
      return `https://t.me/${texto.replace(/^@/, '')}`
    default:
      return ''
  }
}

/** Texto del botón de contacto, como en el mockup ("Contactar por WhatsApp"). */
export function textoBotonContacto(tipo) {
  const id = String(tipo ?? '').toUpperCase()
  if (id === 'TELEFONO') return 'Llamar al vendedor'
  if (id === 'CORREO') return 'Escribir un correo'
  if (id === 'OTRO') return 'Contacto del vendedor'
  return `Contactar por ${infoTipo(id).nombre}`
}

/**
 * Contactos listos para la vista: { tipo, nombre, texto, enlace, boton }.
 * `texto` es el valor con formato (ej. "+57 312 456 7890").
 */
export function contactosParaVista(producto) {
  return contactosPublicosDelProducto(producto).map((c) => ({
    tipo: String(c.tipo).toUpperCase(),
    nombre: infoTipo(c.tipo).nombre,
    texto: formatearContacto(c.tipo, c.valor),
    enlace: enlaceContacto(c.tipo, c.valor),
    boton: textoBotonContacto(c.tipo),
  }))
}

/** Porcentaje de descuento: el que guarda el backend o, si no llega, el que resulta de los dos precios. */
export function porcentajeDescuento(producto) {
  if (!producto) return 0
  const guardado = Number(producto.descuentoPorcentaje)
  if (Number.isInteger(guardado) && guardado > 0) return guardado
  const base = Number(producto.precio)
  const final = Number(producto.precioFinal ?? producto.precio)
  if (!(base > 0) || !(final < base)) return 0
  return Math.round((1 - final / base) * 100)
}

/** Lo que se ahorra el comprador (precio base - precio final), nunca negativo. */
export function ahorro(producto) {
  const base = Number(producto?.precio)
  const final = Number(producto?.precioFinal ?? producto?.precio)
  if (!Number.isFinite(base) || !Number.isFinite(final)) return 0
  return Math.max(0, Math.round((base - final) * 100) / 100)
}

/**
 * Qué variante del detalle se muestra (mockup "variantes de detalle"):
 *  - 'propietario': el usuario en sesión es el vendedor (no ve su propio contacto).
 *  - 'vendido': publicación cerrada; no se ofrece contacto.
 *  - 'retirado': INACTIVO (solo lo ve el dueño o un admin; el resto recibe 404).
 *  - 'disponible': vista normal del comprador.
 */
export function varianteDetalle(producto, usuario) {
  if (!producto) return null
  // El backend (S3-T12) ya envía esPropietario; si no llega, se compara vendedorId con el usuario en sesión.
  const esDueno =
    typeof producto.esPropietario === 'boolean'
      ? producto.esPropietario
      : usuario?.id != null && producto.vendedorId != null && Number(usuario.id) === Number(producto.vendedorId)
  if (esDueno) return 'propietario'
  if (producto.estado === ESTADO_VENDIDO) return 'vendido'
  if (producto.estado === ESTADO_INACTIVO) return 'retirado'
  return 'disponible'
}

/** "hace 2 horas", "hace 3 días"… a partir de fechaCreacion (ISO). '' si la fecha no sirve. */
export function haceCuanto(fechaIso, ahora = new Date()) {
  const fecha = new Date(fechaIso)
  if (!fechaIso || Number.isNaN(fecha.getTime())) return ''
  const segundos = Math.max(0, Math.round((ahora.getTime() - fecha.getTime()) / 1000))
  const unidades = [
    [60 * 60 * 24 * 365, 'año', 'años'],
    [60 * 60 * 24 * 30, 'mes', 'meses'],
    [60 * 60 * 24, 'día', 'días'],
    [60 * 60, 'hora', 'horas'],
    [60, 'minuto', 'minutos'],
  ]
  for (const [tamano, uno, varios] of unidades) {
    const n = Math.floor(segundos / tamano)
    if (n >= 1) return `hace ${n} ${n === 1 ? uno : varios}`
  }
  return 'hace un momento'
}

/** Mensaje según el error de GET /productos/{id}. 404 se trata aparte (estado "no encontrado"). */
export function mensajeErrorDetalle(error) {
  if (error?.status === 0) return 'No fue posible conectar con el servidor.'
  return error?.datos?.mensaje || 'Ocurrió un error inesperado al cargar el producto. Intenta de nuevo.'
}
