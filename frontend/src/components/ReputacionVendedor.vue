<script setup>
import { computed } from 'vue'

const props = defineProps({ datos: Object, compacta: Boolean })
const formato = new Intl.NumberFormat('es-CO', { minimumFractionDigits: 1, maximumFractionDigits: 1 })
const promedio = computed(() => formato.format(props.datos?.promedio))
const opiniones = computed(() => props.datos?.calificaciones === 1 ? '1 opinión' : `${props.datos?.calificaciones} opiniones`)
</script>

<template>
  <div v-if="datos" class="reputacion" :class="{ compacta }">
    <template v-if="datos.promedio != null">
      <span role="img" :aria-label="`Calificación ${promedio} de 5, ${opiniones}`">
        <strong aria-hidden="true">{{ compacta ? '★' : '★'.repeat(Math.round(datos.promedio)) + '☆'.repeat(5 - Math.round(datos.promedio)) }} {{ promedio }}</strong>
        {{ opiniones }}
      </span>
    </template>
    <span v-else>Vendedor nuevo · sin calificaciones aún</span>
    <span v-if="datos.ventas">· {{ datos.ventas }} {{ datos.ventas === 1 ? 'venta' : 'ventas' }}</span>
  </div>
</template>

<style scoped>
.reputacion {
  display: flex; flex-wrap: wrap; gap: var(--cm-esp-xs);
  color: var(--cm-texto-suave); font-size: var(--cm-body-md);
  margin-block: var(--cm-esp-sm); overflow-wrap: anywhere;
}
strong { color: var(--cm-primario); }
.compacta { font-size: var(--cm-body-sm); }
</style>
