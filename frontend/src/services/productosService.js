// =====================================================================
// Servicio de productos para el catálogo (S3-T05, HU-09).
// Backend: GET /productos?categoria=<id>&busqueda=&precioMin=&precioMax=&pagina=<desde 0>
//   -> { contenido, pagina, tamano, totalElementos, totalPaginas, ultima }
// Aquí la página empieza en 1 (como en la dirección y en el paginador) y se
// convierte a 0 para el backend. El precio final (con descuento) lo calcula el
// backend: precioFinal. No se envía "tamano": se usa el valor por defecto del backend.
// Con VITE_API_SIMULADA=true se usan datos de ejemplo (18 productos, 6 por página,
// como en el mockup). Para probar el error en modo simulado escribe "error" en el buscador.
// =====================================================================
import { urlImagenAbsoluta as urlImagen } from '@/utils/imagen'
import { peticion, ApiError } from './api'

const SIMULADA = import.meta.env.VITE_API_SIMULADA === 'true'
const TAMANO_SIMULADO = 6

const normalizar = (texto = '') =>
  texto.normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase()

// filtros: { busqueda, categoria ('todos' o id), precioMin, precioMax, pagina (desde 1) }
export async function listarProductos(filtros = {}) {
  const f = { busqueda: '', categoria: 'todos', precioMin: '', precioMax: '', pagina: 1, ...filtros }
  return SIMULADA ? simulado(f) : delBackend(f)
}

// ---------------------------------------------------------------------
// Backend real
// ---------------------------------------------------------------------
async function delBackend({ busqueda, categoria, precioMin, precioMax, pagina }) {
  const params = new URLSearchParams()
  if (busqueda) params.set('busqueda', busqueda)
  if (categoria !== 'todos') params.set('categoria', categoria)
  if (precioMin !== '') params.set('precioMin', precioMin)
  if (precioMax !== '') params.set('precioMax', precioMax)
  params.set('pagina', String(pagina - 1))

  const { datos } = await peticion('/productos?' + params.toString())
  return {
    productos: Array.isArray(datos?.contenido) ? datos.contenido.map(aProducto) : [],
    pagina: (datos?.pagina ?? 0) + 1,
    tamano: datos?.tamano ?? 12,
    totalElementos: datos?.totalElementos ?? 0,
    totalPaginas: datos?.totalPaginas ?? 0,
  }
}

// Convierte ProductoResponse (backend) al formato que usa la tarjeta.
// El porcentaje de descuento se calcula comparando precio base y precio final.
function aProducto(p) {
  const base = Number(p.precio)
  const final = Number(p.precioFinal ?? p.precio)
  return {
    id: p.id,
    titulo: p.titulo,
    descripcion: p.descripcion || '',
    categoriaId: p.categoriaId,
    categoriaNombre: p.categoriaNombre || '',
    cantidad: p.cantidad ?? 1,
    condicion: p.condicion,
    precioBase: base,
    precio: final,
    descuento: final < base ? Math.round((1 - final / base) * 100) : 0,
    vendedorId: p.vendedorId,
    vendedor: p.vendedorNombre,
    vendedorReputacion: p.vendedorReputacion,
    imagen: urlImagen(p.imagenPrincipal),
  }
}

export async function listarCompras() {
  const { datos } = await peticion('/ventas/mis-compras')
  return datos.map(compra => ({ ...compra, imagenUrl: urlImagen(compra.imagenUrl) }))
}


// ---------------------------------------------------------------------
// Datos de ejemplo (modo simulado): los productos de los mockups
// ---------------------------------------------------------------------
const T = [1, 'Tecnología y Gadgets']
const L = [2, 'Libros y Apuntes']
const A = [3, 'Accesorios']
const I = [4, 'Implementos de Salud']
const S = [5, 'Snacks']

const prod = (id, titulo, descripcion, precio, precioFinal, [categoriaId, categoriaNombre]) => ({
  id, titulo, descripcion, precio, precioFinal, cantidad: 1, categoriaId, categoriaNombre, imagenPrincipal: null,
})

const SIMULADOS = [
  prod(1, 'Calculadora Texas TI-Nspire CX', 'Pantalla a color de alta definición, batería recargable y software de álgebra computacional.', 120000, 96000, T),
  prod(2, 'Calculadora Gráfica TI-84 Plus Color', 'Ideal para ingeniería y cálculo multivariable. Batería ion-litio con cable original.', 75000, 63750, T),
  prod(3, 'Bata Antifluido Laboratorio', 'Talla M unisex, tela antifluido Lafayette de alta durabilidad con puños rib elásticos.', 45000, 45000, I),
  prod(4, 'Guía Resumen Biología Celular', 'Esquemas gráficos, tablas de rutas metabólicas y reactivos explicados para bio-ciencias.', 28000, 28000, L),
  prod(5, 'Morral Ergonómico Antirrobo', 'Compartimiento acolchado para laptop de hasta 15.6 pulgadas, cremalleras ocultas y puerto USB.', 110000, 82500, A),
  prod(6, 'Física Fundamental Vol. 1', 'Mecánica clásica, ondas y termodinámica con ejercicios resueltos y código QR complementario.', 100000, 90000, L),
  prod(7, 'MacBook Air M1 256GB', 'Equipo en excelente estado.', 3200000, 2560000, T),
  prod(8, 'Cálculo de una Variable Stewart', 'Libro de texto en buen estado.', 60000, 45000, L),
  prod(9, 'Audífonos Sony WH-1000XM4', 'Inalámbricos con cancelación de ruido.', 1000000, 700000, A),
  prod(10, 'iPad Air 5ta Gen + Pencil', 'Equipo en excelente estado.', 2400000, 1920000, T),
  prod(11, 'Cálculo Multivariable Stewart', '8va Edición · Buen estado', 45000, 45000, L),
  prod(12, 'Calculadora Gráfica TI-84', 'Incluye cable USB · Como nueva', 280000, 280000, T),
  prod(13, 'Morral Antirrobo 15.6', 'Impermeable · Puerto USB', 95000, 95000, A),
  prod(14, 'Bata de Laboratorio', 'Talla M · 100% Algodón', 38000, 38000, A),
  prod(15, 'Mouse Inalámbrico Logitech', 'Bluetooth · Batería incluida', 65000, 65000, T),
  prod(16, 'Apuntes Física Mecánica', 'Guía completa + parciales', 18000, 18000, L),
  prod(17, 'Pack Brownies Artesanales x4', 'Entrega en plazoleta central', 16000, 16000, S),
  prod(18, 'Adaptador USB-C Multipuerto', 'HDMI 4K + 3 USB 3.0', 72000, 72000, T),
]

const esperar = (ms) => new Promise((resolver) => setTimeout(resolver, ms))

async function simulado({ busqueda, categoria, precioMin, precioMax, pagina }) {
  await esperar(700)
  const texto = normalizar(busqueda.trim())
  if (texto === 'error') throw new ApiError(0, null, 'No fue posible conectar con el servidor.')

  const min = precioMin === '' ? 0 : Number(precioMin)
  const max = precioMax === '' ? Infinity : Number(precioMax)
  if (min > max) throw new ApiError(422, { mensaje: 'Rango de precio inválido' })

  const lista = SIMULADOS.filter((p) => {
    const final = p.precioFinal ?? p.precio
    return (
      (categoria === 'todos' || String(p.categoriaId) === categoria) &&
      final >= min &&
      final <= max &&
      (!texto || normalizar(p.titulo).includes(texto) || normalizar(p.descripcion).includes(texto))
    )
  })

  const inicio = (pagina - 1) * TAMANO_SIMULADO
  return {
    productos: lista.slice(inicio, inicio + TAMANO_SIMULADO).map(aProducto),
    pagina,
    tamano: TAMANO_SIMULADO,
    totalElementos: lista.length,
    totalPaginas: Math.ceil(lista.length / TAMANO_SIMULADO),
  }
}
// =====================================================================
// S3-T03 · Detalle del producto (HU-10).
// Backend: GET /productos/{id} -> 200 ProductoResponse · 404 (no existe o está retirado)
//   { id, titulo, descripcion, precio, precioFinal, descuentoPorcentaje, estado,
//     categoriaId, categoriaNombre, vendedorId, vendedorNombre, imagenPrincipal,
//     imagenes: [{ id, url, tipoMime, tamanoBytes }], fechaCreacion,
//     contactosPublicos: [{ id, tipo, valor }],  <- solo públicos y solo con sesión (CA-05-02)
//     esPropietario, yaMostreInteres, miVenta }  <- ProductoDetalleResponse (S3-T12)
// Las rutas de imagen llegan relativas ("/imagenes/x.jpg") y aquí se completan.
// En modo simulado: el producto 1 tiene WhatsApp público, el 2 no tiene contacto
// público, el 7 está vendido y cualquier id mayor que 18 responde 404.
// =====================================================================
export async function obtenerDetalleProducto(id) {
  const datos = SIMULADA ? await detalleSimulado(Number(id)) : (await peticion(`/productos/${id}`)).datos
  return {
    ...datos,
    imagenes: (Array.isArray(datos?.imagenes) ? datos.imagenes : [])
      .map((img) => ({ ...img, url: urlImagen(img?.url) }))
      .filter((img) => img.url),
    imagenPrincipal: urlImagen(datos?.imagenPrincipal),
  }
}

async function detalleSimulado(id) {
  await esperar(500)
  const p = SIMULADOS.find((s) => s.id === id)
  if (!p) throw new ApiError(404, { mensaje: 'Producto no encontrado' })
  const descuento = p.precioFinal < p.precio ? Math.round((1 - p.precioFinal / p.precio) * 100) : null
  return {
    ...p,
    descuentoPorcentaje: descuento,
    estado: id === 7 ? 'VENDIDO' : 'DISPONIBLE',
    vendedorId: 100 + (id % 3),
    vendedorNombre: ['Daniel Correa', 'Laura Méndez', 'Andrés Rojas'][id % 3],
    imagenes: [],
    fechaCreacion: new Date(Date.now() - 2 * 60 * 60 * 1000).toISOString(),
    esPropietario: false,
    yaMostreInteres: false,
    miVenta: null,
    // El contacto privado del producto 1 está aquí a propósito: la vista NO debe mostrarlo.
    contactosPublicos:
      id === 1
        ? [{ id: 1, tipo: 'WHATSAPP', valor: '573124567890' }, { id: 2, tipo: 'TELEFONO', valor: '3001234567', esPublico: false }]
        : id === 2 ? [] : [{ id: 3, tipo: 'WHATSAPP', valor: '573001112233' }],
  }
}

export async function renovarProducto(id) {
  const { datos } = await peticion(`/productos/${id}/renovar`, { metodo: 'POST' })
  return datos
}
