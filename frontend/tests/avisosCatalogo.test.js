// S4-T04 · Avisos del catálogo (regresión de S2-T07/S2-T08).
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { avisoCatalogo, sinAviso, AVISOS_CATALOGO } from '../src/utils/avisosCatalogo.js'

test('?publicado=1 muestra la confirmación de publicación', () => {
  assert.deepEqual(avisoCatalogo({ publicado: '1' }), AVISOS_CATALOGO.publicado)
})

test('los avisos de edición, retiro y acceso rechazado se reconocen', () => {
  assert.equal(avisoCatalogo({ aviso: 'editado' }).texto, 'Cambios guardados.')
  assert.equal(avisoCatalogo({ aviso: 'retirado' }).error, false)
  assert.equal(avisoCatalogo({ aviso: 'ajeno' }).error, true)
  assert.equal(avisoCatalogo({ aviso: 'inexistente' }).error, true)
})

test('un aviso desconocido o ausente no muestra nada', () => {
  assert.equal(avisoCatalogo({}), null)
  assert.equal(avisoCatalogo({ aviso: 'toString' }), null)
  assert.equal(avisoCatalogo({ aviso: '<script>' }), null)
  assert.equal(avisoCatalogo({ publicado: '0' }), null)
})

test('sinAviso conserva los filtros y quita solo las claves del aviso', () => {
  assert.deepEqual(sinAviso({ aviso: 'editado', publicado: '1', busqueda: 'libro', pagina: '2' }), { busqueda: 'libro', pagina: '2' })
})
