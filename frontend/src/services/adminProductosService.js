// =====================================================================
// Servicio de moderación de publicaciones para ADMIN — S4-T05 (HU-15).
// Endpoints:
//   GET   /admin/productos?busqueda=&estado=&pagina=0&tamano=15
//   PATCH /admin/productos/{id}/estado  { estado: 'INACTIVO' | 'DISPONIBLE', motivo? }
//
// Usa `peticion` de ./api (siempre con credentials: 'include' / cookie CM_SESION).
// Respaldo simulado: activa VITE_ADMIN_SIMULADO=true (o VITE_API_SIMULADA=true),
// o cambia FORZAR_SIMULADO a true para probar la UI sin backend E08.
// =====================================================================
import { API_URL, ApiError, peticion } from './api'

const FORZAR_SIMULADO = false
const SIMULADO =
  FORZAR_SIMULADO ||
  import.meta.env.VITE_ADMIN_SIMULADO === 'true' ||
  import.meta.env.VITE_API_SIMULADA === 'true'

export function urlImagenAdmin(ruta) {
  if (!ruta) return null
  if (/^(https?:|data:|blob:)/.test(ruta)) return ruta
  return API_URL + (ruta.startsWith('/') ? '' : '/') + ruta
}

/**
 * Consulta el listado administrativo de publicaciones con paginación 0-indexed.
 * @param {{ busqueda?: string, estado?: string, pagina?: number, tamano?: number }} filtros
 */
export async function listarProductosAdmin({
  busqueda = '',
  estado = '',
  pagina = 0,
  tamano = 15,
} = {}) {
  const paginaSegura = Math.max(0, Number(pagina) || 0)
  const tamanoSeguro = Math.min(48, Math.max(1, Number(tamano) || 15))
  const textoBusqueda = String(busqueda ?? '').trim()
  const estadoFiltro = String(estado ?? '').trim()

  if (SIMULADO) {
    return listarSimulado({
      busqueda: textoBusqueda,
      estado: estadoFiltro,
      pagina: paginaSegura,
      tamano: tamanoSeguro,
    })
  }

  const params = new URLSearchParams()
  if (textoBusqueda) params.set('busqueda', textoBusqueda)
  if (estadoFiltro && estadoFiltro !== 'TODOS') params.set('estado', estadoFiltro)
  params.set('pagina', String(paginaSegura))
  params.set('tamano', String(tamanoSeguro))

  const { datos } = await peticion(`/admin/productos?${params.toString()}`)
  const contenido = Array.isArray(datos?.contenido)
    ? datos.contenido.map((item) => ({
        ...item,
        imagenPrincipal: urlImagenAdmin(item?.imagenPrincipal),
      }))
    : []

  return {
    contenido,
    pagina: datos?.pagina ?? paginaSegura,
    tamano: datos?.tamano ?? tamanoSeguro,
    totalElementos: datos?.totalElementos ?? contenido.length,
    totalPaginas: datos?.totalPaginas ?? (contenido.length > 0 ? 1 : 0),
    ultima: datos?.ultima ?? true,
  }
}

/**
 * Modera una publicación cambiando su estado a INACTIVO o DISPONIBLE.
 * @param {number|string} id
 * @param {{ estado: 'INACTIVO'|'DISPONIBLE', motivo?: string }} payload
 */
export async function cambiarEstadoProductoAdmin(id, { estado, motivo = '' } = {}) {
  const motivoLimpio = String(motivo ?? '').trim()
  const cuerpo = {
    estado,
    ...(motivoLimpio ? { motivo: motivoLimpio } : {}),
  }

  if (SIMULADO) {
    return cambiarEstadoSimulado(Number(id), cuerpo)
  }

  const { datos } = await peticion(`/admin/productos/${id}/estado`, {
    metodo: 'PATCH',
    cuerpo,
  })
  return datos
}

/**
 * Traduce los errores HTTP de moderación según el contrato de HU-15 / CA-15-02.
 */
export function obtenerMensajeErrorModeracion(error) {
  if (!error) return 'Ocurrió un error inesperado al procesar la solicitud.'
  const status = error.status
  const datos = error.datos

  if (status === 403) {
    return 'No tienes permisos para moderar publicaciones'
  }
  if (status === 404) {
    return datos?.mensaje || 'La publicación solicitada no fue encontrada.'
  }
  if (status === 409) {
    if (datos?.codigo === 'PRODUCTO_YA_VENDIDO' || datos?.codigo === 'PRODUCTO_NO_MODERADO') {
      return datos.mensaje || 'No es posible cambiar el estado de esta publicación.'
    }
    return datos?.mensaje || 'Conflicto al actualizar el estado de la publicación.'
  }
  if (status === 422) {
    return datos?.mensaje || 'Los datos enviados para moderación no son válidos.'
  }
  if (status === 401) {
    return datos?.mensaje || 'Tu sesión ha expirado. Inicia sesión nuevamente.'
  }
  if (status === 0) {
    return error.message || 'No fue posible conectar con el servidor.'
  }
  return datos?.mensaje || error.message || 'No se pudo completar la operación.'
}

// ---------------------------------------------------------------------
// Respaldo simulado (contrato JSON exacto de GET /admin/productos y PATCH)
// ---------------------------------------------------------------------
const esperar = (ms) => new Promise((resolver) => setTimeout(resolver, ms))

const normalizar = (texto = '') =>
  texto.normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase()

const PRODUCTOS_MOCK = [
  {
    id: 15,
    titulo: 'Calculadora Científica Casio fx-991LA',
    precio: 50000.0,
    precioFinal: 40000.0,
    descuentoPorcentaje: 20,
    estado: 'DISPONIBLE',
    moderado: false,
    categoriaId: 1,
    categoriaNombre: 'Tecnología y Gadgets',
    vendedorId: 7,
    vendedorNombre: 'Laura Méndez',
    vendedorCorreo: 'laura.mendez@gmail.com',
    imagenPrincipal: null,
    fechaCreacion: '2026-12-01T10:00:00Z',
  },
  {
    id: 16,
    titulo: 'Libro Cálculo Multivariable Stewart 8va Ed.',
    precio: 65000.0,
    precioFinal: 65000.0,
    descuentoPorcentaje: 0,
    estado: 'INACTIVO',
    moderado: true,
    categoriaId: 2,
    categoriaNombre: 'Libros y Apuntes',
    vendedorId: 9,
    vendedorNombre: 'Carlos Gómez',
    vendedorCorreo: 'carlos.gomez@gmail.com',
    imagenPrincipal: null,
    fechaCreacion: '2026-12-02T14:30:00Z',
  },
  {
    id: 17,
    titulo: 'Bata de Laboratorio Antifluido Talla M',
    precio: 45000.0,
    precioFinal: 38250.0,
    descuentoPorcentaje: 15,
    estado: 'INACTIVO',
    moderado: false,
    categoriaId: 4,
    categoriaNombre: 'Implementos de Salud',
    vendedorId: 11,
    vendedorNombre: 'Sofía Vargas',
    imagenPrincipal: null,
    fechaCreacion: '2026-12-03T09:15:00Z',
  },
  {
    id: 18,
    titulo: 'Audífonos Sony WH-1000XM4',
    precio: 850000.0,
    precioFinal: 850000.0,
    descuentoPorcentaje: 0,
    estado: 'VENDIDO',
    moderado: false,
    categoriaId: 3,
    categoriaNombre: 'Accesorios',
    vendedorId: 12,
    vendedorNombre: 'Andrés Rojas',
    vendedorCorreo: 'andres.rojas@gmail.com',
    imagenPrincipal: null,
    fechaCreacion: '2026-12-04T16:45:00Z',
  },
  {
    id: 19,
    titulo: 'Morral Antirrobo 15.6" con Puerto USB',
    precio: 110000.0,
    precioFinal: 88000.0,
    descuentoPorcentaje: 20,
    estado: 'DISPONIBLE',
    moderado: false,
    categoriaId: 3,
    categoriaNombre: 'Accesorios',
    vendedorId: 14,
    vendedorNombre: 'Daniela Torres',
    imagenPrincipal: null,
    fechaCreacion: '2026-12-05T11:20:00Z',
  },
]

async function listarSimulado({ busqueda, estado, pagina, tamano }) {
  await esperar(400)
  const q = normalizar(busqueda)
  if (q === 'error') {
    throw new ApiError(0, null, 'No fue posible conectar con el servidor.')
  }

  const filtrados = PRODUCTOS_MOCK.filter((p) => {
    const coincideEstado = !estado || estado === 'TODOS' || p.estado === estado
    const coincideTexto =
      !q ||
      normalizar(p.titulo).includes(q) ||
      normalizar(p.vendedorNombre).includes(q) ||
      normalizar(p.categoriaNombre).includes(q)
    return coincideEstado && coincideTexto
  })

  const totalElementos = filtrados.length
  const totalPaginas = Math.ceil(totalElementos / tamano)
  const inicio = pagina * tamano
  const contenido = filtrados.slice(inicio, inicio + tamano)

  return {
    contenido,
    pagina,
    tamano,
    totalElementos,
    totalPaginas,
    ultima: pagina + 1 >= totalPaginas,
  }
}

async function cambiarEstadoSimulado(id, { estado, motivo }) {
  await esperar(400)
  if (!['INACTIVO', 'DISPONIBLE'].includes(estado)) {
    throw new ApiError(422, { codigo: 'ESTADO_INVALIDO', mensaje: 'El estado indicado no es válido.' })
  }
  if (motivo && motivo.length > 300) {
    throw new ApiError(422, {
      codigo: 'MOTIVO_INVALIDO',
      mensaje: 'El motivo no puede superar los 300 caracteres.',
    })
  }

  const producto = PRODUCTOS_MOCK.find((p) => p.id === id)
  if (!producto) {
    throw new ApiError(404, { codigo: 'PRODUCTO_NO_ENCONTRADO', mensaje: 'Publicación no encontrada.' })
  }
  if (producto.estado === 'VENDIDO') {
    throw new ApiError(409, {
      codigo: 'PRODUCTO_YA_VENDIDO',
      mensaje: 'No se puede moderar una publicación que ya fue vendida.',
    })
  }
  if (estado === 'DISPONIBLE' && !producto.moderado) {
    throw new ApiError(409, {
      codigo: 'PRODUCTO_NO_MODERADO',
      mensaje: 'Solo se pueden reactivar publicaciones desactivadas por moderación.',
    })
  }

  producto.estado = estado
  producto.moderado = estado === 'INACTIVO'

  return {
    id: producto.id,
    titulo: producto.titulo,
    estado: producto.estado,
    moderado: producto.moderado,
  }
}
