<script setup>
import { onMounted, ref } from 'vue'
import { X } from '@lucide/vue'
import { BaseButton, BaseSpinner, BaseInput, FormField } from '@/components/ui'
import { cambiarFavorito } from '@/stores/favoritos'
import { listarListas, crearLista } from '@/services/favoritosService'

const props = defineProps({ productoId: { type: Number, required: true } })
defineEmits(['cerrar'])
const dialogo = ref(null)
const listas = ref([])
const nombre = ref('')
const cargando = ref(false)
const ocupado = ref(false)
const error = ref('')
const mensaje = ref('')

async function cargar() {
  cargando.value = true
  error.value = ''
  try {
    listas.value = await listarListas(props.productoId)
  } catch {
    error.value = 'No se pudieron cargar las listas.'
  } finally {
    cargando.value = false
  }
}

async function cambiar(lista, incluir) {
  ocupado.value = true
  mensaje.value = error.value = ''
  lista.contieneProducto = incluir
  try {
    const enOtra = listas.value.some(l => l.id !== lista.id && l.contieneProducto)
    await cambiarFavorito(props.productoId, lista.id, incluir, enOtra)
    lista.cantidad += incluir ? 1 : -1
    mensaje.value = (incluir ? 'Guardado en ' : 'Quitado de ') + lista.nombre
  } catch (e) {
    lista.contieneProducto = !incluir
    error.value = e.datos?.mensaje || 'No se pudo actualizar la lista.'
  } finally {
    ocupado.value = false
  }
}

async function crear() {
  if (!nombre.value.trim() || ocupado.value) return
  ocupado.value = true
  mensaje.value = error.value = ''
  try {
    const lista = await crearLista(nombre.value.trim())
    listas.value.push({ ...lista, contieneProducto: false })
    nombre.value = ''
    await cambiar(listas.value.at(-1), true)
  } catch (e) {
    error.value = e.datos?.mensaje || 'No se pudo crear la lista.'
  } finally {
    ocupado.value = false
  }
}

onMounted(() => {
  dialogo.value.showModal()
  cargar()
})
</script>

<template>
  <dialog ref="dialogo" aria-labelledby="guardar-titulo" @close="$emit('cerrar')">
    <header>
      <h2 id="guardar-titulo">Guardar en listas</h2>
      <button type="button" aria-label="Cerrar" @click="dialogo.close()"><X aria-hidden="true" /></button>
    </header>
    <BaseSpinner v-if="cargando" />
    <template v-else-if="listas.length">
      <label v-for="lista in listas" :key="lista.id">
        <input type="checkbox" :checked="lista.contieneProducto" :disabled="ocupado"
               @change="cambiar(lista, $event.target.checked)" />
        <span>{{ lista.nombre }}</span>
        <small>{{ lista.cantidad }} / 100</small>
      </label>
      <form v-if="listas.length < 10" @submit.prevent="crear">
        <FormField id="nueva-lista" label="Nueva lista">
          <BaseInput v-model="nombre" placeholder="Ej. Para el semestre" maxlength="40" :disabled="ocupado" />
        </FormField>
        <BaseButton type="submit" :disabled="ocupado || !nombre.trim()" block>Crear y guardar</BaseButton>
      </form>
      <p v-else>Ya tienes el máximo de 10 listas.</p>
    </template>
    <BaseButton v-else @click="cargar">Reintentar</BaseButton>
    <div aria-live="polite">{{ mensaje }}</div>
    <p v-if="error" role="alert">{{ error }}</p>
  </dialog>
</template>

<style scoped>
dialog {
  width: min(92vw, 430px); max-height: 85dvh; overflow: auto; padding: 1.4rem;
  border-radius: var(--cm-radio-lg); border: 1px solid var(--borde);
  color: var(--texto); background: var(--superficie); overflow-wrap: anywhere;
}
dialog::backdrop { background: #10143180; }
header, label { display: flex; align-items: center; gap: .75rem; }
header { justify-content: space-between; }
h2 { font-size: 1.25rem; margin: 0; }
header button { background: none; border: 0; color: inherit; width: 44px; height: 44px; cursor: pointer; }
label { border-bottom: 1px solid var(--borde); min-height: 48px; cursor: pointer; }
input { flex: none; accent-color: var(--primario); width: 20px; height: 20px; }
small { margin-left: auto; white-space: nowrap; color: var(--texto-suave); }
form { display: grid; gap: .8rem; margin-top: 1rem; }
[aria-live]:not(:empty) { margin-top: 1rem; }
[role=alert] { color: var(--cm-error); }
</style>
