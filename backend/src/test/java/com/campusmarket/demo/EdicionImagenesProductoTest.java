package com.campusmarket.demo;

import com.campusmarket.demo.categoria.Categoria;
import com.campusmarket.demo.categoria.CategoriaRepository;
import com.campusmarket.demo.producto.ImagenProducto;
import com.campusmarket.demo.producto.ImagenProductoRepository;
import com.campusmarket.demo.producto.Producto;
import com.campusmarket.demo.producto.ProductoRepository;
import com.campusmarket.demo.sesion.SesionRepository;
import com.campusmarket.demo.sesion.Usuario;
import com.campusmarket.demo.sesion.UsuarioRepository;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Pruebas de S2-T12: edición de productos, cambio de estado y subida segura de imágenes. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class EdicionImagenesProductoTest {

    @TempDir
    static Path tempUploads;

    @DynamicPropertySource
    static void configurarDirectorioTemporal(DynamicPropertyRegistry registry) {
        registry.add("app.imagenes.directorio", () -> tempUploads.toString());
    }

    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired SesionRepository sesiones;
    @Autowired CategoriaRepository categorias;
    @Autowired ProductoRepository productos;
    @Autowired ImagenProductoRepository imagenes;
    @Autowired PasswordEncoder encoder;

    private Usuario vendedor;
    private Usuario otroUsuario;
    private Categoria categoria;
    private Producto producto;

    @BeforeEach
    void preparar() {
        imagenes.deleteAll();
        productos.deleteAll();
        categorias.deleteAll();
        sesiones.deleteAll();
        usuarios.deleteAll();
        usuarios.flush();

        vendedor = crearUsuario("dueno@uni.edu", "Carlos Vendedor");
        otroUsuario = crearUsuario("intruso@uni.edu", "Pedro Intruso");
        categoria = categorias.save(new Categoria("Tecnología"));
        producto = productos.save(new Producto(
                vendedor.getId(),
                categoria.getId(),
                "Portátil Lenovo",
                "8GB RAM, buen estado",
                new BigDecimal("1200000.00")
        ));
    }

    private Usuario crearUsuario(String correo, String nombre) {
        Usuario u = new Usuario();
        u.setCorreo(correo);
        u.setNombre(nombre);
        u.setEstado("ACTIVA");
        u.setRol("ESTUDIANTE");
        u.setPasswordHash(encoder.encode("Clave123!"));
        return usuarios.save(u);
    }

    private Cookie login(String correo) throws Exception {
        return mvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"correo\":\"" + correo + "\",\"password\":\"Clave123!\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getCookie("CM_SESION");
    }

    private MockMultipartFile crearPngValido(String nombreArchivo) {
        byte[] firmaPng = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0x0D, 0x49, 0x48, 0x44, 0x52};
        return new MockMultipartFile("archivo", nombreArchivo, "image/png", firmaPng);
    }

    @Test
    void fotoDePerfilConSesionReemplazoYBorradoSeguro() throws Exception {
        String ruta = "/usuarios/yo/foto";
        Cookie cookie = login(vendedor.getCorreo());
        mvc.perform(multipart(ruta).file(crearPngValido("perfil.png"))).andExpect(status().isUnauthorized());
        mvc.perform(delete(ruta)).andExpect(status().isUnauthorized());
        mvc.perform(patch("/usuarios/yo").cookie(cookie).contentType(MediaType.APPLICATION_JSON)
                .content("{\"fotoPerfil\":\"ruta\"}")).andExpect(status().isUnprocessableContent());
        mvc.perform(multipart(ruta).file(crearPngValido("uno.png")).cookie(cookie))
                .andExpect(status().isOk()).andExpect(jsonPath("$.fotoUrl").isString());
        String foto = usuarios.findById(vendedor.getId()).orElseThrow().getFotoPerfil();
        mvc.perform(get("/productos/" + producto.getId())).andExpect(jsonPath("$.vendedorFotoUrl").value("/imagenes/" + foto));
        mvc.perform(get("/auth/yo").cookie(cookie)).andExpect(jsonPath("$.fotoUrl").value("/imagenes/" + foto));
        for (byte[] bytes : new byte[][] { {1}, new byte[5242881] }) {
            mvc.perform(multipart(ruta).file(new MockMultipartFile("archivo", "x.png", "image/png", bytes)).cookie(cookie))
                    .andExpect(status().isUnprocessableContent());
        }
        org.junit.jupiter.api.Assertions.assertTrue(tempUploads.resolve(foto).toFile().exists());
        mvc.perform(multipart(ruta).file(crearPngValido("dos.png")).cookie(cookie)).andExpect(status().isOk());
        org.junit.jupiter.api.Assertions.assertFalse(tempUploads.resolve(foto).toFile().exists());
        String segunda = usuarios.findById(vendedor.getId()).orElseThrow().getFotoPerfil();
        org.junit.jupiter.api.Assertions.assertTrue(tempUploads.resolve(segunda).toFile().exists());
        mvc.perform(delete(ruta).cookie(cookie)).andExpect(status().isNoContent());
        mvc.perform(delete(ruta).cookie(cookie)).andExpect(status().isNoContent());
        org.junit.jupiter.api.Assertions.assertFalse(tempUploads.resolve(segunda).toFile().exists());
        mvc.perform(get("/usuarios/yo").cookie(cookie)).andExpect(jsonPath("$.fotoUrl").doesNotExist());
    }

    @Test
    void duenoEditaProductoYRechazaTercerosCon403() throws Exception {
        Cookie cookieDueno = login(vendedor.getCorreo());
        Cookie cookieIntruso = login(otroUsuario.getCorreo());

        String bodyEdicion = """
                {
                  "titulo": "Portátil Lenovo ThinkPad",
                  "descripcion": "16GB RAM y SSD 512GB",
                  "categoriaId": %d,
                  "cantidad": 4, "precio": 1350000.00
                }
                """.formatted(categoria.getId());

        mvc.perform(put("/productos/" + producto.getId())
                        .cookie(cookieIntruso)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bodyEdicion))
                .andExpect(status().isForbidden());

        mvc.perform(put("/productos/" + producto.getId())
                        .cookie(cookieDueno)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bodyEdicion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.titulo").value("Portátil Lenovo ThinkPad"))
                .andExpect(jsonPath("$.precio").value(1350000.00))
                .andExpect(jsonPath("$.cantidad").value(4));
    }

    @Test
    void duenoRetiraProductoYDejaDeVerseEnCatalogo() throws Exception {
        Cookie cookieDueno = login(vendedor.getCorreo());

        mvc.perform(patch("/productos/" + producto.getId() + "/estado").cookie(cookieDueno)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"estado\":\"INACTIVO\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("INACTIVO"));

        mvc.perform(get("/productos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido.length()").value(0));

        mvc.perform(get("/productos/" + producto.getId()))
                .andExpect(status().isNotFound());
    }

    @Test
    @Transactional
    void transicionesDeEstadoPermitidasYBloqueadas() throws Exception {
        Cookie cookieDueno = login(vendedor.getCorreo());
        String url = "/productos/" + producto.getId() + "/estado";

        mvc.perform(patch(url).cookie(cookieDueno).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"estado\":\"INACTIVO\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("INACTIVO"));

        // INACTIVO -> VENDIDO no se permite
        mvc.perform(patch(url).cookie(cookieDueno).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"estado\":\"VENDIDO\"}"))
                .andExpect(status().isUnprocessableContent());

        mvc.perform(patch(url).cookie(cookieDueno).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"estado\":\"DISPONIBLE\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("DISPONIBLE"));

        mvc.perform(patch(url).cookie(cookieDueno).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"estado\":\"VENDIDO\"}"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("TRANSICION_INVALIDA"));

        // Desde HU-13 la publicación se vende al confirmar la compra de un interesado.
        String ruta = "/productos/" + producto.getId();
        mvc.perform(post(ruta + "/intereses").cookie(login(otroUsuario.getCorreo())))
                .andExpect(status().isCreated());
        mvc.perform(post(ruta + "/venta").cookie(cookieDueno).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"compradorId\":" + otroUsuario.getId() + "}"))
                .andExpect(status().isCreated());
        mvc.perform(get(ruta).cookie(cookieDueno))
                .andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("VENDIDO"));

        // VENDIDO no cambia más
        mvc.perform(patch(url).cookie(cookieDueno).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"estado\":\"DISPONIBLE\"}"))
                .andExpect(status().isUnprocessableContent());
        mvc.perform(patch(url).cookie(cookieDueno).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"estado\":\"INACTIVO\"}"))
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void subeImagenValidaYRechazaArchivoFalso() throws Exception {
        Cookie cookieDueno = login(vendedor.getCorreo());

        mvc.perform(multipart("/productos/" + producto.getId() + "/imagenes")
                        .file(crearPngValido("valida.png"))
                        .cookie(cookieDueno))
                .andExpect(status().isCreated());

        MockMultipartFile falso = new MockMultipartFile(
                "archivo", "virus.jpg", "image/jpeg", "texto plano falso".getBytes());

        mvc.perform(multipart("/productos/" + producto.getId() + "/imagenes")
                        .file(falso)
                        .cookie(cookieDueno))
                .andExpect(status().isUnprocessableContent());

        assertEquals(1, imagenes.findByProductoIdOrderByIdAsc(producto.getId()).size());
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {"0", "1000", "null"})
    void rechazaCantidadInvalida(String cantidad) throws Exception {
        var datos = new MockMultipartFile("producto", "", "application/json", """
                {"titulo":"Libro","descripcion":"Nuevo","categoriaId":%d,"precio":45000,"cantidad":%s}
                """.formatted(categoria.getId(), cantidad).getBytes(StandardCharsets.UTF_8));
        mvc.perform(multipart("/productos").file(datos).file(crearPngValido("a.png")).cookie(login(vendedor.getCorreo())))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.campos.cantidad").exists());
        assertEquals(1, productos.count());
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(ints = {1, 3, 5, 6})
    void publicacionConVariasFotos(int cantidadFotos) throws Exception {
        var datos = new MockMultipartFile("producto", "", "application/json", """
                {"titulo":"Libro","descripcion":"Nuevo","categoriaId":%d,"cantidad":3,"precio":45000}
                """.formatted(categoria.getId()).getBytes(StandardCharsets.UTF_8));
        var peticion = multipart("/productos").file(datos);
        for (int i = 0; i < cantidadFotos; i++) peticion.file(crearPngValido(i + ".png"));
        var respuesta = mvc.perform(peticion.cookie(login(vendedor.getCorreo())));
        if (cantidadFotos > 5) {
            respuesta.andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.codigo").value("LIMITE_IMAGENES"));
            assertEquals(1, productos.count());
            assertEquals(0, imagenes.count());
        } else {
            respuesta.andExpect(status().isCreated()).andExpect(jsonPath("$.cantidad").value(3)).andExpect(jsonPath("$.imagenes.length()").value(cantidadFotos));
        }
    }

    @Test
    void publicaProductoConFotoYRevierteSiElArchivoEsInvalido() throws Exception {
        Cookie cookie = login(vendedor.getCorreo());
        long productosAntes = productos.count();

        MockMultipartFile datos = new MockMultipartFile("producto", "", "application/json", """
                {"titulo":"Libro de cálculo","descripcion":"Como nuevo","categoriaId":%d,"cantidad":3,"precio":45000}
                """.formatted(categoria.getId()).getBytes(StandardCharsets.UTF_8));
        MockMultipartFile archivoInvalido = new MockMultipartFile("archivo", "foto.png", "image/png", new byte[]{1});

        long antes;
        try (var rutas = java.nio.file.Files.list(tempUploads)) { antes = rutas.count(); }
        mvc.perform(multipart("/productos").file(datos).file(crearPngValido("a.png"))
                        .file(archivoInvalido).file(crearPngValido("b.png")).cookie(cookie))
                .andExpect(status().isUnprocessableContent());
        assertEquals(0, imagenes.count());
        try (var rutas = java.nio.file.Files.list(tempUploads)) { assertEquals(antes, rutas.count()); }
        mvc.perform(multipart("/productos").file(datos).file(archivoInvalido).cookie(cookie))
                .andExpect(status().isUnprocessableContent());

        // La transacción se revierte: no queda ningún producto nuevo
        assertEquals(productosAntes, productos.count());
    }

    @Test
    void respetaLimiteDe5ImagenesYNoPermiteEliminarLaUltima() throws Exception {
        Cookie cookieDueno = login(vendedor.getCorreo());
        ImagenProducto imagenInicial = imagenes.save(
                new ImagenProducto(producto.getId(), "inicial.png", "image/png", 1024L));

        for (int i = 2; i <= 5; i++) {
            mvc.perform(multipart("/productos/" + producto.getId() + "/imagenes")
                            .file(crearPngValido("foto" + i + ".png")).cookie(cookieDueno))
                    .andExpect(status().isCreated());
        }

        mvc.perform(multipart("/productos/" + producto.getId() + "/imagenes")
                        .file(crearPngValido("foto6.png")).cookie(cookieDueno))
                .andExpect(status().isUnprocessableContent());

        var lista = imagenes.findByProductoIdOrderByIdAsc(producto.getId());
        for (int i = 1; i < lista.size(); i++) {
            mvc.perform(delete("/productos/" + producto.getId() + "/imagenes/" + lista.get(i).getId()).cookie(cookieDueno))
                    .andExpect(status().isNoContent());
        }

        assertEquals(1, imagenes.findByProductoIdOrderByIdAsc(producto.getId()).size());

        mvc.perform(delete("/productos/" + producto.getId() + "/imagenes/" + imagenInicial.getId()).cookie(cookieDueno))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.mensaje").value("El producto debe conservar al menos una imagen"));
    }
}