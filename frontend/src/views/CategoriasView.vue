<script setup>
// S2-T06 / S4-T06 · Categorías (vista usuario + gestión ADMIN CR-06-02), según HU-06_Categorias.png.
// Las categorías públicas vienen de GET /categorias. Cada tarjeta lleva al catálogo
// filtrado: /catalogo?categoria=<id>. Para ADMIN: GET/POST/PATCH /admin/categorias.
import { ref, computed, watch, onMounted } from 'vue'
import { useAuth } from '@/stores/auth'
import {
  MAX_NOMBRE_CATEGORIA,
  obtenerCategorias,
  listarCategoriasAdmin,
  crearCategoriaAdmin,
  actualizarCategoriaAdmin,
  mensajeErrorCategoria,
} from '@/services/categoriasService'
import { validarNombreCategoria } from '@/utils/categorias'

const { esAdmin } = useAuth()

const estado = ref('cargando') // 'cargando' | 'listo' | 'error'
const categorias = ref([])
const total = ref(0)
const nuevasSemana = ref(0)

// Estado de gestión ADMIN (CR-06-02)
const categoriasAdmin = ref([])
const cargandoAdmin = ref(false)
const errorAdmin = ref('')
const avisoAdmin = ref('')
const nuevaCategoria = ref('')
const creando = ref(false)
const editandoId = ref(null)
const nombreEditado = ref('')
const ocupadaId = ref(null)

const grandeHorizontal = computed(() => categorias.value[0])
const grandeVertical = computed(() => categorias.value[1])
const pequenas = computed(() => categorias.value.slice(2))
const conteoPorId = computed(() => Object.fromEntries(categorias.value.map((c) => [c.id, c.total])))

// Alturas de las barritas del resumen, proporcionales al total de cada categoría
const barras = computed(() => {
  const max = Math.max(...categorias.value.map((c) => c.total), 1)
  return categorias.value.map((c) => Math.max(14, Math.round((c.total / max) * 100)))
})

const plural = (n) => `${n} producto${n === 1 ? '' : 's'}`
const destino = (c) => ({ name: 'catalogo', query: { categoria: String(c.id) } })

const validarNombre = validarNombreCategoria

async function cargarAdmin() {
  if (!esAdmin.value) {
    categoriasAdmin.value = []
    return
  }
  cargandoAdmin.value = true
  errorAdmin.value = ''
  try {
    categoriasAdmin.value = await listarCategoriasAdmin()
  } catch (e) {
    errorAdmin.value = mensajeErrorCategoria(e)
  } finally {
    cargandoAdmin.value = false
  }
}

async function cargar() {
  estado.value = 'cargando'
  try {
    const [datos] = await Promise.all([obtenerCategorias(), cargarAdmin()])
    categorias.value = datos.categorias
    total.value = datos.total
    nuevasSemana.value = datos.nuevasSemana
    estado.value = 'listo'
  } catch {
    estado.value = 'error'
  }
}

async function refrescar() {
  try {
    const [datos] = await Promise.all([obtenerCategorias(), cargarAdmin()])
    categorias.value = datos.categorias
    total.value = datos.total
    nuevasSemana.value = datos.nuevasSemana
  } catch {
    /* si falla el refresco secundario, mantener la vista actual */
  }
}

async function crear() {
  if (creando.value) return
  errorAdmin.value = ''
  avisoAdmin.value = ''
  const validacion = validarNombre(nuevaCategoria.value)
  if (validacion.error) {
    errorAdmin.value = validacion.error
    return
  }
  creando.value = true
  try {
    const creada = await crearCategoriaAdmin(validacion.limpio)
    nuevaCategoria.value = ''
    avisoAdmin.value = `Categoría "${creada.nombre}" creada correctamente.`
    await refrescar()
  } catch (e) {
    errorAdmin.value = mensajeErrorCategoria(e)
  } finally {
    creando.value = false
  }
}

function iniciarEdicion(cat) {
  editandoId.value = cat.id
  nombreEditado.value = cat.nombre
  errorAdmin.value = ''
  avisoAdmin.value = ''
}

function cancelarEdicion() {
  editandoId.value = null
  nombreEditado.value = ''
}

async function guardarNombre(cat) {
  if (ocupadaId.value !== null) return
  errorAdmin.value = ''
  avisoAdmin.value = ''
  const validacion = validarNombre(nombreEditado.value)
  if (validacion.error) {
    errorAdmin.value = validacion.error
    return
  }
  ocupadaId.value = cat.id
  try {
    const actualizada = await actualizarCategoriaAdmin(cat.id, { nombre: validacion.limpio })
    cancelarEdicion()
    avisoAdmin.value = `Categoría actualizada a "${actualizada.nombre}".`
    await refrescar()
  } catch (e) {
    errorAdmin.value = mensajeErrorCategoria(e)
  } finally {
    ocupadaId.value = null
  }
}

async function alternarActiva(cat) {
  if (ocupadaId.value !== null) return
  errorAdmin.value = ''
  avisoAdmin.value = ''
  ocupadaId.value = cat.id
  try {
    const actualizada = await actualizarCategoriaAdmin(cat.id, { activa: !cat.activa })
    avisoAdmin.value = actualizada.activa
      ? `Categoría "${actualizada.nombre}" activada.`
      : `Categoría "${actualizada.nombre}" desactivada.`
    await refrescar()
  } catch (e) {
    errorAdmin.value = mensajeErrorCategoria(e)
  } finally {
    ocupadaId.value = null
  }
}

watch(esAdmin, (es) => {
  if (es && !categoriasAdmin.value.length) cargarAdmin()
})

onMounted(cargar)
</script>

<template>
  <section>
    <div class="cabecera">
      <div class="titulos">
        <p class="sobretitulo">01 / EXPLORAR &nbsp;•&nbsp; CATÁLOGO</p>
        <h1>Categorías Activas</h1>
        <p class="intro">
          Encuentra apuntes, hardware, accesorios y todo lo que necesitas dentro del campus. Selecciona una
          categoría para navegar directamente por los productos disponibles.
        </p>
      </div>

      <div v-if="estado === 'listo'" class="resumen">
        <div>
          <p class="etiqueta-resumen">PUBLICACIONES ACTIVAS</p>
          <p class="cifra">
            {{ total }} <span class="semana">+{{ nuevasSemana }} esta semana</span>
          </p>
          <p class="detalle-resumen">{{ categorias.length }} categorías habilitadas</p>
        </div>
        <div class="barras" aria-hidden="true">
          <span v-for="(alto, i) in barras" :key="i" :class="{ clara: i > 1 }" :style="{ height: alto + '%' }"></span>
        </div>
      </div>
    </div>

    <div v-if="estado === 'cargando'" class="rejilla" aria-busy="true" aria-label="Cargando categorías">
      <div class="esqueleto s7"></div>
      <div class="esqueleto s5"></div>
      <div class="esqueleto s4 bajo"></div>
      <div class="esqueleto s4 bajo"></div>
      <div class="esqueleto s4 bajo"></div>
    </div>

    <div v-else-if="estado === 'error'" class="aviso" role="alert">
      <h2>Problema de conexión</h2>
      <p>No pudimos cargar las categorías en este momento. Intenta recargar la página.</p>
      <button type="button" class="boton" @click="cargar">↻ Reintentar</button>
    </div>

    <div v-else class="rejilla">
      <!-- Tarjeta grande horizontal (primera categoría) -->
      <RouterLink v-if="grandeHorizontal" :to="destino(grandeHorizontal)" class="card card-h">
        <div class="foto">
          <span class="pildora">{{ plural(grandeHorizontal.total) }}</span>
        </div>
        <div class="contenido">
          <div class="cuerpo">
            <span class="icono" aria-hidden="true">📦</span>
            <h2>{{ grandeHorizontal.nombre }}</h2>
            <p v-if="grandeHorizontal.descripcion">{{ grandeHorizontal.descripcion }}</p>
          </div>
          <div class="enlace">Explorar categoría <span aria-hidden="true">→</span></div>
        </div>
      </RouterLink>

      <!-- Tarjeta grande vertical (segunda categoría) -->
      <RouterLink v-if="grandeVertical" :to="destino(grandeVertical)" class="card card-v">
        <div class="foto">
          <span class="pildora">{{ plural(grandeVertical.total) }}</span>
        </div>
        <div class="contenido">
          <div class="cuerpo">
            <h2 class="con-icono"><span aria-hidden="true">📦</span> {{ grandeVertical.nombre }}</h2>
            <p v-if="grandeVertical.descripcion">{{ grandeVertical.descripcion }}</p>
          </div>
          <div class="enlace sin-borde">Navegar ahora <span aria-hidden="true">→</span></div>
        </div>
      </RouterLink>

      <!-- Tarjetas pequeñas (el resto de categorías) -->
      <RouterLink v-for="c in pequenas" :key="c.id" :to="destino(c)" class="card card-s">
        <div class="cuerpo">
          <div class="fila-superior">
            <span class="icono" aria-hidden="true">📦</span>
            <span class="pildora-gris">{{ plural(c.total) }}</span>
          </div>
          <h2>{{ c.nombre }}</h2>
          <p v-if="c.descripcion">{{ c.descripcion }}</p>
        </div>
        <div class="enlace sin-borde">Ver productos <span aria-hidden="true">→</span></div>
      </RouterLink>

      <div v-if="!categorias.length" class="aviso-vacio">
        <p>No hay categorías activas en este momento.</p>
      </div>
    </div>

    <!-- Gestión de categorías (solo ADMIN · CR-06-02 / HU-06) -->
    <section v-if="esAdmin" class="admin-categorias" aria-labelledby="titulo-admin-categorias">
      <div class="admin-categorias__cabecera">
        <div>
          <span class="admin-etiqueta">Vista ADMIN</span>
          <h2 id="titulo-admin-categorias">Gestión de categorías</h2>
          <p class="admin-subtitulo">Crea nuevas categorías, renómbralas o desactívalas para ocultarlas al publicar y filtrar.</p>
        </div>
        <span class="admin-contador">{{ categoriasAdmin.length }} en total</span>
      </div>

      <form class="admin-crear" novalidate @submit.prevent="crear">
        <div class="admin-crear__campo">
          <label for="nueva-categoria">Nueva categoría</label>
          <input
            id="nueva-categoria"
            v-model="nuevaCategoria"
            type="text"
            :maxlength="MAX_NOMBRE_CATEGORIA"
            placeholder="Ej. Instrumentos musicales"
            :disabled="creando"
          />
        </div>
        <button type="submit" class="boton admin-crear__btn" :disabled="creando">
          {{ creando ? 'Creando…' : 'Crear categoría' }}
        </button>
      </form>

      <p v-if="errorAdmin" class="admin-alerta admin-alerta--error" role="alert">{{ errorAdmin }}</p>
      <p v-if="avisoAdmin" class="admin-alerta admin-alerta--exito" role="status">{{ avisoAdmin }}</p>

      <p v-if="cargandoAdmin" class="admin-estado" role="status">Cargando gestión de categorías…</p>
      <p v-else-if="!categoriasAdmin.length" class="admin-estado">Aún no hay categorías registradas.</p>

      <ul v-else class="admin-lista">
        <li v-for="cat in categoriasAdmin" :key="cat.id" class="admin-item">
          <div class="admin-item__info">
            <template v-if="editandoId === cat.id">
              <label :for="`editar-cat-${cat.id}`" class="sr-only">Nombre de la categoría</label>
              <input
                :id="`editar-cat-${cat.id}`"
                v-model="nombreEditado"
                type="text"
                class="admin-item__input"
                :maxlength="MAX_NOMBRE_CATEGORIA"
                :disabled="ocupadaId === cat.id"
                @keyup.enter="guardarNombre(cat)"
                @keyup.esc="cancelarEdicion"
              />
            </template>
            <template v-else>
              <strong>{{ cat.nombre }}</strong>
              <div class="admin-item__meta">
                <span class="estado-cat" :class="cat.activa ? 'estado-cat--activa' : 'estado-cat--inactiva'">
                  {{ cat.activa ? 'Activa' : 'Inactiva' }}
                </span>
                <span v-if="cat.activa" class="conteo-cat">{{ plural(conteoPorId[cat.id] ?? 0) }}</span>
              </div>
            </template>
          </div>

          <div class="admin-item__acciones">
            <template v-if="editandoId === cat.id">
              <button
                type="button"
                class="btn-admin btn-admin--primario"
                :disabled="ocupadaId === cat.id"
                @click="guardarNombre(cat)"
              >
                {{ ocupadaId === cat.id ? 'Guardando…' : 'Guardar' }}
              </button>
              <button
                type="button"
                class="btn-admin"
                :disabled="ocupadaId === cat.id"
                @click="cancelarEdicion"
              >
                Cancelar
              </button>
            </template>
            <template v-else>
              <button
                type="button"
                class="btn-admin"
                :disabled="ocupadaId === cat.id"
                @click="iniciarEdicion(cat)"
              >
                Editar
              </button>
              <button
                type="button"
                class="btn-admin"
                :class="cat.activa ? 'btn-admin--peligro' : 'btn-admin--primario'"
                :disabled="ocupadaId === cat.id"
                @click="alternarActiva(cat)"
              >
                {{ ocupadaId === cat.id ? 'Procesando…' : cat.activa ? 'Desactivar' : 'Activar' }}
              </button>
            </template>
          </div>
        </li>
      </ul>
    </section>
  </section>
</template>

<style scoped>
.cabecera { display: flex; justify-content: space-between; align-items: flex-start; gap: 1.5rem 2rem; flex-wrap: wrap; margin-bottom: 2rem; }
.titulos { flex: 1 1 280px; min-width: 0; max-width: 640px; }
.sobretitulo { margin: 0 0 0.5rem; font-size: 0.75rem; font-weight: 700; letter-spacing: 0.05em; color: var(--primario); }
h1 { margin: 0 0 0.75rem; font-size: clamp(1.8rem, 5vw, 2.6rem); line-height: 1.1; overflow-wrap: anywhere; }
.intro { margin: 0; color: var(--texto-suave); line-height: 1.5; }

.resumen {
  display: flex; justify-content: space-between; align-items: center; gap: 1.25rem; flex: 0 1 auto; min-width: 0; max-width: 100%;
  padding: 1.25rem 1.5rem; background: var(--superficie); border-radius: 12px; box-shadow: 0 2px 10px rgba(27, 27, 58, 0.08);
}
.etiqueta-resumen { margin: 0 0 0.5rem; font-size: 0.7rem; font-weight: 700; letter-spacing: 0.05em; color: var(--texto-suave); }
.cifra { margin: 0; font-size: 2.2rem; font-weight: 700; }
.semana { font-size: 0.8rem; font-weight: 600; color: var(--primario); }
.detalle-resumen { margin: 0.5rem 0 0; font-size: 0.8rem; color: var(--texto-suave); }
.barras { display: flex; align-items: flex-end; gap: 6px; height: 56px; flex-shrink: 0; }
.barras span { width: 12px; border-radius: 3px; background: var(--primario); }
.barras span.clara { background: #7ea7e6; }

.rejilla { display: grid; grid-template-columns: repeat(12, minmax(0, 1fr)); gap: 1.5rem; }
.card {
  display: flex; flex-direction: column; overflow: hidden; color: var(--texto); text-decoration: none;
  background: var(--superficie); border: 1px solid var(--borde); border-radius: 12px; transition: box-shadow 0.15s; min-width: 0;
}
.card:hover { box-shadow: 0 6px 20px rgba(27, 27, 58, 0.14); }
.card-h { grid-column: span 7; flex-direction: row; }
.card-v { grid-column: span 5; }
.card-s { grid-column: span 4; }

.foto { position: relative; background: var(--suave); }
.card-h .foto { flex: 0 0 50%; min-height: 350px; }
.card-v .foto { height: 176px; }
.pildora {
  position: absolute; top: 16px; left: 16px; padding: 0.25rem 0.7rem; border-radius: 6px;
  background: #fff; color: var(--primario); font-size: 0.8rem; font-weight: 600;
}
.pildora-gris { padding: 0.25rem 0.7rem; border-radius: 6px; background: var(--suave); color: var(--texto-suave); font-size: 0.8rem; font-weight: 600; white-space: nowrap; }

.contenido { flex: 1; display: flex; flex-direction: column; min-width: 0; }
.cuerpo { flex: 1; padding: 1.5rem; min-width: 0; }
.card-h .cuerpo { padding: 2rem; }
.card-s .cuerpo { padding: 1.5rem 1.5rem 1rem; }
.fila-superior { display: flex; justify-content: space-between; align-items: flex-start; gap: 0.5rem; margin-bottom: 1.5rem; }

.icono {
  width: 40px; height: 40px; flex-shrink: 0; display: inline-flex; align-items: center; justify-content: center;
  border-radius: 10px; background: #e0e4ff; font-size: 1.25rem;
}
.card-h .icono { margin-bottom: 1.25rem; }
h2 { margin: 0 0 0.6rem; font-size: 1.3rem; overflow-wrap: anywhere; }
.card-h h2 { font-size: 1.6rem; }
h2.con-icono { display: flex; align-items: center; gap: 0.6rem; color: var(--texto); }
.cuerpo p { margin: 0; color: var(--texto-suave); line-height: 1.5; font-size: 0.95rem; overflow-wrap: anywhere; }

.enlace {
  display: flex; justify-content: space-between; align-items: center; padding: 1.1rem 1.5rem;
  border-top: 1px solid var(--borde); color: var(--primario); font-weight: 600;
}
.enlace.sin-borde { border-top: 0; padding-top: 0.25rem; }

.esqueleto { height: 300px; border-radius: 12px; background: var(--suave); animation: pulso 1.2s ease-in-out infinite; }
.esqueleto.bajo { height: 220px; }
.s7 { grid-column: span 7; } .s5 { grid-column: span 5; } .s4 { grid-column: span 4; }
@keyframes pulso { 50% { opacity: 0.5; } }

.aviso { max-width: 450px; margin: 3rem auto; padding: 2rem; text-align: center; background: var(--superficie); border-radius: 12px; box-shadow: 0 4px 16px rgba(27, 27, 58, 0.12); }
.aviso p { color: var(--texto-suave); margin: 0 0 1.25rem; }
.aviso-vacio { grid-column: 1 / -1; padding: 2rem; text-align: center; background: var(--superficie); border: 1px solid var(--borde); border-radius: 12px; color: var(--texto-suave); }
.boton { min-height: 44px; padding: 0 1.5rem; border: 0; border-radius: 8px; background: var(--primario); color: #fff; font: inherit; font-weight: 600; cursor: pointer; }
.boton:disabled { opacity: 0.6; cursor: not-allowed; }

/* Gestión ADMIN */
.admin-categorias {
  margin-top: 2.5rem; padding: 1.5rem; background: var(--superficie); border: 1px solid var(--borde);
  border-radius: 12px; box-shadow: 0 2px 10px rgba(27, 27, 58, 0.06); display: flex; flex-direction: column; gap: 1.25rem;
}
.admin-categorias__cabecera { display: flex; justify-content: space-between; align-items: flex-start; gap: 1rem; flex-wrap: wrap; }
.admin-etiqueta {
  display: inline-block; margin-bottom: 0.35rem; padding: 0.18rem 0.55rem; border-radius: 6px;
  background: var(--cm-primario-suave, #e3e8ff); color: var(--primario); font-size: 0.72rem; font-weight: 700; text-transform: uppercase;
}
.admin-categorias h2 { margin: 0; font-size: 1.3rem; }
.admin-subtitulo { margin: 0.3rem 0 0; color: var(--texto-suave); font-size: 0.92rem; }
.admin-contador { padding: 0.25rem 0.75rem; border-radius: 999px; background: var(--suave); color: var(--texto); font-size: 0.8rem; font-weight: 600; white-space: nowrap; }

.admin-crear { display: flex; align-items: flex-end; gap: 0.75rem; flex-wrap: wrap; }
.admin-crear__campo { flex: 1 1 240px; min-width: 0; display: flex; flex-direction: column; gap: 0.35rem; }
.admin-crear__campo label { font-size: 0.85rem; font-weight: 600; color: var(--texto); }
.admin-crear__campo input, .admin-item__input {
  width: 100%; min-height: 44px; padding: 0.55rem 0.85rem; border: 1px solid var(--borde); border-radius: 8px;
  background: var(--cm-campo, #f1efff); color: var(--texto); font: inherit;
}
.admin-crear__btn { white-space: nowrap; }

.admin-alerta { margin: 0; padding: 0.75rem 1rem; border-radius: 8px; font-size: 0.9rem; font-weight: 500; }
.admin-alerta--error { background: var(--cm-error-fondo, #fdb9b9); border: 1px solid var(--cm-error-borde, #b31b25); color: var(--cm-error, #b31b25); }
.admin-alerta--exito { background: var(--cm-exito-fondo, #dcfae6); border: 1px solid var(--cm-exito, #067647); color: var(--cm-exito, #067647); }
.admin-estado { margin: 0; color: var(--texto-suave); font-size: 0.92rem; }

.admin-lista { list-style: none; margin: 0; padding: 0; display: grid; gap: 0.75rem; }
.admin-item {
  display: flex; justify-content: space-between; align-items: center; gap: 1rem; padding: 0.85rem 1rem;
  border: 1px solid var(--borde); border-radius: 10px; background: var(--cm-campo, #f1efff);
}
.admin-item__info { flex: 1 1 auto; min-width: 0; display: flex; flex-direction: column; gap: 0.3rem; }
.admin-item__info strong { font-size: 1rem; overflow-wrap: anywhere; }
.admin-item__meta { display: flex; align-items: center; gap: 0.6rem; flex-wrap: wrap; }
.estado-cat {
  display: inline-flex; align-items: center; padding: 0.15rem 0.6rem; border-radius: 999px;
  font-size: 0.75rem; font-weight: 700;
}
.estado-cat--activa { background: var(--cm-exito-fondo, #dcfae6); color: var(--cm-exito, #067647); }
.estado-cat--inactiva { background: var(--cm-error-fondo, #fdb9b9); color: var(--cm-error, #b31b25); }
.conteo-cat { font-size: 0.8rem; color: var(--texto-suave); }

.admin-item__acciones { display: flex; align-items: center; gap: 0.5rem; flex-wrap: wrap; flex-shrink: 0; }
.btn-admin {
  min-height: 40px; padding: 0 0.9rem; border: 1px solid var(--borde); border-radius: 8px;
  background: var(--superficie); color: var(--texto); font: inherit; font-size: 0.85rem; font-weight: 600; cursor: pointer;
}
.btn-admin--primario { background: var(--primario); border-color: var(--primario); color: #fff; }
.btn-admin--peligro { background: var(--superficie); border-color: var(--cm-error, #b31b25); color: var(--cm-error, #b31b25); }
.btn-admin:disabled { opacity: 0.6; cursor: not-allowed; }

/* Tablet (768 px): tarjetas pequeñas en 2 columnas */
@media (max-width: 900px) {
  .card-h, .card-v, .s7, .s5 { grid-column: span 12; }
  .card-s, .s4 { grid-column: span 6; }
  .card-h { flex-direction: column; }
  .card-h .foto { flex: none; min-height: 0; height: 200px; }
  .resumen { width: 100%; }
}

/* Celular (360 px): una columna y sin desbordes */
@media (max-width: 600px) {
  .card-s, .s4 { grid-column: span 12; }
  .resumen { padding: 1rem; gap: 0.75rem; flex-wrap: wrap; }
  .cifra { font-size: 1.85rem; }
  .barras { gap: 4px; height: 44px; }
  .barras span { width: 9px; }
  .admin-categorias { padding: 1rem; }
  .admin-crear__btn { width: 100%; }
  .admin-item { flex-direction: column; align-items: stretch; }
  .admin-item__acciones { justify-content: flex-end; }
}
</style>