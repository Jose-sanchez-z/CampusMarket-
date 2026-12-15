import { ref, watch } from 'vue'
import { useAuth } from './auth'
import { agregarProducto, quitarProducto, consultarIds } from '@/services/favoritosService'

export const guardados = ref(new Set())
export const pendientes = ref(new Set())
export const productoEnDialogo = ref(null)
export const aviso = ref('')
export const cargandoIds = ref(false)
let sesion = 0
let temporizador

export function avisar(texto) {
  clearTimeout(temporizador)
  aviso.value = texto
  temporizador = setTimeout(() => { aviso.value = '' }, 4000)
}

export async function sincronizarIds() {
  const actual = sesion
  cargandoIds.value = true
  try {
    const ids = await consultarIds()
    if (actual === sesion) guardados.value = new Set(ids)
  } catch {
    if (actual === sesion) avisar('No se pudieron consultar tus favoritos. Vuelve a intentarlo.')
  } finally {
    if (actual === sesion) cargandoIds.value = false
  }
}

// El estado solo vive durante la sesión. Ignorar respuestas que llegan después de salir.
const { usuario } = useAuth()
watch(() => usuario.value?.id, id => {
  sesion++
  productoEnDialogo.value = null
  guardados.value.clear()
  pendientes.value.clear()
  cargandoIds.value = false
  aviso.value = ''
  clearTimeout(temporizador)
  if (id != null) sincronizarIds()
}, { immediate: true, flush: 'sync' })

function marcar(id, activo) {
  if (activo) guardados.value.add(id)
  else guardados.value.delete(id)
}

export async function cambiarFavorito(id, listaId, agregar, enOtraLista = false) {
  if (pendientes.value.has(id)) return
  const actual = sesion
  const anterior = guardados.value.has(id)
  pendientes.value.add(id)
  marcar(id, agregar || enOtraLista)
  try {
    if (agregar) await agregarProducto(id, listaId)
    else await quitarProducto(id, listaId)
  } catch (error) {
    if (actual === sesion) marcar(id, anterior)
    throw error
  } finally {
    if (actual === sesion) pendientes.value.delete(id)
  }
}
