<script setup>
import ReputacionVendedor from '@/components/ReputacionVendedor.vue'
import { textoStock, condicionesProducto } from '@/utils/productos'
// S3-T03 · Vista detalle y acceso a contacto público (HU-10), según
// "detalle del producto(desktop).png", "detalle de producto(movil).png" y las
// "variantes de detalle" (desktop y móvil) de Diseno/Sprint3.
// - Datos: GET /productos/{id}. Se muestra ÚNICAMENTE lo que devuelve la API (CA-10-01, CA-10-02):
//   los contactos salen de `contactosPublicos` (S3-T12); si no hay ninguno, se muestra el mensaje alternativo.
// - Variantes: disponible, vendido (publicación cerrada, sin contacto), vista del propietario
//   y producto no encontrado (404). Además: estado de carga y error de conexión.
// - El botón "Estoy interesado" y la lista de interesados del mockup son de S3-T07 (E06).
import { computed, ref, watch, nextTick } from 'vue'
import { useRoute, useRouter, RouterLink } from 'vue-router'
import { useAuth } from '@/stores/auth'
import { obtenerDetalleProducto, renovarProducto } from '@/services/productosService'
import { formatearCOP } from '@/utils/descuentos'
import ReportarDialogo from '@/components/ReportarDialogo.vue'
import { BaseButton } from '@/components/ui'
import AvatarUsuario from '@/components/AvatarUsuario.vue'
import {
  contactosParaVista,
  porcentajeDescuento,
  ahorro,
  varianteDetalle,
  haceCuanto,
  mensajeErrorDetalle,
} from '@/utils/detalleProducto'
import BotonFavorito from '@/components/BotonFavorito.vue'
import BotonInteres from '@/components/BotonInteres.vue'
import ListaInteresados from '@/components/ListaInteresados.vue'
import FormularioCalificacion from '@/components/FormularioCalificacion.vue'

const route = useRoute()
const router = useRouter()
const { esAdmin, estaAutenticado } = useAuth()
const reportando = ref(false)
const mensajeReporte = ref('')
const irALogin = () => router.push({ path: '/login', query: { redirect: route.fullPath } })
watch(() => route.params.id, () => {
  reportando.value = false
  mensajeReporte.value = ''
})

const estado = ref('cargando') // cargando | listo | no-encontrado | error
const error = ref('')
const producto = ref(null)
const fotoActual = ref(0)
const fotosRotas = ref(new Set())

const variante = computed(() => varianteDetalle(producto.value))
const contactos = computed(() => contactosParaVista(producto.value))
const contactoPrincipal = computed(() => contactos.value.find((c) => c.enlace) ?? null)
const descuento = computed(() => porcentajeDescuento(producto.value))
const loAhorrado = computed(() => ahorro(producto.value))
const publicado = computed(() => haceCuanto(producto.value?.fechaCreacion))

// Galería: todas las imágenes del producto (si no hay lista, la principal).
const fotos = computed(() => {
  const p = producto.value
  if (!p) return []
  const lista = p.imagenes?.length ? p.imagenes : p.imagenPrincipal ? [{ id: 'principal', url: p.imagenPrincipal }] : []
  return lista.filter((f) => !fotosRotas.value.has(f.url))
})
const foto = computed(() => fotos.value[Math.min(fotoActual.value, fotos.value.length - 1)] ?? null)

function fotoRota(url) {
  fotosRotas.value = new Set(fotosRotas.value).add(url)
}

const ESTADOS = {
  DISPONIBLE: { texto: 'Artículo disponible', clase: 'disponible' },
  VENDIDO: { texto: 'Producto vendido', clase: 'vendido' },
  INACTIVO: { texto: 'Publicación retirada', clase: 'retirado' },
}
const insigniaEstado = computed(() => {
  if (producto.value?.caducado) return { texto: 'Publicación caducada', clase: 'retirado' }
  if (producto.value?.estado === 'INACTIVO' && producto.value?.moderado) {
    return { texto: 'Desactivada por moderación', clase: 'retirado' }
  }
  return ESTADOS[producto.value?.estado] ?? { texto: producto.value?.estado, clase: '' }
})

async function cargar() {
  estado.value = 'cargando'
  error.value = ''
  fotoActual.value = 0
  fotosRotas.value = new Set()
  try {
    producto.value = await obtenerDetalleProducto(route.params.id)
    estado.value = 'listo'
    if (route.hash === '#calificar') {
      await nextTick()
      document.getElementById('calificar')?.focus()
    }
    document.title = `${producto.value.titulo} · CampusMarket`
  } catch (e) {
    producto.value = null
    if (e.status === 401) return router.push({ path: '/login', query: { redirect: route.fullPath } })
    if (e.status === 404 || e.status === 400) {
      estado.value = 'no-encontrado'
      return
    }
    error.value = mensajeErrorDetalle(e)
    estado.value = 'error'
  }
}

// S3-T07: aviso del flujo interés → venta y refresco SIN esqueleto de carga.
// BotonInteres y ListaInteresados emiten `actualizado` (con { mensaje? }): se vuelve a pedir el
// detalle sin desmontar la pantalla, así el aviso (por ejemplo "El producto ya fue vendido") se lee.
const avisoFlujo = ref('')

async function refrescar() {
  const id = route.params.id
  try {
    const detalle = await obtenerDetalleProducto(id)
    if (route.params.id === id) producto.value = detalle
  } catch (e) {
    if (route.params.id !== id) return
    error.value = mensajeErrorDetalle(e)
    estado.value = 'error'
  }
}

const renovando = ref(false)
async function renovar() {
  if (renovando.value) return
  const id = route.params.id
  renovando.value = true
  try {
    await renovarProducto(id)
    if (id === route.params.id) await alActualizar({ mensaje: 'Publicación renovada' })
  } catch (e) {
    if (id !== route.params.id) return
    if (e.status === 401) return irALogin()
    avisoFlujo.value = e.datos?.mensaje || 'No pudimos renovar esta publicación.'
  } finally {
    renovando.value = false
  }
}

async function alActualizar(info) {
  if (info?.vendido && producto.value) producto.value.estado = 'VENDIDO'
  avisoFlujo.value = info?.mensaje || ''
  await refrescar()
}

watch(() => route.params.id, (id) => { avisoFlujo.value = ''; if (id) cargar() }, { immediate: true })

function volver() {
  if (window.history.state?.back) router.back()
  else router.push({ name: 'catalogo' })
}
</script>

<template>
  <div class="detalle">
    <!-- Barra superior: volver, migas y estado -->
    <nav class="migas" aria-label="Ruta de navegación">
      <button type="button" class="volver" @click="volver">
        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M19 12H5" /><path d="m12 19-7-7 7-7" /></svg>
        <span class="solo-pc">Volver al catálogo</span><span class="solo-movil">Volver</span>
      </button>
      <ol v-if="producto" class="ruta solo-pc">
        <li><RouterLink :to="{ name: 'catalogo' }">Catálogo</RouterLink></li>
        <li v-if="producto.categoriaNombre">
          <RouterLink :to="{ name: 'catalogo', query: { categoria: String(producto.categoriaId) } }">{{ producto.categoriaNombre }}</RouterLink>
        </li>
        <li aria-current="page">{{ producto.titulo }}</li>
      </ol>
      <span v-if="producto" class="insignia solo-pc" :class="insigniaEstado.clase">{{ insigniaEstado.texto }}</span>
    </nav>

    <!-- S3-T07: resultado del flujo de interés y venta -->
    <p v-if="avisoFlujo" class="aviso-flujo" role="status">{{ avisoFlujo }}</p>

    <!-- Cargando -->
    <div v-if="estado === 'cargando'" class="esqueleto" role="status" aria-live="polite">
      <div class="bloque foto-esq" />
      <div class="columna-esq">
        <div class="bloque linea corta" />
        <div class="bloque linea larga" />
        <div class="bloque precio-esq" />
        <div class="bloque boton-esq" />
        <div class="bloque linea" />
        <div class="bloque linea" />
      </div>
      <span class="visualmente-oculto">Cargando el producto…</span>
    </div>

    <!-- Producto no encontrado (variante 3) -->
    <section v-else-if="estado === 'no-encontrado'" class="tarjeta vacio" role="alert">
      <span class="icono-vacio" aria-hidden="true">
        <svg viewBox="0 0 24 24" width="36" height="36" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><rect x="3" y="4" width="18" height="5" rx="1" /><path d="M5 9v10a1 1 0 0 0 1 1h12a1 1 0 0 0 1-1V9" /><path d="M10 13h4" /></svg>
      </span>
      <h1>Producto no encontrado</h1>
      <p>El artículo que buscas no está disponible o fue retirado por su vendedor.</p>
      <RouterLink :to="{ name: 'catalogo' }" class="btn primario">
        <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M19 12H5" /><path d="m12 19-7-7 7-7" /></svg>
        Volver al catálogo
      </RouterLink>
    </section>

    <!-- Error de conexión u otro error -->
    <section v-else-if="estado === 'error'" class="tarjeta vacio" role="alert">
      <h1>No pudimos cargar el producto</h1>
      <p>{{ error }}</p>
      <button type="button" class="btn primario" @click="cargar">Reintentar</button>
    </section>

    <!-- Detalle -->
    <div v-else-if="producto" class="contenido">
      <!-- Columna izquierda: galería -->
      <section class="galeria" aria-label="Fotos del producto">
        <div class="foto-principal">
          <img v-if="foto" :src="foto.url" :alt="producto.titulo" @error="fotoRota(foto.url)" />
          <span v-else class="sin-foto" aria-label="Sin fotos">
            <svg viewBox="0 0 24 24" width="48" height="48" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><rect x="3" y="3" width="18" height="18" rx="2" /><circle cx="9" cy="9" r="2" /><path d="m21 15-3.09-3.09a2 2 0 0 0-2.82 0L6 21" /></svg>
          </span>

          <div class="etiquetas">
            <span v-if="variante === 'propietario'" class="etiqueta propia">
              <svg viewBox="0 0 24 24" width="14" height="14" fill="currentColor" aria-hidden="true"><path d="M12 2 4 5v6c0 5 3.4 9.7 8 11 4.6-1.3 8-6 8-11V5l-8-3Zm-1.2 14.2-3.5-3.5 1.4-1.4 2.1 2.1 4.9-4.9 1.4 1.4-6.3 6.3Z" /></svg>
              Tu publicación
            </span>
            <span v-else-if="variante === 'vendido'" class="etiqueta vendida"><i aria-hidden="true" />Producto vendido</span>
            <span v-if="descuento && variante !== 'vendido'" class="etiqueta dcto">
              <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M12.6 2.6A2 2 0 0 0 11.2 2H4a2 2 0 0 0-2 2v7.2a2 2 0 0 0 .6 1.4l8.7 8.7a2.4 2.4 0 0 0 3.4 0l6.6-6.6a2.4 2.4 0 0 0 0-3.4z" /><circle cx="7.5" cy="7.5" r=".5" fill="currentColor" /></svg>
              -{{ descuento }}% DCTO
            </span>
          </div>

          <span v-if="fotos.length > 1" class="contador">
            <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M14.5 4h-5L7 7H4a2 2 0 0 0-2 2v9a2 2 0 0 0 2 2h16a2 2 0 0 0 2-2V9a2 2 0 0 0-2-2h-3l-2.5-3z" /><circle cx="12" cy="13" r="3" /></svg>
            <span class="solo-pc">{{ fotoActual + 1 }} de {{ fotos.length }} fotos</span>
            <span class="solo-movil">{{ fotoActual + 1 }} / {{ fotos.length }}</span>
          </span>
        </div>

        <ul v-if="fotos.length > 1" class="miniaturas">
          <li v-for="(f, i) in fotos" :key="f.id ?? f.url">
            <button
              type="button"
              :class="{ activa: i === fotoActual }"
              :aria-label="`Ver foto ${i + 1} de ${fotos.length}`"
              :aria-pressed="i === fotoActual"
              @click="fotoActual = i"
            >
              <img :src="f.url" alt="" loading="lazy" @error="fotoRota(f.url)" />
            </button>
          </li>
        </ul>

        <aside class="tarjeta entrega solo-pc">
          <span class="icono-escudo" aria-hidden="true">
            <svg viewBox="0 0 24 24" width="22" height="22" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M20 13c0 5-3.5 7.5-7.66 8.95a1 1 0 0 1-.67-.01C7.5 20.5 4 18 4 13V6a1 1 0 0 1 1-1c2 0 4.5-1.2 6.24-2.72a1.17 1.17 0 0 1 1.52 0C14.51 3.81 17 5 19 5a1 1 0 0 1 1 1z" /><path d="m9 12 2 2 4-4" /></svg>
          </span>
          <div>
            <h2>Entrega presencial en puntos seguros del campus</h2>
            <p>Acuerda con el vendedor un lugar concurrido dentro del campus (biblioteca, cafetería o plazoleta) y revisa el artículo antes de pagar.</p>
          </div>
        </aside>
      </section>

      <!-- Columna derecha: información, precio y contacto -->
      <div class="lateral">
        <article class="tarjeta info">
          <div class="info-cabecera">
            <span class="categoria">
              <svg class="solo-pc" viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><rect x="2" y="4" width="20" height="13" rx="2" /><path d="M8 21h8" /><path d="M12 17v4" /></svg>
              {{ producto.categoriaNombre || 'Sin categoría' }}
            </span>
            <span v-if="publicado" class="publicado solo-pc">
              <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><circle cx="12" cy="12" r="10" /><path d="M12 6v6l4 2" /></svg>
              Publicado {{ publicado }}
            </span>
            <span class="insignia solo-movil" :class="insigniaEstado.clase">{{ insigniaEstado.texto }}</span>
          </div>

          <h1>{{ producto.titulo }}</h1>

          <div class="caja-precio" :class="{ cerrada: variante === 'vendido' }">
            <div class="precios">
              <strong class="final">{{ formatearCOP(producto.precioFinal ?? producto.precio) }}</strong>
              <s v-if="descuento" class="tachado">{{ formatearCOP(producto.precio) }}</s>
            </div>
            <p v-if="descuento && loAhorrado" class="ahorro">
              Ahorras {{ formatearCOP(loAhorrado) }}<span class="solo-pc"> ({{ descuento }}% de descuento aplicado por el vendedor)</span>
            </p>
          </div>

          <p v-if="producto.condicion">Condición: {{ condicionesProducto[producto.condicion] }}</p>
          <p v-if="producto.estado === 'DISPONIBLE'" role="status">{{ textoStock(producto.cantidad) }}</p>
          <FormularioCalificacion v-if="producto.miVenta && !producto.esPropietario"
            id="calificar" tabindex="-1" :mi-venta="producto.miVenta"
            :estado="producto.estado" @actualizado="alActualizar" />

          <!-- Variante 1: producto vendido → publicación cerrada, sin contacto -->
          <template v-if="variante === 'vendido'">
            <div v-if="!producto.miVenta" class="cerrada-aviso" role="status">
              <svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><circle cx="12" cy="12" r="10" /><path d="M12 16v-4" /><path d="M12 8h.01" /></svg>
              <div>
                <strong>Publicación cerrada</strong>
                <p>Este artículo ya fue vendido y la publicación está cerrada. No es posible contactar al vendedor por este medio.</p>
              </div>
            </div>

            <RouterLink :to="{ name: 'catalogo', query: producto.categoriaId ? { categoria: String(producto.categoriaId) } : {} }" class="btn suave ancho">
              <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><circle cx="12" cy="12" r="10" /><path d="m16.24 7.76-2.12 6.36-6.36 2.12 2.12-6.36 6.36-2.12z" /></svg>
              Explorar productos similares en el catálogo
            </RouterLink>
          </template>

          <!-- Variante 2: vista del propietario -->
          <template v-else-if="variante === 'propietario'">
            <div v-if="producto.caducado" class="cerrada-aviso">
              <div>
                <strong>Publicación caducada</strong>
                <p>Renueva la publicación para volver a mostrarla en el catálogo.</p>
                <BaseButton size="sm" :loading="renovando" @click="renovar">Renovar</BaseButton>
              </div>
            </div>
            <div v-else-if="producto.moderado" class="cerrada-aviso" role="status">
              <svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><circle cx="12" cy="12" r="10" /><path d="M12 16v-4" /><path d="M12 8h.01" /></svg>
              <div>
                <strong>Publicación desactivada por moderación</strong>
                <p>Un administrador desactivó esta publicación. No aparece en el catálogo público y solo un administrador puede reactivarla.</p>
              </div>
            </div>
            <p v-else class="nota">
              <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><circle cx="12" cy="12" r="10" /><path d="M12 16v-4" /><path d="M12 8h.01" /></svg>
              <span>Así ven los compradores tu publicación. <strong>{{ insigniaEstado.texto }}.</strong></span>
            </p>
            <div class="acciones">
              <RouterLink :to="{ name: 'panel-vendedor', params: { id: producto.id } }" class="btn primario">
                <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><rect x="3" y="3" width="7" height="9" rx="1" /><rect x="14" y="3" width="7" height="5" rx="1" /><rect x="14" y="12" width="7" height="9" rx="1" /><rect x="3" y="16" width="7" height="5" rx="1" /></svg>
                Administrar en Panel Vendedor
              </RouterLink>
              <RouterLink v-if="producto.estado !== 'VENDIDO'" :to="{ name: 'editar-producto', params: { id: producto.id } }" class="btn suave">
                <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M21.17 6.81a1 1 0 0 0-3.99-3.99L3.84 16.17a2 2 0 0 0-.5.83l-1.32 4.35a.5.5 0 0 0 .62.62l4.35-1.32a2 2 0 0 0 .83-.5z" /></svg>
                Editar publicación
              </RouterLink>
            </div>

            <!-- S3-T07 · HU-12/HU-13: interesados y confirmación de venta (solo el dueño, producto DISPONIBLE) -->
            <ListaInteresados
              :stock="producto.cantidad"
              :producto-id="producto.id"
              :es-propietario="producto.esPropietario"
              :estado="producto.estado"
              @actualizado="alActualizar"
            />
          </template>

          <!-- Variante 3: publicación inactiva o moderada vista por administrador -->
          <template v-else-if="variante === 'retirado'">
            <div class="cerrada-aviso" role="status">
              <svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><circle cx="12" cy="12" r="10" /><path d="M12 16v-4" /><path d="M12 8h.01" /></svg>
              <div>
                <strong>{{ insigniaEstado.texto }}</strong>
                <p>
                  {{
                    producto.moderado
                      ? 'Este artículo fue desactivado por un administrador y no es visible en el catálogo público.'
                      : producto.caducado ? 'La publicación venció y está fuera del catálogo.'
                      : 'Este artículo fue retirado por su vendedor y no está disponible en el catálogo.'
                  }}
                </p>
              </div>
            </div>
            <RouterLink v-if="esAdmin" :to="{ name: 'admin-productos' }" class="btn suave ancho">
              Volver al panel de moderación
            </RouterLink>
          </template>

          <!-- Comprador: contacto público (CA-10-01) o mensaje alternativo -->
          <template v-else>
            <!-- S3-T07 · HU-12: el botón decide su visibilidad con esPropietario y estado del detalle -->
            <BotonFavorito v-if="producto.estado === 'DISPONIBLE' && producto.esPropietario === false"
              :producto-id="producto.id" con-texto />
            <BotonInteres
              v-if="producto.esPropietario === false && typeof producto.yaMostreInteres === 'boolean'"
              :producto-id="producto.id"
              :es-propietario="producto.esPropietario"
              :ya-mostre-interes="producto.yaMostreInteres"
              :estado="producto.estado"
              @actualizado="alActualizar"
            />
            <a
              v-if="contactoPrincipal"
              :href="contactoPrincipal.enlace"
              target="_blank"
              rel="noopener noreferrer"
              class="btn suave ancho"
            >
              <svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M7.9 20A9 9 0 1 0 4 16.1L2 22Z" /></svg>
              {{ contactoPrincipal.boton }}
            </a>
            <div v-else class="sin-contacto" role="status">
              <svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><circle cx="12" cy="12" r="10" /><path d="M12 16v-4" /><path d="M12 8h.01" /></svg>
              <div>
                <strong>El vendedor no tiene un contacto público</strong>
                <p>Por privacidad solo mostramos los medios de contacto que el vendedor marcó como públicos en su perfil.</p>
              </div>
            </div>

            <p v-if="producto.estado === 'DISPONIBLE' && producto.esPropietario === false && typeof producto.yaMostreInteres === 'boolean'" class="nota">
              Al pulsar «Estoy interesado», el vendedor verá tu solicitud en su lista de interesados para coordinar la entrega.
            </p>
          </template>

          <hr />

          <template v-if="producto.estado === 'DISPONIBLE' && producto.esPropietario === false && !esAdmin">
            <p v-if="mensajeReporte" role="status">{{ mensajeReporte }}</p>
            <BaseButton v-else size="xs" variant="secondary" @click="estaAutenticado ? reportando = true : irALogin()">
              Reportar publicación
            </BaseButton>
            <ReportarDialogo v-if="reportando" :producto-id="producto.id" @cerrar="reportando = false"
                             @login="irALogin" @enviado="mensajeReporte = $event" />
          </template>
          <section class="descripcion">
            <h2>Descripción<span class="solo-pc"> del artículo</span></h2>
            <p>{{ producto.descripcion || 'El vendedor no agregó una descripción.' }}</p>
          </section>
        </article>

        <!-- Datos del vendedor -->
        <article class="tarjeta vendedor" aria-label="Datos del vendedor">
          <div class="vendedor-cabecera solo-pc">
            <h2>Datos del vendedor</h2>
            <span class="activo">
              <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M22 10v6M2 10l10-5 10 5-10 5z" /><path d="M6 12v5c3 3 9 3 12 0v-5" /></svg>
              Estudiante
            </span>
          </div>
          <div class="persona">
            <AvatarUsuario :nombre="producto.vendedorNombre" :url="producto.vendedorFotoUrl" :tamano="48" />
            <div>
              <p class="nombre">{{ producto.vendedorNombre || 'Vendedor' }}</p>
              <ReputacionVendedor :datos="producto.vendedorReputacion" />
              <p v-if="publicado" class="sub">Publicado {{ publicado }}</p>
            </div>
          </div>

          <!-- Contactos públicos (solo los que devuelve la API) -->
          <ul v-if="variante === 'disponible' && contactos.length" class="contactos" aria-label="Contactos públicos del vendedor">
            <li v-for="c in contactos" :key="c.tipo + c.texto">
              <span class="tipo">{{ c.nombre }}</span>
              <a v-if="c.enlace" :href="c.enlace" target="_blank" rel="noopener noreferrer">{{ c.texto }}</a>
              <span v-else>{{ c.texto }}</span>
            </li>
          </ul>

          <p class="seguro solo-movil">
            <svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M20 13c0 5-3.5 7.5-7.66 8.95a1 1 0 0 1-.67-.01C7.5 20.5 4 18 4 13V6a1 1 0 0 1 1-1c2 0 4.5-1.2 6.24-2.72a1.17 1.17 0 0 1 1.52 0C14.51 3.81 17 5 19 5a1 1 0 0 1 1 1z" /></svg>
            <span><strong>Entrega presencial en puntos seguros</strong><br />Lugares concurridos del campus universitario</span>
          </p>
        </article>
      </div>
    </div>
  </div>
</template>

<style scoped>
.detalle { --azul: #2563eb; }
.tarjeta { background: var(--cm-superficie); border-radius: 16px; box-shadow: var(--cm-sombra); }
/* Lo que solo aparece en un tamaño de pantalla */
@media (min-width: 768px) { .detalle .solo-movil { display: none !important; } }
@media (max-width: 767px) { .detalle .solo-pc { display: none !important; } }
.visualmente-oculto { position: absolute; width: 1px; height: 1px; overflow: hidden; clip: rect(0 0 0 0); white-space: nowrap; }

/* Barra superior */
.migas { display: flex; align-items: center; flex-wrap: wrap; gap: 0.75rem 1rem; margin-bottom: 1.75rem; padding-bottom: 1rem; border-bottom: 1px solid var(--cm-borde); font-size: 0.9rem; }
.volver { display: inline-flex; align-items: center; gap: 0.45rem; padding: 0.35rem 1rem 0.35rem 0; border: 0; border-right: 1px solid var(--cm-borde);
  background: none; color: var(--azul); font: inherit; font-weight: 600; cursor: pointer; }
.ruta { display: flex; flex-wrap: wrap; align-items: center; gap: 0.4rem; margin: 0; padding: 0; list-style: none; color: var(--cm-texto-suave); min-width: 0; overflow-wrap: anywhere; }
.ruta li + li::before { content: '/'; margin-right: 0.4rem; }
.ruta a { color: var(--cm-texto-suave); text-decoration: none; }
.ruta a:hover { color: var(--cm-primario); }
.ruta [aria-current] { color: var(--cm-texto); font-weight: 600; }
.insignia { display: inline-flex; align-items: center; gap: 0.4rem; padding: 0.25rem 0.75rem; border-radius: 999px; font-size: 0.8rem; font-weight: 600;
  border: 1px solid currentColor; white-space: nowrap; }
.migas .insignia { margin-left: auto; }
.insignia::before { content: ''; width: 7px; height: 7px; border-radius: 50%; background: currentColor; }
.insignia.disponible { color: var(--cm-exito); background: var(--cm-exito-fondo); border-color: #a6e9c1; }
.insignia.vendido { color: #b42318; background: #fef3f2; border-color: #fecdca; }
.insignia.retirado { color: var(--cm-texto-suave); background: var(--cm-campo); }

/* Distribución */
.contenido { display: grid; grid-template-columns: minmax(0, 7fr) minmax(0, 6fr); gap: 2rem; align-items: start; }
.galeria, .lateral { display: grid; gap: 1.5rem; min-width: 0; }
.galeria { gap: 0; }

/* Galería */
.foto-principal { position: relative; aspect-ratio: 4 / 3; border-radius: 16px; overflow: hidden; background: var(--cm-campo); }
.foto-principal img { width: 100%; height: 100%; object-fit: cover; }
.sin-foto { position: absolute; inset: 0; display: grid; place-items: center; color: var(--cm-texto-suave); }
.etiquetas { position: absolute; top: 16px; left: 16px; display: flex; flex-direction: column; align-items: flex-start; gap: 0.5rem; }
.etiqueta { display: inline-flex; align-items: center; gap: 0.4rem; padding: 0.35rem 0.75rem; border-radius: 6px; font-size: 0.8rem; font-weight: 800; }
.etiqueta.dcto { background: #c2410c; color: #fff; letter-spacing: 0.02em; }
.etiqueta.propia { background: var(--azul); color: #fff; border-radius: 999px; text-transform: uppercase; font-size: 0.75rem; }
.etiqueta.vendida { background: #fff; color: #9a3412; border-radius: 999px; text-transform: uppercase; font-size: 0.75rem; }
.etiqueta.vendida i { width: 7px; height: 7px; border-radius: 50%; background: currentColor; }
.contador { position: absolute; right: 16px; bottom: 16px; display: inline-flex; align-items: center; gap: 0.35rem; padding: 0.3rem 0.65rem;
  border-radius: 6px; background: rgba(30, 30, 46, 0.78); color: #fff; font-size: 0.78rem; font-weight: 700; }
.miniaturas { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 0.75rem; margin: 1rem 0 0; padding: 0; list-style: none; }
.miniaturas button { display: block; width: 100%; aspect-ratio: 4 / 3; padding: 0; border: 2px solid var(--cm-borde); border-radius: 10px; overflow: hidden;
  background: var(--cm-campo); cursor: pointer; }
.miniaturas button.activa { border-color: var(--azul); box-shadow: 0 0 0 2px var(--cm-primario-suave); }
.miniaturas img { width: 100%; height: 100%; object-fit: cover; }
.entrega { display: flex; gap: 1rem; margin-top: 1.5rem; padding: 1.25rem 1.5rem; background: #f1f2ff; box-shadow: none; }
.icono-escudo { flex: 0 0 40px; height: 40px; display: grid; place-items: center; border-radius: 10px; background: var(--cm-primario-suave); color: var(--azul); }
.entrega h2 { margin: 0 0 0.35rem; font-size: 1rem; font-weight: 600; }
.entrega p { margin: 0; font-size: 0.85rem; line-height: 1.6; color: var(--cm-texto-suave); }

/* Información */
.info { padding: 1.5rem; min-width: 0; }
.info-cabecera { display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 0.5rem 1rem; }
.categoria { display: inline-flex; align-items: center; gap: 0.4rem; font-size: 0.78rem; font-weight: 700; letter-spacing: 0.04em; text-transform: uppercase; color: var(--azul); overflow-wrap: anywhere; }
.publicado { display: inline-flex; align-items: center; gap: 0.35rem; font-size: 0.85rem; color: var(--cm-texto-suave); white-space: nowrap; }
.info h1 { margin: 0.75rem 0 1rem; font-size: clamp(1.5rem, 3.2vw, 2rem); line-height: 1.2; font-weight: 700; overflow-wrap: anywhere; }
.caja-precio { padding: 1rem 1.1rem; border-radius: 12px; background: #eef0ff; margin-bottom: 1.25rem; }
.precios { display: flex; align-items: baseline; flex-wrap: wrap; gap: 0.25rem 1rem; }
.final { font-size: clamp(1.5rem, 3.4vw, 2.3rem); font-weight: 800; color: var(--azul); line-height: 1.1; overflow-wrap: anywhere; }
.caja-precio.cerrada .final { color: var(--cm-texto); }
.tachado { font-size: 1.1rem; font-weight: 600; color: var(--cm-texto-suave); }
.ahorro { display: inline-block; margin: 0.6rem 0 0; padding: 0.15rem 0.7rem; border-radius: 999px; background: #c2410c; color: #fff; font-size: 0.78rem; font-weight: 700; }

.btn { display: inline-flex; align-items: center; justify-content: center; gap: 0.5rem; min-height: 48px; padding: 0.6rem 1rem; border: 0;
  border-radius: 10px; font: inherit; font-weight: 700; text-decoration: none; cursor: pointer; text-align: center; }
.btn.ancho { width: 100%; }
.btn.primario { background: var(--azul); color: #fff; }
.btn.primario:hover { background: var(--cm-primario-hover); }
.btn.suave { background: #eef0ff; color: var(--cm-primario); }
.btn.suave:hover { background: var(--cm-primario-suave); }
.btn:focus-visible, .volver:focus-visible, .miniaturas button:focus-visible, a:focus-visible { outline: 2px solid var(--cm-foco); outline-offset: 2px; }
.acciones { display: grid; grid-template-columns: 1.4fr 1fr; gap: 0.75rem; }

.sin-contacto, .nota, .cerrada-aviso { display: flex; gap: 0.75rem; align-items: flex-start; padding: 0.9rem 1rem; border-radius: 10px; font-size: 0.88rem; line-height: 1.5; }
.sin-contacto { background: #f4f4fb; color: var(--cm-texto-suave); }
.sin-contacto svg, .nota svg { flex: 0 0 auto; color: var(--azul); margin-top: 1px; }
.sin-contacto strong, .cerrada-aviso strong { display: block; color: var(--cm-texto); }
.sin-contacto p, .cerrada-aviso p { margin: 0.15rem 0 0; }
.nota { margin: 0 0 1rem; background: #f4f4fb; color: var(--cm-texto-suave); }
.cerrada-aviso { margin-bottom: 1rem; border: 1px solid #c2410c; color: #9a3412; background: #fff; }
.cerrada-aviso svg { flex: 0 0 auto; margin-top: 2px; }

hr { margin: 1.5rem 0; border: 0; border-top: 1px solid var(--cm-borde); }
.descripcion h2 { margin: 0 0 0.5rem; font-size: 1.05rem; font-weight: 600; }
.descripcion p { margin: 0; color: var(--cm-texto-suave); line-height: 1.7; white-space: pre-line; overflow-wrap: anywhere; }

/* Vendedor */
.vendedor { padding: 1.5rem; min-width: 0; }
.vendedor-cabecera { display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 0.5rem; margin-bottom: 1rem; }
.vendedor-cabecera h2 { margin: 0; font-size: 0.78rem; font-weight: 700; letter-spacing: 0.06em; text-transform: uppercase; color: var(--cm-texto-suave); }
.activo { display: inline-flex; align-items: center; gap: 0.3rem; padding: 0.15rem 0.6rem; border-radius: 999px; background: var(--cm-primario-suave); color: var(--cm-primario); font-size: 0.75rem; font-weight: 700; }
.persona { display: flex; align-items: center; gap: 1rem; min-width: 0; }
.persona > div { min-width: 0; overflow-wrap: anywhere; }
.nombre { margin: 0; font-size: 1.2rem; font-weight: 700; }
.sub { margin: 0.15rem 0 0; font-size: 0.85rem; color: var(--cm-texto-suave); }
.contactos { display: grid; gap: 0.5rem; margin: 1.25rem 0 0; padding: 0; list-style: none; }
.contactos li { display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 0.35rem 1rem; padding: 0.7rem 0.9rem; border-radius: 10px; background: #f4f4fb; font-size: 0.9rem; }
.contactos .tipo { color: var(--cm-texto-suave); }
.contactos a { color: var(--cm-primario); font-weight: 600; text-decoration: none; overflow-wrap: anywhere; }
.seguro { display: flex; gap: 0.6rem; align-items: flex-start; margin: 1rem 0 0; padding: 0.75rem; border-radius: 10px; background: #eef0ff; font-size: 0.8rem; color: var(--cm-texto-suave); }
.seguro svg { flex: 0 0 auto; color: var(--azul); }
.seguro strong { color: var(--cm-texto); font-size: 0.88rem; }

/* Estados vacío / error */
.vacio { max-width: 640px; margin: 2rem auto; padding: 3rem 2rem; text-align: center; }
.icono-vacio { display: inline-grid; place-items: center; width: 76px; height: 76px; margin-bottom: 1.25rem; border-radius: 16px; background: #eef0ff; color: var(--azul); }
.vacio h1 { margin: 0 0 0.6rem; font-size: 1.6rem; }
.vacio p { margin: 0 auto 1.5rem; max-width: 420px; color: var(--cm-texto-suave); line-height: 1.6; }

/* Esqueleto de carga */
.esqueleto { display: grid; grid-template-columns: minmax(0, 7fr) minmax(0, 6fr); gap: 2rem; }
.bloque { border-radius: 12px; background: linear-gradient(90deg, #ececf8 25%, #f6f6fd 50%, #ececf8 75%); background-size: 200% 100%; animation: brillo 1.2s infinite linear; }
.foto-esq { aspect-ratio: 4 / 3; border-radius: 16px; }
.columna-esq { display: grid; gap: 1rem; align-content: start; }
.linea { height: 16px; }
.linea.corta { width: 40%; }
.linea.larga { height: 36px; width: 85%; }
.precio-esq { height: 90px; }
.boton-esq { height: 48px; }
@keyframes brillo { to { background-position: -200% 0; } }
@media (prefers-reduced-motion: reduce) { .bloque { animation: none; } }

/* Tablet (768 px): acciones apiladas para no apretar botones */
@media (max-width: 960px) {
  .contenido { gap: 1.25rem; }
  .acciones { grid-template-columns: 1fr; }
}

/* Celular (mockup "detalle de producto(movil)") */
@media (max-width: 767px) {
  .migas { margin-bottom: 1rem; padding-bottom: 0; border-bottom: 0; }
  .volver { border-right: 0; padding-right: 0; }
  .contenido, .esqueleto { grid-template-columns: minmax(0, 1fr); gap: 1rem; }
  .lateral { gap: 1rem; }
  .foto-principal { border-radius: 12px; }
  .etiquetas { top: 10px; left: 10px; }
  .contador { right: 10px; bottom: 10px; }
  .miniaturas { gap: 0.5rem; margin-top: 0.6rem; }
  .info, .vendedor { padding: 1.1rem; }
  .categoria { padding: 0.2rem 0.65rem; border-radius: 999px; background: var(--cm-primario-suave); text-transform: none; letter-spacing: 0; font-size: 0.78rem; color: var(--cm-texto); }
  .info h1 { font-size: 1.6rem; margin: 0.75rem 0 0.6rem; }
  .caja-precio { padding: 0; background: none; }
  .precios { flex-direction: column-reverse; align-items: flex-start; gap: 0.1rem; }
  .final { font-size: 1.9rem; }
  .tachado { font-size: 0.95rem; }
  .ahorro { background: #fde2e1; color: #9a3412; border-radius: 6px; }
  .acciones { grid-template-columns: 1fr; }
  .vacio { margin: 1rem 0; padding: 2rem 1.25rem; }
  .vacio h1 { font-size: 1.35rem; }
}
.aviso-flujo { margin: 0 0 1rem; padding: 0.85rem 1rem; border-radius: 10px; background: #eef0fb; color: #2149a4; font-size: 0.9rem; font-weight: 500; }
</style>
