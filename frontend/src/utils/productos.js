// S2-T08 · Ayudas de interfaz para publicaciones propias (HU-08).
// Ocultar "Editar" y "Retirar" a quien no es el dueño es solo interfaz (CA-08-02):
// la seguridad real es del backend, que responde 403 si el producto es ajeno.

/**
 * @param {{ vendedorId?: number } | null | undefined} producto
 * @param {{ id?: number } | null | undefined} usuario usuario en sesión (GET /auth/yo)
 */
export function esPropietario(producto, usuario) {
  if (!producto || !usuario) return false
  if (producto.vendedorId == null || usuario.id == null) return false
  return Number(producto.vendedorId) === Number(usuario.id)
}

export function textoStock(cantidad) {
  return cantidad === 1 ? 'Queda 1 unidad' : `Quedan ${cantidad} unidades`
}

export function cantidadValida(valor, maximo = 999) {
  return Number.isInteger(valor) && valor >= 1 && valor <= maximo
}

export const condicionesProducto = { NUEVO: 'Nuevo', USADO: 'Usado' }
