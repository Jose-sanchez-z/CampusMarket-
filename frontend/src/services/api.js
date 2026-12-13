// =====================================================================
// Cliente HTTP mínimo (S1-T03).
// - Toma la URL base de VITE_API_URL (.env).
// - Envía SIEMPRE credentials: 'include' para que viaje la cookie HttpOnly
//   de sesión (CA-03-01). Nunca se guardan tokens en localStorage.
// - En S1-T08 E06 lo reemplaza por la capa única con Axios
//   (withCredentials: true); las vistas solo dependen de authService.js.
// =====================================================================

// Solo el proxy de Vercel consume /api. Render sirve Spring desde la raíz.
export function baseApi(valor, produccion = false) {
  const base = valor?.trim().replace(/\/+$/, '') || (produccion ? '/api' : 'http://localhost:8080')
  return base.replace(/^(https:\/\/[\w-]+\.onrender\.com)\/api$/i, '$1')
}

export const API_URL = baseApi(import.meta.env?.VITE_API_URL, import.meta.env?.PROD)

// S4-T03: si el servidor no responde en este tiempo se corta la petición y se
// trata como "sin conexión" (status 0). Antes el botón quedaba cargando para siempre.
export const TIEMPO_MAXIMO_MS = Number(import.meta.env?.VITE_API_TIEMPO_MAXIMO_MS) || 15000

/** Error de la API con el código HTTP y el cuerpo de la respuesta. */
export class ApiError extends Error {
  constructor(status, datos, mensaje) {
    super(mensaje || datos?.mensaje || `Error HTTP ${status}`)
    this.name = 'ApiError'
    this.status = status // 0 = no hubo respuesta (servidor apagado, CORS, sin red)
    this.datos = datos
  }
}

async function leerCuerpo(respuesta) {
  const texto = await respuesta.text()
  if (!texto) return null
  try {
    return JSON.parse(texto)
  } catch {
    return { mensaje: texto }
  }
}

/**
 * Hace una petición a la API.
 * @returns {Promise<{status:number, datos:any}>} si la respuesta es 2xx
 * @throws {ApiError} si la respuesta no es 2xx o no hubo conexión
 */
export async function peticion(ruta, { metodo = 'GET', cuerpo } = {}) {
  const esFormulario = typeof FormData !== 'undefined' && cuerpo instanceof FormData
  // S4-T03: sin red no se intenta la petición (respuesta inmediata en vez de esperar).
  if (typeof navigator !== 'undefined' && navigator.onLine === false) {
    throw new ApiError(0, { codigo: 'SIN_CONEXION' }, 'No hay conexión a internet.')
  }
  const control = new AbortController()
  // Las subidas de imágenes (FormData) pueden tardar más: a ellas no se les pone límite.
  const temporizador = esFormulario ? null : setTimeout(() => control.abort(), TIEMPO_MAXIMO_MS)
  let respuesta
  try {
    respuesta = await fetch(`${API_URL}${ruta}`, {
      method: metodo,
      credentials: 'include',
      signal: control.signal,
      headers: {
        Accept: 'application/json',
        ...(cuerpo !== undefined && !esFormulario ? { 'Content-Type': 'application/json' } : {})
      },
      body: esFormulario || cuerpo === undefined ? cuerpo : JSON.stringify(cuerpo)
    })
  } catch {
    const codigo = control.signal.aborted ? 'TIEMPO_AGOTADO' : 'SIN_CONEXION'
    throw new ApiError(0, { codigo }, 'No fue posible conectar con el servidor.')
  } finally {
    clearTimeout(temporizador)
  }

  const datos = await leerCuerpo(respuesta)
  if (!respuesta.ok) {
    throw new ApiError(respuesta.status, datos)
  }
  return { status: respuesta.status, datos }
}

export function post(ruta, cuerpo) {
  return peticion(ruta, { metodo: 'POST', cuerpo })
}
