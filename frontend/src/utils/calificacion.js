// =====================================================================
// S3-T08 · Reglas puras (sin Vue) del formulario de calificación.
// Se pueden probar con `npm test`.
// Los errores llegan como ApiError (services/api.js): { status, datos: { codigo, mensaje, campos? } }.
// =====================================================================

export const LIMITE_COMENTARIO = 500
export const MENSAJE_ELEGIR_ESTRELLAS = 'Elige de 1 a 5'
export const ESTADO_VENDIDO = 'VENDIDO'

/**
 * Qué debe mostrar el componente (CA-14-01):
 *  - 'oculto'      -> sin compra confirmada.
 *  - 'yaCalifico'  -> miVenta.calificada es verdadero (contrato: miVenta = {id,fecha,calificada,estrellas,comentario}).
 *  - 'formulario'  -> miVenta existe y todavía no calificó.
 * S4-T04: antes se leía `yaCalifique`, que el backend nunca envía; una compra ya calificada volvía a
 * mostrar el formulario y el envío terminaba en 409. Se acepta `yaCalifique` solo por compatibilidad.
 */
export function estadoFormulario({ miVenta, estado }) {
  if (!miVenta || (estado !== ESTADO_VENDIDO && !(miVenta.cantidad > 0))) return 'oculto'
  return miVenta.calificada === true || miVenta.yaCalifique === true ? 'yaCalifico' : 'formulario'
}

/** Estrellas (1–5) y comentario que ya dejó el comprador, si el backend los envía. */
export function calificacionPrevia(miVenta) {
  const n = Number(miVenta?.estrellas)
  if (!Number.isInteger(n) || n < 1 || n > 5) return null
  return { estrellas: n, comentario: (miVenta?.comentario ?? '').trim() }
}

export function etiquetaEstrellas(n) {
  return `${n} de 5 estrellas`
}

export function contadorComentario(texto) {
  return `${(texto ?? '').length}/${LIMITE_COMENTARIO}`
}

/** Validación previa al envío. -> { ok, errores: { estrellas?, comentario? } } */
export function validarCalificacion({ estrellas, comentario }) {
  const errores = {}
  if (!Number.isInteger(estrellas) || estrellas < 1 || estrellas > 5) {
    errores.estrellas = MENSAJE_ELEGIR_ESTRELLAS
  }
  if ((comentario ?? '').trim().length > LIMITE_COMENTARIO) {
    errores.comentario = `El comentario no puede superar ${LIMITE_COMENTARIO} caracteres.`
  }
  return { ok: Object.keys(errores).length === 0, errores }
}

const CODIGOS_YA_CALIFICADA = ['VENTA_YA_CALIFICADA', 'CALIFICACION_DUPLICADA']

/**
 * Qué hace el formulario ante un error del backend.
 * -> { yaCalificada, mensaje, campos: { estrellas?, comentario? }, bloquear, refrescar }
 *  - yaCalificada: se muestra "Ya calificaste esta compra" (CA-14-01).
 *  - bloquear: no se puede calificar (CA-14-02), se deshabilita el envío.
 *  - campos: mensajes junto a cada campo (422).
 * Acepta los códigos del contrato (VENTA_YA_CALIFICADA, CALIFICACION_INVALIDA con `campos`)
 * y los que hoy devuelve el backend (CALIFICACION_DUPLICADA, ESTRELLAS_INVALIDAS, COMENTARIO_MUY_LARGO, ACCESO_DENEGADO).
 */
export function resolverErrorCalificacion(err) {
  const status = err?.status
  const codigo = err?.datos?.codigo
  const mensaje = err?.datos?.mensaje || (status === 0 ? err?.message : '')
  const base = { yaCalificada: false, mensaje: '', campos: {}, bloquear: false, refrescar: false }

  if (status === 409 && CODIGOS_YA_CALIFICADA.includes(codigo)) {
    return { ...base, yaCalificada: true, mensaje: 'Ya calificaste esta compra', refrescar: true }
  }
  if (status === 403) {
    return {
      ...base,
      mensaje: mensaje || 'No puedes calificar esta compra.',
      bloquear: true, // NO_PARTICIPA_EN_VENTA, SOLO_COMPRADOR_PUEDE_CALIFICAR o ACCESO_DENEGADO
    }
  }
  if (status === 422) {
    const campos = {}
    const delContrato = err?.datos?.campos
    if (delContrato && typeof delContrato === 'object') {
      if (delContrato.estrellas) campos.estrellas = delContrato.estrellas
      if (delContrato.comentario) campos.comentario = delContrato.comentario
    }
    if (codigo === 'ESTRELLAS_INVALIDAS' && !campos.estrellas) campos.estrellas = mensaje || MENSAJE_ELEGIR_ESTRELLAS
    if (codigo === 'COMENTARIO_MUY_LARGO' && !campos.comentario) campos.comentario = mensaje || 'El comentario es demasiado largo.'
    const hayCampos = Object.keys(campos).length > 0
    return { ...base, campos, mensaje: hayCampos ? '' : mensaje || 'La calificación no es válida.' }
  }
  if (status === 404) {
    return { ...base, mensaje: 'Esta compra ya no existe.', refrescar: true }
  }
  if (status === 401) {
    return { ...base, mensaje: 'Tu sesión venció. Inicia sesión de nuevo.' }
  }
  return { ...base, mensaje: mensaje || 'No se pudo enviar tu calificación. Inténtalo de nuevo.' }
}
