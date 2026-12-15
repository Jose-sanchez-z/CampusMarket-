<!-- Layout con cabecera y pie, según HU-07 y HU-06 (S1-T05 / S2-T05 / S2-T06).
     Con sesión: cabecera del catálogo. Sin sesión: cabecera de la bienvenida. -->
<script setup>
import { Heart } from '@lucide/vue'
import GuardarEnListaDialogo from '@/components/GuardarEnListaDialogo.vue'
import { aviso, productoEnDialogo } from '@/stores/favoritos'
import { actualizarPendientes, pendientes } from '@/services/reportesService'
import AvatarUsuario from '@/components/AvatarUsuario.vue'
import { ref, computed, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { useAuth } from '@/stores/auth'
import BarraPrincipal from '@/components/BarraPrincipal.vue'
import logo from '@/assets/img/logo-claro.png'


const route = useRoute()
const router = useRouter()
const { usuario, estaAutenticado, esAdmin, cerrarSesion } = useAuth()
const menuAbierto = ref(false) // menú de navegación en celular
const menuUsuario = ref(false) // menú del avatar

watch([esAdmin, () => route.name], ([admin]) => actualizarPendientes(admin), { immediate: true })

const enlaces = computed(() =>
  [
    { texto: 'Catálogo', nombre: 'catalogo' },
    { texto: 'Categorías', nombre: 'categorias' },
    ...(esAdmin.value ? [{ texto: 'Moderación', nombre: 'admin-productos' }, { texto: 'Reportes', nombre: 'admin-reportes' }] : []),
    { texto: 'Favoritos', nombre: 'favoritos' },
    { texto: 'Publicar', nombre: 'nuevo-producto' }, // S4-T04: la ruta se llama 'nuevo-producto' (antes el enlace quedaba en "#")
    { texto: 'Panel Vendedor', nombre: 'panel-vendedor' }, // S3-T04
    { texto: 'Mi Perfil', nombre: 'perfil' },
  ].map((e) => ({ ...e, existe: router.hasRoute(e.nombre), activo: route.name === e.nombre }))
)

watch(() => route.fullPath, () => {
  productoEnDialogo.value = null
  menuAbierto.value = false
  menuUsuario.value = false
})

async function salir() {
  menuUsuario.value = false
  menuAbierto.value = false
  await cerrarSesion()
  router.push({ name: 'login' })
}
</script>

<template>
  <div class="layout-publico" :class="{ informativa: route.meta.informativa }">
    <!-- Con sesión iniciada -->
    <header v-if="estaAutenticado" class="cabecera">
      <RouterLink :to="{ name: 'catalogo' }" class="marca">
        <img :src="logo" alt="" width="40" height="40" />
        <span>CampusMarket</span>
      </RouterLink>

      <div class="usuario">
        <div class="datos">
          <strong>{{ usuario?.nombre }}</strong>
          <span>{{ usuario?.correo }}</span>
        </div>
        <button type="button" class="avatar" aria-label="Cuenta" :aria-expanded="menuUsuario" @click="menuUsuario = !menuUsuario">
          <AvatarUsuario :nombre="usuario?.nombre" :url="usuario?.fotoUrl" />
        </button>
        <div v-if="menuUsuario" class="menu-usuario">
          <button type="button" @click="salir">Cerrar sesión</button>
        </div>
      </div>

      <button type="button" class="hamburguesa" aria-label="Menú" :aria-expanded="menuAbierto" @click="menuAbierto = !menuAbierto">
        {{ menuAbierto ? '✕' : '☰' }}
      </button>

      <nav class="navegacion" :class="{ abierto: menuAbierto }" aria-label="Principal">
        <template v-for="e in enlaces" :key="e.nombre">
          <RouterLink v-if="e.existe" :to="{ name: e.nombre }" class="enlace" :class="{ activo: e.activo }">
            <Heart v-if="e.nombre === 'favoritos'" :size="17" aria-hidden="true" />
            <span>{{ e.texto }}</span>
            <span v-if="e.nombre === 'admin-reportes' && pendientes != null" class="pendientes"
                  :aria-label="pendientes + ' pendientes'">{{ pendientes }}</span>
          </RouterLink>
          <a v-else href="#" class="enlace" @click.prevent>{{ e.texto }}</a>
        </template>
      </nav>
    </header>

    <BarraPrincipal v-else-if="route.name === 'bienvenida'" />

    <main class="contenido">
      <RouterLink v-if="!estaAutenticado && route.name === 'desarrolladores'" :to="{ name: 'bienvenida' }">
        ← Volver al inicio
      </RouterLink>
      <slot />
    </main>

    <GuardarEnListaDialogo v-if="productoEnDialogo" :producto-id="productoEnDialogo"
      @cerrar="productoEnDialogo = null" />
    <div class="aviso-favorito" role="status">{{ aviso }}</div>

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
  min-height: 100vh;
  display: flex;
  flex-direction: column;
  background: var(--cm-fondo, #f8f7ff);
  color: var(--texto);
}

/* Cabecera con sesión: logo a la izquierda, enlaces al centro, usuario a la derecha */
.cabecera {
  display: grid; grid-template-columns: auto minmax(0, 1fr) auto; align-items: center; column-gap: 1rem;
  padding: 0.75rem 2rem; background: var(--superficie); box-shadow: 0 1px 6px rgba(27, 27, 58, 0.08);
}
.marca { grid-column: 1; grid-row: 1; justify-self: start; display: flex; align-items: center; gap: 0.6rem; font-weight: 700; font-size: 1.1rem; color: var(--texto); text-decoration: none; white-space: nowrap; }
.navegacion { grid-column: 2; grid-row: 1; justify-self: center; display: flex; gap: 0.35rem; }
.aviso-favorito:not(:empty) {
  position: fixed; inset: auto 1rem 1.5rem; margin: auto; width: fit-content; max-width: calc(100% - 2rem);
  background: var(--texto); color: var(--superficie); padding: .85rem 1.2rem; border-radius: 12px; z-index: 30;
}
.enlace { display: flex; align-items: center; gap: .35rem; padding: 0.55rem 0.85rem; border-radius: 8px; color: var(--texto-suave); font-weight: 600; text-decoration: none; white-space: nowrap; }
.pendientes { margin-left: var(--cm-esp-xs); background: var(--cm-campo); color: var(--cm-primario); padding: var(--cm-esp-xs) var(--cm-esp-sm); border-radius: var(--cm-radio-lg); }
@media (min-width: 1081px) {
  .navegacion { flex-wrap: wrap; justify-content: center; }
}
.enlace.activo { background: var(--vivo); color: #fff; }
.usuario { grid-column: 3; grid-row: 1; justify-self: end; position: relative; display: flex; align-items: center; gap: 0.75rem; min-width: 0; }
.datos { display: flex; flex-direction: column; align-items: flex-end; line-height: 1.25; min-width: 0; max-width: 190px; }
.datos strong { font-size: 0.95rem; max-width: 100%; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.datos span { font-size: 0.75rem; color: var(--texto-suave); max-width: 100%; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.avatar { padding: 0; width: 40px; height: 40px; display: inline-flex; align-items: center; justify-content: center; border: 0; border-radius: 50%; background: transparent; cursor: pointer; }
.menu-usuario { position: absolute; right: 0; top: 52px; z-index: 5; min-width: 160px; padding: 0.35rem; background: var(--superficie); border: 1px solid var(--borde); border-radius: 10px; box-shadow: 0 8px 24px rgba(27, 27, 58, 0.15); }
.menu-usuario button { width: 100%; min-height: 40px; border: 0; border-radius: 8px; background: transparent; color: var(--texto); font: inherit; text-align: left; padding: 0 0.75rem; cursor: pointer; }
.menu-usuario button:hover { background: var(--suave); }
.hamburguesa { display: none; width: 44px; height: 44px; border: 0; border-radius: 10px; background: var(--suave); color: var(--texto); font-size: 1.25rem; cursor: pointer; }

.informativa { background: var(--cm-portada); color: var(--cm-tinta); }
.contenido { flex: 1; width: 100%; max-width: 1280px; margin: 0 auto; padding: 2rem; min-width: 0; }

/* Pie de página */
.pie { display: flex; justify-content: space-between; align-items: center; gap: 1rem; flex-wrap: wrap; padding: 2rem; background: #f1f1fb; }
.pie-marca { display: flex; align-items: center; flex-wrap: wrap; gap: 0.6rem; max-width: 100%; }
.pie-marca span { font-size: 0.8rem; color: var(--texto-suave); }
.pie p { margin: 0; font-size: 0.8rem; color: var(--texto-suave); }

/* Tablet y celular: los enlaces pasan al menú ☰ para evitar colisiones */
@media (max-width: 1080px) {
  .cabecera { grid-template-columns: 1fr auto auto; padding: 0.75rem 1rem; }
  .usuario { grid-column: 2; }
  .datos { display: none; }
  .hamburguesa { display: inline-flex; align-items: center; justify-content: center; grid-column: 3; grid-row: 1; margin-left: 0.5rem; }
  .navegacion { display: none; grid-column: 1 / -1; grid-row: 2; justify-self: stretch; flex-direction: column; padding-top: 0.75rem; }
  .navegacion.abierto { display: flex; }
  .contenido { padding: 1.5rem 1rem; }
  .pie { padding: 1.5rem 1rem; flex-direction: column; align-items: flex-start; }
}
</style>
