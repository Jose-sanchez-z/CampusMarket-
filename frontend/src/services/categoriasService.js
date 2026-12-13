// =====================================================================
// Servicio de categorías (S2-T06, E05).
// Backend: GET /categorias  -> [{ id, nombre, activa }]  (solo las activas)
//          GET /productos   -> productos DISPONIBLE, cada uno con categoriaId
// No hay diccionario fijo: las categorías salen de la base de datos.
// Con VITE_API_SIMULADA=true se usan datos de ejemplo.
// =====================================================================
import { peticion, post } from './api'
import { MAX_NOMBRE_CATEGORIA, mensajeErrorCategoria } from '@/utils/categorias'

export { MAX_NOMBRE_CATEGORIA, mensajeErrorCategoria }

const SIMULADA = import.meta.env.VITE_API_SIMULADA === 'true'

// Categorías activas: sirven para los filtros del catálogo y para la pantalla de categorías
export async function listarCategorias() {
  if (SIMULADA) return CATEGORIAS_SIMULADAS.filter((c) => c.activa !== false)
  const { datos } = await peticion('/categorias')
  return Array.isArray(datos) ? datos.filter((c) => c.activa !== false) : []
}

// Pantalla de categorías: cada categoría con su número de productos (agrupando por
// categoriaId), el total de publicaciones activas y las publicadas en los últimos 7 días.
export async function obtenerCategorias() {
  if (SIMULADA) return simulado()

  const [categorias, respuesta] = await Promise.all([listarCategorias(), peticion('/productos?tamano=48')])
  const primera = respuesta.datos
  const productos = Array.isArray(primera) ? primera : [...(primera?.contenido ?? [])]
  const totalPaginas = primera?.totalPaginas ?? 1
  for (let pagina = 1; pagina < totalPaginas; pagina++) {
    const { datos } = await peticion(`/productos?pagina=${pagina}&tamano=48`)
    if (Array.isArray(datos?.contenido)) productos.push(...datos.contenido)
  }

  const conteo = {}
  for (const p of productos) conteo[p.categoriaId] = (conteo[p.categoriaId] ?? 0) + 1

  const hace7dias = Date.now() - 7 * 24 * 60 * 60 * 1000
  return {
    categorias: categorias.map((c) => ({ ...c, total: conteo[c.id] ?? 0 })),
    total: productos.length,
    nuevasSemana: productos.filter((p) => Date.parse(p.fechaCreacion) >= hace7dias).length,
  }
}

// ---------------------------------------------------------------------
// Gestión ADMIN (HU-06): GET/POST/PATCH /admin/categorias
// ---------------------------------------------------------------------
export async function listarCategoriasAdmin() {
  if (SIMULADA) return [...CATEGORIAS_SIMULADAS]
  const { datos } = await peticion('/admin/categorias')
  return Array.isArray(datos) ? datos : []
}

export async function crearCategoriaAdmin(nombre) {
  const limpio = String(nombre ?? '').trim().replace(/\s+/g, ' ')
  if (SIMULADA) {
    await esperar(300)
    const nueva = { id: CATEGORIAS_SIMULADAS.length + 1, nombre: limpio, activa: true }
    CATEGORIAS_SIMULADAS.push(nueva)
    return nueva
  }
  const { datos } = await post('/admin/categorias', { nombre: limpio })
  return datos
}

export async function actualizarCategoriaAdmin(id, { activa, nombre } = {}) {
  const cuerpo = {}
  if (typeof activa === 'boolean') cuerpo.activa = activa
  if (typeof nombre === 'string' && nombre.trim()) {
    cuerpo.nombre = nombre.trim().replace(/\s+/g, ' ')
  }
  if (SIMULADA) {
    await esperar(300)
    const cat = CATEGORIAS_SIMULADAS.find((c) => c.id === Number(id))
    if (cat) Object.assign(cat, cuerpo)
    return cat
  }
  const { datos } = await peticion(`/admin/categorias/${id}`, { metodo: 'PATCH', cuerpo })
  return datos
}

// Errores y validaciones de categorías centralizados en @/utils/categorias.

// ---------------------------------------------------------------------
// Datos de ejemplo (modo simulado): los nombres y números del mockup HU-06
// ---------------------------------------------------------------------
const CATEGORIAS_SIMULADAS = [
  { id: 1, nombre: 'Tecnología y Gadgets', activa: true },
  { id: 2, nombre: 'Libros y Apuntes', activa: true },
  { id: 3, nombre: 'Accesorios', activa: true },
  { id: 4, nombre: 'Implementos de Salud', activa: true },
  { id: 5, nombre: 'Snacks', activa: true },
]
const TOTALES = { 1: 58, 2: 46, 3: 32, 4: 19, 5: 29 }

const esperar = (ms) => new Promise((resolver) => setTimeout(resolver, ms))

async function simulado() {
  await esperar(700)
  return {
    categorias: CATEGORIAS_SIMULADAS.map((c) => ({ ...c, total: TOTALES[c.id] })),
    total: 184,
    nuevasSemana: 12,
  }
}
