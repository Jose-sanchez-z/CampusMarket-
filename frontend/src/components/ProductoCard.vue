<script setup>
import BotonFavorito from './BotonFavorito.vue'
import ReputacionVendedor from './ReputacionVendedor.vue'
import { textoStock, condicionesProducto } from '@/utils/productos'
// Tarjeta de producto del catálogo, según los mockups "catalogo con filtro" (desktop y móvil).
// El precio final ya viene calculado por el backend; aquí solo se da formato.
import { ref, computed, watch } from 'vue'

const props = defineProps({
  producto: { type: Object, required: true },
  mostrarFavorito: Boolean,
  noDisponible: Boolean,
})
defineEmits(['ver'])

// S4-T04: si el archivo de la foto no existe (p. ej. base recién sembrada), se deja el fondo
// de la tarjeta en lugar del ícono de imagen rota con el texto alternativo encima.
const fotoRota = ref(false)
watch(() => props.producto.imagen, () => { fotoRota.value = false })

function alFallarImagen() {
  if (fotoRota.value) return
  fotoRota.value = true
}

const formato = (n) =>
  '$' + new Intl.NumberFormat('es-CO', { maximumFractionDigits: 0, useGrouping: 'always' }).format(n)
const precioFinal = computed(() => formato(props.producto.precio))
const precioBase = computed(() => formato(props.producto.precioBase))
</script>

<template>
  <article class="tarjeta" :class="{ retirada: noDisponible }" @click="!noDisponible && $emit('ver', producto)">
    <div class="foto">
      <img
        v-if="producto.imagen && !fotoRota"
        :src="producto.imagen"
        :alt="producto.titulo"
        loading="lazy"
        decoding="async"
        @error="alFallarImagen"
      />
      <div v-else class="foto-placeholder" aria-hidden="true">
        <svg viewBox="0 0 24 24" width="36" height="36" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round">
          <rect x="3" y="3" width="18" height="18" rx="2" />
          <circle cx="9" cy="9" r="2" />
          <path d="m21 15-3.09-3.09a2 2 0 0 0-2.82 0L6 21" />
        </svg>
      </div>
      <BotonFavorito v-if="mostrarFavorito && !noDisponible" class="corazon" :producto-id="producto.id" />
      <span v-if="noDisponible" class="insignia">No disponible</span>
      <span v-else-if="producto.descuento" class="dcto">-{{ producto.descuento }}%<span class="solo-pc"> DCTO</span></span>
    </div>

    <div class="cuerpo">
      <p v-if="!noDisponible" class="categoria">{{ producto.categoriaNombre }}<span v-if="producto.condicion"> · {{ condicionesProducto[producto.condicion] }}</span></p>
      <h3>{{ producto.titulo }}</h3>
      <small v-if="!noDisponible">{{ textoStock(producto.cantidad) }}</small>
      <p v-if="producto.descripcion" class="detalle">{{ producto.descripcion }}</p>

      <ReputacionVendedor :datos="producto.vendedorReputacion" compacta />
      <div v-if="!noDisponible" class="pie">
        <div class="precios">
          <span v-if="producto.descuento" class="tachado">{{ precioBase }}<span class="solo-pc"> COP</span></span>
          <span class="final">{{ precioFinal }} <span class="moneda">COP</span></span>
        </div>
        <button type="button" class="ver">
          <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
            <path d="M2.06 12.35a1 1 0 0 1 0-.7 10.75 10.75 0 0 1 19.88 0 1 1 0 0 1 0 .7 10.75 10.75 0 0 1-19.88 0" /><circle cx="12" cy="12" r="3" />
          </svg>
          Ver
        </button>
      </div>
    </div>
    <div v-if="$slots.acciones" class="acciones" @click.stop><slot name="acciones" /></div>
  </article>
</template>

<style scoped>
.corazon { position: absolute; top: .6rem; right: .6rem; }
.acciones { padding: 0 .85rem .85rem; margin-top: auto; }
.tarjeta.retirada { cursor: default; }
.retirada img, .retirada .foto-placeholder { opacity: .45; filter: grayscale(1); }
.retirada h3 { color: var(--texto-suave); }
.insignia {
  position: absolute; top: .7rem; left: .7rem; background: var(--texto);
  color: var(--superficie); border-radius: .5rem; padding: .4rem .6rem; font-size: .8rem;
}
.tarjeta {
  display: flex; flex-direction: column; overflow: hidden; cursor: pointer; min-width: 0;
  background: var(--superficie); border: 1px solid var(--borde); border-radius: 12px;
}
.foto { position: relative; height: 224px; background: var(--suave); }
.foto img { width: 100%; height: 100%; object-fit: cover; display: block; }
.foto-placeholder {
  width: 100%; height: 100%; display: grid; place-items: center;
  color: var(--texto-suave); opacity: 0.55;
}
.dcto {
  position: absolute; top: 12px; left: 12px; padding: 0.15rem 0.5rem; border-radius: 6px;
  background: #fff; border: 1px solid #f97316; color: #c2410c; font-size: 0.75rem; font-weight: 700;
}
.cuerpo { flex: 1; display: flex; flex-direction: column; gap: 0.35rem; padding: 1rem; min-width: 0; }
.categoria { margin: 0; font-size: 0.7rem; font-weight: 700; letter-spacing: 0.05em; text-transform: uppercase; color: var(--primario); overflow-wrap: anywhere; }
h3 { margin: 0; font-size: 1.15rem; line-height: 1.25; }
.detalle {
  margin: 0; font-size: 0.85rem; color: var(--texto-suave);
  display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden;
}
.pie {
  margin-top: auto; padding-top: 0.75rem; border-top: 1px solid var(--borde);
  display: flex; justify-content: space-between; align-items: flex-end; gap: 0.5rem; min-width: 0;
}
.precios { display: flex; flex-direction: column; min-width: 0; }
.tachado { font-size: 0.75rem; color: var(--texto-suave); text-decoration: line-through; }
.final { font-size: 1.4rem; font-weight: 700; color: var(--primario); overflow-wrap: anywhere; }
.moneda { font-size: 0.8rem; font-weight: 500; color: var(--texto-suave); }
.ver {
  flex-shrink: 0; display: inline-flex; align-items: center; gap: 0.35rem; min-height: 36px; padding: 0 0.9rem;
  border: 0; border-radius: 8px; background: var(--suave); color: var(--texto);
  font: inherit; font-size: 0.85rem; font-weight: 600; cursor: pointer;
}

/* Celular (mockup móvil): sin descripción ni botón "Ver"; toda la tarjeta es el enlace */
h3, .detalle { overflow-wrap: anywhere; }
@media (max-width: 600px) {
  .solo-pc { display: none; }
  .foto { height: 144px; }
  .cuerpo { padding: 0.75rem; }
  h3 { font-size: 1rem; }
  .detalle, .ver { display: none; }
  .pie { border-top: 0; padding-top: 0.25rem; }
  .precios { flex-direction: row; flex-wrap: wrap; align-items: baseline; gap: 0.35rem; }
  .final { font-size: clamp(1.05rem, 4.5vw, 1.3rem); }
  .moneda { font-size: inherit; font-weight: 700; color: inherit; }
  .tachado { order: 2; }
}
</style>