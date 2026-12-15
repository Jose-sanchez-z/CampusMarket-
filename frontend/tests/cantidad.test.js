import test from 'node:test'
import assert from 'node:assert/strict'
import { cantidadValida, textoStock } from '../src/utils/productos.js'
import { estadoFormulario } from '../src/utils/calificacion.js'
import { resolverErrorVenta } from '../src/utils/intereses.js'

test('cantidades enteras dentro del saldo y del rango de publicación', () => {
  for (const valor of [null, '', 0, 1.2, 1000]) assert.equal(cantidadValida(valor), false)
  assert.equal(cantidadValida(999), true)
  assert.equal(cantidadValida(2, 1), false)
  assert.equal(textoStock(1), 'Queda 1 unidad')
  assert.equal(textoStock(3), 'Quedan 3 unidades')
})

test('una compra parcial se puede calificar aunque el producto siga en catálogo', () => {
  const miVenta = { id: 2, cantidad: 3, calificada: false }
  assert.equal(estadoFormulario({ estado: 'DISPONIBLE', miVenta }), 'formulario')
  miVenta.calificada = true
  assert.equal(estadoFormulario({ estado: 'DISPONIBLE', miVenta }), 'yaCalifico')
})

test('los conflictos de una venta parcial refrescan sin marcar vendido', () => {
  for (const codigo of ['CANTIDAD_INSUFICIENTE', 'COMPRADOR_YA_COMPRO']) {
    const error = resolverErrorVenta({ status: 409, datos: { codigo } })
    assert.equal(error.refrescar, true)
    assert.ok(!error.vendido && error.aviso)
  }
})
