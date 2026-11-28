// =====================================================================
// Perfil y medios de contacto del lado del cliente (S2-T04, HU-05).
// Funciones puras (sin Vue) para poder probarlas con `npm test`.
// Las reglas son LAS MISMAS de PerfilService (backend, S2-T10) y del
// contrato docs/api/perfil-contrato.yaml. Si el backend cambia una regla,
// hay que cambiarla también aquí. La validación definitiva la hace siempre
// el backend (responde 422 con { mensaje }).
// =====================================================================

// usuarios.nombre VARCHAR(120) y contactos.valor VARCHAR(150)
export const NOMBRE_PERFIL_MAX = 120
export const VALOR_CONTACTO_MAX = 150

/**
 * Tipos permitidos (mismos valores que ck_contactos_tipo de la migración V3).
 * `icono` = Material Symbols; `placeholder` y `ayuda` se muestran en el formulario.
 */
export const TIPOS_CONTACTO = [
  { id: 'WHATSAPP', nombre: 'WhatsApp', icono: 'chat', placeholder: 'Ej: +57 312 456 7890', ayuda: 'Número con indicativo de país (10 a 15 dígitos).' },
  { id: 'TELEFONO', nombre: 'Teléfono de contacto', icono: 'call', placeholder: 'Ej: +57 300 123 4567', ayuda: 'De 7 a 15 dígitos, con + opcional al inicio.' },
  { id: 'CORREO', nombre: 'Correo electrónico', icono: 'mail', placeholder: 'Ej: nombre@gmail.com', ayuda: 'Una dirección de correo válida.' },
  { id: 'INSTAGRAM', nombre: 'Instagram', icono: 'photo_camera', placeholder: 'Ej: @tu_usuario', ayuda: 'Letras, números, punto o guion bajo (hasta 30).' },
  { id: 'TELEGRAM', nombre: 'Telegram', icono: 'send', placeholder: 'Ej: @tu_usuario', ayuda: 'De 3 a 32 letras, números o guion bajo.' },
  { id: 'OTRO', nombre: 'Otro', icono: 'link', placeholder: 'Ej: Punto de encuentro en la biblioteca', ayuda: 'Texto libre (hasta 150 caracteres).' },
]

const POR_ID = Object.fromEntries(TIPOS_CONTACTO.map((t) => [t.id, t]))

/** Datos de presentación de un tipo (si llega uno desconocido, se trata como OTRO). */
export function infoTipo(tipo) {
  return POR_ID[String(tipo ?? '').toUpperCase()] ?? { ...POR_ID.OTRO, id: String(tipo ?? '') }
}

// Formatos del backend (PerfilService.FORMATOS). OTRO solo exige no estar vacío.
const FORMATOS = {
  WHATSAPP: /^\d{10,15}$/,
  TELEFONO: /^\+?\d{7,15}$/,
  CORREO: /^[^@\s]+@[^@\s]+\.[^@\s]+$/,
  INSTAGRAM: /^@?[A-Za-z0-9._]{1,30}$/,
  TELEGRAM: /^@?[A-Za-z0-9_]{3,32}$/,
}

const MENSAJES = {
  WHATSAPP: 'El número de WhatsApp debe tener de 10 a 15 dígitos, con el indicativo del país (ej. +57 312 456 7890).',
  TELEFONO: 'El teléfono debe tener de 7 a 15 dígitos, con + opcional al inicio.',
  CORREO: 'El formato del correo no es válido.',
  INSTAGRAM: 'El usuario de Instagram solo admite letras, números, punto o guion bajo (hasta 30).',
  TELEGRAM: 'El usuario de Telegram debe tener de 3 a 32 letras, números o guion bajo.',
}

/**
 * Deja el valor como lo espera el backend, sin cambiar lo que el usuario quiso escribir:
 * - WHATSAPP: solo dígitos (se quitan +, espacios, guiones, puntos y paréntesis).
 * - TELEFONO: + opcional al inicio y dígitos.
 * - CORREO: sin espacios y en minúsculas.
 * - El resto: sin espacios al inicio ni al final.
 */
export function normalizarValorContacto(tipo, valor) {
  const texto = String(valor ?? '').trim()
  switch (String(tipo ?? '').toUpperCase()) {
    case 'WHATSAPP':
      return texto.replace(/[\s\-.()+]/g, '')
    case 'TELEFONO': {
      const mas = texto.startsWith('+') ? '+' : ''
      return mas + texto.replace(/[\s\-.()+]/g, '')
    }
    case 'CORREO':
      return texto.toLowerCase()
    default:
      return texto
  }
}

/** Devuelve el mensaje de error o '' si el contacto es válido. Recibe el valor tal como lo escribió el usuario. */
export function validarContacto(tipo, valor) {
  const id = String(tipo ?? '').toUpperCase()
  if (!POR_ID[id]) return 'Elige un tipo de contacto.'
  const normalizado = normalizarValorContacto(id, valor)
  if (!normalizado) return 'Escribe el dato de contacto.'
  if (normalizado.length > VALOR_CONTACTO_MAX) {
    return `El contacto no puede superar ${VALOR_CONTACTO_MAX} caracteres.`
  }
  const formato = FORMATOS[id]
  if (formato && !formato.test(normalizado)) return MENSAJES[id]
  return ''
}

/** Nombre del perfil: obligatorio y hasta 120 caracteres (PATCH /usuarios/yo). */
export function normalizarNombrePerfil(nombre) {
  return String(nombre ?? '').trim().replace(/\s+/g, ' ')
}

export function validarNombrePerfil(nombre) {
  const valor = normalizarNombrePerfil(nombre)
  if (!valor) return 'El nombre es obligatorio.'
  if (valor.length > NOMBRE_PERFIL_MAX) return `El nombre no puede superar ${NOMBRE_PERFIL_MAX} caracteres.`
  return ''
}

/** Agrupa dígitos de 3 en 3 desde la izquierda dejando el último grupo de 4 (312 456 7890). */
function agruparDigitos(digitos) {
  if (digitos.length <= 4) return digitos
  const final = digitos.slice(-4)
  const resto = digitos.slice(0, -4).replace(/(\d{3})(?=\d)/g, '$1 ')
  return `${resto} ${final}`
}

/**
 * Texto para mostrar un contacto (no cambia lo guardado):
 * WhatsApp 573124567890 -> "+57 312 456 7890"; Instagram/Telegram con @.
 */
export function formatearContacto(tipo, valor) {
  const texto = String(valor ?? '')
  switch (String(tipo ?? '').toUpperCase()) {
    case 'WHATSAPP':
    case 'TELEFONO': {
      const digitos = texto.replace(/\D/g, '')
      const conIndicativo = texto.startsWith('+') || String(tipo).toUpperCase() === 'WHATSAPP'
      if (!conIndicativo) return agruparDigitos(digitos)
      // Colombia (+57) es el caso común del campus; para otros países se muestra tal cual con +.
      if (digitos.startsWith('57') && digitos.length === 12) return `+57 ${agruparDigitos(digitos.slice(2))}`
      return `+${digitos}`
    }
    case 'INSTAGRAM':
    case 'TELEGRAM':
      return texto.startsWith('@') ? texto : `@${texto}`
    default:
      return texto
  }
}

/** CA-05-01 / CA-05-02: lo que otros estudiantes pueden ver son SOLO los contactos públicos. */
export function contactosPublicos(contactos) {
  return (Array.isArray(contactos) ? contactos : []).filter((c) => c?.esPublico === true)
}

/** Iniciales para el avatar (el backend todavía no guarda foto de perfil). */
export function iniciales(nombre) {
  const partes = normalizarNombrePerfil(nombre).split(' ').filter(Boolean)
  if (!partes.length) return '?'
  const letras = partes.length === 1 ? partes[0].slice(0, 2) : partes[0][0] + partes[partes.length - 1][0]
  return letras.toUpperCase()
}

/** "ana@gmail.com" -> "@gmail.com" (para mostrar el dominio sin exponer el correo completo). */
export function dominioCorreo(correo) {
  const texto = String(correo ?? '')
  const arroba = texto.lastIndexOf('@')
  return arroba >= 0 ? texto.slice(arroba) : ''
}
