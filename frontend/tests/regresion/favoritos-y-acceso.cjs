const assert = require('node:assert/strict')
const { chromium } = require('playwright')
const web = process.env.WEB_URL || 'http://127.0.0.1:5173'

async function sinDesborde(page) {
  assert.ok(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth))
}

async function acceso(browser, width) {
  const page = await browser.newPage({ viewport: { width, height: 860 } })
  // Repetir el 401 en varios tamaños sin consumir intentos de acceso.
  await page.route('**/auth/**', route => route.fulfill({
    status: route.request().url().endsWith('/registro') ? 409 : 401, json: {},
  }))
  const recuperar = page.getByRole('link', { name: '¿Olvidaste tu contraseña?' })
  async function debajo(selector) {
    const campo = await page.locator(selector).boundingBox()
    const enlace = await recuperar.boundingBox()
    assert.ok(enlace && enlace.y >= campo.y + campo.height)
  }
  for (const ruta of ['login', 'registro']) {
    await page.goto(web + '/' + ruta)
    const volver = page.getByRole('link', { name: 'Volver', exact: true })
    await volver.waitFor()
    const boton = await volver.boundingBox()
    const logo = await page.getByAltText('CampusMarket').boundingBox()
    assert.ok(boton.height >= 44 && boton.width >= 44 && boton.x + boton.width <= logo.x)
    const login = ruta === 'login'
    if (login) await debajo('#login-password')
    else assert.equal(await recuperar.count(), 0)
    await page.locator('input[type=email]').fill('activa1@gmail.com')
    if (!login) {
      await page.locator('#nombre').fill('Ana Prueba')
      await page.locator('#confirmacion').fill('Clave123*')
      if (width >= 768) await page.locator('#terminos').press('Space')
    }
    await page.locator(login ? '#login-password' : '#password').fill('Clave123*')
    await page.locator('form button[type=submit]').click()
    await page.locator(login ? '#login-password-ayuda .error-campo' : '#correo-error').waitFor()
    await debajo(login ? '#login-password-ayuda' : '#correo-error')
    await sinDesborde(page)
    await recuperar.click()
    assert.equal(await page.locator('#rec-correo').inputValue(), 'activa1@gmail.com')
    await page.goBack()
    await volver.click()
    await page.waitForURL(web + '/')
    await page.locator('#titulo-bienvenida').waitFor()
  }
  await page.close()
  console.log('Acceso correcto a', width, 'px')
}

// PostgreSQL local con V11 y semillas S1–S5. Al terminar se retiran los datos creados.
async function favoritos(browser, width) {
  const page = await browser.newPage({ viewport: { width, height: 880 }, reducedMotion: 'reduce' })
  page.setDefaultTimeout(12000)
  const errores = []
  page.on('pageerror', e => errores.push(e.message))
  const nombre = 'Semestre ' + width
  const titulo = /Balón de Baloncesto/
  const tarjeta = page.locator('article').filter({ hasText: titulo })
  const dialogo = page.getByRole('dialog')
  const boton = (contenedor, name) => contenedor.getByRole('button', { name, exact: true })
  const guardado = 'Guardado en favoritos, administrar listas'
  const menu = boton(page, 'Menú')
  async function misFavoritos() {
    if (await menu.isVisible()) await menu.click()
    await page.getByRole('link', { name: 'Favoritos', exact: true }).click()
    await page.getByRole('heading', { name: 'Mis favoritos' }).waitFor()
  }
  await page.goto(web + '/login')
  await page.fill('#login-correo', 'activa1@gmail.com')
  await page.fill('#login-password', 'Campus123*')
  await page.locator('form button[type=submit]').click()
  await page.waitForURL('**/catalogo')
  await tarjeta.waitFor()
  const propia = page.locator('article').filter({ hasText: 'Cálculo de Stewart' })
  await propia.waitFor()
  assert.equal(await propia.locator('[aria-pressed]').count(), 0)
  // Un fallo del servidor debe revertir el corazón y permitir reintentar.
  await page.route('**/favoritos/productos', route => route.fulfill({
    status: 422, json: { codigo: 'LIMITE_FAVORITOS', mensaje: 'Límite de 100 productos' },
  }), { times: 1 })
  await boton(tarjeta, 'Guardar en favoritos').click()
  await page.getByText('Límite de 100 productos').waitFor()
  await boton(tarjeta, 'Guardar en favoritos').click()
  await page.getByText('Guardado en Favoritos', { exact: true }).waitFor()
  assert.equal(new URL(page.url()).pathname, '/catalogo')
  await sinDesborde(page)
  const corazon = boton(tarjeta, guardado)
  await corazon.press('Enter')
  await dialogo.locator('#nueva-lista').fill(nombre)
  await boton(dialogo, 'Crear y guardar').click()
  await dialogo.getByText('Guardado en ' + nombre).waitFor()
  assert.ok(await dialogo.getByRole('checkbox', { name: new RegExp(nombre) }).isChecked())
  await dialogo.getByRole('checkbox', { name: /Favoritos/ }).uncheck()
  await dialogo.getByText('Quitado de Favoritos').waitFor()
  await sinDesborde(page)
  await page.keyboard.press('Escape')
  await dialogo.waitFor({ state: 'hidden' })
  assert.ok(await corazon.evaluate(el => el === document.activeElement))
  await tarjeta.getByRole('heading').click()
  await page.waitForURL('**/productos/*')
  await boton(page, guardado).waitFor()
  await sinDesborde(page)
  await misFavoritos()
  const retirada = page.locator('article').filter({ hasText: 'Manual de física' })
  await retirada.getByText('No disponible').waitFor()
  assert.equal(await boton(retirada, 'Ver').count(), 0)
  await retirada.getByRole('heading').click()
  assert.equal(new URL(page.url()).pathname, '/favoritos')
  await page.getByRole('button', { name: new RegExp(nombre) }).click()
  await tarjeta.waitFor()
  assert.ok(new URL(page.url()).searchParams.has('lista'))
  await page.reload()
  await tarjeta.waitFor()
  await sinDesborde(page)
  await boton(tarjeta, 'Quitar de la lista').click()
  await page.getByText('Aún no guardaste nada').waitFor()
  await boton(page, 'Renombrar').click()
  await page.fill('#nombre-lista', nombre + ' nuevo')
  await boton(page, 'Guardar').click()
  await page.getByRole('button', { name: new RegExp(nombre + ' nuevo') }).waitFor()
  await boton(page, 'Eliminar lista').click()
  await boton(dialogo, 'Eliminar').click()
  await retirada.waitFor()
  assert.equal(await page.getByRole('button', { name: new RegExp(nombre) }).count(), 0)
  await sinDesborde(page)
  assert.deepEqual(errores, [])
  await page.close()
  console.log('Favoritos correctos a', width, 'px')
}

async function ejecutar() {
  const browser = await chromium.launch({ executablePath: process.env.CHROMIUM })
  try {
    for (const width of [1280, 768, 390]) await acceso(browser, width)
    for (const width of [1280, 390]) await favoritos(browser, width)
  } finally {
    await browser.close()
  }
}
ejecutar().catch(e => { console.error(e); process.exitCode = 1 })
