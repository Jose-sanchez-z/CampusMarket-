import test from 'node:test'
import assert from 'node:assert/strict'
import {
  estadoFormulario, etiquetaEstrellas, contadorComentario,
  validarCalificacion, resolverErrorCalificacion, LIMITE_COMENTARIO, calificacionPrevia,
} from '../src/utils/calificacion.js'

const err = (status, codigo, mensaje, campos) => ({ status, datos: { codigo, mensaje, ...(campos ? { campos } : {}) } })

test('visibilidad: solo VENDIDO con miVenta y sin calificar muestra el formulario (CA-14-01)', () => {
  assert.equal(estadoFormulario({ miVenta: { id: 4, yaCalifique: false }, estado: 'VENDIDO' }), 'formulario')
  assert.equal(estadoFormulario({ miVenta: { id: 4, yaCalifique: true }, estado: 'VENDIDO' }), 'yaCalifico')
  assert.equal(estadoFormulario({ miVenta: null, estado: 'VENDIDO' }), 'oculto')
  assert.equal(estadoFormulario({ miVenta: { id: 4, yaCalifique: false }, estado: 'DISPONIBLE' }), 'oculto')
})

test('S4-T04: usa miVenta.calificada, el campo que envía el backend (contrato del detalle)', () => {
  const venta = { id: 1, fecha: '2026-12-12T22:28:45Z', calificada: true, estrellas: 5, comentario: 'Excelente' }
  assert.equal(estadoFormulario({ miVenta: venta, estado: 'VENDIDO' }), 'yaCalifico')
  assert.equal(estadoFormulario({ miVenta: { ...venta, calificada: false, estrellas: null, comentario: null }, estado: 'VENDIDO' }), 'formulario')
})

test('S4-T04: calificación previa para mostrar lo que ya dejó el comprador', () => {
  assert.deepEqual(calificacionPrevia({ calificada: true, estrellas: 4, comentario: '  Bien  ' }), { estrellas: 4, comentario: 'Bien' })
  assert.deepEqual(calificacionPrevia({ calificada: true, estrellas: 5, comentario: null }), { estrellas: 5, comentario: '' })
  assert.equal(calificacionPrevia({ calificada: false, estrellas: null }), null)
  assert.equal(calificacionPrevia(null), null)
})

test('etiquetas de las estrellas y contador', () => {
  assert.equal(etiquetaEstrellas(1), '1 de 5 estrellas')
  assert.equal(etiquetaEstrellas(5), '5 de 5 estrellas')
  assert.equal(contadorComentario('hola'), `4/${LIMITE_COMENTARIO}`)
  assert.equal(contadorComentario(undefined), `0/${LIMITE_COMENTARIO}`)
})

test('validación: elegir estrellas es obligatorio y el comentario tiene límite', () => {
  assert.equal(validarCalificacion({ estrellas: 0, comentario: '' }).errores.estrellas, 'Elige de 1 a 5')
  assert.equal(validarCalificacion({ estrellas: 6, comentario: '' }).ok, false)
  assert.equal(validarCalificacion({ estrellas: 5, comentario: '' }).ok, true)
  assert.equal(validarCalificacion({ estrellas: 5, comentario: 'a'.repeat(500) }).ok, true)
  assert.ok(validarCalificacion({ estrellas: 5, comentario: 'a'.repeat(501) }).errores.comentario)
})

test('409 ya calificada (código del contrato y del backend actual) (CA-14-01)', () => {
  for (const c of ['VENTA_YA_CALIFICADA', 'CALIFICACION_DUPLICADA']) {
    const r = resolverErrorCalificacion(err(409, c, 'Ya calificaste esta compra.'))
    assert.equal(r.yaCalificada, true)
    assert.equal(r.refrescar, true)
  }
})

test('403: quien no participó no puede calificar y se bloquea el envío (CA-14-02)', () => {
  for (const c of ['NO_PARTICIPA_EN_VENTA', 'SOLO_COMPRADOR_PUEDE_CALIFICAR', 'ACCESO_DENEGADO']) {
    const r = resolverErrorCalificacion(err(403, c, 'No participas en esta venta.'))
    assert.equal(r.bloquear, true)
    assert.equal(r.mensaje, 'No participas en esta venta.')
  }
})

test('422: errores junto a cada campo (contrato y backend actual)', () => {
  const a = resolverErrorCalificacion(err(422, 'CALIFICACION_INVALIDA', 'x', { estrellas: 'Elige de 1 a 5' }))
  assert.equal(a.campos.estrellas, 'Elige de 1 a 5')
  assert.equal(a.mensaje, '')
  const b = resolverErrorCalificacion(err(422, 'ESTRELLAS_INVALIDAS', 'La calificación debe ser un entero entre 1 y 5'))
  assert.match(b.campos.estrellas, /entre 1 y 5/)
  const c = resolverErrorCalificacion(err(422, 'COMENTARIO_MUY_LARGO', 'El comentario no puede superar 500 caracteres'))
  assert.match(c.campos.comentario, /500/)
})

test('404, 401 y error de red', () => {
  assert.equal(resolverErrorCalificacion({ status: 404, datos: {} }).refrescar, true)
  assert.match(resolverErrorCalificacion({ status: 401, datos: {} }).mensaje, /sesión/)
  const r = resolverErrorCalificacion({ status: 0, message: 'No fue posible conectar con el servidor.', datos: null })
  assert.match(r.mensaje, /conectar/)
})
