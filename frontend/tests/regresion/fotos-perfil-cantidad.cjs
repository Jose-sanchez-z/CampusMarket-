// Solo en una base local desechable con V1–V12 y semillas S1–S4.
const { chromium } = require('playwright')
const assert = require('node:assert/strict')
const path = require('node:path')
const web = process.env.WEB_URL || 'http://localhost:5173'
const foto = path.resolve(__dirname, '../../src/assets/img/logo-claro.png')

async function comprobarAncho(page) {
  const ancho = await page.evaluate(() => document.documentElement.scrollWidth)
  assert.ok(ancho <= page.viewportSize().width, `Desbordamiento en ${page.url()}: ${ancho}px`)
}

async function sesion(browser, width, correo) {
  const page = await browser.newPage({ viewport: { width, height: 850 } })
  page.setDefaultTimeout(15000)
  await page.goto(web + '/login', { waitUntil: 'domcontentloaded' })
  await page.fill('#login-correo', correo)
  await page.fill('#login-password', 'Campus123*')
  await page.locator('form button[type=submit]').click()
  await page.waitForURL('**/catalogo')
  return page
}

async function probar(browser, width) {
  const vendedor = await sesion(browser, width, 'activa1@gmail.com')
  const comprador = await sesion(browser, width, 'activa2@gmail.com')
  await vendedor.goto(web + '/perfil')
  const subida = vendedor.waitForResponse(r => r.request().method() === 'POST' && r.url().endsWith('/usuarios/yo/foto'))
  await vendedor.locator('input[type=file]').setInputFiles(foto)
  assert.equal((await subida).status(), 200)
  await vendedor.getByRole('button', { name: 'Cambiar foto' }).waitFor()
  await vendedor.waitForFunction(() => document.querySelector('button[aria-label="Cuenta"] img')?.naturalWidth > 0)
  await comprobarAncho(vendedor)

  await vendedor.goto(web + '/productos/nuevo')
  await vendedor.fill('#titulo', 'Prueba de existencias ' + Date.now())
  await vendedor.selectOption('#categoria', { index: 1 })
  await vendedor.fill('#precio', '12500')
  await vendedor.selectOption('#condicion', 'USADO')
  await vendedor.fill('#cantidad', '4')
  await vendedor.fill('#descripcion', 'Dos imágenes, tres unidades')
  await vendedor.setInputFiles('#imagen', [foto, foto])
  await vendedor.getByText('2 de 5 fotos').waitFor()
  await comprobarAncho(vendedor)
  const creado = vendedor.waitForResponse(r => r.request().method() === 'POST' && r.url().endsWith('/productos'))
  await vendedor.getByRole('button', { name: 'Publicar producto' }).click()
  const respuesta = await creado
  assert.equal(respuesta.status(), 201)
  const producto = await respuesta.json()
  assert.equal(producto.condicion, 'USADO')
  assert.equal(producto.imagenes.length, 2)
  assert.equal(producto.imagenPrincipal, producto.imagenes[0].url)
  const detalle = web + '/productos/' + producto.id
  await vendedor.waitForURL('**/catalogo*')
  await vendedor.goto(detalle + '/editar')
  await vendedor.locator('#cantidad').waitFor()
  assert.equal(await vendedor.inputValue('#cantidad'), '4')
  assert.equal(await vendedor.inputValue('#condicion'), 'USADO')
  await vendedor.selectOption('#condicion', 'NUEVO')
  await vendedor.fill('#cantidad', '3')
  await comprobarAncho(vendedor)
  await vendedor.locator('form button[type=submit]').click()
  await vendedor.waitForURL('**/catalogo*')
  await comprador.goto(detalle)
  await comprador.getByText('Condición: Nuevo', { exact: true }).waitFor()
  await comprador.getByText('Quedan 3 unidades', { exact: true }).waitFor()
  await comprador.getByRole('button', { name: /Estoy interesado/ }).click()
  await comprador.getByText('Ya mostraste interés').waitFor()
  await vendedor.goto(detalle)
  await vendedor.getByRole('button', { name: 'Marcar como vendido' }).click()
  await vendedor.fill('#unidades', '2')
  await comprobarAncho(vendedor)
  await vendedor.getByRole('button', { name: 'Confirmar venta' }).click()
  await vendedor.getByText('Queda 1 unidad', { exact: true }).waitFor()
  await vendedor.getByText('Venta registrada', { exact: true }).waitFor()
  await comprador.reload()
  await comprador.getByText('Queda 1 unidad', { exact: true }).waitFor()
  await comprador.locator('label[for=cal-estrella-5]').click()
  await comprobarAncho(comprador)
  await comprador.getByRole('button', { name: 'Enviar calificación' }).click()
  await comprador.getByText('Gracias por tu calificación').waitFor()
  await comprador.goto(web + '/perfil')
  await comprador.getByText(producto.titulo, { exact: true }).waitFor()
  await comprobarAncho(comprador)
  await vendedor.goto(web + '/perfil')
  await vendedor.getByRole('button', { name: 'Quitar foto' }).click()
  await vendedor.getByRole('dialog').getByRole('button', { name: 'Quitar foto' }).click()
  await vendedor.getByRole('button', { name: 'Subir foto' }).waitFor()
  await vendedor.close()
  await comprador.close()
  console.log('OK', width)
}

async function main() {
  const browser = await chromium.launch({ executablePath: process.env.CHROMIUM })
  try {
    for (const width of [390, 1280]) await probar(browser, width)
  } finally {
    await browser.close()
  }
}
main().catch(error => { console.error(error); process.exitCode = 1 })
