<script setup>
import { cantidadValida, condicionesProducto } from '@/utils/productos'
import { computed, ref, reactive, onMounted, onBeforeUnmount } from 'vue'
import { useRouter } from 'vue-router'
import { listarCategorias, crearProducto } from '@/services/productosApi'
import { MAX_IMAGENES_POR_PRODUCTO, validarImagen, TIPOS_IMAGEN_PERMITIDOS } from '@/utils/imagen'

const router = useRouter()

const form = reactive({ titulo: '', descripcion: '', categoriaId: '', precio: '', cantidad: 1, condicion: '' })
const fotos = ref([])
const vistaImagen = computed(() => fotos.value[0]?.url)
const selectorImagen = ref(null)
const arrastrando = ref(false)
const errores = reactive({})
const errorGeneral = ref('')
const enviando = ref(false)

const categorias = ref([])
const cargandoCategorias = ref(true)
const errorCategorias = ref(false)
const categoriaPrevia = computed(() => categorias.value.find(c => c.id === form.categoriaId)?.nombre)
const moneda = new Intl.NumberFormat('es-CO', { maximumFractionDigits: 2 })
const precioPrevio = computed(() => moneda.format(Number(form.precio) || 0))

async function cargarCategorias() {
  cargandoCategorias.value = true
  errorCategorias.value = false
  try {
    categorias.value = await listarCategorias()
  } catch {
    errorCategorias.value = true
  } finally {
    cargandoCategorias.value = false
  }
}
onMounted(cargarCategorias)

onBeforeUnmount(() => fotos.value.forEach(foto => URL.revokeObjectURL(foto.url)))

function quitarFoto(indice) {
  const [foto] = fotos.value.splice(indice, 1)
  URL.revokeObjectURL(foto.url)
  delete errores.imagen
}

function seleccionarImagenes(lista) {
  if (enviando.value || !lista?.length) return
  if (fotos.value.length + lista.length > MAX_IMAGENES_POR_PRODUCTO) {
    errores.imagen = `Puedes subir hasta ${MAX_IMAGENES_POR_PRODUCTO} fotos.`
    return
  }
  const archivos = Array.from(lista)
  const error = archivos.map(validarImagen).find(Boolean)
  if (error) {
    errores.imagen = error
    return
  }
  delete errores.imagen
  for (const archivo of archivos) fotos.value.push({ archivo, url: URL.createObjectURL(archivo) })
}

function alElegirImagen(evento) {
  seleccionarImagenes(evento.target.files)
  evento.target.value = ''
}

function alSoltarImagen(evento) {
  arrastrando.value = false
  seleccionarImagenes(evento.dataTransfer.files)
}

function validar() {
  for (const campo of ['titulo', 'descripcion', 'categoriaId', 'precio', 'cantidad', 'condicion']) delete errores[campo]
  if (!form.titulo.trim()) errores.titulo = 'El título no puede estar vacío ni tener solo espacios.'
  else if (form.titulo.trim().length > 150) errores.titulo = 'El título no puede superar 150 caracteres.'
  if (!form.descripcion.trim()) errores.descripcion = 'La descripción no puede estar vacía ni tener solo espacios.'
  if (!form.categoriaId) errores.categoriaId = 'Selecciona una categoría.'
  if (!form.condicion) errores.condicion = 'Indica si el producto es nuevo o usado.'
  if (!cantidadValida(form.cantidad)) errores.cantidad = 'Ingresa una cantidad entera entre 1 y 999.'
  const precio = String(form.precio).trim()
  if (!precio) errores.precio = 'El precio es obligatorio.'
  else if (!/^\d+(\.\d{1,2})?$/.test(precio) || Number(precio) <= 0)
    errores.precio = 'Ingresa un precio numérico mayor que cero.'
  if (!fotos.value.length) errores.imagen ||= 'Selecciona al menos una imagen.'
  else delete errores.imagen
  return Object.keys(errores).length === 0
}

// El backend responde { mensaje } sin indicar el campo: lo deducimos del texto.
function campoDe(mensaje) {
  const m = mensaje.toLowerCase()
  if (m.includes('título') || m.includes('titulo')) return 'titulo'
  if (m.includes('descripci')) return 'descripcion'
  if (m.includes('categor')) return 'categoriaId'
  if (m.includes('cantidad')) return 'cantidad'
  if (m.includes('precio')) return 'precio'
  if (m.includes('imagen') || m.includes('archivo') || m.includes('formato no permitido')) return 'imagen'
  return null
}

async function publicar() {
  if (enviando.value) return // evita publicaciones duplicadas
  errorGeneral.value = ''
  if (!validar()) return
  enviando.value = true
  try {
    await crearProducto({
      titulo: form.titulo.trim(),
      descripcion: form.descripcion.trim(),
      categoriaId: Number(form.categoriaId),
      cantidad: form.cantidad,
      condicion: form.condicion || null,
      precio: Number(String(form.precio).trim()),
    }, fotos.value.map(foto => foto.archivo))
    router.push({ path: '/catalogo', query: { publicado: '1' } })
  } catch (e) {
    if (e.status === 401) {
      router.push({ path: '/login', query: { redirect: '/productos/nuevo' } })
    } else if (e.status === 403) {
      errorGeneral.value = e.message || 'Tu cuenta debe estar activa para publicar.'
    } else if (e.status === 400 || e.status === 413 || e.status === 422) {
      const campo = campoDe(e.message)
      if (campo) errores[campo] = e.message
      else errorGeneral.value = e.message
    } else {
      errorGeneral.value = e.message
    }
  } finally {
    enviando.value = false
  }
}
</script>

<template>
  <main class="nuevo">
    <form class="tarjeta" novalidate @submit.prevent="publicar">
      <h1>Publicar un producto en el campus</h1>
      <p class="sub">Completa los detalles técnicos y de estado para que otros estudiantes encuentren tu artículo.</p>

      <div v-if="errorGeneral" class="alerta" role="alert">{{ errorGeneral }}</div>

      <div class="campo">
        <label for="titulo">Título del producto <span class="rq">*</span></label>
        <input id="titulo" v-model="form.titulo" :class="{ mal: errores.titulo }" :disabled="enviando"
               placeholder="Ej. Calculadora Científica Casio fx-991LAX casi nueva" />
        <p v-if="errores.titulo" class="error">{{ errores.titulo }}</p>
        <p v-else class="ayuda">Sé específico: incluye marca, modelo o edición.</p>
      </div>

      <div class="fila">
        <div class="campo">
          <label for="categoria">Categoría <span class="rq">*</span></label>
          <select id="categoria" v-model="form.categoriaId" :class="{ mal: errores.categoriaId }"
                  :disabled="enviando || cargandoCategorias || errorCategorias">
            <option value="" disabled>
              {{ cargandoCategorias ? 'Cargando categorías…' : errorCategorias ? 'No se pudieron cargar' : 'Selecciona una categoría' }}
            </option>
            <option v-for="c in categorias" :key="c.id" :value="c.id">{{ c.nombre }}</option>
          </select>
          <p v-if="errorCategorias" class="error">
            No se pudieron cargar las categorías.
            <button type="button" class="enlace" @click="cargarCategorias">Reintentar</button>
          </p>
          <p v-else-if="errores.categoriaId" class="error">{{ errores.categoriaId }}</p>
        </div>
        <div class="campo">
          <label for="precio">Precio (COP) <span class="rq">*</span></label>
          <input id="precio" v-model="form.precio" inputmode="decimal" :class="{ mal: errores.precio }"
                 :disabled="enviando" placeholder="$ Ej. 85000" />
          <p v-if="errores.precio" class="error">{{ errores.precio }}</p>
        </div>
      </div>

      <div class="campo">
        <label for="condicion">Condición del producto <span class="rq">*</span></label>
        <select id="condicion" v-model="form.condicion" :disabled="enviando" required
                :class="{ mal: errores.condicion }" :aria-invalid="!!errores.condicion"
                :aria-describedby="errores.condicion ? 'condicion-error' : undefined" @change="delete errores.condicion">
          <option value="" disabled>Selecciona una opción</option>
          <option v-for="(texto, clave) in condicionesProducto" :key="clave" :value="clave">{{ texto }}</option>
        </select>
        <p v-if="errores.condicion" id="condicion-error" class="error" role="alert">{{ errores.condicion }}</p>
      </div>

      <div class="campo">
        <label for="cantidad">Cantidad disponible</label>
        <input id="cantidad" v-model.number="form.cantidad" type="number" min="1" max="999" step="1" required
          :disabled="enviando" :class="{ mal: errores.cantidad }" :aria-invalid="!!errores.cantidad"
          :aria-describedby="errores.cantidad ? 'cantidad-error' : undefined" />
        <p v-if="errores.cantidad" id="cantidad-error" role="alert" class="error">{{ errores.cantidad }}</p>
      </div>

      <div class="campo">
        <label for="descripcion">Descripción <span class="rq">*</span></label>
        <textarea id="descripcion" v-model="form.descripcion" rows="4" :class="{ mal: errores.descripcion }"
                  :disabled="enviando"
                  placeholder="Describe el estado físico, tiempo de uso, accesorios incluidos y puntos de entrega en el campus…" />
        <p v-if="errores.descripcion" class="error">{{ errores.descripcion }}</p>
      </div>

      <div class="campo">
        <label for="imagen">Fotografía del producto <span class="rq">*</span></label>
        <p id="imagen-formatos" class="ayuda">JPG, PNG o WEBP · Máximo 5 MB</p>
        <input id="imagen" ref="selectorImagen" type="file" multiple :accept="TIPOS_IMAGEN_PERMITIDOS.join(',')"
               hidden :disabled="enviando" @change="alElegirImagen" />
        <button type="button" class="zona-imagen" :class="{ arrastrando, mal: errores.imagen }"
                :disabled="enviando" :aria-describedby="errores.imagen ? 'imagen-formatos imagen-error' : 'imagen-formatos'"
                @click="selectorImagen.click()" @dragover.prevent="arrastrando = !enviando"
                @dragleave="arrastrando = false" @drop.prevent="alSoltarImagen">
          <strong>{{ fotos.length ? 'Añadir fotos' : 'Seleccionar imágenes' }}</strong>
          <span>O arrastra y suelta aquí</span>
        </button>
        <p class="ayuda" aria-live="polite">{{ fotos.length }} de {{ MAX_IMAGENES_POR_PRODUCTO }} fotos</p>
        <div class="miniaturas">
          <div v-for="(foto, i) in fotos" :key="foto.url">
            <img :src="foto.url" :alt="foto.archivo.name" />
            <strong v-if="i === 0">Portada</strong>
            <button type="button" :disabled="enviando" :aria-label="`Quitar foto ${i + 1}`" @click="quitarFoto(i)">Quitar</button>
          </div>
        </div>
        <p v-if="errores.imagen" id="imagen-error" class="error" role="alert">{{ errores.imagen }}</p>
      </div>

      <div class="acciones">
        <button type="button" class="btn" :disabled="enviando" @click="router.push('/catalogo')">Cancelar</button>
        <button type="submit" class="btn primario" :disabled="enviando">
          {{ enviando ? 'Publicando…' : 'Publicar producto' }}
        </button>
      </div>
    </form>

    <aside class="tarjeta previa" aria-labelledby="titulo-previa">
      <h2 id="titulo-previa">Vista previa en catálogo</h2>
      <div class="previa-producto">
        <div class="previa-imagen">
          <img v-if="vistaImagen" :src="vistaImagen" alt="Foto seleccionada para la publicación" />
          <span v-else class="sin-imagen">
            <svg width="36" height="36" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" aria-hidden="true">
              <rect x="3" y="3" width="18" height="18" rx="3" />
              <circle cx="9" cy="9" r="2" />
              <path d="m3 18 5-5 3 3 5-6 5 6" />
            </svg>
            Sin imagen
          </span>
        </div>
        <div class="previa-datos">
          <p v-if="categoriaPrevia" class="previa-categoria">{{ categoriaPrevia }}</p>
          <h3>{{ form.titulo.trim() || 'Título de tu producto' }}</h3>
          <small v-if="form.condicion">{{ condicionesProducto[form.condicion] }}</small>
          <p class="previa-precio">$ {{ precioPrevio }} COP</p>
        </div>
      </div>
    </aside>
  </main>
</template>

<style scoped>
.nuevo { display: grid; grid-template-columns: minmax(0, 2fr) minmax(0, 1fr);
  gap: 24px; align-items: start; max-width: 1220px; margin: 32px auto; padding: 0 16px; font-family: Inter, sans-serif; color: #1a1c2b; }
.tarjeta { background: #fff; border-radius: 12px; padding: 32px; box-shadow: 0 1px 8px #1a1c2b10; }
h1 { margin: 6px 0 8px; font-size: 32px; font-weight: 800; }
.sub { margin: 0 0 24px; color: #44475a; font-size: 15px; }
.campo { margin-bottom: 20px; }
.fila { display: grid; grid-template-columns: 1fr 1fr; gap: 16px; }
label { display: block; font-size: 14px; font-weight: 600; margin-bottom: 8px; }
input, select, textarea { box-sizing: border-box; width: 100%; background: #eef0fb; border: 2px solid transparent;
  border-radius: 6px; padding: 12px 16px; font: 15px Inter, sans-serif; color: #1a1c2b; }
input.mal, select.mal, textarea.mal { border-color: #b3261e; background: #fff5f4; }
.rq { color: #b3261e; }
.error { margin: 6px 0 0; font-size: 13px; font-weight: 500; color: #b3261e; }
.ayuda { margin: 6px 0 0; font-size: 12px; font-weight: 400; color: #5c5f73; }

.alerta { background: #ffd9d6; color: #8c1d18; border-radius: 10px; padding: 16px; margin-bottom: 24px; font-size: 14px; }
.acciones { display: flex; justify-content: flex-end; flex-wrap: wrap; gap: 12px; }
.btn { border: 0; border-radius: 6px; padding: 14px 28px; font: 600 15px Inter, sans-serif; background: #e6e8f6; color: #44475a; cursor: pointer; }
.btn.primario { background: #1d5cff; color: #fff; }
.btn:disabled { opacity: .6; cursor: not-allowed; }
.enlace { background: none; border: 0; padding: 0; color: #1d5cff; font: inherit; text-decoration: underline; cursor: pointer; }
textarea { resize: vertical; }
.miniaturas { display: flex; flex-wrap: wrap; gap: var(--cm-esp-sm); }
.miniaturas div { display: grid; text-align: center; }
.miniaturas img { width: calc(3 * var(--cm-esp-xl)); aspect-ratio: 1; object-fit: cover; border-radius: var(--cm-radio-lg); }
.miniaturas button { cursor: pointer; background: var(--cm-campo); color: var(--cm-primario); padding: var(--cm-esp-sm); }
.zona-imagen {
  display: grid; gap: 6px; place-content: center; width: 100%; min-height: 138px;
  margin-top: 10px; padding: 16px; border: 2px dashed #aeb8e7; border-radius: 8px;
  background: #eef0fb; color: #2149a4; font: inherit; cursor: pointer; overflow-wrap: anywhere;
}
.zona-imagen span { color: #44475a; font-size: 13px; pointer-events: none; }
.zona-imagen strong { pointer-events: none; }
.zona-imagen:hover, .zona-imagen.arrastrando { border-color: #1d5cff; background: #e2e9ff; }
.zona-imagen:focus-visible { outline: 2px solid #1d5cff; outline-offset: 3px; }
.zona-imagen.mal { border-color: #b3261e; }
.zona-imagen:disabled { opacity: .6; cursor: not-allowed; }
.previa { padding: 24px; min-width: 0; }
.previa h2 { margin: 0 0 16px; font-size: 15px; }
.previa-producto { overflow: hidden; border-radius: 10px; background: #eef0fb; }
.sin-imagen { display: grid; justify-items: center; gap: 8px; font-size: 14px; }
.previa-imagen { display: grid; grid-template: 100% / 100%; overflow: hidden; place-items: center; height: 180px; color: #44475a; background: #e5e9f7; }
.previa-imagen img { display: block; width: 100%; height: 100%; object-fit: cover; }
.previa-datos { padding: 16px; overflow-wrap: anywhere; }
.previa-datos h3 { margin: 6px 0; font-size: 18px; }
.previa-categoria { margin: 0; color: #44475a; font-size: 13px; }
.previa-precio { margin: 8px 0 0; color: #0048cc; font-size: 20px; font-weight: 700; }
@media (max-width: 840px) { .nuevo { grid-template-columns: 1fr; } }
@media (max-width: 640px) {
  .nuevo { margin: 0.5rem auto; padding: 0; }
  .fila { grid-template-columns: 1fr; }
  .tarjeta { padding: 20px; }
}
</style>
