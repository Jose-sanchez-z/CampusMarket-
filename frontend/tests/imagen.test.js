// Pruebas de S2-T08: validación de imagen y titularidad en la interfaz.
// Ejecutar con: npm test
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { validarImagen, MAX_IMAGEN_BYTES, TIPOS_IMAGEN } from '../src/utils/imagen.js'
import { esPropietario } from '../src/utils/productos.js'

test('acepta JPEG, PNG y WEBP dentro del límite', () => {
  for (const type of TIPOS_IMAGEN) {
    assert.equal(validarImagen({ size: 1024, type }), '')
  }
  assert.equal(validarImagen({ size: MAX_IMAGEN_BYTES, type: 'image/png' }), '')
})

test('rechaza una imagen que pasa el tamaño máximo', () => {
  assert.match(validarImagen({ size: MAX_IMAGEN_BYTES + 1, type: 'image/jpeg' }), /5 MB/)
})

test('rechaza tipos no permitidos y archivos vacíos', () => {
  assert.match(validarImagen({ size: 1024, type: 'application/pdf' }), /JPG, PNG o WEBP/)
  assert.match(validarImagen({ size: 1024, type: 'image/gif' }), /JPG, PNG o WEBP/)
  assert.match(validarImagen({ size: 0, type: 'image/png' }), /JPG, PNG o WEBP/)
})

test('sin archivo pide seleccionar una imagen', () => {
  assert.notEqual(validarImagen(null), '')
  assert.notEqual(validarImagen(undefined), '')
})

test('esPropietario compara el vendedor del producto con el usuario en sesión', () => {
  assert.equal(esPropietario({ vendedorId: 7 }, { id: 7 }), true)
  assert.equal(esPropietario({ vendedorId: '7' }, { id: 7 }), true)
  assert.equal(esPropietario({ vendedorId: 8 }, { id: 7 }), false)
})

test('esPropietario es falso si falta el producto, el usuario o algún id', () => {
  assert.equal(esPropietario(null, { id: 7 }), false)
  assert.equal(esPropietario({ vendedorId: 7 }, null), false)
  assert.equal(esPropietario({}, { id: 7 }), false)
  assert.equal(esPropietario({ vendedorId: 7 }, {}), false)
})
