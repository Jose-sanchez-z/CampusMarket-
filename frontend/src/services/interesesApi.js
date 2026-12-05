// S3-T07 · Llamadas de interés (HU-12) y venta (HU-13).
// La sesión va en la cookie HttpOnly CM_SESION: siempre credentials: 'include'.
// Nunca se envía quién es el comprador/vendedor en el interés: sale de la sesión.

const BASE = import.meta.env.VITE_API_URL ?? 'http://localhost:8080'

/** Error con la forma del backend: { codigo?, mensaje } + status HTTP. */
export class ApiError extends Error {
  constructor(status, codigo, mensaje) {
    super(mensaje || 'Error de red')
    this.status = status
    this.codigo = codigo ?? null
  }
}

async function pedir(ruta, opciones = {}) {
  let resp
  try {
    resp = await fetch(`${BASE}${ruta}`, { credentials: 'include', ...opciones })
  } catch {
    throw new ApiError(0, 'RED', 'No se pudo conectar con el servidor.')
  }
  let cuerpo = null
  try { cuerpo = await resp.json() } catch { /* 204 o sin cuerpo */ }
  if (!resp.ok) throw new ApiError(resp.status, cuerpo?.codigo, cuerpo?.mensaje)
  return cuerpo
}

/** POST /productos/{id}/intereses (sin cuerpo) -> 201 { id, productoId, fecha } */
export function mostrarInteres(productoId) {
  return pedir(`/productos/${productoId}/intereses`, { method: 'POST' })
}

/** GET /productos/{id}/intereses (solo dueño) -> { items, total } */
export function listarInteresados(productoId) {
  return pedir(`/productos/${productoId}/intereses`)
}

/** POST /productos/{id}/venta { compradorId } -> 201 { ventaId, ... } */
export function registrarVenta(productoId, compradorId) {
  return pedir(`/productos/${productoId}/venta`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ compradorId })
  })
}
