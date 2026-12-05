// Pruebas de la vista de detalle y contacto público (S3-T03, HU-10). Ejecutar con: npm test
import { test } from 'node:test'
import assert from 'node:assert/strict'
import {
  contactosPublicosDelProducto,
  contactosParaVista,
  enlaceContacto,
  textoBotonContacto,
  porcentajeDescuento,
  ahorro,
  varianteDetalle,
  haceCuanto,
  mensajeErrorDetalle,
} from '../src/utils/detalleProducto.js'

test('CA-10-01: un WhatsApp público trae botón con enlace a wa.me y el número con formato', () => {
  const producto = { contactosPublicos: [{ tipo: 'WHATSAPP', valor: '573124567890' }] }
  const [c] = contactosParaVista(producto)
  assert.equal(c.enlace, 'https://wa.me/573124567890')
  assert.equal(c.texto, '+57 312 456 7890')
  assert.equal(c.boton, 'Contactar por WhatsApp')
})

test('CA-10-02: si la API no devuelve contactos no se deduce ninguno', () => {
  assert.deepEqual(contactosPublicosDelProducto({}), [])
  assert.deepEqual(contactosPublicosDelProducto({ contactosPublicos: null }), [])
  assert.deepEqual(contactosPublicosDelProducto({ contactosPublicos: [] }), [])
  // Otros campos del producto (por ejemplo, el correo en la descripción) nunca se convierten en contacto
  assert.deepEqual(contactosPublicosDelProducto({ descripcion: 'Escríbeme al 3001234567', vendedorNombre: 'Ana' }), [])
  assert.deepEqual(contactosPublicosDelProducto(null), [])
})

test('CA-10-02: un contacto marcado como privado o incompleto no se muestra', () => {
  const producto = {
    contactosPublicos: [
      { tipo: 'WHATSAPP', valor: '573124567890' },
      { tipo: 'TELEFONO', valor: '3001234567', esPublico: false },
      { tipo: 'CORREO', valor: '  ' },
      { tipo: '', valor: 'algo' },
    ],
  }
  const visibles = contactosPublicosDelProducto(producto)
  assert.equal(visibles.length, 1)
  assert.equal(visibles[0].tipo, 'WHATSAPP')
})

test('enlaces por tipo de contacto', () => {
  assert.equal(enlaceContacto('WHATSAPP', '+57 312 456 7890'), 'https://wa.me/573124567890')
  assert.equal(enlaceContacto('TELEFONO', '+573001234567'), 'tel:+573001234567')
  assert.equal(enlaceContacto('TELEFONO', '300 123 4567'), 'tel:3001234567')
  assert.equal(enlaceContacto('CORREO', 'ana@gmail.com'), 'mailto:ana@gmail.com')
  assert.equal(enlaceContacto('INSTAGRAM', '@ana.vende'), 'https://instagram.com/ana.vende')
  assert.equal(enlaceContacto('TELEGRAM', 'ana_vende'), 'https://t.me/ana_vende')
  assert.equal(enlaceContacto('OTRO', 'Biblioteca, segundo piso'), '')
  assert.equal(enlaceContacto('WHATSAPP', ''), '')
})

test('texto del botón según el tipo', () => {
  assert.equal(textoBotonContacto('WHATSAPP'), 'Contactar por WhatsApp')
  assert.equal(textoBotonContacto('TELEGRAM'), 'Contactar por Telegram')
  assert.equal(textoBotonContacto('TELEFONO'), 'Llamar al vendedor')
})

test('precio final: porcentaje y ahorro salen de la respuesta del backend', () => {
  const conDescuento = { precio: 340000, precioFinal: 272000, descuentoPorcentaje: 20 }
  assert.equal(porcentajeDescuento(conDescuento), 20)
  assert.equal(ahorro(conDescuento), 68000)
  // Sin descuentoPorcentaje se calcula con los dos precios
  assert.equal(porcentajeDescuento({ precio: 65000, precioFinal: 52000 }), 20)
  const sinDescuento = { precio: 45000, precioFinal: 45000, descuentoPorcentaje: null }
  assert.equal(porcentajeDescuento(sinDescuento), 0)
  assert.equal(ahorro(sinDescuento), 0)
})

test('variantes del detalle: comprador, vendido, propietario y retirado', () => {
  const comprador = { id: 4 }
  assert.equal(varianteDetalle({ estado: 'DISPONIBLE', vendedorId: 1 }, comprador), 'disponible')
  assert.equal(varianteDetalle({ estado: 'VENDIDO', vendedorId: 1 }, comprador), 'vendido')
  assert.equal(varianteDetalle({ estado: 'INACTIVO', vendedorId: 1 }, comprador), 'retirado')
  assert.equal(varianteDetalle({ estado: 'DISPONIBLE', vendedorId: 4 }, comprador), 'propietario')
  assert.equal(varianteDetalle({ estado: 'VENDIDO', vendedorId: '4' }, comprador), 'propietario')
  assert.equal(varianteDetalle({ estado: 'DISPONIBLE', vendedorId: 1 }, null), 'disponible')
  assert.equal(varianteDetalle(null, comprador), null)
  // Si el backend envía esPropietario, manda esa bandera
  assert.equal(varianteDetalle({ estado: 'DISPONIBLE', vendedorId: 1, esPropietario: true }, comprador), 'propietario')
  assert.equal(varianteDetalle({ estado: 'DISPONIBLE', vendedorId: 4, esPropietario: false }, comprador), 'disponible')
})

test('"Publicado hace…" a partir de fechaCreacion', () => {
  const ahora = new Date('2026-12-04T12:00:00Z')
  assert.equal(haceCuanto('2026-12-04T10:00:00Z', ahora), 'hace 2 horas')
  assert.equal(haceCuanto('2026-12-04T11:59:00Z', ahora), 'hace 1 minuto')
  assert.equal(haceCuanto('2026-12-01T12:00:00Z', ahora), 'hace 3 días')
  assert.equal(haceCuanto('2026-12-04T11:59:50Z', ahora), 'hace un momento')
  assert.equal(haceCuanto('no es fecha', ahora), '')
  assert.equal(haceCuanto(null, ahora), '')
})

test('mensajes de error al cargar el detalle', () => {
  assert.equal(mensajeErrorDetalle({ status: 0 }), 'No fue posible conectar con el servidor.')
  assert.equal(mensajeErrorDetalle({ status: 500, datos: { mensaje: 'Falla interna' } }), 'Falla interna')
  assert.match(mensajeErrorDetalle({ status: 500 }), /error inesperado/)
})
