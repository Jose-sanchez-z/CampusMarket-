<script setup>
// =====================================================================
// S1-T06 · Pantalla de login (HU-03). POST /auth/login según el contrato.
// S4-T03 · Corrección de formularios y errores (HU-01/HU-04):
//   Diseño:
//     - Computador: "iniciar sesion pantalla compu.png" y
//       "errores al iniciar sesion.png" (alerta "Fallo de autenticación",
//       campos en rojo y aviso de Bloq Mayús).
//     - Celular (≤ 767 px): "iniciar sesio modo claro.png" (Grupo 2:
//       BUSY_AUTH, ERR_AUTH_FAIL y ERR_UNVERIFIED).
//   Ajustes frente al mockup, por la revisión UX de S2-T02 ("Cero HTTP"):
//     - Sin "(HTTP 401)" en la alerta.
//     - Sin "intentos restantes": el backend no limita el login (hallazgo H-02
//       de S4-T09); mostrar un contador inventado confundiría.
//   Correcciones:
//     - Doble clic: una sola petición (se ignora el segundo envío).
//     - Espacios: correo sin espacios y en minúsculas; contraseña de solo
//       espacios = vacía (el backend respondía 400 "must not be blank").
//     - Pérdida de conexión / tiempo agotado / 429 / 5xx: mensajes unificados
//       de utils/erroresAuth.js, sin códigos técnicos.
//     - Cuenta pendiente (403): "Verificar ahora" lleva al código CON el correo
//       (antes la pantalla del código no sabía a qué correo se envió).
//     - El correo llega escrito desde la verificación y la recuperación.
// =====================================================================
import { computed, nextTick, onMounted, ref } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { useAuth } from '@/stores/auth'
import { reenviarCodigo } from '@/services/authService'
import { normalizarCorreo, validarLogin } from '@/utils/validaciones'
import { mensajeErrorApi, tituloErrorApi, erroresDeCampo } from '@/utils/erroresAuth'
import { useEsMovil } from '@/composables/useEsMovil'
import logo from '@/assets/img/logo-claro.png'

const route = useRoute()
const router = useRouter()
const esMovil = useEsMovil()
const { iniciarSesion, marcarPendiente } = useAuth()

const TEXTOS = {
  titulo: 'Iniciar sesión',
  subtitulo: 'Ingresa tus credenciales del campus universitario',
  subtituloCargando: 'Validando tus credenciales…',
  correo: 'Correo electrónico',
  correoEjemplo: 'estudiante@gmail.com',
  password: 'Contraseña',
  olvido: '¿Olvidaste tu contraseña?',
  mostrar: 'Mostrar contraseña',
  ocultar: 'Ocultar contraseña',
  boton: 'Iniciar sesión',
  botonCargando: 'Iniciando sesión…',
  conectando: 'Conectando con el servidor de autenticación…',
  sinCuenta: '¿No tienes cuenta?',
  registrate: 'Regístrate aquí',
  volver: 'Volver',
  // 401 (CA-03-02 del mockup "errores al iniciar sesion.png")
  fallaTitulo: 'Fallo de autenticación',
  fallaTexto: 'Correo o contraseña incorrectos. Revisa tus datos e inténtalo de nuevo.',
  bloqMayus: 'Revisa que la tecla Bloq Mayús no esté activa.',
  bloqMayusActiva: 'Bloq Mayús está activada.',
  // 403 (ERR_UNVERIFIED del mockup móvil)
  pendienteTitulo: 'Cuenta pendiente de verificación',
  pendienteTexto:
    'Revisa tu bandeja de entrada o verifica tu código antes de entrar. Tu cuenta no podrá comprar ni vender sin validar el correo.',
  pendienteBoton: 'Verificar ahora',
  noRecibiste: '¿No recibiste el código?',
  reenviar: 'Reenviar',
  reenviando: 'Enviando…',
  // Avisos al llegar desde otras pantallas
  avisoVerificada: 'Tu cuenta quedó verificada. Ya puedes iniciar sesión.',
  avisoContrasena: 'Tu contraseña se actualizó. Inicia sesión con la nueva contraseña.'
}

// Mapa de los errores por campo del backend (400 VALIDACION_INVALIDA).
const CAMPOS_BACKEND = {
  correo: { campo: 'correo', mensaje: 'Escribe tu correo electrónico.' },
  password: { campo: 'password', mensaje: 'Escribe tu contraseña.' }
}

// El correo puede venir de la verificación (?correo=) o de la recuperación (history.state).
const correoInicial =
  (typeof route.query.correo === 'string' && route.query.correo) ||
  (typeof window.history.state?.correo === 'string' && window.history.state.correo) ||
  ''
const avisoInicial = { verificada: TEXTOS.avisoVerificada, contrasena: TEXTOS.avisoContrasena }[
  window.history.state?.aviso
]

const correo = ref(normalizarCorreo(correoInicial))
const password = ref('')
const verPassword = ref(false)
const enviando = ref(false)
const intentado = ref(false)
const bloqMayus = ref(false)
const aviso = ref(avisoInicial || '')

// Resultado del último intento: null | 'credenciales' | 'pendiente' | 'general'
const falla = ref(null)
const errorGeneral = ref({ titulo: '', texto: '' })
const erroresServidor = ref({ correo: '', password: '' })
const reenvio = ref({ enviando: false, error: '' })

const correoRef = ref(null)
const passwordRef = ref(null)

const erroresCliente = computed(() =>
  intentado.value ? validarLogin({ correo: correo.value, password: password.value }) : { correo: '', password: '' }
)
const errorCorreo = computed(() => erroresCliente.value.correo || erroresServidor.value.correo)
const errorPassword = computed(() => erroresCliente.value.password || erroresServidor.value.password)
const credencialesMal = computed(() => falla.value === 'credenciales')

onMounted(async () => {
  await nextTick()
  ;(correo.value ? passwordRef : correoRef).value?.focus()
})

/** Al escribir se quita el estado de error del intento anterior. */
function alEscribir() {
  falla.value = null
  erroresServidor.value = { correo: '', password: '' }
}

/** Detecta Bloq Mayús en cada tecla (aviso del mockup). */
function revisarBloqMayus(evento) {
  if (typeof evento.getModifierState === 'function') bloqMayus.value = evento.getModifierState('CapsLock')
}

async function enviar() {
  if (enviando.value) return // doble clic o Enter repetido: una sola petición
  intentado.value = true
  aviso.value = ''
  falla.value = null
  erroresServidor.value = { correo: '', password: '' }
  correo.value = normalizarCorreo(correo.value)

  const errores = validarLogin({ correo: correo.value, password: password.value })
  if (errores.correo || errores.password) {
    await nextTick()
    ;(errores.correo ? correoRef : passwordRef).value?.focus()
    return
  }

  enviando.value = true
  try {
    await iniciarSesion({ correo: correo.value, password: password.value })
    password.value = ''
    const redir =
      typeof route.query.redirect === 'string' &&
      route.query.redirect.startsWith('/') &&
      !route.query.redirect.startsWith('//')
        ? route.query.redirect
        : null
    await router.push(redir || { name: 'inicio' })
  } catch (e) {
    await mostrarError(e)
  } finally {
    enviando.value = false
  }
}

// Mensajes según la respuesta del backend (AuthController.login)
async function mostrarError(e) {
  if (e?.status === 401) {
    falla.value = 'credenciales'
    await nextTick()
    passwordRef.value?.focus()
  } else if (e?.status === 403) {
    falla.value = 'pendiente'
    marcarPendiente(correo.value)
  } else if (e?.status === 400 && e.datos?.campos && Object.keys(e.datos.campos).length) {
    erroresServidor.value = { correo: '', password: '', ...erroresDeCampo(e.datos, CAMPOS_BACKEND) }
  } else {
    falla.value = 'general'
    errorGeneral.value = { titulo: tituloErrorApi(e), texto: mensajeErrorApi(e) }
  }
}

/** Cuenta pendiente: ir a la pantalla del código con el correo. */
function irAVerificar(state = {}) {
  router.push({ name: 'verificar-codigo', query: { correo: correo.value }, state })
}

/** Cuenta pendiente: pedir un código nuevo (POST /auth/reenviartoken) y pasar a escribirlo. */
async function reenviar() {
  if (reenvio.value.enviando) return
  reenvio.value = { enviando: true, error: '' }
  try {
    await reenviarCodigo({ correo: correo.value })
    irAVerificar({ enviadoEn: Date.now() })
  } catch (e) {
    reenvio.value.error = mensajeErrorApi(e)
  } finally {
    reenvio.value.enviando = false
  }
}

function volver() {
  if (window.history.state?.back) router.back()
  else router.push({ name: 'bienvenida' })
}
</script>

<template>
  <div class="cm-pagina-acceso" :class="{ 'pagina-login--movil': esMovil }">
    <section class="tarjeta-login" :class="{ 'tarjeta-login--movil': esMovil }" aria-labelledby="titulo-login">
      <button type="button" class="volver" :aria-label="TEXTOS.volver" @click="volver">
        <span class="material-symbols-outlined" aria-hidden="true">arrow_back</span>
      </button>
      <img class="logo" :src="logo" alt="CampusMarket" width="64" height="64" />
      <h1 id="titulo-login">{{ TEXTOS.titulo }}</h1>
      <p class="subtitulo">{{ enviando ? TEXTOS.subtituloCargando : TEXTOS.subtitulo }}</p>

      <form novalidate :aria-busy="enviando" @submit.prevent="enviar">
        <!-- Avisos al llegar (cuenta verificada / contraseña cambiada) -->
        <div v-if="aviso" class="alerta alerta--exito" role="status">
          <span class="material-symbols-outlined" aria-hidden="true">check_circle</span>
          <p class="alerta__texto">{{ aviso }}</p>
        </div>

        <!-- 401: Fallo de autenticación -->
        <div v-if="credencialesMal" class="alerta alerta--error" role="alert">
          <span class="material-symbols-outlined" aria-hidden="true">error</span>
          <div>
            <p class="alerta__titulo">{{ TEXTOS.fallaTitulo }}</p>
            <p class="alerta__texto">{{ TEXTOS.fallaTexto }}</p>
          </div>
        </div>

        <!-- 403: cuenta pendiente -->
        <div v-if="falla === 'pendiente'" class="alerta alerta--pendiente" role="alert">
          <span class="material-symbols-outlined" aria-hidden="true">warning</span>
          <div class="alerta__cuerpo">
            <p class="alerta__titulo">{{ TEXTOS.pendienteTitulo }}</p>
            <p class="alerta__texto">{{ TEXTOS.pendienteTexto }}</p>
            <button type="button" class="boton-pendiente" @click="irAVerificar()">
              <span class="material-symbols-outlined" aria-hidden="true">verified</span>
              {{ TEXTOS.pendienteBoton }}
            </button>
            <p v-if="reenvio.error" class="alerta__texto alerta__texto--error">{{ reenvio.error }}</p>
          </div>
        </div>

        <!-- Sin conexión, 429, 5xx... -->
        <div v-if="falla === 'general'" class="alerta alerta--error" role="alert">
          <span class="material-symbols-outlined" aria-hidden="true">wifi_off</span>
          <div>
            <p class="alerta__titulo">{{ errorGeneral.titulo }}</p>
            <p class="alerta__texto">{{ errorGeneral.texto }}</p>
          </div>
        </div>

        <label for="login-correo">{{ TEXTOS.correo }}</label>
        <div class="campo" :class="{ 'campo--error': errorCorreo || credencialesMal }">
          <span class="material-symbols-outlined campo__icono" aria-hidden="true">mail</span>
          <input
            id="login-correo"
            ref="correoRef"
            v-model="correo"
            type="email"
            inputmode="email"
            autocomplete="username"
            autocapitalize="none"
            spellcheck="false"
            maxlength="150"
            :placeholder="TEXTOS.correoEjemplo"
            :disabled="enviando"
            :aria-invalid="!!errorCorreo || credencialesMal"
            :aria-describedby="errorCorreo ? 'login-correo-error' : undefined"
            @input="alEscribir"
          />
          <span v-if="credencialesMal" class="material-symbols-outlined campo__estado" aria-hidden="true">cancel</span>
        </div>
        <p v-if="errorCorreo" id="login-correo-error" class="error-campo">
          <span class="material-symbols-outlined" aria-hidden="true">error</span>{{ errorCorreo }}
        </p>

        <div class="fila-etiqueta">
          <label for="login-password">{{ TEXTOS.password }}</label>
          <!-- S2-T03 (HU-04): lleva a la recuperación con el correo ya escrito -->
          <RouterLink
            v-if="!esMovil"
            :to="{ name: 'recuperar-contrasena', state: { correo: correo.trim() } }"
            class="enlace"
          >{{ TEXTOS.olvido }}</RouterLink>
        </div>
        <div class="campo" :class="{ 'campo--error': errorPassword || credencialesMal }">
          <span class="material-symbols-outlined campo__icono" aria-hidden="true">lock</span>
          <input
            id="login-password"
            ref="passwordRef"
            v-model="password"
            :type="verPassword ? 'text' : 'password'"
            autocomplete="current-password"
            :disabled="enviando"
            :aria-invalid="!!errorPassword || credencialesMal"
            :aria-describedby="errorPassword || credencialesMal || bloqMayus ? 'login-password-ayuda' : undefined"
            @input="alEscribir"
            @keydown="revisarBloqMayus"
            @keyup="revisarBloqMayus"
          />
          <button
            type="button"
            class="ver"
            :aria-label="verPassword ? TEXTOS.ocultar : TEXTOS.mostrar"
            :aria-pressed="verPassword"
            :disabled="enviando"
            @click="verPassword = !verPassword"
          >
            <span class="material-symbols-outlined" aria-hidden="true">{{ verPassword ? 'visibility_off' : 'visibility' }}</span>
          </button>
        </div>
        <div id="login-password-ayuda">
          <p v-if="errorPassword" class="error-campo">
            <span class="material-symbols-outlined" aria-hidden="true">error</span>{{ errorPassword }}
          </p>
          <p v-else-if="credencialesMal" class="error-campo">
            <span class="material-symbols-outlined" aria-hidden="true">error</span>{{ TEXTOS.bloqMayus }}
          </p>
          <p v-if="bloqMayus" class="aviso-mayus">
            <span class="material-symbols-outlined" aria-hidden="true">keyboard_capslock</span>{{ TEXTOS.bloqMayusActiva }}
          </p>
        </div>
        <RouterLink
          v-if="esMovil"
          :to="{ name: 'recuperar-contrasena', state: { correo: correo.trim() } }"
          class="enlace enlace--derecha"
        >{{ TEXTOS.olvido }}</RouterLink>

        <button type="submit" class="boton-ingresar" :disabled="enviando || falla === 'pendiente'" :aria-busy="enviando">
          <span v-if="enviando" class="giro" aria-hidden="true"></span>
          {{ enviando ? TEXTOS.botonCargando : TEXTOS.boton }}
          <span v-if="!enviando" class="material-symbols-outlined" aria-hidden="true">login</span>
        </button>
        <p v-if="enviando" class="conectando" role="status">{{ TEXTOS.conectando }}</p>
      </form>

      <p v-if="falla === 'pendiente'" class="pie-tarjeta">
        {{ TEXTOS.noRecibiste }}
        <button type="button" class="enlace-boton" :disabled="reenvio.enviando" @click="reenviar">
          {{ reenvio.enviando ? TEXTOS.reenviando : TEXTOS.reenviar }}
        </button>
      </p>
      <p v-else class="pie-tarjeta">
        {{ TEXTOS.sinCuenta }} <RouterLink :to="{ name: 'registro' }">{{ TEXTOS.registrate }}</RouterLink>
      </p>
    </section>
  </div>
</template>

<style scoped>
.tarjeta-login {
  position: relative; width: 100%; max-width: 540px; margin: 0 auto; padding: 2rem;
  background: #ffffff; border: 1px solid #dcdcf0; border-radius: 16px;
  box-shadow: 0 8px 30px rgba(27, 27, 58, 0.12); color: #1b1b3a; text-align: left;
}
.logo { display: block; margin: 0 auto 0.75rem; }
h1 { text-align: center; margin: 0 0 0.25rem; font-size: 1.75rem; }
.subtitulo { text-align: center; margin: 0 0 1.5rem; color: #5b5b7a; font-size: 0.9rem; }
label { display: block; margin: 1rem 0 0.35rem; font-size: 0.85rem; font-weight: 600; }

/* Campo con icono a la izquierda (mail / lock) y acción o estado a la derecha */
.campo { position: relative; display: flex; align-items: center; }
.campo__icono { position: absolute; left: 0.75rem; font-size: 20px; color: #5b5b7a; pointer-events: none; }
.campo__estado { position: absolute; right: 0.75rem; font-size: 20px; color: #b31b25; pointer-events: none; }
input {
  width: 100%; min-height: 44px; padding: 0.6rem 2.75rem 0.6rem 2.6rem; border: 1px solid #dcdcf0;
  border-radius: 8px; background: #f3f3fc; color: inherit; font: inherit;
}
input:focus { border-color: #0050d4; outline: none; }
input:focus-visible { outline: 3px solid #0050d4; outline-offset: 1px; }
input:disabled { opacity: 0.6; }
.campo--error input { border-color: #b31b25; background: #fff7f7; }
.campo--error .campo__icono { color: #b31b25; }

.fila-etiqueta { display: flex; justify-content: space-between; align-items: baseline; gap: 0.5rem; }
.enlace, .pie-tarjeta a { color: #0050cf; font-size: 0.85rem; font-weight: 600; }
.enlace--derecha { display: block; margin-top: 0.5rem; text-align: right; }
input[aria-invalid='true'] { border-color: #c62828; }
.enlace { justify-self: start; }
.enlace, .pie-tarjeta a, .alerta a { color: #0050cf; font-size: 0.85rem; }
.campo-password { position: relative; }
.campo-password input { padding-right: 5.5rem; }
.ver {
  position: absolute; right: 0.25rem; width: 44px; height: 44px; display: inline-flex;
  align-items: center; justify-content: center; border: 0; border-radius: 8px;
  background: transparent; color: #5b5b7a; cursor: pointer;
}
.ver:focus-visible { outline: 3px solid #0050d4; outline-offset: -3px; }
.campo--error .ver { color: #b31b25; }

.error-campo, .aviso-mayus {
  display: flex; align-items: center; gap: 0.3rem; margin: 0.35rem 0 0; font-size: 0.8rem;
}
.error-campo { color: #b31b25; }
.aviso-mayus { color: #8a4b00; }
.error-campo .material-symbols-outlined, .aviso-mayus .material-symbols-outlined { font-size: 16px; }

/* Alertas (mismo esquema que el mockup: icono + título + texto) */
.alerta {
  display: flex; align-items: flex-start; gap: 0.6rem; margin-bottom: 0.5rem;
  padding: 0.85rem 1rem; border-radius: 8px; font-size: 0.85rem;
}
.alerta p { margin: 0; }
.alerta__titulo { font-weight: 700; }
.alerta__cuerpo { display: flex; flex-direction: column; gap: 0.35rem; flex: 1; }
.alerta--error { background: #fdb9b9; border: 1px solid #b31b25; color: #8e1b1b; }
.alerta--exito { background: #dcfae6; border: 1px solid #067647; color: #065f3b; }
.alerta--pendiente { background: #fffbeb; border: 1px solid #d97706; color: #78350f; }
.alerta__texto--error { color: #8e1b1b; }
.boton-pendiente {
  display: inline-flex; align-items: center; justify-content: center; gap: 0.4rem;
  min-height: 44px; margin-top: 0.4rem; border: 0; border-radius: 6px;
  background: #b45309; color: #fff; font: inherit; font-weight: 600; cursor: pointer;
}
.boton-pendiente:focus-visible, .boton-ingresar:focus-visible, .volver:focus-visible {
  outline: 3px solid #0050d4; outline-offset: 2px;
}

.boton-ingresar {
  width: 100%; min-height: 48px; margin-top: 1.5rem; border: 0; border-radius: 8px;
  display: inline-flex; align-items: center; justify-content: center; gap: 0.5rem;
  background: #0050cf; color: #fff; font: inherit; font-weight: 600; cursor: pointer;
}
.boton-ingresar:disabled { background: #e0e0ff; color: #5b5b7a; cursor: not-allowed; }
/* Mientras inicia sesión se mantiene azul (estado BUSY_AUTH del mockup) */
.boton-ingresar[aria-busy='true'] { background: #0050cf; color: #fff; opacity: 0.85; cursor: wait; }
.boton-ingresar .material-symbols-outlined { font-size: 20px; }
.giro {
  width: 18px; height: 18px; border: 2px solid rgba(255, 255, 255, 0.45); border-top-color: #fff;
  border-radius: 50%; animation: girar 0.8s linear infinite;
}
@keyframes girar { to { transform: rotate(360deg); } }
@media (prefers-reduced-motion: reduce) { .giro { animation-duration: 2s; } }
.conectando { text-align: center; margin: 0.5rem 0 0; font-size: 0.8rem; color: #5b5b7a; }

.pie-tarjeta { text-align: center; margin: 1.25rem 0 0; font-size: 0.85rem; color: #5b5b7a; }
.enlace-boton {
  min-height: 44px; padding: 0 0.25rem; border: 0; background: transparent;
  color: #0050cf; font: inherit; font-weight: 600; cursor: pointer; text-decoration: underline;
}
.volver {
  display: none; position: absolute; top: 1rem; left: 1rem; width: 44px; height: 44px;
  align-items: center; justify-content: center; border: 0; border-radius: 10px;
  background: #e8e8fb; color: #1b1b3a; cursor: pointer;
}

/* Celular (mockup 390 px): pantalla completa, flecha para volver y logo pequeño arriba */
.pagina-login--movil { padding: 0; align-items: stretch; }
.tarjeta-login--movil {
  border: 0; border-radius: 0; box-shadow: none; min-height: 100vh; padding: 1.25rem;
  display: flex; flex-direction: column;
}
.tarjeta-login--movil .volver { display: inline-flex; }
.tarjeta-login--movil .logo { width: 44px; height: 44px; margin-top: 0.25rem; }
.tarjeta-login--movil h1 { text-align: left; font-size: 1.5rem; margin-top: 1rem; }
.tarjeta-login--movil .subtitulo { text-align: left; }
.tarjeta-login--movil form { display: flex; flex-direction: column; }
.tarjeta-login--movil .boton-ingresar { margin-top: 2rem; }
.tarjeta-login--movil .alerta--error { background: #ef4444; border-color: #dc2626; color: #fff; }
</style>
