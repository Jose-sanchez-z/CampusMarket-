<script setup>
// S2-T08 · Confirmación antes de retirar una publicación.
// Usa <dialog> nativo: bloquea el fondo, atrapa el foco y se cierra con Esc.
import { ref, watch, onMounted } from 'vue'

const props = defineProps({
  abierto: { type: Boolean, default: false },
  titulo: { type: String, required: true },
  mensaje: { type: String, default: '' },
  textoConfirmar: { type: String, default: 'Confirmar' },
  textoCancelar: { type: String, default: 'Cancelar' },
  ocupado: { type: Boolean, default: false },
  error: { type: String, default: '' },
})
const emit = defineEmits(['confirmar', 'cancelar'])

const dialogo = ref(null)

function sincronizar() {
  const d = dialogo.value
  if (!d) return
  if (props.abierto && !d.open) d.showModal()
  else if (!props.abierto && d.open) d.close()
}
watch(() => props.abierto, sincronizar)
onMounted(sincronizar)

function cancelar() {
  if (!props.ocupado) emit('cancelar')
}
</script>

<template>
  <dialog ref="dialogo" class="dialogo" aria-labelledby="dialogo-titulo" @cancel.prevent="cancelar">
    <h2 id="dialogo-titulo">{{ titulo }}</h2>
    <p v-if="mensaje" class="mensaje">{{ mensaje }}</p>
    <p v-if="error" class="error" role="alert">{{ error }}</p>
    <div class="acciones">
      <button type="button" class="btn" :disabled="ocupado" @click="cancelar">{{ textoCancelar }}</button>
      <button type="button" class="btn peligro" :disabled="ocupado" @click="emit('confirmar')">
        {{ ocupado ? 'Retirando…' : textoConfirmar }}
      </button>
    </div>
  </dialog>
</template>

<style scoped>
.dialogo {
  width: min(92vw, 440px); padding: 28px; border: 0; border-radius: 12px;
  background: #fff; color: #1a1c2b; box-shadow: 0 12px 40px #1a1c2b40;
  font-family: Inter, sans-serif;
}
.dialogo::backdrop { background: #1a1c2b99; }
h2 { margin: 0 0 8px; font-size: 20px; font-weight: 800; }
.mensaje { margin: 0 0 16px; color: #44475a; font-size: 15px; }
.error { margin: 0 0 16px; color: #b3261e; font-size: 14px; font-weight: 500; }
.acciones { display: flex; justify-content: flex-end; gap: 12px; flex-wrap: wrap; }
.btn {
  min-height: 44px; border: 0; border-radius: 6px; padding: 0 22px; background: #e6e8f6; color: #44475a;
  font: 600 15px Inter, sans-serif; cursor: pointer;
}
.btn.peligro { background: #b3261e; color: #fff; }
.btn:disabled { opacity: 0.6; cursor: not-allowed; }
.btn:focus-visible { outline: 2px solid #1d5cff; outline-offset: 2px; }
</style>
