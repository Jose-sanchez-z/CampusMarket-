import test from 'node:test'
import assert from 'node:assert/strict'
import {
  puedeVerBotonInteres, puedeVerLista, resolverErrorInteres,
  resolverErrorVenta, textoConfirmacion,
} from '../src/utils/intereses.js'

// Mismo formato que ApiError (services/api.js): status + datos { codigo, mensaje }
const err = (status, codigo, mensaje) => ({ status, datos: { codigo, mensaje } })

test('botón de interés: oculto para el dueño o si no está DISPONIBLE (CA-12-02)', () => {
  assert.equal(puedeVerBotonInteres({ esPropietario: false, estado: 'DISPONIBLE' }), true)
  assert.equal(puedeVerBotonInteres({ esPropietario: true, estado: 'DISPONIBLE' }), false)
  assert.equal(puedeVerBotonInteres({ esPropietario: false, estado: 'VENDIDO' }), false)
  assert.equal(puedeVerBotonInteres({ esPropietario: false, estado: 'INACTIVO' }), false)
})

test('lista: solo el dueño con el producto DISPONIBLE', () => {
  assert.equal(puedeVerLista({ esPropietario: true, estado: 'DISPONIBLE' }), true)
  assert.equal(puedeVerLista({ esPropietario: false, estado: 'DISPONIBLE' }), false)
  assert.equal(puedeVerLista({ esPropietario: true, estado: 'VENDIDO' }), false)
})

test('interés duplicado se trata como ya registrado (CA-12-01)', () => {
  const r = resolverErrorInteres(err(409, 'INTERES_DUPLICADO'))
  assert.equal(r.registrado, true)
  assert.equal(r.aviso, '')
})

test('403 y 409 NO_DISPONIBLE avisan y refrescan el detalle', () => {
  for (const e of [err(403, 'VENDEDOR_NO_PUEDE_INTERESARSE'), err(409, 'PRODUCTO_NO_DISPONIBLE')]) {
    const r = resolverErrorInteres(e)
    assert.ok(r.aviso)
    assert.equal(r.refrescar, true)
  }
})

test('interés: error de red o desconocido deja el aviso en el botón', () => {
  const r = resolverErrorInteres({ status: 0, message: 'No fue posible conectar con el servidor.', datos: null })
  assert.equal(r.refrescar, false)
  assert.match(r.aviso, /conectar/)
})

test('venta: PRODUCTO_YA_VENDIDO comunica y refresca (CA-13-02)', () => {
  const r = resolverErrorVenta(err(409, 'PRODUCTO_YA_VENDIDO', 'El producto ya fue vendido'))
  assert.equal(r.vendido, true)
  assert.equal(r.aviso, 'El producto ya fue vendido')
  assert.equal(r.refrescar, true)
})

test('venta: NO_DISPONIBLE refresca; SIN_INTERES e INVALIDO se quedan en el diálogo', () => {
  assert.equal(resolverErrorVenta(err(409, 'PRODUCTO_NO_DISPONIBLE')).refrescar, true)
  const a = resolverErrorVenta(err(422, 'COMPRADOR_SIN_INTERES'))
  const b = resolverErrorVenta(err(422, 'COMPRADOR_INVALIDO', 'El comprador es obligatorio'))
  assert.equal(a.refrescar, false)
  assert.match(a.aviso, /interés/)
  assert.equal(b.aviso, 'El comprador es obligatorio')
})

test('venta: 404 avisa y refresca', () => {
  assert.equal(resolverErrorVenta({ status: 404, datos: { mensaje: 'Producto no encontrado' } }).refrescar, true)
})

test('texto de confirmación pedido por la tarea', () => {
  assert.equal(
    textoConfirmacion('camilo'),
    '¿Confirmas que le vendiste este producto a camilo? Esta acción no se puede deshacer.'
  )
})
