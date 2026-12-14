<script setup>
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import {
  ChevronDown, CodeXml, LayoutGrid, LogOut, Menu, Plus, ShieldCheck, Store, UserRound, X,
} from '@lucide/vue'
import { useAuth } from '@/stores/auth'
import logo from '@/assets/img/logo-claro.png'

const secciones = [
  { hash: '#como-funciona', texto: '¿Cómo funciona?' },
  { hash: '#quienes-somos', texto: '¿Quiénes somos?' },
  { hash: '#comercio-seguro', texto: 'Comercio seguro' },
]

const route = useRoute()
const router = useRouter()
const { usuario, estaAutenticado, esAdmin, cerrarSesion } = useAuth()
const publicar = { name: 'nuevo-producto' }
const destinoVenta = computed(() => estaAutenticado.value
  ? publicar
  : { name: 'login', query: { redirect: router.resolve(publicar).path } }
)
const barra = ref(null)
const hamburguesa = ref(null)
const cuenta = ref(null)
const abierto = ref(null)

function cerrar() {
  abierto.value = null
}

function alternar(nombre) {
  abierto.value = abierto.value === nombre ? null : nombre
}

function escapar() {
  if (!abierto.value) return
  const boton = abierto.value === 'cuenta' ? cuenta : hamburguesa
  cerrar()
  boton.value.focus()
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

async function salir() {
  cerrar()
  await cerrarSesion()
  router.push({ name: 'login' })
}
</script>

<template>
  <header ref="barra" class="cabecera" :class="{ fija: route.meta.informativa }" @keydown.esc="escapar">
    <nav class="barra" aria-label="Principal">
      <RouterLink to="/" class="marca" :aria-current-value="route.hash ? 'false' : 'page'" @click="cerrar">
        <img :src="logo" alt="" width="42" height="42" />
        CampusMarket
      </RouterLink>
      <button ref="hamburguesa" type="button" class="hamburguesa" aria-label="Menú"
        aria-controls="enlaces-principales" :aria-expanded="abierto === 'movil'" @click="alternar('movil')">
        <X v-if="abierto === 'movil'" /><Menu v-else />
      </button>

      <div id="enlaces-principales" class="enlaces" :class="{ desplegado: abierto === 'movil' }">
        <RouterLink :to="{ name: 'catalogo' }" @click="cerrar">Explorar</RouterLink>
        <RouterLink v-for="seccion in secciones" :key="seccion.hash"
          :to="{ name: 'bienvenida', hash: seccion.hash }"
          :aria-current-value="route.hash === seccion.hash ? 'location' : 'false'" @click="cerrar">
          {{ seccion.texto }}
        </RouterLink>
        <RouterLink :to="{ name: 'desarrolladores' }" class="equipo" @click="cerrar">
          <CodeXml :size="18" /> Desarrolladores
        </RouterLink>

        <RouterLink class="vender" :to="destinoVenta" :aria-current-value="estaAutenticado ? 'page' : 'false'" @click="cerrar">
          <Plus :size="18" /> Vender
        </RouterLink>
        <div v-if="!estaAutenticado" class="acceso">
          <RouterLink :to="{ name: 'registro' }" @click="cerrar">Crear cuenta</RouterLink>
          <RouterLink class="ingresar" :to="{ name: 'login' }" @click="cerrar">Iniciar sesión</RouterLink>
        </div>
        <div v-else class="usuario">
          <RouterLink class="perfil" :to="{ name: 'perfil' }" aria-label="Mi Perfil" @click="cerrar">
            <UserRound :size="18" />
            <span>Mi Perfil</span>
          </RouterLink>
          <button ref="cuenta" type="button" class="cuenta" aria-label="Cuenta"
            aria-controls="menu-cuenta" :aria-expanded="abierto === 'cuenta'" @click="alternar('cuenta')">
            <ChevronDown :size="18" />
          </button>
          <div id="menu-cuenta" class="opciones" :class="{ desplegado: abierto === 'cuenta' }">
            <div class="identidad">
              <strong>{{ usuario.nombre }}</strong>
              {{ usuario.correo }}
            </div>
            <RouterLink :to="{ name: 'categorias' }" @click="cerrar"><LayoutGrid />Categorías</RouterLink>
            <RouterLink :to="{ name: 'panel-vendedor' }" @click="cerrar"><Store />Panel Vendedor</RouterLink>
            <RouterLink v-if="esAdmin" :to="{ name: 'admin-productos' }" @click="cerrar">
              <ShieldCheck />Moderación
            </RouterLink>
            <button type="button" @click="salir"><LogOut />Cerrar sesión</button>
          </div>
        </div>
      </div>
    </nav>
  </header>
</template>

<style scoped>
.cabecera {
  position: relative;
  z-index: 20;
  background: var(--cm-superficie);
  border-bottom: 1px solid var(--cm-linea);
  box-shadow: 0 2px 8px rgb(15 23 42 / 3%);
}
.fija { position: sticky; top: 0; }
.barra, .enlaces, .acceso, .usuario, a, button {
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
a:hover, button:hover, a[aria-current="page"]:not(.marca), a[aria-current="location"], .cuenta[aria-expanded="true"] {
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
.usuario { position: relative; }
.cuenta { padding: 0 0.4rem; }
.hamburguesa, .opciones { display: none; }
.opciones {
  position: absolute;
  top: calc(100% + 0.55rem);
  right: 0;
  width: 16rem;
  padding: 0.5rem;
  background: var(--cm-superficie);
  border: 1px solid var(--cm-linea);
  box-shadow: var(--cm-sombra);
  border-radius: var(--cm-radio-tarjeta);
}
.opciones.desplegado { display: grid; }
.opciones :deep(svg) { width: 18px; }
.opciones button { color: var(--cm-error); }
.identidad {
  padding: 0.5rem 0.6rem 0.8rem;
  margin-bottom: 0.35rem;
  color: var(--cm-pizarra);
  font-size: var(--cm-body-sm);
  overflow-wrap: anywhere;
  border-bottom: 1px solid var(--cm-linea);
}
.identidad strong { display: block; color: var(--cm-tinta); font-size: var(--cm-body-md); }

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
  .enlaces.desplegado, .opciones { display: grid; }
  .vender { margin: 0.35rem 0; justify-content: center; }
  .acceso { gap: 0.6rem; }
  .acceso a { flex: 1; justify-content: center; padding-inline: 0.25rem; }
  .usuario { display: block; }
  .cuenta { display: none; }
  .opciones { position: static; width: 100%; border: none; padding: 0; box-shadow: none; }
  .identidad { order: 1; margin: 0.35rem 0 0; padding-bottom: 0; border: none; border-top: 1px solid var(--cm-linea); }
}
</style>
