<script setup>
// S2-T06 · Categorías (vista usuario), según HU-06_Categorias.png.
// Cada tarjeta lleva al catálogo filtrado: /catalogo?categoria=<id>
import { ref, reactive, computed, onMounted } from 'vue'
import { obtenerCategorias } from '@/services/categoriasService'

const estado = ref('cargando') // 'cargando' | 'listo' | 'error'
const categorias = ref([])
const total = ref(0)
const nuevasSemana = ref(0)
const fallaImagen = reactive({})

const grandeHorizontal = computed(() => categorias.value[0])
const grandeVertical = computed(() => categorias.value[1])
const pequenas = computed(() => categorias.value.slice(2))

// Alturas de las barritas del resumen, proporcionales al total de cada categoría
const barras = computed(() => {
  const max = Math.max(...categorias.value.map((c) => c.total), 1)
  return categorias.value.map((c) => Math.max(14, Math.round((c.total / max) * 100)))
})

const plural = (n) => `${n} producto${n === 1 ? '' : 's'}`
const destino = (c) => ({ name: 'catalogo', query: { categoria: c.id } })

async function cargar() {
  estado.value = 'cargando'
  try {
    const datos = await obtenerCategorias()
    categorias.value = datos.categorias
    total.value = datos.total
    nuevasSemana.value = datos.nuevasSemana
    estado.value = 'listo'
  } catch {
    estado.value = 'error'
  }
}
onMounted(cargar)

// Íconos de las categorías (trazos aproximados a los del mockup)
const ICONOS = {
  tecnologia:
    '<path d="M18 8V6a2 2 0 0 0-2-2H4a2 2 0 0 0-2 2v7a2 2 0 0 0 2 2h8"/><path d="M10 19v-3.96 3.15"/><path d="M7 19h5"/><rect width="6" height="10" x="16" y="12" rx="2"/>',
  libros:
    '<path d="M12 7v14"/><path d="M3 18a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1h5a4 4 0 0 1 4 4 4 4 0 0 1 4-4h5a1 1 0 0 1 1 1v13a1 1 0 0 1-1 1h-6a3 3 0 0 0-3 3 3 3 0 0 0-3-3z"/>',
  accesorios:
    '<path d="M4 10a4 4 0 0 1 4-4h8a4 4 0 0 1 4 4v10a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2z"/><path d="M9 6V4a2 2 0 0 1 2-2h2a2 2 0 0 1 2 2v2"/><path d="M8 21v-5a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v5"/><path d="M8 10h8"/>',
  salud:
    '<path d="M12 11v4"/><path d="M14 13h-4"/><path d="M16 6V4a2 2 0 0 0-2-2h-4a2 2 0 0 0-2 2v2"/><path d="M18 6v14"/><path d="M6 6v14"/><rect width="20" height="14" x="2" y="6" rx="2"/>',
  snacks:
    '<path d="m4.6 13.11 5.79-3.21c1.89-1.05 4.79 1.78 3.71 3.71l-3.22 5.81C8.8 23.16.79 15.23 4.6 13.11Z"/><path d="m10.5 9.5-1-2.29C9.2 6.48 8.8 6 8 6H4.5C2.79 6 2 6.5 2 8.5a7.71 7.71 0 0 0 2 4.83"/><path d="M8 6c0-1.55.24-4-2-4-2 0-2.5 2.17-2.5 4"/><path d="m14.5 13.5 2.29 1c.73.3 1.21.7 1.21 1.5v3.5c0 1.71-.5 2.5-2.5 2.5a7.71 7.71 0 0 1-4.83-2"/><path d="M18 16c1.55 0 4-.24 4 2 0 2-2.17 2.5-4 2.5"/>',
}
</script>

<template>
  <section>
    <div class="cabecera">
      <div class="titulos">
        <p class="sobretitulo">01 / EXPLORAR &nbsp;•&nbsp; CATÁLOGO</p>
        <h1>Categorías Activas</h1>
        <p class="intro">
          Encuentra apuntes, hardware, accesorios y todo lo que necesitas dentro del campus. Selecciona una
          categoría para navegar directamente por los productos disponibles.
        </p>
      </div>

      <div v-if="estado === 'listo'" class="resumen">
        <div>
          <p class="etiqueta-resumen">PUBLICACIONES ACTIVAS</p>
          <p class="cifra">
            {{ total }} <span class="semana">+{{ nuevasSemana }} esta semana</span>
          </p>
          <p class="detalle-resumen">{{ categorias.length }} categorías habilitadas</p>
        </div>
        <div class="barras" aria-hidden="true">
          <span v-for="(alto, i) in barras" :key="i" :class="{ clara: i > 1 }" :style="{ height: alto + '%' }"></span>
        </div>
      </div>
    </div>

    <div v-if="estado === 'cargando'" class="rejilla" aria-busy="true" aria-label="Cargando categorías">
      <div class="esqueleto s7"></div>
      <div class="esqueleto s5"></div>
      <div class="esqueleto s4 bajo"></div>
      <div class="esqueleto s4 bajo"></div>
      <div class="esqueleto s4 bajo"></div>
    </div>

    <div v-else-if="estado === 'error'" class="aviso" role="alert">
      <h2>Problema de conexión</h2>
      <p>No pudimos cargar las categorías en este momento. Intenta recargar la página.</p>
      <button type="button" class="boton" @click="cargar">↻ Reintentar</button>
    </div>

    <div v-else class="rejilla">
      <!-- Tarjeta grande horizontal (Tecnología y Gadgets) -->
      <RouterLink v-if="grandeHorizontal" :to="destino(grandeHorizontal)" class="card card-h">
        <div class="foto">
          <img
            v-if="grandeHorizontal.imagen && !fallaImagen[grandeHorizontal.id]"
            :src="grandeHorizontal.imagen"
            alt=""
            @error="fallaImagen[grandeHorizontal.id] = true"
          />
          <span class="pildora">{{ plural(grandeHorizontal.total) }}</span>
        </div>
        <div class="contenido">
          <div class="cuerpo">
            <span class="icono">
              <svg viewBox="0 0 24 24" width="22" height="22" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" v-html="ICONOS[grandeHorizontal.id]"></svg>
            </span>
            <h2>{{ grandeHorizontal.nombre }}</h2>
            <p>{{ grandeHorizontal.descripcion }}</p>
          </div>
          <div class="enlace">{{ grandeHorizontal.enlace }} <span aria-hidden="true">→</span></div>
        </div>
      </RouterLink>

      <!-- Tarjeta grande vertical (Libros y Apuntes) -->
      <RouterLink v-if="grandeVertical" :to="destino(grandeVertical)" class="card card-v">
        <div class="foto">
          <img
            v-if="grandeVertical.imagen && !fallaImagen[grandeVertical.id]"
            :src="grandeVertical.imagen"
            alt=""
            @error="fallaImagen[grandeVertical.id] = true"
          />
          <span class="pildora">{{ plural(grandeVertical.total) }}</span>
        </div>
        <div class="contenido">
          <div class="cuerpo">
            <h2 class="con-icono">
              <svg viewBox="0 0 24 24" width="22" height="22" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" v-html="ICONOS[grandeVertical.id]"></svg>
              {{ grandeVertical.nombre }}
            </h2>
            <p>{{ grandeVertical.descripcion }}</p>
          </div>
          <div class="enlace sin-borde">{{ grandeVertical.enlace }} <span aria-hidden="true">→</span></div>
        </div>
      </RouterLink>

      <!-- Tarjetas pequeñas (Accesorios, Implementos de Salud, Snacks) -->
      <RouterLink v-for="c in pequenas" :key="c.id" :to="destino(c)" class="card card-s">
        <div class="cuerpo">
          <div class="fila-superior">
            <span class="icono" :class="{ calido: c.id === 'snacks' }">
              <svg viewBox="0 0 24 24" width="22" height="22" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" v-html="ICONOS[c.id]"></svg>
            </span>
            <span class="pildora-gris">{{ plural(c.total) }}</span>
          </div>
          <h2>{{ c.nombre }}</h2>
          <p>{{ c.descripcion }}</p>
        </div>
        <div class="enlace sin-borde">{{ c.enlace }} <span aria-hidden="true">→</span></div>
      </RouterLink>
    </div>
  </section>
</template>

<style scoped>
.cabecera { display: flex; justify-content: space-between; align-items: flex-start; gap: 2rem; flex-wrap: wrap; margin-bottom: 2rem; }
.titulos { flex: 1; min-width: 280px; max-width: 640px; }
.sobretitulo { margin: 0 0 0.5rem; font-size: 0.75rem; font-weight: 700; letter-spacing: 0.05em; color: var(--primario); }
h1 { margin: 0 0 0.75rem; font-size: clamp(1.8rem, 5vw, 2.6rem); line-height: 1.1; }
.intro { margin: 0; color: var(--texto-suave); line-height: 1.5; }

.resumen {
  display: flex; justify-content: space-between; align-items: center; gap: 2rem; min-width: 300px;
  padding: 1.25rem 1.5rem; background: var(--superficie); border-radius: 12px; box-shadow: 0 2px 10px rgba(27, 27, 58, 0.08);
}
.etiqueta-resumen { margin: 0 0 0.5rem; font-size: 0.7rem; font-weight: 700; letter-spacing: 0.05em; color: var(--texto-suave); }
.cifra { margin: 0; font-size: 2.2rem; font-weight: 700; }
.semana { font-size: 0.8rem; font-weight: 600; color: var(--primario); }
.detalle-resumen { margin: 0.5rem 0 0; font-size: 0.8rem; color: var(--texto-suave); }
.barras { display: flex; align-items: flex-end; gap: 6px; height: 56px; }
.barras span { width: 14px; border-radius: 3px; background: var(--primario); }
.barras span.clara { background: #7ea7e6; }

.rejilla { display: grid; grid-template-columns: repeat(12, 1fr); gap: 1.5rem; }
.card {
  display: flex; flex-direction: column; overflow: hidden; color: var(--texto); text-decoration: none;
  background: var(--superficie); border: 1px solid var(--borde); border-radius: 12px; transition: box-shadow 0.15s;
}
.card:hover { box-shadow: 0 6px 20px rgba(27, 27, 58, 0.14); }
.card-h { grid-column: span 7; flex-direction: row; }
.card-v { grid-column: span 5; }
.card-s { grid-column: span 4; }

.foto { position: relative; background: var(--suave); }
.foto img { position: absolute; inset: 0; width: 100%; height: 100%; object-fit: cover; }
.card-h .foto { flex: 0 0 50%; min-height: 350px; }
.card-v .foto { height: 176px; }
.pildora {
  position: absolute; top: 16px; left: 16px; padding: 0.25rem 0.7rem; border-radius: 6px;
  background: #fff; color: var(--primario); font-size: 0.8rem; font-weight: 600;
}
.pildora-gris { padding: 0.25rem 0.7rem; border-radius: 6px; background: var(--suave); color: var(--texto-suave); font-size: 0.8rem; font-weight: 600; }

.contenido { flex: 1; display: flex; flex-direction: column; }
.cuerpo { flex: 1; padding: 1.5rem; }
.card-h .cuerpo { padding: 2rem; }
.card-s .cuerpo { padding: 1.5rem 1.5rem 1rem; }
.fila-superior { display: flex; justify-content: space-between; align-items: flex-start; margin-bottom: 1.5rem; }

.icono {
  width: 40px; height: 40px; display: inline-flex; align-items: center; justify-content: center;
  border-radius: 10px; background: #e0e4ff; color: var(--primario);
}
.icono.calido { background: #ffe1d4; color: #a34a1e; }
.card-h .icono { margin-bottom: 1.25rem; }
h2 { margin: 0 0 0.6rem; font-size: 1.3rem; }
.card-h h2 { font-size: 1.6rem; }
h2.con-icono { display: flex; align-items: center; gap: 0.6rem; color: var(--texto); }
h2.con-icono svg { color: var(--primario); }
.cuerpo p { margin: 0; color: var(--texto-suave); line-height: 1.5; font-size: 0.95rem; }

.enlace {
  display: flex; justify-content: space-between; align-items: center; padding: 1.1rem 1.5rem;
  border-top: 1px solid var(--borde); color: var(--primario); font-weight: 600;
}
.enlace.sin-borde { border-top: 0; padding-top: 0.25rem; }

.esqueleto { height: 300px; border-radius: 12px; background: var(--suave); animation: pulso 1.2s ease-in-out infinite; }
.esqueleto.bajo { height: 220px; }
.s7 { grid-column: span 7; } .s5 { grid-column: span 5; } .s4 { grid-column: span 4; }
@keyframes pulso { 50% { opacity: 0.5; } }

.aviso { max-width: 450px; margin: 3rem auto; padding: 2rem; text-align: center; background: var(--superficie); border-radius: 12px; box-shadow: 0 4px 16px rgba(27, 27, 58, 0.12); }
.aviso p { color: var(--texto-suave); margin: 0 0 1.25rem; }
.boton { min-height: 44px; padding: 0 1.5rem; border: 0; border-radius: 8px; background: var(--primario); color: #fff; font: inherit; font-weight: 600; cursor: pointer; }

/* Celular y tablet: una columna */
@media (max-width: 900px) {
  .card-h, .card-v, .card-s, .s7, .s5, .s4 { grid-column: span 12; }
  .card-h { flex-direction: column; }
  .card-h .foto { flex: none; min-height: 0; height: 200px; }
  .resumen { width: 100%; }
}
</style>