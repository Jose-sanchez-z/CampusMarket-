// Pruebas de los mensajes de error unificados (S4-T03, HU-01/HU-04).
// Ejecutar con: npm test
import { test } from 'node:test'
import assert from 'node:assert/strict'
import {
  MENSAJES,
  tipoError,
  mensajeErrorApi,
  tituloErrorApi,
  erroresDeCampo,
  bytesUtf8
} from '../src/utils/erroresAuth.js'
import { validarLogin, validarPassword, PASSWORD_MAX } from '../src/utils/validaciones.js'

// Errores con la misma forma que ApiError (services/api.js) y ErrorApi del backend.
const error = (status, datos = null) => ({ status, datos })

test('sin conexión y tiempo agotado (status 0) dan el mismo mensaje', () => {
  assert.equal(mensajeErrorApi(error(0, { codigo: 'SIN_CONEXION' })), MENSAJES.sinConexion)
  assert.equal(mensajeErrorApi(error(0, { codigo: 'TIEMPO_AGOTADO' })), MENSAJES.sinConexion)
  assert.equal(mensajeErrorApi(undefined), MENSAJES.sinConexion)
  assert.equal(tituloErrorApi(error(0)), 'Sin conexión')
})

test('429 y DEMASIADOS_INTENTOS se explican igual en todas las pantallas', () => {
  assert.equal(tipoError(error(429)), 'demasiados')
  assert.equal(
    mensajeErrorApi(error(429, { codigo: 'DEMASIADOS_INTENTOS', mensaje: 'Demasiados intentos. Intenta de nuevo más tarde' })),
    MENSAJES.demasiados
  )
})

test('5xx no se presenta como falta de conexión', () => {
  assert.equal(mensajeErrorApi(error(500, { codigo: 'ERROR_INTERNO' })), MENSAJES.servidor)
  assert.equal(mensajeErrorApi(error(503)), MENSAJES.servidor)
  assert.notEqual(MENSAJES.servidor, MENSAJES.sinConexion)
})

test('ningún mensaje muestra códigos HTTP (revisión UX "Cero HTTP")', () => {
  for (const status of [0, 400, 401, 403, 404, 409, 418, 422, 429, 500, 502]) {
    const texto = mensajeErrorApi(error(status)) + ' ' + tituloErrorApi(error(status))
    assert.doesNotMatch(texto, /HTTP|\b[45]\d\d\b|código \d/i, `status ${status}: ${texto}`)
  }
})

test('cada pantalla puede dar su texto por estado o por codigo del backend', () => {
  const propios = { 401: 'Correo o contraseña incorrectos.', CUENTA_PENDIENTE: 'Verifica tu cuenta.' }
  assert.equal(mensajeErrorApi(error(401, { codigo: 'CREDENCIALES_INVALIDAS' }), propios), propios[401])
  assert.equal(mensajeErrorApi(error(403, { codigo: 'CUENTA_PENDIENTE' }), propios), propios.CUENTA_PENDIENTE)
})

test('errores por campo: lee `campos` del backend y traduce los mensajes en inglés', () => {
  // Respuesta real de POST /auth/registro con campos vacíos
  const datos = {
    codigo: 'VALIDACION_INVALIDA',
    mensaje: 'Datos inválidos',
    campos: { nombre: 'must not be blank', password: 'size must be between 8 and 72', correo: 'must not be blank' }
  }
  const mapa = {
    nombre: { campo: 'nombre', mensaje: 'Escribe tu nombre completo.' },
    correo: { campo: 'correo', mensaje: 'Escribe tu correo electrónico.' }
  }
  assert.deepEqual(erroresDeCampo(datos, mapa), {
    nombre: 'Escribe tu nombre completo.',
    correo: 'Escribe tu correo electrónico.'
  })
  // Recuperación: el backend llama al campo "nuevaContrasena"; la pantalla, "password"
  const recuperacion = { campos: { nuevaContrasena: 'must not be blank' } }
  assert.deepEqual(erroresDeCampo(recuperacion, { nuevaContrasena: { campo: 'password', mensaje: 'x' } }), { password: 'x' })
  assert.deepEqual(erroresDeCampo(null, mapa), {})
  assert.deepEqual(erroresDeCampo({ campos: {} }, mapa), {})
})

test('bytesUtf8: la ñ y las tildes ocupan 2 bytes', () => {
  assert.equal(bytesUtf8('abc'), 3)
  assert.equal(bytesUtf8('ñ'), 2)
  assert.equal(bytesUtf8('Contraseña'), 11)
})

test('contraseña larga: 72 letras sin tildes pasan, 72 con ñ no (BCrypt cuenta bytes)', () => {
  const sinTildes = 'Aa1*' + 'b'.repeat(PASSWORD_MAX - 4)
  assert.equal(sinTildes.length, 72)
  assert.equal(validarPassword(sinTildes), '')
  // 43 caracteres pero 83 bytes: el backend respondía "password cannot be more than 72 bytes"
  const conEnes = 'Ñ'.repeat(40) + 'a1*'
  assert.ok(conEnes.length < PASSWORD_MAX)
  assert.match(validarPassword(conEnes), /tildes y la ñ cuentan doble/)
  assert.match(validarPassword('Aa1*' + 'b'.repeat(PASSWORD_MAX)), /no puede superar 72/)
})

test('login: espacios y campos vacíos', () => {
  assert.deepEqual(validarLogin({ correo: '  ACTIVA1@gmail.com  ', password: 'Campus123*' }), { correo: '', password: '' })
  assert.equal(validarLogin({ correo: '', password: 'x' }).correo, 'Escribe tu correo electrónico.')
  assert.equal(validarLogin({ correo: 'sin-arroba', password: 'x' }).correo, 'El formato del correo no es válido.')
  // Solo espacios = vacía (el backend respondía 400 "must not be blank")
  assert.equal(validarLogin({ correo: 'a@gmail.com', password: '    ' }).password, 'Escribe tu contraseña.')
  // En el login no se exige el dominio ni las reglas del registro (la cuenta admin también entra)
  assert.equal(validarLogin({ correo: 'admin@gmail.com', password: 'corta' }).password, '')
})
