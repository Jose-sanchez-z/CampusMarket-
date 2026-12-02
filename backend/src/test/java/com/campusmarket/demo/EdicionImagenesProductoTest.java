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
import java.math.BigDecimal;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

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
    private ImagenProducto imagenInicial;

    @BeforeEach
    void preparar() {
        imagenes.deleteAll();
        productos.deleteAll();
        categorias.deleteAll();
        sesiones.deleteAll();
        usuarios.deleteAll();

        vendedor = crearUsuario("dueno@uni.edu", "Carlos Vendedor");
        otroUsuario = crearUsuario("intruso@uni.edu", "Pedro Intruso");
        categoria = categorias.save(new Categoria("Tecnología"));
        producto = productos.save(new Producto(
                vendedor.getId(), categoria.getId(), "Portátil Lenovo", "8GB RAM", new BigDecimal("1200000.00")));
        imagenInicial = imagenes.save(new ImagenProducto(producto.getId(), "inicial.png", "image/png", 1024L));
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
    void duenoEditaProductoYRechazaTercerosCon403() throws Exception {
        Cookie cookieDueno = login(vendedor.getCorreo());
        Cookie cookieIntruso = login(otroUsuario.getCorreo());
        String body = "{\"titulo\":\"Lenovo ThinkPad\",\"descripcion\":\"16GB RAM\",\"categoriaId\":" + categoria.getId() + ",\"precio\":1350000.00}";

        mvc.perform(put("/productos/" + producto.getId()).cookie(cookieIntruso).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());
        mvc.perform(put("/productos/" + producto.getId()).cookie(cookieDueno).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.titulo").value("Lenovo ThinkPad"));
    }

    @Test
    void transicionesDeEstadoPermitidasYBloqueadas() throws Exception {
        Cookie cookieDueno = login(vendedor.getCorreo());

        mvc.perform(patch("/productos/" + producto.getId() + "/estado").cookie(cookieDueno)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"estado\":\"INACTIVO\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("INACTIVO"));

        mvc.perform(patch("/productos/" + producto.getId() + "/estado").cookie(cookieDueno)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"estado\":\"VENDIDO\"}"))
                .andExpect(status().isUnprocessableContent());

        mvc.perform(patch("/productos/" + producto.getId() + "/estado").cookie(cookieDueno)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"estado\":\"DISPONIBLE\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("DISPONIBLE"));

        mvc.perform(patch("/productos/" + producto.getId() + "/estado").cookie(cookieDueno)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"estado\":\"VENDIDO\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("VENDIDO"));

        mvc.perform(patch("/productos/" + producto.getId() + "/estado").cookie(cookieDueno)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"estado\":\"DISPONIBLE\"}"))
                .andExpect(status().isUnprocessableContent());

        mvc.perform(patch("/productos/" + producto.getId() + "/estado").cookie(cookieDueno)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"estado\":\"INACTIVO\"}"))
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void respetaLimiteDe5ImagenesYNoPermiteEliminarLaUltima() throws Exception {
        Cookie cookieDueno = login(vendedor.getCorreo());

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