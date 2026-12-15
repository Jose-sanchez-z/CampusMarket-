<script setup>
import { ref, onMounted } from 'vue'
import { BaseAlert, BaseButton } from '@/components/ui'
import { motivos, reportar } from '@/services/reportesService'

const props = defineProps({ productoId: { type: Number, required: true } })
const emit = defineEmits(['cerrar', 'login', 'enviado'])
const dialogo = ref()
const motivo = ref('')
const descripcion = ref('')
const ocupado = ref(false)
const error = ref('')

onMounted(() => dialogo.value.showModal())

async function enviar() {
  if (ocupado.value) return
  if (motivo.value === 'OTRO' && !descripcion.value.trim()) {
    error.value = 'Describe el motivo del reporte.'
    return
  }
  ocupado.value = true
  error.value = ''
  try {
    await reportar(props.productoId, motivo.value, descripcion.value.trim())
    emit('enviado', 'Gracias, revisaremos esta publicación')
    dialogo.value?.close()
  } catch (e) {
    if (e.status === 401) return emit('login')
    if (e.status === 409) {
      emit('enviado', 'Ya reportaste esta publicación')
      dialogo.value?.close()
      return
    }
    error.value = e.status === 429 ? 'Demasiados reportes. Inténtalo más tarde.'
      : e.datos?.mensaje || 'No pudimos enviar el reporte. Inténtalo de nuevo.'
  } finally {
    ocupado.value = false
  }
}
</script>

<template>
  <dialog ref="dialogo" aria-labelledby="reporte-titulo" @close="emit('cerrar')" @cancel="ocupado && $event.preventDefault()">
    <form @submit.prevent="enviar">
      <h2 id="reporte-titulo">Reportar publicación</h2>
      <p>El equipo de moderación revisará tu reporte de forma privada.</p>
      <fieldset :disabled="ocupado">
        <legend>Motivo</legend>
        <label v-for="(texto, clave) in motivos" :key="clave">
          <input v-model="motivo" type="radio" name="motivo" :value="clave" required /> {{ texto }}
        </label>
      </fieldset>
      <label for="reporte-descripcion">Descripción ({{ motivo === 'OTRO' ? 'obligatoria' : 'opcional' }})</label>
      <textarea id="reporte-descripcion" v-model="descripcion" rows="4" maxlength="500"
                :required="motivo === 'OTRO'" :disabled="ocupado" aria-describedby="contador" />
      <small id="contador">{{ descripcion.length }}/500</small>
      <BaseAlert v-if="error" tipo="error">{{ error }}</BaseAlert>
      <div>
        <BaseButton variant="secondary" :disabled="ocupado" @click="dialogo.close()">Cancelar</BaseButton>
        <BaseButton type="submit" :loading="ocupado">Enviar reporte</BaseButton>
      </div>
    </form>
  </dialog>
</template>

<style scoped>
dialog {
  margin: auto; width: min(92%, var(--cm-ancho-tarjeta-sm)); padding: var(--cm-esp-lg);
  border: none; border-radius: var(--cm-radio-tarjeta); color: var(--cm-texto);
}
dialog::backdrop { background: color-mix(in srgb, var(--cm-texto) 50%, transparent); }
form, fieldset { display: grid; gap: var(--cm-esp-sm); min-width: 0; }
fieldset, textarea { border: thin solid var(--cm-borde); border-radius: var(--cm-radio-lg); padding: var(--cm-esp-sm); }
textarea { font: inherit; width: 100%; resize: vertical; }
small { text-align: right; }
form > div:last-child { display: flex; flex-wrap: wrap; gap: var(--cm-esp-sm); justify-content: end; }
</style>
