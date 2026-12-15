<script setup>
// S3-T07 · HU-12 / HU-13. Lista de interesados: solo el dueño con el producto DISPONIBLE.
// Los contactos que llegan ya son solo los públicos (CA-05-02); aquí solo se les da formato.
import { ref, computed, watch } from 'vue'
import { listarInteresados } from '@/services/interesesApi'
import { puedeVerLista, formatearFecha } from '@/utils/intereses'
import { formatearContacto, infoTipo } from '@/utils/contactos'
import ConfirmarVentaDialog from './ConfirmarVentaDialog.vue'

const props = defineProps({
  stock: { type: Number, required: true },
  productoId: { type: [Number, String], required: true },
  esPropietario: { type: Boolean, default: false },
  estado: { type: String, default: '' },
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
    items.value = (await listarInteresados(props.productoId)).items
  } catch (err) {
    error.value = err?.datos?.mensaje || err?.message || 'No se pudo cargar la lista de interesados.'
  } finally {
    cargando.value = false
  }
}

watch([visible, () => props.productoId], cargar, { immediate: true })

function textoContacto(c) {
  return `${infoTipo(c.tipo).nombre}: ${formatearContacto(c.tipo, c.valor)}`
}

function alActualizar(info) {
  seleccionado.value = null
  emit('actualizado', info)
  if (!info?.vendido) cargar()
}
</script>

<template>
  <section v-if="visible" class="interesados" aria-label="Interesados en tu producto">
    <h2>Interesados</h2>
    <p v-if="cargando" class="estado" role="status">Cargando…</p>
    <p v-else-if="error" class="estado error" role="alert">{{ error }}</p>
    <p v-else-if="items.length === 0" class="estado">Aún nadie ha mostrado interés</p>
    <ul v-else class="filas">
      <li v-for="it in items" :key="it.interesId" class="fila">
        <div class="datos">
          <strong>{{ it.comprador?.nombre || 'Comprador' }}</strong>
          <small>{{ formatearFecha(it.fecha) }}</small>
          <ul v-if="it.contactos?.length" class="contactos">
            <li v-for="(c, i) in it.contactos" :key="i">{{ textoContacto(c) }}</li>
          </ul>
        </div>
        <span v-if="it.yaCompro">Venta registrada</span>
        <button v-else type="button" class="btn-vender" @click="seleccionado = { id: it.comprador.id, nombre: it.comprador.nombre }">
          Marcar como vendido
        </button>
      </li>
    </ul>

    <ConfirmarVentaDialog
      v-if="seleccionado"
      :producto-id="productoId"
      :comprador="seleccionado"
      :stock="stock"
      @cerrar="seleccionado = null"
      @actualizado="alActualizar"
    />
  </section>
</template>

<style scoped>
.interesados { margin-top: 1.25rem; }
h2 { margin: 0 0 0.5rem; font-size: 1.05rem; }
.estado { margin: 0; padding: 0.9rem 1rem; border-radius: 10px; background: #f4f4fb; color: var(--cm-texto-suave, #5b5f75); font-size: 0.88rem; }
.estado.error { color: #b3261e; }
.filas, .contactos { list-style: none; padding: 0; margin: 0; }
.fila { display: flex; justify-content: space-between; align-items: flex-start; gap: 1rem; padding: 0.75rem 0; border-bottom: 1px solid #e6e8f6; }
.datos { display: flex; flex-direction: column; gap: 0.15rem; min-width: 0; }
.datos small { color: var(--cm-texto-suave, #5b5f75); }
.contactos { margin-top: 0.25rem; font-size: 0.88rem; color: var(--cm-texto-suave, #5b5f75); overflow-wrap: anywhere; }
.btn-vender {
  flex: 0 0 auto; min-height: 40px; padding: 0 1rem; border: 0; border-radius: 8px;
  background: var(--cm-primario, #1d5cff); color: #fff; font: 600 0.88rem inherit; font-family: inherit; cursor: pointer;
}
.btn-vender:focus-visible { outline: 2px solid var(--cm-foco, #1d5cff); outline-offset: 2px; }
@media (max-width: 600px) { .fila { flex-direction: column; } .btn-vender { width: 100%; } }
</style>
