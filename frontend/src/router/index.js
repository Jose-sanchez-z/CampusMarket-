import { createRouter, createWebHistory } from 'vue-router'
import RegistroView from '@/views/RegistroView.vue'
import { useAuth } from '@/stores/auth'
import { resolverAccesoRuta } from '@/utils/moderacion'

// =====================================================================
// Router base (S1-T03).
// Rutas públicas del Sprint 1: bienvenida, registro, verificación y login.
// meta.publica se deja marcada para que E05 (S1-T05) agregue la
// protección de rutas privadas con un guard global.
// S1-T05: meta.layout = 'publico' usa el layout con contenido y pie;
// sin meta.layout se usa el layout de autenticación.
// =====================================================================
const routes = [
  {
    // Pantalla de bienvenida: botones hacia /registro y /login.
    path: '/',
    name: 'bienvenida',
    component: () => import('@/views/BienvenidaView.vue'),
    meta: { publica: true, soloInvitado: true, informativa: true, layout: 'publico', titulo: 'Bienvenido' },
  },
  {
    path: '/desarrolladores',
    name: 'desarrolladores',
    component: () => import('@/views/DesarrolladoresView.vue'),
    meta: { publica: true, informativa: true, layout: 'publico', titulo: 'Desarrolladores' },
  },
  {
    path: '/registro',
    name: 'registro',
    component: RegistroView,
    meta: { publica: true, soloInvitado: true, titulo: 'Crear cuenta' },
  },
  {
    // "¡Registro exitoso!" (S1-T03): se muestra solo al venir del registro.
    // Si se entra sin ?registro=ok, se pasa directo a la pantalla del código.
    path: '/verificacion',
    name: 'verificacion',
    component: () => import('@/views/VerificacionView.vue'),
    meta: { publica: true, titulo: 'Verificar cuenta' },
    beforeEnter: (to) =>
      to.query.registro === 'ok'
        ? true
        : { name: 'verificar-codigo', query: { correo: to.query.correo }, replace: true },
  },
  {
    // Pantalla de ingreso del código de 6 dígitos (S1-T04, HU-02).
    path: '/verificacion/codigo',
    name: 'verificar-codigo',
    component: () => import('@/views/CodigoVerificacionView.vue'),
    meta: { publica: true, titulo: 'Verifica tu correo' },
  },
  {
    // Pantalla de login: la construye E05 en S1-T06.
    path: '/login',
    name: 'login',
    component: () => import('@/views/LoginView.vue'),
    meta: { publica: true, soloInvitado: true, titulo: 'Iniciar sesión' },
  },
  {
    // Recuperar contraseña, paso 1: pedir el código por correo (S2-T03, HU-04).
    path: '/recuperar-contrasena',
    name: 'recuperar-contrasena',
    component: () => import('@/views/RecuperarContrasenaView.vue'),
    meta: { publica: true, soloInvitado: true, titulo: 'Recuperar contraseña' },
  },
  {
    // Recuperar contraseña, paso 2: código + nueva contraseña (S2-T03, HU-04).
    // Acepta ?token=... por si más adelante el correo trae un enlace.
    path: '/recuperar-contrasena/nueva',
    name: 'nueva-contrasena',
    component: () => import('@/views/NuevaContrasenaView.vue'),
    meta: { publica: true, soloInvitado: true, titulo: 'Crear nueva contraseña' },
  },
  {
    // Tras iniciar sesión se llega al catálogo.
    path: '/inicio',
    name: 'inicio',
    redirect: { name: 'catalogo' },
  },
  {
    // S2-T05: catálogo de productos (solo con sesión iniciada).
    path: '/catalogo',
    name: 'catalogo',
    component: () => import('@/views/CatalogoView.vue'),
    meta: { publica: false, layout: 'publico', titulo: 'Catálogo' },
  },
  {
    // S2-T06: categorías (solo con sesión iniciada).
    path: '/categorias',
    name: 'categorias',
    component: () => import('@/views/CategoriasView.vue'),
    meta: { publica: false, layout: 'publico', titulo: 'Categorías' },
  },
  {
    path: '/favoritos',
    name: 'favoritos',
    component: () => import('@/views/FavoritosView.vue'),
    meta: { publica: false, layout: 'publico', titulo: 'Mis favoritos' },
  },
  {
    path: '/productos/nuevo',
    name: 'nuevo-producto',
    component: () => import('@/views/NuevoProductoView.vue'),
    meta: { publica: false, layout: 'publico', titulo: 'Publicar producto' },
  },
  {
    // S3-T03 (HU-10): detalle del producto y contacto público del vendedor.
    // El catálogo navega aquí con { name: 'detalle-producto', params: { id } }.
    path: '/productos/:id(\\d+)',
    name: 'detalle-producto',
    component: () => import('@/views/DetalleProductoView.vue'),
    meta: { publica: false, layout: 'publico', titulo: 'Detalle del producto' },
  },
  {
    // S2-T08 (HU-08): editar y retirar una publicación propia.
    path: '/productos/:id(\\d+)/editar',
    name: 'editar-producto',
    component: () => import('@/views/EditarProductoView.vue'),
    meta: { publica: false, layout: 'publico', titulo: 'Editar publicación' },
  },
  {
    // S2-T04 (HU-05): perfil y medios de contacto del usuario en sesión.
    path: '/perfil',
    name: 'perfil',
    component: () => import('@/views/PerfilView.vue'),
    meta: { publica: false, layout: 'publico', titulo: 'Mi perfil' },
  },
  {
    // S3-T04 (HU-11): panel del vendedor para poner y quitar descuentos.
    // Sin id abre la primera publicación propia; con id, esa publicación (solo si es del usuario).
    path: '/panel-vendedor/:id(\\d+)?',
    name: 'panel-vendedor',
    component: () => import('@/views/PanelVendedorView.vue'),
    meta: { publica: false, layout: 'publico', titulo: 'Panel del vendedor' },
  },
  {
    // S4-T05 (HU-15): interfaz de moderación (exclusiva para rol ADMIN).
    path: '/admin/productos',
    name: 'admin-productos',
    component: () => import('@/views/AdminProductosView.vue'),
    meta: { publica: false, layout: 'publico', rolRequerido: 'ADMIN', titulo: 'Moderación' },
  },
  {
    path: '/admin/reportes',
    name: 'admin-reportes',
    component: () => import('@/views/AdminReportesView.vue'),
    meta: { publica: false, layout: 'publico', rolRequerido: 'ADMIN', titulo: 'Reportes' },
  },
  {
    path: '/:pathMatch(.*)*',
    redirect: { name: 'bienvenida' },
  },
]

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes,
  scrollBehavior(to, from, guardado) {
    if (guardado) return guardado
    if (to.name === 'bienvenida' && to.hash) {
      const seccion = document.getElementById(to.hash.slice(1))
      if (seccion?.matches('.seccion-inicio')) {
        seccion.focus({ preventScroll: true })
        const reducido = window.matchMedia('(prefers-reduced-motion: reduce)').matches
        seccion.scrollIntoView({ behavior: reducido ? 'auto' : 'smooth' })
        return false
      }
    }
    // El detalle gestiona el foco de #calificar tras la consulta del producto.
    if (to.meta.informativa || from.meta.informativa) return { top: 0 }
  },
})

// S1-T05: protección de rutas según el estado de autenticación.
router.beforeEach(async (to) => {
  const { estaAutenticado, usuario, restaurarSesion } = useAuth()
  await restaurarSesion() // pregunta al backend solo la primera vez
  const redireccion = resolverAccesoRuta(to.meta, to.fullPath, {
    estaAutenticado: estaAutenticado.value,
    rol: usuario.value?.rol,
  })
  if (redireccion) return redireccion
})

// Título de la pestaña según la ruta.
router.afterEach((to) => {
  document.title = to.meta.titulo ? `${to.meta.titulo} · CampusMarket` : 'CampusMarket'
})

export default router
