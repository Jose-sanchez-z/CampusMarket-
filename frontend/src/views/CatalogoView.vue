<script setup>
import { useAuth } from '@/stores/auth'
import { esPropietario } from '@/utils/productos'
// S3-T05 · Catálogo con búsqueda, filtros y paginación (HU-09), según los mockups del Sprint 3.
// Los filtros viven en la dirección: ?busqueda=&categoria=<id>&precioMin=&precioMax=&pagina=<desde 1>
import { ref, reactive, computed, watch, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import ProductoCard from '@/components/ProductoCard.vue'
import FiltrosCatalogo from '@/components/FiltrosCatalogo.vue'
import PaginadorCatalogo from '@/components/PaginadorCatalogo.vue'
import { listarProductos } from '@/services/productosService'
import { listarCategorias } from '@/services/categoriasService'
import { avisoCatalogo, sinAviso } from '@/utils/avisosCatalogo'

const { usuario } = useAuth()
const route = useRoute()
const router = useRouter()

const estado = ref('cargando') // 'cargando' | 'listo' | 'vacio' | 'error'
const rangoInvalido = ref('')
const productos = ref([])
const resumen = reactive({ pagina: 1, totalPaginas: 1, totalElementos: 0, tamano: 12 })
const categorias = ref([])
const filtrosRef = ref(null)
let peticionActual = 0

// Lectura segura de la dirección
const texto = (v) => String(Array.isArray(v) ? (v[0] ?? '') : (v ?? ''))
const numero = (v) => (/^\d+(\.\d+)?$/.test(texto(v)) ? texto(v) : '')

const filtros = computed(() => ({
  busqueda: texto(route.query.busqueda).trim(),
  categoria: /^\d+$/.test(texto(route.query.categoria)) ? texto(route.query.categoria) : 'todos',
  precioMin: numero(route.query.precioMin),
  precioMax: numero(route.query.precioMax),
}))
const pagina = computed(() => Math.max(1, parseInt(texto(route.query.pagina), 10) || 1))

// S4-T04: aviso al volver de publicar, editar o retirar (o de un acceso rechazado).
const aviso = computed(() => avisoCatalogo(route.query))
function cerrarAviso() {
  router.replace({ query: sinAviso(route.query) })
}

// Solo se escriben en la dirección los filtros que tienen valor
const aConsulta = (f) => {
  const q = {}
  if (f.busqueda) q.busqueda = f.busqueda
  if (f.categoria && f.categoria !== 'todos') q.categoria = f.categoria
  if (f.precioMin !== '') q.precioMin = f.precioMin
  if (f.precioMax !== '') q.precioMax = f.precioMax
  return q
}

async function cargarCategorias() {
  try {
    categorias.value = await listarCategorias()
  } catch {
    /* sin categorías: el filtro solo ofrece "Todas las categorías" */
  }
}

async function cargar() {
  const numeroPeticion = ++peticionActual
  estado.value = 'cargando'
  rangoInvalido.value = ''
  try {
    const r = await listarProductos({ ...filtros.value, pagina: pagina.value })
    if (numeroPeticion !== peticionActual) return // ya hay una petición más nueva
    // Si se pidió una página que ya no existe, se pasa a la última
    if (!r.productos.length && r.totalElementos > 0 && pagina.value > 1) {
      irAPagina(r.totalPaginas, true)
      return
    }
    productos.value = r.productos
    Object.assign(resumen, {
      pagina: r.pagina,
      totalPaginas: r.totalPaginas,
      totalElementos: r.totalElementos,
      tamano: r.tamano,
    })
    estado.value = r.productos.length ? 'listo' : 'vacio'
  } catch (e) {
    if (numeroPeticion !== peticionActual) return
    // 422 = filtros inválidos (por ejemplo, mínimo mayor que máximo): no hay productos
    if (e.status === 422) {
      productos.value = []
      rangoInvalido.value = e.datos?.mensaje || 'El precio mínimo no puede superar el precio máximo.'
      estado.value = 'vacio'
    } else {
      estado.value = 'error'
    }
  }
}

function aplicar(nuevos) {
  const q = aConsulta(nuevos)
  if (JSON.stringify(q) === JSON.stringify(aConsulta(filtros.value))) return
  router.replace({ query: q }) // al cambiar filtros se vuelve a la página 1
}

function limpiar() {
  router.replace({ query: {} })
}

function irAPagina(n, reemplazar = false) {
  const query = sinAviso(route.query)
  if (n > 1) query.pagina = String(n)
  else delete query.pagina
  if (reemplazar) router.replace({ query })
  else router.push({ query })
  window.scrollTo({ top: 0, behavior: 'smooth' })
}

function modificarBusqueda() {
  window.scrollTo({ top: 0, behavior: 'smooth' })
  filtrosRef.value?.enfocar()
}

// El detalle del producto lo construye E04 (S3-T03): la ruta debe llamarse 'detalle-producto'
function ver(p) {
  if (router.hasRoute('detalle-producto')) router.push({ name: 'detalle-producto', params: { id: p.id } })
}

// Cerrar el aviso solo cambia la dirección: no hace falta volver a pedir el catálogo.
watch(() => JSON.stringify(sinAviso(route.query)), () => {
  if (route.name === 'catalogo') cargar()
})
onMounted(() => {
  cargarCategorias()
  cargar()
})
</script>

<template>
  <section>
    <div class="encabezado">
      <div>
        <p class="sobretitulo">01 / MERCADO ABIERTO <span class="punto">●</span> <span class="actualizado">ACTUALIZADO HOY</span></p>
        <h1>Catálogo de Productos</h1>
        <p class="intro">Explora artículos disponibles en la comunidad CampusMarket</p>
      </div>
      <div class="sello">
        <svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
          <path d="M20 13c0 5-3.5 7.5-7.66 8.95a1 1 0 0 1-.67-.01C7.5 20.5 4 18 4 13V6a1 1 0 0 1 1-1c2 0 4.5-1.2 6.24-2.72a1.17 1.17 0 0 1 1.52 0C14.51 3.81 17 5 19 5a1 1 0 0 1 1 1z" /><path d="m9 12 2 2 4-4" />
        </svg>
        <div><strong>Transacciones transparentes</strong><span>Precios directos en COP</span></div>
      </div>
    </div>

    <div v-if="aviso" class="aviso-ruta" :class="{ 'aviso-ruta--error': aviso.error }" :role="aviso.error ? 'alert' : 'status'">
      <svg v-if="aviso.error" viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><circle cx="12" cy="12" r="10" /><path d="M12 8v4" /><path d="M12 16h.01" /></svg>
      <svg v-else viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><circle cx="12" cy="12" r="10" /><path d="m9 12 2 2 4-4" /></svg>
      <span>{{ aviso.texto }}</span>
      <button type="button" class="aviso-ruta__cerrar" aria-label="Cerrar aviso" @click="cerrarAviso">×</button>
    </div>

    <FiltrosCatalogo
      ref="filtrosRef"
      :categorias="categorias"
      :filtros="filtros"
      :compacto="estado === 'vacio'"
      @aplicar="aplicar"
      @limpiar="limpiar"
    />

    <div v-if="estado === 'cargando'" class="cuadricula" aria-busy="true" aria-label="Cargando productos">
      <div v-for="n in 6" :key="n" class="esqueleto"></div>
    </div>

    <div v-else-if="estado === 'error'" class="aviso" role="alert">
      <div class="icono-aviso icono-error">
        <svg width="28" height="28" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
          <path d="m2 2 20 20" /><path d="M5.782 5.782A7 7 0 0 0 9 19h8.5a4.5 4.5 0 0 0 1.307-.193" /><path d="M21.532 16.5A4.5 4.5 0 0 0 17.5 10h-1.79A7.008 7.008 0 0 0 10 5.07" />
        </svg>
      </div>
      <h2>Problema de conexión</h2>
      <p>No pudimos cargar el catálogo en este momento. Intenta recargar la página.</p>
      <button type="button" class="boton" @click="cargar">↻ Reintentar</button>
    </div>

    <!-- Sin resultados: versión desktop -->
    <div v-else-if="estado === 'vacio'" class="vacio-pc">
      <div class="ilustracion">
        <svg viewBox="0 0 64 64" width="56" height="56" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
          <path d="M12 22h30l3 28H9z" /><path d="M20 22v-4a7 7 0 0 1 14 0v4" /><circle cx="40" cy="38" r="8" /><path d="m46 44 8 8" /><path d="M37 38h6" />
        </svg>
      </div>
      <h2>No encontramos productos</h2>
      <p>{{ rangoInvalido || 'No hay productos que coincidan con tu búsqueda. Intenta cambiar los filtros o utilizar otras palabras.' }}</p>
      <div class="acciones">
        <button type="button" class="boton" @click="limpiar">
          <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M13.013 3H2l8 9.46V19l4 2v-8.54l.9-1.055" /><path d="m22 3-5 5" /><path d="m17 3 5 5" /></svg>
          Limpiar filtros
        </button>
        <button type="button" class="boton secundario" @click="modificarBusqueda">
          <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M21.174 6.812a1 1 0 0 0-3.986-3.987L3.842 16.174a2 2 0 0 0-.5.83l-1.321 4.352a.5.5 0 0 0 .623.622l4.353-1.32a2 2 0 0 0 .83-.497z" /></svg>
          Modificar búsqueda
        </button>
      </div>
    </div>

    <!-- Sin resultados: versión celular -->
    <div v-if="estado === 'vacio'" class="vacio-cel">
      <div class="ilustracion-cel">
        <svg viewBox="0 0 64 64" width="64" height="64" fill="none" stroke="currentColor" stroke-width="3" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
          <rect x="8" y="8" width="48" height="48" rx="12" /><circle cx="28" cy="28" r="9" /><path d="m35 35 8 8" />
        </svg>
        <span class="destello">
          <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M12 3l1.9 5.1L19 10l-5.1 1.9L12 17l-1.9-5.1L5 10l5.1-1.9z" /></svg>
        </span>
      </div>
      <h2>No encontramos productos que coincidan con tu búsqueda</h2>
      <p>{{ rangoInvalido || 'Intenta ajustar los filtros aplicados o usa palabras más generales para descubrir lo que otros estudiantes están vendiendo.' }}</p>
      <button type="button" class="boton ancho" @click="limpiar">
        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M3 12a9 9 0 0 1 9-9 9.75 9.75 0 0 1 6.74 2.74L21 8" /><path d="M21 3v5h-5" /><path d="M21 12a9 9 0 0 1-9 9 9.75 9.75 0 0 1-6.74-2.74L3 16" /><path d="M8 16H3v5" /></svg>
        Limpiar filtros
      </button>
    </div>

    <template v-else-if="estado === 'listo'">
      <p class="conteo">
        <span class="punto-azul" aria-hidden="true"></span>
        <span class="solo-pc">Mostrando {{ productos.length }} de {{ resumen.totalElementos }} artículos en catálogo</span>
        <span class="solo-cel">Mostrando {{ productos.length }} producto{{ productos.length === 1 ? '' : 's' }}</span>
      </p>
      <div class="cuadricula">
        <ProductoCard v-for="p in productos" :key="p.id" :producto="p" :mostrar-favorito="!esPropietario(p, usuario)" @ver="ver" />
      </div>
      <PaginadorCatalogo
        :pagina="resumen.pagina"
        :total-paginas="resumen.totalPaginas"
        :total-elementos="resumen.totalElementos"
        :tamano="resumen.tamano"
        @cambiar="(n) => irAPagina(n)"
      />
    </template>
  </section>
</template>

<style scoped>
.encabezado { display: flex; justify-content: space-between; align-items: flex-end; gap: 1rem; flex-wrap: wrap; margin-bottom: 1.25rem; }
.sobretitulo { margin: 0 0 0.25rem; font-size: 0.75rem; font-weight: 700; letter-spacing: 0.05em; color: var(--primario); }
.punto { margin: 0 0.25rem; font-size: 0.5rem; vertical-align: middle; }
.actualizado { color: var(--texto-suave); }
h1 { margin: 0; font-size: clamp(1.6rem, 4vw, 2rem); }
.intro { margin: 0.35rem 0 0; color: var(--texto-suave); }
.sello { display: flex; align-items: center; gap: 0.6rem; padding: 0.6rem 0.9rem; border-radius: 10px; background: var(--suave); color: var(--primario); }
.sello div { display: flex; flex-direction: column; line-height: 1.25; }
.sello strong { font-size: 0.8rem; color: var(--texto); }
.sello span { font-size: 0.75rem; color: var(--texto-suave); }

.aviso-ruta { display: flex; align-items: center; gap: 0.6rem; margin: 0 0 1rem; padding: 0.85rem 1rem; border: 1px solid #16a34a; border-radius: 10px; background: #dcfce7; color: #166534; font-size: 0.9rem; }
.aviso-ruta--error { border-color: #dc2626; background: #fee2e2; color: #991b1b; }
.aviso-ruta svg { flex: none; }
.aviso-ruta span { flex: 1; min-width: 0; overflow-wrap: anywhere; }
.aviso-ruta__cerrar { flex: none; border: 0; background: transparent; color: inherit; font-size: 1.25rem; line-height: 1; cursor: pointer; padding: 0 0.25rem; }

.conteo { display: flex; align-items: center; gap: 0.6rem; margin: 0 0 1rem; font-size: 1.15rem; font-weight: 700; }
.punto-azul { flex: none; width: 10px; height: 10px; border-radius: 50%; background: var(--primario); }
.solo-cel { display: none; }

.cuadricula { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 1.5rem; }
.esqueleto { height: 400px; border-radius: 12px; background: var(--suave); animation: pulso 1.2s ease-in-out infinite; }
@keyframes pulso { 50% { opacity: 0.5; } }

.aviso, .vacio-pc {
  margin: 1rem auto 3rem; padding: 2.5rem 2rem; text-align: center;
  background: var(--superficie); border-radius: 12px; box-shadow: 0 4px 16px rgba(27, 27, 58, 0.08);
}
.aviso { max-width: 450px; }
.vacio-pc { max-width: 100%; }
.vacio-pc p { max-width: 460px; margin: 0 auto 1.25rem; color: var(--texto-suave); }
.aviso p { margin: 0 0 1.25rem; color: var(--texto-suave); }
.icono-aviso, .ilustracion {
  width: 64px; height: 64px; margin: 0 auto 1rem; display: flex; align-items: center; justify-content: center;
  border-radius: 14px; background: var(--suave); color: var(--primario);
}
.ilustracion { width: 92px; height: 92px; border-radius: 16px; margin-bottom: 1.25rem; }
.icono-error { background: #fddcd9; color: #8e1b1b; }
h2 { margin: 0 0 0.5rem; font-size: 1.25rem; overflow-wrap: anywhere; }
.acciones { display: flex; justify-content: center; gap: 0.75rem; flex-wrap: wrap; }
.boton {
  display: inline-flex; align-items: center; justify-content: center; gap: 0.5rem; min-height: 44px; padding: 0 1.5rem;
  border: 0; border-radius: 8px; background: var(--primario); color: #fff; font: inherit; font-weight: 600; cursor: pointer;
}
.boton.secundario { background: var(--suave); color: var(--texto); }
.vacio-cel { display: none; }

/* Tablet */
@media (max-width: 1000px) {
  .cuadricula { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}

/* Celular */
@media (max-width: 600px) {
  .encabezado { display: none; }
  .solo-pc { display: none; }
  .solo-cel { display: inline; }
  .conteo { font-size: 0.9rem; font-weight: 500; color: var(--texto-suave); }
  .cuadricula { gap: 0.75rem; }
  .esqueleto { height: 300px; }
  .aviso { margin: 1rem 0 2rem; padding: 1.5rem 1.25rem; }
  .vacio-pc { display: none; }
  .vacio-cel { display: block; padding: 1.5rem 1.25rem 1.75rem; text-align: center; background: #eef0ff; border-radius: 16px; }
  .vacio-cel h2 { font-size: 1.35rem; }
  .vacio-cel p { margin: 0 0 1.25rem; color: var(--texto-suave); }
  .ilustracion-cel { position: relative; width: 96px; height: 96px; margin: 0 auto 1rem; display: flex; align-items: center; justify-content: center; border-radius: 20px; background: #dfe3fb; color: var(--primario); }
  .destello { position: absolute; right: -12px; bottom: -12px; width: 36px; height: 36px; display: flex; align-items: center; justify-content: center; border-radius: 12px; background: #ffe1d4; color: #a34a1e; }
  .boton.ancho { width: 100%; }
}
</style>