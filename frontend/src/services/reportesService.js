import { ref } from 'vue'
import { peticion } from './api'

export const motivos = {
  SPAM: 'Spam',
  FRAUDE: 'Fraude',
  INFORMACION_FALSA: 'Información falsa',
  CONTENIDO_INAPROPIADO: 'Contenido inapropiado',
  PRODUCTO_PROHIBIDO: 'Producto prohibido',
  OTRO: 'Otro',
}

export function reportar(id, motivo, descripcion) {
  return peticion(`/productos/${id}/reportes`, { metodo: 'POST', cuerpo: { motivo, descripcion } })
}

export async function listarReportes(estado, pagina) {
  const params = new URLSearchParams({ estado, pagina, tamano: 10 })
  return (await peticion(`/admin/reportes?${params}`)).datos
}

export function resolverReporte(id, estado, nota) {
  return peticion(`/admin/reportes/${id}`, { metodo: 'PATCH', cuerpo: { estado, nota } })
}

export const pendientes = ref(null)
let secuencia = 0
export async function actualizarPendientes(admin = true) {
  const turno = ++secuencia
  if (!admin) { pendientes.value = null; return }
  try {
    const { datos } = await peticion('/admin/reportes/resumen')
    if (turno === secuencia) pendientes.value = datos.pendientes
  } catch {
    if (turno === secuencia) pendientes.value = null
  }
}
