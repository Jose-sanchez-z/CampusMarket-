// =====================================================================
// Mensajes de error unificados de las pantallas de acceso (S4-T03, HU-01/HU-04).
// Registro, verificación, login y recuperación usan estas funciones para que
// el mismo problema se explique igual en todas partes.
//
// Reglas de la revisión UX (S2-T02, "Errores comprensibles — Cero HTTP"):
//  - Nunca se muestran códigos técnicos ("HTTP 409", "código 500"...).
//  - Cada mensaje dice qué pasó y qué puede hacer el usuario.
//  - Los textos que el backend devuelve en inglés (p. ej. "must not be blank"
//    de Bean Validation o "password cannot be more than 72 bytes") no se
//    muestran: se traducen a los mensajes de esta lista.
//
// Errores del backend (api/ErroresApi.java):
//   { codigo, mensaje, campos: { campo: mensaje } }
//   VALIDACION_INVALIDA (400 con campos) · SOLICITUD_INVALIDA (400)
//   CREDENCIALES_INVALIDAS (401) · CUENTA_PENDIENTE (403) · CORREO_DUPLICADO (409)
//   TOKEN_INVALIDO (422 verificación / 400 recuperación) · DEMASIADOS_INTENTOS (429)
//   ERROR_INTERNO (500). status 0 = sin conexión o tiempo agotado (services/api.js).
// =====================================================================

export const MENSAJES = Object.freeze({
  sinConexion: 'No pudimos conectar con el servidor. Revisa tu conexión a internet e intenta de nuevo.',
  demasiados: 'Hiciste demasiados intentos. Espera unos minutos e intenta de nuevo.',
  servidor: 'Tuvimos un problema en el servidor. Intenta de nuevo en unos minutos.',
  inesperado: 'Ocurrió un error inesperado. Intenta de nuevo en unos minutos.',
  datos: 'Revisa los datos marcados e intenta de nuevo.'
})

/** Títulos cortos para las alertas (mismo texto en todas las pantallas). */
export const TITULOS = Object.freeze({
  sinConexion: 'Sin conexión',
  demasiados: 'Demasiados intentos',
  servidor: 'Servicio no disponible',
  inesperado: 'Algo salió mal',
  datos: 'Datos por corregir'
})

/** Clasifica un error de la API en un tipo común a todas las pantallas. */
export function tipoError(error) {
  const status = error?.status
  if (status === 0 || status === undefined || status === null) return 'sinConexion'
  if (status === 429 || error?.datos?.codigo === 'DEMASIADOS_INTENTOS') return 'demasiados'
  if (status >= 500) return 'servidor'
  if (status === 400) return 'datos'
  return 'inesperado'
}

/**
 * Mensaje para un error de la API.
 * `propios` permite a cada pantalla dar su texto para un código concreto
 * (por estado HTTP o por `codigo` del backend), p. ej. { 401: '...' }.
 */
export function mensajeErrorApi(error, propios = {}) {
  const codigo = error?.datos?.codigo
  if (codigo && propios[codigo]) return propios[codigo]
  if (error?.status && propios[error.status]) return propios[error.status]
  return MENSAJES[tipoError(error)]
}

/** Título de la alerta para un error de la API. */
export function tituloErrorApi(error) {
  return TITULOS[tipoError(error)]
}

/**
 * Pasa los errores por campo del backend (`campos`) a los nombres de campo de
 * la pantalla, con un mensaje en español. `mapa` = { campoBackend: { campo, mensaje } }.
 * Devuelve { campoPantalla: mensaje } solo con los campos que llegaron.
 */
export function erroresDeCampo(datos, mapa) {
  const lista = datos?.campos ?? datos?.errores // `errores`: formato antiguo, por compatibilidad
  const pares = Array.isArray(lista)
    ? lista.map((e) => [e.campo, e.mensaje])
    : Object.entries(lista ?? {})
  const resultado = {}
  for (const [campoBackend] of pares) {
    const destino = mapa[campoBackend]
    if (destino) resultado[destino.campo] = destino.mensaje
  }
  return resultado
}

/** Bytes que ocupa un texto en UTF-8 (BCrypt del backend admite máximo 72 bytes). */
export function bytesUtf8(texto) {
  return new TextEncoder().encode(String(texto ?? '')).length
}
