<script setup>
// S3-T07 · HU-12/HU-13. Solo el dueño con el producto DISPONIBLE.
import { ref, computed, watch } from 'vue'
import { listarInteresados } from '../services/interesesApi.js'
import { puedeVerLista, formatearFecha, etiquetaContacto } from '../utils/intereses.js'
import ConfirmarVentaDialog from './ConfirmarVentaDialog.vue'

const props = defineProps({
  productoId: { type: [Number, String], required: true },
  esPropietario: { type: Boolean, default: false },
  estado: { type: String, default: '' }
})
const emit = defineEmits(['actualizado'])

const visible = computed(() => puedeVerLista(props))
const items = ref([])
const cargando = ref(false)
const error = ref('')
const seleccionado = ref(null) // { id, nombre }

async function cargar() {
  if (!visible.value) return
  cargando.value = true
  error.value = ''
  try {
    const datos = await listarInteresados(props.productoId)
    items.value = datos?.items ?? []
  } catch (err) {
    error.value = err?.message || 'No se pudo cargar la lista de interesados.'
  } finally {
    cargando.value = false
  }
}

watch([visible, () => props.productoId], cargar, { immediate: true })

function onActualizado() {
  seleccionado.value = null
  emit('actualizado')
  cargar()
}
</script>

<template>
  <section v-if="visible" class="lista-interesados">
    <h3>Interesados</h3>
    <p v-if="cargando">Cargando…</p>
    <p v-else-if="error" class="error" role="alert">{{ error }}</p>
    <p v-else-if="items.length === 0">Aún nadie ha mostrado interés</p>
    <ul v-else class="filas">
      <li v-for="it in items" :key="it.interesId" class="fila">
        <div>
          <strong>{{ it.comprador.nombre }}</strong>
          <small> · {{ formatearFecha(it.fecha) }}</small>
          <ul v-if="it.contactos?.length" class="contactos">
            <li v-for="(c, i) in it.contactos" :key="i">{{ etiquetaContacto(c) }}</li>
          </ul>
        </div>
        <button type="button" @click="seleccionado = { id: it.comprador.id, nombre: it.comprador.nombre }">
          Marcar como vendido
        </button>
      </li>
    </ul>

    <ConfirmarVentaDialog
      v-if="seleccionado"
      :producto-id="productoId"
      :comprador="seleccionado"
      @cerrar="seleccionado = null"
      @actualizado="onActualizado"
    />
  </section>
</template>

<style scoped>
.filas, .contactos { list-style: none; padding: 0; margin: 0; }
.fila { display: flex; justify-content: space-between; align-items: flex-start; gap: 1rem; padding: .6rem 0; border-bottom: 1px solid #e5e7eb; }
.contactos { margin-top: .25rem; font-size: .9rem; }
.error { color: #b91c1c; }
</style>
