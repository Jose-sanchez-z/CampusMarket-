<script setup>
import { cantidadValida, condicionesProducto } from '@/utils/productos'
// S2-T08 · Edición de una publicación propia (HU-08) y gestión de sus fotos (HU-07).
// Ocultar el acceso a quien no es dueño es solo interfaz (CA-08-02): si el backend
// responde 403 o 404, se muestra el aviso en el catálogo.
import { computed, ref, reactive, onMounted, onBeforeUnmount } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuth } from '@/stores/auth'
import {
  listarCategorias,
  obtenerProducto,
  editarProducto,
  cambiarEstadoProducto,
  retirarProducto,
  subirImagenProducto,
  eliminarImagenProducto,
} from '@/services/productosApi'
import {
  validarImagen,
  urlImagenAbsoluta,
  TIPOS_IMAGEN_PERMITIDOS,
  MAX_BYTES_IMAGEN,
  MAX_IMAGENES_POR_PRODUCTO,
} from '@/utils/imagen'
import { esPropietario } from '@/utils/productos'
import ConfirmarDialogo from '@/components/ConfirmarDialogo.vue'

const route = useRoute()
const router = useRouter()
const { usuario } = useAuth()
const id = computed(() => route.params.id)

const cargando = ref(true)
const errorCarga = ref('')
const producto = ref(null)
const form = reactive({ titulo: '', descripcion: '', categoriaId: '', precio: '', cantidad: 1, condicion: '' })
const errores = reactive({})
const errorGeneral = ref('')
const guardando = ref(false)

const categorias = ref([])
const errorCategorias = ref(false)

const esVendido = computed(() => producto.value?.estado === 'VENDIDO')
const esRetirado = computed(() => producto.value?.estado === 'INACTIVO')
const esModerado = computed(() => producto.value?.moderado === true)

// ---- Navegación y errores de acceso ---------------------------------
function irAlCatalogo(aviso) {
  router.replace({ name: 'catalogo', query: { aviso } })
}

/** 401 → login · 403 → producto ajeno · 404 → no existe. Devuelve true si ya redirigió. */
function manejarAcceso(e) {
  if (e.status === 401) {
    router.push({ path: '/login', query: { redirect: route.fullPath } })
    return true
  }
  if (e.status === 403) {
    irAlCatalogo('ajeno')
    return true
  }
  if (e.status === 404) {
    irAlCatalogo('inexistente')
    return true
  }
  return false
}

// ---- Carga inicial ---------------------------------------------------
async function cargarCategorias() {
  errorCategorias.value = false
  try {
    categorias.value = await listarCategorias()
  } catch {
    errorCategorias.value = true
  }
}

async function cargar() {
  cargando.value = true
  errorCarga.value = ''
  try {
    const p = await obtenerProducto(id.value)
    if (!esPropietario(p, usuario.value)) return irAlCatalogo('ajeno')
    producto.value = p
    form.titulo = p.titulo
    form.descripcion = p.descripcion
    form.categoriaId = p.categoriaId
    form.cantidad = p.cantidad
    form.condicion = p.condicion ?? ''
    form.precio = String(p.precio)
    imagenes.value = p.imagenes ?? []
  } catch (e) {
    if (!manejarAcceso(e)) errorCarga.value = e.message
  } finally {
    cargando.value = false
  }
}

onMounted(() => {
  cargarCategorias()
  cargar()
})

// ---- Datos de la publicación ------------------------------------------
function validar() {
  for (const campo of ['titulo', 'descripcion', 'categoriaId', 'precio', 'cantidad']) delete errores[campo]
  if (!form.titulo.trim()) errores.titulo = 'El título no puede estar vacío ni tener solo espacios.'
  else if (form.titulo.trim().length > 150) errores.titulo = 'El título no puede superar 150 caracteres.'
  if (!form.descripcion.trim()) errores.descripcion = 'La descripción no puede estar vacía ni tener solo espacios.'
  if (!form.categoriaId) errores.categoriaId = 'Selecciona una categoría.'
  if (!cantidadValida(form.cantidad)) errores.cantidad = 'Ingresa una cantidad entera entre 1 y 999.'
  const precio = String(form.precio).trim()
  if (!precio) errores.precio = 'El precio es obligatorio.'
  else if (!/^\d+(\.\d{1,2})?$/.test(precio) || Number(precio) <= 0)
    errores.precio = 'Ingresa un precio numérico mayor que cero.'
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
  return null
}

async function guardar() {
  if (guardando.value || esVendido.value) return
  errorGeneral.value = ''
  if (!validar()) return
  guardando.value = true
  try {
    await editarProducto(id.value, {
      titulo: form.titulo.trim(),
      descripcion: form.descripcion.trim(),
      categoriaId: Number(form.categoriaId),
      cantidad: form.cantidad,
      condicion: form.condicion || null,
      precio: Number(String(form.precio).trim()),
    })
    router.push({ name: 'catalogo', query: { aviso: 'editado' } })
  } catch (e) {
    if (manejarAcceso(e)) return
    if (e.status === 400 || e.status === 422) {
      const campo = campoDe(e.message)
      if (campo) errores[campo] = e.message
      else errorGeneral.value = e.message
    } else {
      errorGeneral.value = e.message
    }
  } finally {
    guardando.value = false
  }
}

// ---- Fotos -------------------------------------------------------------
const imagenes = ref([])
const nuevaImagen = ref(null)
const vistaNueva = ref('')
const errorImagen = ref('')
const subiendoImagen = ref(false)
const quitandoId = ref(null)
const selectorImagen = ref(null)
const cupoLleno = computed(() => imagenes.value.length >= MAX_IMAGENES_POR_PRODUCTO)
const MAX_MB = MAX_BYTES_IMAGEN / (1024 * 1024)
// El producto debe conservar al menos 1 imagen: con una sola, no se puede quitar (el backend responde 422).
const ultimaImagen = computed(() => imagenes.value.length <= 1)

const imagenesRotas = ref(new Set())
const urlImagen = (img) => {
  const ruta = img?.url
  if (!ruta) return ''
  return urlImagenAbsoluta(ruta)
}
function marcarImagenRota(imgId) {
  imagenesRotas.value = new Set(imagenesRotas.value).add(imgId)
}

function liberarVista() {
  if (vistaNueva.value) URL.revokeObjectURL(vistaNueva.value)
  vistaNueva.value = ''
}
onBeforeUnmount(liberarVista)

function descartarNueva() {
  liberarVista()
  nuevaImagen.value = null
}

function elegirImagen(evento) {
  const archivo = evento.target.files?.[0]
  evento.target.value = ''
  if (!archivo || subiendoImagen.value) return
  descartarNueva()
  errorImagen.value = ''
  const error = validarImagen(archivo)
  if (error) {
    errorImagen.value = error
    return
  }
  nuevaImagen.value = archivo
  vistaNueva.value = URL.createObjectURL(archivo)
}

// 413 (límite de tamaño de Spring) y 422 (tipo o contenido no permitido) llegan con { mensaje }.
function mensajeImagen(e) {
  if (e.status === 413 && !e.datos?.mensaje) return `La imagen supera el tamaño máximo permitido (${MAX_MB} MB).`
  return e.message
}

async function subirNueva() {
  if (!nuevaImagen.value || subiendoImagen.value) return
  errorImagen.value = ''
  subiendoImagen.value = true
  try {
    const creada = await subirImagenProducto(id.value, nuevaImagen.value)
    imagenes.value = [...imagenes.value, creada]
    descartarNueva()
  } catch (e) {
    if (manejarAcceso(e)) return
    errorImagen.value = mensajeImagen(e) // no se guardó nada: la vista previa se conserva para cambiarla
  } finally {
    subiendoImagen.value = false
  }
}

async function quitarImagen(img) {
  if (quitandoId.value !== null) return
  errorImagen.value = ''
  quitandoId.value = img.id
  try {
    await eliminarImagenProducto(id.value, img.id)
    imagenes.value = imagenes.value.filter((i) => i.id !== img.id)
  } catch (e) {
    if (manejarAcceso(e)) return
    errorImagen.value = e.message
  } finally {
    quitandoId.value = null
  }
}

// ---- Retirar o reactivar publicación -------------------------------------
const confirmandoRetiro = ref(false)
const retirando = ref(false)
const errorRetiro = ref('')
const reactivando = ref(false)
const errorReactivar = ref('')

function pedirRetiro() {
  errorRetiro.value = ''
  confirmandoRetiro.value = true
}

async function confirmarRetiro() {
  if (retirando.value) return
  retirando.value = true
  errorRetiro.value = ''
  try {
    await retirarProducto(id.value)
    irAlCatalogo('retirado')
  } catch (e) {
    if (manejarAcceso(e)) return
    if (e.status === 409 && e.datos?.codigo === 'PRODUCTO_MODERADO') {
      producto.value = { ...producto.value, estado: 'INACTIVO', moderado: true }
      confirmandoRetiro.value = false
      errorGeneral.value = e.datos?.mensaje || 'Esta publicación fue desactivada por un administrador.'
      return
    }
    errorRetiro.value = e.message
  } finally {
    retirando.value = false
  }
}

async function reactivarPublicacion() {
  if (reactivando.value || esVendido.value) return
  reactivando.value = true
  errorReactivar.value = ''
  errorGeneral.value = ''
  try {
    const actualizado = await cambiarEstadoProducto(id.value, 'DISPONIBLE')
    producto.value = { ...producto.value, ...actualizado }
  } catch (e) {
    if (manejarAcceso(e)) return
    if (e.status === 409 && e.datos?.codigo === 'PRODUCTO_MODERADO') {
      producto.value = { ...producto.value, estado: 'INACTIVO', moderado: true }
      errorReactivar.value = e.datos?.mensaje || 'Esta publicación fue desactivada por un administrador y no puedes reactivarla.'
    } else {
      errorReactivar.value = e.datos?.mensaje || e.message
    }
  } finally {
    reactivando.value = false
  }
}
</script>

<template>
  <main class="editar">
    <p v-if="cargando" class="estado" role="status">Cargando publicación…</p>

    <div v-else-if="errorCarga" class="tarjeta estado-error" role="alert">
      <h1>No pudimos cargar la publicación</h1>
      <p>{{ errorCarga }}</p>
      <div class="acciones">
        <button type="button" class="btn" @click="router.push({ name: 'catalogo' })">Volver al catálogo</button>
        <button type="button" class="btn primario" @click="cargar">Reintentar</button>
      </div>
    </div>

    <template v-else-if="producto">
      <form class="tarjeta" novalidate @submit.prevent="guardar">
        <h1>Editar publicación</h1>
        <p class="sub">Cambia los datos de tu producto. Los cambios se ven en el catálogo al guardar.</p>

        <div v-if="esVendido" class="nota" role="status">Este producto está marcado como vendido y ya no se puede editar.</div>
        <div v-else-if="esModerado" class="alerta" role="alert">
          Esta publicación fue desactivada por moderación. No aparece en el catálogo público y solo un administrador puede reactivarla.
        </div>
        <div v-else-if="esRetirado" class="nota" role="status">Esta publicación está retirada y no aparece en el catálogo.</div>
        <div v-if="errorGeneral" class="alerta" role="alert">{{ errorGeneral }}</div>

        <div class="campo">
          <label for="titulo">Título del producto</label>
          <input id="titulo" v-model="form.titulo" :class="{ mal: errores.titulo }" :disabled="guardando || esVendido" />
          <p v-if="errores.titulo" class="error">{{ errores.titulo }}</p>
        </div>

        <div class="fila">
          <div class="campo">
            <label for="categoria">Categoría</label>
            <select id="categoria" v-model="form.categoriaId" :class="{ mal: errores.categoriaId }"
                    :disabled="guardando || esVendido">
              <option value="" disabled>Selecciona una categoría</option>
              <option v-for="c in categorias" :key="c.id" :value="c.id">{{ c.nombre }}</option>
            </select>
            <p v-if="errorCategorias" class="error">
              No se pudieron cargar las categorías.
              <button type="button" class="enlace" @click="cargarCategorias">Reintentar</button>
            </p>
            <p v-else-if="errores.categoriaId" class="error">{{ errores.categoriaId }}</p>
          </div>
          <div class="campo">
            <label for="precio">Precio (COP)</label>
            <input id="precio" v-model="form.precio" inputmode="decimal" :class="{ mal: errores.precio }"
                   :disabled="guardando || esVendido" />
            <p v-if="errores.precio" class="error">{{ errores.precio }}</p>
          </div>
        </div>

        <div class="campo">
          <label for="condicion">Condición del producto</label>
          <select id="condicion" v-model="form.condicion" :disabled="guardando || esVendido">
            <option value="" disabled>Sin especificar</option>
            <option v-for="(texto, clave) in condicionesProducto" :key="clave" :value="clave">{{ texto }}</option>
          </select>
        </div>

        <div class="campo">
          <label for="cantidad">Cantidad disponible</label>
          <input id="cantidad" v-model.number="form.cantidad" type="number" min="1" max="999" step="1" required
            :disabled="guardando || esVendido" :class="{ mal: errores.cantidad }" :aria-invalid="!!errores.cantidad"
            :aria-describedby="errores.cantidad ? 'cantidad-error' : undefined" />
          <p v-if="errores.cantidad" id="cantidad-error" role="alert" class="error">{{ errores.cantidad }}</p>
        </div>

        <div class="campo">
          <label for="descripcion">Descripción</label>
          <textarea id="descripcion" v-model="form.descripcion" rows="4" :class="{ mal: errores.descripcion }"
                    :disabled="guardando || esVendido" />
          <p v-if="errores.descripcion" class="error">{{ errores.descripcion }}</p>
        </div>

        <div class="acciones">
          <button type="button" class="btn" :disabled="guardando" @click="router.push({ name: 'catalogo' })">Cancelar</button>
          <button type="submit" class="btn primario" :disabled="guardando || esVendido">
            {{ guardando ? 'Guardando…' : 'Guardar cambios' }}
          </button>
        </div>

        <section v-if="!esRetirado && !esVendido" class="retiro" aria-labelledby="titulo-retiro">
          <h2 id="titulo-retiro">Retirar publicación</h2>
          <p>Tu producto dejará de aparecer como disponible en el catálogo.</p>
          <button type="button" class="btn peligro" :disabled="guardando || retirando" @click="pedirRetiro">
            Retirar publicación
          </button>
        </section>

        <section v-else-if="esRetirado && !esVendido && !esModerado" class="retiro" aria-labelledby="titulo-reactivar">
          <h2 id="titulo-reactivar">Reactivar publicación</h2>
          <p>Vuelve a publicar este artículo para que aparezca disponible en el catálogo.</p>
          <p v-if="errorReactivar" class="error" role="alert">{{ errorReactivar }}</p>
          <button type="button" class="btn primario" :disabled="guardando || reactivando" @click="reactivarPublicacion">
            {{ reactivando ? 'Reactivando…' : 'Reactivar publicación' }}
          </button>
        </section>
      </form>

      <aside class="tarjeta fotos" aria-labelledby="titulo-fotos">
        <h2 id="titulo-fotos">Fotos de la publicación</h2>

        <ul v-if="imagenes.length" class="miniaturas">
          <li v-for="img in imagenes" :key="img.id">
            <img
              v-if="urlImagen(img) && !imagenesRotas.has(img.id)"
              :src="urlImagen(img)"
              alt="Foto de la publicación"
              loading="lazy"
              @error="marcarImagenRota(img.id)"
            />
            <div v-else class="miniatura-vacia" aria-hidden="true">Sin vista</div>
            <button type="button" class="btn chico" :disabled="quitandoId !== null || esVendido || ultimaImagen"
                    :aria-describedby="ultimaImagen ? 'ayuda-ultima-imagen' : undefined"
                    @click="quitarImagen(img)">
              {{ quitandoId === img.id ? 'Quitando…' : 'Quitar' }}
            </button>
          </li>
        </ul>
        <p v-if="imagenes.length && ultimaImagen" id="ayuda-ultima-imagen" class="ayuda">
          El producto debe conservar al menos 1 imagen
        </p>
        <p v-else-if="!imagenes.length" class="ayuda">Esta publicación todavía no tiene fotos.</p>

        <div v-if="!esVendido" class="campo">
          <input id="imagen" ref="selectorImagen" type="file" :accept="TIPOS_IMAGEN_PERMITIDOS.join(',')" hidden
                 :disabled="subiendoImagen || cupoLleno" @change="elegirImagen" />
          <p id="imagen-formatos" class="ayuda">JPG, PNG o WEBP · Máximo {{ MAX_MB }} MB · Hasta {{ MAX_IMAGENES_POR_PRODUCTO }} fotos</p>
          <button type="button" class="zona-imagen" :class="{ mal: errorImagen }"
                  :disabled="subiendoImagen || cupoLleno"
                  :aria-describedby="errorImagen ? 'imagen-formatos imagen-error' : 'imagen-formatos'"
                  @click="selectorImagen.click()">
            <strong>{{ cupoLleno ? 'Llegaste al máximo de fotos' : nuevaImagen ? 'Cambiar imagen' : 'Agregar una foto' }}</strong>
            <span v-if="!cupoLleno">{{ nuevaImagen ? nuevaImagen.name : 'Elige un archivo de tu equipo' }}</span>
          </button>
          <p v-if="errorImagen" id="imagen-error" class="error" role="alert">{{ errorImagen }}</p>

          <div v-if="vistaNueva" class="previa-nueva">
            <img :src="vistaNueva" alt="Vista previa de la foto seleccionada" />
            <div class="acciones">
              <button type="button" class="btn" :disabled="subiendoImagen" @click="descartarNueva">Descartar</button>
              <button type="button" class="btn primario" :disabled="subiendoImagen" @click="subirNueva">
                {{ subiendoImagen ? 'Subiendo…' : 'Subir foto' }}
              </button>
            </div>
          </div>
        </div>
      </aside>
    </template>

    <ConfirmarDialogo
      :abierto="confirmandoRetiro"
      titulo="¿Retirar esta publicación?"
      mensaje="Dejará de aparecer como disponible en el catálogo."
      texto-confirmar="Retirar publicación"
      :ocupado="retirando"
      :error="errorRetiro"
      @cancelar="confirmandoRetiro = false"
      @confirmar="confirmarRetiro"
    />
  </main>
</template>

<style scoped>
.editar { display: grid; grid-template-columns: minmax(0, 2fr) minmax(0, 1fr);
  gap: 24px; align-items: start; max-width: 1220px; margin: 32px auto; padding: 0 16px; font-family: Inter, sans-serif; color: #1a1c2b; }
.estado { grid-column: 1 / -1; text-align: center; color: #44475a; }
.estado-error { grid-column: 1 / -1; }
.tarjeta { background: #fff; border-radius: 12px; padding: 32px; box-shadow: 0 1px 8px #1a1c2b10; }
h1 { margin: 6px 0 8px; font-size: 32px; font-weight: 800; }
h2 { margin: 0 0 12px; font-size: 16px; font-weight: 700; }
.sub { margin: 0 0 24px; color: #44475a; font-size: 15px; }
.campo { margin-bottom: 20px; }
.fila { display: grid; grid-template-columns: 1fr 1fr; gap: 16px; }
label { display: block; font-size: 14px; font-weight: 600; margin-bottom: 8px; }
input, select, textarea { box-sizing: border-box; width: 100%; background: #eef0fb; border: 2px solid transparent;
  border-radius: 6px; padding: 12px 16px; font: 15px Inter, sans-serif; color: #1a1c2b; }
input.mal, select.mal, textarea.mal { border-color: #b3261e; background: #fff5f4; }
input:disabled, select:disabled, textarea:disabled { opacity: .7; }
textarea { resize: vertical; }
.error { margin: 6px 0 0; font-size: 13px; font-weight: 500; color: #b3261e; }
.ayuda { margin: 6px 0 0; font-size: 12px; color: #5c5f73; }
.alerta { background: #ffd9d6; color: #8c1d18; border-radius: 10px; padding: 16px; margin-bottom: 24px; font-size: 14px; }
.nota { background: #eef0fb; color: #2149a4; border-radius: 10px; padding: 16px; margin-bottom: 24px; font-size: 14px; }
.acciones { display: flex; justify-content: flex-end; gap: 12px; flex-wrap: wrap; }
.btn { min-height: 44px; border: 0; border-radius: 6px; padding: 0 28px; font: 600 15px Inter, sans-serif;
  background: #e6e8f6; color: #44475a; cursor: pointer; }
.btn.primario { background: #1d5cff; color: #fff; }
.btn.peligro { background: #fff; color: #b3261e; border: 2px solid #b3261e; }
.btn.chico { min-height: 36px; padding: 0 14px; font-size: 13px; }
.btn:disabled { opacity: .6; cursor: not-allowed; }
.btn:focus-visible, .zona-imagen:focus-visible { outline: 2px solid #1d5cff; outline-offset: 3px; }
.enlace { background: none; border: 0; padding: 0; color: #1d5cff; font: inherit; text-decoration: underline; cursor: pointer; }

.retiro { margin-top: 32px; padding-top: 24px; border-top: 1px solid #e6e8f6; }
.retiro p { margin: 0 0 12px; color: #44475a; font-size: 14px; }

.fotos { padding: 24px; }
.miniaturas { list-style: none; margin: 0 0 16px; padding: 0; display: grid; grid-template-columns: repeat(auto-fill, minmax(110px, 1fr)); gap: 12px; }
.miniaturas li { display: grid; gap: 8px; }
.miniaturas img { width: 100%; aspect-ratio: 1; object-fit: cover; border-radius: 8px; background: #e5e9f7; }
.miniatura-vacia { width: 100%; aspect-ratio: 1; border-radius: 8px; background: #e5e9f7; color: #5c5f73; display: grid; place-items: center; font-size: 12px; }
.zona-imagen { display: grid; gap: 6px; place-content: center; width: 100%; min-height: 110px; margin-top: 10px; padding: 16px;
  border: 2px dashed #aeb8e7; border-radius: 8px; background: #eef0fb; color: #2149a4; font: inherit; cursor: pointer; overflow-wrap: anywhere; }
.zona-imagen span { color: #44475a; font-size: 13px; }
.zona-imagen:hover { border-color: #1d5cff; background: #e2e9ff; }
.zona-imagen.mal { border-color: #b3261e; }
.zona-imagen:disabled { opacity: .6; cursor: not-allowed; }
.previa-nueva { margin-top: 16px; display: grid; gap: 12px; }
.previa-nueva img { width: 100%; max-height: 220px; object-fit: cover; border-radius: 8px; background: #e5e9f7; }

@media (max-width: 840px) { .editar { grid-template-columns: 1fr; } }
@media (max-width: 640px) {
  .editar { margin: 0.5rem auto; padding: 0; }
  .fila { grid-template-columns: 1fr; }
  .tarjeta { padding: 20px; }
}
</style>
