#!/usr/bin/env node
// =====================================================================
// S4-T08 · Ensayo de punta a punta de la demo (entorno de demo + datos de demo).
//
// Sigue el guion de docs/demo/README.md con dos "equipos":
//   - ESCRITORIO (1280 px): el computador del presentador, en WEB_URL.
//   - CELULAR (390 px): un teléfono en la misma red, que abre WEB_LAN (IP del equipo).
// Todas las llamadas pasan por el reenvío /api de `npm run demo` (vite.config.js).
//
// Deja capturas con la franja de red abajo (método, ruta, código HTTP y respuesta)
// y resultados-ensayo.json en SALIDA (por defecto docs/evidencias/S4-T08).
//
// NO se ejecuta con `npm test` (necesita backend, base, SMTP local y navegador).
// Requisitos:
//   1. Datos de demo recién preparados: bash docs/demo/preparar-demo.sh
//   2. Backend con `mvn spring-boot:run` y el correo hacia un SMTP local que guarde .eml en CORREOS_DIR.
//   3. Frontend con `npm run demo` (Vite en modo demo, escuchando en la red local).
// Variables: WEB_URL (http://localhost:5173), WEB_LAN (IP de la red, p. ej. http://192.168.1.20:5173),
//            CORREOS_DIR, SALIDA, CHROMIUM.
// Modo "antes": MODO=antes captura cómo falla el login desde el celular con `npm run dev`
//               (sin reenvío): el backend rechaza el origen de la IP con 403 "Invalid CORS request".
// Uso: node tests/regresion/ensayo-demo-s4t08.cjs
// =====================================================================
const fs = require('node:fs')
const path = require('node:path')
const os = require('node:os')
const { chromium } = require('playwright')

const WEB = (process.env.WEB_URL || 'http://localhost:5173').replace(/\/+$/, '')
const WEB_LAN = (process.env.WEB_LAN || WEB).replace(/\/+$/, '')
const API_DIRECTA = (process.env.API_URL || 'http://localhost:8080').replace(/\/+$/, '')
const CORREOS = process.env.CORREOS_DIR || '/tmp/correos'
const SALIDA = path.resolve(process.env.SALIDA || path.join(__dirname, '../../../docs/evidencias/S4-T08'))
const MODO = process.env.MODO || 'ensayo'
const CLAVE = 'Campus123*'
const CLAVE_NUEVA = 'DemoCampus456!'
const SELLO = String(Date.now()).slice(-5)
const MARTA = { nombre: 'Marta Demo', correo: `marta.demo.${SELLO}@gmail.com` }
const PRODUCTO = `Audífonos Sony WH-CH520 (${SELLO})`

const ESCRITORIO = { width: 1280, height: 900 }
const CELULAR = { width: 390, height: 844 }

fs.mkdirSync(SALIDA, { recursive: true })

// ---------------------------------------------------------------------
// Registro de pasos
// ---------------------------------------------------------------------
const resultados = []
let numeroCaptura = MODO === 'antes' ? 0 : 1

async function paso(id, titulo, fn) {
  const inicio = Date.now()
  try {
    const nota = await fn()
    resultados.push({ id, titulo, resultado: 'PASA', nota: nota || '', ms: Date.now() - inicio })
    console.log(`✅ ${id} ${titulo}`)
  } catch (e) {
    const nota = String(e?.message || e).split('\n')[0].slice(0, 240)
    resultados.push({ id, titulo, resultado: 'FALLA', nota, ms: Date.now() - inicio })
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

/** Parte de la URL que se muestra en la franja: "/api/productos" o "/productos" si fue directa. */
function rutaApi(url) {
  for (const base of [WEB, WEB_LAN]) if (url.startsWith(base + '/api/')) return url.slice(base.length)
  if (url.startsWith(API_DIRECTA + '/')) return url.slice(API_DIRECTA.length)
  return null
}

async function nuevaPagina(viewport, base) {
  const ctx = await navegador.newContext({ viewport, locale: 'es-CO', deviceScaleFactor: 1 })
  const page = await ctx.newPage()
  page.base = base
  page.red = []
  const anotar = async (req, estado, cuerpo) => {
    let enviado = req.postData() || ''
    if (enviado.startsWith('{')) enviado = enviado.replace(/("(password|nuevaContrasena)":")[^"]*/g, '$1••••')
    else if (enviado) enviado = '[multipart]'
    page.red.push({ metodo: req.method(), ruta: rutaApi(req.url()), estado, enviado: enviado.slice(0, 90), cuerpo })
  }
  page.on('response', async (r) => {
    const req = r.request()
    if (!rutaApi(r.url()) || req.method() === 'OPTIONS' || req.resourceType() === 'image') return
    let cuerpo = ''
    try { cuerpo = (await r.text()).replace(/\s+/g, ' ') } catch { /* sin cuerpo */ }
    await anotar(req, r.status(), cuerpo)
  })
  // Una petición bloqueada por CORS no tiene respuesta visible para la página: se anota como fallida.
  page.on('requestfailed', async (req) => {
    if (!rutaApi(req.url()) || req.resourceType() === 'image') return
    await anotar(req, 0, `(sin respuesta: ${req.failure()?.errorText || 'error de red'})`)
  })
  return page
}

function llamadas(page, metodo, fragmento) {
  return page.red.filter((l) => l.metodo === metodo && l.ruta.split('?')[0].includes(fragmento))
}

async function esperarLlamada(page, metodo, fragmento, ms = 10000) {
  const fin = Date.now() + ms
  while (Date.now() < fin) {
    const l = llamadas(page, metodo, fragmento)
    if (l.length) return l[l.length - 1]
    await page.waitForTimeout(100)
  }
  throw new Error(`No hubo ${metodo} ${fragmento}`)
}

async function capturar(page, nombre, { franja = 4, completa = true } = {}) {
  const archivo = `${String(numeroCaptura).padStart(2, '0')}-${nombre}.png`
  numeroCaptura += 1
  const lineas = [`Equipo: ${page.base}  ·  ${page.viewportSize().width} px`].concat(page.red.slice(-franja).map((l) =>
    `${l.metodo} ${l.ruta}${l.enviado ? '  ' + l.enviado : ''}  →  ${l.estado}  ${l.cuerpo.slice(0, 150)}`))
  await page.evaluate(({ lineas, fija }) => {
    document.getElementById('__franja_red')?.remove()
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

async function ir(page, ruta) {
  page.red.length = 0
  await page.goto(`${page.base}${ruta}`)
  await page.waitForLoadState('networkidle')
}

async function iniciarSesion(page, correo, clave = CLAVE) {
  await ir(page, '/login')
  await page.getByLabel('Correo electrónico').fill(correo)
  await page.locator('#login-password').fill(clave)
  await page.getByRole('button', { name: 'Iniciar sesión' }).click()
  await page.waitForURL(/\/catalogo/, { timeout: 10000 })
  await page.waitForLoadState('networkidle')
}

async function sinDesborde(page) {
  const ancho = await page.evaluate(() => document.documentElement.scrollWidth)
  afirmar(ancho <= page.viewportSize().width + 1, `La página se desborda a lo ancho (${ancho}px)`)
}

/** Todas las fotos visibles del main cargaron (ninguna rota ni 404). */
async function fotosCargadas(page) {
  await page.waitForTimeout(500)
  const fotos = await page.evaluate(() => [...document.querySelectorAll('main img')]
    .filter((i) => !/logo/i.test(i.src))
    .map((i) => ({ src: i.src, ok: i.complete && i.naturalWidth > 0 })))
  const rotas = fotos.filter((f) => !f.ok)
  afirmar(fotos.length > 0, 'No hay fotos en la pantalla')
  afirmar(rotas.length === 0, `Fotos que no cargan: ${rotas.map((f) => f.src.split('/').pop()).join(', ')}`)
  return fotos.length
}

// ---------------------------------------------------------------------
// Correo (SMTP local)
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

/** Segunda línea de la parte text/plain del último correo a `destino` (el código o el token). */
async function ultimoCodigo(destino, despuesDe = 0) {
  for (let intento = 0; intento < 60; intento++) {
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

// Foto del producto de la demo: se dibuja con un canvas al empezar (carpeta temporal).
const TMP = fs.mkdtempSync(path.join(os.tmpdir(), 'ensayo-s4t08-'))
const FOTO = path.join(TMP, 'audifonos.png')

async function prepararFoto() {
  const page = await navegador.newPage()
  const datos = await page.evaluate(() => {
    const c = document.createElement('canvas'); c.width = 800; c.height = 600
    const g = c.getContext('2d')
    const f = g.createLinearGradient(0, 0, 0, 600); f.addColorStop(0, '#eef2ff'); f.addColorStop(1, '#c7d2fe')
    g.fillStyle = f; g.fillRect(0, 0, 800, 600)
    g.lineWidth = 34; g.strokeStyle = '#1f2937'; g.lineCap = 'round'
    g.beginPath(); g.arc(400, 330, 190, Math.PI * 1.05, Math.PI * 1.95); g.stroke()
    g.fillStyle = '#111827'
    g.beginPath(); g.ellipse(225, 360, 62, 92, 0, 0, Math.PI * 2); g.fill()
    g.beginPath(); g.ellipse(575, 360, 62, 92, 0, 0, Math.PI * 2); g.fill()
    g.fillStyle = '#2563eb'
    g.beginPath(); g.ellipse(225, 360, 30, 54, 0, 0, Math.PI * 2); g.fill()
    g.beginPath(); g.ellipse(575, 360, 30, 54, 0, 0, Math.PI * 2); g.fill()
    return c.toDataURL('image/png').split(',')[1]
  })
  fs.writeFileSync(FOTO, Buffer.from(datos, 'base64'))
  await page.close()
}

// =====================================================================
// MODO "antes": `npm run dev` (VITE_API_URL=http://localhost:8080) abierto desde la IP
// =====================================================================
async function antes() {
  const cel = await nuevaPagina(CELULAR, WEB_LAN)
  await paso('A-01', 'Sin reenvío: el celular (origen con IP) no puede iniciar sesión', async () => {
    await ir(cel, '/login')
    await cel.getByLabel('Correo electrónico').fill('activa2@gmail.com')
    await cel.locator('#login-password').fill(CLAVE)
    await cel.getByRole('button', { name: 'Iniciar sesión' }).click()
    const l = await esperarLlamada(cel, 'POST', '/auth/login')
    await cel.waitForTimeout(600)
    afirmar(!/\/catalogo/.test(cel.url()), 'Inició sesión: el problema no se reproduce')
    await capturar(cel, 'celular-ANTES-sin-proxy-login-bloqueado')
    return `POST /auth/login → ${l.estado} ${l.cuerpo}`
  })
  await cel.context().close()
}

// =====================================================================
// MODO "ensayo": guion completo de la demo
// =====================================================================
async function ensayo() {
  const datos = {}

  // ---------------- 1 · Comprador en el celular (el catálogo pide sesión) ----------------
  const luis = await nuevaPagina(CELULAR, WEB_LAN)
  await paso('E-01', 'Celular (IP de la red) · Luis inicia sesión por /api → 200 y cookie de sesión', async () => {
    await iniciarSesion(luis, 'activa2@gmail.com')
    afirmar(llamadas(luis, 'POST', '/auth/login')[0]?.estado === 200, 'El login no respondió 200')
    const sesion = (await luis.context().cookies()).find((c) => c.name === 'CM_SESION')
    afirmar(sesion && sesion.httpOnly, 'Sin cookie HttpOnly de sesión')
    return `cookie ${sesion.name} en ${sesion.domain}, HttpOnly, SameSite=${sesion.sameSite}`
  })
  await paso('E-02', 'Celular · catálogo con las fotos de los datos de demo', async () => {
    await ir(luis, '/catalogo')
    const l = llamadas(luis, 'GET', '/api/productos').pop()
    afirmar(l?.estado === 200, `GET /api/productos → ${l?.estado}`)
    const n = await luis.locator('main article').count()
    afirmar(n === 4, `Se esperaban los 4 productos disponibles de las semillas y hay ${n}`)
    const fotos = await fotosCargadas(luis)
    await sinDesborde(luis)
    await capturar(luis, 'celular-catalogo-con-fotos')
    return `${fotos} fotos cargadas por /api/imagenes`
  })

  // ---------------- 2 · Registro, verificación y login (escritorio) ----------------
  const marta = await nuevaPagina(ESCRITORIO, WEB)
  await paso('E-03', 'Escritorio · registro de una cuenta nueva → 202', async () => {
    datos.antesRegistro = Date.now()
    await ir(marta, '/registro')
    await marta.getByLabel('Nombre y Apellidos').fill(MARTA.nombre)
    await marta.getByLabel('Correo electrónico').fill(MARTA.correo)
    await marta.getByLabel('Contraseña', { exact: true }).fill(CLAVE)
    await marta.getByLabel('Confirmar contraseña').fill(CLAVE)
    await marta.getByRole('checkbox').check()
    await marta.getByRole('button', { name: /Crear cuenta/ }).click()
    const l = await esperarLlamada(marta, 'POST', '/auth/registro')
    afirmar(l.estado === 202, `Se esperaba 202 y llegó ${l.estado}`)
    await marta.waitForURL(/\/verificacion/)
    await marta.waitForLoadState('networkidle')
    await capturar(marta, 'escritorio-registro-exitoso')
  })
  await paso('E-04', 'Escritorio · verificación con el código que llegó al correo → 200', async () => {
    const codigo = await ultimoCodigo(MARTA.correo, datos.antesRegistro - 1000)
    afirmar(/^\d{6}$/.test(codigo), `El correo no trae un código de 6 dígitos: ${codigo}`)
    await ir(marta, `/verificacion/codigo?correo=${encodeURIComponent(MARTA.correo)}`)
    await marta.getByLabel('Dígito 1 de 6').pressSequentially(codigo)
    await marta.getByRole('button', { name: /Verificar cuenta/ }).click()
    const l = await esperarLlamada(marta, 'POST', '/auth/verificar')
    afirmar(l.estado === 200, `Se esperaba 200 y llegó ${l.estado}`)
    await marta.waitForTimeout(600)
    await capturar(marta, 'escritorio-cuenta-verificada')
  })
  await paso('E-05', 'Escritorio · login → cookie de sesión por /api y catálogo con su nombre', async () => {
    await iniciarSesion(marta, MARTA.correo)
    afirmar(llamadas(marta, 'POST', '/auth/login')[0]?.estado === 200, 'El login no respondió 200')
    const cookies = await marta.context().cookies()
    const sesion = cookies.find((c) => c.name === 'CM_SESION')
    afirmar(sesion && sesion.httpOnly, 'No quedó la cookie HttpOnly CM_SESION en el origen del frontend')
    afirmar((await marta.locator('header').first().innerText()).includes(MARTA.nombre), 'La cabecera no muestra el nombre')
    await capturar(marta, 'escritorio-login-catalogo')
    return `cookie ${sesion.name} en ${sesion.domain}, HttpOnly, SameSite=${sesion.sameSite}`
  })

  // ---------------- 3 · Perfil, publicar y descuento (escritorio) ----------------
  await paso('E-06', 'Escritorio · perfil: WhatsApp público → 201', async () => {
    await ir(marta, '/perfil')
    await marta.getByLabel('Tipo de contacto').selectOption('WHATSAPP')
    await marta.getByLabel('Dato de contacto').fill('+57 315 222 3344')
    await marta.getByLabel(/Mostrarlo como público/).check()
    await marta.getByRole('button', { name: 'Agregar' }).click()
    const l = await esperarLlamada(marta, 'POST', '/usuarios/yo/contactos')
    afirmar(l.estado === 201, `Se esperaba 201 y llegó ${l.estado}`)
    await marta.waitForTimeout(400)
    await capturar(marta, 'escritorio-perfil-whatsapp-publico')
  })
  await paso('E-07', 'Escritorio · publicar con foto → 201 y aparece en el catálogo con su foto', async () => {
    await ir(marta, '/productos/nuevo')
    await marta.getByLabel('Título del producto *').fill(PRODUCTO)
    await marta.getByLabel('Categoría *').selectOption({ label: 'Electrónica' })
    await marta.selectOption('#condicion', 'USADO')
    await marta.getByLabel('Precio (COP) *').fill('120000')
    await marta.getByLabel('Descripción *').fill('Audífonos inalámbricos con 40 horas de batería. Incluyen cable de carga. Entrega en la biblioteca central.')
    await marta.locator('input[type=file]#imagen').setInputFiles(FOTO)
    await marta.waitForTimeout(400)
    marta.red.length = 0
    await marta.getByRole('button', { name: 'Publicar producto' }).click()
    const l = await esperarLlamada(marta, 'POST', '/productos', 15000)
    afirmar(l.estado === 201, `Se esperaba 201 y llegó ${l.estado}`)
    datos.producto = JSON.parse(l.cuerpo).id
    await marta.waitForURL(/\/catalogo/)
    await marta.waitForLoadState('networkidle')
    await marta.getByText(SELLO).first().waitFor({ timeout: 8000 })
    await fotosCargadas(marta)
    await capturar(marta, 'escritorio-publicado-en-catalogo')
    return `producto ${datos.producto}`
  })
  await paso('E-08', 'Escritorio · panel del vendedor: 20 % de descuento → 200 (precio final 96.000)', async () => {
    await ir(marta, `/panel-vendedor/${datos.producto}`)
    await marta.getByLabel('Porcentaje de descuento').fill('20')
    await marta.locator('form button[type=submit]').click()
    const l = await esperarLlamada(marta, 'PUT', `/productos/${datos.producto}/descuento`)
    afirmar(l.estado === 200, `Se esperaba 200 y llegó ${l.estado}`)
    await marta.waitForTimeout(500)
    afirmar(/96\.000/.test(await marta.locator('main').first().innerText()), 'No se ve el precio final 96.000')
    await capturar(marta, 'escritorio-panel-vendedor-descuento-20')
  })

  // ---------------- 4 · Comprador en el celular ----------------
  await paso('E-09', 'Celular · busca "Sony" y encuentra el producto con descuento', async () => {
    await ir(luis, '/catalogo')
    // En celular el botón "Aplicar" no se muestra (mockup): la búsqueda se envía con Enter.
    await luis.getByRole('searchbox', { name: 'Búsqueda rápida' }).fill('Sony')
    await luis.keyboard.press('Enter')
    await luis.waitForLoadState('networkidle')
    await luis.waitForTimeout(400)
    const titulos = await luis.locator('main article h3').allInnerTexts()
    afirmar(titulos.some((t) => t.includes(SELLO)), `Resultados: ${titulos.join(', ')}`)
    await sinDesborde(luis)
    await capturar(luis, 'celular-busqueda-sony')
  })
  await paso('E-10', 'Celular · detalle: precio con descuento, WhatsApp público y "Estoy interesado" → 201', async () => {
    await ir(luis, `/productos/${datos.producto}`)
    const texto = (await luis.locator('main').first().innerText()).replace(/\s+/g, ' ')
    afirmar(/96\.000/.test(texto) && /120\.000/.test(texto), 'No se ven el precio final y el base')
    afirmar(/315 ?222 ?3344/.test(texto), 'No aparece el WhatsApp público de Marta')
    await luis.getByRole('button', { name: 'Estoy interesado' }).click()
    const l = await esperarLlamada(luis, 'POST', `/productos/${datos.producto}/intereses`)
    afirmar(l.estado === 201, `Se esperaba 201 y llegó ${l.estado}`)
    await luis.getByRole('button', { name: 'Ya mostraste interés' }).waitFor()
    await sinDesborde(luis)
    await capturar(luis, 'celular-detalle-interes-registrado')
  })

  // ---------------- 5 · Venta (escritorio) ----------------
  await paso('E-11', 'Escritorio · Marta ve a Luis en "Interesados" y confirma la venta → 201', async () => {
    await ir(marta, `/productos/${datos.producto}`)
    const lista = marta.getByRole('region', { name: 'Interesados en tu producto' })
    afirmar((await lista.innerText()).includes('Luis Activo Dos'), 'Luis no aparece en la lista')
    await capturar(marta, 'escritorio-lista-interesados')
    marta.red.length = 0
    await marta.getByRole('button', { name: 'Marcar como vendido' }).first().click()
    await marta.getByRole('dialog').getByRole('button', { name: 'Confirmar venta' }).click()
    const l = await esperarLlamada(marta, 'POST', `/productos/${datos.producto}/venta`)
    afirmar(l.estado === 201, `Se esperaba 201 y llegó ${l.estado}`)
    await marta.waitForTimeout(800)
    await capturar(marta, 'escritorio-venta-confirmada')
  })

  // ---------------- 6 · Calificación (celular) ----------------
  await paso('E-12', 'Celular · Luis califica la compra con 5 estrellas → 201', async () => {
    await ir(luis, `/productos/${datos.producto}`)
    await luis.locator('label[for="cal-estrella-5"]').click()
    await luis.getByLabel('Comentario (opcional)').fill('Excelente vendedora, entrega puntual en la biblioteca.')
    await luis.getByRole('button', { name: 'Enviar calificación' }).click()
    const l = await esperarLlamada(luis, 'POST', '/calificacion')
    afirmar(l.estado === 201, `Se esperaba 201 y llegó ${l.estado}`)
    await luis.waitForTimeout(600)
    await sinDesborde(luis)
    await capturar(luis, 'celular-calificacion-enviada')
  })
  await paso('E-13', 'Celular · cerrar sesión → 200 y las rutas privadas piden sesión', async () => {
    luis.red.length = 0
    await luis.getByRole('button', { name: 'Cuenta' }).click()
    await luis.getByRole('button', { name: 'Cerrar sesión' }).click()
    const l = await esperarLlamada(luis, 'POST', '/auth/logout')
    afirmar(l.estado === 200, `Se esperaba 200 y llegó ${l.estado}`)
    await luis.waitForURL(/\/login/)
    await ir(luis, '/perfil')
    afirmar(/\/login/.test(luis.url()), `Sin sesión /perfil terminó en ${luis.url()}`)
  })
  await luis.context().close()

  // ---------------- 7 · Moderación (escritorio) ----------------
  const admin = await nuevaPagina(ESCRITORIO, WEB)
  await paso('E-14', 'Escritorio · ADMIN desactiva la Lámpara con motivo → 200 y sale del catálogo', async () => {
    await iniciarSesion(admin, 'admin@gmail.com', 'Admin123*')
    await admin.getByRole('navigation', { name: 'Principal' }).getByRole('link', { name: 'Moderación' }).click()
    await admin.waitForURL(/\/admin\/productos/)
    await admin.waitForLoadState('networkidle')
    await capturar(admin, 'escritorio-panel-moderacion')
    admin.red.length = 0
    await admin.getByRole('row', { name: /Lámpara LED/ }).getByRole('button', { name: 'Desactivar' }).click()
    await admin.getByLabel(/Motivo/i).fill('Ensayo de demo: publicación sin datos de entrega.')
    await admin.getByRole('button', { name: 'Confirmar desactivación' }).click()
    const l = await esperarLlamada(admin, 'PATCH', '/admin/productos/5/estado')
    afirmar(l.estado === 200 && /INACTIVO/.test(l.cuerpo), `Respuesta ${l.estado} ${l.cuerpo}`)
    await admin.waitForTimeout(600)
    await capturar(admin, 'escritorio-producto-desactivado')
  })
  const visitante2 = await nuevaPagina(CELULAR, WEB_LAN)
  await paso('E-15', 'Celular · Carlos inicia sesión y el catálogo ya no muestra la Lámpara desactivada', async () => {
    await iniciarSesion(visitante2, 'interesado3@gmail.com')
    await ir(visitante2, '/catalogo')
    afirmar(/\/catalogo/.test(visitante2.url()), `Terminó en ${visitante2.url()}`)
    afirmar(await visitante2.locator('main article').count() === 3, 'Se esperaban 3 productos: los 4 de las semillas menos la Lámpara')
    const titulos = await visitante2.locator('main article h3').allInnerTexts()
    afirmar(!titulos.some((t) => /Lámpara/.test(t)), `La Lámpara sigue en el catálogo: ${titulos.join(', ')}`)
    await capturar(visitante2, 'celular-catalogo-sin-desactivado')
  })
  await visitante2.context().close()
  await admin.context().close()

  // ---------------- 8 · Recuperación de contraseña (celular) ----------------
  const recup = await nuevaPagina(CELULAR, WEB_LAN)
  await paso('E-16', 'Celular · recuperar contraseña: llega el correo, se cambia la clave y entra con la nueva', async () => {
    const antes = Date.now()
    await ir(recup, '/recuperar-contrasena')
    await recup.getByLabel(/Correo electrónico/).fill(MARTA.correo)
    await recup.getByRole('button', { name: 'Enviar código' }).click()
    afirmar((await esperarLlamada(recup, 'POST', '/auth/recuperacion/solicitar')).estado === 200, 'La solicitud no respondió 200')
    const token = await ultimoCodigo(MARTA.correo, antes - 1000)
    await ir(recup, '/recuperar-contrasena/nueva')
    // En celular las etiquetas son más cortas ("Código de seguridad", "Confirmar contraseña").
    await recup.getByLabel(/Código de seguridad/).fill(token)
    await recup.getByLabel('Nueva contraseña', { exact: true }).fill(CLAVE_NUEVA)
    await recup.getByLabel(/Confirmar/).fill(CLAVE_NUEVA)
    await recup.getByRole('button', { name: 'Cambiar contraseña' }).click()
    const l = await esperarLlamada(recup, 'POST', '/auth/recuperacion/confirmar')
    afirmar(l.estado === 200, `Se esperaba 200 y llegó ${l.estado}`)
    await recup.waitForTimeout(500)
    await capturar(recup, 'celular-contrasena-cambiada')
    await iniciarSesion(recup, MARTA.correo, CLAVE_NUEVA)
  })
  await recup.context().close()
  await marta.context().close()
}

// =====================================================================
;(async () => {
  navegador = await chromium.launch(process.env.CHROMIUM ? { executablePath: process.env.CHROMIUM } : {})
  if (MODO === 'antes') {
    await antes()
  } else {
    // Las capturas del ensayo anterior se reemplazan (la 00 del modo "antes" se conserva).
    for (const f of fs.readdirSync(SALIDA)) if (/^(0[1-9]|[1-9]\d)-.*\.png$/.test(f)) fs.unlinkSync(path.join(SALIDA, f))
    await prepararFoto()
    await ensayo()
  }
  await navegador.close()

  const pasan = resultados.filter((r) => r.resultado === 'PASA').length
  const archivo = MODO === 'antes' ? 'resultados-antes.json' : 'resultados-ensayo.json'
  fs.writeFileSync(path.join(SALIDA, archivo), JSON.stringify({
    fecha: new Date().toISOString(), modo: MODO, web: WEB, webLan: WEB_LAN, total: resultados.length, pasan, resultados
  }, null, 2))
  console.log(`\n${resultados.length} pasos · ${pasan} pasan · ${resultados.length - pasan} fallan`)
  // En modo "antes" el paso PASA cuando el problema se reproduce.
  process.exit(pasan === resultados.length ? 0 : 1)
})()
