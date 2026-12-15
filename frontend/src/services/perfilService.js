// =====================================================================
// Servicio de perfil y contactos — HU-05 (S2-T04, E04).
// Contrato (docs/api/perfil-contrato.yaml, S2-T10):
//   GET    /usuarios/yo                  -> 200 { id, nombre, correo, contactos: [{ id, tipo, valor, esPublico }] }
//   PATCH  /usuarios/yo                  { nombre }      -> 200 perfil · 422 { mensaje }
//   POST   /usuarios/yo/contactos        { tipo, valor, esPublico } -> 201 contacto · 422 { mensaje }
//   PATCH  /usuarios/yo/contactos/{id}   { esPublico }   -> 200 contacto · 404
//   DELETE /usuarios/yo/contactos/{id}   -> 204 · 404
//   Sin sesión: 401. El usuario sale SIEMPRE de la cookie CM_SESION: nunca se envía su id.
// Con VITE_API_SIMULADA=true se usan datos de ejemplo (sin backend).
// =====================================================================
import { peticion, ApiError } from './api'
import { normalizarNombrePerfil, normalizarValorContacto, validarContacto } from '@/utils/contactos'

const SIMULADA = import.meta.env.VITE_API_SIMULADA === 'true'

export async function obtenerPerfil() {
  if (SIMULADA) return simulado.obtener()
  const { datos } = await peticion('/usuarios/yo')
  return datos
}

/** Solo se envía `nombre`: el backend rechaza con 422 cualquier otro campo. */
export async function actualizarNombre(nombre) {
  const cuerpo = { nombre: normalizarNombrePerfil(nombre) }
  if (SIMULADA) return simulado.actualizar(cuerpo)
  const { datos } = await peticion('/usuarios/yo', { metodo: 'PATCH', cuerpo })
  return datos
}

export async function agregarContacto({ tipo, valor, esPublico = false }) {
  const cuerpo = { tipo, valor: normalizarValorContacto(tipo, valor), esPublico: Boolean(esPublico) }
  if (SIMULADA) return simulado.agregar(cuerpo)
  const { datos } = await peticion('/usuarios/yo/contactos', { metodo: 'POST', cuerpo })
  return datos
}

export async function cambiarVisibilidad(id, esPublico) {
  if (SIMULADA) return simulado.visibilidad(id, esPublico)
  const { datos } = await peticion(`/usuarios/yo/contactos/${encodeURIComponent(id)}`, {
    metodo: 'PATCH',
    cuerpo: { esPublico: Boolean(esPublico) },
  })
  return datos
}

export async function eliminarContacto(id) {
  if (SIMULADA) return simulado.eliminar(id)
  await peticion(`/usuarios/yo/contactos/${encodeURIComponent(id)}`, { metodo: 'DELETE' })
}

/** Mensaje para el usuario a partir de un ApiError (el backend responde { mensaje }). */
export function mensajeDeError(error, porDefecto = 'No se pudo completar la acción. Intenta de nuevo.') {
  if (!(error instanceof ApiError)) return porDefecto
  if (error.status === 0) return 'No fue posible conectar con el servidor.'
  if (error.status === 401) return 'Tu sesión terminó. Inicia sesión de nuevo.'
  if (error.status === 404) return 'Ese contacto ya no existe. Recarga la página.'
  return error.datos?.mensaje || porDefecto
}

// ---------------------------------------------------------------------
// Modo simulado (VITE_API_SIMULADA=true). Aplica las mismas reglas que el backend.
// ---------------------------------------------------------------------
const esperar = (ms) => new Promise((resolver) => setTimeout(resolver, ms))
const copia = (objeto) => JSON.parse(JSON.stringify(objeto))

const simulado = (() => {
  let siguienteId = 5
  const perfil = {
    id: 1,
    nombre: 'Ana Activa',
    correo: 'activa@uni.edu',
    contactos: [
      { id: 1, tipo: 'WHATSAPP', valor: '573124567890', esPublico: true },
      { id: 2, tipo: 'INSTAGRAM', valor: '@ana_activa', esPublico: true },
      { id: 3, tipo: 'TELEFONO', valor: '+573001234567', esPublico: false },
      { id: 4, tipo: 'CORREO', valor: 'activa@uni.edu', esPublico: false },
    ],
  }
  const buscar = (id) => {
    const contacto = perfil.contactos.find((c) => String(c.id) === String(id))
    if (!contacto) throw new ApiError(404, { mensaje: 'Contacto no encontrado' })
    return contacto
  }
  return {
    async obtener() {
      await esperar(500)
      return copia(perfil)
    },
    async actualizar({ nombre }) {
      await esperar(400)
      if (!nombre) throw new ApiError(422, { mensaje: 'El nombre es obligatorio' })
      perfil.nombre = nombre
      return copia(perfil)
    },
    async agregar({ tipo, valor, esPublico }) {
      await esperar(400)
      const error = validarContacto(tipo, valor)
      if (error) throw new ApiError(422, { mensaje: error })
      const contacto = { id: siguienteId++, tipo, valor, esPublico }
      perfil.contactos.push(contacto)
      return copia(contacto)
    },
    async visibilidad(id, esPublico) {
      await esperar(250)
      const contacto = buscar(id)
      contacto.esPublico = Boolean(esPublico)
      return copia(contacto)
    },
    async eliminar(id) {
      await esperar(250)
      buscar(id)
      perfil.contactos = perfil.contactos.filter((c) => String(c.id) !== String(id))
    },
  }
})()


export async function subirFoto(archivo) {
  const cuerpo = new FormData()
  cuerpo.append('archivo', archivo)
  const { datos } = await peticion('/usuarios/yo/foto', { metodo: 'POST', cuerpo })
  return datos
}

export function quitarFoto() {
  return peticion('/usuarios/yo/foto', { metodo: 'DELETE' })
}

export async function obtenerReputacion() {
  const { datos } = await peticion('/usuarios/yo/reputacion')
  return datos
}
