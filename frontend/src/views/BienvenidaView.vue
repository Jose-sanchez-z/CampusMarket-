<script setup>
import logo from '@/assets/img/logo-claro.png'

const ESTADISTICAS = [
  { valor: '12.4k+', etiqueta: 'Estudiantes activos' },
  { valor: '100%', etiqueta: 'Correos @gmail.com validados' },
  { valor: '$0', etiqueta: 'Comisión por retiro físico' }
]
</script>

<template>
  <div class="bienvenida">
    <section class="bienvenida__texto" aria-labelledby="titulo-bienvenida">
      <h1 id="titulo-bienvenida" class="bienvenida__titulo">El punto de encuentro para comprar y vender.</h1>
      <p class="bienvenida__descripcion">
        Conectamos estudiantes, emprendedores y compradores en un espacio donde las ideas se
        convierten en oportunidades. Descubre nuevos productos, apoya pequeños emprendimientos,
        encuentra lo que necesitas para tu día a día y ofrece aquello que tienes para compartir.
        Todo en un mismo lugar, de forma fácil, práctica y segura.
      </p>

      <ul class="bienvenida__estadisticas">
        <li v-for="dato in ESTADISTICAS" :key="dato.etiqueta" class="estadistica">
          <span class="estadistica__valor">{{ dato.valor }}</span>
          <span class="estadistica__etiqueta">{{ dato.etiqueta }}</span>
        </li>
      </ul>
    </section>

    <aside class="bienvenida__visual">
      <span class="bienvenida__insignia">CampusMarket 2026</span>
      <img :src="logo" alt="CampusMarket" width="260" height="260" />
      <p>¡En CampusMarket siempre hay algo nuevo por descubrir!</p>
    </aside>
  </div>
</template>

<style scoped>
.bienvenida {
  display: grid;
  grid-template-columns: minmax(0, 1.48fr) minmax(0, 1fr);
  gap: 3.3%;
  align-items: center;
  padding: 1.5rem 0;
  color: #191a28;
}
.bienvenida__titulo {
  margin: 0 0 1rem;
  font-size: clamp(2rem, 3.1vw, 2.5rem);
  line-height: 1.2;
  letter-spacing: -0.025em;
}
.bienvenida__descripcion {
  margin: 0;
  color: #464957;
  line-height: 1.5;
}
.bienvenida__estadisticas {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 1rem;
  margin: clamp(2rem, 6vw, 5rem) 0 0;
  padding: 0;
  list-style: none;
}
.estadistica {
  display: grid;
  align-content: center;
  gap: 0.25rem;
  padding: 1rem;
  background: #f1f0fc;
  border-radius: 8px;
}
.estadistica__valor { font-size: 1.5rem; font-weight: 700; color: #154997; }
.estadistica:nth-child(2) .estadistica__valor { color: #505785; }
.estadistica:last-child .estadistica__valor { color: inherit; }
.estadistica__etiqueta { font-size: 0.8rem; color: #515466; }
.bienvenida__visual {
  position: relative;
  display: grid;
  justify-items: center;
  gap: 2rem;
  padding: 3rem 1.5rem 2rem;
  background: white;
  border-radius: 10px;
  box-shadow: 0 8px 16px #191a281a, 0 2px 4px #191a2812;
}
.bienvenida__insignia {
  position: absolute;
  top: 0;
  right: 1rem;
  transform: translateY(-50%);
  padding: 0.3rem 0.75rem;
  border-radius: 2rem;
  background: #0b4cb1;
  color: white;
  font-size: 0.7rem;
  font-weight: 700;
}
.bienvenida__visual img { width: min(100%, 16.25rem); height: auto; }
.bienvenida__visual p { margin: 0; max-width: 22rem; text-align: center; font-weight: 700; }

@media (max-width: 850px) {
  .bienvenida { grid-template-columns: 1fr; gap: 2.5rem; padding-top: 0.75rem; }
  .bienvenida__visual { padding: 2rem 1rem; gap: 1rem; }
  .bienvenida__visual img { width: 11rem; }
  .bienvenida__estadisticas { gap: 0.5rem; margin-top: 1.5rem; }
  .estadistica { padding: 0.75rem 0.5rem; align-content: start; overflow-wrap: anywhere; }
  .estadistica__valor { font-size: 1.25rem; }
}
</style>
