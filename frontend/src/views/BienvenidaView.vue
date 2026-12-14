<script setup>
import {
  ArrowRight, Backpack, BadgeCheck, BookOpen, CircleDollarSign, Flag, GraduationCap,
  Handshake, Headphones, Laptop, MailCheck, MapPin, PackageCheck, Recycle,
  Rocket, ShieldCheck, Store, UsersRound,
} from '@lucide/vue'
import logo from '@/assets/img/logo-claro.png'

const estadisticas = [
  { valor: '12.4k+', etiqueta: 'Estudiantes activos', icono: UsersRound },
  { valor: '100%', etiqueta: 'Correos verificados', icono: BadgeCheck },
  { valor: '$0', etiqueta: 'Comisión por entrega', icono: CircleDollarSign },
]

const pasos = [
  {
    icono: MailCheck,
    titulo: 'Valida tu cuenta universitaria',
    texto: 'Regístrate con tu correo @gmail.com e confírmalo con el código de seguridad que te enviamos.',
  },
  {
    icono: Store,
    titulo: 'Publica o explora el catálogo',
    texto: 'Comparte tus apuntes, tecnología o emprendimientos con fotos y precios claros. Usa los filtros para encontrar lo que necesitas.',
  },
  {
    icono: Handshake,
    titulo: 'Entrega física sin comisiones',
    texto: 'Contacta al vendedor y acuerden un punto seguro en la universidad. Hagan el intercambio con',
    destacado: '$0 de comisión.',
  },
]

const pilares = [
  { icono: Rocket, titulo: 'Impulso emprendedor', texto: 'Damos visibilidad a los proyectos y las ventas de estudiantes.' },
  { icono: BadgeCheck, titulo: 'Comunidad verificada', texto: 'Cada persona confirma su correo electrónico antes de participar.' },
  { icono: Recycle, titulo: 'Economía circular', texto: 'Los libros, materiales de clase y artículos de uso diario encuentran una segunda vida.' },
]

const consejos = [
  {
    icono: MapPin,
    titulo: 'Puntos de encuentro públicos',
    texto: 'Acuerden la entrega de día, en una zona concurrida del campus, como la entrada de la biblioteca.',
  },
  {
    icono: PackageCheck,
    titulo: 'Revisión antes del pago',
    texto: 'Comprueba el estado del artículo y prueba que funcione antes de transferir dinero o pagar en efectivo.',
  },
  {
    icono: ShieldCheck,
    titulo: 'Cuentas validadas',
    texto: 'Usa CampusMarket para negociar solo con personas que hayan verificado su correo. Nunca compartas tu código de acceso.',
  },
  {
    icono: Flag,
    titulo: 'Moderación y reportes',
    texto: 'Los filtros de moderación ayudan a detectar contenido indebido. Si sospechas de un fraude, reporta la publicación al equipo.',
  },
]
</script>

<template>
  <div class="bienvenida">
    <section class="portada" aria-labelledby="titulo-bienvenida">
      <div>
        <span class="insignia"><GraduationCap :size="18" /> CampusMarket 2026</span>
        <h1 id="titulo-bienvenida">El punto de encuentro para <span>comprar y vender.</span></h1>
        <p class="resumen">
          Conectamos estudiantes, emprendedores y compradores en un mismo lugar.
          Descubre productos, apoya pequeños emprendimientos y ofrece lo que ya no usas
          a otras personas de tu campus.
        </p>
        <RouterLink class="explorar" :to="{ name: 'catalogo' }">
          Explorar catálogo <ArrowRight :size="18" />
        </RouterLink>
        <ul class="metricas">
          <li v-for="dato in estadisticas" :key="dato.etiqueta">
            <strong><component :is="dato.icono" :size="21" />{{ dato.valor }}</strong>
            {{ dato.etiqueta }}
          </li>
        </ul>
      </div>

      <aside class="visual tarjeta">
        <div class="orbita" aria-hidden="true">
          <img :src="logo" alt="" width="160" height="160" />
          <BookOpen class="libro" />
          <Headphones class="audio" />
          <Laptop class="equipo" />
          <Backpack class="mochila" />
        </div>
        <p>¡En CampusMarket siempre hay algo nuevo por descubrir!</p>
      </aside>
    </section>

    <section id="como-funciona" class="seccion-inicio" tabindex="-1" aria-labelledby="titulo-pasos">
      <h2 id="titulo-pasos">¿Cómo funciona?</h2>
      <ol class="pasos">
        <li v-for="(paso, i) in pasos" :key="paso.titulo" class="tarjeta paso">
          <div class="indicador">
            <component :is="paso.icono" class="icono" />
            <span>Paso 0{{ i + 1 }}</span>
          </div>
          <h3>{{ paso.titulo }}</h3>
          <p>{{ paso.texto }} <strong v-if="paso.destacado">{{ paso.destacado }}</strong></p>
          <ArrowRight v-if="i < pasos.length - 1" class="conector" />
        </li>
      </ol>
    </section>

    <section id="quienes-somos" class="seccion-inicio comunidad" tabindex="-1" aria-labelledby="titulo-comunidad">
      <div>
        <h2 id="titulo-comunidad">¿Quiénes somos?</h2>
        <p>
          CampusMarket nació en la universidad para conectar a estudiantes,
          emprendedores y compradores en un mismo espacio digital.
        </p>
        <p>
          Impulsamos los pequeños negocios estudiantiles y la economía circular dentro
          del campus. Organizamos las publicaciones en un catálogo para que comprar y
          vender sea más rápido, sencillo y seguro que buscar entre mensajes de un grupo.
        </p>
        <RouterLink class="equipo-enlace" :to="{ name: 'desarrolladores' }">
          Conoce al equipo <ArrowRight :size="18" />
        </RouterLink>
      </div>
      <ul class="pilares">
        <li v-for="pilar in pilares" :key="pilar.titulo" class="tarjeta">
          <component :is="pilar.icono" class="icono" />
          <div><h3>{{ pilar.titulo }}</h3><p>{{ pilar.texto }}</p></div>
        </li>
      </ul>
    </section>

    <section id="comercio-seguro" class="seccion-inicio seguridad" tabindex="-1" aria-labelledby="titulo-seguridad">
      <h2 id="titulo-seguridad">Comercio seguro</h2>
      <ul class="consejos">
        <li v-for="consejo in consejos" :key="consejo.titulo" class="tarjeta">
          <component :is="consejo.icono" />
          <h3>{{ consejo.titulo }}</h3>
          <p>{{ consejo.texto }}</p>
        </li>
      </ul>
    </section>
  </div>
</template>

<style scoped>
.bienvenida { line-height: 1.6; }
h1, h2, h3, p, ul, ol { margin: 0; }
ul, ol { list-style: none; padding: 0; }
p { color: var(--cm-pizarra); font-size: 0.95rem; }
h1, h2, h3 { line-height: 1.2; letter-spacing: -0.035em; text-wrap: balance; }
h1 { margin-block: 1rem; font-size: clamp(2.25rem, 3.8vw, 3rem); }
h1 span, strong, .consejos :deep(svg) { color: var(--cm-azul-fuerte); }
h2 { font-size: clamp(1.8rem, 3vw, 2.2rem); text-align: center; margin-bottom: 2rem; }
h3 { font-size: 1.15rem; letter-spacing: -0.02em; margin-bottom: 0.55rem; }
.tarjeta {
  background: var(--cm-superficie);
  border: 1px solid var(--cm-linea);
  border-radius: var(--cm-radio-tarjeta);
  box-shadow: var(--cm-sombra-suave);
  padding: 1.6rem;
}
.portada {
  display: grid;
  grid-template-columns: minmax(0, 1.23fr) minmax(0, 1fr);
  align-items: center;
  gap: 6%;
  padding: 1.25rem 0 3.5rem;
}
.insignia, .explorar, .equipo-enlace, .metricas strong {
  display: inline-flex;
  align-items: center;
  gap: 0.55rem;
}
.insignia {
  border-radius: 2rem;
  padding: 0.35rem 0.8rem;
  font-weight: 600;
  font-size: 0.82rem;
  color: var(--cm-azul-fuerte);
  background: var(--cm-azul-claro);
  border: 1px solid #dbeafe;
}
.resumen, .comunidad > div p { font-size: 1.04rem; max-width: 58ch; }
.explorar {
  margin-top: 1.4rem;
  padding: 0.8rem 1.3rem;
  background: var(--cm-azul);
  color: white;
  font-size: 0.95rem;
  border-radius: var(--cm-radio-boton);
  box-shadow: 0 4px 8px #2563eb20;
  transition: background 0.2s ease;
}
.explorar:hover { background: var(--cm-azul-fuerte); text-decoration: none; }
.metricas {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  margin-top: 2rem;
  color: var(--cm-pizarra);
  font-size: 0.825rem;
}
.metricas li { display: grid; align-content: start; gap: 0.2rem; }
.metricas li + li { border-left: 1px solid var(--cm-linea); padding-left: 12%; }
.metricas strong { font-size: 1.35rem; line-height: 1.25; }
.visual {
  display: grid;
  justify-items: center;
  gap: 1.25rem;
  background: radial-gradient(ellipse at 50% 43%, #e2edff, white 71%);
  box-shadow: 0 12px 36px #1e40af0c, var(--cm-sombra-suave);
}
.visual p { text-align: center; max-width: 19rem; color: var(--cm-tinta); font-weight: 600; }
.orbita {
  position: relative;
  display: grid;
  place-items: center;
  width: min(85%, 19rem);
  aspect-ratio: 1;
  border-radius: 50%;
  border: 1px dashed #a4c5ff;
}
.orbita::before, .orbita::after {
  content: '';
  position: absolute;
  inset: 9%;
  border: 1px solid #dbeafe;
  border-radius: inherit;
}
.orbita::after { inset: 16%; background: white; box-shadow: 0 6px 24px #1e40af14; }
.orbita img { z-index: 1; width: 52%; height: auto; }
.orbita :deep(svg) {
  position: absolute;
  z-index: 1;
  background: white;
  width: 19%;
  height: 19%;
  padding: 4%;
  border-radius: 28%;
  box-shadow: 0 5px 16px #1e40af16, 0 1px 3px #1e40af0a;
  stroke-width: 1.7;
}
.libro { top: 8%; left: 2%; color: #2563eb; transform: rotate(-12deg); }
.audio { top: 11%; right: 0; color: #8055d9; transform: rotate(12deg); }
.equipo { bottom: 8%; right: 3%; color: #2563eb; transform: rotate(9deg); }
.mochila { bottom: 12%; left: 0; color: #0d9488; transform: rotate(-9deg); }

.seccion-inicio {
  border-top: 1px solid var(--cm-linea);
  padding-block: clamp(2.5rem, 4vw, 3.5rem);
  scroll-margin-top: var(--cm-alto-nav);
}
.seccion-inicio:focus { outline: none; }
.pasos, .consejos, .comunidad, .pilares { display: grid; gap: 1.5rem; }
.pasos { grid-template-columns: repeat(3, minmax(0, 1fr)); }
.paso { position: relative; }
.indicador {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 1.3rem;
  color: var(--cm-azul-fuerte);
  font-weight: 700;
  letter-spacing: 0.09em;
  font-size: 0.75rem;
  text-transform: uppercase;
}
.icono {
  width: 3rem;
  height: 3rem;
  padding: 0.7rem;
  color: var(--cm-azul-fuerte);
  background: var(--cm-azul-claro);
  border-radius: 0.9rem;
}
.conector {
  position: absolute;
  z-index: 1;
  width: 2.2rem;
  height: 2.2rem;
  padding: 0.45rem;
  right: -0.8rem;
  top: 50%;
  transform: translate(50%, -50%);
  border: 1px solid var(--cm-linea);
  border-radius: 50%;
  color: var(--cm-azul);
  background: white;
}
.comunidad { grid-template-columns: 1fr 1.15fr; align-items: center; gap: 6%; }
.comunidad h2 { text-align: left; margin-bottom: 1.25rem; }
.comunidad p + p { margin-top: 0.75rem; }
.equipo-enlace { margin-top: 1rem; min-height: 44px; color: var(--cm-azul-fuerte); }
.pilares { gap: 0.85rem; }
.pilares li { display: grid; grid-template-columns: auto 1fr; gap: 1rem; padding: 1.3rem; }
.pilares h3 { margin-bottom: 0.3rem; }
.consejos { grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 1rem; }
.consejos li { border-top: 3px solid var(--cm-azul); padding: 1.35rem; }
.consejos h3 { margin-top: 0.9rem; }

@media (max-width: 64rem) {
  .consejos { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .paso { padding: 1.25rem; }
  .portada { gap: 3%; }
}
@media (max-width: 52rem) {
  .portada, .comunidad, .pasos { grid-template-columns: 1fr; gap: 1.5rem; }
  .portada { padding: 0.5rem 0 2.5rem; }
  .orbita { max-width: 14rem; }
  .visual { padding: 1.25rem; }
  .conector { right: 50%; top: auto; bottom: -0.8rem; transform: translate(50%, 50%) rotate(90deg); }
  .indicador { margin-bottom: 0.8rem; }
  .paso { padding: 1.5rem 1.25rem; }
  .resumen, .comunidad > div p { font-size: 1rem; max-width: none; }
}
@media (max-width: 36rem) {
  .consejos { grid-template-columns: 1fr; }
  .metricas { font-size: 0.73rem; line-height: 1.35; }
  .metricas li { padding-right: 0.4rem; }
  .metricas li + li { padding-left: 0.65rem; }
  .metricas strong { font-size: 1.05rem; gap: 0.2rem; }
  .metricas :deep(svg) { width: 17px; }
  .pilares li { padding: 1rem; gap: 0.75rem; }
  .explorar { width: 100%; justify-content: center; }
}
</style>
