// Con el stack local, las semillas S1–S3 y Playwright como en regresion-s4t04.cjs.
// Desde frontend: node tests/regresion/navegacion.cjs
const assert = require('node:assert/strict')
const { chromium } = require('playwright')

const web = process.env.WEB_URL || 'http://localhost:5173'

async function probar(browser, width) {
  const page = await browser.newPage({ viewport: { width, height: 812 }, reducedMotion: 'reduce' })
  const nav = page.getByRole('navigation', { name: 'Principal' })
  const menu = page.getByRole('button', { name: 'Menú', exact: true })
  const cuenta = page.getByRole('button', { name: 'Cuenta', exact: true })
  const enlace = name => nav.getByRole('link', { name, exact: true })
  const errores = []
  page.on('pageerror', e => errores.push(e.message))

  async function abrirMenu() {
    if (await menu.isVisible() && await menu.getAttribute('aria-expanded') === 'false') await menu.click()
  }
  async function ir(nombre, destino) {
    await abrirMenu()
    await enlace(nombre).click()
    await page.waitForURL(web + destino)
    if (await menu.isVisible()) assert.equal(await menu.getAttribute('aria-expanded'), 'false')
    assert.ok(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth))
  }

  await page.goto(web + '/')
  await page.locator('h1').waitFor()
  if (await menu.isVisible()) {
    await menu.press('Enter')
    assert.ok(await enlace('Crear cuenta').isVisible())
    await page.keyboard.press('Escape')
    assert.equal(await menu.getAttribute('aria-expanded'), 'false')
  }
  for (const [nombre, ruta] of [['Iniciar sesión', '/login'], ['Crear cuenta', '/registro'], ['Explorar', '/login']]) {
    await ir(nombre, ruta)
    await page.locator('form').waitFor()
    assert.equal(await nav.count(), 0)
    await page.goBack()
    await page.locator('h1#titulo-bienvenida').waitFor()
  }
  await ir('¿Cómo funciona?', '/#como-funciona')
  await page.locator('#como-funciona:focus').waitFor()
  assert.equal(await page.locator('#como-funciona li').count(), 3)
  await ir('Desarrolladores', '/desarrolladores')
  assert.equal(await page.locator('main section').first().getByRole('listitem').count(), 9)
  assert.equal(await page.getByText('AI Copilot', { exact: true }).count(), 3)
  assert.equal(await nav.count(), 0)
  await page.getByRole('link', { name: 'Volver al inicio' }).click()
  await page.locator('#titulo-bienvenida').waitFor()
  await ir('¿Quiénes somos?', '/#quienes-somos')
  await page.locator('#quienes-somos:focus').waitFor()
  await ir('Comercio seguro', '/#comercio-seguro')
  await page.locator('#comercio-seguro:focus').waitFor()
  assert.equal(await page.locator('#comercio-seguro li').count(), 4)
  await ir('CampusMarket', '/')
  await abrirMenu()
  await enlace('Vender').click()
  await page.waitForURL(url => url.pathname === '/login' && url.searchParams.get('redirect') === '/productos/nuevo')
  await page.locator('#login-correo').fill('activa1@gmail.com')
  await page.locator('#login-password').fill('Campus123*')
  await page.locator('form button[type=submit]').click()
  await page.waitForURL(web + '/productos/nuevo')
  await page.locator('#titulo').waitFor()
  await page.goto(web + '/')
  await page.waitForURL(web + '/catalogo')
  await cuenta.waitFor()
  await abrirMenu()
  assert.deepEqual(await nav.getByRole('link').allTextContents(),
    ['Catálogo', 'Categorías', 'Favoritos', 'Publicar', 'Panel Vendedor', 'Mi Perfil'])
  await ir('Favoritos', '/favoritos')
  await ir('Publicar', '/productos/nuevo')
  await ir('Categorías', '/categorias')
  await ir('Panel Vendedor', '/panel-vendedor')
  await ir('Mi Perfil', '/perfil')
  await ir('Catálogo', '/catalogo')
  await cuenta.click()
  await page.getByRole('button', { name: 'Cerrar sesión' }).click()
  await page.waitForURL(web + '/login')
  assert.equal(await nav.count(), 0)
  assert.deepEqual(errores, [])
  await page.close()
  console.log('Navegación correcta a', width, 'px')
}

async function ejecutar() {
  const browser = await chromium.launch({ executablePath: process.env.CHROMIUM })
  try {
    for (const ancho of [1280, 390]) await probar(browser, ancho)
  } finally {
    await browser.close()
  }
}

ejecutar().catch(error => { console.error(error); process.exitCode = 1 })
