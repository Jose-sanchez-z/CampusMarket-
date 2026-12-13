package com.campusmarket.demo.producto;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ImagenNubeTest {
    private static final String BASE = "https://res.cloudinary.com/demo/image/upload/";

    @Test
    void obtieneElIdentificadorConCarpetaSinVersionNiExtension() {
        assertEquals("campusmarket/foto-1", Cloudinary.publicId(BASE + "v123/campusmarket/foto-1.jpg", "demo"));
        assertEquals("campusmarket/foto_2", Cloudinary.publicId(BASE + "campusmarket/foto_2.webp", "demo"));
    }

    @Test
    void noPermiteEliminarImagenesDeOtroOrigenCuentaOCarpeta() {
        String url = BASE + "v1/campusmarket/foto.png";
        assertThrows(IllegalArgumentException.class, () -> Cloudinary.publicId(url, "otra"));
        assertThrows(IllegalArgumentException.class, () -> Cloudinary.publicId(url.replace("campusmarket", "otra"), "demo"));
        assertThrows(IllegalArgumentException.class, () -> Cloudinary.publicId(url.replace("res.cloudinary.com", "example.org"), "demo"));
    }

    @Test
    void conservaLasUrlsRemotasYCompletaLasLocales() {
        String url = BASE + "v123/campusmarket/foto.png";
        assertEquals(url, ProductoService.ImagenDto.desde(new ImagenProducto(1L, url, "image/png", 123L)).url());
        var local = new ImagenProducto(1L, "demo-01.png", "image/png", 456L);
        assertEquals("/imagenes/demo-01.png", ProductoService.ImagenDto.desde(local).url());
    }
}
