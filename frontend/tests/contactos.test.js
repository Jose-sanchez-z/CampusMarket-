// Pruebas de las reglas de perfil y contactos (S2-T04, HU-05).
// Deben coincidir con PerfilService del backend (S2-T10). Ejecutar con: npm test
import { test } from 'node:test'
import assert from 'node:assert/strict'
import {
  TIPOS_CONTACTO,
  normalizarValorContacto,
  validarContacto,
  validarNombrePerfil,
  formatearContacto,
  contactosPublicos,
  iniciales,
  dominioCorreo,
  infoTipo
} from '../src/utils/contactos.js'

test('los tipos son los mismos que acepta el backend (ck_contactos_tipo)', () => {
  assert.deepEqual(
    TIPOS_CONTACTO.map((t) => t.id).sort(),
    ['CORREO', 'INSTAGRAM', 'OTRO', 'TELEFONO', 'TELEGRAM', 'WHATSAPP']
  )
})

test('WhatsApp: se quitan +, espacios y guiones antes de enviar', () => {
  assert.equal(normalizarValorContacto('WHATSAPP', '+57 312 456-7890'), '573124567890')
  assert.equal(validarContacto('WHATSAPP', '+57 312 456 7890'), '')
  assert.equal(validarContacto('WHATSAPP', '573124567890'), '')
})

test('WhatsApp: sin indicativo o con letras no es válido', () => {
  assert.notEqual(validarContacto('WHATSAPP', '3124567'), '') // 7 dígitos
  assert.notEqual(validarContacto('WHATSAPP', '123-formato-invalido'), '')
  assert.notEqual(validarContacto('WHATSAPP', '1234567890123456'), '') // 16 dígitos
})

test('Teléfono: 7 a 15 dígitos con + opcional', () => {
  assert.equal(normalizarValorContacto('TELEFONO', '+57 300 123 4567'), '+573001234567')
  assert.equal(validarContacto('TELEFONO', '6012345'), '')
  assert.equal(validarContacto('TELEFONO', '+57 300 123 4567'), '')
  assert.notEqual(validarContacto('TELEFONO', '12345'), '')
})

test('Correo: se pasa a minúsculas y se valida el formato', () => {
  assert.equal(normalizarValorContacto('CORREO', '  Ana@Gmail.COM '), 'ana@gmail.com')
  assert.equal(validarContacto('CORREO', 'ana@gmail.com'), '')
  assert.notEqual(validarContacto('CORREO', 'ana@gmail'), '')
})

test('Instagram y Telegram: usuario con @ opcional', () => {
  assert.equal(validarContacto('INSTAGRAM', '@nicoll_arias'), '')
  assert.equal(validarContacto('INSTAGRAM', 'nicoll.arias'), '')
  assert.notEqual(validarContacto('INSTAGRAM', 'nicoll arias'), '')
  assert.equal(validarContacto('TELEGRAM', '@ana_99'), '')
  assert.notEqual(validarContacto('TELEGRAM', 'ab'), '')
  assert.notEqual(validarContacto('TELEGRAM', 'ana.99'), '')
})

test('Otro: texto libre no vacío y hasta 150 caracteres', () => {
  assert.equal(validarContacto('OTRO', 'Biblioteca central'), '')
  assert.notEqual(validarContacto('OTRO', '   '), '')
  assert.notEqual(validarContacto('OTRO', 'x'.repeat(151)), '')
})

test('tipo desconocido o vacío', () => {
  assert.notEqual(validarContacto('FAX', '123'), '')
  assert.notEqual(validarContacto('WHATSAPP', ''), '')
  assert.equal(infoTipo('FAX').icono, 'link')
})

test('nombre del perfil: obligatorio y hasta 120 caracteres', () => {
  assert.equal(validarNombrePerfil('Nicoll Arias'), '')
  assert.notEqual(validarNombrePerfil('   '), '')
  assert.notEqual(validarNombrePerfil('a'.repeat(121)), '')
})

test('formato de presentación de los contactos', () => {
  assert.equal(formatearContacto('WHATSAPP', '573124567890'), '+57 312 456 7890')
  assert.equal(formatearContacto('TELEFONO', '+573001234567'), '+57 300 123 4567')
  assert.equal(formatearContacto('TELEFONO', '3001234567'), '300 123 4567')
  assert.equal(formatearContacto('INSTAGRAM', 'nicoll_arias'), '@nicoll_arias')
  assert.equal(formatearContacto('CORREO', 'ana@gmail.com'), 'ana@gmail.com')
})

test('CA-05-02: la vista pública solo incluye contactos públicos', () => {
  const lista = [
    { id: 1, tipo: 'WHATSAPP', valor: '573124567890', esPublico: true },
    { id: 2, tipo: 'TELEFONO', valor: '+573001234567', esPublico: false },
    { id: 3, tipo: 'CORREO', valor: 'a@b.co' }
  ]
  assert.deepEqual(contactosPublicos(lista).map((c) => c.id), [1])
  assert.deepEqual(contactosPublicos(null), [])
})

test('iniciales y dominio del correo', () => {
  assert.equal(iniciales('Nicoll Arias'), 'NA')
  assert.equal(iniciales('ana'), 'AN')
  assert.equal(iniciales(''), '?')
  assert.equal(dominioCorreo('narias@gmail.com'), '@gmail.com')
})
