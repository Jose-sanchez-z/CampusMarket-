<script setup>
// S3-T07 · HU-12. No decide quién es el vendedor: usa esPropietario / yaMostreInteres del detalle.
import { ref, computed, watch } from 'vue'
import { mostrarInteres } from '../services/interesesApi.js'
import { puedeVerBotonInteres, resolverErrorInteres } from '../utils/intereses.js'

const props = defineProps({
  productoId: { type: [Number, String], required: true },
  esPropietario: { type: Boolean, default: false },
  yaMostreInteres: { type: Boolean, default: false },
  estado: { type: String, default: '' }
})
const emit = defineEmits(['actualizado'])

const enviando = ref(false)
const registrado = ref(props.yaMostreInteres)
const aviso = ref('')

watch(() => props.yaMostreInteres, (v) => { registrado.value = v })

const visible = computed(() => puedeVerBotonInteres(props))

async function onClick() {
  if (enviando.value || registrado.value) return // evita doble clic
  enviando.value = true
  aviso.value = ''
  try {
    await mostrarInteres(props.productoId)
    registrado.value = true
    emit('actualizado')
  } catch (err) {
    const r = resolverErrorInteres(err)
    if (r.registrado) registrado.value = true
    aviso.value = r.aviso
    if (r.refrescar) emit('actualizado')
  } finally {
    enviando.value = false
  }
}
</script>

<template>
  <div v-if="visible" class="boton-interes">
    <button type="button" class="btn-interes" :disabled="registrado || enviando" @click="onClick">
      {{ registrado ? 'Ya mostraste interés' : enviando ? 'Enviando…' : 'Me interesa' }}
    </button>
    <p v-if="aviso" class="aviso" role="alert">{{ aviso }}</p>
  </div>
</template>

<style scoped>
.aviso { margin-top: .5rem; font-size: .9rem; color: #b45309; }
.btn-interes:disabled { opacity: .6; cursor: not-allowed; }
</style>
