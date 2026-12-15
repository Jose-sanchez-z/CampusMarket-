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
    await volver.click()
    await page.waitForURL(web + '/')
    await page.locator('#titulo-bienvenida').waitFor()
  }
  await page.close()
  console.log('Acceso correcto a', width, 'px')
}

async function ejecutar() {
  const browser = await chromium.launch({ executablePath: process.env.CHROMIUM })
  try {
    for (const width of [1280, 768, 390]) await acceso(browser, width)
  } finally {
    await browser.close()
  }
}
ejecutar().catch(e => { console.error(e); process.exitCode = 1 })
