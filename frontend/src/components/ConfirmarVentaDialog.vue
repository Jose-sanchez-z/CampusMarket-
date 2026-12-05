<script setup>
// S3-T07 · HU-13. Se abre desde ListaInteresados.
import { ref } from 'vue'
import { registrarVenta } from '../services/interesesApi.js'
import { resolverErrorVenta, textoConfirmacion } from '../utils/intereses.js'

const props = defineProps({
  productoId: { type: [Number, String], required: true },
  comprador: { type: Object, required: true } // { id, nombre } tomado de la lista del backend
})
const emit = defineEmits(['cerrar', 'actualizado'])

const enviando = ref(false)
const aviso = ref('')

async function confirmar() {
  if (enviando.value) return // evita la segunda venta por doble clic
  enviando.value = true
  aviso.value = ''
  try {
    await registrarVenta(props.productoId, props.comprador.id)
    emit('actualizado') // 201: el padre cierra y el detalle muestra "Vendido"
  } catch (err) {
    const r = resolverErrorVenta(err)
    aviso.value = r.aviso
    if (r.refrescar) emit('actualizado')
  } finally {
    enviando.value = false
  }
}
</script>

<template>
  <div class="overlay" @click.self="!enviando && emit('cerrar')">
    <div class="dialogo" role="dialog" aria-modal="true" aria-labelledby="cv-texto">
      <p id="cv-texto">{{ textoConfirmacion(comprador.nombre) }}</p>
      <p v-if="aviso" class="error" role="alert">{{ aviso }}</p>
      <div class="acciones">
        <button type="button" :disabled="enviando" @click="emit('cerrar')">Cancelar</button>
        <button type="button" :disabled="enviando" @click="confirmar">
          {{ enviando ? 'Confirmando…' : 'Confirmar venta' }}
        </button>
      </div>
    </div>
  </div>
</template>

<style scoped>
.overlay { position: fixed; inset: 0; background: rgba(0,0,0,.45); display: grid; place-items: center; z-index: 50; }
.dialogo { background: #fff; color: #111; padding: 1.5rem; border-radius: 8px; width: min(420px, 92vw); }
.error { color: #b91c1c; }
.acciones { display: flex; justify-content: flex-end; gap: .5rem; margin-top: 1rem; }
button:disabled { opacity: .6; cursor: not-allowed; }
</style>
