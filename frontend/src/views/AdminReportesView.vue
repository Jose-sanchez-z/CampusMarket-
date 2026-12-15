<script setup>
import { ref, onMounted } from 'vue'
import { BaseAlert, BaseButton, BaseSpinner } from '@/components/ui'
import ConfirmarDialogo from '@/components/ConfirmarDialogo.vue'
import { listarReportes, resolverReporte, actualizarPendientes, motivos } from '@/services/reportesService'
import { cambiarEstadoProductoAdmin } from '@/services/adminProductosService'

const estado = ref('PENDIENTE')
const pagina = ref(0)
const resultado = ref(null)
const cargando = ref(false)
const guardando = ref(false)
const desactivar = ref(null)
const notas = ref({})
const error = ref('')
const aviso = ref('')

async function cargar(numero = 0) {
  cargando.value = true
  error.value = ''
  try {
    const datos = await listarReportes(estado.value, numero)
    if (numero && !datos.contenido.length) return await cargar(Math.max(0, datos.totalPaginas - 1))
    resultado.value = datos
    pagina.value = numero
  } catch (e) {
    resultado.value = null
    error.value = e.datos?.mensaje || 'No se pudieron consultar los reportes.'
  } finally {
    cargando.value = false
  }
}
onMounted(() => cargar())

async function guardar(fila, resolucion) {
  if (guardando.value) return
  guardando.value = true
  error.value = aviso.value = ''
  try {
    if (resolucion) {
      await resolverReporte(fila.id, resolucion, notas.value[fila.id]?.trim())
      aviso.value = resolucion === 'ATENDIDO' ? 'Reporte atendido' : 'Reporte descartado'
    } else {
      await cambiarEstadoProductoAdmin(fila.productoId, { estado: 'INACTIVO' })
      desactivar.value = null
      aviso.value = 'Publicación desactivada y reportes pendientes atendidos'
    }
    delete notas.value[fila.id]
    actualizarPendientes()
    await cargar(pagina.value)
  } catch (e) {
    error.value = e.datos?.mensaje || 'No se pudo guardar la acción. Intenta de nuevo.'
  } finally {
    guardando.value = false
  }
}
</script>

<template>
  <section class="reportes" aria-labelledby="titulo">
    <header>
      <h1 id="titulo">Reportes de publicaciones</h1>
      <label>Estado
        <select v-model="estado" :disabled="cargando || guardando" @change="aviso = ''; cargar()">
          <option value="PENDIENTE">Pendientes</option>
          <option value="ATENDIDO">Atendidos</option>
          <option value="DESCARTADO">Descartados</option>
        </select>
      </label>
    </header>
    <BaseAlert v-if="aviso" tipo="exito">{{ aviso }}</BaseAlert>
    <BaseAlert v-if="error && !desactivar" tipo="error">
      {{ error }}
      <template #acciones><BaseButton size="xs" @click="cargar(pagina)">Actualizar</BaseButton></template>
    </BaseAlert>
    <BaseSpinner v-if="cargando" etiqueta="Consultando reportes" />
    <template v-else-if="resultado">
      <p v-if="!resultado.contenido.length" role="status">No hay reportes en este estado.</p>
      <article v-for="r in resultado.contenido" :key="r.id">
        <header>
          <h2><RouterLink :to="'/productos/' + r.productoId">{{ r.productoTitulo }}</RouterLink></h2>
          <small>{{ r.productoEstado }} · {{ r.reportesPendientesDelProducto }} pendientes</small>
        </header>
        <p>{{ r.reportanteNombre }} · {{ new Date(r.fechaCreacion).toLocaleString('es-CO') }}</p>
        <p><strong>{{ motivos[r.motivo] }}</strong> {{ r.descripcion }}</p>
        <template v-if="r.estado === 'PENDIENTE'">
          <label>Nota interna para atender o descartar (opcional)
            <textarea v-model="notas[r.id]" rows="2" maxlength="300" :disabled="guardando" />
          </label>
          <div class="acciones">
            <BaseButton size="sm" :disabled="guardando" @click="guardar(r, 'ATENDIDO')">Marcar como atendido</BaseButton>
            <BaseButton size="sm" variant="secondary" :disabled="guardando" @click="guardar(r, 'DESCARTADO')">Descartar</BaseButton>
            <BaseButton v-if="r.productoEstado !== 'VENDIDO'" size="sm" variant="secondary" :disabled="guardando"
                        @click="error = ''; desactivar = r">Desactivar publicación</BaseButton>
          </div>
        </template>
        <p v-else>{{ new Date(r.fechaAtencion).toLocaleString('es-CO') }} · {{ r.notaAdmin || 'Sin nota' }}</p>
      </article>
      <nav v-if="resultado.totalPaginas > 1" aria-label="Páginas de reportes">
        <BaseButton size="sm" :disabled="guardando || !pagina" @click="cargar(pagina - 1)">Anterior</BaseButton>
        <span>{{ pagina + 1 }} de {{ resultado.totalPaginas }}</span>
        <BaseButton size="sm" :disabled="guardando || pagina + 1 >= resultado.totalPaginas" @click="cargar(pagina + 1)">Siguiente</BaseButton>
      </nav>
    </template>
    <ConfirmarDialogo :abierto="!!desactivar" titulo="¿Desactivar publicación?"
      :mensaje="`Se desactivará «${desactivar?.productoTitulo}» y se atenderán todos sus reportes pendientes.`"
      texto-confirmar="Desactivar" :ocupado="guardando" :error="error"
      @cancelar="desactivar = null; error = ''" @confirmar="guardar(desactivar)" />
  </section>
</template>

<style scoped>
.reportes, article { display: grid; gap: var(--cm-esp-md); grid-template-columns: minmax(0, 1fr); overflow-wrap: anywhere; }
article { background: var(--cm-superficie); padding: var(--cm-esp-lg); border-radius: var(--cm-radio-tarjeta); box-shadow: var(--cm-sombra-suave); }
header, nav, .acciones { display: flex; flex-wrap: wrap; align-items: center; gap: var(--cm-esp-sm); }
header { justify-content: space-between; }
small { background: var(--cm-campo); padding: var(--cm-esp-sm); border-radius: var(--cm-radio-lg); }
textarea, select { background: var(--cm-fondo); color: var(--cm-texto); padding: var(--cm-esp-sm); border: thin solid var(--cm-borde); border-radius: var(--cm-radio-lg); font: inherit; }
textarea { width: 100%; display: block; resize: vertical; margin-top: var(--cm-esp-xs); }
</style>
