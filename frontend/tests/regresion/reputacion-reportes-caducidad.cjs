// Base local desechable V10 con semillas S1 a S4 recién cargadas. Cada ancho usa datos distintos.
const assert = require('node:assert/strict')
const { chromium } = require('playwright')
const web = process.env.WEB_URL || 'http://localhost:5173'

async function ancho(page) {
  assert.ok(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth),
    'Desbordamiento en ' + page.url())
}

async function sesion(browser, width, usuario) {
  const page = await browser.newPage({ viewport: { width, height: 900 }, reducedMotion: 'reduce' })
  await page.goto(web + '/login', { waitUntil: 'domcontentloaded' })
  await page.fill('#login-correo', usuario + '@gmail.com')
  await page.fill('#login-password', usuario === 'admin' ? 'Admin123*' : 'Campus123*')
  await page.locator('form button[type=submit]').click()
  await page.waitForURL('**/catalogo')
  return page
}

async function probar(browser, width, titulo, vencida) {
  const alumno = await sesion(browser, width, 'activa2')
  const ficha = alumno.locator('article').filter({ hasText: titulo })
  const etiqueta = /Calificación 5,0 de 5, 1 opinión/
  await ficha.getByRole('img', { name: etiqueta }).waitFor()
  await ancho(alumno)
  await ficha.getByRole('heading').click()
  await alumno.getByRole('article', { name: 'Datos del vendedor' }).getByRole('img', { name: etiqueta }).waitFor()
  await ancho(alumno)
  const boton = alumno.getByRole('button', { name: 'Reportar publicación' })
  await boton.press('Enter')
  const dialogo = alumno.getByRole('dialog')
  await dialogo.waitFor()
  await alumno.keyboard.press('Escape')
  await dialogo.waitFor({ state: 'hidden' })
  await boton.click()
  await dialogo.getByLabel('Otro').check()
  const texto = 'Revisar <b>anuncio</b> ' + width
  await dialogo.getByLabel(/Descripción/).fill(texto)
  await ancho(alumno)
  await dialogo.getByRole('button', { name: 'Enviar reporte' }).click()
  await alumno.getByText('Gracias, revisaremos esta publicación').waitFor()
  await alumno.close()

  const admin = await sesion(browser, width, 'admin')
  const menu = admin.getByRole('button', { name: 'Menú', exact: true })
  await admin.getByRole('button', { name: 'Cuenta', exact: true }).waitFor()
  if (await menu.isVisible()) await menu.click()
  const enlace = admin.getByRole('link', { name: /Reportes/ })
  await enlace.locator('.pendientes').waitFor()
  await enlace.press('Enter')
  const reporte = admin.locator('article').filter({ hasText: texto })
  await reporte.getByRole('link', { name: titulo }).waitFor()
  await reporte.getByLabel(/Nota interna/).fill('Revisado')
  await ancho(admin)
  await reporte.getByRole('button', { name: 'Marcar como atendido' }).click()
  await admin.getByText('Reporte atendido', { exact: true }).waitFor()
  await admin.getByRole('combobox', { name: 'Estado' }).selectOption('ATENDIDO')
  await reporte.getByText(/Revisado/).waitFor()
  await admin.close()

  const vendedor = await sesion(browser, width, 'activa1')
  await vendedor.goto(web + '/panel-vendedor', { waitUntil: 'domcontentloaded' })
  await vendedor.getByRole('img', { name: etiqueta }).waitFor()
  const fila = vendedor.locator('li').filter({ hasText: vencida })
  await fila.getByText('Caducada', { exact: true }).waitFor()
  await ancho(vendedor)
  await fila.getByRole('button', { name: 'Renovar publicación' }).click()
  await fila.getByText(/Vence en 60 días/).waitFor()
  await ancho(vendedor)
  await vendedor.close()
  console.log('OK · reputación, reporte, atención y renovación', width)
}

async function main() {
  const browser = await chromium.launch({ executablePath: process.env.CHROMIUM })
  try {
    await probar(browser, 390, 'Cálculo de Stewart', 'Atlas de botánica')
    await probar(browser, 1280, 'Calculadora Científica', 'Manual de álgebra')
  } finally { await browser.close() }
}
main().catch(e => { console.error(e); process.exitCode = 1 })
