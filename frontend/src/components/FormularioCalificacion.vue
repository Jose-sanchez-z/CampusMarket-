<script setup>
// S3-T08 · HU-14. Formulario para que el comprador califique su compra, una sola vez.
// Props: miVenta ({ id, fecha, calificada, estrellas, comentario } o null) y estado del producto. Emite `actualizado`.
// Se oculta si el producto no está VENDIDO o no hay miVenta; la API también rechaza (403) a quien no participó.
import { ref, computed, watch } from 'vue'
import { calificarVenta } from '@/services/calificacionApi'
import {
  LIMITE_COMENTARIO,
  estadoFormulario,
  etiquetaEstrellas,
  contadorComentario,
  validarCalificacion,
  resolverErrorCalificacion,
  calificacionPrevia,
} from '@/utils/calificacion'

const props = defineProps({
  miVenta: { type: Object, default: null },
  estado: { type: String, default: '' },
})
const emit = defineEmits(['actualizado'])

const vista = computed(() => estadoFormulario(props))
const previa = computed(() => calificacionPrevia(props.miVenta))

const estrellas = ref(0)
const comentario = ref('')
const enviando = ref(false)
const gracias = ref(false)
const yaLocal = ref(false) // el backend dijo que ya estaba calificada
const bloqueado = ref(false) // 403: no participa en la venta
const errores = ref({ estrellas: '', comentario: '', general: '' })

// Si cambia la venta (otro producto), se limpia el formulario.
watch(() => props.miVenta?.id, () => {
  estrellas.value = 0
  comentario.value = ''
  gracias.value = false
  yaLocal.value = false
  bloqueado.value = false
  errores.value = { estrellas: '', comentario: '', general: '' }
})

const ESTRELLAS = [1, 2, 3, 4, 5]
const restantes = computed(() => LIMITE_COMENTARIO - comentario.value.length)

async function enviar() {
  if (enviando.value || bloqueado.value) return // evita el doble envío
  errores.value = { estrellas: '', comentario: '', general: '' }
  const previa = validarCalificacion({ estrellas: estrellas.value, comentario: comentario.value })
  if (!previa.ok) {
    errores.value = { estrellas: previa.errores.estrellas ?? '', comentario: previa.errores.comentario ?? '', general: '' }
    return
  }
  enviando.value = true
  try {
    await calificarVenta(props.miVenta.id, { estrellas: estrellas.value, comentario: comentario.value })
    gracias.value = true
    emit('actualizado', {})
  } catch (err) {
    const r = resolverErrorCalificacion(err)
    if (r.yaCalificada) {
      yaLocal.value = true
      emit('actualizado', {})
      return
    }
    bloqueado.value = r.bloquear
    errores.value = { estrellas: r.campos.estrellas ?? '', comentario: r.campos.comentario ?? '', general: r.mensaje }
    if (r.refrescar) emit('actualizado', { mensaje: r.mensaje })
  } finally {
    enviando.value = false
  }
}
</script>

<template>
  <section v-if="vista !== 'oculto'" class="calificacion" aria-label="Calificar la compra">
    <p v-if="gracias" class="mensaje ok" role="status">Gracias por tu calificación</p>
    <div v-else-if="vista === 'yaCalifico' || yaLocal" class="mensaje" role="status">
      <p class="mensaje__titulo">Ya calificaste esta compra</p>
      <!-- S4-T04: se muestra lo que el comprador ya dejó (miVenta.estrellas y miVenta.comentario) -->
      <p v-if="previa" class="mensaje__estrellas" :aria-label="etiquetaEstrellas(previa.estrellas)">
        <span v-for="n in ESTRELLAS" :key="n" aria-hidden="true" :class="{ activa: n <= previa.estrellas }">★</span>
      </p>
      <p v-if="previa?.comentario" class="mensaje__comentario">“{{ previa.comentario }}”</p>
    </div>

    <form v-else novalidate @submit.prevent="enviar">
      <h2>Califica tu compra</h2>

      <fieldset class="estrellas" :aria-describedby="errores.estrellas ? 'cal-error-estrellas' : undefined">
        <legend>Tu valoración (obligatoria)</legend>
        <div class="grupo">
          <template v-for="n in ESTRELLAS" :key="n">
            <input :id="`cal-estrella-${n}`" v-model.number="estrellas" type="radio" name="estrellas" :value="n" class="radio" />
            <label :for="`cal-estrella-${n}`" class="estrella" :class="{ activa: n <= estrellas }" :title="etiquetaEstrellas(n)">
              <span aria-hidden="true">★</span>
              <span class="solo-lectores">{{ etiquetaEstrellas(n) }}</span>
            </label>
          </template>
        </div>
        <p v-if="errores.estrellas" id="cal-error-estrellas" class="error" role="alert">{{ errores.estrellas }}</p>
      </fieldset>

      <div class="campo">
        <label for="cal-comentario">Comentario (opcional)</label>
        <textarea
          id="cal-comentario"
          v-model="comentario"
          rows="3"
          :maxlength="LIMITE_COMENTARIO"
          :aria-invalid="errores.comentario ? 'true' : undefined"
          :aria-describedby="errores.comentario ? 'cal-error-comentario cal-contador' : 'cal-contador'"
          placeholder="Cuéntanos cómo fue la compra"
        />
        <p id="cal-contador" class="contador" :class="{ limite: restantes <= 20 }">{{ contadorComentario(comentario) }}</p>
        <p v-if="errores.comentario" id="cal-error-comentario" class="error" role="alert">{{ errores.comentario }}</p>
      </div>

      <p v-if="errores.general" class="error" role="alert">{{ errores.general }}</p>

      <button type="submit" class="btn" :disabled="enviando || bloqueado" :aria-busy="enviando || undefined">
        {{ enviando ? 'Enviando…' : 'Enviar calificación' }}
      </button>
    </form>
  </section>
</template>

<style scoped>
.calificacion { margin-top: 1.25rem; }
h2 { margin: 0 0 0.75rem; font-size: 1.05rem; }
.mensaje { margin: 0; padding: 0.9rem 1rem; border-radius: 10px; background: #f4f4fb; color: var(--cm-texto-suave, #5b5f75); font-size: 0.9rem; font-weight: 500; }
.mensaje.ok { background: #e8f6ee; color: #1b6b3a; }
.mensaje p { margin: 0; }
.mensaje__estrellas { margin-top: 0.35rem !important; font-size: 1.25rem; letter-spacing: 0.1rem; color: #c7c9d9; }
.mensaje__estrellas .activa { color: #f5a623; }
.mensaje__comentario { margin-top: 0.25rem !important; font-style: italic; font-weight: 400; }
fieldset { border: 0; margin: 0 0 1rem; padding: 0; min-width: 0; }
legend { padding: 0; margin-bottom: 0.4rem; font-size: 0.88rem; font-weight: 600; }
.grupo { display: flex; gap: 0.15rem; }
.radio { position: absolute; opacity: 0; width: 1px; height: 1px; }
.estrella { font-size: 2rem; line-height: 1; cursor: pointer; color: #c7c9d9; padding: 0.1rem 0.2rem; border-radius: 6px; }
.estrella.activa { color: #f5a623; }
.radio:focus-visible + .estrella { outline: 2px solid var(--cm-foco, #1d5cff); outline-offset: 2px; }
.solo-lectores { position: absolute; width: 1px; height: 1px; overflow: hidden; clip: rect(0 0 0 0); white-space: nowrap; }
.campo { display: flex; flex-direction: column; gap: 0.3rem; margin-bottom: 0.75rem; }
.campo label { font-size: 0.88rem; font-weight: 600; }
textarea { width: 100%; box-sizing: border-box; padding: 0.6rem 0.75rem; border: 1px solid #c7c9d9; border-radius: 8px; font: inherit; resize: vertical; }
textarea:focus-visible { outline: 2px solid var(--cm-foco, #1d5cff); outline-offset: 1px; }
.contador { margin: 0; align-self: flex-end; font-size: 0.8rem; color: var(--cm-texto-suave, #5b5f75); }
.contador.limite { color: #b3261e; }
.error { margin: 0.35rem 0 0; font-size: 0.85rem; color: #b3261e; }
.btn {
  width: 100%; min-height: 46px; border: 0; border-radius: 8px; background: var(--cm-primario, #1d5cff);
  color: #fff; font: 600 1rem inherit; font-family: inherit; cursor: pointer;
}
.btn:disabled { opacity: 0.6; cursor: not-allowed; }
.btn:focus-visible { outline: 2px solid var(--cm-foco, #1d5cff); outline-offset: 2px; }
</style>
