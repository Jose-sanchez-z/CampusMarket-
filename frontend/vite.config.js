import { fileURLToPath, URL } from 'node:url'
import { defineConfig, loadEnv } from 'vite'
import vue from '@vitejs/plugin-vue'

// Configuración de Vite.
// El puerto 5173 es el acordado con backend para CORS (allowCredentials = true).
//
// S4-T08 (entorno de demo): si VITE_API_URL es una ruta relativa (por ejemplo "/api"),
// Vite reenvía esas peticiones al backend (VITE_PROXY_API). Así el navegador solo habla
// con el origen del frontend: no hace falta CORS y la cookie CM_SESION queda en el mismo
// sitio aunque la demo se abra desde otro equipo o un celular con la IP de la red local.
export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), 'VITE_')
  const apiUrl = (env.VITE_API_URL || '').trim()
  const prefijo = apiUrl.startsWith('/') ? apiUrl.replace(/\/+$/, '') : ''
  const destino = (env.VITE_PROXY_API || 'http://localhost:8080').replace(/\/+$/, '')

  const proxy = prefijo
    ? {
        [prefijo]: {
          target: destino,
          changeOrigin: true,
          // "/api/productos" -> "/productos" (el backend no usa prefijo)
          rewrite: (ruta) => ruta.slice(prefijo.length) || '/',
          // Para el backend la petición llega desde el propio proxy: se quita la cabecera
          // Origin del navegador para que Spring no la trate como CORS (si no, un origen
          // distinto de app.cors.origen respondería 403 "Invalid CORS request").
          configure: (servidor) => {
            servidor.on('proxyReq', (peticion) => peticion.removeHeader('origin'))
          }
        }
      }
    : undefined

  return {
    plugins: [vue()],
    resolve: {
      alias: {
        '@': fileURLToPath(new URL('./src', import.meta.url))
      }
    },
    server: {
      port: 5173,
      strictPort: true,
      proxy
    },
    // `vite preview` (versión compilada) usa el mismo reenvío.
    preview: {
      port: 5173,
      strictPort: true,
      proxy
    }
  }
})
