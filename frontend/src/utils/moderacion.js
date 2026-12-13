// =====================================================================
// Reglas puras de moderación y control de acceso ADMIN (HU-15 / S4-T06).
// Sin dependencias de Vite/Vue para poder probarlas con `npm test`.
// =====================================================================

export const MAX_MOTIVO_MODERACION = 300

export function puedeReactivarModerado(producto) {
  return producto?.moderado === true && producto?.estado === 'INACTIVO'
}

export function validarMotivoModeracion(motivo) {
  const texto = String(motivo ?? '')
  if (texto.length > MAX_MOTIVO_MODERACION) {
    return `El motivo no puede superar los ${MAX_MOTIVO_MODERACION} caracteres.`
  }
  return ''
}

/**
 * Traduce los errores HTTP de moderación según el contrato de HU-15 / CA-15-02.
 * Respeta `{ mensaje }` del interceptor en 401/403 y los códigos de negocio en 409/422.
 */
export function obtenerMensajeErrorModeracion(error) {
  if (!error) return 'Ocurrió un error inesperado al procesar la solicitud.'
  const status = error.status
  const datos = error.datos

  if (status === 403) {
    return datos?.mensaje || 'No tienes permisos para moderar publicaciones'
  }
  if (status === 404) {
    return datos?.mensaje || 'La publicación solicitada no fue encontrada.'
  }
  if (status === 409) {
    if (
      datos?.codigo === 'PRODUCTO_YA_VENDIDO' ||
      datos?.codigo === 'PRODUCTO_NO_MODERADO' ||
      datos?.codigo === 'PRODUCTO_MODERADO'
    ) {
      return datos.mensaje || 'No es posible cambiar el estado de esta publicación.'
    }
    return datos?.mensaje || 'Conflicto al actualizar el estado de la publicación.'
  }
  if (status === 422) {
    if (datos?.codigo === 'ESTADO_INVALIDO') {
      return datos?.mensaje || 'El estado indicado para moderación no es válido.'
    }
    if (datos?.codigo === 'MOTIVO_INVALIDO') {
      return datos?.mensaje || 'El motivo no puede superar los 300 caracteres.'
    }
    return datos?.mensaje || 'Los datos enviados para moderación no son válidos.'
  }
  if (status === 401) {
    return datos?.mensaje || 'Tu sesión ha expirado. Inicia sesión nuevamente.'
  }
  if (status === 0) {
    return error.message || 'No fue posible conectar con el servidor.'
  }
  return datos?.mensaje || error.message || 'No se pudo completar la operación.'
}

/**
 * Resuelve la redirección del guard global del router (null = permitir acceso).
 */
export function resolverAccesoRuta(meta = {}, fullPath = '', { estaAutenticado = false, rol = '' } = {}) {
  if (!meta.publica && !estaAutenticado) {
    const query = fullPath && fullPath !== '/catalogo' ? { redirect: fullPath } : undefined
    return { name: 'login', query }
  }
  const rolUsuario = String(rol || '').trim().toUpperCase()
  if (meta.rolRequerido && rolUsuario !== meta.rolRequerido) {
    return { name: 'catalogo' }
  }
  if (meta.soloInvitado && estaAutenticado) {
    return { name: 'inicio' }
  }
  return null
}
