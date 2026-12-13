// Pruebas de las reglas del panel de descuentos (S3-T04, HU-11).
// Deben coincidir con ProductoService del backend (S3-T11). Ejecutar con: npm test
import { test } from 'node:test'
import assert from 'node:assert/strict'
import {
  PORCENTAJE_MIN,
  PORCENTAJE_MAX,
  leerPorcentaje,
  porcentajeEnRango,
  avisoPorcentaje,
  calcularPrecioFinal,
  formatearCOP,
  tieneDescuento,
  mensajeErrorDescuento
} from '../src/utils/descuentos.js'

test('el rango es el mismo que valida el backend (1 a 99)', () => {
  assert.equal(PORCENTAJE_MIN, 1)
  assert.equal(PORCENTAJE_MAX, 99)
  assert.equal(porcentajeEnRango(1), true)
  assert.equal(porcentajeEnRango(99), true)
  assert.equal(porcentajeEnRango(0), false)
  assert.equal(porcentajeEnRango(100), false)
  assert.equal(porcentajeEnRango(110), false)
  assert.equal(porcentajeEnRango(-5), false)
})

test('CA-11-01: con 20 % el precio final es 80 % del base y el base no cambia', () => {
  const producto = { precio: 340000 }
  assert.equal(calcularPrecioFinal(producto.precio, 20), 272000)
  assert.equal(producto.precio, 340000)
  assert.equal(calcularPrecioFinal(65000, 20), 52000)
})

test('el precio final redondea a 2 decimales hacia arriba en .5 (HALF_UP, como el backend)', () => {
  // 999,99 x 0,67 = 669,9933 -> 669,99
  assert.equal(calcularPrecioFinal(999.99, 33), 669.99)
  // 0,05 x 0,5 = 0,025 -> 0,03
  assert.equal(calcularPrecioFinal(0.05, 50), 0.03)
})

test('sin porcentaje válido la vista previa muestra el precio base', () => {
  assert.equal(calcularPrecioFinal(85000, null), 85000)
  assert.equal(calcularPrecioFinal(85000, 110), 85000)
  assert.equal(calcularPrecioFinal('85000.00', 0), 85000)
})

test('leerPorcentaje: solo enteros; 110 se lee para que el backend responda 422', () => {
  assert.equal(leerPorcentaje('20'), 20)
  assert.equal(leerPorcentaje(' 20 % '), 20)
  assert.equal(leerPorcentaje('110'), 110)
  assert.equal(leerPorcentaje('12.5'), null)
  assert.equal(leerPorcentaje('abc'), null)
  assert.equal(leerPorcentaje(''), null)
})

test('avisoPorcentaje explica el problema sin bloquear el envío del 110', () => {
  assert.equal(avisoPorcentaje('20'), '')
  assert.match(avisoPorcentaje('110'), /entre 1 % y 99 %/)
  assert.match(avisoPorcentaje('12.5'), /entero/)
  assert.match(avisoPorcentaje(''), /Escribe/)
})

test('formatearCOP usa puntos de miles y decimales solo si hacen falta', () => {
  assert.equal(formatearCOP(272000), '$272.000 COP')
  assert.equal(formatearCOP('85000.00'), '$85.000 COP')
  assert.equal(formatearCOP(669.99), '$669,99 COP')
})

test('tieneDescuento usa descuentoPorcentaje de ProductoResponse', () => {
  assert.equal(tieneDescuento({ descuentoPorcentaje: 20 }), true)
  assert.equal(tieneDescuento({ descuentoPorcentaje: null }), false)
  assert.equal(tieneDescuento(null), false)
})

test('CA-11-02: el 422 del backend se muestra con su mensaje', () => {
  const e422 = {
    status: 422,
    datos: { codigo: 'PORCENTAJE_INVALIDO', mensaje: 'El porcentaje de descuento debe ser un entero entre 1 y 99' }
  }
  assert.equal(mensajeErrorDescuento(e422), 'El porcentaje de descuento debe ser un entero entre 1 y 99')
  assert.match(mensajeErrorDescuento({ status: 422, datos: null }), /entre 1 y 99/)
})

test('otros errores del contrato: 409 vendido, 404 ajeno, 404 sin descuento, sin conexión', () => {
  assert.equal(
    mensajeErrorDescuento({ status: 409, datos: { codigo: 'PRODUCTO_YA_VENDIDO', mensaje: 'No se puede modificar el descuento de un producto vendido' } }),
    'No se puede modificar el descuento de un producto vendido'
  )
  assert.match(mensajeErrorDescuento({ status: 404, datos: { codigo: 'RECURSO_NO_ENCONTRADO', mensaje: 'Producto no encontrado' } }), /tuyas/)
  assert.equal(
    mensajeErrorDescuento({ status: 404, datos: { codigo: 'DESCUENTO_NO_ENCONTRADO', mensaje: 'El producto no tiene un descuento activo' } }),
    'El producto no tiene un descuento activo'
  )
  assert.match(mensajeErrorDescuento({ status: 404, datos: { codigo: 'DESCUENTO_NO_ENCONTRADO' } }), /descuento activo/)
  assert.equal(mensajeErrorDescuento({ status: 401, datos: { mensaje: 'No autenticado' } }), 'No autenticado')
  assert.equal(mensajeErrorDescuento({ status: 403, datos: { mensaje: 'No tienes permisos para esta acción' } }), 'No tienes permisos para esta acción')
  assert.match(mensajeErrorDescuento({ status: 0, datos: null }), /conectar/)
})
