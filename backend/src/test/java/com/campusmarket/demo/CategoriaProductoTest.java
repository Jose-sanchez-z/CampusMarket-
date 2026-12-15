package com.campusmarket.demo;

import com.campusmarket.demo.catalogo.CatalogoException.AccesoDenegado;
import com.campusmarket.demo.catalogo.CatalogoException.RecursoNoEncontrado;
import com.campusmarket.demo.categoria.Categoria;
import com.campusmarket.demo.categoria.CategoriaRepository;
import com.campusmarket.demo.producto.ImagenProductoRepository;
import com.campusmarket.demo.producto.Producto;
import com.campusmarket.demo.producto.ProductoRepository;
import com.campusmarket.demo.producto.ProductoService;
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
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CategoriaProductoTest {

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
    @Autowired ProductoService productoService;
    @Autowired PasswordEncoder encoder;

    private Usuario admin;
    private Usuario vendedor;
    private Usuario otroEstudiante;

    @BeforeEach
    void preparar() {
        imagenes.deleteAll();
        productos.deleteAll();
        categorias.deleteAll();
        sesiones.deleteAll();
        usuarios.deleteAll();
        admin = crearUsuario("admin@uni.edu", "Admin", "ADMIN");
        vendedor = crearUsuario("vendedor@uni.edu", "Ana Vendedora", "ESTUDIANTE");
        otroEstudiante = crearUsuario("otro@uni.edu", "Luis Comprador", "ESTUDIANTE");
    }

    private Usuario crearUsuario(String correo, String nombre, String rol) {
        Usuario u = new Usuario();
        u.setCorreo(correo);
        u.setNombre(nombre);
        u.setEstado("ACTIVA");
        u.setRol(rol);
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

    private MockMultipartFile parteProducto(String titulo, String descripcion, Long categoriaId, String precio) {
        String json = "{\"titulo\":\"%s\",\"descripcion\":\"%s\",\"categoriaId\":%d,\"cantidad\":1,\"precio\":%s}"
                .formatted(titulo, descripcion, categoriaId, precio);
        return new MockMultipartFile("producto", "", MediaType.APPLICATION_JSON_VALUE, json.getBytes(StandardCharsets.UTF_8));
    }

    private MockMultipartFile parteImagenPng() {
        byte[] firmaPng = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0x0D, 0x49, 0x48, 0x44, 0x52};
        return new MockMultipartFile("archivo", "portada.png", "image/png", firmaPng);
    }
    @Test
    void adminCreaCategoriaUnicaYRechazaDuplicada() throws Exception {
        Cookie cookieAdmin = login(admin.getCorreo());
        mvc.perform(post("/admin/categorias").cookie(cookieAdmin).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Electrónica\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nombre").value("Electrónica"));
        mvc.perform(post("/admin/categorias").cookie(cookieAdmin).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"  electrónica  \"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void estudianteRecibe403EnAdminCategorias() throws Exception {
        Categoria libros = categorias.save(new Categoria("Libros"));
        Cookie cookieEst = login(vendedor.getCorreo());
        mvc.perform(post("/admin/categorias").cookie(cookieEst).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Ropa\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(patch("/admin/categorias/" + libros.getId()).cookie(cookieEst).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"activa\":false}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void condicionEnPublicacionCatalogoEdicionYDetalle() throws Exception {
        var categoria = categorias.save(new Categoria("Libros"));
        var cookie = login(vendedor.getCorreo());
        String base = """
                {"titulo":"Atlas","descripcion":"Geografía","categoriaId":%d,"cantidad":1,"precio":5000}
                """.formatted(categoria.getId()).strip();
        String datos = base.substring(0, base.length() - 1) + ",\"condicion\":\"USADO\"}";
        var parte = new MockMultipartFile("producto", "", MediaType.APPLICATION_JSON_VALUE, datos.getBytes(StandardCharsets.UTF_8));
        mvc.perform(multipart("/productos").file(parte).file(parteImagenPng()).cookie(cookie))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.condicion").value("USADO"));
        mvc.perform(get("/productos")).andExpect(jsonPath("$.contenido[0].condicion").value("USADO"));
        String ruta = "/productos/" + productos.findAll().get(0).getId();
        mvc.perform(put(ruta).cookie(cookie).contentType(MediaType.APPLICATION_JSON).content(datos.replace("USADO", "NUEVO")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.condicion").value("NUEVO"));
        mvc.perform(put(ruta).cookie(cookie).contentType(MediaType.APPLICATION_JSON).content(base))
                .andExpect(status().isOk()).andExpect(jsonPath("$.condicion").value("NUEVO"));
        mvc.perform(put(ruta).cookie(cookie).contentType(MediaType.APPLICATION_JSON).content(datos.replace("USADO", "OTRO")))
                .andExpect(status().is4xxClientError());
        mvc.perform(get(ruta)).andExpect(jsonPath("$.condicion").value("NUEVO"));
    }

    @Test
    void vendedorCreaProductoConImagenYFiltraPorCategoria() throws Exception {
        Categoria libros = categorias.save(new Categoria("Libros"));
        Categoria ropa = categorias.save(new Categoria("Ropa"));
        Cookie cookieVendedor = login(vendedor.getCorreo());

        mvc.perform(multipart("/productos")
                        .file(parteProducto("Cálculo de Stewart", "Edición 8", libros.getId(), "65000.00"))
                        .file(parteImagenPng())
                        .cookie(cookieVendedor))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estado").value("DISPONIBLE"))
                .andExpect(jsonPath("$.imagenes.length()").value(1));

        mvc.perform(get("/productos").param("categoria", libros.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido.length()").value(1));

        mvc.perform(get("/productos").param("categoria", ropa.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido.length()").value(0));
    }

    @Test
    void rechazaCreacionSinImagenOViaJson() throws Exception {
        Categoria libros = categorias.save(new Categoria("Libros"));
        Cookie cookieVendedor = login(vendedor.getCorreo());

        mvc.perform(multipart("/productos")
                        .file(parteProducto("Sin foto", "Desc", libros.getId(), "25000"))
                        .cookie(cookieVendedor))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value("La imagen principal es obligatoria"));

        MockMultipartFile vacio = new MockMultipartFile("archivo", "vacio.png", "image/png", new byte[0]);
        mvc.perform(multipart("/productos")
                        .file(parteProducto("Foto vacía", "Desc", libros.getId(), "25000"))
                        .file(vacio)
                        .cookie(cookieVendedor))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value("La imagen principal es obligatoria"));

        mvc.perform(post("/productos").cookie(cookieVendedor).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"titulo\":\"Json\",\"descripcion\":\"Desc\",\"categoriaId\":" + libros.getId() + ",\"cantidad\":1,\"precio\":25000}"))
                .andExpect(status().isUnsupportedMediaType());
    }

    @Test
    void verificarTitularidadReutilizable() {
        Categoria libros = categorias.save(new Categoria("Libros"));
        Producto p = productos.save(new Producto(vendedor.getId(), libros.getId(), "Libro Java", "Nuevo", new BigDecimal("50000.00")));
        assertTrue(productoService.esPropietario(p.getId(), vendedor.getId()));
        assertFalse(productoService.esPropietario(p.getId(), otroEstudiante.getId()));
        assertThrows(AccesoDenegado.class, () -> productoService.verificarPropietario(p.getId(), otroEstudiante));
        assertThrows(RecursoNoEncontrado.class, () -> productoService.verificarPropietario(99999L, vendedor));
    }
}
