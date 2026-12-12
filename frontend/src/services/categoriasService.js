// =====================================================================
// Servicio de categorías (S2-T06, E05).
// Backend: GET /categorias  -> [{ id, nombre, activa }]  (solo las activas)
//          GET /productos   -> productos DISPONIBLE, cada uno con categoriaId
// No hay diccionario fijo: las categorías salen de la base de datos.
// Con VITE_API_SIMULADA=true se usan datos de ejemplo.
// =====================================================================
import { peticion } from './api'

const SIMULADA = import.meta.env.VITE_API_SIMULADA === 'true'

// Categorías activas: sirven para los filtros del catálogo y para la pantalla de categorías
export async function listarCategorias() {
  if (SIMULADA) return CATEGORIAS_SIMULADAS
  const { datos } = await peticion('/categorias')
  return Array.isArray(datos) ? datos.filter((c) => c.activa !== false) : []
}

// Pantalla de categorías: cada categoría con su número de productos (agrupando por
// categoriaId), el total de publicaciones activas y las publicadas en los últimos 7 días.
export async function obtenerCategorias() {
  if (SIMULADA) return simulado()

  const [categorias, respuesta] = await Promise.all([listarCategorias(), peticion('/productos')])
  const primera = respuesta.datos
  const productos = Array.isArray(primera) ? primera : [...primera.contenido]
  for (let pagina = 1; pagina < primera.totalPaginas; pagina++) {
    const { datos } = await peticion(`/productos?pagina=${pagina}`)
    productos.push(...datos.contenido)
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
