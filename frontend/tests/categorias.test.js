// Pruebas de gestión de categorías ADMIN (HU-06 / CR-06-02). Ejecutar con: npm test
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { MAX_NOMBRE_CATEGORIA, validarNombreCategoria, mensajeErrorCategoria } from '../src/utils/categorias.js'

test('validarNombreCategoria normaliza espacios y respeta el límite de 80 caracteres', () => {
  assert.equal(MAX_NOMBRE_CATEGORIA, 80)
  assert.deepEqual(validarNombreCategoria('  Instrumentos   musicales  '), { limpio: 'Instrumentos musicales' })
  assert.match(validarNombreCategoria('   ').error, /Escribe/)
  assert.match(validarNombreCategoria('x'.repeat(81)).error, /80/)
})

test('mensajeErrorCategoria traduce 401/403, 409 duplicada, 400/422 y 404', () => {
  assert.equal(mensajeErrorCategoria({ status: 401, datos: { mensaje: 'No autenticado' } }), 'No autenticado')
  assert.equal(
    mensajeErrorCategoria({ status: 403, datos: { mensaje: 'No tienes permisos para esta acción' } }),
    'No tienes permisos para esta acción'
  )
  assert.equal(
    mensajeErrorCategoria({ status: 409, datos: { mensaje: 'Ya existe una categoría con ese nombre' } }),
    'Ya existe una categoría con ese nombre'
  )
  assert.equal(
    mensajeErrorCategoria({ status: 400, datos: { campos: { nombre: 'El nombre es obligatorio' } } }),
    'El nombre es obligatorio'
  )
  assert.equal(mensajeErrorCategoria({ status: 404, datos: { mensaje: 'Categoría no encontrada' } }), 'Categoría no encontrada')
  assert.match(mensajeErrorCategoria({ status: 0 }), /conectar/)
})
