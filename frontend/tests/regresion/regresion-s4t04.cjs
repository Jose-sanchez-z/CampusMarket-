#!/usr/bin/env node
// =====================================================================
// S4-T04 · Pruebas de regresión de frontend (HU-01 a HU-15).
//
// Recorre en Chromium (Playwright) las pantallas de las 15 historias contra el
// backend y la base REALES, y deja:
//   - un registro con el resultado de cada caso (resultados.json + tabla en consola),
//   - capturas de escritorio (1280 px) y de celular (390 px) con la franja de red
//     (método, ruta, código HTTP y cuerpo de la respuesta) en la parte de abajo.
//
// NO se ejecuta con `npm test` (necesita backend, base y navegador): se corre a mano.
//
// Requisitos (ver docs/evidencias/S4-T04/README.md):
//   1. PostgreSQL con V1–V8 y las semillas S1–S3 recién cargadas
//      (DataBase/scripts/reset.sh --seed). Las pruebas cambian datos: resetear antes de cada corrida.
//   2. Backend en http://localhost:8080 con el correo hacia un SMTP local que guarde los
//      mensajes como .eml en CORREOS_DIR (para leer los códigos de verificación y recuperación).
//   3. Frontend: `npx vite` en http://localhost:5173 con VITE_API_SIMULADA=false.
//   4. Playwright con Chromium disponible para Node (`npm i -D playwright` + `npx playwright install chromium`).
//
// Variables opcionales: WEB_URL, API_URL, CORREOS_DIR, SALIDA (carpeta de capturas), CHROMIUM.
// Uso: node tests/regresion/regresion-s4t04.cjs
// =====================================================================
const fs = require('node:fs')
const path = require('node:path')
const { chromium } = require('playwright')

const WEB = process.env.WEB_URL || 'http://localhost:5173'
const API = process.env.API_URL || 'http://localhost:8080'
const CORREOS = process.env.CORREOS_DIR || '/tmp/s4t04/correos'
const SALIDA = path.resolve(process.env.SALIDA || path.join(__dirname, '../../../docs/evidencias/S4-T04'))
const CLAVE = 'Campus123*'
const CLAVE_NUEVA = 'Regresion456!'
const SELLO = Date.now().toString(36)
const NUEVO = { nombre: 'Rita Regresión', correo: `rita.${SELLO}@gmail.com` }

const ESCRITORIO = { width: 1280, height: 900 }
const CELULAR = { width: 390, height: 844 }

fs.mkdirSync(SALIDA, { recursive: true })

// ---------------------------------------------------------------------
// Registro de resultados
// ---------------------------------------------------------------------
const resultados = []
let numeroCaptura = 0

async function caso(id, hu, titulo, fn) {
  const inicio = Date.now()
  try {
    const nota = await fn()
    resultados.push({ id, hu, titulo, resultado: 'PASA', nota: nota || '', ms: Date.now() - inicio })
    console.log(`✅ ${id} ${titulo}`)
  } catch (e) {
    const nota = String(e?.message || e).split('\n')[0].slice(0, 240)
    resultados.push({ id, hu, titulo, resultado: 'FALLA', nota, ms: Date.now() - inicio })
    console.log(`❌ ${id} ${titulo}\n   ${nota}`)
  }
}

function afirmar(condicion, mensaje) {
  if (!condicion) throw new Error(mensaje)
}

// ---------------------------------------------------------------------
// Navegador, red y capturas
// ---------------------------------------------------------------------
let navegador

/** Abre un contexto nuevo (sesión independiente) y registra las llamadas a la API. */
async function nuevaPagina(viewport = ESCRITORIO) {
  const ctx = await navegador.newContext({ viewport, locale: 'es-CO', deviceScaleFactor: 1 })
  const page = await ctx.newPage()
  page.red = []
  page.on('response', async (r) => {
    const req = r.request()
    if (!r.url().startsWith(API) || req.method() === 'OPTIONS' || req.resourceType() === 'image') return
    let cuerpo = ''
    try { cuerpo = (await r.text()).replace(/\s+/g, ' ') } catch { /* sin cuerpo */ }
    let enviado = req.postData() || ''
    if (enviado.startsWith('{')) enviado = enviado.replace(/("(password|nuevaContrasena)":")[^"]*/g, '$1••••')
    else if (enviado) enviado = '[multipart]'
    page.red.push({ metodo: req.method(), ruta: r.url().slice(API.length), estado: r.status(), enviado: enviado.slice(0, 90), cuerpo })
  })
  return page
}

/** Llamadas a la API que cumplen el filtro (método y parte de la ruta). */
function llamadas(page, metodo, fragmento) {
  return page.red.filter((l) => l.metodo === metodo && l.ruta.split('?')[0].includes(fragmento))
}

async function esperarLlamada(page, metodo, fragmento, ms = 8000) {
  const fin = Date.now() + ms
  while (Date.now() < fin) {
    const l = llamadas(page, metodo, fragmento)
    if (l.length) return l[l.length - 1]
    await page.waitForTimeout(100)
  }
  throw new Error(`No hubo ${metodo} ${fragmento}`)
}

/** Captura con la franja de red (últimas llamadas) y el id del caso arriba. */
async function capturar(page, nombre, { franja = 4, completa = true } = {}) {
  numeroCaptura += 1
  const archivo = `${String(numeroCaptura).padStart(2, '0')}-${nombre}.png`
  const lineas = page.red.slice(-franja).map((l) =>
    `${l.metodo} ${l.ruta}${l.enviado ? '  ' + l.enviado : ''}  →  ${l.estado}  ${l.cuerpo.slice(0, 150)}`)
  await page.evaluate(({ lineas, fija }) => {
    document.getElementById('__franja_red')?.remove()
    if (!lineas.length) return
    const d = document.createElement('div')
    d.id = '__franja_red'
    d.style.cssText = (fija ? 'position:fixed;left:0;right:0;bottom:0;z-index:2147483647;' : 'position:relative;z-index:2147483647;') +
      'background:rgba(15,15,25,.95);color:#d1fae5;' +
      'font:11px/1.45 ui-monospace,Menlo,Consolas,monospace;padding:6px 10px;white-space:pre-wrap;word-break:break-all;pointer-events:none'
    d.textContent = lineas.join('\n')
    document.body.appendChild(d)
  }, { lineas, fija: !completa })
  await page.screenshot({ path: path.join(SALIDA, archivo), fullPage: completa })
  await page.evaluate(() => document.getElementById('__franja_red')?.remove())
  return archivo
}

async function iniciarSesion(page, correo, clave = CLAVE) {
  page.red.length = 0
  await page.goto(`${WEB}/login`)
  await page.getByLabel('Correo electrónico').fill(correo)
  await page.locator('#login-password').fill(clave)
  await page.getByRole('button', { name: 'Iniciar sesión' }).click()
  await page.waitForURL(/\/catalogo/, { timeout: 10000 })
}

async function ir(page, ruta) {
  page.red.length = 0 // cada pantalla empieza con su propio registro de red
  await page.goto(`${WEB}${ruta}`)
  await page.waitForLoadState('networkidle')
}

// ---------------------------------------------------------------------
// Correo (SMTP local) y API directa para preparar datos
// ---------------------------------------------------------------------
function decodificarQP(texto) {
  const crudo = texto.replace(/=\r?\n/g, '')
  const bytes = []
  for (let i = 0; i < crudo.length; i++) {
    if (crudo[i] === '=' && /^[0-9A-F]{2}$/i.test(crudo.slice(i + 1, i + 3))) { bytes.push(parseInt(crudo.slice(i + 1, i + 3), 16)); i += 2 }
    else bytes.push(...Buffer.from(crudo[i]))
  }
  return Buffer.from(bytes).toString('utf8')
}

/** Segunda línea de la parte text/plain del último correo enviado a `destino` (el código o token). */
async function ultimoCodigo(destino, despuesDe = 0) {
  for (let intento = 0; intento < 40; intento++) {
    const archivos = fs.existsSync(CORREOS) ? fs.readdirSync(CORREOS).filter((f) => f.endsWith('.eml')).sort() : []
    for (const f of archivos.reverse()) {
      const ruta = path.join(CORREOS, f)
      if (fs.statSync(ruta).mtimeMs < despuesDe) continue
      const eml = fs.readFileSync(ruta, 'utf8')
      if (!new RegExp(`^To: ${destino.replace(/[.+]/g, '\\$&')}`, 'mi').test(eml)) continue
      const parte = eml.split(/Content-Type: text\/plain[^\n]*\n/i)[1]
      if (!parte) continue
      const cuerpo = decodificarQP(parte.split(/\r?\n\r?\n/).slice(1).join('\n\n').split(/\r?\n------=/)[0])
      const linea = cuerpo.split(/\r?\n/).map((s) => s.trim()).filter(Boolean)[1]
      if (linea) return linea
    }
    await new Promise((r) => setTimeout(r, 250))
  }
  throw new Error(`No llegó correo a ${destino}`)
}

async function apiSesion(correo, clave = CLAVE) {
  const r = await fetch(`${API}/auth/login`, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ correo, password: clave }) })
  afirmar(r.ok, `login API ${correo} → ${r.status}`)
  return r.headers.get('set-cookie').split(';')[0]
}

async function apiPublicar(cookie, { titulo, precio, categoriaId = 6, descripcion = 'Publicación de prueba de regresión S4-T04.' }) {
  const fd = new FormData()
  fd.append('producto', new Blob([JSON.stringify({ titulo, descripcion, precio, categoriaId, cantidad: 1 })], { type: 'application/json' }))
  fd.append('archivo', new Blob([fs.readFileSync(FOTO)], { type: 'image/png' }), 'foto.png')
  const r = await fetch(`${API}/productos`, { method: 'POST', headers: { Cookie: cookie }, body: fd })
  afirmar(r.status === 201, `POST /productos → ${r.status} ${await r.clone().text()}`)
  return (await r.json()).id
}

// Foto de prueba: un PNG de 480×360 que se dibuja con un canvas del navegador al iniciar (carpeta temporal).
const TMP = fs.mkdtempSync(path.join(require('node:os').tmpdir(), 'regresion-s4t04-'))
const FOTO = path.join(TMP, 'foto-prueba.png')
const NO_IMAGEN = path.join(TMP, 'no-es-imagen.txt')

async function prepararArchivos() {
  if (!fs.existsSync(FOTO)) {
    const page = await nuevaPagina()
    const datos = await page.evaluate(() => {
      const c = document.createElement('canvas'); c.width = 480; c.height = 360
      const g = c.getContext('2d')
      const grad = g.createLinearGradient(0, 0, 480, 360); grad.addColorStop(0, '#2563eb'); grad.addColorStop(1, '#7c3aed')
      g.fillStyle = grad; g.fillRect(0, 0, 480, 360)
      g.fillStyle = '#fff'; g.font = 'bold 34px sans-serif'; g.fillText('CampusMarket', 120, 170); g.font = '22px sans-serif'; g.fillText('Prueba de regresión S4-T04', 105, 215)
      return c.toDataURL('image/png').split(',')[1]
    })
    fs.writeFileSync(FOTO, Buffer.from(datos, 'base64'))
    await page.context().close()
  }
  if (!fs.existsSync(NO_IMAGEN)) fs.writeFileSync(NO_IMAGEN, 'Esto no es una imagen.\n')
}

// =====================================================================
// CASOS DE ESCRITORIO (1280 px)
// =====================================================================
const datos = {} // ids creados durante la corrida

async function suiteEscritorio() {
  // ---------------- HU-01 · Registro ----------------
  let pagina = await nuevaPagina()
  await caso('CR-01-01', 'HU-01', 'Validaciones del registro en el cliente (dominio, coincidencia y términos) sin llamar a la API', async () => {
    await ir(pagina, '/registro')
    await pagina.getByLabel('Nombre y Apellidos').fill(NUEVO.nombre)
    await pagina.getByLabel('Correo electrónico').fill('rita@hotmail.com')
    await pagina.getByLabel('Contraseña', { exact: true }).fill(CLAVE)
    await pagina.getByLabel('Confirmar contraseña').fill('Otra123*')
    await pagina.getByRole('button', { name: /Crear cuenta/ }).click()
    await pagina.waitForTimeout(500)
    afirmar(llamadas(pagina, 'POST', '/auth/registro').length === 0, 'Se envió el registro con datos inválidos')
    const texto = await pagina.locator('main').first().innerText()
    afirmar(/gmail\.com/i.test(texto) && /coincid/i.test(texto), 'Faltan los mensajes de dominio o de contraseñas distintas')
    await capturar(pagina, 'escritorio-HU01-registro-validaciones')
  })
  await caso('CR-01-02', 'HU-01', 'Correo duplicado → 409 con mensaje comprensible (sin "HTTP")', async () => {
    await ir(pagina, '/registro')
    await pagina.getByLabel('Nombre y Apellidos').fill('Ana Duplicada')
    await pagina.getByLabel('Correo electrónico').fill('activa1@gmail.com')
    await pagina.getByLabel('Contraseña', { exact: true }).fill(CLAVE)
    await pagina.getByLabel('Confirmar contraseña').fill(CLAVE)
    await pagina.getByRole('checkbox').check()
    await pagina.getByRole('button', { name: /Crear cuenta/ }).click()
    const l = await esperarLlamada(pagina, 'POST', '/auth/registro')
    afirmar(l.estado === 409, `Se esperaba 409 y llegó ${l.estado}`)
    await pagina.waitForTimeout(400)
    const texto = await pagina.locator('main').first().innerText()
    afirmar(/ya tiene una cuenta/i.test(texto), 'No aparece el aviso de correo con cuenta')
    afirmar(!/HTTP|409/.test(texto), 'La pantalla muestra códigos técnicos')
    await capturar(pagina, 'escritorio-HU01-registro-duplicado')
  })
  await caso('CR-01-03', 'HU-01', 'Registro válido → 202 y pantalla "Registro exitoso"', async () => {
    await ir(pagina, '/registro')
    await pagina.getByLabel('Nombre y Apellidos').fill(NUEVO.nombre)
    await pagina.getByLabel('Correo electrónico').fill(NUEVO.correo)
    await pagina.getByLabel('Contraseña', { exact: true }).fill(CLAVE)
    await pagina.getByLabel('Confirmar contraseña').fill(CLAVE)
    await pagina.getByRole('checkbox').check()
    await pagina.getByRole('button', { name: /Crear cuenta/ }).click()
    const l = await esperarLlamada(pagina, 'POST', '/auth/registro')
    afirmar(l.estado === 202, `Se esperaba 202 y llegó ${l.estado}`)
    await pagina.waitForURL(/\/verificacion/)
    await pagina.waitForLoadState('networkidle')
    await capturar(pagina, 'escritorio-HU01-registro-exitoso')
  })

  // ---------------- HU-02 · Verificación ----------------
  await caso('CR-02-01', 'HU-02', 'Código incorrecto → 422 con mensaje', async () => {
    await ir(pagina, `/verificacion/codigo?correo=${encodeURIComponent(NUEVO.correo)}`)
    await pagina.getByLabel('Dígito 1 de 6').pressSequentially('000000')
    await pagina.getByRole('button', { name: /Verificar cuenta/ }).click()
    const l = await esperarLlamada(pagina, 'POST', '/auth/verificar')
    afirmar(l.estado === 422, `Se esperaba 422 y llegó ${l.estado}`)
    await pagina.waitForTimeout(400)
    afirmar(/incorrect|inválid|no es válid/i.test(await pagina.locator('main').first().innerText()), 'No se explica que el código es incorrecto')
    await capturar(pagina, 'escritorio-HU02-codigo-incorrecto')
  })
  await caso('CR-02-02', 'HU-02', 'Reenviar código → 200 y llega un correo nuevo', async () => {
    const antes = Date.now()
    pagina.red.length = 0
    await pagina.getByRole('button', { name: 'Reenviar código' }).click()
    const l = await esperarLlamada(pagina, 'POST', '/auth/reenviartoken')
    afirmar(l.estado === 200, `Se esperaba 200 y llegó ${l.estado}`)
    datos.codigo = await ultimoCodigo(NUEVO.correo, antes - 1000)
    afirmar(/^\d{6}$/.test(datos.codigo), `El correo no trae un código de 6 dígitos: ${datos.codigo}`)
  })
  await caso('CR-02-03', 'HU-02', 'Código correcto del correo → 200 y cuenta activada', async () => {
    await ir(pagina, `/verificacion/codigo?correo=${encodeURIComponent(NUEVO.correo)}`)
    await pagina.getByLabel('Dígito 1 de 6').pressSequentially(datos.codigo)
    await pagina.getByRole('button', { name: /Verificar cuenta/ }).click()
    const l = await esperarLlamada(pagina, 'POST', '/auth/verificar')
    afirmar(l.estado === 200, `Se esperaba 200 y llegó ${l.estado}`)
    await pagina.waitForTimeout(600)
    await capturar(pagina, 'escritorio-HU02-cuenta-verificada')
  })
  await pagina.context().close()

  // ---------------- HU-03 · Login y logout ----------------
  pagina = await nuevaPagina()
  await caso('CR-03-01', 'HU-03', 'Credenciales incorrectas → 401 sin códigos técnicos', async () => {
    await ir(pagina, '/login')
    await pagina.getByLabel('Correo electrónico').fill('activa1@gmail.com')
    await pagina.locator('#login-password').fill('Equivocada1*')
    await pagina.getByRole('button', { name: 'Iniciar sesión' }).click()
    const l = await esperarLlamada(pagina, 'POST', '/auth/login')
    afirmar(l.estado === 401, `Se esperaba 401 y llegó ${l.estado}`)
    await pagina.waitForTimeout(300)
    afirmar(!/HTTP|401/.test(await pagina.locator('main').first().innerText()), 'La pantalla muestra códigos técnicos')
    await capturar(pagina, 'escritorio-HU03-login-incorrecto')
  })
  await caso('CR-03-02', 'HU-03', 'Cuenta pendiente → 403 con "Verificar ahora"', async () => {
    await ir(pagina, '/login')
    await pagina.getByLabel('Correo electrónico').fill('pendiente1@gmail.com')
    await pagina.locator('#login-password').fill(CLAVE)
    await pagina.getByRole('button', { name: 'Iniciar sesión' }).click()
    const l = await esperarLlamada(pagina, 'POST', '/auth/login')
    afirmar(l.estado === 403, `Se esperaba 403 y llegó ${l.estado}`)
    await pagina.getByRole('button', { name: /Verificar ahora/ }).waitFor()
  })
  await caso('CR-03-03', 'HU-03', 'Login de la cuenta recién verificada → 200 y catálogo con su nombre', async () => {
    pagina.red.length = 0
    await iniciarSesion(pagina, NUEVO.correo)
    await pagina.waitForLoadState('networkidle')
    afirmar(llamadas(pagina, 'POST', '/auth/login')[0]?.estado === 200, 'El login no respondió 200')
    afirmar((await pagina.locator('header').first().innerText()).includes(NUEVO.nombre), 'La cabecera no muestra el nombre del usuario')
    await capturar(pagina, 'escritorio-HU03-login-catalogo')
  })
  await caso('CR-03-04', 'HU-03', 'Cerrar sesión → 200, vuelve al login y las rutas privadas piden sesión', async () => {
    pagina.red.length = 0
    await pagina.getByRole('button', { name: 'Cuenta' }).click()
    await pagina.getByRole('button', { name: 'Cerrar sesión' }).click()
    const l = await esperarLlamada(pagina, 'POST', '/auth/logout')
    afirmar(l.estado === 200, `Se esperaba 200 y llegó ${l.estado}`)
    await pagina.waitForURL(/\/login/)
    await ir(pagina, '/perfil')
    afirmar(/\/login/.test(pagina.url()), `Sin sesión /perfil terminó en ${pagina.url()}`)
  })
  await pagina.context().close()

  // ---------------- HU-04 · Recuperación ----------------
  pagina = await nuevaPagina()
  await caso('CR-04-01', 'HU-04', 'Solicitar recuperación → 200 genérico y pantalla de correo enviado', async () => {
    datos.antesRecuperacion = Date.now()
    await ir(pagina, '/recuperar-contrasena')
    await pagina.getByLabel(/Correo electrónico/).fill(NUEVO.correo)
    await pagina.getByRole('button', { name: 'Enviar código' }).click()
    const l = await esperarLlamada(pagina, 'POST', '/auth/recuperacion/solicitar')
    afirmar(l.estado === 200, `Se esperaba 200 y llegó ${l.estado}`)
    await pagina.waitForTimeout(500)
    await capturar(pagina, 'escritorio-HU04-recuperacion-enviada')
  })
  await caso('CR-04-02', 'HU-04', 'Código de recuperación inválido → 400 con mensaje', async () => {
    await ir(pagina, '/recuperar-contrasena/nueva')
    await pagina.getByLabel('Código de seguridad (Token)').fill('codigo-que-no-existe-0000000000000000000000')
    await pagina.getByLabel('Nueva contraseña', { exact: true }).fill(CLAVE_NUEVA)
    await pagina.getByLabel('Confirmar nueva contraseña').fill(CLAVE_NUEVA)
    await pagina.getByRole('button', { name: 'Cambiar contraseña' }).click()
    const l = await esperarLlamada(pagina, 'POST', '/auth/recuperacion/confirmar')
    afirmar(l.estado === 400, `Se esperaba 400 y llegó ${l.estado}`)
    await pagina.waitForTimeout(400)
    afirmar(/vencid|inválid|no es válid/i.test(await pagina.locator('main').first().innerText()), 'No se explica que el código no sirve')
    await capturar(pagina, 'escritorio-HU04-codigo-invalido')
  })
  await caso('CR-04-03', 'HU-04', 'Token del correo + nueva contraseña → 200 y login con la clave nueva', async () => {
    const token = await ultimoCodigo(NUEVO.correo, datos.antesRecuperacion - 1000)
    await ir(pagina, '/recuperar-contrasena/nueva')
    await pagina.getByLabel('Código de seguridad (Token)').fill(token)
    await pagina.getByLabel('Nueva contraseña', { exact: true }).fill(CLAVE_NUEVA)
    await pagina.getByLabel('Confirmar nueva contraseña').fill(CLAVE_NUEVA)
    await pagina.getByRole('button', { name: 'Cambiar contraseña' }).click()
    const l = await esperarLlamada(pagina, 'POST', '/auth/recuperacion/confirmar')
    afirmar(l.estado === 200, `Se esperaba 200 y llegó ${l.estado}`)
    await pagina.waitForTimeout(500)
    await capturar(pagina, 'escritorio-HU04-contrasena-cambiada')
    await iniciarSesion(pagina, NUEVO.correo, CLAVE_NUEVA)
  })
  await pagina.context().close()

  // A partir de aquí Rita usa la clave nueva.
  const rita = await nuevaPagina()
  await iniciarSesion(rita, NUEVO.correo, CLAVE_NUEVA)

  // ---------------- HU-05 · Perfil y contactos ----------------
  await caso('CR-05-01', 'HU-05', 'Editar el nombre → PATCH /usuarios/yo 200 y la cabecera se actualiza', async () => {
    await ir(rita, '/perfil')
    await rita.getByRole('button', { name: 'Editar nombre' }).click()
    await rita.getByLabel('Nombre completo').fill('Rita Regresión QA')
    await rita.getByRole('button', { name: 'Guardar', exact: true }).click()
    const l = await esperarLlamada(rita, 'PATCH', '/usuarios/yo')
    afirmar(l.estado === 200, `Se esperaba 200 y llegó ${l.estado}`)
    await rita.waitForTimeout(400)
    afirmar((await rita.locator('header').first().innerText()).includes('Rita Regresión QA'), 'La cabecera sigue con el nombre anterior')
  })
  await caso('CR-05-02', 'HU-05', 'Dato de contacto inválido → aviso en el campo, sin petición', async () => {
    rita.red.length = 0
    await rita.getByLabel('Tipo de contacto').selectOption('WHATSAPP')
    await rita.getByLabel('Dato de contacto').fill('abc')
    await rita.getByRole('button', { name: 'Agregar' }).click()
    await rita.waitForTimeout(400)
    afirmar(llamadas(rita, 'POST', '/usuarios/yo/contactos').length === 0 || llamadas(rita, 'POST', '/usuarios/yo/contactos')[0].estado === 422, 'Se guardó un contacto inválido')
    await capturar(rita, 'escritorio-HU05-contacto-invalido')
  })
  await caso('CR-05-03', 'HU-05', 'Agregar WhatsApp público y correo privado → 201; la vista pública solo muestra el público', async () => {
    await rita.getByLabel('Dato de contacto').fill('+57 312 456 7890')
    await rita.getByLabel(/Mostrarlo como público/).check()
    await rita.getByRole('button', { name: 'Agregar' }).click()
    let l = await esperarLlamada(rita, 'POST', '/usuarios/yo/contactos')
    afirmar(l.estado === 201, `WhatsApp: se esperaba 201 y llegó ${l.estado}`)
    rita.red.length = 0
    await rita.getByLabel('Tipo de contacto').selectOption('CORREO')
    await rita.getByLabel('Dato de contacto').fill('rita.privado@gmail.com')
    await rita.getByRole('button', { name: 'Agregar' }).click()
    l = await esperarLlamada(rita, 'POST', '/usuarios/yo/contactos')
    afirmar(l.estado === 201, `Correo: se esperaba 201 y llegó ${l.estado}`)
    await rita.waitForTimeout(500)
    const publica = await rita.getByRole('complementary', { name: 'Vista Pública del Vendedor' }).innerText()
    afirmar(/312 456 7890/.test(publica), 'La vista pública no muestra el WhatsApp público')
    afirmar(!/rita\.privado/.test(publica), 'La vista pública muestra el correo privado')
    await capturar(rita, 'escritorio-HU05-perfil-contactos')
  })

  // ---------------- HU-06 · Categorías ----------------
  await caso('CR-06-01', 'HU-06', 'Categorías activas con su número de productos y enlace al catálogo filtrado', async () => {
    await ir(rita, '/categorias')
    const tarjetas = rita.locator('main a[href^="/catalogo?categoria="]')
    afirmar(await tarjetas.count() === 6, `Se esperaban 6 categorías activas y hay ${await tarjetas.count()}`)
    await capturar(rita, 'escritorio-HU06-categorias')
    await rita.getByRole('link', { name: /Libros/ }).click()
    await rita.waitForURL(/categoria=1/)
    await rita.locator('main article h3').first().waitFor()
    const titulos = await rita.locator('main article h3').allInnerTexts()
    afirmar(titulos.length === 1 && /Stewart/.test(titulos[0]), `El catálogo de Libros muestra: ${titulos.join(', ')}`)
  })

  // ---------------- HU-07 · Publicar ----------------
  await caso('CR-07-01', 'HU-07', 'El menú "Publicar" abre el formulario de publicación', async () => {
    await ir(rita, '/catalogo')
    await rita.getByRole('navigation', { name: 'Principal' }).getByRole('link', { name: 'Publicar' }).click()
    await rita.waitForTimeout(600)
    afirmar(/\/productos\/nuevo$/.test(rita.url()), `"Publicar" lleva a ${rita.url()}`)
  })
  await caso('CR-07-02', 'HU-07', 'Publicar sin datos y con un archivo que no es imagen → avisos, sin petición', async () => {
    await ir(rita, '/productos/nuevo')
    rita.red.length = 0
    await rita.locator('input[type=file]#imagen').setInputFiles(NO_IMAGEN)
    await rita.getByRole('button', { name: 'Publicar producto' }).click()
    await rita.waitForTimeout(400)
    afirmar(llamadas(rita, 'POST', '/productos').length === 0, 'Se envió una publicación inválida')
    const texto = await rita.locator('main').first().innerText()
    afirmar(/JPG, PNG o WEBP/.test(texto), 'No se avisa del formato de imagen')
    await capturar(rita, 'escritorio-HU07-publicar-validaciones')
  })
  await caso('CR-07-03', 'HU-07', 'Publicar con foto → 201 DISPONIBLE y aparece en el catálogo', async () => {
    await ir(rita, '/productos/nuevo')
    await rita.getByLabel('Título del producto *').fill(`Calculadora gráfica TI-84 ${SELLO}`)
    await rita.getByLabel('Categoría *').selectOption({ label: 'Electrónica' })
    await rita.selectOption('#condicion', 'USADO')
    await rita.getByLabel('Precio (COP) *').fill('100000')
    await rita.getByLabel('Descripción *').fill('Funciona perfecto, incluye cable USB y estuche. Entrega en biblioteca.')
    await rita.locator('input[type=file]#imagen').setInputFiles(FOTO)
    await rita.waitForTimeout(400)
    await capturar(rita, 'escritorio-HU07-publicar-formulario')
    await rita.getByRole('button', { name: 'Publicar producto' }).click()
    const l = await esperarLlamada(rita, 'POST', '/productos', 15000)
    afirmar(l.estado === 201, `Se esperaba 201 y llegó ${l.estado}`)
    datos.producto = JSON.parse(l.cuerpo.endsWith('}') ? l.cuerpo : '{}').id
    await rita.waitForURL(/\/catalogo/)
    await rita.getByText(`TI-84 ${SELLO}`).first().waitFor({ timeout: 5000 }).catch(() => {})
    const texto = await rita.locator('main').first().innerText()
    afirmar(texto.includes(`TI-84 ${SELLO}`), 'La publicación no aparece en el catálogo')
    afirmar(/Producto publicado/.test(texto), 'No aparece la confirmación "Producto publicado"')
    await capturar(rita, 'escritorio-HU07-publicado-en-catalogo')
  })
  if (!datos.producto) {
    const r = await fetch(`${API}/productos?busqueda=${SELLO}`).then((x) => x.json()).catch(() => ({}))
    datos.producto = r?.contenido?.[0]?.id ?? r?.content?.[0]?.id ?? r?.items?.[0]?.id
  }

  // ---------------- HU-08 · Editar y retirar ----------------
  await caso('CR-08-01', 'HU-08', 'Editar el precio de la publicación propia → PUT 200 y se ve el nuevo precio', async () => {
    await ir(rita, `/productos/${datos.producto}/editar`)
    await rita.getByLabel('Precio (COP)').fill('90000')
    await rita.getByRole('button', { name: 'Guardar cambios' }).click()
    const l = await esperarLlamada(rita, 'PUT', `/productos/${datos.producto}`)
    afirmar(l.estado === 200, `Se esperaba 200 y llegó ${l.estado}`)
    await rita.waitForURL(/\/catalogo/)
    await rita.waitForLoadState('networkidle')
    // El cambio de ruta de Vue puede completarse antes de solicitar la nueva página.
    await rita.locator('main article').filter({ hasText: SELLO }).getByText(/90\.000/).waitFor()
    const texto = await rita.locator('main').first().innerText()
    afirmar(/90\.000/.test(texto), 'El catálogo no muestra el precio editado')
    afirmar(/Cambios guardados/.test(texto), 'No aparece la confirmación "Cambios guardados"')
    await capturar(rita, 'escritorio-HU08-editado')
  })
  await caso('CR-08-02', 'HU-08', 'Abrir la edición de una publicación ajena → no deja editar', async () => {
    rita.red.length = 0
    await ir(rita, '/productos/5/editar')
    await rita.waitForTimeout(500)
    const enFormulario = /\/productos\/5\/editar/.test(rita.url()) && await rita.getByRole('button', { name: 'Guardar cambios' }).isVisible().catch(() => false)
    afirmar(!enFormulario, 'Se muestra el formulario de edición de un producto ajeno')
    afirmar(/No tienes permiso/.test(await rita.locator('main').first().innerText()), 'Vuelve al catálogo sin explicar que no tiene permiso')
    await capturar(rita, 'escritorio-HU08-ajeno-sin-permiso')
  })
  await caso('CR-08-03', 'HU-08', 'Retirar una publicación propia → PATCH estado INACTIVO 200 y sale del catálogo', async () => {
    const cookie = await apiSesion(NUEVO.correo, CLAVE_NUEVA)
    datos.retirar = await apiPublicar(cookie, { titulo: `Silla plegable ${SELLO}`, precio: 30000, categoriaId: 4 })
    await ir(rita, `/productos/${datos.retirar}/editar`)
    await rita.getByRole('button', { name: 'Retirar publicación' }).first().click()
    await rita.getByRole('dialog').getByRole('button', { name: 'Retirar publicación' }).click()
    const l = await esperarLlamada(rita, 'PATCH', `/productos/${datos.retirar}/estado`)
    afirmar(l.estado === 200 && /INACTIVO/.test(l.cuerpo), `Respuesta ${l.estado} ${l.cuerpo}`)
    await rita.waitForURL(/\/catalogo/)
    await rita.waitForLoadState('networkidle')
    const texto = await rita.locator('main').first().innerText()
    afirmar(!texto.includes(`Silla plegable ${SELLO}`), 'La publicación retirada sigue en el catálogo')
    afirmar(/Publicación retirada/.test(texto), 'No aparece la confirmación del retiro')
    await capturar(rita, 'escritorio-HU08-retirado')
  })

  // ---------------- HU-09 · Catálogo con filtros ----------------
  const cookieRita = await apiSesion(NUEVO.correo, CLAVE_NUEVA)
  for (let i = 1; i <= 9; i++) await apiPublicar(cookieRita, { titulo: `Apuntes de física ${i} ${SELLO}`, precio: 5000 + i * 1000, categoriaId: 1 })
  const luis = await nuevaPagina()
  await iniciarSesion(luis, 'activa2@gmail.com')
  await caso('CR-09-01', 'HU-09', 'Búsqueda por texto → solo coincidencias DISPONIBLE', async () => {
    await ir(luis, '/catalogo')
    await luis.getByRole('searchbox', { name: 'Búsqueda rápida' }).fill('Stewart')
    await luis.getByRole('button', { name: 'Aplicar' }).click()
    await luis.waitForLoadState('networkidle')
    await luis.waitForTimeout(400)
    const titulos = await luis.locator('main article h3').allInnerTexts()
    afirmar(titulos.length === 1 && /Stewart/.test(titulos[0]), `Resultados: ${titulos.join(', ')}`)
    afirmar(/busqueda=Stewart/.test(llamadas(luis, 'GET', '/productos').pop()?.ruta || ''), 'La búsqueda no llegó a la API')
  })
  await caso('CR-09-02', 'HU-09', 'Categoría + rango de precio (sobre precio final) → resultados correctos', async () => {
    await ir(luis, '/catalogo')
    await luis.getByRole('combobox', { name: 'Categoría' }).selectOption({ label: 'Libros' })
    await luis.getByLabel('Precio mínimo').fill('60000')
    await luis.getByLabel('Precio máximo').fill('70000')
    await luis.getByRole('button', { name: 'Aplicar' }).click()
    await luis.waitForLoadState('networkidle')
    await luis.waitForTimeout(400)
    const titulos = await luis.locator('main article h3').allInnerTexts()
    afirmar(titulos.length === 1 && /Stewart/.test(titulos[0]), `Resultados: ${titulos.join(', ')} (Stewart cuesta 68.000 con descuento)`)
    await capturar(luis, 'escritorio-HU09-filtros-combinados')
  })
  await caso('CR-09-03', 'HU-09', 'Rango de precio invertido → aviso, sin resultados falsos', async () => {
    await ir(luis, '/catalogo')
    luis.red.length = 0
    await luis.getByLabel('Precio mínimo').fill('90000')
    await luis.getByLabel('Precio máximo').fill('10000')
    await luis.getByRole('button', { name: 'Aplicar' }).click()
    await luis.waitForTimeout(600)
    const l = llamadas(luis, 'GET', '/productos').pop()
    const texto = await luis.locator('main').first().innerText()
    afirmar(!l || l.estado === 422 || /precioMin=90000/.test(l.ruta) === false, 'Se pidió un rango invertido sin avisar')
    afirmar(/mínimo|máximo|rango/i.test(texto), 'No hay aviso del rango inválido')
  })
  await caso('CR-09-04', 'HU-09', 'Búsqueda sin coincidencias → estado vacío', async () => {
    await ir(luis, '/catalogo')
    await luis.getByRole('searchbox', { name: 'Búsqueda rápida' }).fill('zzz-no-existe')
    await luis.getByRole('button', { name: 'Aplicar' }).click()
    await luis.waitForLoadState('networkidle')
    await luis.waitForTimeout(400)
    afirmar(await luis.locator('main article').count() === 0, 'Aparecen artículos')
    await capturar(luis, 'escritorio-HU09-sin-resultados')
  })
  await caso('CR-09-05', 'HU-09', 'Paginación de 12 en 12 sin repetir artículos', async () => {
    await ir(luis, '/catalogo')
    const p1 = await luis.locator('main article h3').allInnerTexts()
    await luis.getByRole('button', { name: /Siguiente/ }).click()
    await luis.waitForLoadState('networkidle')
    await luis.waitForTimeout(400)
    const p2 = await luis.locator('main article h3').allInnerTexts()
    afirmar(p1.length === 12 && p2.length >= 1, `Página 1: ${p1.length}, página 2: ${p2.length}`)
    afirmar(!p2.some((t) => p1.includes(t)), 'Hay artículos repetidos entre páginas')
    afirmar(/pagina=1/.test(llamadas(luis, 'GET', '/productos').pop()?.ruta || ''), 'No se pidió la página 1 a la API')
    await capturar(luis, 'escritorio-HU09-pagina-2')
  })

  // ---------------- HU-10 · Detalle y contacto ----------------
  await caso('CR-10-01', 'HU-10', 'Detalle con descuento: precio final 68.000, WhatsApp público y sin el correo privado', async () => {
    await ir(luis, '/productos/3')
    const texto = await luis.locator('main').first().innerText()
    afirmar(/68\.000/.test(texto) && /85\.000/.test(texto), 'No se ven el precio final y el base')
    afirmar(await luis.getByRole('link', { name: /WhatsApp/ }).first().getAttribute('href') === 'https://wa.me/573001112233', 'El enlace de WhatsApp no es el público del vendedor')
    afirmar(!/ana\.personal/.test(texto), 'Se muestra el contacto privado del vendedor')
    await capturar(luis, 'escritorio-HU10-detalle-descuento-whatsapp')
  })
  await caso('CR-10-02', 'HU-10', 'Detalle del producto nuevo: el comprador ve solo el contacto público de Rita', async () => {
    await ir(luis, `/productos/${datos.producto}`)
    const texto = await luis.locator('main').first().innerText()
    afirmar(/312 ?456 ?7890|573124567890/.test(texto.replace(/\s+/g, ' ')), 'No aparece el WhatsApp público de Rita')
    afirmar(!/rita\.privado/.test(texto), 'Aparece el correo privado de Rita')
  })
  await caso('CR-10-03', 'HU-10', 'Producto inexistente → pantalla "no disponible"', async () => {
    await ir(luis, '/productos/999999')
    await luis.waitForTimeout(400)
    afirmar(/no está disponible/i.test(await luis.locator('main').first().innerText()), 'No aparece el estado de no encontrado')
    await capturar(luis, 'escritorio-HU10-no-encontrado')
  })

  // ---------------- HU-11 · Descuento ----------------
  await caso('CR-11-01', 'HU-11', 'Porcentaje fuera de 1–99 (110) → aviso, sin guardar', async () => {
    await ir(rita, `/panel-vendedor/${datos.producto}`)
    rita.red.length = 0
    await rita.getByLabel('Porcentaje de descuento').fill('110')
    await rita.locator('form button[type=submit]').click()
    await rita.waitForTimeout(500)
    const l = llamadas(rita, 'PUT', '/descuento')
    afirmar(l.length === 0 || l[0].estado === 422, 'Se guardó un 110 %')
    afirmar(/1 ?% y 99 ?%|entre 1 y 99/i.test(await rita.locator('main').first().innerText()), 'No se explica el rango 1–99')
    await capturar(rita, 'escritorio-HU11-descuento-110')
  })
  await caso('CR-11-02', 'HU-11', 'Descuento de 20 % → PUT 200; precio final 72.000 sin tocar el base (90.000)', async () => {
    rita.red.length = 0
    await rita.getByLabel('Porcentaje de descuento').fill('20')
    await rita.locator('form button[type=submit]').click()
    const l = await esperarLlamada(rita, 'PUT', `/productos/${datos.producto}/descuento`)
    afirmar(l.estado === 200, `Se esperaba 200 y llegó ${l.estado}`)
    const r = await fetch(`${API}/productos/${datos.producto}`).then((x) => x.json())
    afirmar(Number(r.precio) === 90000 && Number(r.precioFinal) === 72000, `precio ${r.precio} / final ${r.precioFinal}`)
    await rita.waitForTimeout(400)
    await capturar(rita, 'escritorio-HU11-descuento-20')
  })
  await caso('CR-11-03', 'HU-11', 'Quitar el descuento → DELETE 204 y vuelve al precio base', async () => {
    rita.red.length = 0
    await rita.getByRole('button', { name: /Quitar/ }).click()
    const dialogo = rita.getByRole('dialog')
    if (await dialogo.isVisible().catch(() => false)) await dialogo.getByRole('button', { name: /Quitar|Confirmar/ }).last().click()
    const l = await esperarLlamada(rita, 'DELETE', `/productos/${datos.producto}/descuento`)
    afirmar(l.estado === 204, `Se esperaba 204 y llegó ${l.estado}`)
    const r = await fetch(`${API}/productos/${datos.producto}`).then((x) => x.json())
    afirmar(Number(r.precioFinal) === 90000, `precio final ${r.precioFinal}`)
  })

  // ---------------- HU-12 · Interés ----------------
  const carlos = await nuevaPagina()
  await iniciarSesion(carlos, 'interesado3@gmail.com')
  await caso('CR-12-01', 'HU-12', '"Estoy interesado" → 201 y el botón queda "Ya mostraste interés"', async () => {
    await ir(carlos, `/productos/${datos.producto}`)
    await carlos.getByRole('button', { name: 'Estoy interesado' }).click()
    const l = await esperarLlamada(carlos, 'POST', `/productos/${datos.producto}/intereses`)
    afirmar(l.estado === 201, `Se esperaba 201 y llegó ${l.estado}`)
    await carlos.getByRole('button', { name: 'Ya mostraste interés' }).waitFor()
    await ir(carlos, `/productos/${datos.producto}`)
    afirmar(await carlos.getByRole('button', { name: 'Ya mostraste interés' }).isDisabled(), 'Tras recargar se puede volver a pulsar')
    await capturar(carlos, 'escritorio-HU12-interes-registrado')
  })
  await caso('CR-12-02', 'HU-12', 'El vendedor ve a Carlos en "Interesados" y no tiene botón de interés', async () => {
    await ir(rita, `/productos/${datos.producto}`)
    const lista = rita.getByRole('region', { name: 'Interesados en tu producto' })
    afirmar((await lista.innerText()).includes('Carlos Interesado Tres'), 'Carlos no aparece en la lista')
    afirmar(await rita.getByRole('button', { name: 'Estoy interesado' }).count() === 0, 'El dueño puede mostrar interés en su producto')
    await capturar(rita, 'escritorio-HU12-lista-interesados')
  })

  // ---------------- HU-13 · Venta ----------------
  await caso('CR-13-01', 'HU-13', 'Marcar como vendido a Carlos → 201 y la publicación queda VENDIDO', async () => {
    rita.red.length = 0
    await rita.getByRole('button', { name: 'Marcar como vendido' }).first().click()
    await rita.getByRole('dialog').getByRole('button', { name: 'Confirmar venta' }).click()
    const l = await esperarLlamada(rita, 'POST', `/productos/${datos.producto}/venta`)
    afirmar(l.estado === 201, `Se esperaba 201 y llegó ${l.estado}`)
    await rita.waitForTimeout(800)
    const r = await fetch(`${API}/productos/${datos.producto}`).then((x) => x.json())
    afirmar(r.estado === 'VENDIDO', `Estado ${r.estado}`)
    await capturar(rita, 'escritorio-HU13-venta-confirmada')
  })
  await caso('CR-13-02', 'HU-13', 'El producto vendido sale del catálogo y su detalle muestra "Publicación cerrada"', async () => {
    await ir(luis, `/catalogo`)
    await luis.getByRole('searchbox', { name: 'Búsqueda rápida' }).fill(`TI-84 ${SELLO}`)
    await luis.getByRole('button', { name: 'Aplicar' }).click()
    await luis.waitForLoadState('networkidle')
    await luis.waitForTimeout(300)
    afirmar(await luis.locator('main article').count() === 0, 'El vendido sigue en el catálogo')
    await ir(luis, `/productos/${datos.producto}`)
    afirmar(/Publicación cerrada/.test(await luis.locator('main').first().innerText()), 'No aparece "Publicación cerrada"')
    afirmar(await luis.getByRole('region', { name: 'Calificar la compra' }).count() === 0, 'Un tercero ve el formulario de calificación')
  })

  // ---------------- HU-14 · Calificación ----------------
  await caso('CR-14-01', 'HU-14', 'Enviar la calificación sin estrellas → "Elige de 1 a 5", sin petición', async () => {
    await ir(carlos, `/productos/${datos.producto}`)
    carlos.red.length = 0
    await carlos.getByRole('button', { name: 'Enviar calificación' }).click()
    await carlos.waitForTimeout(300)
    afirmar(llamadas(carlos, 'POST', '/calificacion').length === 0, 'Se envió sin estrellas')
    afirmar(/Elige de 1 a 5/.test(await carlos.locator('main').first().innerText()), 'No aparece "Elige de 1 a 5"')
  })
  await caso('CR-14-02', 'HU-14', 'Calificar con 5 estrellas y comentario → 201 y agradecimiento', async () => {
    carlos.red.length = 0
    await carlos.locator('label[for="cal-estrella-5"]').click()
    await carlos.getByLabel('Comentario (opcional)').fill('Todo perfecto, entrega puntual en la biblioteca.')
    await carlos.getByRole('button', { name: 'Enviar calificación' }).click()
    const l = await esperarLlamada(carlos, 'POST', '/calificacion')
    afirmar(l.estado === 201, `Se esperaba 201 y llegó ${l.estado}`)
    await carlos.waitForTimeout(600)
    await capturar(carlos, 'escritorio-HU14-calificacion-enviada')
  })
  await caso('CR-14-03', 'HU-14', 'Al volver a abrir una compra ya calificada → "Ya calificaste", sin formulario', async () => {
    await ir(carlos, `/productos/${datos.producto}`)
    const texto = await carlos.locator('main').first().innerText()
    afirmar(/Ya calificaste/.test(texto), 'No dice "Ya calificaste esta compra"')
    afirmar(await carlos.getByRole('button', { name: 'Enviar calificación' }).count() === 0, 'Se vuelve a mostrar el formulario (el backend respondería 409)')
    await capturar(carlos, 'escritorio-HU14-ya-calificada')
  })
  await caso('CR-14-04', 'HU-14', 'Compra de las semillas ya calificada (Mouse, Luis) → "Ya calificaste"', async () => {
    await ir(luis, '/productos/7')
    afirmar(/Ya calificaste/.test(await luis.locator('main').first().innerText()), 'Se ofrece calificar una compra ya calificada')
    afirmar(await luis.getByRole('button', { name: 'Enviar calificación' }).count() === 0, 'Se muestra el formulario')
    await capturar(luis, 'escritorio-HU14-semilla-ya-calificada')
  })

  // ---------------- HU-15 · Moderación ----------------
  await caso('CR-15-01', 'HU-15', 'Un estudiante no ve "Moderación" y /admin/productos lo devuelve al catálogo', async () => {
    afirmar(await luis.getByRole('navigation', { name: 'Principal' }).getByRole('link', { name: 'Moderación' }).count() === 0, 'El estudiante ve el enlace de moderación')
    await ir(luis, '/admin/productos')
    afirmar(/\/catalogo/.test(luis.url()), `Terminó en ${luis.url()}`)
  })
  const admin = await nuevaPagina()
  await iniciarSesion(admin, 'admin@gmail.com', 'Admin123*')
  await caso('CR-06-02', 'HU-06', 'ADMIN: controles para crear y desactivar categorías (POST/PATCH /admin/categorias, mockup HU-06 "Vista ADMIN")', async () => {
    await ir(admin, '/categorias')
    const controles = admin.getByRole('button', { name: /(Nueva|Crear|Agregar) categor|Desactivar/i })
    afirmar(await controles.count() > 0, 'El ADMIN no tiene controles para crear ni desactivar categorías: la pantalla de gestión de S2-T06 no existe en el frontend')
  })
  await caso('CR-15-02', 'HU-15', 'ADMIN desactiva el Balón con motivo → 200 INACTIVO moderado y sale del catálogo', async () => {
    await admin.getByRole('navigation', { name: 'Principal' }).getByRole('link', { name: 'Moderación' }).click()
    await admin.waitForURL(/\/admin\/productos/)
    await admin.waitForLoadState('networkidle')
    await capturar(admin, 'escritorio-HU15-panel-moderacion')
    await admin.getByRole('row', { name: /Balón de Baloncesto/ }).getByRole('button', { name: 'Desactivar' }).click()
    await admin.getByLabel(/Motivo/i).fill('Publicación duplicada (prueba de regresión S4-T04).')
    await admin.getByRole('button', { name: 'Confirmar desactivación' }).click()
    const l = await esperarLlamada(admin, 'PATCH', '/admin/productos/6/estado')
    afirmar(l.estado === 200 && /INACTIVO/.test(l.cuerpo), `Respuesta ${l.estado} ${l.cuerpo}`)
    await admin.waitForTimeout(600)
    await capturar(admin, 'escritorio-HU15-desactivado')
    const cat = await fetch(`${API}/productos?busqueda=Bal%C3%B3n`).then((x) => x.json())
    afirmar(JSON.stringify(cat).indexOf('Molten') === -1, 'El producto desactivado sigue en el catálogo público')
  })
  await caso('CR-15-03', 'HU-15', 'ADMIN reactiva el Balón → 200 DISPONIBLE', async () => {
    admin.red.length = 0
    await admin.getByRole('row', { name: /Balón de Baloncesto/ }).getByRole('button', { name: /Reactivar/ }).click()
    await admin.getByRole('button', { name: 'Confirmar reactivación' }).click()
    const l = await esperarLlamada(admin, 'PATCH', '/admin/productos/6/estado')
    afirmar(l.estado === 200 && /DISPONIBLE/.test(l.cuerpo), `Respuesta ${l.estado} ${l.cuerpo}`)
  })

  for (const p of [rita, luis, carlos, admin]) await p.context().close()
}

// =====================================================================
// CASOS DE CELULAR (390 px): una pantalla por historia, con su estado clave
// =====================================================================
async function suiteCelular() {
  let p = await nuevaPagina(CELULAR)
  await caso('CM-01', 'HU-01', 'Celular · registro con validaciones', async () => {
    await ir(p, '/registro')
    await p.getByLabel('Correo electrónico').fill('rita@hotmail.com')
    await p.getByLabel('Contraseña', { exact: true }).fill('corta')
    await p.getByRole('button', { name: /Crear cuenta/ }).click()
    await p.waitForTimeout(400)
    afirmar(llamadas(p, 'POST', '/auth/registro').length === 0, 'Se envió el registro')
    await capturar(p, 'celular-HU01-registro-validaciones')
  })
  await caso('CM-02', 'HU-02', 'Celular · código de verificación', async () => {
    await ir(p, '/verificacion/codigo?correo=pendiente1%40gmail.com')
    await p.getByLabel('Dígito 1 de 6').pressSequentially('123450')
    await p.getByRole('button', { name: /Verificar cuenta/ }).click()
    const l = await esperarLlamada(p, 'POST', '/auth/verificar')
    afirmar(l.estado === 422, `Se esperaba 422 y llegó ${l.estado}`)
    await p.waitForTimeout(300)
    await capturar(p, 'celular-HU02-codigo-incorrecto')
  })
  await caso('CM-03', 'HU-03', 'Celular · login con credenciales incorrectas', async () => {
    await ir(p, '/login')
    await p.getByLabel('Correo electrónico').fill('activa2@gmail.com')
    await p.locator('#login-password').fill('Equivocada1*')
    await p.getByRole('button', { name: 'Iniciar sesión' }).click()
    afirmar((await esperarLlamada(p, 'POST', '/auth/login')).estado === 401, 'No respondió 401')
    await p.waitForTimeout(300)
    await capturar(p, 'celular-HU03-login-incorrecto')
  })
  await caso('CM-04', 'HU-04', 'Celular · recuperar contraseña', async () => {
    await ir(p, '/recuperar-contrasena')
    await p.getByLabel(/Correo electrónico/).fill('activa2@gmail.com')
    await p.getByRole('button', { name: 'Enviar código' }).click()
    afirmar((await esperarLlamada(p, 'POST', '/auth/recuperacion/solicitar')).estado === 200, 'No respondió 200')
    await p.waitForTimeout(400)
    await capturar(p, 'celular-HU04-recuperacion-enviada')
  })
  await p.context().close()

  p = await nuevaPagina(CELULAR)
  await iniciarSesion(p, 'activa1@gmail.com')
  const sinDesborde = async () => {
    const ancho = await p.evaluate(() => document.documentElement.scrollWidth)
    afirmar(ancho <= CELULAR.width + 1, `La página se desborda horizontalmente (${ancho}px)`)
  }
  await caso('CM-05', 'HU-05', 'Celular · perfil y contactos', async () => {
    await ir(p, '/perfil'); await sinDesborde()
    await capturar(p, 'celular-HU05-perfil')
  })
  await caso('CM-06', 'HU-06', 'Celular · menú y categorías', async () => {
    await ir(p, '/categorias')
    await p.getByRole('button', { name: 'Menú' }).click()
    await p.waitForTimeout(300)
    const nav = p.getByRole('navigation', { name: 'Principal' })
    for (const t of ['Catálogo', 'Categorías', 'Publicar', 'Panel Vendedor', 'Mi Perfil']) afirmar(await nav.getByRole('link', { name: t }).isVisible(), `El menú no muestra ${t}`)
    await capturar(p, 'celular-HU06-menu', { completa: false })
    afirmar(await nav.getByRole('link', { name: 'Publicar' }).getAttribute('href') === '/productos/nuevo', 'En el menú del celular "Publicar" no lleva al formulario')
    await p.getByRole('button', { name: 'Menú' }).click()
    await sinDesborde()
    await capturar(p, 'celular-HU06-categorias')
  })
  await caso('CM-07', 'HU-07', 'Celular · formulario de publicación', async () => {
    await ir(p, '/productos/nuevo'); await sinDesborde()
    await p.locator('input[type=file]#imagen').setInputFiles(FOTO)
    await p.getByLabel('Título del producto *').fill('Bata de laboratorio talla S')
    await p.waitForTimeout(300)
    await capturar(p, 'celular-HU07-publicar')
  })
  await caso('CM-08', 'HU-08', 'Celular · editar publicación', async () => {
    await ir(p, '/productos/2/editar'); await sinDesborde()
    await capturar(p, 'celular-HU08-editar')
  })
  await caso('CM-09', 'HU-09', 'Celular · catálogo filtrado por categoría', async () => {
    await ir(p, '/catalogo?categoria=1'); await sinDesborde()
    afirmar(await p.locator('main article').count() >= 1, 'Sin artículos')
    await capturar(p, 'celular-HU09-catalogo-filtrado')
  })
  await caso('CM-11', 'HU-11', 'Celular · panel del vendedor con descuento', async () => {
    await ir(p, '/panel-vendedor/3'); await sinDesborde()
    await capturar(p, 'celular-HU11-panel-vendedor')
  })
  await caso('CM-12', 'HU-12', 'Celular · vendedor con lista de interesados', async () => {
    await ir(p, '/productos/2'); await sinDesborde()
    afirmar(await p.getByRole('button', { name: 'Marcar como vendido' }).count() === 2, 'No aparecen los 2 interesados de la Casio')
    await capturar(p, 'celular-HU12-HU13-interesados')
  })
  await p.context().close()

  p = await nuevaPagina(CELULAR)
  await iniciarSesion(p, 'activa2@gmail.com')
  await caso('CM-13', 'HU-13', 'Celular · compra ya calificada de las semillas (Mouse)', async () => {
    await ir(p, '/productos/7')
    afirmar(/Ya calificaste/.test(await p.locator('main').first().innerText()), 'Se ofrece calificar de nuevo')
    await capturar(p, 'celular-HU13-HU14-ya-calificada')
  })
  await caso('CM-10', 'HU-10', 'Celular · detalle con descuento y WhatsApp', async () => {
    await ir(p, '/productos/3')
    const ancho = await p.evaluate(() => document.documentElement.scrollWidth)
    afirmar(ancho <= CELULAR.width + 1, `Desborde ${ancho}px`)
    await capturar(p, 'celular-HU10-detalle')
  })
  await caso('CM-14', 'HU-14', 'Celular · calificar la compra pendiente (Teclado)', async () => {
    await ir(p, '/productos/8')
    await p.locator('label[for="cal-estrella-4"]').click()
    await p.getByRole('button', { name: 'Enviar calificación' }).click()
    afirmar((await esperarLlamada(p, 'POST', '/calificacion')).estado === 201, 'No respondió 201')
    await p.waitForTimeout(500)
    await capturar(p, 'celular-HU14-calificacion')
  })
  await p.context().close()

  p = await nuevaPagina(CELULAR)
  await iniciarSesion(p, 'admin@gmail.com', 'Admin123*')
  await caso('CM-15', 'HU-15', 'Celular · panel de moderación', async () => {
    await ir(p, '/admin/productos')
    const ancho = await p.evaluate(() => document.documentElement.scrollWidth)
    afirmar(ancho <= CELULAR.width + 1, `Desborde ${ancho}px`)
    await capturar(p, 'celular-HU15-moderacion')
    await p.getByRole('row', { name: /Lámpara LED/ }).getByRole('button', { name: 'Desactivar' }).click()
    await p.getByLabel(/Motivo/i).fill('Revisión desde el celular')
    await capturar(p, 'celular-HU15-dialogo-desactivar', { completa: false })
    await p.getByRole('button', { name: 'Cancelar' }).click()
  })
  await p.context().close()
}

// =====================================================================
;(async () => {
  navegador = await chromium.launch(process.env.CHROMIUM ? { executablePath: process.env.CHROMIUM } : {})
  // Las capturas anteriores se reemplazan.
  for (const f of fs.readdirSync(SALIDA)) if (/^\d\d-.*\.png$/.test(f)) fs.unlinkSync(path.join(SALIDA, f))
  await prepararArchivos()
  await suiteEscritorio()
  await suiteCelular()
  await navegador.close()

  fs.writeFileSync(path.join(SALIDA, 'resultados.json'), JSON.stringify({ fecha: new Date().toISOString(), web: WEB, api: API, resultados }, null, 2))
  const fallas = resultados.filter((r) => r.resultado === 'FALLA')
  console.log(`\n${resultados.length} casos · ${resultados.length - fallas.length} pasan · ${fallas.length} fallan`)
  process.exit(fallas.length ? 1 : 0)
})().catch((e) => { console.error(e); process.exit(2) })
