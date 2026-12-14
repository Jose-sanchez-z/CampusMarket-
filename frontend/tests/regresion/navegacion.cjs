// Con el stack local, las semillas S1–S3 y Playwright como en regresion-s4t04.cjs.
// Desde frontend: node tests/regresion/navegacion.cjs
const assert = require('node:assert/strict')
const { chromium } = require('playwright')

const web = process.env.WEB_URL || 'http://localhost:5173'

async function probar(browser, width) {
  const page = await browser.newPage({ viewport: { width, height: 812 }, reducedMotion: 'reduce' })
  const nav = page.getByRole('navigation', { name: 'Principal' })
  const menu = nav.locator('[aria-controls=enlaces-principales]')
  const cuenta = nav.getByRole('button', { name: 'Cuenta' })
  const enlace = name => nav.getByRole('link', { name, exact: true })
  const errores = []
  page.on('pageerror', e => errores.push(e.message))

  async function abrirMenu() {
    if (await menu.isVisible()) await menu.click()
  }
  async function ir(nombre, destino) {
    await abrirMenu()
    await enlace(nombre).click()
    await page.waitForURL(web + destino)
    assert.equal(await menu.getAttribute('aria-expanded'), 'false')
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
  await ir('Iniciar sesión', '/login')
  await ir('Crear cuenta', '/registro')
  await ir('¿Cómo funciona?', '/#como-funciona')
  await page.locator('#como-funciona:focus').waitFor()
  assert.equal(await page.locator('#como-funciona li').count(), 3)
  await ir('Desarrolladores', '/desarrolladores')
  assert.equal(await page.locator('main section').first().getByRole('listitem').count(), 9)
  assert.equal(await page.getByText('AI Copilot', { exact: true }).count(), 3)
  await ir('¿Quiénes somos?', '/#quienes-somos')
  await page.locator('#quienes-somos:focus').waitFor()
  await ir('Comercio seguro', '/#comercio-seguro')
  await page.locator('#comercio-seguro:focus').waitFor()
  assert.equal(await page.locator('#comercio-seguro li').count(), 4)
  await ir('CampusMarket', '/')
  await ir('Explorar', '/login')
  await abrirMenu()
  await enlace('Vender').click()
  await page.waitForURL(url => url.pathname === '/login' && url.searchParams.get('redirect') === '/productos/nuevo')
  await page.locator('#login-correo').fill('activa1@gmail.com')
  await page.locator('#login-password').fill('Campus123*')
  await page.locator('form button[type=submit]').click()
  await page.waitForURL(web + '/productos/nuevo')
  await page.locator('#titulo').waitFor()
  await ir('CampusMarket', '/')
  await ir('Desarrolladores', '/desarrolladores')
  await page.reload()
  await page.locator('h1').waitFor()
  await ir('Vender', '/productos/nuevo')
  await ir('Explorar', '/catalogo')
  await ir('Mi Perfil', '/perfil')
  await abrirMenu()
  if (await cuenta.isVisible()) await cuenta.click()
  assert.ok(await enlace('Panel Vendedor').isVisible())
  assert.ok(await enlace('Categorías').isVisible())
  assert.equal(await enlace('Moderación').count(), 0)
  await nav.getByRole('button', { name: 'Cerrar sesión' }).click()
  await page.waitForURL(web + '/login')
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
