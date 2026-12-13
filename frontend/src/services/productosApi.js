import { peticion, post } from './api'

export async function listarCategorias() {
  const { datos } = await peticion('/categorias')
  return datos
}

export async function listarCompras() {
  const { datos } = await peticion('/productos/compras')
  return datos
}

export async function crearProducto(producto, imagen) {
  const formulario = new FormData()
  formulario.append('producto', new Blob([JSON.stringify(producto)], { type: 'application/json' }))
  formulario.append('archivo', imagen)
  const { datos } = await post('/productos', formulario)
  return datos
}

// ---------------------------------------------------------------------
// S2-T08 · Edición, retiro e imágenes de una publicación propia.
// Contrato del backend (ProductoController, S2-T12):
//   GET    /productos/{id}                  -> 200 producto · 404
//   PUT    /productos/{id}                  { titulo, descripcion, categoriaId, precio } -> 200 · 400/422 · 403 · 404
//   PATCH  /productos/{id}/estado           { estado }  -> 200 · 403 · 404
//   POST   /productos/{id}/imagenes         multipart `archivo` -> 201 { id, url, ... } · 413/422 · 403 · 404
//   DELETE /productos/{id}/imagenes/{imagenId} -> 204 · 403 · 404
// ---------------------------------------------------------------------

export async function obtenerProducto(id) {
  const { datos } = await peticion(`/productos/${id}`)
  return datos
}

/** Edita título, descripción, categoría y precio (el backend exige los cuatro). */
export async function editarProducto(id, producto) {
  const { datos } = await peticion(`/productos/${id}`, { metodo: 'PUT', cuerpo: producto })
  return datos
}

/** Retirar una publicación = estado INACTIVO (deja de aparecer en el catálogo). */
export async function cambiarEstadoProducto(id, estado) {
  const { datos } = await peticion(`/productos/${id}/estado`, { metodo: 'PATCH', cuerpo: { estado } })
  return datos
}

export const retirarProducto = (id) => cambiarEstadoProducto(id, 'INACTIVO')

export async function subirImagenProducto(id, imagen) {
  const formulario = new FormData()
  formulario.append('archivo', imagen)
  const { datos } = await post(`/productos/${id}/imagenes`, formulario)
  return datos
}

export async function eliminarImagenProducto(id, imagenId) {
  await peticion(`/productos/${id}/imagenes/${imagenId}`, { metodo: 'DELETE' })
}
