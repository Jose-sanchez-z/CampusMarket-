<script setup>
// Filtros del catálogo (S3-T05, HU-09): búsqueda, categoría y rango de precio final.
// Desktop: "catalogo con filtro (desktop)". Celular: "catalogo con filtro (movil)" y,
// sin resultados, el modo compacto de "catalogo sin resultados (movil)".
// Los cambios se aplican solos (con una pequeña espera al escribir) y con el botón Aplicar.
import { reactive, computed, watch, ref, onBeforeUnmount } from 'vue'

const props = defineProps({
  categorias: { type: Array, default: () => [] }, // [{ id, nombre }] activas
  filtros: { type: Object, required: true }, // { busqueda, categoria, precioMin, precioMax } aplicados
  compacto: { type: Boolean, default: false }, // celular sin resultados
})
const emit = defineEmits(['aplicar', 'limpiar'])

const entrada = ref(null)
const borrador = reactive({ busqueda: '', categoria: 'todos', precioMin: '', precioMax: '' })

// El borrador se mantiene igual a los filtros de la dirección (atrás/adelante, limpiar...)
function sincronizar(f) {
  if (borrador.busqueda.trim() !== f.busqueda) borrador.busqueda = f.busqueda
  borrador.categoria = f.categoria
  if (String(borrador.precioMin) !== f.precioMin) borrador.precioMin = f.precioMin
  if (String(borrador.precioMax) !== f.precioMax) borrador.precioMax = f.precioMax
}
sincronizar(props.filtros)
watch(() => props.filtros, sincronizar, { deep: true })

let temporizador = null
function aplicar() {
  clearTimeout(temporizador)
  emit('aplicar', {
    busqueda: borrador.busqueda.trim(),
    categoria: borrador.categoria,
    precioMin: String(borrador.precioMin ?? ''),
    precioMax: String(borrador.precioMax ?? ''),
  })
}
watch(
  () => [borrador.busqueda, borrador.precioMin, borrador.precioMax],
  () => {
    clearTimeout(temporizador)
    temporizador = setTimeout(aplicar, 450)
  }
)
onBeforeUnmount(() => clearTimeout(temporizador))

function elegirCategoria(id) {
  borrador.categoria = String(id)
  aplicar()
}
function borrarBusqueda() {
  borrador.busqueda = ''
  aplicar()
}

// Chips de "FILTROS ACTIVOS" (textos de los mockups)
const pesos = (n) =>
  '$' + new Intl.NumberFormat('es-CO', { maximumFractionDigits: 0, useGrouping: 'always' }).format(Number(n))

const chips = computed(() => {
  const f = props.filtros
  const lista = []
  if (f.busqueda) lista.push({ clave: 'busqueda', texto: `Búsqueda: ${f.busqueda}` })
  const cat = props.categorias.find((c) => String(c.id) === f.categoria)
  if (cat) lista.push({ clave: 'categoria', texto: `Categoría: ${cat.nombre}` })
  const hayMin = f.precioMin !== ''
  const hayMax = f.precioMax !== ''
  if (hayMin && hayMax) {
    lista.push({ clave: 'rango', texto: `Rango: ${pesos(f.precioMin)} - ${pesos(f.precioMax)} COP` })
  } else if (hayMin) {
    lista.push({ clave: 'precioMin', texto: `Precio mín: ${pesos(f.precioMin)} COP` })
  } else if (hayMax) {
    lista.push({
      clave: 'precioMax',
      texto: `Precio máx: ${pesos(f.precioMax)} COP`,
      textoCel: `Hasta ${pesos(f.precioMax)} COP`,
    })
  }
  return lista
})

function quitar(clave) {
  const f = { ...props.filtros }
  if (clave === 'busqueda') f.busqueda = ''
  if (clave === 'categoria') f.categoria = 'todos'
  if (clave === 'rango' || clave === 'precioMin') f.precioMin = ''
  if (clave === 'rango' || clave === 'precioMax') f.precioMax = ''
  emit('aplicar', f)
}

defineExpose({ enfocar: () => entrada.value?.focus() })
</script>

<template>
  <section class="filtros" :class="{ compacto }" aria-label="Filtros del catálogo">
    <form class="fila" @submit.prevent="aplicar">
      <label class="campo busqueda">
        <span class="etiqueta">Búsqueda rápida</span>
        <span class="caja">
          <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
            <circle cx="11" cy="11" r="8" /><path d="m21 21-4.3-4.3" />
          </svg>
          <!-- S4-T08: en celular la etiqueta visible se oculta; el aria-label mantiene el nombre accesible. -->
          <input ref="entrada" v-model="borrador.busqueda" type="search" aria-label="Búsqueda rápida" placeholder="Buscar laptops, libros, accesorios..." />
          <button v-if="borrador.busqueda" type="button" class="borrar" aria-label="Borrar búsqueda" @click="borrarBusqueda">×</button>
        </span>
      </label>

      <label class="campo categoria-pc">
        <span class="etiqueta">Categoría</span>
        <select v-model="borrador.categoria" @change="elegirCategoria($event.target.value)">
          <option value="todos">Todas las categorías</option>
          <option v-for="c in categorias" :key="c.id" :value="String(c.id)">{{ c.nombre }}</option>
        </select>
      </label>

      <div class="chips-categoria" role="group" aria-label="Categorías">
        <button type="button" class="chip" :class="{ activo: borrador.categoria === 'todos' }" @click="elegirCategoria('todos')">Todos</button>
        <button
          v-for="c in categorias"
          :key="c.id"
          type="button"
          class="chip"
          :class="{ activo: borrador.categoria === String(c.id) }"
          @click="elegirCategoria(c.id)"
        >
          {{ c.nombre }}
        </button>
      </div>

      <div class="campo precios">
        <span class="etiqueta etiqueta-pc">Rango de Precio ($ COP)</span>
        <div class="par">
          <label class="precio">
            <span class="etiqueta-cel">Precio mín.</span>
            <span class="entrada-precio"><span class="signo">$</span><input v-model="borrador.precioMin" type="number" min="0" inputmode="numeric" aria-label="Precio mínimo" /></span>
          </label>
          <span class="guion">-</span>
          <label class="precio">
            <span class="etiqueta-cel">Precio máx.</span>
            <span class="entrada-precio"><span class="signo">$</span><input v-model="borrador.precioMax" type="number" min="0" inputmode="numeric" aria-label="Precio máximo" /></span>
          </label>
        </div>
      </div>

      <button type="button" class="boton-limpiar" @click="$emit('limpiar')">
        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
          <path d="M13.013 3H2l8 9.46V19l4 2v-8.54l.9-1.055" /><path d="m22 3-5 5" /><path d="m17 3 5 5" />
        </svg>
       Limpiar filtros
      </button>

      <button type="submit" class="boton-aplicar">
        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
          <path d="M22 3H2l8 9.46V19l4 2v-8.54z" />
        </svg>
        Aplicar
      </button>
    </form>

    <div v-if="chips.length" class="activos">
      <span class="etiqueta-activos">FILTROS ACTIVOS:</span>
      <button v-for="c in chips" :key="c.clave" type="button" class="chip-activo" :aria-label="`Quitar filtro ${c.texto}`" @click="quitar(c.clave)">
        <span :class="{ 'solo-pc': c.textoCel }">{{ c.texto }}</span>
        <span v-if="c.textoCel" class="solo-cel">{{ c.textoCel }}</span>
        <span aria-hidden="true">×</span>
      </button>
      <button type="button" class="limpiar-cel" @click="$emit('limpiar')">Limpiar filtros</button>
    </div>
  </section>
</template>

<style scoped>
.filtros { margin-bottom: 1.5rem; padding: 1.25rem; background: var(--superficie); border: 1px solid var(--borde); border-radius: 12px; }
.fila {
  display: grid; align-items: end; gap: 1rem;
  grid-template-columns: minmax(200px, 1.6fr) minmax(170px, 1fr) minmax(250px, 1.3fr) auto auto;
  grid-template-areas: 'busqueda categoria precios limpiar aplicar';
}
.busqueda { grid-area: busqueda; }
.categoria-pc { grid-area: categoria; }
.precios { grid-area: precios; }
.boton-limpiar { grid-area: limpiar; }
.boton-aplicar { grid-area: aplicar; }
.chips-categoria { grid-area: chips; display: none; }

.campo { display: block; min-width: 0; }
.etiqueta { display: block; margin-bottom: 0.35rem; font-size: 0.8rem; color: var(--texto-suave); }
.etiqueta-cel { display: none; }
.caja { display: flex; align-items: center; gap: 0.6rem; min-height: 44px; min-width: 0; padding: 0 0.8rem; border-radius: 10px; background: var(--suave); color: var(--texto-suave); }
.caja input { flex: 1; min-width: 0; border: 0; outline: 0; background: transparent; font: inherit; color: var(--texto); }
.borrar { display: none; flex-shrink: 0; width: 36px; height: 36px; border: 0; border-radius: 50%; background: #fff; color: var(--texto); font-size: 1.1rem; line-height: 1; cursor: pointer; }
select {
  width: 100%; min-height: 44px; padding: 0 0.8rem; border: 1px solid var(--borde); border-radius: 10px;
  background: #fff; color: var(--texto); font: inherit;
}
.par { display: flex; align-items: center; gap: 0.5rem; min-width: 0; }
.precio { flex: 1; min-width: 0; }
.entrada-precio { display: flex; align-items: center; gap: 0.35rem; min-height: 44px; min-width: 0; padding: 0 0.7rem; border: 1px solid var(--borde); border-radius: 10px; background: #fff; }
.signo { color: var(--texto-suave); }
.entrada-precio input { width: 100%; min-width: 0; border: 0; outline: 0; background: transparent; font: inherit; color: var(--texto); }
.guion { color: var(--texto-suave); }

.boton-limpiar, .boton-aplicar {
  display: inline-flex; align-items: center; justify-content: center; gap: 0.4rem; min-height: 44px;
  padding: 0 1rem; border-radius: 8px; font: inherit; font-weight: 600; cursor: pointer; white-space: nowrap;
}
.boton-limpiar { border: 1px solid var(--borde); background: #fff; color: var(--texto); }
.boton-aplicar { border: 0; background: var(--primario); color: #fff; }

.activos { display: flex; flex-wrap: wrap; align-items: center; gap: 0.5rem; margin-top: 1rem; padding-top: 1rem; border-top: 1px solid var(--borde); }
.etiqueta-activos { font-size: 0.7rem; font-weight: 700; letter-spacing: 0.05em; color: var(--texto-suave); }
.chip-activo {
  display: inline-flex; align-items: center; gap: 0.4rem; padding: 0.3rem 0.7rem; border: 1px solid var(--borde);
  border-radius: 999px; background: #fff; color: var(--texto); font: inherit; font-size: 0.8rem; cursor: pointer;
  max-width: 100%; overflow-wrap: anywhere; text-align: left;
}
.limpiar-cel { display: none; }
.solo-cel { display: none; }

/* Tablet y desktop angosto: la búsqueda ocupa una fila y el resto otra */
@media (max-width: 1100px) {
  .fila {
    grid-template-columns: 1fr 1.4fr auto auto;
    grid-template-areas: 'busqueda busqueda busqueda busqueda' 'categoria precios limpiar aplicar';
  }
}

/* Tablet angosta (768 px): categoría y precios en la segunda fila, acciones abajo sin apretar entradas */
@media (max-width: 820px) {
  .fila {
    grid-template-columns: minmax(0, 1fr) minmax(0, 1.3fr);
    grid-template-areas: 'busqueda busqueda' 'categoria precios' 'limpiar aplicar';
  }
  .boton-limpiar { justify-self: start; }
  .boton-aplicar { justify-self: end; }
}

/* Celular */
@media (max-width: 600px) {
  .solo-pc { display: none; }
  .solo-cel { display: inline; }
  .filtros { padding: 0.75rem; background: #eef0ff; border: 0; border-radius: 16px; }
  .fila { grid-template-columns: minmax(0, 1fr) auto; grid-template-areas: 'busqueda busqueda' 'chips chips' 'precios limpiar'; gap: 0.75rem; }
  .etiqueta, .categoria-pc, .boton-aplicar { display: none; }
  .etiqueta-cel { display: block; margin-bottom: 0.25rem; font-size: 0.75rem; font-weight: 700; color: var(--texto); }
  .caja { background: #fff; }
  .borrar { display: inline-flex; align-items: center; justify-content: center; }
  .chips-categoria { display: flex; gap: 0.5rem; min-width: 0; max-width: 100%; overflow-x: auto; padding-bottom: 2px; }
  .chip { flex: none; min-height: 36px; padding: 0 0.9rem; border: 0; border-radius: 999px; background: #fff; color: var(--texto); font: inherit; font-size: 0.85rem; font-weight: 600; cursor: pointer; }
  .chip.activo { background: var(--primario); color: #fff; }
  .boton-limpiar { justify-self: stretch; border: 0; background: #e4e6f5; padding: 0 0.75rem; font-size: 0.85rem; }

  .activos { display: none; }
  /* Sin resultados: solo búsqueda y filtros activos, como en el mockup */
  .compacto .fila { grid-template-areas: 'busqueda busqueda'; }
  .compacto .chips-categoria, .compacto .precios, .compacto .boton-limpiar { display: none; }
  .compacto .activos { display: flex; margin-top: 0.75rem; padding-top: 0; border-top: 0; }
  .compacto .etiqueta-activos { display: none; }
  .compacto .chip-activo { border: 0; background: #dfe3fb; font-weight: 700; font-size: 0.75rem; }
  .compacto .limpiar-cel { display: inline-block; border: 0; background: transparent; color: var(--primario); font: inherit; font-size: 0.75rem; font-weight: 700; cursor: pointer; }
}

/* Celulares muy angostos (360 px): el botón pasa a su propia fila para no apretar los precios */
@media (max-width: 400px) {
  .fila { grid-template-columns: 1fr; grid-template-areas: 'busqueda' 'chips' 'precios' 'limpiar'; }
  .compacto .fila { grid-template-areas: 'busqueda'; }
}
</style>