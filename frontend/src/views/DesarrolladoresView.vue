<script setup>
import { Bot, CodeXml, Orbit, Sparkles } from '@lucide/vue'

function iniciales(nombre) {
  return nombre.split(' ').map(parte => parte[0]).join('')
}

const equipo = [
  {
    nombre: 'José Sánchez',
    rol: 'Scrum Master',
    area: 'gestion',
    aporte: 'Planifica sprints y coordina al equipo, la arquitectura de integración y los despliegues.',
  },
  {
    nombre: 'Cristian Quiroga',
    rol: 'Product Owner',
    area: 'gestion',
    aporte: 'Define la visión del producto, prioriza las historias de usuario y valida cada entrega.',
  },
  {
    nombre: 'Sharyd Arias',
    rol: 'Diseño UI/UX',
    area: 'diseno',
    aporte: 'Diseña la identidad visual y la navegación accesible para móviles y escritorio.',
  },
  {
    nombre: 'Camilo Villamizar',
    rol: 'Desarrollador Frontend',
    area: 'frontend',
    aporte: 'Crea interfaces interactivas y conecta el catálogo con los servicios del servidor.',
  },
  {
    nombre: 'Alejandro Fonseca',
    rol: 'Desarrollador Frontend',
    area: 'frontend',
    aporte: 'Desarrolla vistas adaptables, formularios con validación en vivo y componentes reutilizables.',
  },
  {
    nombre: 'Jean Carlos',
    rol: 'Desarrollador Frontend',
    area: 'frontend',
    aporte: 'Organiza las vistas y la navegación para adaptar la interfaz a cada pantalla.',
  },
  {
    nombre: 'Sergio Chaparro',
    rol: 'Desarrollador Backend',
    area: 'backend',
    aporte: 'Implementa la lógica de negocio, el acceso seguro, las API REST y los repositorios en Spring Boot.',
  },
  {
    nombre: 'William',
    rol: 'Desarrollador Backend',
    area: 'backend',
    aporte: 'Valida datos y desarrolla servicios para mantener estables las operaciones críticas de la API.',
  },
  {
    nombre: 'Brayan Piraneque',
    rol: 'Base de Datos, Documentación e Integración',
    area: 'datos',
    aporte: 'Apoya el modelado relacional, la integración de ramas en Git y la documentación técnica.',
  },
]

const copilotos = [
  {
    nombre: 'Gemini',
    icono: Sparkles,
    rol: 'Asistente de Arquitectura, Cloud & Debugging',
    aporte: 'Colaboró en el diseño de la infraestructura en Vercel, Render y Neon, el diagnóstico de despliegues, las políticas CORS y la experiencia de usuario.',
  },
  {
    nombre: 'Codex',
    icono: CodeXml,
    rol: 'Agente de Implementación & Auditoría de Código',
    aporte: 'Ayudó a crear componentes frontend, refactorizar rutas y validar de extremo a extremo la comunicación entre cliente y servidor.',
  },
  {
    nombre: 'Claude',
    icono: Orbit,
    rol: 'Asistente de Desarrollo & Revisión de Repositorio',
    aporte: 'Apoyó el análisis del código fuente, la resolución de incidencias en el repositorio y la construcción de módulos del proyecto.',
  },
]
</script>

<template>
  <div class="desarrolladores">
    <section aria-labelledby="titulo-equipo">
      <header>
        <span class="insignia"><CodeXml :size="18" />Desarrolladores</span>
        <h1 id="titulo-equipo">Equipo de Desarrollo</h1>
      </header>
      <ul>
        <li v-for="persona in equipo" :key="persona.nombre">
          <div class="perfil">
            <span class="avatar" aria-hidden="true">{{ iniciales(persona.nombre) }}</span>
            <div>
              <h2>{{ persona.nombre }}</h2>
              <span class="insignia" :class="persona.area">{{ persona.rol }}</span>
            </div>
          </div>
          <p>{{ persona.aporte }}</p>
        </li>
      </ul>
    </section>

    <section class="copilotos" aria-label="Copilotos de Inteligencia Artificial">
      <header>
        <Bot :size="32" />
        <h2>Potenciado con Inteligencia Artificial</h2>
      </header>
      <ul>
        <li v-for="ia in copilotos" :key="ia.nombre">
          <div class="perfil">
            <component :is="ia.icono" />
            <h3>{{ ia.nombre }}</h3>
            <span class="insignia">AI Copilot</span>
          </div>
          <strong>{{ ia.rol }}</strong>
          <p>{{ ia.aporte }}</p>
        </li>
      </ul>
    </section>
  </div>
</template>

<style scoped>
.desarrolladores { padding-block: 0.75rem 2rem; }
header { text-align: center; margin-bottom: 2rem; color: var(--cm-azul-fuerte); }
h1, h2, h3 { color: var(--cm-tinta); margin: 0; letter-spacing: -0.03em; line-height: 1.2; }
h1 { font-size: clamp(2rem, 4vw, 2.75rem); margin-top: 0.8rem; }
h2, h3 { font-size: 1.18rem; }
ul {
  margin: 0;
  padding: 0;
  list-style: none;
  display: grid;
  gap: 1.25rem;
  grid-template-columns: repeat(3, minmax(0, 1fr));
}
li {
  padding: 1.5rem;
  border: 1px solid var(--cm-linea);
  border-radius: var(--cm-radio-tarjeta);
  background: var(--cm-superficie);
  box-shadow: var(--cm-sombra-suave);
}
.perfil { display: flex; align-items: center; gap: 1rem; margin-bottom: 1rem; }
.avatar {
  display: grid;
  place-items: center;
  flex: 0 0 3.5rem;
  height: 3.5rem;
  border-radius: 50%;
  color: white;
  background: linear-gradient(145deg, #4285fa, #1e40af);
  box-shadow: 0 0 0 4px var(--cm-azul-claro);
  font-size: 1.15rem;
  font-weight: 700;
}
.insignia {
  display: inline-flex;
  align-items: center;
  gap: 0.5rem;
  padding: 0.28rem 0.68rem;
  margin-top: 0.4rem;
  border-radius: 1rem;
  background: var(--cm-azul-claro);
  color: var(--cm-azul-fuerte);
  font-size: var(--cm-body-sm);
  font-weight: 600;
  line-height: 1.35;
}
header .insignia { font-size: 0.875rem; padding: 0.42rem 0.85rem; margin: 0; }
.gestion { background: #eef2ff; color: #4338ca; }
.diseno { background: #f5f3ff; color: #6d28d9; }
.frontend { background: #e0f2fe; color: #075985; }
.backend { background: #e8eefb; color: #1e3a8a; }
.datos { background: #ccfbf1; color: #115e59; }
p { margin: 0; color: var(--cm-pizarra); line-height: 1.6; font-size: var(--cm-body-md); }
.copilotos { margin-top: 3rem; padding-top: 3rem; border-top: 1px solid var(--cm-linea); }
.copilotos h2 { margin-top: 0.6rem; font-size: clamp(1.65rem, 3vw, 2rem); text-wrap: balance; }
.copilotos li {
  background: radial-gradient(ellipse at top right, #e7f1ff, transparent 65%), white;
  border-color: #dbeafe;
}
.copilotos .perfil { gap: 0.6rem; color: var(--cm-azul-fuerte); }
.copilotos .insignia { margin: 0 0 0 auto; background: #dbeafe; }
.copilotos strong { display: block; margin-bottom: 0.5rem; line-height: 1.5; }
@media (max-width: 62rem) {
  ul { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}
@media (max-width: 42rem) {
  ul { grid-template-columns: 1fr; gap: 1rem; }
  li { padding: 1.2rem; }
  .avatar { flex-basis: 3rem; height: 3rem; }
}
</style>
