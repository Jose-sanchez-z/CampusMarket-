import test from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { baseApi } from '../src/services/api.js'

test('Render directo y proxy de Vercel llegan a la misma ruta de Spring', () => {
  const render = 'https://campusmarket-orn0.onrender.com'
  const { rewrites } = JSON.parse(readFileSync(new URL('../vercel.json', import.meta.url)))
  assert.equal(rewrites[0].source, '/api/:path*')
  for (const ruta of ['/auth/yo', '/auth/registro', '/productos', '/imagenes/foto.jpg']) {
    assert.equal(baseApi(render + '/api/') + ruta, render + ruta)
    assert.equal(baseApi(render) + ruta, render + ruta)
    assert.equal(baseApi('/api/') + ruta, '/api' + ruta)
    assert.equal(rewrites[0].destination.replace(':path*', ruta.slice(1)), render + ruta)
  }
  assert.equal(baseApi(undefined, true), '/api')
  assert.equal(baseApi(), 'http://localhost:8080')
})
