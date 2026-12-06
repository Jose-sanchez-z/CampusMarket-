<script setup>
// S3-T07 · HU-13. Confirmación de venta (se abre desde ListaInteresados).
// Usa <dialog> nativo, igual que ConfirmarDialogo.vue: bloquea el fondo y se cierra con Esc.
import { ref, onMounted } from 'vue'
import { registrarVenta } from '@/services/interesesApi'
import { resolverErrorVenta, textoConfirmacion } from '@/utils/intereses'

const props = defineProps({
  productoId: { type: [Number, String], required: true },
  comprador: { type: Object, required: true }, // { id, nombre }, tomado de la lista que devuelve el backend
})
const emit = defineEmits(['cerrar', 'actualizado'])

const dialogo = ref(null)
const enviando = ref(false)
const aviso = ref('')

onMounted(() => dialogo.value?.showModal())

function cerrar() {
  if (!enviando.value) emit('cerrar')
}

async function confirmar() {
  if (enviando.value) return // evita la doble petición por doble clic
  enviando.value = true
  aviso.value = ''
  try {
    await registrarVenta(props.productoId, props.comprador.id)
    emit('actualizado', { vendido: true, mensaje: 'Venta registrada. El producto quedó como vendido.' })
  } catch (err) {
    const r = resolverErrorVenta(err)
    if (r.refrescar) emit('actualizado', { vendido: r.vendido, mensaje: r.aviso }) // la vista avisa y se refresca (CA-13-02)
    else aviso.value = r.aviso
  } finally {
    enviando.value = false
  }
}
</script>

<template>
  <dialog ref="dialogo" class="dialogo" aria-labelledby="cv-titulo" @cancel.prevent="cerrar">
    <h2 id="cv-titulo">Confirmar venta</h2>
    <p class="mensaje">{{ textoConfirmacion(comprador.nombre) }}</p>
    <p v-if="aviso" class="error" role="alert">{{ aviso }}</p>
    <div class="acciones">
      <button type="button" class="btn" :disabled="enviando" @click="cerrar">Cancelar</button>
      <button type="button" class="btn primario" :disabled="enviando" :aria-busy="enviando || undefined" @click="confirmar">
        {{ enviando ? 'Confirmando…' : 'Confirmar venta' }}
      </button>
    </div>
  </dialog>
</template>

<style scoped>
.dialogo {
  width: min(92vw, 440px); padding: 28px; border: 0; border-radius: 12px;
  background: #fff; color: #1a1c2b; box-shadow: 0 12px 40px #1a1c2b40; font-family: Inter, sans-serif;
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
.btn.primario { background: #1d5cff; color: #fff; }
.btn:disabled { opacity: 0.6; cursor: not-allowed; }
.btn:focus-visible { outline: 2px solid #1d5cff; outline-offset: 2px; }
</style>
