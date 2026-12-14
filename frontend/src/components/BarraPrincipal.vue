<script setup>
import { onMounted, onUnmounted, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { CodeXml, Menu, Plus, X } from '@lucide/vue'
import logo from '@/assets/img/logo-claro.png'

const secciones = [
  { hash: '#como-funciona', texto: '¿Cómo funciona?' },
  { hash: '#quienes-somos', texto: '¿Quiénes somos?' },
  { hash: '#comercio-seguro', texto: 'Comercio seguro' },
]

const route = useRoute()
const router = useRouter()
const destinoVenta = { name: 'login', query: { redirect: router.resolve({ name: 'nuevo-producto' }).path } }
const barra = ref(null)
const hamburguesa = ref(null)
const abierto = ref(false)

function cerrar() {
  abierto.value = false
}

function escapar() {
  if (!abierto.value) return
  cerrar()
  hamburguesa.value.focus()
}

function cerrarFuera(evento) {
  if (!barra.value.contains(evento.target)) cerrar()
}

onMounted(() => {
  document.addEventListener('pointerdown', cerrarFuera)
  document.addEventListener('focusin', cerrarFuera)
})
onUnmounted(() => {
  document.removeEventListener('pointerdown', cerrarFuera)
  document.removeEventListener('focusin', cerrarFuera)
})
watch(() => route.fullPath, cerrar)
</script>

<template>
  <header ref="barra" class="cabecera-inicio" @keydown.esc="escapar">
    <nav class="barra" aria-label="Principal">
      <RouterLink to="/" class="marca" :aria-current-value="route.hash ? 'false' : 'page'" @click="cerrar">
        <img :src="logo" alt="" width="42" height="42" />
        CampusMarket
      </RouterLink>
      <button ref="hamburguesa" type="button" class="hamburguesa" aria-label="Menú"
        aria-controls="enlaces-principales" :aria-expanded="abierto" @click="abierto = !abierto">
        <X v-if="abierto" /><Menu v-else />
      </button>

      <div id="enlaces-principales" class="enlaces" :class="{ desplegado: abierto }">
        <RouterLink :to="{ name: 'catalogo' }" @click="cerrar">Explorar</RouterLink>
        <RouterLink v-for="seccion in secciones" :key="seccion.hash"
          :to="{ name: 'bienvenida', hash: seccion.hash }"
          :aria-current-value="route.hash === seccion.hash ? 'location' : 'false'" @click="cerrar">
          {{ seccion.texto }}
        </RouterLink>
        <RouterLink :to="{ name: 'desarrolladores' }" class="equipo" @click="cerrar">
          <CodeXml :size="18" /> Desarrolladores
        </RouterLink>

        <RouterLink class="vender" :to="destinoVenta" @click="cerrar">
          <Plus :size="18" /> Vender
        </RouterLink>
        <div class="acceso">
          <RouterLink :to="{ name: 'registro' }" @click="cerrar">Crear cuenta</RouterLink>
          <RouterLink class="ingresar" :to="{ name: 'login' }" @click="cerrar">Iniciar sesión</RouterLink>
        </div>
      </div>
    </nav>
  </header>
</template>

<style scoped>
.cabecera-inicio {
  position: sticky;
  top: 0;
  z-index: 20;
  background: var(--cm-superficie);
  border-bottom: 1px solid var(--cm-linea);
  box-shadow: 0 2px 8px rgb(15 23 42 / 3%);
}
.barra, .enlaces, .acceso, a, button {
  display: flex;
  align-items: center;
}
.barra {
  max-width: 1280px;
  margin: auto;
  padding-inline: 2rem;
  min-height: calc(var(--cm-alto-nav) - 1px);
  gap: 1.5rem;
}
.enlaces { flex: 1; gap: 0.3rem; }
a, button {
  min-height: 42px;
  gap: 0.4rem;
  border: 0;
  padding: 0 0.45rem;
  border-radius: var(--cm-radio-boton);
  background: transparent;
  color: var(--cm-pizarra);
  font: inherit;
  font-weight: 600;
  white-space: nowrap;
  cursor: pointer;
  transition: color 0.2s ease, background 0.2s ease;
}
a:hover, button:hover, a[aria-current="page"]:not(.marca), a[aria-current="location"] {
  background: var(--cm-azul-claro);
  color: var(--cm-azul-fuerte);
  text-decoration: none;
}
.marca, .marca:hover {
  padding: 0;
  gap: 0.55rem;
  color: var(--cm-tinta);
  background: none;
  font-size: 1.2rem;
  font-weight: 700;
  letter-spacing: -0.04em;
}
.equipo { color: var(--cm-azul-fuerte); }
.vender {
  margin-left: auto;
  border: 1px solid var(--cm-azul-borde);
  background: var(--cm-azul-claro);
  color: var(--cm-azul-fuerte);
  padding-inline: 1rem;
}
.vender:hover { background: #dbeafe; }
.acceso { gap: 0.45rem; }
.acceso .ingresar { color: white; background: var(--cm-azul); padding-inline: 1rem; }
.acceso .ingresar:hover { background: var(--cm-azul-fuerte); }
.hamburguesa { display: none; }

@media (max-width: 79.99rem) {
  .barra { gap: 1rem; padding-inline: 1rem; }
  .enlaces, .acceso { gap: 0.2rem; }
}
@media (min-width: 72.01rem) and (max-width: 79.99rem) {
  .barra { font-size: 0.8125rem; }
  .marca { font-size: 1.1rem; }
  a { padding-inline: 0.35rem; }
}
@media (max-width: 72rem) {
  .barra { justify-content: space-between; }
  .marca { font-size: 1.1rem; }
  .marca img { width: 36px; height: 36px; }
  .hamburguesa { display: flex; color: var(--cm-tinta); }
  .enlaces {
    display: none;
    position: absolute;
    inset: 100% 0 auto;
    padding: 0.65rem 1rem 1rem;
    max-height: calc(100dvh - var(--cm-alto-nav));
    overflow-y: auto;
    background: var(--cm-superficie);
    border-block: 1px solid var(--cm-linea);
    box-shadow: var(--cm-sombra);
  }
  .enlaces.desplegado { display: grid; }
  .vender { margin: 0.35rem 0; justify-content: center; }
  .acceso { gap: 0.6rem; }
  .acceso a { flex: 1; justify-content: center; padding-inline: 0.25rem; }
}
</style>
