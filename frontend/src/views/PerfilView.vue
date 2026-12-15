<script setup>
// S2-T04 · Pantalla "Mi Perfil" (HU-05), según el mockup Diseno/Sprint2/HU-05_Perfil.png.
// - Muestra el perfil con GET /usuarios/yo y permite editar el nombre (PATCH /usuarios/yo).
// - Agrega y elimina contactos (POST / DELETE /usuarios/yo/contactos).
// - Interruptor público/privado por contacto (PATCH /usuarios/yo/contactos/{id}).
// - Valida el formato del contacto ANTES de enviarlo, con las mismas reglas del backend.
// - "Vista pública" (CA-05-01 / CA-05-02): solo muestra los contactos públicos; los privados
//   nunca aparecen ni ocupan espacio ahí. El correo de la cuenta tampoco se muestra.
// Estados del mockup: cargando, error de formato, éxito y vacío (sin contactos).
import AvatarUsuario from '@/components/AvatarUsuario.vue'
import ConfirmarDialogo from '@/components/ConfirmarDialogo.vue'
import { validarImagen, TIPOS_IMAGEN_PERMITIDOS } from '@/utils/imagen'
import { listarCompras } from '@/services/productosService'
import { formatearCOP } from '@/utils/descuentos'
import { ref, reactive, computed, nextTick, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { BaseAlert, BaseButton, BaseInput, FormField } from '@/components/ui'
import { useAuth } from '@/stores/auth'
import {
  subirFoto, quitarFoto,
  obtenerPerfil,
  actualizarNombre,
  agregarContacto,
  cambiarVisibilidad,
  eliminarContacto,
  mensajeDeError,
} from '@/services/perfilService'
import {
  TIPOS_CONTACTO,
  NOMBRE_PERFIL_MAX,
  VALOR_CONTACTO_MAX,
  infoTipo,
  validarContacto,
  validarNombrePerfil,
  normalizarNombrePerfil,
  formatearContacto,
  contactosPublicos,
  dominioCorreo,
} from '@/utils/contactos'

const router = useRouter()
const { actualizarUsuario, cerrarSesion } = useAuth()

const estado = ref('cargando') // 'cargando' | 'listo' | 'error'
const errorCarga = ref('')
const perfil = ref(null)
const selectorFoto = ref(null)
const confirmarFoto = ref(false)
const guardandoFoto = ref(false)
const errorFoto = ref('')

function elegirFoto(evento) {
  const archivo = evento.target.files[0]
  evento.target.value = ''
  if (!archivo) return
  errorFoto.value = validarImagen(archivo)
  if (!errorFoto.value) cambiarFoto(archivo)
}

async function cambiarFoto(archivo) {
  if (guardandoFoto.value) return
  guardandoFoto.value = true
  errorFoto.value = ''
  try {
    if (archivo) perfil.value.fotoUrl = (await subirFoto(archivo)).fotoUrl
    else {
      await quitarFoto()
      perfil.value.fotoUrl = null
    }
    actualizarUsuario({ fotoUrl: perfil.value.fotoUrl })
  } catch (error) {
    errorFoto.value = mensajeDeError(error, 'No pudimos actualizar la foto.')
  } finally {
    confirmarFoto.value = false
    guardandoFoto.value = false
  }
}

// Avisos generales (banner superior del mockup)
const aviso = reactive({ tipo: '', texto: '' })
function mostrarAviso(tipo, texto) {
  aviso.tipo = tipo
  aviso.texto = texto
}
function limpiarAviso() {
  aviso.tipo = ''
  aviso.texto = ''
}

// Si la sesión venció (401) se limpia el estado y se manda al login.
async function revisarSesion(error) {
  if (error?.status === 401) {
    await cerrarSesion()
    router.push({ name: 'login' })
    return true
  }
  return false
}

async function cargar() {
  estado.value = 'cargando'
  limpiarAviso()
  try {
    perfil.value = await obtenerPerfil()
    if (!Array.isArray(perfil.value.contactos)) perfil.value.contactos = []
    estado.value = 'listo'
  } catch (error) {
    if (await revisarSesion(error)) return
    errorCarga.value = mensajeDeError(error, 'No pudimos cargar tu perfil.')
    estado.value = 'error'
  }
}

// --------------------------------------------------------------- nombre
const editandoNombre = ref(false)
const nombreBorrador = ref('')
const errorNombre = ref('')
const guardandoNombre = ref(false)
const campoNombre = ref(null)

async function editarNombre() {
  nombreBorrador.value = perfil.value.nombre
  errorNombre.value = ''
  editandoNombre.value = true
  await nextTick()
  campoNombre.value?.focus()
}

function cancelarNombre() {
  editandoNombre.value = false
  errorNombre.value = ''
}

async function guardarNombre() {
  errorNombre.value = validarNombrePerfil(nombreBorrador.value)
  if (errorNombre.value) return
  const nombre = normalizarNombrePerfil(nombreBorrador.value)
  if (nombre === perfil.value.nombre) {
    editandoNombre.value = false
    return
  }
  guardandoNombre.value = true
  limpiarAviso()
  try {
    const actualizado = await actualizarNombre(nombre)
    perfil.value.nombre = actualizado?.nombre ?? nombre
    actualizarUsuario({ nombre: perfil.value.nombre })
    editandoNombre.value = false
    mostrarAviso('exito', 'Tu nombre se actualizó correctamente.')
  } catch (error) {
    if (await revisarSesion(error)) return
    errorNombre.value = mensajeDeError(error, 'No se pudo guardar el nombre.')
  } finally {
    guardandoNombre.value = false
  }
}

// ------------------------------------------------------------ contactos
const contactos = computed(() => perfil.value?.contactos ?? [])
const publicos = computed(() => contactosPublicos(contactos.value))
const totalTexto = computed(() => {
  const n = contactos.value.length
  return `${n} registrado${n === 1 ? '' : 's'}`
})

const nuevo = reactive({ tipo: 'WHATSAPP', valor: '', esPublico: false })
const errorValor = ref('')
const agregando = ref(false)
const tipoNuevo = computed(() => infoTipo(nuevo.tipo))

function alCambiarTipo() {
  errorValor.value = ''
}

async function agregar() {
  limpiarAviso()
  errorValor.value = validarContacto(nuevo.tipo, nuevo.valor)
  if (errorValor.value) {
    mostrarAviso('error', 'El formato del contacto no es válido. Verifica el número o correo ingresado.')
    return
  }
  agregando.value = true
  try {
    const creado = await agregarContacto({ ...nuevo })
    perfil.value.contactos.push(creado)
    nuevo.valor = ''
    nuevo.esPublico = false
    mostrarAviso('exito', `${infoTipo(creado.tipo).nombre} agregado a tus canales de contacto.`)
  } catch (error) {
    if (await revisarSesion(error)) return
    const mensaje = mensajeDeError(error, 'No se pudo agregar el contacto.')
    if (error?.status === 422) {
      errorValor.value = mensaje
      mostrarAviso('error', 'El formato del contacto no es válido. Verifica el número o correo ingresado.')
    } else {
      mostrarAviso('error', mensaje)
    }
  } finally {
    agregando.value = false
  }
}

// Contactos con una petición en curso (para bloquear el interruptor y el botón eliminar)
const ocupados = reactive({})

async function alternarVisibilidad(contacto) {
  if (ocupados[contacto.id]) return
  const anterior = contacto.esPublico
  contacto.esPublico = !anterior // se ve al instante; si falla se revierte
  ocupados[contacto.id] = true
  limpiarAviso()
  try {
    const actualizado = await cambiarVisibilidad(contacto.id, contacto.esPublico)
    contacto.esPublico = Boolean(actualizado?.esPublico ?? contacto.esPublico)
  } catch (error) {
    contacto.esPublico = anterior
    if (await revisarSesion(error)) return
    mostrarAviso('error', mensajeDeError(error, 'No se pudo cambiar la visibilidad del contacto.'))
  } finally {
    delete ocupados[contacto.id]
  }
}

async function eliminar(contacto) {
  if (ocupados[contacto.id]) return
  ocupados[contacto.id] = true
  limpiarAviso()
  try {
    await eliminarContacto(contacto.id)
    perfil.value.contactos = perfil.value.contactos.filter((c) => c.id !== contacto.id)
    mostrarAviso('exito', `${infoTipo(contacto.tipo).nombre} eliminado de tus canales de contacto.`)
  } catch (error) {
    if (await revisarSesion(error)) return
    if (error?.status === 404) {
      // Ya no existe en el servidor: se quita también de la vista.
      perfil.value.contactos = perfil.value.contactos.filter((c) => c.id !== contacto.id)
    }
    mostrarAviso('error', mensajeDeError(error, 'No se pudo eliminar el contacto.'))
  } finally {
    delete ocupados[contacto.id]
  }
}

const compras = ref(null)
const errorCompras = ref(false)

async function cargarCompras() {
  errorCompras.value = false
  try {
    compras.value = await listarCompras()
  } catch {
    errorCompras.value = true
  }
}

onMounted(cargar)
onMounted(cargarCompras)
</script>

<template>
  <section class="perfil" aria-labelledby="titulo-perfil">
    <h1 id="titulo-perfil" class="solo-lectores">Mi perfil</h1>

    <!-- Estado: cargando -->
    <div v-if="estado === 'cargando'" class="rejilla" aria-busy="true">
      <div class="columna">
        <div class="tarjeta esqueleto esqueleto--cabecera"></div>
        <div class="tarjeta esqueleto esqueleto--lista"></div>
      </div>
      <div class="tarjeta esqueleto esqueleto--publica"></div>
      <p class="solo-lectores" role="status">Cargando tu perfil…</p>
    </div>

    <!-- Estado: error al cargar -->
    <div v-else-if="estado === 'error'" class="tarjeta error-carga">
      <BaseAlert tipo="error" titulo="No pudimos cargar tu perfil">{{ errorCarga }}</BaseAlert>
      <BaseButton icon="refresh" @click="cargar">Reintentar</BaseButton>
    </div>

    <div v-else class="rejilla">
      <div class="columna">
        <!-- Cabecera del perfil -->
        <article class="tarjeta cabecera-perfil">
          <AvatarUsuario :nombre="perfil.nombre" :url="perfil.fotoUrl" :tamano="64" />
          <div class="datos">
            <p class="sobretitulo">Perfil de vendedor</p>

            <form v-if="editandoNombre" class="form-nombre" novalidate @submit.prevent="guardarNombre" @keydown.esc="cancelarNombre">
              <FormField id="perfil-nombre" label="Nombre completo" :error="errorNombre" estado-icono="" :estado="`${normalizarNombrePerfil(nombreBorrador).length} / ${NOMBRE_PERFIL_MAX}`">
                <BaseInput ref="campoNombre" v-model="nombreBorrador" icon="person" autocomplete="name" :maxlength="NOMBRE_PERFIL_MAX + 20" />
              </FormField>
              <div class="acciones-nombre">
                <BaseButton type="submit" size="sm" :loading="guardandoNombre">Guardar</BaseButton>
                <BaseButton variant="secondary" size="sm" :disabled="guardandoNombre" @click="cancelarNombre">Cancelar</BaseButton>
              </div>
            </form>

            <div v-else class="nombre">
              <h2 :title="perfil.nombre">{{ perfil.nombre }}</h2>
              <button type="button" class="boton-icono" aria-label="Editar nombre" title="Editar nombre" @click="editarNombre">
                <span class="material-symbols-outlined" aria-hidden="true">edit</span>
              </button>
            </div>

            <p class="correo">
              <span class="material-symbols-outlined" aria-hidden="true">mail</span>{{ perfil.correo }}
            </p>
          </div>
          <div class="sello">
            <span class="material-symbols-outlined" aria-hidden="true">verified_user</span>
            <div>
              <strong>Cuenta Verificada</strong>
              <span>Acceso {{ dominioCorreo(perfil.correo) }}</span>
            </div>
          </div>
        </article>
        <section class="tarjeta" aria-labelledby="titulo-foto">
          <h2 id="titulo-foto">Foto de perfil</h2>
          <p class="ayuda">JPG, PNG o WEBP de hasta 5 MB. Aparecerá en tus publicaciones.</p>
          <input hidden ref="selectorFoto" type="file" :accept="TIPOS_IMAGEN_PERMITIDOS.join(',')" @change="elegirFoto" />
          <div class="acciones-foto">
            <AvatarUsuario :nombre="perfil.nombre" :url="perfil.fotoUrl" :tamano="64" />
            <BaseButton size="sm" :loading="guardandoFoto" @click="selectorFoto.click()">
              {{ perfil.fotoUrl ? 'Cambiar foto' : 'Subir foto' }}
            </BaseButton>
            <BaseButton v-if="perfil.fotoUrl" size="sm" variant="secondary" :disabled="guardandoFoto"
              @click="confirmarFoto = true">Quitar foto</BaseButton>
          </div>
          <BaseAlert v-if="errorFoto" tipo="error">{{ errorFoto }}</BaseAlert>
          <ConfirmarDialogo :abierto="confirmarFoto" titulo="¿Quitar tu foto de perfil?" texto-confirmar="Quitar foto"
            :ocupado="guardandoFoto" @confirmar="cambiarFoto(null)" @cancelar="confirmarFoto = false" />
        </section>

        <BaseAlert v-if="aviso.texto" :tipo="aviso.tipo">{{ aviso.texto }}</BaseAlert>

        <section class="tarjeta compras" aria-labelledby="titulo-compras">
          <h2 id="titulo-compras">Mis Compras</h2>
          <div v-if="errorCompras" role="alert">
            <p>No pudimos cargar tus compras.</p>
            <BaseButton size="sm" @click="cargarCompras">Reintentar</BaseButton>
          </div>
          <p v-else-if="!compras" role="status">Cargando compras…</p>
          <p v-else-if="!compras.length" class="ayuda">Aquí aparecerán las compras que confirme el vendedor.</p>
          <ul v-else class="historial">
            <li v-for="compra in compras" :key="compra.id">
              <RouterLink class="compra" :to="{ name: 'detalle-producto', params: { id: compra.productoId } }">
                <img v-if="compra.imagenUrl" :src="compra.imagenUrl" alt="" loading="lazy" @error="compra.imagenUrl = null" />
                <span v-else class="sin-foto">Sin imagen</span>
                <span class="resumen-compra">
                  <strong>{{ compra.tituloProducto }}</strong>
                  <span>{{ formatearCOP(compra.precio) }} por unidad · Cantidad: {{ compra.cantidad }}</span>
                  <span class="vendedor-compra">Vendedor: {{ compra.vendedorNombre }}</span>
                </span>
              </RouterLink>
              <BaseButton v-if="compra.calificada === false" size="sm"
                :to="{ name: 'detalle-producto', params: { id: compra.productoId }, hash: '#calificar' }">
                Calificar vendedor
              </BaseButton>
              <span v-else class="valoracion" role="img" :aria-label="compra.estrellas + ' de 5 estrellas'">
                {{ '★'.repeat(compra.estrellas) }}{{ '☆'.repeat(5 - compra.estrellas) }}
              </span>
            </li>
          </ul>
        </section>

        <!-- Canales de contacto -->
        <article class="tarjeta" aria-labelledby="titulo-canales">
          <header class="encabezado-canales">
            <div>
              <h2 id="titulo-canales">Canales de Contacto</h2>
              <p class="ayuda">Configura qué medios pueden ver otros estudiantes en tus publicaciones.</p>
            </div>
            <span class="pastilla">{{ totalTexto }}</span>
          </header>

          <ul v-if="contactos.length" class="lista-contactos">
            <li v-for="c in contactos" :key="c.id" class="contacto">
              <span class="icono-canal material-symbols-outlined" aria-hidden="true">{{ infoTipo(c.tipo).icono }}</span>
              <div class="contacto-texto">
                <span class="contacto-tipo">{{ infoTipo(c.tipo).nombre }}</span>
                <span class="contacto-valor" :title="formatearContacto(c.tipo, c.valor)">{{ formatearContacto(c.tipo, c.valor) }}</span>
              </div>
              <button
                type="button"
                role="switch"
                class="interruptor"
                :class="{ activo: c.esPublico }"
                :aria-checked="c.esPublico"
                :aria-label="`${infoTipo(c.tipo).nombre}: visible para otros estudiantes`"
                :disabled="Boolean(ocupados[c.id])"
                @click="alternarVisibilidad(c)"
              >
                <span class="pista" aria-hidden="true"><span class="perilla"></span></span>
                <span class="interruptor-texto">{{ c.esPublico ? 'Público' : 'Privado' }}</span>
              </button>
              <button
                type="button"
                class="boton-icono boton-eliminar"
                :aria-label="`Eliminar ${infoTipo(c.tipo).nombre} ${formatearContacto(c.tipo, c.valor)}`"
                title="Eliminar"
                :disabled="Boolean(ocupados[c.id])"
                @click="eliminar(c)"
              >
                <span class="material-symbols-outlined" aria-hidden="true">delete</span>
              </button>
            </li>
          </ul>

          <!-- Estado: vacío (sin contactos) -->
          <div v-else class="vacio">
            <span class="material-symbols-outlined" aria-hidden="true">contact_phone</span>
            <p><strong>Aún no tienes canales de contacto.</strong></p>
            <p class="ayuda">Agrega al menos uno para que los compradores puedan escribirte.</p>
          </div>

          <!-- Agregar nuevo contacto -->
          <form class="agregar" novalidate @submit.prevent="agregar">
            <div class="agregar-encabezado">
              <h3>Agregar nuevo contacto</h3>
              <span class="ayuda">Se agrega como Privado por defecto</span>
            </div>
            <div class="agregar-fila">
              <label class="solo-lectores" for="nuevo-tipo">Tipo de contacto</label>
              <select id="nuevo-tipo" v-model="nuevo.tipo" class="selector" @change="alCambiarTipo">
                <option v-for="t in TIPOS_CONTACTO" :key="t.id" :value="t.id">{{ t.nombre }}</option>
              </select>
              <FormField id="nuevo-valor" :error="errorValor" error-icono="" ayuda-id="nuevo-valor-ayuda" class="agregar-valor">
                <label class="solo-lectores" for="nuevo-valor">Dato de contacto</label>
                <BaseInput
                  v-model="nuevo.valor"
                  :placeholder="tipoNuevo.placeholder"
                  :maxlength="VALOR_CONTACTO_MAX + 20"
                  :type="nuevo.tipo === 'CORREO' ? 'email' : nuevo.tipo === 'WHATSAPP' || nuevo.tipo === 'TELEFONO' ? 'tel' : 'text'"
                  @input="errorValor = ''"
                />
              </FormField>
              <BaseButton type="submit" icon="add" :loading="agregando">Agregar</BaseButton>
            </div>
            <p v-show="!errorValor" id="nuevo-valor-ayuda" class="ayuda">{{ tipoNuevo.ayuda }}</p>
            <label class="casilla">
              <input v-model="nuevo.esPublico" type="checkbox" />
              Mostrarlo como público (visible para otros estudiantes)
            </label>
          </form>
        </article>
      </div>

      <!-- Vista pública (CA-05-02) -->
      <aside class="tarjeta vista-publica" aria-labelledby="titulo-publica">
        <header class="encabezado-publica">
          <h2 id="titulo-publica">
            <span class="material-symbols-outlined" aria-hidden="true">visibility</span>
            Vista Pública del Vendedor
          </h2>
          <span class="etiqueta-ca">CA-05-02</span>
        </header>
        <p class="ayuda">
          Así ven tu perfil otras personas. Los contactos marcados como <strong>Privado</strong> nunca se muestran ni
          ocupan espacio aquí.
        </p>

        <div class="tarjeta-publica">
          <div class="publica-cabecera">
            <AvatarUsuario :nombre="perfil.nombre" :url="perfil.fotoUrl" />
            <div>
              <p class="publica-nombre">{{ perfil.nombre }}</p>
              <p class="ayuda">Vendedor verificado · {{ dominioCorreo(perfil.correo) }}</p>
            </div>
          </div>
          <p class="subtitulo-canales">Canales disponibles</p>
          <ul v-if="publicos.length" class="lista-publica">
            <li v-for="c in publicos" :key="c.id">
              <span class="material-symbols-outlined" aria-hidden="true">{{ infoTipo(c.tipo).icono }}</span>
              <div>
                <span class="contacto-tipo">{{ infoTipo(c.tipo).nombre }}</span>
                <span class="publica-valor">{{ formatearContacto(c.tipo, c.valor) }}</span>
              </div>
            </li>
          </ul>
          <p v-else class="ayuda sin-publicos">
            No tienes contactos públicos. Activa el interruptor de algún canal para que los compradores puedan escribirte.
          </p>
        </div>
      </aside>
    </div>
  </section>
</template>

<style scoped>
.solo-lectores {
  position: absolute; width: 1px; height: 1px; padding: 0; margin: -1px;
  overflow: hidden; clip: rect(0 0 0 0); white-space: nowrap; border: 0;
}

.rejilla { display: grid; grid-template-columns: minmax(0, 1.45fr) minmax(0, 1fr); gap: var(--cm-esp-lg); align-items: start; }
.columna { display: flex; flex-direction: column; gap: var(--cm-esp-lg); min-width: 0; }

.tarjeta {
  background: var(--cm-superficie);
  border-radius: 12px;
  box-shadow: 0 1px 3px rgba(40, 43, 81, 0.08);
  padding: var(--cm-esp-lg);
  min-width: 0;
}

h2, h3, p { margin: 0; }
.ayuda { font-size: var(--cm-body-sm); line-height: 16px; color: var(--cm-texto-suave); }

.compras { display: grid; gap: 1rem; }
.historial { margin: 0; padding: 0; list-style: none; }
.historial li {
  display: flex; flex-wrap: wrap; align-items: center; gap: 1rem;
  padding: 1rem 0; border-top: 1px solid var(--cm-borde);
}
.compra { flex: 1 1 16rem; display: flex; align-items: center; gap: 1rem; min-width: 0; }
.compra img, .sin-foto { width: 72px; height: 72px; flex: none; border-radius: 8px; object-fit: cover; }
.sin-foto { display: grid; place-items: center; background: #eef0fb; color: #484c60; font-size: 0.8rem; }
.resumen-compra { display: grid; gap: 0.25rem; overflow-wrap: anywhere; }
.resumen-compra strong { color: var(--cm-texto); }
.vendedor-compra { color: var(--cm-texto-suave); font-size: 0.9rem; }
.valoracion { color: #986000; font-size: 1.25rem; }

/* ---------------- Cabecera del perfil ---------------- */
.cabecera-perfil { display: flex; align-items: center; gap: var(--cm-esp-md); position: relative; overflow: hidden; }
.acciones-foto { display: flex; flex-wrap: wrap; align-items: center; gap: var(--cm-esp-sm); margin-top: var(--cm-esp-md); }
.datos { flex: 1; min-width: 0; display: flex; flex-direction: column; gap: var(--cm-esp-xs); }
.sobretitulo { font-size: var(--cm-label-sm); font-weight: 700; letter-spacing: 0.05em; text-transform: uppercase; color: var(--cm-primario); }
.nombre { display: flex; align-items: center; gap: var(--cm-esp-sm); min-width: 0; }
.nombre h2 { font-size: 24px; line-height: 30px; font-weight: 600; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.correo { display: flex; align-items: center; gap: 6px; font-size: var(--cm-body-md); color: var(--cm-texto-suave); overflow-wrap: anywhere; }
.correo .material-symbols-outlined { font-size: 16px; color: var(--cm-primario); }
.form-nombre { display: flex; flex-direction: column; gap: var(--cm-esp-sm); max-width: 420px; }
.acciones-nombre { display: flex; gap: var(--cm-esp-sm); }

.sello {
  flex: none; display: flex; align-items: center; gap: var(--cm-esp-sm);
  padding: 0.6rem 0.9rem; border-radius: var(--cm-radio-lg); background: var(--cm-campo);
}
.sello .material-symbols-outlined { color: var(--cm-primario); font-variation-settings: 'FILL' 1; }
.sello strong { display: block; font-size: var(--cm-label-md); }
.sello span:not(.material-symbols-outlined) { font-size: var(--cm-body-sm); color: var(--cm-texto-suave); }

.boton-icono {
  flex: none; display: inline-grid; place-items: center; width: 32px; height: 32px;
  border: 0; border-radius: var(--cm-radio-lg); background: var(--cm-campo); color: var(--cm-texto); cursor: pointer;
}
.boton-icono .material-symbols-outlined { font-size: 18px; }
.boton-icono:hover:not(:disabled) { background: var(--cm-secundario-fondo); }
.boton-icono:disabled { opacity: 0.5; cursor: not-allowed; }
.boton-icono:focus-visible, .interruptor:focus-visible, .selector:focus-visible, .casilla input:focus-visible {
  outline: 3px solid var(--cm-foco); outline-offset: 2px;
}

/* ---------------- Canales de contacto ---------------- */
.encabezado-canales { display: flex; justify-content: space-between; align-items: flex-start; gap: var(--cm-esp-md); margin-bottom: var(--cm-esp-lg); }
.encabezado-canales h2 { font-size: 20px; line-height: 28px; font-weight: 600; margin-bottom: 2px; }
.pastilla {
  flex: none; padding: 0.3rem 0.9rem; border-radius: 999px; background: var(--cm-secundario-fondo);
  font-size: var(--cm-label-md); font-weight: 600; color: var(--cm-texto);
}

.lista-contactos { list-style: none; margin: 0 0 var(--cm-esp-lg); padding: 0; display: flex; flex-direction: column; gap: var(--cm-esp-sm); }
.contacto {
  display: flex; align-items: center; gap: var(--cm-esp-md);
  padding: var(--cm-esp-md); border-radius: var(--cm-radio-lg); background: var(--cm-campo);
}
.icono-canal {
  flex: none; display: grid; place-items: center; width: 40px; height: 40px; border-radius: var(--cm-radio-lg);
  background: var(--cm-superficie); color: var(--cm-primario); font-size: 20px;
}
.contacto-texto { flex: 1; min-width: 0; display: flex; flex-direction: column; }
.contacto-tipo { display: block; font-size: var(--cm-label-sm); font-weight: 600; color: var(--cm-texto-suave); }
.contacto-valor { font-size: var(--cm-label-lg); font-weight: 600; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }

.interruptor {
  flex: none; display: inline-flex; align-items: center; gap: var(--cm-esp-sm); min-width: 104px;
  padding: 0.35rem 0.6rem; border: 0; border-radius: var(--cm-radio-lg); background: var(--cm-superficie);
  font: inherit; font-size: var(--cm-body-md); color: var(--cm-texto-suave); cursor: pointer;
}
.interruptor:disabled { opacity: 0.6; cursor: progress; }
.pista { position: relative; width: 36px; height: 20px; border-radius: 999px; background: var(--cm-secundario-fondo); transition: background-color 0.15s ease; }
.perilla {
  position: absolute; top: 2px; left: 2px; width: 16px; height: 16px; border-radius: 50%;
  background: var(--cm-superficie); box-shadow: 0 1px 2px rgba(0, 0, 0, 0.2); transition: transform 0.15s ease;
}
.interruptor.activo { color: var(--cm-primario); font-weight: 600; }
.interruptor.activo .pista { background: var(--cm-primario); }
.interruptor.activo .perilla { transform: translateX(16px); }

.boton-eliminar { width: 36px; height: 36px; background: var(--cm-superficie); }
.boton-eliminar:hover:not(:disabled) { color: var(--cm-error); }

.vacio {
  display: flex; flex-direction: column; align-items: center; gap: var(--cm-esp-xs); text-align: center;
  padding: var(--cm-esp-xl) var(--cm-esp-md); margin-bottom: var(--cm-esp-lg);
  border: 1px dashed var(--cm-borde); border-radius: var(--cm-radio-lg); color: var(--cm-texto);
}
.vacio .material-symbols-outlined { font-size: 32px; color: var(--cm-primario); }

.agregar { display: flex; flex-direction: column; gap: var(--cm-esp-sm); padding: var(--cm-esp-md); border-radius: var(--cm-radio-lg); background: var(--cm-campo); }
.agregar-encabezado { display: flex; justify-content: space-between; align-items: baseline; gap: var(--cm-esp-sm); flex-wrap: wrap; }
.agregar-encabezado h3 { font-size: var(--cm-label-lg); font-weight: 600; }
.agregar-fila { display: grid; grid-template-columns: 180px minmax(0, 1fr) auto; gap: var(--cm-esp-sm); align-items: start; }
.agregar-fila :deep(.entrada__input) { background: var(--cm-superficie); min-height: 44px; }
.agregar-fila :deep(.cm-boton) { min-height: 44px; padding-block: 0; }
.selector {
  min-height: 44px; padding: 0 var(--cm-esp-md); border: 1px solid transparent; border-radius: var(--cm-radio);
  background: var(--cm-superficie); color: var(--cm-texto); font: inherit; font-size: var(--cm-body-md);
}
.casilla { display: flex; align-items: center; gap: var(--cm-esp-sm); font-size: var(--cm-body-sm); color: var(--cm-texto); cursor: pointer; }
.casilla input { width: 16px; height: 16px; accent-color: var(--cm-primario); }

/* ---------------- Vista pública ---------------- */
.vista-publica { display: flex; flex-direction: column; gap: var(--cm-esp-md); background: var(--cm-campo); position: sticky; top: var(--cm-esp-md); }
.encabezado-publica { display: flex; justify-content: space-between; align-items: center; gap: var(--cm-esp-sm); }
.encabezado-publica h2 { display: flex; align-items: center; gap: var(--cm-esp-sm); font-size: 18px; line-height: 24px; font-weight: 600; }
.encabezado-publica .material-symbols-outlined { color: var(--cm-primario); }
.etiqueta-ca {
  flex: none; padding: 0.2rem 0.5rem; border-radius: var(--cm-radio); background: var(--cm-superficie);
  font-size: var(--cm-label-sm); font-weight: 700; color: var(--cm-primario);
}
.tarjeta-publica { display: flex; flex-direction: column; gap: var(--cm-esp-md); padding: var(--cm-esp-lg); border-radius: 12px; background: var(--cm-superficie); }
.publica-cabecera { display: flex; align-items: center; gap: var(--cm-esp-md); padding-bottom: var(--cm-esp-md); border-bottom: 1px solid var(--cm-borde); }
.publica-nombre { font-size: 18px; font-weight: 600; overflow-wrap: anywhere; }
.subtitulo-canales { font-size: var(--cm-label-sm); font-weight: 700; letter-spacing: 0.05em; text-transform: uppercase; color: var(--cm-texto-suave); }
.lista-publica { list-style: none; margin: 0; padding: 0; display: flex; flex-direction: column; gap: var(--cm-esp-sm); }
.lista-publica li { display: flex; align-items: center; gap: var(--cm-esp-sm); padding: 0.6rem 0.75rem; border-radius: var(--cm-radio); background: var(--cm-campo); }
.lista-publica .material-symbols-outlined { color: var(--cm-primario); font-size: 18px; }
.publica-valor { display: block; font-size: var(--cm-body-md); overflow-wrap: anywhere; }
.sin-publicos { padding: var(--cm-esp-sm) 0; }

/* ---------------- Cargando / error ---------------- */
.esqueleto { background: var(--cm-campo); animation: pulso 1.2s ease-in-out infinite; }
.esqueleto--cabecera { height: 120px; }
.esqueleto--lista { height: 420px; }
.esqueleto--publica { height: 360px; }
@keyframes pulso { 50% { opacity: 0.5; } }
@media (prefers-reduced-motion: reduce) { .esqueleto { animation: none; } }
.error-carga { display: flex; flex-direction: column; align-items: flex-start; gap: var(--cm-esp-md); max-width: 640px; margin: 0 auto; }

/* ---------------- Celular / tableta ---------------- */
@media (max-width: 900px) {
  .rejilla { grid-template-columns: 1fr; }
  .vista-publica { position: static; }
}
@media (max-width: 600px) {
  .cabecera-perfil { flex-wrap: wrap; }
  .sello { width: 100%; }
  .encabezado-canales { flex-direction: column; }
  .contacto { flex-wrap: wrap; gap: var(--cm-esp-sm); }
  .contacto-texto { flex-basis: calc(100% - 56px); }
  .interruptor { margin-left: 48px; }
  .agregar-fila { grid-template-columns: 1fr; }
  .agregar-fila :deep(.cm-boton) { width: 100%; }
}
</style>
