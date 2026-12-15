import { peticion, post } from './api'
import { urlImagenAbsoluta } from '@/utils/imagen'

const listas = '/favoritos/listas'

export async function listarListas(productoId) {
  const filtro = productoId == null ? '' : '?productoId=' + productoId
  return (await peticion(listas + filtro)).datos
}

export async function crearLista(nombre) {
  return (await post(listas, { nombre })).datos
}

export async function renombrarLista(id, nombre) {
  return (await peticion(listas + '/' + id, { metodo: 'PATCH', cuerpo: { nombre } })).datos
}

export function eliminarLista(id) {
  return peticion(listas + '/' + id, { metodo: 'DELETE' })
}

export async function listarProductos(id, pagina) {
  const { datos } = await peticion(listas + '/' + id + '/productos?pagina=' + (pagina - 1))
  return {
    ...datos,
    contenido: datos.contenido.map(p => ({ ...p, imagen: urlImagenAbsoluta(p.imagen) })),
  }
}

export async function agregarProducto(productoId, listaId) {
  return (await post('/favoritos/productos', { productoId, listaId })).datos
}

export function quitarProducto(productoId, listaId) {
  return peticion(listas + '/' + listaId + '/productos/' + productoId, { metodo: 'DELETE' })
}

export async function consultarIds() {
  return (await peticion('/favoritos/ids')).datos.productoIds
}
