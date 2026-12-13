// =====================================================================
// Reglas puras de categorías y gestión ADMIN (HU-06 / CR-06-02).
// Sin dependencias de Vite/Vue para poder probarlas con `npm test`.
// =====================================================================

export const MAX_NOMBRE_CATEGORIA = 80

export function validarNombreCategoria(texto) {
  const limpio = String(texto ?? '').trim().replace(/\s+/g, ' ')
  if (!limpio) return { error: 'Escribe el nombre de la categoría.' }
  if (limpio.length > MAX_NOMBRE_CATEGORIA) {
    return { error: `El nombre no puede superar ${MAX_NOMBRE_CATEGORIA} caracteres.` }
  }
  return { limpio }
}

export function mensajeErrorCategoria(error) {
  if (!error) return 'Ocurrió un error inesperado al gestionar la categoría.'
  const status = error.status
  const datos = error.datos
  if (status === 401) return datos?.mensaje || 'Tu sesión ha expirado. Inicia sesión nuevamente.'
  if (status === 403) return datos?.mensaje || 'No tienes permisos para administrar categorías.'
  if (status === 404) return datos?.mensaje || 'La categoría solicitada no existe.'
  if (status === 409) return datos?.mensaje || 'Ya existe una categoría con ese nombre.'
  if (status === 400 || status === 422) {
    return datos?.campos?.nombre || datos?.mensaje || 'El nombre de la categoría no es válido.'
  }
  if (status === 0) return 'No fue posible conectar con el servidor.'
  return datos?.mensaje || error.message || 'No se pudo completar la operación.'
}
