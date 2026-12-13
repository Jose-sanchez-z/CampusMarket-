import { API_URL } from '../services/api.js'

// Las fotos locales pasan por la API. Las externas y vistas previas ya tienen URL.
export function urlImagenAbsoluta(ruta, base = API_URL) {
  if (!ruta) return null
  if (/^(https?:\/\/|data:|blob:)/i.test(ruta)) return ruta
  return base + (ruta.startsWith('/') ? '' : '/') + ruta
}

// S2-T08 · Constantes y validación de imagen, centralizadas (plan de correcciones, sección 8).
// Es solo comodidad en el cliente: el backend vuelve a validar tipo, firma del archivo y tamaño
// (ImagenStorageService: JPG/PNG/WEBP, máximo 5 MB; si pasa el límite de Spring responde 413).

export const MAX_IMAGENES_POR_PRODUCTO = 5
export const MAX_BYTES_IMAGEN = 5 * 1024 * 1024
export const TIPOS_IMAGEN_PERMITIDOS = ['image/jpeg', 'image/png', 'image/webp']

/**
 * @param {{ size: number, type: string } | null | undefined} archivo
 * @returns {string} mensaje de error, o '' si la imagen es válida
 */
export function validarImagen(archivo) {
  if (!archivo) return 'Selecciona una imagen.'
  if (archivo.size > MAX_BYTES_IMAGEN) {
    return `La imagen no puede superar los ${MAX_BYTES_IMAGEN / (1024 * 1024)} MB.`
  }
  if (!archivo.size || !TIPOS_IMAGEN_PERMITIDOS.includes(archivo.type)) {
    return 'Selecciona una imagen válida en formato JPG, PNG o WEBP.'
  }
  return ''
}
