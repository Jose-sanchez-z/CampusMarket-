<script setup>
import { computed, ref, watch } from 'vue'
import { iniciales } from '@/utils/contactos'
import { urlImagenAbsoluta } from '@/utils/imagen'

const props = defineProps({
  nombre: { type: String, default: '' },
  url: String,
  tamano: { type: Number, default: 40 },
})
const foto = computed(() => urlImagenAbsoluta(props.url))
const fallo = ref(false)
watch(foto, () => { fallo.value = false })
</script>

<template>
  <span class="retrato" :style="{ width: tamano + 'px', height: tamano + 'px', fontSize: tamano * 0.36 + 'px' }">
    <img v-if="foto && !fallo" :src="foto" :alt="`Foto de ${nombre}`" @error="fallo = true" />
    <span v-else role="img" :aria-label="nombre">{{ iniciales(nombre) }}</span>
  </span>
</template>

<style scoped>
.retrato { flex: none; display: inline-grid; place-items: center; border-radius: 50%; overflow: hidden;
  background: var(--cm-primario); color: var(--cm-superficie); font-weight: bold; }
img { width: 100%; height: 100%; min-height: 0; object-fit: cover; }
</style>
