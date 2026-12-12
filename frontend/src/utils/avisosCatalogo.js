// =====================================================================
// S4-T04 · Avisos que el catálogo muestra al volver de otra pantalla.
// Llegan por la dirección: ?publicado=1 (S2-T07) o ?aviso=editado|retirado|ajeno|inexistente (S2-T08).
// Se habían perdido al rehacer el catálogo (S2-T06/S3-T05) y la prueba de regresión los detectó.
// Reglas puras (sin Vue): se prueban con `npm test`.
// =====================================================================

export const AVISOS_CATALOGO = {
  publicado: { texto: 'Producto publicado. Ya aparece en el catálogo.', error: false },
  editado: { texto: 'Cambios guardados.', error: false },
  retirado: { texto: 'Publicación retirada. Ya no aparece como disponible.', error: false },
  ajeno: { texto: 'No tienes permiso para modificar esa publicación.', error: true },
  inexistente: { texto: 'Esa publicación no existe.', error: true },
}

/** Claves de la dirección que solo sirven para el aviso (se quitan al cerrarlo o al paginar). */
export const CLAVES_AVISO = ['aviso', 'publicado']

const primero = (v) => String(Array.isArray(v) ? (v[0] ?? '') : (v ?? ''))

/**
 * @param {Record<string, unknown>} query  route.query
 * @returns {{ texto: string, error: boolean } | null}
 */
export function avisoCatalogo(query = {}) {
  if (primero(query.publicado) === '1') return AVISOS_CATALOGO.publicado
  return Object.hasOwn(AVISOS_CATALOGO, primero(query.aviso)) && primero(query.aviso) !== 'publicado'
    ? AVISOS_CATALOGO[primero(query.aviso)]
    : null
}

/** Copia de la consulta sin las claves del aviso. */
export function sinAviso(query = {}) {
  const q = { ...query }
  for (const k of CLAVES_AVISO) delete q[k]
  return q
}
