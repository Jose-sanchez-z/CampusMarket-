// S2-T08 · Validación de imagen en el cliente (HU-07).
// Es solo comodidad: el backend vuelve a validar tipo, firma del archivo y tamaño
// (ImagenStorageService: JPG/PNG/WEBP, máximo 5 MB; si se pasa del límite de Spring responde 413).

export const TIPOS_IMAGEN = ['image/jpeg', 'image/png', 'image/webp']
export const MAX_IMAGEN_MB = 5
export const MAX_IMAGEN_BYTES = MAX_IMAGEN_MB * 1024 * 1024
export const MAX_IMAGENES_POR_PRODUCTO = 5

/**
 * @param {{ size: number, type: string } | null | undefined} archivo
 * @returns {string} mensaje de error, o '' si la imagen es válida
 */
export function validarImagen(archivo) {
  if (!archivo) return 'Selecciona una imagen.'
  if (archivo.size > MAX_IMAGEN_BYTES) return `La imagen no puede superar los ${MAX_IMAGEN_MB} MB.`
  if (!archivo.size || !TIPOS_IMAGEN.includes(archivo.type)) {
    return 'Selecciona una imagen válida en formato JPG, PNG o WEBP.'
  }
  return ''
}
