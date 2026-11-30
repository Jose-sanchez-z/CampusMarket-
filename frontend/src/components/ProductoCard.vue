<script setup>
// Tarjeta de producto, según HU-07_Catalogo.png.
import { computed } from 'vue'

const props = defineProps({ producto: { type: Object, required: true } })
defineEmits(['contactar'])

const CATEGORIAS = {
  libros: { nombre: 'Libros y Apuntes', calida: false },
  tecnologia: { nombre: 'Tecnología', calida: false },
  accesorios: { nombre: 'Accesorios', calida: true },
  snacks: { nombre: 'Snacks', calida: true },
  salud: { nombre: 'Implementos de Salud', calida: false },
}

const categoria = computed(
  () => CATEGORIAS[props.producto.categoria] ?? { nombre: props.producto.categoria, calida: false }
)
const precio = computed(
  () =>
    '$' +
    new Intl.NumberFormat('es-CO', { maximumFractionDigits: 0, useGrouping: 'always' }).format(props.producto.precio) +
    ' COP'
)
</script>

<template>
  <article class="tarjeta">
    <div class="foto">
      <img v-if="producto.imagen" :src="producto.imagen" :alt="producto.titulo" loading="lazy" />
      <span class="etiqueta" :class="{ calida: categoria.calida }">{{ categoria.nombre }}</span>
    </div>

    <div class="cuerpo">
      <h3>{{ producto.titulo }}</h3>
      <p v-if="producto.descripcion" class="detalle">{{ producto.descripcion }}</p>
      <p class="precio">{{ precio }}</p>
      <!-- El contacto con el vendedor se construye en el Sprint 3 -->
      <button type="button" class="contactar" @click="$emit('contactar', producto)">
        <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
          <path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z" /><path d="M13 8H7" /><path d="M17 12H7" />
        </svg>
        Contactar vendedor
      </button>
    </div>
  </article>
</template>

<style scoped>
.tarjeta {
  display: flex; flex-direction: column; overflow: hidden;
  background: var(--superficie); border: 1px solid var(--borde); border-radius: 12px;
}
.foto { position: relative; height: 192px; background: var(--suave); }
.foto img { width: 100%; height: 100%; object-fit: cover; }
.etiqueta {
  position: absolute; top: 12px; left: 12px; padding: 0.2rem 0.65rem; border-radius: 999px;
  background: #e0e4ff; color: #0050cf; font-size: 0.72rem; font-weight: 600;
}
.etiqueta.calida { background: #ffe1d4; color: #a34a1e; }
.cuerpo { flex: 1; display: flex; flex-direction: column; gap: 0.35rem; padding: 1rem; }
h3 { margin: 0; font-size: 1.1rem; line-height: 1.3; }
.detalle { margin: 0; font-size: 0.8rem; color: var(--texto-suave); }
.precio { margin: auto 0 0.5rem; padding-top: 0.75rem; font-size: 1.3rem; font-weight: 700; color: var(--primario); }
.contactar {
  min-height: 44px; display: inline-flex; align-items: center; justify-content: center; gap: 0.5rem;
  border: 0; border-radius: 8px; background: #2563eb; color: #fff; font: inherit; font-weight: 600; cursor: pointer;
}
</style>