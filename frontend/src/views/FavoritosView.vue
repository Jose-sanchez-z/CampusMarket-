<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Heart, Plus, Trash2 } from '@lucide/vue'
import { BaseButton, BaseSpinner, BaseInput, FormField } from '@/components/ui'
import ProductoCard from '@/components/ProductoCard.vue'
import PaginadorCatalogo from '@/components/PaginadorCatalogo.vue'
import ConfirmarDialogo from '@/components/ConfirmarDialogo.vue'
import { listarListas, listarProductos, crearLista, renombrarLista, eliminarLista } from '@/services/favoritosService'
import { sincronizarIds, cambiarFavorito, avisar } from '@/stores/favoritos'

const route = useRoute()
const router = useRouter()
const listas = ref([])
const actual = computed(() => listas.value.find(l => String(l.id) === route.query.lista) || listas.value[0])
const resultado = ref(null)
const pagina = ref(1)
const cargando = ref(false)
const error = ref('')
const accion = ref('')
const nombre = ref('')
const problema = ref('')
const ocupado = ref(false)
let solicitud = 0

async function cargar(n = 1) {
  const turno = ++solicitud
  cargando.value = true
  error.value = ''
  try {
    const datos = await listarListas()
    if (turno !== solicitud) return
    listas.value = datos
    const lote = await listarProductos(actual.value.id, n)
    if (turno !== solicitud) return
    if (n > 1 && !lote.contenido.length) return cargar(Math.max(1, lote.totalPaginas))
    resultado.value = lote
    pagina.value = n
  } catch (e) {
    if (turno === solicitud) error.value = e.datos?.mensaje || 'No se pudieron cargar tus favoritos.'
  } finally {
    if (turno === solicitud) cargando.value = false
  }
}

watch(() => route.query.lista, () => {
  accion.value = ''
  cargar()
}, { immediate: true })

function seleccionar(id) {
  router.push({ name: 'favoritos', query: { lista: String(id) } })
}

function abrir(tipo) {
  accion.value = tipo
  problema.value = ''
  nombre.value = tipo === 'renombrar' ? actual.value.nombre : ''
}

async function guardar() {
  if (ocupado.value) return
  ocupado.value = true
  problema.value = ''
  try {
    if (accion.value === 'crear') {
      const nueva = await crearLista(nombre.value.trim())
      seleccionar(nueva.id)
    } else if (accion.value === 'renombrar') {
      await renombrarLista(actual.value.id, nombre.value.trim())
      await cargar(pagina.value)
    } else if (accion.value === 'eliminar') {
      await eliminarLista(actual.value.id)
      await sincronizarIds()
      seleccionar(listas.value[0].id)
    }
    accion.value = ''
  } catch (e) {
    problema.value = e.datos?.mensaje || 'No se pudo actualizar la lista. Inténtalo de nuevo.'
  } finally {
    ocupado.value = false
  }
}

async function quitar(id) {
  ocupado.value = true
  try {
    const listaId = actual.value.id
    const otras = await listarListas(id)
    await cambiarFavorito(id, listaId, false, otras.some(l => l.id !== listaId && l.contieneProducto))
    avisar('Producto quitado de la lista')
    await cargar(pagina.value)
  } catch (e) {
    avisar(e.datos?.mensaje || 'No se pudo quitar el producto. Inténtalo de nuevo.')
  } finally {
    ocupado.value = false
  }
}
</script>

<template>
  <section class="favoritos" aria-labelledby="titulo-favoritos">
    <header>
      <h1 id="titulo-favoritos"><Heart aria-hidden="true" /> Mis favoritos</h1>
      <BaseButton size="sm" :disabled="ocupado || cargando" @click="abrir('crear')">
        <Plus :size="16" aria-hidden="true" /> Nueva lista
      </BaseButton>
    </header>
    <div class="listas" role="group" aria-label="Mis listas">
      <button v-for="l in listas" :key="l.id" type="button" :aria-pressed="l.id === actual.id"
              :disabled="ocupado" @click="seleccionar(l.id)">
        {{ l.nombre }} <span>{{ l.cantidad }}</span>
      </button>
    </div>
    <div v-if="actual && !actual.predeterminada && !accion" class="acciones">
      <BaseButton size="sm" variant="secondary" :disabled="ocupado" @click="abrir('renombrar')">Renombrar</BaseButton>
      <BaseButton size="sm" variant="secondary" :disabled="ocupado" @click="abrir('eliminar')">Eliminar lista</BaseButton>
    </div>
    <form v-if="accion === 'crear' || accion === 'renombrar'" @submit.prevent="guardar">
      <FormField id="nombre-lista" :label="accion === 'crear' ? 'Nombre de la nueva lista' : 'Nuevo nombre'" :error="problema">
        <BaseInput v-model="nombre" required maxlength="40" :disabled="ocupado" />
      </FormField>
      <div class="acciones">
        <BaseButton size="sm" type="submit" :loading="ocupado" :disabled="!nombre.trim()">Guardar</BaseButton>
        <BaseButton size="sm" variant="secondary" :disabled="ocupado" @click="accion = ''">Cancelar</BaseButton>
      </div>
    </form>
    <ConfirmarDialogo :abierto="accion === 'eliminar'" titulo="¿Eliminar lista?"
      :mensaje="'Se eliminará «' + actual?.nombre + '» y sus favoritos. Las otras listas se conservarán.'"
      texto-confirmar="Eliminar" :ocupado="ocupado" :error="problema" @confirmar="guardar" @cancelar="accion = ''" />
    <BaseSpinner v-if="cargando" etiqueta="Cargando favoritos" />
    <div v-else-if="error" role="alert">
      <p>{{ error }}</p>
      <BaseButton @click="cargar()">Reintentar</BaseButton>
    </div>
    <div v-else-if="!resultado?.contenido.length" class="vacio">
      <Heart :size="40" aria-hidden="true" />
      <h2>Aún no guardaste nada</h2>
      <p>Explora el catálogo y toca el corazón para guardar un producto.</p>
      <BaseButton :to="{ name: 'catalogo' }">Explorar el catálogo</BaseButton>
    </div>
    <template v-else>
      <div class="cuadricula">
        <ProductoCard v-for="p in resultado.contenido" :key="p.id" :producto="p" :no-disponible="!p.disponible"
          @ver="router.push({ name: 'detalle-producto', params: { id: p.id } })">
          <template #acciones>
            <BaseButton size="sm" block variant="secondary" :disabled="ocupado" @click="quitar(p.id)">
              <Trash2 :size="15" aria-hidden="true" /> Quitar de la lista
            </BaseButton>
          </template>
        </ProductoCard>
      </div>
      <PaginadorCatalogo :pagina="pagina" :tamano="resultado.tamano" :total-paginas="resultado.totalPaginas"
        :total-elementos="resultado.totalElementos" @cambiar="cargar" />
    </template>
  </section>
</template>

<style scoped>
.favoritos { max-width: 1200px; margin: auto; padding: 2rem 1rem; color: var(--texto); }
header, h1, .acciones, .listas, .listas button { display: flex; align-items: center; gap: .65rem; flex-wrap: wrap; }
header { justify-content: space-between; }
h1 { margin: 0; font-size: clamp(1.4rem, 4vw, 2rem); }
svg { vertical-align: middle; }
.listas { margin: 1rem 0; border-bottom: 1px solid var(--borde); padding: .3rem .2rem .7rem; }
.listas button {
  border-radius: var(--cm-radio); background: var(--superficie); color: var(--texto);
  padding: .7rem 1rem; border: 1px solid var(--borde); min-height: 44px; cursor: pointer;
  font: inherit; font-weight: 600; overflow-wrap: anywhere;
}
.listas button[aria-pressed=true] { color: var(--cm-sobre-primario); background: var(--primario); }
.listas span { font-size: .85rem; }
.acciones { margin: .8rem 0; }
form, .vacio { padding: 1.25rem; background: var(--superficie); border: 1px solid var(--borde); border-radius: var(--cm-radio-lg); }
form { max-width: 440px; }
.vacio { text-align: center; padding-block: 3rem; }
.vacio > svg, h1 svg { color: var(--primario); }
.cuadricula { margin-block: 1rem; display: grid; gap: 1rem; grid-template-columns: repeat(auto-fill,minmax(min(100%,250px),1fr)); }
@media (max-width: 767px) {
  .listas { overflow-x: auto; flex-wrap: nowrap; }
  .listas button { flex: none; max-width: 90%; border-radius: 1.5rem; }
}
</style>
