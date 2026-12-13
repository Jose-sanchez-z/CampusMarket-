// S1-T05/T06 · Estado de autenticación (sin Pinia, sin localStorage).
// La sesión vive en la cookie HttpOnly CM_SESION; aquí solo se guarda
// en memoria el usuario que responde GET /auth/yo.
import { reactive, computed } from 'vue'
import { consultarSesion, iniciarSesionApi, cerrarSesionApi } from '@/services/sesionService'

const estado = reactive({
  usuario: null, // { id, nombre, correo?, rol }
  correoPendiente: null, // correo de una cuenta que falta verificar
})

const estaAutenticado = computed(() => !!estado.usuario)
const estaPendiente = computed(() => !estado.usuario && !!estado.correoPendiente)
const usuario = computed(() => estado.usuario)
const esAdmin = computed(() => String(estado.usuario?.rol || '').trim().toUpperCase() === 'ADMIN')

// Al cargar o recargar la página: ¿hay sesión? Se consulta una sola vez.
let consulta = null
function restaurarSesion(forzar = false) {
  if (forzar) consulta = null
  if (!consulta) {
    consulta = consultarSesion()
      .then(({ datos }) => {
        estado.usuario = datos
      })
      .catch((err) => {
        estado.usuario = null // 401 = sin sesión (o sin conexión con el servidor)
        if (err?.status === 0) consulta = null
      })
  }
  return consulta
}

async function iniciarSesion({ correo, password }) {
  const { datos } = await iniciarSesionApi({ correo, password })
  estado.usuario = { correo, ...datos }
  estado.correoPendiente = null
  consulta = Promise.resolve()
  return datos
}

async function cerrarSesion() {
  try {
    await cerrarSesionApi()
  } catch {
    /* si el servidor no responde, igual se limpia la vista */
  }
  estado.usuario = null
  estado.correoPendiente = null
  consulta = null
}

// S2-T04: tras editar el perfil, el nombre en memoria se actualiza sin volver a consultar /auth/yo.
function actualizarUsuario(cambios) {
  if (estado.usuario) estado.usuario = { ...estado.usuario, ...cambios }
}

function marcarPendiente(correo) {
  estado.correoPendiente = correo
}

export function useAuth() {
  return {
    estaAutenticado,
    estaPendiente,
    usuario,
    esAdmin,
    restaurarSesion,
    iniciarSesion,
    cerrarSesion,
    marcarPendiente,
    actualizarUsuario,
  }
}