// =====================================================================
// Servicio de productos (S2-T05, E05).
// Backend (S2-T11): GET /productos -> lista de productos DISPONIBLES, sin
// parámetros ni sesión. Búsqueda y categoría se filtran aquí, en el navegador.
// Con VITE_API_SIMULADA=true se usan datos de ejemplo.
// Para probar el estado de error en modo simulado, escribe "error" en el buscador.
// =====================================================================
import { API_URL, peticion, ApiError } from './api'

const SIMULADA = import.meta.env.VITE_API_SIMULADA === 'true'
const API_URL = (import.meta.env.VITE_API_URL || 'http://localhost:8080').replace(/\/+$/, '')

// Categorías del filtro (según el mockup HU-07)
export const CATEGORIAS_FILTRO = [
  { id: 'todos', nombre: 'Todos' },
  { id: 'libros', nombre: 'Libros y Apuntes' },
  { id: 'tecnologia', nombre: 'Tecnología' },
  { id: 'accesorios', nombre: 'Accesorios' },
  { id: 'snacks', nombre: 'Snacks' },
]

const normalizar = (texto = '') =>
  texto.normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase()

export async function listarProductos({ busqueda = '', categoria = 'todos' } = {}) {
  const todos = SIMULADA ? await obtenerSimulados(busqueda) : await obtenerDelBackend()
  return filtrar(todos, { busqueda, categoria })
}

// ---------------------------------------------------------------------
// Backend real
// ---------------------------------------------------------------------
async function obtenerDelBackend() {
  const { datos } = await peticion('/productos')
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
    categoria: aCategoria(p.categoriaNombre),
    vendedor: p.vendedorNombre,
    imagen: urlImagen(p.imagenPrincipal),
  }
}

// El nombre de la categoría del backend se convierte en la clave del filtro
function aCategoria(nombre = '') {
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
      (categoria === 'todos' || p.categoria === categoria) &&
      (!texto ||
        normalizar(p.titulo).includes(texto) ||
        normalizar(p.descripcionCompleta ?? p.descripcion).includes(texto))
  )
}

// ---------------------------------------------------------------------
// Datos de ejemplo (modo simulado)
// ---------------------------------------------------------------------
const PRODUCTOS = [
  { id: 1, titulo: 'Cálculo Multivariable Stewart', descripcion: '8va Edición · Buen estado', precio: 45000, categoria: 'libros' },
  { id: 2, titulo: 'Calculadora Gráfica TI-84', descripcion: 'Incluye cable USB · Como nueva', precio: 280000, categoria: 'tecnologia' },
  { id: 3, titulo: 'Morral Antirrobo 15.6', descripcion: 'Impermeable · Puerto USB', precio: 95000, categoria: 'accesorios' },
  { id: 4, titulo: 'Bata de Laboratorio', descripcion: 'Talla M · 100% Algodón', precio: 38000, categoria: 'accesorios' },
  { id: 5, titulo: 'Mouse Inalámbrico Logitech', descripcion: 'Bluetooth · Batería incluida', precio: 65000, categoria: 'tecnologia' },
  { id: 6, titulo: 'Apuntes Física Mecánica', descripcion: 'Guía completa + parciales', precio: 18000, categoria: 'libros' },
  { id: 7, titulo: 'Pack Brownies Artesanales x4', descripcion: 'Entrega en plazoleta central', precio: 16000, categoria: 'snacks' },
  { id: 8, titulo: 'Adaptador USB-C Multipuerto', descripcion: 'HDMI 4K + 3 USB 3.0', precio: 72000, categoria: 'tecnologia' },
]

const esperar = (ms) => new Promise((resolver) => setTimeout(resolver, ms))

async function obtenerSimulados(busqueda) {
  await esperar(700)
  if (normalizar(busqueda.trim()) === 'error') {
    throw new ApiError(0, null, 'No fue posible conectar con el servidor.')
  }
  return PRODUCTOS
}