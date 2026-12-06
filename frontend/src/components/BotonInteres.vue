<script setup>
// S3-T07 · HU-12. Botón "Me interesa".
// No decide quién es el vendedor: usa esPropietario y yaMostreInteres del detalle (GET /productos/{id}).
// Emite `actualizado` (con { mensaje? }) cuando la vista debe volver a pedir el detalle.
import { ref, computed, watch } from 'vue'
import { mostrarInteres } from '@/services/interesesApi'
import { puedeVerBotonInteres, resolverErrorInteres } from '@/utils/intereses'

const props = defineProps({
  productoId: { type: [Number, String], required: true },
  esPropietario: { type: Boolean, default: false },
  yaMostreInteres: { type: Boolean, default: false },
  estado: { type: String, default: '' },
})
const emit = defineEmits(['actualizado'])

const enviando = ref(false)
const registrado = ref(props.yaMostreInteres)
const aviso = ref('')

watch(() => props.yaMostreInteres, (v) => { registrado.value = v })

const visible = computed(() => puedeVerBotonInteres(props))

async function onClick() {
  if (enviando.value || registrado.value) return // evita el doble clic
  enviando.value = true
  aviso.value = ''
  try {
    await mostrarInteres(props.productoId)
    registrado.value = true
    emit('actualizado', { mensaje: 'Registramos tu interés en este producto.' })
  } catch (err) {
    const r = resolverErrorInteres(err)
    if (r.registrado) registrado.value = true
    if (r.refrescar) emit('actualizado', { mensaje: r.aviso })
    else aviso.value = r.aviso
  } finally {
    enviando.value = false
  }
}
</script>

<template>
  <div v-if="visible" class="boton-interes">
    <button type="button" class="btn-interes" :disabled="registrado || enviando" :aria-busy="enviando || undefined" @click="onClick">
      <span aria-hidden="true">★</span>
      {{ registrado ? 'Ya mostraste interés' : enviando ? 'Enviando…' : 'Estoy interesado' }}
    </button>
    <p v-if="aviso" class="aviso" role="alert">{{ aviso }}</p>
  </div>
</template>

<style scoped>
.boton-interes { margin-bottom: 0.5rem; }
.btn-interes {
  display: inline-flex; align-items: center; justify-content: center; width: 100%; min-height: 48px;
  padding: 0 1.25rem; border: 0; border-radius: 8px; font: inherit; font-weight: 600; gap: 0.5rem;
  background: var(--cm-primario, #0050d4); color: var(--cm-sobre-primario, white); cursor: pointer;
}
.btn-interes:hover:not(:disabled) { background: var(--cm-primario-hover, #0043b3); }
.btn-interes:disabled { background: var(--cm-superficie-alta, #e6e8f6); color: var(--cm-texto-suave, #5b5f75); cursor: not-allowed; }
.btn-interes:focus-visible { outline: 2px solid var(--cm-foco, #1d5cff); outline-offset: 2px; }
.aviso { margin: 0.5rem 0 0; font-size: 0.88rem; color: #b3261e; }
</style>
