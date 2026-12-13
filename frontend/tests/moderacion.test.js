// Pruebas de moderación y control de acceso ADMIN (HU-15 / S4-T06). Ejecutar con: npm test
import { test } from 'node:test'
import assert from 'node:assert/strict'
import {
  MAX_MOTIVO_MODERACION,
  puedeReactivarModerado,
  validarMotivoModeracion,
  obtenerMensajeErrorModeracion,
  resolverAccesoRuta,
} from '../src/utils/moderacion.js'

test('S4-T06: ADMIN accede y permanece en /admin/productos sin redirigir a /catalogo', () => {
  const metaAdmin = { publica: false, rolRequerido: 'ADMIN' }
  assert.equal(
    resolverAccesoRuta(metaAdmin, '/admin/productos', { estaAutenticado: true, rol: 'ADMIN' }),
    null
  )
  assert.equal(
    resolverAccesoRuta(metaAdmin, '/admin/productos', { estaAutenticado: true, rol: ' admin ' }),
    null
  )
})

test('CA-15-02: ESTUDIANTE en /admin/productos es redirigido a /catalogo; sin sesión va a /login con redirect', () => {
  const metaAdmin = { publica: false, rolRequerido: 'ADMIN' }
  assert.deepEqual(
    resolverAccesoRuta(metaAdmin, '/admin/productos', { estaAutenticado: true, rol: 'ESTUDIANTE' }),
    { name: 'catalogo' }
  )
  assert.deepEqual(
    resolverAccesoRuta(metaAdmin, '/admin/productos', { estaAutenticado: false, rol: '' }),
    { name: 'login', query: { redirect: '/admin/productos' } }
  )
  assert.deepEqual(
    resolverAccesoRuta({ publica: true, soloInvitado: true }, '/login', { estaAutenticado: true, rol: 'ADMIN' }),
    { name: 'inicio' }
  )
})

test('puedeReactivarModerado solo habilita reactivar si estado es INACTIVO y moderado es true', () => {
  assert.equal(puedeReactivarModerado({ estado: 'INACTIVO', moderado: true }), true)
  assert.equal(puedeReactivarModerado({ estado: 'INACTIVO', moderado: false }), false)
  assert.equal(puedeReactivarModerado({ estado: 'DISPONIBLE', moderado: false }), false)
  assert.equal(puedeReactivarModerado({ estado: 'VENDIDO', moderado: true }), false)
})

test('validarMotivoModeracion respeta el límite de 300 caracteres', () => {
  assert.equal(MAX_MOTIVO_MODERACION, 300)
  assert.equal(validarMotivoModeracion(''), '')
  assert.equal(validarMotivoModeracion('a'.repeat(300)), '')
  assert.match(validarMotivoModeracion('a'.repeat(301)), /300/)
})

test('obtenerMensajeErrorModeracion maneja 401/403 del interceptor y códigos 409/422 del contrato', () => {
  assert.equal(obtenerMensajeErrorModeracion({ status: 401, datos: { mensaje: 'No autenticado' } }), 'No autenticado')
  assert.equal(
    obtenerMensajeErrorModeracion({ status: 403, datos: { mensaje: 'No tienes permisos para esta acción' } }),
    'No tienes permisos para esta acción'
  )
  assert.equal(
    obtenerMensajeErrorModeracion({
      status: 409,
      datos: { codigo: 'PRODUCTO_NO_MODERADO', mensaje: 'La publicación no fue desactivada por moderación' },
    }),
    'La publicación no fue desactivada por moderación'
  )
  assert.equal(
    obtenerMensajeErrorModeracion({
      status: 409,
      datos: { codigo: 'PRODUCTO_MODERADO', mensaje: 'Esta publicación fue desactivada por un administrador.' },
    }),
    'Esta publicación fue desactivada por un administrador.'
  )
  assert.equal(
    obtenerMensajeErrorModeracion({
      status: 422,
      datos: { codigo: 'ESTADO_INVALIDO', mensaje: 'Usa INACTIVO o DISPONIBLE' },
    }),
    'Usa INACTIVO o DISPONIBLE'
  )
  assert.equal(
    obtenerMensajeErrorModeracion({
      status: 422,
      datos: { codigo: 'MOTIVO_INVALIDO', mensaje: 'El motivo admite hasta 300 caracteres' },
    }),
    'El motivo admite hasta 300 caracteres'
  )
  assert.match(obtenerMensajeErrorModeracion({ status: 0, message: '' }), /conectar/)
})
