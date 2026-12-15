<script setup>
import { renovarProducto } from '@/services/productosService'
import { BaseButton, BaseAlert } from '@/components/ui'
import ReputacionVendedor from '@/components/ReputacionVendedor.vue'
// S3-T04 · Panel de descuentos del vendedor (HU-11), según
// "panel de vendedor (desktop).png" y "panel de vendedor (movil).png" (Diseno/Sprint3).
// - Solo el dueño ve el panel: se carga con GET /productos/mios, así que una publicación
//   ajena nunca llega a mostrarse (y el backend responde 404 si se intenta igual).
// - Vista previa del precio final con la misma fórmula del backend; el precio base no cambia (CA-11-01).
// - Guardar = PUT /productos/{id}/descuento · Quitar = DELETE. El 422 (p. ej. 110 %) se muestra tal cual (CA-11-02).
// - La lista de interesados y la confirmación de venta del mockup (secciones 02 y 03) son de S3-T07.
import { computed, ref, watch, onMounted } from 'vue'
import { useRoute, useRouter, RouterLink } from 'vue-router'
import { urlImagenAbsoluta } from '@/utils/imagen'
import { listarMisProductos, guardarDescuento, quitarDescuento } from '@/services/descuentosApi'
import {
  PORCENTAJE_MIN,
  PORCENTAJE_MAX,
  leerPorcentaje,
  porcentajeEnRango,
  avisoPorcentaje,
  calcularPrecioFinal,
  formatearCOP,
  tieneDescuento,
  mensajeErrorDescuento,
} from '@/utils/descuentos'

import { obtenerReputacion } from '@/services/perfilService'

const reputacion = ref(null)
const errorReputacion = ref(false)
onMounted(async () => {
  try { reputacion.value = await obtenerReputacion() }
  catch { errorReputacion.value = true }
})

const route = useRoute()
const router = useRouter()

const cargando = ref(true)
const errorCarga = ref('')
const productos = ref([])

const porcentajeTexto = ref('')
const guardando = ref(false)
const quitando = ref(false)
const error = ref('')
const exito = ref('')

const ESTADOS = {
  DISPONIBLE: { texto: 'Publicación activa', clase: 'activa' },
  INACTIVO: { texto: 'Publicación retirada', clase: 'retirada' },
  VENDIDO: { texto: 'Vendido', clase: 'vendida' },
}

const idRuta = computed(() => (route.params.id ? Number(route.params.id) : null))
// Sin id se elige la primera disponible sin redirigir al terminar la carga.
// Así una respuesta tardía no interrumpe la navegación hacia otra pantalla.
const producto = computed(() => {
  if (idRuta.value !== null) return productos.value.find(p => p.id === idRuta.value) ?? null
  return productos.value.find(p => p.estado === 'DISPONIBLE') ?? productos.value[0] ?? null
})
const noEsTuyo = computed(() => !cargando.value && !errorCarga.value && idRuta.value !== null && !producto.value)
const esVendido = computed(() => producto.value?.estado === 'VENDIDO')
const renovando = ref(null)
const avisoRenovacion = ref('')
const falloRenovacion = ref('')
const ocupado = computed(() => guardando.value || quitando.value || renovando.value !== null)
function insignia(p) {
  if (p?.caducado) return { texto: 'Caducada', clase: 'retirada' }
  if (p?.moderado) return { texto: 'Desactivada por moderación', clase: 'retirada' }
  return ESTADOS[p?.estado] ?? { texto: p?.estado, clase: '' }
}
const estado = computed(() => insignia(producto.value))
const dias = p => Math.max(0, Math.ceil((Date.parse(p.fechaCaducidad) - Date.now()) / 86400000))

async function renovar(p) {
  if (ocupado.value) return
  renovando.value = p.id
  avisoRenovacion.value = falloRenovacion.value = ''
  try {
    reemplazar(await renovarProducto(p.id))
    avisoRenovacion.value = 'Publicación renovada · ' + p.titulo
  } catch (e) {
    if (!manejarAcceso(e)) falloRenovacion.value = e.datos?.mensaje || 'No pudimos renovar la publicación.'
  } finally {
    renovando.value = null
  }
}

// ---- Vista previa en tiempo real -----------------------------------------
const porcentaje = computed(() => leerPorcentaje(porcentajeTexto.value))
const previaValida = computed(() => porcentajeEnRango(porcentaje.value))
const aviso = computed(() => avisoPorcentaje(porcentajeTexto.value))
const precioPrevia = computed(() =>
  producto.value ? calcularPrecioFinal(producto.value.precio, previaValida.value ? porcentaje.value : null) : 0
)

// Si la foto no carga (archivo borrado del servidor), se muestra el icono en su lugar sin bucles infinitos.
const imagenesRotas = ref(new Set())
const urlImagen = (p) => {
  const ruta = p?.imagenPrincipal
  if (!ruta || imagenesRotas.value.has(p.id)) return ''
  return urlImagenAbsoluta(ruta)
}
function imagenRota(p) {
  if (!p || imagenesRotas.value.has(p.id)) return
  imagenesRotas.value = new Set(imagenesRotas.value).add(p.id)
}

// ---- Carga ---------------------------------------------------------------
async function cargar() {
  cargando.value = true
  errorCarga.value = ''
  try {
    productos.value = await listarMisProductos()
  } catch (e) {
    if (e.status === 401) return router.push({ path: '/login', query: { redirect: route.fullPath } })
    errorCarga.value = mensajeErrorDescuento(e)
  } finally {
    cargando.value = false
  }
}

onMounted(cargar)

// Al cambiar de publicación: el campo muestra el descuento guardado y se limpian los mensajes.
watch(
  () => producto.value?.id,
  () => {
    porcentajeTexto.value = tieneDescuento(producto.value) ? String(producto.value.descuentoPorcentaje) : ''
    error.value = ''
    exito.value = ''
  },
  { immediate: true }
)

function reemplazar(actualizado) {
  productos.value = productos.value.map((p) => (p.id === actualizado.id ? { ...p, ...actualizado } : p))
}

/** 401 → login · 404 → la publicación ya no es tuya o no existe. Devuelve true si redirigió. */
function manejarAcceso(e) {
  if (e.status === 401) {
    router.push({ path: '/login', query: { redirect: route.fullPath } })
    return true
  }
  return false
}

// ---- Guardar y quitar -------------------------------------------------------
async function guardar() {
  if (!producto.value || ocupado.value || esVendido.value) return
  error.value = ''
  exito.value = ''
  const p = porcentaje.value
  // Vacío o con decimales no se envía (el backend respondería 400 de formato).
  // Un entero fuera de rango SÍ se envía: el backend responde 422 y se muestra su mensaje.
  if (p === null) {
    error.value = aviso.value
    return
  }
  guardando.value = true
  try {
    const actualizado = await guardarDescuento(producto.value.id, p)
    reemplazar(actualizado)
    porcentajeTexto.value = String(actualizado.descuentoPorcentaje ?? p)
    exito.value = `Descuento del ${actualizado.descuentoPorcentaje ?? p} % guardado. Precio final: ${formatearCOP(actualizado.precioFinal)}.`
  } catch (e) {
    if (!manejarAcceso(e)) {
      if (e?.status === 409 && e?.datos?.codigo === 'PRODUCTO_YA_VENDIDO') {
        reemplazar({ id: producto.value.id, estado: 'VENDIDO' })
      }
      error.value = mensajeErrorDescuento(e)
    }
  } finally {
    guardando.value = false
  }
}

async function quitar() {
  if (!producto.value || ocupado.value || esVendido.value || !tieneDescuento(producto.value)) return
  error.value = ''
  exito.value = ''
  quitando.value = true
  try {
    await quitarDescuento(producto.value.id)
    productos.value = await listarMisProductos()
    porcentajeTexto.value = ''
    exito.value = `Descuento retirado. El precio vuelve a ${formatearCOP(producto.value.precio)}.`
  } catch (e) {
    if (!manejarAcceso(e)) {
      if (e?.status === 409 && e?.datos?.codigo === 'PRODUCTO_YA_VENDIDO') {
        reemplazar({ id: producto.value.id, estado: 'VENDIDO' })
      } else if (e?.status === 404 && e?.datos?.codigo === 'DESCUENTO_NO_ENCONTRADO') {
        reemplazar({ id: producto.value.id, descuentoPorcentaje: null, precioFinal: producto.value.precio })
        porcentajeTexto.value = ''
      }
      error.value = mensajeErrorDescuento(e)
    }
  } finally {
    quitando.value = false
  }
}
</script>

<template>
  <div class="panel">
    <nav class="migas" aria-label="Ruta de navegación">
      <RouterLink :to="{ name: 'catalogo' }" class="volver">
        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M19 12H5" /><path d="m12 19-7-7 7-7" /></svg>
        Volver al catálogo
      </RouterLink>
      <template v-if="producto && !esVendido">
        <span aria-hidden="true">/</span>
        <RouterLink :to="{ name: 'editar-producto', params: { id: producto.id } }">Editar publicación</RouterLink>
      </template>
    </nav>

    <section aria-label="Mi reputación">
      <strong>Mi reputación</strong>
      <ReputacionVendedor :datos="reputacion" />
      <p v-if="errorReputacion" role="status">No se pudo consultar tu reputación.</p>
    </section>

    <p v-if="cargando" class="estado" role="status">Cargando tus publicaciones…</p>

    <div v-else-if="errorCarga" class="tarjeta aviso" role="alert">
      <h1>No pudimos cargar tus publicaciones</h1>
      <p>{{ errorCarga }}</p>
      <button type="button" class="btn primario" @click="cargar">Reintentar</button>
    </div>

    <div v-else-if="!productos.length" class="tarjeta aviso">
      <h1>Aún no tienes publicaciones</h1>
      <p>Publica un producto para poder ponerle un descuento.</p>
      <RouterLink :to="{ name: 'nuevo-producto' }" class="btn primario">Publicar producto</RouterLink>
    </div>

    <div v-else-if="noEsTuyo" class="tarjeta aviso" role="alert">
      <h1>Esta publicación no está entre las tuyas</h1>
      <p>Solo el dueño de un producto puede gestionar su descuento.</p>
      <RouterLink :to="{ name: 'panel-vendedor' }" class="btn primario">Ver mis publicaciones</RouterLink>
    </div>

    <template v-else-if="producto">
      <header class="encabezado">
        <div class="titulos">
          <p class="eyebrow">Gestión de publicación · Comunidad abierta</p>
          <h1>Panel del Vendedor — Gestión de Publicación</h1>
          <p class="sub">Administra los descuentos promocionales de tus publicaciones y revisa el precio final antes de guardarlo.</p>
        </div>

        <article class="tarjeta resumen" aria-label="Publicación seleccionada">
          <div class="miniatura">
            <img v-if="urlImagen(producto)" :src="urlImagen(producto)" :alt="producto.titulo" loading="lazy" @error="imagenRota(producto)" />
            <span v-else aria-hidden="true">🛍️</span>
          </div>
          <div class="resumen-datos">
            <div class="resumen-fila">
              <span class="insignia" :class="estado.clase">{{ estado.texto }}</span>
              <span class="codigo">ID #CM-{{ producto.id }}</span>
            </div>
            <h2>{{ producto.titulo }}</h2>
            <p>Unidades restantes: {{ producto.cantidad }}</p>
            <p class="base">Precio base: <strong>{{ formatearCOP(producto.precio) }}</strong></p>
          </div>
        </article>
      </header>

      <div class="cuerpo">
        <form class="tarjeta descuento" novalidate aria-labelledby="titulo-descuento" @submit.prevent="guardar">
          <div class="descuento-cabecera">
            <div>
              <p class="eyebrow">01 / Control de precio (HU-11)</p>
              <h2 id="titulo-descuento">Panel de Gestión de Descuento</h2>
              <p class="sub-movil">Atrae compradores más rápido</p>
            </div>
            <span class="icono-etiqueta" aria-hidden="true">
              <svg viewBox="0 0 24 24" width="22" height="22" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M12.586 2.586A2 2 0 0 0 11.172 2H4a2 2 0 0 0-2 2v7.172a2 2 0 0 0 .586 1.414l8.704 8.704a2.426 2.426 0 0 0 3.42 0l6.58-6.58a2.426 2.426 0 0 0 0-3.42z" /><circle cx="7.5" cy="7.5" r=".5" fill="currentColor" /></svg>
            </span>
          </div>

          <p v-if="esVendido" class="nota" role="status">Este producto ya fue vendido: su descuento no se puede cambiar.</p>
          <p v-else-if="producto.moderado" class="nota" role="status">
            Esta publicación fue desactivada por moderación: el descuento solo volverá a verse si un administrador la reactiva.
          </p>
          <p v-else-if="producto.estado === 'INACTIVO'" class="nota" role="status">
            Esta publicación está retirada: el descuento se verá cuando vuelva a estar disponible.
          </p>

          <label for="porcentaje">Porcentaje de descuento</label>
          <div class="campo-porcentaje" :class="{ mal: error }">
            <input
              id="porcentaje"
              v-model="porcentajeTexto"
              inputmode="numeric"
              autocomplete="off"
              placeholder="20"
              :disabled="ocupado || esVendido"
              :aria-invalid="!!error"
              aria-describedby="ayuda-porcentaje"
            />
            <span aria-hidden="true">%</span>
          </div>
          <p id="ayuda-porcentaje" class="ayuda" :class="{ advertencia: aviso && porcentajeTexto.trim() }">
            {{ aviso || `Ingresa un valor entero entre ${PORCENTAJE_MIN} % y ${PORCENTAJE_MAX} % para actualizar la vista previa.` }}
          </p>

          <div class="previa" aria-live="polite">
            <div class="previa-cabecera">
              <span>Vista previa en tiempo real</span>
              <span v-if="previaValida" class="insignia-desc">-{{ porcentaje }}%</span>
            </div>
            <div class="precios">
              <strong class="final">{{ formatearCOP(precioPrevia) }}</strong>
              <s v-if="previaValida" class="tachado">{{ formatearCOP(producto.precio) }}</s>
            </div>
            <p v-if="tieneDescuento(producto)" class="guardado">
              Guardado ahora: {{ producto.descuentoPorcentaje }} % · precio final {{ formatearCOP(producto.precioFinal) }}
            </p>
            <p v-else class="guardado">Sin descuento guardado: se vende a precio base.</p>
          </div>

          <p v-if="error" class="alerta" role="alert">{{ error }}</p>
          <p v-if="exito" class="exito" role="status">{{ exito }}</p>

          <div class="acciones">
            <button type="submit" class="btn primario" :disabled="ocupado || esVendido">
              <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><circle cx="12" cy="12" r="10" /><path d="m9 12 2 2 4-4" /></svg>
              {{ guardando ? 'Guardando…' : 'Guardar descuento' }}
            </button>
            <button type="button" class="btn secundario" :disabled="ocupado || esVendido || !tieneDescuento(producto)" @click="quitar">
              {{ quitando ? 'Quitando…' : 'Quitar descuento' }}
            </button>
          </div>
        </form>

        <!-- S3-T07 (E06) agrega aquí la lista de interesados y la confirmación de venta. -->
        <section class="tarjeta lista" aria-labelledby="titulo-lista">
          <div class="lista-cabecera">
            <div>
              <p class="eyebrow">02 / Tus publicaciones</p>
              <h2 id="titulo-lista">Elige qué publicación gestionar</h2>
            </div>
            <span class="contador">{{ productos.length }} {{ productos.length === 1 ? 'publicación' : 'publicaciones' }}</span>
          </div>
          <BaseAlert v-if="avisoRenovacion" tipo="exito">{{ avisoRenovacion }}</BaseAlert>
          <BaseAlert v-if="falloRenovacion" tipo="error">{{ falloRenovacion }}</BaseAlert>
          <ul>
            <li v-for="p in productos" :key="p.id">
              <RouterLink :to="{ name: 'panel-vendedor', params: { id: p.id } }" class="item"
                          :class="{ actual: p.id === producto.id }" :aria-current="p.id === producto.id ? 'page' : undefined">
                <span class="item-foto">
                  <img v-if="urlImagen(p)" :src="urlImagen(p)" alt="" loading="lazy" @error="imagenRota(p)" />
                  <span v-else aria-hidden="true">🛍️</span>
                </span>
                <span class="item-datos">
                  <strong>{{ p.titulo }}</strong>
                  <span>Unidades restantes: {{ p.cantidad }}</span>
                  <span class="item-precio">
                    {{ formatearCOP(p.precioFinal ?? p.precio) }}
                    <span v-if="tieneDescuento(p)" class="insignia-desc">-{{ p.descuentoPorcentaje }}%</span>
                  </span>
                </span>
                <span class="insignia" :class="insignia(p).clase">{{ insignia(p).texto }}</span>
              </RouterLink>
              <div v-if="p.caducado || p.estado === 'DISPONIBLE'" class="vigencia">
                <span v-if="!p.caducado && p.fechaCaducidad" :class="{ urgente: dias(p) <= 7 }">
                  Vence en {{ dias(p) }} {{ dias(p) === 1 ? 'día' : 'días' }}
                </span>
                <BaseButton size="xs" :variant="p.caducado ? 'primary' : 'secondary'" :loading="renovando === p.id"
                            :disabled="ocupado" @click="renovar(p)">
                  {{ p.caducado ? 'Renovar publicación' : 'Renovar' }}
                </BaseButton>
              </div>
            </li>
          </ul>
        </section>
      </div>
    </template>
  </div>
</template>

<style scoped>
.vigencia { display: flex; align-items: center; flex-wrap: wrap; justify-content: end; gap: var(--cm-esp-sm); padding-block: var(--cm-esp-sm); font-size: var(--cm-body-md); }
.urgente { color: var(--cm-error); font-weight: 700; }
.panel {
  width: 100%; max-width: 1240px; margin: 0 auto; padding: 2rem 1.5rem 3rem; box-sizing: border-box;
  font-family: var(--cm-fuente); color: var(--cm-texto);
}
.tarjeta { background: var(--cm-superficie); border-radius: 12px; box-shadow: var(--cm-sombra); }
.estado { text-align: center; color: var(--cm-texto-suave); }
.aviso { max-width: 480px; margin: 2rem auto; padding: 2rem; text-align: center; }
.aviso h1 { font-size: 1.35rem; margin: 0 0 0.5rem; }
.aviso p { color: var(--cm-texto-suave); margin: 0 0 1.25rem; }

/* Migas */
.migas { display: flex; align-items: center; flex-wrap: wrap; gap: 0.5rem 0.75rem; margin-bottom: 1.5rem; font-size: 0.9rem; color: var(--cm-texto-suave); }
.migas a { color: var(--cm-texto); text-decoration: none; }
.migas a:hover { color: var(--cm-primario); }
.volver { display: inline-flex; align-items: center; gap: 0.5rem; padding: 0.45rem 1rem; border-radius: 8px;
  background: var(--cm-superficie); box-shadow: 0 1px 4px rgba(40, 43, 81, 0.08); color: var(--cm-primario) !important; }

/* Encabezado */
.encabezado { display: grid; grid-template-columns: minmax(0, 1fr) minmax(0, 460px); gap: 2rem; align-items: start; margin-bottom: 2rem; }
.eyebrow { margin: 0 0 0.4rem; font-size: 0.75rem; font-weight: 700; letter-spacing: 0.06em; text-transform: uppercase; color: var(--cm-primario); }
h1 { margin: 0 0 0.6rem; font-size: 2rem; line-height: 1.2; font-weight: 800; }
.sub { margin: 0; max-width: 640px; font-size: 1.05rem; color: var(--cm-texto-suave); line-height: 1.5; }

.resumen { display: flex; gap: 1rem; align-items: center; padding: 1rem 1.25rem; }
.miniatura { flex: 0 0 72px; height: 64px; border-radius: 8px; overflow: hidden; display: grid; place-items: center;
  background: var(--cm-campo); font-size: 1.75rem; }
.miniatura img { width: 100%; height: 100%; object-fit: cover; }
.resumen-datos { min-width: 0; }
.resumen-fila { display: flex; align-items: center; justify-content: space-between; flex-wrap: wrap; gap: 0.5rem 0.75rem; }
.resumen h2 { margin: 0.35rem 0 0.25rem; font-size: 1.15rem; font-weight: 700; overflow-wrap: anywhere; }
.base { margin: 0; font-size: 0.9rem; color: var(--cm-texto-suave); }
.base strong { color: var(--cm-texto); }
.codigo { font-size: 0.75rem; font-weight: 600; color: var(--cm-texto-suave); white-space: nowrap; }

.insignia { display: inline-flex; align-items: center; gap: 0.3rem; padding: 0.15rem 0.6rem; border-radius: 999px;
  font-size: 0.72rem; font-weight: 600; border: 1px solid var(--cm-primario); color: var(--cm-primario); white-space: nowrap; }
.insignia.activa::before { content: ''; width: 6px; height: 6px; border-radius: 50%; background: currentColor; }
.insignia.retirada { border-color: var(--cm-texto-suave); color: var(--cm-texto-suave); }
.insignia.vendida { border-color: var(--cm-exito); color: var(--cm-exito); background: var(--cm-exito-fondo); }
.insignia-desc { display: inline-block; padding: 0.1rem 0.55rem; border-radius: 999px; border: 1px solid #c2410c;
  color: #c2410c; background: #fff7ed; font-size: 0.78rem; font-weight: 700; }

/* Cuerpo: descuento a la izquierda, publicaciones a la derecha */
.cuerpo { display: grid; grid-template-columns: minmax(0, 5fr) minmax(0, 7fr); gap: 1.5rem; align-items: start; }
.descuento, .lista { padding: 1.5rem; }
.descuento-cabecera, .lista-cabecera { display: flex; justify-content: space-between; align-items: flex-start; flex-wrap: wrap; gap: 0.75rem 1rem; margin-bottom: 1.5rem; }
.descuento h2, .lista h2 { margin: 0; font-size: 1.3rem; font-weight: 600; }
.sub-movil { display: none; }
.icono-etiqueta { flex: 0 0 auto; width: 40px; height: 40px; display: grid; place-items: center; border-radius: 8px;
  background: var(--cm-primario-suave); color: var(--cm-primario); }

label { display: block; margin-bottom: 0.5rem; font-weight: 600; font-size: 0.95rem; }
.campo-porcentaje { display: flex; align-items: center; border: 1px solid #c6c8dc; border-radius: 8px; background: var(--cm-superficie); }
.campo-porcentaje:focus-within { border-color: var(--cm-primario); box-shadow: 0 0 0 3px var(--cm-primario-suave); }
.campo-porcentaje.mal { border-color: var(--cm-error); }
.campo-porcentaje input { flex: 1; min-width: 0; border: 0; background: transparent; padding: 0.85rem 1rem;
  font: 500 1.1rem var(--cm-fuente); color: var(--cm-texto); outline: none; }
.campo-porcentaje span { padding: 0 1rem; color: var(--cm-texto-suave); font-weight: 600; }
.ayuda { margin: 0.4rem 0 1.25rem; font-size: 0.8rem; color: var(--cm-texto-suave); }
.ayuda.advertencia { color: #b45309; }

.previa { padding: 1rem 1rem 0.85rem; border-radius: 10px; background: var(--cm-campo); margin-bottom: 1.25rem; }
.previa-cabecera { display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 0.4rem; font-size: 0.85rem; color: var(--cm-texto-suave); }
.precios { display: flex; align-items: baseline; flex-wrap: wrap; gap: 0.25rem 1rem; margin-top: 0.4rem; }
.final { font-size: 1.85rem; font-weight: 800; overflow-wrap: anywhere; }
.tachado { color: var(--cm-texto-suave); font-size: 1rem; }
.guardado { margin: 0.5rem 0 0; font-size: 0.78rem; color: var(--cm-texto-suave); }

.nota { margin: 0 0 1.25rem; padding: 0.75rem 1rem; border-radius: 8px; background: var(--cm-primario-suave); color: #2149a4; font-size: 0.88rem; }
.alerta { margin: 0 0 1rem; padding: 0.75rem 1rem; border-radius: 8px; background: #fde8e8; color: var(--cm-error); border: 1px solid var(--cm-error); font-size: 0.9rem; font-weight: 500; }
.exito { margin: 0 0 1rem; padding: 0.75rem 1rem; border-radius: 8px; background: var(--cm-exito-fondo); color: var(--cm-exito); font-size: 0.9rem; font-weight: 500; }

.acciones { display: grid; grid-template-columns: 1fr 1fr; gap: 0.6rem; }
.btn { display: inline-flex; align-items: center; justify-content: center; gap: 0.45rem; min-height: 46px; padding: 0.65rem 1rem;
  border-radius: 8px; border: 1px solid transparent; font: 600 0.95rem var(--cm-fuente); text-decoration: none; cursor: pointer; text-align: center; }
.btn.primario { background: #2563eb; color: #fff; }
.btn.primario:hover:not(:disabled) { background: var(--cm-primario-hover); }
.btn.secundario { background: var(--cm-superficie); color: #44507a; border-color: #c6c8dc; }
.btn.secundario:hover:not(:disabled) { border-color: var(--cm-primario); color: var(--cm-primario); }
.btn:disabled { opacity: 0.55; cursor: not-allowed; }
.btn:focus-visible, .item:focus-visible, .migas a:focus-visible { outline: 2px solid var(--cm-foco); outline-offset: 2px; }

/* Lista de publicaciones */
.contador { padding: 0.2rem 0.7rem; border-radius: 999px; border: 1px solid var(--cm-primario); color: var(--cm-primario);
  font-size: 0.75rem; font-weight: 600; white-space: nowrap; }
.lista ul { list-style: none; margin: 0; padding: 0; display: grid; gap: 0.75rem; }
.item { display: grid; grid-template-columns: 48px minmax(0, 1fr) auto; align-items: center; gap: 1rem; padding: 0.85rem 1rem;
  border-radius: 10px; background: var(--cm-campo); border: 2px solid transparent; color: var(--cm-texto); text-decoration: none; }
.item:hover { border-color: var(--cm-borde); }
.item.actual { border-color: var(--cm-primario); background: var(--cm-primario-suave); }
.item-foto { width: 48px; height: 48px; border-radius: 10px; overflow: hidden; display: grid; place-items: center; background: var(--cm-superficie); }
.item-foto img { width: 100%; height: 100%; object-fit: cover; }
.item-datos { min-width: 0; display: grid; gap: 0.2rem; }
.item-datos strong { font-size: 1rem; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.item-precio { display: flex; align-items: center; gap: 0.5rem; font-size: 0.85rem; color: var(--cm-texto-suave); }

/* Tablet */
@media (max-width: 1024px) {
  .encabezado { grid-template-columns: minmax(0, 1fr); gap: 1.25rem; }
  .cuerpo { grid-template-columns: minmax(0, 1fr); }
}

/* Celular (mockup de 390 px / 360 px) */
@media (max-width: 767px) {
  .panel { padding: 0.25rem 0 1.5rem; }
  .migas { margin-bottom: 1rem; }
  .titulos { display: none; } /* el mockup móvil arranca directo con la tarjeta del producto */
  .encabezado { margin-bottom: 1rem; }
  /* Tarjeta del producto como en el mockup: insignia arriba, foto a la izquierda, título y precio base a la derecha */
  .resumen { display: grid; grid-template-columns: 80px minmax(0, 1fr); grid-template-areas: 'fila fila' 'foto titulo' 'foto base'; grid-template-rows: auto 1fr auto; gap: 0.25rem 1rem; padding: 1rem; }
  .resumen-datos { display: contents; }
  .resumen-fila { grid-area: fila; }
  .miniatura { grid-area: foto; width: 80px; height: 80px; }
  .resumen-fila { margin-bottom: 0.5rem; }
  .resumen h2 { grid-area: titulo; font-size: 1.15rem; margin: 0; }
  .base { grid-area: base; }
  .insignia.activa { background: var(--cm-primario-suave); border-color: transparent; }
  .migas { font-size: 0.85rem; }
  .migas a { white-space: nowrap; }

  .descuento { background: var(--cm-campo); box-shadow: none; padding: 1rem; }
  .descuento-cabecera { flex-direction: row-reverse; justify-content: flex-end; align-items: center; margin-bottom: 1rem; gap: 0.75rem; }
  .descuento .eyebrow { display: none; }
  .descuento h2 { font-size: 1.05rem; font-weight: 700; }
  .sub-movil { display: block; margin: 0.1rem 0 0; font-size: 0.8rem; color: var(--cm-texto-suave); }
  .campo-porcentaje { border-color: transparent; }
  .campo-porcentaje input { font-size: 1.25rem; font-weight: 700; }
  .campo-porcentaje span { color: var(--cm-primario); font-size: 1.2rem; }
  .previa { background: var(--cm-superficie); }
  .previa-cabecera span:first-child { text-transform: uppercase; letter-spacing: 0.05em; font-size: 0.72rem; font-weight: 600; }
  .final { font-size: 1.5rem; color: var(--cm-primario); }
  .precios { flex-direction: column; gap: 0.2rem; }
  .btn.secundario { background: var(--cm-secundario-fondo); border-color: transparent; color: var(--cm-texto); }

  .lista { padding: 1rem; }
  .lista .eyebrow { display: none; }
  .lista h2 { font-size: 1.1rem; }
  .item { grid-template-columns: 44px minmax(0, 1fr); gap: 0.75rem; }
  .item > .insignia { grid-column: 2; justify-self: start; }
}

@media (max-width: 520px) {
  .acciones { grid-template-columns: 1fr; }
}
</style>
