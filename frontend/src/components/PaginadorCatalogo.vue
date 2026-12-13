<script setup>
// Paginador del catálogo (S3-T05 / S3-T06), según los mockups. "pagina" empieza en 1.
import { computed } from 'vue'

const props = defineProps({
  pagina: { type: Number, required: true },
  totalPaginas: { type: Number, required: true },
  totalElementos: { type: Number, required: true },
  tamano: { type: Number, required: true },
})
defineEmits(['cambiar'])

// Todas las páginas si son pocas; si no, una ventana de 5 alrededor de la actual.
// "lejana" marca las que en celular se ocultan: solo se ven la actual y sus vecinas.
const numeros = computed(() => {
  const total = props.totalPaginas
  const lista =
    total <= 7
      ? Array.from({ length: total }, (_, i) => i + 1)
      : Array.from({ length: 5 }, (_, i) => Math.min(Math.max(props.pagina - 2, 1), total - 4) + i)
  return lista.map((n) => ({ n, lejana: Math.abs(n - props.pagina) > 1 }))
})
</script>

<template>
  <nav class="paginador" aria-label="Paginación del catálogo">
    <p class="resumen">
      Página <strong>{{ pagina }}</strong> de <strong>{{ totalPaginas }}</strong> páginas registradas
      <span class="sep"></span>
      Total: {{ totalElementos }} artículos ({{ tamano }} por página)
    </p>
    <div class="botones">
      <button type="button" class="nav" :disabled="pagina <= 1" @click="$emit('cambiar', pagina - 1)">‹ Anterior</button>
      <button
        v-for="item in numeros"
        :key="item.n"
        type="button"
        class="numero"
        :class="{ activo: item.n === pagina, lejana: item.lejana }"
        :aria-current="item.n === pagina ? 'page' : undefined"
        @click="$emit('cambiar', item.n)"
      >
        {{ item.n }}
      </button>
      <button type="button" class="nav" :disabled="pagina >= totalPaginas" @click="$emit('cambiar', pagina + 1)">Siguiente ›</button>
    </div>
  </nav>
</template>

<style scoped>
.paginador {
  display: flex; justify-content: space-between; align-items: center; gap: 1rem; flex-wrap: wrap; max-width: 100%;
  margin-top: 1.5rem; padding: 1rem 1.25rem; background: var(--superficie); border: 1px solid var(--borde); border-radius: 12px;
}
.resumen { margin: 0; font-size: 0.85rem; color: var(--texto-suave); overflow-wrap: anywhere; }
.resumen strong { color: var(--texto); }
.sep { display: inline-block; width: 1px; height: 14px; margin: 0 0.6rem; vertical-align: middle; background: var(--borde); }
.botones { display: flex; flex-wrap: wrap; align-items: center; gap: 0.4rem; max-width: 100%; }
.numero, .nav {
  min-height: 36px; border: 0; border-radius: 8px; background: var(--suave); color: var(--texto);
  font: inherit; font-size: 0.85rem; font-weight: 600; cursor: pointer;
}
.numero { min-width: 36px; }
.nav { padding: 0 0.9rem; }
.numero.activo { background: var(--primario); color: #fff; }
.nav:disabled { opacity: 0.5; cursor: not-allowed; }

/* Celular: sin texto de resumen, botones compactos y solo la página actual y sus vecinas */
@media (max-width: 600px) {
  .paginador { justify-content: center; padding: 0; background: transparent; border: 0; }
  .resumen, .lejana { display: none; }
  .botones { justify-content: center; gap: 0.3rem; }
  .numero, .nav { background: #fff; border: 1px solid var(--borde); min-height: 44px; }
  .numero { min-width: 40px; }
  .nav { padding: 0 0.5rem; font-size: 0.8rem; }
  .numero.activo { background: var(--primario); border-color: var(--primario); }
}
</style>