<script setup>
import { computed } from 'vue'
import { Heart } from '@lucide/vue'
import { avisar, cambiarFavorito, guardados, pendientes, productoEnDialogo, cargandoIds } from '@/stores/favoritos'

const props = defineProps({ productoId: { type: Number, required: true }, conTexto: Boolean })
const activo = computed(() => guardados.value.has(props.productoId))

async function pulsar() {
  if (activo.value) {
    productoEnDialogo.value = props.productoId
    return
  }
  try {
    await cambiarFavorito(props.productoId, undefined, true)
    avisar('Guardado en Favoritos')
  } catch (e) {
    avisar(e.datos?.mensaje || 'No se pudo guardar la publicación. Inténtalo de nuevo.')
  }
}
</script>

<template>
  <button type="button" class="favorito" :class="{ amplio: conTexto }" :aria-pressed="activo"
    :aria-label="activo ? 'Guardado en favoritos, administrar listas' : 'Guardar en favoritos'"
    :disabled="cargandoIds || pendientes.has(productoId)" @click.stop="pulsar">
    <Heart :size="21" :fill="activo ? 'currentColor' : 'none'" aria-hidden="true" />
    <span v-if="conTexto">{{ activo ? 'Guardado · Cambiar listas' : 'Guardar en favoritos' }}</span>
  </button>
</template>

<style scoped>
.favorito {
  display: inline-flex; align-items: center; justify-content: center; gap: .5rem;
  background: var(--superficie); color: var(--texto); border: 1px solid var(--borde);
  width: 44px; min-height: 44px; border-radius: 50%; cursor: pointer;
  font: inherit; font-weight: 600; box-shadow: 0 2px 8px #1b1b3a1a;
}
.favorito[aria-pressed=true] { color: var(--cm-error); }
.favorito:hover { border-color: currentColor; }
.favorito:focus-visible { outline: 3px solid var(--primario); outline-offset: 2px; }
.favorito.amplio { width: 100%; border-radius: var(--cm-radio); padding: .5rem; }
</style>
