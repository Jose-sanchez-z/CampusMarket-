// S3-T04 · Reglas del panel de descuentos del vendedor (HU-11).
// Deben coincidir con ProductoService del backend (S3-T11):
//   - PUT /productos/{id}/descuento { porcentaje } acepta un ENTERO entre 1 y 99; fuera de rango -> 422.
//   - precioFinal = precio x (100 - porcentaje) / 100, redondeado a 2 decimales (HALF_UP).
//   - El precio base NUNCA cambia (CA-11-01): solo se muestra el precio final calculado.

export const PORCENTAJE_MIN = 1
export const PORCENTAJE_MAX = 99

/**
 * Convierte lo que escribe el vendedor en un número entero.
 * Devuelve null si el campo está vacío o no es un entero (por ejemplo "12.5" o "abc").
 * Un número fuera de rango (110, 0) SÍ se devuelve: el rango lo valida el backend (422).
 */
export function leerPorcentaje(texto) {
  const limpio = String(texto ?? '').trim().replace(/%$/, '').trim()
  if (!/^-?\d+$/.test(limpio)) return null
  return Number(limpio)
}

/** true si el porcentaje está dentro del rango que acepta el backend (1 a 99). */
export function porcentajeEnRango(porcentaje) {
  return Number.isInteger(porcentaje) && porcentaje >= PORCENTAJE_MIN && porcentaje <= PORCENTAJE_MAX
}

/**
 * Aviso inmediato bajo el campo (no bloquea: el 422 del backend es la respuesta oficial).
 * Devuelve '' si no hay nada que avisar.
 */
export function avisoPorcentaje(texto) {
  if (String(texto ?? '').trim() === '') return 'Escribe un porcentaje para ver el precio final.'
  const p = leerPorcentaje(texto)
  if (p === null) return 'El porcentaje debe ser un número entero, sin decimales.'
  if (!porcentajeEnRango(p)) return `El porcentaje debe estar entre ${PORCENTAJE_MIN} % y ${PORCENTAJE_MAX} %.`
  return ''
}

/**
 * Precio final con la misma fórmula del backend (ProductoService.calcularPrecioFinal).
 * Se trabaja en centavos para evitar errores de coma flotante.
 */
export function calcularPrecioFinal(precioBase, porcentaje) {
  const base = Number(precioBase)
  if (!Number.isFinite(base)) return 0
  const centavos = Math.round(base * 100)
  if (!porcentajeEnRango(porcentaje)) return centavos / 100
  // HALF_UP sobre centavos: (centavos x (100 - p)) / 100
  const finalCentavos = Math.floor((centavos * (100 - porcentaje) + 50) / 100)
  return finalCentavos / 100
}

/** "$272.000 COP" · con decimales solo si el valor los tiene ("$1.234,50 COP"). */
export function formatearCOP(valor) {
  const numero = Number(valor)
  if (!Number.isFinite(numero)) return '—'
  const conDecimales = Math.round(numero * 100) % 100 !== 0
  const texto = new Intl.NumberFormat('es-CO', {
    minimumFractionDigits: conDecimales ? 2 : 0,
    maximumFractionDigits: conDecimales ? 2 : 0,
    useGrouping: 'always',
  }).format(numero)
  return `$${texto} COP`
}

/** true si el producto ya tiene un descuento guardado en el backend. */
export function tieneDescuento(producto) {
  return producto?.descuentoPorcentaje != null && producto.descuentoPorcentaje > 0
}

/**
 * Mensaje para mostrar según el error de la API (ApiError: { status, datos: { codigo, mensaje } }).
 * Los textos del backend se muestran tal cual cuando existen.
 */
export function mensajeErrorDescuento(error) {
  const status = error?.status
  const mensaje = error?.datos?.mensaje
  if (status === 422) return mensaje || `El porcentaje de descuento debe ser un entero entre ${PORCENTAJE_MIN} y ${PORCENTAJE_MAX}.`
  if (status === 409) return mensaje || 'Este producto ya fue vendido: no se puede cambiar su descuento.'
  if (status === 404 && error?.datos?.codigo === 'DESCUENTO_NO_ENCONTRADO') {
    return mensaje || 'El producto no tiene un descuento activo.'
  }
  if (status === 404) return 'No encontramos esta publicación entre las tuyas.'
  if (status === 401) return mensaje || 'Tu sesión ha expirado. Inicia sesión nuevamente.'
  if (status === 403) return mensaje || 'No tienes permisos para modificar esta publicación.'
  if (status === 400) return 'El porcentaje debe ser un número entero, sin decimales.'
  if (status === 0) return 'No fue posible conectar con el servidor.'
  return mensaje || error?.message || 'Ocurrió un error inesperado. Intenta de nuevo.'
}
