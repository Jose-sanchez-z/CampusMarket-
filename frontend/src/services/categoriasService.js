// =====================================================================
// Servicio de categorías (S2-T06, E05).
// Los nombres, textos y el orden son los del mockup HU-06.
// Los números se calculan con GET /productos (el backend aún no tiene una
// ruta propia de categorías): productos por categoría, total de publicaciones
// activas y publicados en los últimos 7 días.
// Con VITE_API_SIMULADA=true se usan los números del mockup.
// =====================================================================
import { peticion } from './api'

const SIMULADA = import.meta.env.VITE_API_SIMULADA === 'true'

export const CATEGORIAS = [
  {
    id: 'tecnologia',
    nombre: 'Tecnología y Gadgets',
    descripcion: 'Calculadoras científicas, laptops, audífonos, cargadores y periféricos verificados por estudiantes.',
    enlace: 'Explorar categoría',
    imagen: '/categorias/tecnologia.jpg',
  },
  {
    id: 'libros',
    nombre: 'Libros y Apuntes',
    descripcion: 'Guías de estudio, textos guía de semestre y resúmenes impresos.',
    enlace: 'Navegar ahora',
    imagen: '/categorias/libros.jpg',
  },
  {
    id: 'accesorios',
    nombre: 'Accesorios',
    descripcion: 'Mochilas, estuches, termos, lanyards y organizadores para el día a día.',
    enlace: 'Ver productos',
  },
  {
    id: 'salud',
    nombre: 'Implementos de Salud',
    descripcion: 'Batas de laboratorio, tensiómetros, gafas de seguridad y kits clínicos.',
    enlace: 'Ver productos',
  },
  {
    id: 'snacks',
    nombre: 'Snacks',
    descripcion: 'Café de especialidad, galletas artesanales, barras energéticas y bebidas.',
    enlace: 'Ver productos',
  },
]

const normalizar = (texto = '') =>
  texto.normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase()

// El nombre de la categoría que manda el backend se convierte en la clave de arriba
function idCategoria(nombre = '') {
  const n = normalizar(nombre)
  if (n.includes('libro') || n.includes('apunte')) return 'libros'
  if (n.includes('tecnolog')) return 'tecnologia'
  if (n.includes('accesor')) return 'accesorios'
  if (n.includes('snack')) return 'snacks'
  if (n.includes('salud')) return 'salud'
  return n
}

export async function obtenerCategorias() {
  if (SIMULADA) return simulado()

  const { datos } = await peticion('/productos')
  const lista = Array.isArray(datos) ? datos : []

  const conteo = {}
  for (const p of lista) {
    const id = idCategoria(p.categoriaNombre)
    conteo[id] = (conteo[id] ?? 0) + 1
  }
  const hace7dias = Date.now() - 7 * 24 * 60 * 60 * 1000
  const nuevasSemana = lista.filter((p) => Date.parse(p.fechaCreacion) >= hace7dias).length

  return {
    categorias: CATEGORIAS.map((c) => ({ ...c, total: conteo[c.id] ?? 0 })),
    total: lista.length,
    nuevasSemana,
  }
}

// ---------------------------------------------------------------------
// Modo simulado: los números del mockup
// ---------------------------------------------------------------------
const esperar = (ms) => new Promise((resolver) => setTimeout(resolver, ms))

async function simulado() {
  await esperar(700)
  const totales = { tecnologia: 58, libros: 46, accesorios: 32, salud: 19, snacks: 29 }
  return {
    categorias: CATEGORIAS.map((c) => ({ ...c, total: totales[c.id] })),
    total: 184,
    nuevasSemana: 12,
  }
}