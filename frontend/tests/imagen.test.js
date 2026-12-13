// Pruebas de S2-T08: validación de imagen y titularidad en la interfaz.
// Ejecutar con: npm test
import { test } from 'node:test'
import assert from 'node:assert/strict'
import {
  urlImagenAbsoluta,
  validarImagen,
  MAX_BYTES_IMAGEN,
  MAX_IMAGENES_POR_PRODUCTO,
  TIPOS_IMAGEN_PERMITIDOS,
} from '../src/utils/imagen.js'
import { esPropietario } from '../src/utils/productos.js'

test('las constantes coinciden con el contrato cerrado (5 imágenes, 5 MB, JPEG/PNG/WEBP)', () => {
  assert.equal(MAX_IMAGENES_POR_PRODUCTO, 5)
  assert.equal(MAX_BYTES_IMAGEN, 5242880)
  assert.deepEqual(TIPOS_IMAGEN_PERMITIDOS, ['image/jpeg', 'image/png', 'image/webp'])
})

test('acepta JPEG, PNG y WEBP dentro del límite', () => {
  for (const type of TIPOS_IMAGEN_PERMITIDOS) {
    assert.equal(validarImagen({ size: 1024, type }), '')
  }
  assert.equal(validarImagen({ size: MAX_BYTES_IMAGEN, type: 'image/png' }), '')
})

test('rechaza una imagen que pasa el tamaño máximo', () => {
  assert.match(validarImagen({ size: MAX_BYTES_IMAGEN + 1, type: 'image/jpeg' }), /5 MB/)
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

test('completa rutas locales con el proxy o con el origen del backend', () => {
  assert.equal(urlImagenAbsoluta('/imagenes/demo-01.png', '/api'), '/api/imagenes/demo-01.png')
  assert.equal(urlImagenAbsoluta('imagenes/a.jpg', 'https://api.example'), 'https://api.example/imagenes/a.jpg')
  assert.equal(urlImagenAbsoluta(null), null)
  assert.equal(urlImagenAbsoluta(''), null)
})

test('conserva URLs externas y las vistas previas del navegador', () => {
  for (const ruta of ['https://res.cloudinary.com/demo/image/upload/v1/campusmarket/a.png',
    'http://localhost/foto.jpg', 'data:image/png;base64,YQ==', 'blob:https://app.example/id']) {
    assert.equal(urlImagenAbsoluta(ruta, '/api'), ruta)
  }
})
