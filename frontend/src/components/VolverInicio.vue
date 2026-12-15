<script setup>
import { ArrowLeft } from '@lucide/vue'
</script>

<template>
  <RouterLink :to="{ name: 'bienvenida' }" class="volver-inicio" aria-label="Volver">
    <ArrowLeft :size="20" aria-hidden="true" />
    <span>Volver</span>
  </RouterLink>
</template>

<style scoped>
.volver-inicio {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: .4rem;
  min-width: 44px;
  min-height: 44px;
  padding: 0 .8rem;
  border-radius: 10px;
  background: #e8e8fb;
  color: #1b1b3a;
  text-decoration: none;
  font-weight: 600;
}
.volver-inicio:hover { background: #dcdcf0; }
.volver-inicio:focus-visible { outline: 3px solid var(--cm-primario); outline-offset: 3px; }
@media (max-width: 767px) {
  .volver-inicio { padding: 0; }
  .volver-inicio span { display: none; }
}
</style>
