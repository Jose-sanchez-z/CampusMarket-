<!-- S1-T05 · Layout del flujo de autenticación: contenido centrado y pie institucional.
     La tarjeta con el formulario la pone cada pantalla (BaseCard). -->
<template>
  <div class="layout-auth">
    <main class="centro">
      <slot />
    </main>
    <footer class="pie">Autenticación institucional</footer>
  </div>
</template>

<style scoped>
.layout-auth {
  min-height: calc(100vh - var(--cm-alto-nav));
  min-height: calc(100dvh - var(--cm-alto-nav));
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: var(--cm-esp-lg);
  background: var(--cm-fondo);
}
.centro { width: 100%; display: flex; justify-content: center; }
.pie { margin-top: var(--cm-esp-lg); font-size: var(--cm-body-sm); color: var(--cm-texto-suave); }

/* Celular: menos margen y sin pie */
@media (max-width: 767px) {
  .layout-auth { padding: 0; justify-content: flex-start; }
  .centro { flex: 1; }
  .pie { display: none; }
}
</style>
