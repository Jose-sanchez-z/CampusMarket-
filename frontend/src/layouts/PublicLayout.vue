<script setup>
import { useAuth } from '@/stores/auth'
import logo from '@/assets/img/logo-claro.png'

const { estaAutenticado } = useAuth()
</script>

<template>
  <div class="layout-publico" :class="{ informativa: $route.meta.informativa }">
    <main class="contenido">
      <slot />
    </main>

    <footer v-if="estaAutenticado" class="pie">
      <div class="pie-marca">
        <img :src="logo" alt="" width="40" height="40" />
        <strong>CampusMarket</strong>
        <span>· Plataforma de compraventa estudiantil (@gmail.com)</span>
      </div>
      <p>© 2026 CampusMarket. Todos los derechos reservados.</p>
    </footer>
  </div>
</template>

<style scoped>
.layout-publico {
  /* Si el proyecto ya define el color (--cm-...), se usa ese; si no, el valor del mockup */
  --primario: var(--cm-primario, #0050cf);
  --vivo: #2563eb;
  --superficie: var(--cm-superficie, #ffffff);
  --suave: var(--cm-secundario-fondo, #e8e8fb);
  --borde: var(--cm-borde, #dcdcf0);
  --texto: var(--cm-texto, #1b1b3a);
  --texto-suave: var(--cm-texto-suave, #5b5b7a);
  min-height: calc(100vh - var(--cm-alto-nav));
  display: flex;
  flex-direction: column;
  background: var(--cm-fondo, #f8f7ff);
  color: var(--texto);
}

.informativa { background: var(--cm-portada); color: var(--cm-tinta); }
.contenido { flex: 1; width: 100%; max-width: 1280px; margin: 0 auto; padding: 2rem; min-width: 0; }

/* Pie de página */
.pie { display: flex; justify-content: space-between; align-items: center; gap: 1rem; flex-wrap: wrap; padding: 2rem; background: #f1f1fb; }
.pie-marca { display: flex; align-items: center; flex-wrap: wrap; gap: 0.6rem; max-width: 100%; }
.pie-marca span { font-size: 0.8rem; color: var(--texto-suave); }
.pie p { margin: 0; font-size: 0.8rem; color: var(--texto-suave); }

@media (max-width: 1080px) {
  .contenido { padding: 1.5rem 1rem; }
  .pie { padding: 1.5rem 1rem; flex-direction: column; align-items: flex-start; }
}
</style>
