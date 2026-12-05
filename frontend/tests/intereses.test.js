import test from 'node:test'
import assert from 'node:assert/strict'
import {
  puedeVerBotonInteres, puedeVerLista, resolverErrorInteres,
  resolverErrorVenta, textoConfirmacion, etiquetaContacto
} from '../src/utils/intereses.js'

test('botón de interés: oculto para el dueño o si no está DISPONIBLE (CA-12-02)', () => {
  assert.equal(puedeVerBotonInteres({ esPropietario: false, estado: 'DISPONIBLE' }), true)
  assert.equal(puedeVerBotonInteres({ esPropietario: true, estado: 'DISPONIBLE' }), false)
  assert.equal(puedeVerBotonInteres({ esPropietario: false, estado: 'VENDIDO' }), false)
  assert.equal(puedeVerBotonInteres({ esPropietario: false, estado: 'INACTIVO' }), false)
})

test('lista: solo dueño con producto DISPONIBLE', () => {
  assert.equal(puedeVerLista({ esPropietario: true, estado: 'DISPONIBLE' }), true)
  assert.equal(puedeVerLista({ esPropietario: false, estado: 'DISPONIBLE' }), false)
  assert.equal(puedeVerLista({ esPropietario: true, estado: 'VENDIDO' }), false)
})

test('interés duplicado se trata como ya registrado (CA-12-01)', () => {
  const r = resolverErrorInteres({ status: 409, codigo: 'INTERES_DUPLICADO' })
  assert.equal(r.registrado, true)
  assert.equal(r.aviso, '')
})

test('403 y 409 NO_DISPONIBLE avisan y refrescan', () => {
  const a = resolverErrorInteres({ status: 403, codigo: 'VENDEDOR_NO_PUEDE_INTERESARSE' })
  const b = resolverErrorInteres({ status: 409, codigo: 'PRODUCTO_NO_DISPONIBLE' })
  for (const r of [a, b]) { assert.ok(r.aviso); assert.equal(r.refrescar, true) }
})

test('venta: PRODUCTO_YA_VENDIDO comunica y refresca (CA-13-02)', () => {
  const r = resolverErrorVenta({ status: 409, codigo: 'PRODUCTO_YA_VENDIDO' })
  assert.match(r.aviso, /vendido/i)
  assert.equal(r.refrescar, true)
})

test('venta: 422 COMPRADOR_SIN_INTERES y 404', () => {
  assert.match(resolverErrorVenta({ status: 422, codigo: 'COMPRADOR_SIN_INTERES' }).aviso, /interés/)
  assert.equal(resolverErrorVenta({ status: 404 }).refrescar, true)
})

test('usa el mensaje del backend cuando llega', () => {
  assert.equal(resolverErrorVenta({ status: 409, codigo: 'PRODUCTO_YA_VENDIDO', message: 'X' }).aviso, 'X')
})

test('texto de confirmación y contactos', () => {
  assert.equal(
    textoConfirmacion('camilo'),
    '¿Confirmas que le vendiste este producto a camilo? Esta acción no se puede deshacer.'
  )
  assert.equal(etiquetaContacto({ tipo: 'WHATSAPP', valor: '573001234567' }), 'WhatsApp: 573001234567')
})

test('venta: 409 NO_DISPONIBLE refresca y 422 COMPRADOR_INVALIDO muestra el mensaje', () => {
  assert.equal(resolverErrorVenta({ status: 409, codigo: 'PRODUCTO_NO_DISPONIBLE' }).refrescar, true)
  const r = resolverErrorVenta({ status: 422, codigo: 'COMPRADOR_INVALIDO', message: 'El comprador es obligatorio' })
  assert.equal(r.aviso, 'El comprador es obligatorio')
})
