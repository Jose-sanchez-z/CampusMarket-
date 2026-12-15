<script setup>
// =====================================================================
// S4-T05 (HU-15): Interfaz mínima de moderación de publicaciones (ADMIN).
// Consume:
//   - GET /admin/productos?busqueda=&estado=&pagina=0&tamano=15
//   - PATCH /admin/productos/{id}/estado  { estado, motivo? }
// =====================================================================
import { actualizarPendientes } from '@/services/reportesService'
import { ref, computed, watch, onMounted, onBeforeUnmount } from 'vue'
import { BaseAlert, BaseButton, BaseSpinner } from '@/components/ui'
import {
  listarProductosAdmin,
  cambiarEstadoProductoAdmin,
  obtenerMensajeErrorModeracion,
} from '@/services/adminProductosService'
import {
  MAX_MOTIVO_MODERACION,
  puedeReactivarModerado,
  validarMotivoModeracion,
} from '@/utils/moderacion'

const TAMANO_PAGINA = 15
const MAX_MOTIVO = MAX_MOTIVO_MODERACION

const ESTADOS_FILTRO = [
  { valor: '', etiqueta: 'Todos' },
  { valor: 'DISPONIBLE', etiqueta: 'DISPONIBLE' },
  { valor: 'INACTIVO', etiqueta: 'INACTIVO' },
  { valor: 'VENDIDO', etiqueta: 'VENDIDO' },
]

// Filtros y paginación (0-indexed según contrato del backend)
const busquedaInput = ref('')
const busquedaActiva = ref('')
const estadoFiltro = ref('')
const pagina = ref(0)

// Estado del listado
const productos = ref([])
const totalElementos = ref(0)
const totalPaginas = ref(0)
const ultimaPagina = ref(true)
const cargando = ref(false)
const errorLista = ref('')
const imagenesConError = ref({})

// Notificación global tras moderación exitosa
const notificacion = ref(null) // { tipo: 'exito' | 'error', texto: string }

// Estado del modal de confirmación
const modalAbierto = ref(false)
const productoSeleccionado = ref(null)
const accionModal = ref('DESACTIVAR') // 'DESACTIVAR' | 'REACTIVAR'
const motivo = ref('')
const errorModal = ref('')
const enviandoAccion = ref(false)

let temporizadorDebounce = null
let ultimaConsultaId = 0

const esDesactivar = computed(() => accionModal.value === 'DESACTIVAR')
const longitudMotivo = computed(() => motivo.value.length)
const motivoExcedido = computed(() => longitudMotivo.value > MAX_MOTIVO)

const formatoMoneda = new Intl.NumberFormat('es-CO', {
  style: 'currency',
  currency: 'COP',
  maximumFractionDigits: 0,
})

function formatearPrecio(valor) {
  const numero = Number(valor)
  if (!Number.isFinite(numero)) return '$ 0'
  return formatoMoneda.format(numero)
}

function correoVendedor(producto) {
  return producto?.vendedorCorreo || producto?.correoVendedor || producto?.correo || ''
}

const puedeReactivar = puedeReactivarModerado

function etiquetaEstado(estado) {
  const mapa = {
    DISPONIBLE: 'Disponible',
    INACTIVO: 'Inactivo',
    VENDIDO: 'Vendido',
  }
  return mapa[estado] || estado || 'Desconocido'
}

function claseInsigniaEstado(estado) {
  if (estado === 'DISPONIBLE') return 'insignia--disponible'
  if (estado === 'INACTIVO') return 'insignia--inactivo'
  if (estado === 'VENDIDO') return 'insignia--vendido'
  return ''
}

async function cargarProductos() {
  const idConsulta = ++ultimaConsultaId
  cargando.value = true
  errorLista.value = ''

  try {
    const respuesta = await listarProductosAdmin({
      busqueda: busquedaActiva.value,
      estado: estadoFiltro.value,
      pagina: pagina.value,
      tamano: TAMANO_PAGINA,
    })

    if (idConsulta !== ultimaConsultaId) return

    productos.value = respuesta.contenido
    pagina.value = respuesta.pagina
    totalElementos.value = respuesta.totalElementos
    totalPaginas.value = respuesta.totalPaginas
    ultimaPagina.value = respuesta.ultima
    imagenesConError.value = {}
  } catch (err) {
    if (idConsulta !== ultimaConsultaId) return
    productos.value = []
    totalElementos.value = 0
    totalPaginas.value = 0
    ultimaPagina.value = true
    errorLista.value = obtenerMensajeErrorModeracion(err)
  } finally {
    if (idConsulta === ultimaConsultaId) {
      cargando.value = false
    }
  }
}

// Debounce de 400 ms para búsqueda por texto
watch(busquedaInput, (nuevoValor) => {
  clearTimeout(temporizadorDebounce)
  temporizadorDebounce = setTimeout(() => {
    busquedaActiva.value = nuevoValor.trim()
    pagina.value = 0
    cargarProductos()
  }, 400)
})

function seleccionarEstado(nuevoEstado) {
  if (estadoFiltro.value === nuevoEstado) return
  estadoFiltro.value = nuevoEstado
  pagina.value = 0
  cargarProductos()
}

function cambiarPagina(nuevaPagina) {
  if (cargando.value) return
  if (nuevaPagina < 0) return
  if (totalPaginas.value > 0 && nuevaPagina >= totalPaginas.value) return
  pagina.value = nuevaPagina
  cargarProductos()
}

function abrirConfirmacion(producto, accion) {
  productoSeleccionado.value = producto
  accionModal.value = accion
  motivo.value = ''
  errorModal.value = ''
  modalAbierto.value = true
}

function cerrarModal() {
  if (enviandoAccion.value) return
  modalAbierto.value = false
  productoSeleccionado.value = null
  motivo.value = ''
  errorModal.value = ''
}

async function confirmarModeracion() {
  if (!productoSeleccionado.value || enviandoAccion.value) return

  const errorMotivo = validarMotivoModeracion(motivo.value)
  if (errorMotivo) {
    errorModal.value = errorMotivo
    return
  }

  const estadoDestino = esDesactivar.value ? 'INACTIVO' : 'DISPONIBLE'
  const idProducto = productoSeleccionado.value.id
  const tituloProducto = productoSeleccionado.value.titulo

  enviandoAccion.value = true
  errorModal.value = ''

  try {
    await cambiarEstadoProductoAdmin(idProducto, {
      estado: estadoDestino,
      motivo: motivo.value,
    })
    actualizarPendientes()

    modalAbierto.value = false
    productoSeleccionado.value = null
    motivo.value = ''

    notificacion.value = {
      tipo: 'exito',
      texto:
        estadoDestino === 'INACTIVO'
          ? `La publicación "${tituloProducto}" fue desactivada correctamente.`
          : `La publicación "${tituloProducto}" fue reactivada correctamente.`,
    }

    await cargarProductos()
  } catch (err) {
    errorModal.value = obtenerMensajeErrorModeracion(err)
    // Si el estado en servidor cambió o ya no existe, refrescar en segundo plano
    if (err?.status === 404 || err?.status === 409) {
      cargarProductos()
    }
  } finally {
    enviandoAccion.value = false
  }
}

function manejarTecla(evento) {
  if (evento.key === 'Escape' && modalAbierto.value) {
    cerrarModal()
  }
}

function marcarImagenConError(id) {
  imagenesConError.value = { ...imagenesConError.value, [id]: true }
}

onMounted(() => {
  window.addEventListener('keydown', manejarTecla)
  cargarProductos()
})

onBeforeUnmount(() => {
  clearTimeout(temporizadorDebounce)
  window.removeEventListener('keydown', manejarTecla)
})
</script>

<template>
  <section class="moderacion" aria-labelledby="titulo-moderacion">
    <header class="moderacion__cabecera">
      <div>
        <span class="moderacion__etiqueta">Panel de administración</span>
        <h1 id="titulo-moderacion" class="moderacion__titulo">Moderación de publicaciones</h1>
        <p class="moderacion__subtitulo">
          Revisa el catálogo completo, filtra por estado y desactiva o reactiva publicaciones moderadas.
        </p>
      </div>
      <div v-if="!cargando && !errorLista" class="moderacion__resumen" aria-live="polite">
        <strong>{{ totalElementos }}</strong>
        <span>{{ totalElementos === 1 ? 'publicación' : 'publicaciones' }}</span>
      </div>
    </header>

    <BaseAlert v-if="notificacion" :tipo="notificacion.tipo" class="moderacion__notificacion">
      {{ notificacion.texto }}
    </BaseAlert>

    <!-- Barra de filtros: búsqueda con debounce + estado -->
    <section class="filtros" aria-label="Filtros de moderación">
      <div class="filtros__busqueda">
        <label for="busqueda-admin" class="filtros__label">Buscar publicación</label>
        <div class="buscador">
          <span class="material-symbols-outlined buscador__icono" aria-hidden="true">search</span>
          <input
            id="busqueda-admin"
            v-model="busquedaInput"
            type="search"
            class="buscador__input"
            placeholder="Buscar por título, vendedor o palabra clave..."
            autocomplete="off"
          />
        </div>
      </div>

      <div class="filtros__estados">
        <span class="filtros__label">Estado</span>
        <div class="chips" role="group" aria-label="Filtrar por estado">
          <button
            v-for="opcion in ESTADOS_FILTRO"
            :key="opcion.valor || 'TODOS'"
            type="button"
            class="chip"
            :class="{ 'chip--activo': estadoFiltro === opcion.valor }"
            :aria-pressed="estadoFiltro === opcion.valor"
            @click="seleccionarEstado(opcion.valor)"
          >
            {{ opcion.etiqueta }}
          </button>
        </div>
      </div>
    </section>

    <!-- Estado de carga -->
    <div v-if="cargando" class="estado-caja" role="status" aria-live="polite">
      <BaseSpinner size="lg" etiqueta="Cargando publicaciones" />
      <p class="estado-caja__texto">Cargando publicaciones...</p>
    </div>

    <!-- Estado de error con botón Reintentar -->
    <BaseAlert v-else-if="errorLista" tipo="error" titulo="No se pudieron cargar las publicaciones">
      {{ errorLista }}
      <template #acciones>
        <BaseButton size="sm" @click="cargarProductos">Reintentar</BaseButton>
      </template>
    </BaseAlert>

    <!-- Estado vacío -->
    <div v-else-if="productos.length === 0" class="estado-caja">
      <span class="material-symbols-outlined estado-caja__icono" aria-hidden="true">inventory_2</span>
      <p class="estado-caja__texto">No hay publicaciones con estos filtros</p>
    </div>

    <!-- Tabla de publicaciones (en móvil se muestra como tarjetas sin desborde horizontal) -->
    <div v-else class="tabla-contenedor">
      <table class="tabla" role="table">
        <thead role="rowgroup">
          <tr role="row">
            <th role="columnheader">Publicación</th>
            <th role="columnheader">Vendedor</th>
            <th role="columnheader">Precio final</th>
            <th role="columnheader">Estado</th>
            <th role="columnheader" class="tabla__col-acciones">Acciones</th>
          </tr>
        </thead>
        <tbody role="rowgroup">
          <tr v-for="producto in productos" :key="producto.id" role="row">
            <td role="cell" class="tabla__col-producto">
              <div class="celda-producto">
                <div class="miniatura">
                  <img
                    v-if="producto.imagenPrincipal && !imagenesConError[producto.id]"
                    :src="producto.imagenPrincipal"
                    :alt="producto.titulo"
                    loading="lazy"
                    @error="marcarImagenConError(producto.id)"
                  />
                  <span v-else class="material-symbols-outlined miniatura__vacia" aria-hidden="true">image</span>
                </div>
                <div class="celda-producto__info">
                  <strong class="celda-producto__titulo">{{ producto.titulo }}</strong>
                  <span>Unidades restantes: {{ producto.cantidad ?? (producto.estado === 'VENDIDO' ? 0 : 1) }}</span>
                  <span class="celda-producto__meta">
                    ID #{{ producto.id }}
                    <template v-if="producto.categoriaNombre"> · {{ producto.categoriaNombre }}</template>
                  </span>
                </div>
              </div>
            </td>

            <td role="cell" data-label="Vendedor">
              <div class="celda-vendedor">
                <span class="celda-vendedor__nombre">{{ producto.vendedorNombre || 'Sin nombre' }}</span>
                <span v-if="correoVendedor(producto)" class="celda-vendedor__correo">
                  {{ correoVendedor(producto) }}
                </span>
              </div>
            </td>

            <td role="cell" data-label="Precio final">
              <div class="celda-precio">
                <strong>{{ formatearPrecio(producto.precioFinal ?? producto.precio) }}</strong>
                <span
                  v-if="producto.precio != null && producto.precioFinal != null && Number(producto.precioFinal) < Number(producto.precio)"
                  class="celda-precio__base"
                >
                  {{ formatearPrecio(producto.precio) }}
                </span>
              </div>
            </td>

            <td role="cell" data-label="Estado">
              <div class="celda-estado">
                <span class="insignia" :class="claseInsigniaEstado(producto.estado)">
                  {{ etiquetaEstado(producto.estado) }}
                </span>
                <span v-if="producto.moderado" class="insignia insignia--moderado">
                  Moderado
                </span>
              </div>
            </td>

            <td role="cell" class="tabla__col-acciones">
              <div class="acciones-fila">
                <BaseButton
                  v-if="producto.estado === 'DISPONIBLE'"
                  variant="secondary"
                  size="sm"
                  :disabled="enviandoAccion"
                  @click="abrirConfirmacion(producto, 'DESACTIVAR')"
                >
                  Desactivar
                </BaseButton>
                <BaseButton
                  v-else-if="puedeReactivar(producto)"
                  variant="primary"
                  size="sm"
                  :disabled="enviandoAccion"
                  @click="abrirConfirmacion(producto, 'REACTIVAR')"
                >
                  Reactivar
                </BaseButton>
                <span v-else class="sin-acciones">—</span>
              </div>
            </td>
          </tr>
        </tbody>
      </table>
    </div>

    <!-- Paginador simple usando pagina y totalPaginas -->
    <nav
      v-if="!cargando && !errorLista && totalPaginas > 0"
      class="paginador"
      aria-label="Paginación de moderación"
    >
      <BaseButton
        variant="secondary"
        size="sm"
        :disabled="pagina <= 0 || cargando"
        @click="cambiarPagina(pagina - 1)"
      >
        Anterior
      </BaseButton>

      <span class="paginador__info">
        Página {{ pagina + 1 }} de {{ totalPaginas }}
      </span>

      <BaseButton
        variant="secondary"
        size="sm"
        :disabled="ultimaPagina || pagina + 1 >= totalPaginas || cargando"
        @click="cambiarPagina(pagina + 1)"
      >
        Siguiente
      </BaseButton>
    </nav>

    <!-- Modal de confirmación de Desactivar / Reactivar -->
    <div
      v-if="modalAbierto"
      class="modal-fondo"
      role="dialog"
      aria-modal="true"
      aria-labelledby="modal-moderacion-titulo"
      @click.self="cerrarModal"
    >
      <div class="modal-caja">
        <header class="modal-caja__cabecera">
          <h2 id="modal-moderacion-titulo" class="modal-caja__titulo">
            {{ esDesactivar ? 'Desactivar publicación' : 'Reactivar publicación' }}
          </h2>
          <button
            type="button"
            class="modal-caja__cerrar"
            aria-label="Cerrar confirmación"
            :disabled="enviandoAccion"
            @click="cerrarModal"
          >
            ✕
          </button>
        </header>

        <p v-if="esDesactivar" class="modal-caja__mensaje">
          ¿Deseas desactivar la publicación '{{ productoSeleccionado?.titulo }}'? Dejará de ser visible en el catálogo.
        </p>
        <p v-else class="modal-caja__mensaje">
          ¿Deseas reactivar la publicación '{{ productoSeleccionado?.titulo }}'? Volverá a ser visible en el catálogo.
        </p>

        <div class="campo-motivo">
          <div class="campo-motivo__cabecera">
            <label for="motivo-moderacion" class="campo-motivo__label">
              Motivo (opcional)
            </label>
            <span
              class="campo-motivo__contador"
              :class="{ 'campo-motivo__contador--excedido': motivoExcedido }"
            >
              {{ longitudMotivo }}/{{ MAX_MOTIVO }}
            </span>
          </div>
          <textarea
            id="motivo-moderacion"
            v-model="motivo"
            rows="3"
            class="campo-motivo__textarea"
            :class="{ 'campo-motivo__textarea--error': motivoExcedido }"
            :disabled="enviandoAccion"
            placeholder="Describe brevemente el motivo de la moderación (máximo 300 caracteres)..."
          />
          <p v-if="motivoExcedido" class="campo-motivo__ayuda-error">
            El motivo supera el límite de {{ MAX_MOTIVO }} caracteres.
          </p>
        </div>

        <BaseAlert v-if="errorModal" tipo="error" class="modal-caja__error">
          {{ errorModal }}
        </BaseAlert>

        <footer class="modal-caja__acciones">
          <BaseButton
            variant="secondary"
            size="sm"
            :disabled="enviandoAccion"
            @click="cerrarModal"
          >
            Cancelar
          </BaseButton>
          <BaseButton
            variant="primary"
            size="sm"
            :loading="enviandoAccion"
            :disabled="enviandoAccion || motivoExcedido"
            @click="confirmarModeracion"
          >
            {{ esDesactivar ? 'Confirmar desactivación' : 'Confirmar reactivación' }}
          </BaseButton>
        </footer>
      </div>
    </div>
  </section>
</template>

<style scoped>
.moderacion {
  display: flex;
  flex-direction: column;
  gap: var(--cm-esp-lg);
}

.moderacion__cabecera {
  display: flex;
  justify-content: space-between;
  align-items: flex-end;
  gap: var(--cm-esp-md);
  flex-wrap: wrap;
}

.moderacion__etiqueta {
  display: inline-block;
  padding: 0.2rem 0.6rem;
  border-radius: var(--cm-radio);
  background: var(--cm-primario-suave);
  color: var(--cm-primario);
  font-size: var(--cm-label-sm);
  font-weight: 700;
  text-transform: uppercase;
  letter-spacing: 0.04em;
  margin-bottom: var(--cm-esp-xs);
}

.moderacion__titulo {
  margin: 0;
  font-size: clamp(1.45rem, 4vw, var(--cm-headline-lg));
  line-height: 1.2;
  color: var(--cm-texto);
  overflow-wrap: anywhere;
}

.moderacion__subtitulo {
  margin: var(--cm-esp-xs) 0 0;
  color: var(--cm-texto-suave);
  font-size: var(--cm-body-md);
}

.moderacion__resumen {
  display: flex;
  align-items: baseline;
  gap: var(--cm-esp-xs);
  padding: var(--cm-esp-sm) var(--cm-esp-md);
  border-radius: var(--cm-radio-lg);
  background: var(--cm-superficie);
  border: 1px solid var(--cm-borde);
  color: var(--cm-texto-suave);
  font-size: var(--cm-body-md);
}

.moderacion__resumen strong {
  color: var(--cm-texto);
  font-size: 1.15rem;
}

/* Filtros */
.filtros {
  display: flex;
  flex-wrap: wrap;
  gap: var(--cm-esp-md);
  align-items: flex-end;
  padding: var(--cm-esp-md);
  background: var(--cm-superficie);
  border: 1px solid var(--cm-borde);
  border-radius: var(--cm-radio-lg);
}

.filtros__busqueda {
  flex: 1 1 260px;
  min-width: 0;
  max-width: 100%;
  display: flex;
  flex-direction: column;
  gap: var(--cm-esp-xs);
}

.filtros__estados {
  min-width: 0;
  max-width: 100%;
  display: flex;
  flex-direction: column;
  gap: var(--cm-esp-xs);
}

.filtros__label {
  font-size: var(--cm-label-md);
  font-weight: 600;
  color: var(--cm-texto);
}

.buscador {
  position: relative;
  display: flex;
  align-items: center;
}

.buscador__icono {
  position: absolute;
  left: 0.75rem;
  font-size: 20px;
  color: var(--cm-texto-suave);
  pointer-events: none;
}

.buscador__input {
  width: 100%;
  min-height: 40px;
  padding: 0.5rem 0.75rem 0.5rem 2.4rem;
  border: 1px solid var(--cm-borde);
  border-radius: var(--cm-radio-lg);
  background: var(--cm-campo);
  color: var(--cm-texto);
  font: inherit;
  font-size: var(--cm-body-md);
}

.buscador__input:focus {
  outline: 2px solid var(--cm-foco);
  outline-offset: 1px;
}

.chips {
  display: flex;
  flex-wrap: wrap;
  gap: var(--cm-esp-xs);
}

.chip {
  min-height: 40px;
  padding: 0.4rem 0.9rem;
  border: 1px solid var(--cm-borde);
  border-radius: var(--cm-radio-lg);
  background: var(--cm-superficie);
  color: var(--cm-texto-suave);
  font: inherit;
  font-size: var(--cm-label-md);
  font-weight: 600;
  cursor: pointer;
  transition: background-color 0.15s ease, color 0.15s ease, border-color 0.15s ease;
}

.chip:hover {
  background: var(--cm-campo);
  color: var(--cm-texto);
}

.chip--activo {
  background: var(--cm-primario);
  border-color: var(--cm-primario);
  color: var(--cm-sobre-primario);
}

.chip--activo:hover {
  background: var(--cm-primario-hover);
  color: var(--cm-sobre-primario);
}

/* Estados vacíos / carga */
.estado-caja {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: var(--cm-esp-sm);
  padding: var(--cm-esp-2xl) var(--cm-esp-md);
  background: var(--cm-superficie);
  border: 1px solid var(--cm-borde);
  border-radius: var(--cm-radio-lg);
  text-align: center;
}

.estado-caja__icono {
  font-size: 40px;
  color: var(--cm-texto-suave);
}

.estado-caja__texto {
  margin: 0;
  color: var(--cm-texto-suave);
  font-size: var(--cm-texto-lg);
  font-weight: 500;
}

/* Tabla */
.tabla-contenedor {
  width: 100%;
  overflow-x: auto;
  background: var(--cm-superficie);
  border: 1px solid var(--cm-borde);
  border-radius: var(--cm-radio-lg);
  box-shadow: 0 2px 8px rgba(40, 43, 81, 0.05);
}

.tabla {
  width: 100%;
  border-collapse: collapse;
  min-width: 0;
}

.tabla th,
.tabla td {
  padding: 0.9rem 1rem;
  text-align: left;
  border-bottom: 1px solid var(--cm-borde);
  vertical-align: middle;
}

.tabla thead th {
  background: var(--cm-campo);
  color: var(--cm-texto-suave);
  font-size: var(--cm-label-md);
  font-weight: 700;
  text-transform: uppercase;
  letter-spacing: 0.03em;
}

.tabla tbody tr:last-child td {
  border-bottom: none;
}

.tabla tbody tr:hover {
  background: rgba(241, 239, 255, 0.45);
}

.tabla__col-acciones {
  text-align: right;
  white-space: nowrap;
}

.celda-producto {
  display: flex;
  align-items: center;
  gap: 0.75rem;
}

.miniatura {
  width: 52px;
  height: 52px;
  flex-shrink: 0;
  border-radius: var(--cm-radio);
  background: var(--cm-campo);
  border: 1px solid var(--cm-borde);
  overflow: hidden;
  display: flex;
  align-items: center;
  justify-content: center;
}

.miniatura img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.miniatura__vacia {
  font-size: 22px;
  color: var(--cm-texto-suave);
}

.celda-producto__info {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.celda-producto__titulo {
  color: var(--cm-texto);
  font-size: var(--cm-body-md);
  font-weight: 600;
  overflow-wrap: anywhere;
}

.celda-producto__meta {
  color: var(--cm-texto-suave);
  font-size: var(--cm-body-sm);
  overflow-wrap: anywhere;
}

.celda-vendedor {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.celda-vendedor__nombre {
  color: var(--cm-texto);
  font-size: var(--cm-body-md);
  font-weight: 500;
  overflow-wrap: anywhere;
}

.celda-vendedor__correo {
  color: var(--cm-texto-suave);
  font-size: var(--cm-body-sm);
  overflow-wrap: anywhere;
}

.celda-precio {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.celda-precio strong {
  color: var(--cm-texto);
  font-size: var(--cm-body-md);
}

.celda-precio__base {
  color: var(--cm-texto-suave);
  font-size: var(--cm-body-sm);
  text-decoration: line-through;
}

.celda-estado {
  display: flex;
  flex-wrap: wrap;
  gap: var(--cm-esp-xs);
  align-items: center;
}

.insignia {
  display: inline-flex;
  align-items: center;
  padding: 0.22rem 0.6rem;
  border-radius: 999px;
  font-size: var(--cm-label-sm);
  font-weight: 700;
  letter-spacing: 0.02em;
}

.insignia--disponible {
  background: var(--cm-exito-fondo);
  color: var(--cm-exito);
}

.insignia--inactivo {
  background: var(--cm-error-fondo);
  color: var(--cm-error);
}

.insignia--vendido {
  background: var(--cm-secundario-fondo);
  color: var(--cm-texto-suave);
}

.insignia--moderado {
  background: var(--cm-primario-suave);
  color: var(--cm-primario);
}

.acciones-fila {
  display: inline-flex;
  justify-content: flex-end;
  gap: var(--cm-esp-xs);
}

.sin-acciones {
  color: var(--cm-texto-suave);
}

/* Paginador */
.paginador {
  display: flex;
  justify-content: center;
  align-items: center;
  flex-wrap: wrap;
  gap: var(--cm-esp-sm) var(--cm-esp-md);
}

.paginador__info {
  font-size: var(--cm-body-md);
  font-weight: 600;
  color: var(--cm-texto-suave);
}

/* Modal */
.modal-fondo {
  position: fixed;
  inset: 0;
  z-index: 50;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: var(--cm-esp-md);
  background: rgba(27, 27, 58, 0.55);
}

.modal-caja {
  width: 100%;
  max-width: 520px;
  max-height: 90vh;
  overflow-y: auto;
  background: var(--cm-superficie);
  border-radius: var(--cm-radio-lg);
  box-shadow: var(--cm-sombra);
  padding: var(--cm-esp-lg);
  display: flex;
  flex-direction: column;
  gap: var(--cm-esp-md);
}

.modal-caja__cabecera {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: var(--cm-esp-sm);
}

.modal-caja__titulo {
  margin: 0;
  font-size: 1.25rem;
  color: var(--cm-texto);
}

.modal-caja__cerrar {
  width: 34px;
  height: 34px;
  border: 0;
  border-radius: var(--cm-radio);
  background: transparent;
  color: var(--cm-texto-suave);
  font-size: 1.1rem;
  cursor: pointer;
}

.modal-caja__cerrar:hover:not(:disabled) {
  background: var(--cm-campo);
  color: var(--cm-texto);
}

.modal-caja__cerrar:disabled {
  opacity: 0.5;
  cursor: not-allowed;
}

.modal-caja__mensaje {
  margin: 0;
  color: var(--cm-texto);
  font-size: var(--cm-body-md);
  line-height: 1.5;
}

.campo-motivo {
  display: flex;
  flex-direction: column;
  gap: var(--cm-esp-xs);
}

.campo-motivo__cabecera {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.campo-motivo__label {
  font-size: var(--cm-label-md);
  font-weight: 600;
  color: var(--cm-texto);
}

.campo-motivo__contador {
  font-size: var(--cm-label-sm);
  font-weight: 600;
  color: var(--cm-texto-suave);
}

.campo-motivo__contador--excedido {
  color: var(--cm-error);
}

.campo-motivo__textarea {
  width: 100%;
  padding: 0.65rem 0.75rem;
  border: 1px solid var(--cm-borde);
  border-radius: var(--cm-radio-lg);
  background: var(--cm-campo);
  color: var(--cm-texto);
  font: inherit;
  font-size: var(--cm-body-md);
  resize: vertical;
}

.campo-motivo__textarea:focus {
  outline: 2px solid var(--cm-foco);
  outline-offset: 1px;
}

.campo-motivo__textarea--error {
  border-color: var(--cm-error-borde);
}

.campo-motivo__ayuda-error {
  margin: 0;
  color: var(--cm-error);
  font-size: var(--cm-body-sm);
  font-weight: 500;
}

.modal-caja__acciones {
  display: flex;
  justify-content: flex-end;
  flex-wrap: wrap;
  gap: var(--cm-esp-sm);
  margin-top: var(--cm-esp-xs);
}

/* Tablet (768 px): tabla compacta sin desborde horizontal */
@media (max-width: 960px) {
  .tabla th,
  .tabla td {
    padding: 0.75rem 0.65rem;
  }
}

/* Celular (360 px - 720 px): tarjetas apiladas con acciones visibles sin scroll horizontal */
@media (max-width: 720px) {
  .filtros {
    padding: 0.85rem;
  }

  .tabla-contenedor {
    overflow-x: visible;
    background: transparent;
    border: 0;
    box-shadow: none;
  }

  .tabla,
  .tabla tbody {
    display: flex;
    flex-direction: column;
    gap: 0.75rem;
    width: 100%;
  }

  .tabla thead {
    position: absolute;
    width: 1px;
    height: 1px;
    overflow: hidden;
    clip: rect(0 0 0 0);
    white-space: nowrap;
  }

  .tabla tbody tr {
    display: flex;
    flex-direction: column;
    gap: 0.65rem;
    padding: 1rem;
    background: var(--cm-superficie);
    border: 1px solid var(--cm-borde);
    border-radius: var(--cm-radio-lg);
    box-shadow: 0 2px 8px rgba(40, 43, 81, 0.05);
  }

  .tabla tbody tr:hover {
    background: var(--cm-superficie);
  }

  .tabla td {
    display: flex;
    justify-content: space-between;
    align-items: center;
    gap: 0.75rem;
    padding: 0;
    border-bottom: 0;
    width: 100%;
  }

  .tabla td[data-label]::before {
    content: attr(data-label);
    font-size: var(--cm-label-sm);
    font-weight: 700;
    text-transform: uppercase;
    letter-spacing: 0.03em;
    color: var(--cm-texto-suave);
    flex-shrink: 0;
  }

  .tabla td.tabla__col-producto {
    display: block;
    padding-bottom: 0.65rem;
    border-bottom: 1px solid var(--cm-borde);
  }

  .celda-vendedor,
  .celda-precio,
  .celda-estado {
    align-items: flex-end;
    text-align: right;
  }

  .tabla__col-acciones {
    padding-top: 0.4rem !important;
    border-top: 1px solid var(--cm-borde);
    justify-content: flex-end;
  }

  .acciones-fila {
    width: 100%;
    justify-content: flex-end;
  }

  .modal-caja {
    padding: var(--cm-esp-md);
  }
}
</style>
