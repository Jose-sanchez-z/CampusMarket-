// =====================================================================
// Servicio de productos para el catálogo (S2-T05, E05).
// Backend: GET /productos            -> productos DISPONIBLE
//          GET /productos?categoria=<id> -> filtrados por categoría (decisión 7 del plan)
// El texto de búsqueda se filtra aquí, en el navegador. La categoría también se
// vuelve a comprobar aquí por si el backend todavía no aplica el filtro.
// Con VITE_API_SIMULADA=true se usan datos de ejemplo.
// Para probar el estado de error en modo simulado, escribe "error" en el buscador.
// =====================================================================
import { peticion, ApiError } from './api'

const SIMULADA = import.meta.env.VITE_API_SIMULADA === 'true'
const API_URL = (import.meta.env.VITE_API_URL || 'http://localhost:8080').replace(/\/+$/, '')

const normalizar = (texto = '') =>
  texto.normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase()

// categoria: 'todos' o el id numérico de la categoría (como texto)
export async function listarProductos({ busqueda = '', categoria = 'todos' } = {}) {
  const todos = SIMULADA ? await obtenerSimulados(busqueda) : await obtenerDelBackend(categoria)
  return filtrar(todos, { busqueda, categoria })
}

// ---------------------------------------------------------------------
// Backend real
// ---------------------------------------------------------------------
async function obtenerDelBackend(categoria) {
  const consulta = categoria !== 'todos' ? `?categoria=${encodeURIComponent(categoria)}` : ''
  const { datos } = await peticion('/productos' + consulta)
  return Array.isArray(datos) ? datos.map(aProducto) : []
}

// Convierte ProductoResponse (backend) al formato que usa la tarjeta
function aProducto(p) {
  const completa = p.descripcion || ''
  return {
    id: p.id,
    titulo: p.titulo,
    descripcion: completa.length > 70 ? completa.slice(0, 70).trim() + '…' : completa,
    descripcionCompleta: completa,
    precio: p.precioFinal ?? p.precio,
    categoriaId: p.categoriaId,
    categoria: aClaveVisual(p.categoriaNombre),
    vendedor: p.vendedorNombre,
    imagen: urlImagen(p.imagenPrincipal),
  }
}

// Solo para el color de la etiqueta de la tarjeta; el filtro usa categoriaId
function aClaveVisual(nombre = '') {
  const n = normalizar(nombre)
  if (n.includes('libro') || n.includes('apunte')) return 'libros'
  if (n.includes('tecnolog')) return 'tecnologia'
  if (n.includes('accesor')) return 'accesorios'
  if (n.includes('snack')) return 'snacks'
  if (n.includes('salud')) return 'salud'
  return nombre
}

// Si la imagen llega como ruta relativa, se completa con la dirección del backend
function urlImagen(ruta) {
  if (!ruta) return null
  if (/^(https?:|data:)/.test(ruta)) return ruta
  return API_URL + (ruta.startsWith('/') ? '' : '/') + ruta
}

function filtrar(lista, { busqueda, categoria }) {
  const texto = normalizar(busqueda.trim())
  return lista.filter(
    (p) =>
      (categoria === 'todos' || String(p.categoriaId) === String(categoria)) &&
      (!texto ||
        normalizar(p.titulo).includes(texto) ||
        normalizar(p.descripcionCompleta ?? p.descripcion).includes(texto))
  )
}

// ---------------------------------------------------------------------
// Datos de ejemplo (modo simulado). categoriaId coincide con categoriasService.
// ---------------------------------------------------------------------
const PRODUCTOS = [
  { id: 1, titulo: 'Cálculo Multivariable Stewart', descripcion: '8va Edición · Buen estado', precio: 45000, categoriaId: 2, categoria: 'libros' },
  { id: 2, titulo: 'Calculadora Gráfica TI-84', descripcion: 'Incluye cable USB · Como nueva', precio: 280000, categoriaId: 1, categoria: 'tecnologia' },
  { id: 3, titulo: 'Morral Antirrobo 15.6', descripcion: 'Impermeable · Puerto USB', precio: 95000, categoriaId: 3, categoria: 'accesorios' },
  { id: 4, titulo: 'Bata de Laboratorio', descripcion: 'Talla M · 100% Algodón', precio: 38000, categoriaId: 3, categoria: 'accesorios' },
  { id: 5, titulo: 'Mouse Inalámbrico Logitech', descripcion: 'Bluetooth · Batería incluida', precio: 65000, categoriaId: 1, categoria: 'tecnologia' },
  { id: 6, titulo: 'Apuntes Física Mecánica', descripcion: 'Guía completa + parciales', precio: 18000, categoriaId: 2, categoria: 'libros' },
  { id: 7, titulo: 'Pack Brownies Artesanales x4', descripcion: 'Entrega en plazoleta central', precio: 16000, categoriaId: 5, categoria: 'snacks' },
  { id: 8, titulo: 'Adaptador USB-C Multipuerto', descripcion: 'HDMI 4K + 3 USB 3.0', precio: 72000, categoriaId: 1, categoria: 'tecnologia' },
]

const esperar = (ms) => new Promise((resolver) => setTimeout(resolver, ms))

async function obtenerSimulados(busqueda) {
  await esperar(700)
  if (normalizar(busqueda.trim()) === 'error') {
    throw new ApiError(0, null, 'No fue posible conectar con el servidor.')
  }
  return PRODUCTOS
}