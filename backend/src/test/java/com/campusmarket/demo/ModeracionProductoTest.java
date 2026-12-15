package com.campusmarket.demo;

import com.campusmarket.demo.categoria.Categoria;
import com.campusmarket.demo.categoria.CategoriaRepository;
import com.campusmarket.demo.producto.ImagenProductoRepository;
import com.campusmarket.demo.producto.Producto;
import com.campusmarket.demo.producto.ProductoRepository;
import com.campusmarket.demo.sesion.SesionRepository;
import com.campusmarket.demo.sesion.Usuario;
import com.campusmarket.demo.sesion.UsuarioRepository;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ModeracionProductoTest {

    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired SesionRepository sesiones;
    @Autowired CategoriaRepository categorias;
    @Autowired ProductoRepository productos;
    @Autowired ImagenProductoRepository imagenes;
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

    private Producto publicarLibro(String titulo) {
        Categoria categoria = categorias.save(new Categoria("Libros"));
        return productos.save(new Producto(vendedor.getId(), categoria.getId(), titulo, "Nuevo", new BigDecimal("50000.00")));
    }

    private static final String MODERACION = "/admin/productos/{id}/estado";
    private static final String INACTIVAR = "{\"estado\":\"INACTIVO\"}";

    @Test
    void adminDesactivaPublicacionAjenaYDesapareceDelCatalogoYLaBusqueda() throws Exception {
        Producto libro = publicarLibro("Manual de álgebra");
        Producto otro = productos.save(new Producto(vendedor.getId(), libro.getCategoriaId(),
                "Manual de física", "Nuevo", new BigDecimal("45000.00")));
        mvc.perform(get("/productos").param("busqueda", "Manual"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElementos").value(2));

        Cookie cookie = login(admin.getCorreo());
        for (int intento = 0; intento < 2; intento++) {
            mvc.perform(patch(MODERACION, libro.getId()).cookie(cookie)
                            .contentType(MediaType.APPLICATION_JSON).content(INACTIVAR))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("INACTIVO"));
        }
        assertEquals("INACTIVO", productos.findById(libro.getId()).orElseThrow().getEstado());
        mvc.perform(get("/productos")).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(1))
                .andExpect(jsonPath("$.contenido[0].id").value(otro.getId()));
        mvc.perform(get("/productos").param("busqueda", "álgebra")).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(0));
    }

    @Test
    void soloLaVentaPuedeMarcarVendidoYSoloElAdminPuedeReactivarLoModerado() throws Exception {
        Producto libro = publicarLibro("Álgebra");
        Cookie propietario = login(vendedor.getCorreo());
        Cookie administrador = login(admin.getCorreo());
        String propia = "/productos/{id}/estado";
        String disponible = "{\"estado\":\"DISPONIBLE\"}";
        mvc.perform(patch(propia, libro.getId()).cookie(propietario).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"estado\":\"VENDIDO\"}"))
                .andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.codigo").value("TRANSICION_INVALIDA"));
        mvc.perform(patch(MODERACION, libro.getId()).cookie(administrador).contentType(MediaType.APPLICATION_JSON)
                        .content(disponible))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.codigo").value("PRODUCTO_NO_MODERADO"));
        mvc.perform(patch(MODERACION, libro.getId()).cookie(administrador).contentType(MediaType.APPLICATION_JSON)
                        .content(INACTIVAR)).andExpect(status().isOk()).andExpect(jsonPath("$.moderado").value(true));
        mvc.perform(patch(propia, libro.getId()).cookie(propietario).contentType(MediaType.APPLICATION_JSON)
                        .content(disponible))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.codigo").value("PRODUCTO_MODERADO"));
        mvc.perform(get("/admin/productos").cookie(administrador).param("estado", "INACTIVO").param("busqueda", "ÁLG"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.contenido[0].id").value(libro.getId()));
        mvc.perform(get("/admin/productos").cookie(propietario)).andExpect(status().isForbidden());
        mvc.perform(patch(MODERACION, libro.getId()).cookie(administrador).contentType(MediaType.APPLICATION_JSON)
                        .content(disponible)).andExpect(status().isOk()).andExpect(jsonPath("$.moderado").value(false))
                .andExpect(jsonPath("$.cantidad").value(1));
        mvc.perform(get("/productos/{id}", libro.getId())).andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("DISPONIBLE"));
    }

    @Test
    void moderacionExigeSesionAdminInclusoSiElEstudianteEsPropietario() throws Exception {
        Producto libro = publicarLibro("Manual");
        mvc.perform(patch(MODERACION, libro.getId()).contentType(MediaType.APPLICATION_JSON).content(INACTIVAR))
                .andExpect(status().isUnauthorized());
        for (Usuario estudiante : new Usuario[]{otroEstudiante, vendedor}) {
            mvc.perform(patch(MODERACION, libro.getId()).cookie(login(estudiante.getCorreo()))
                            .contentType(MediaType.APPLICATION_JSON).content(INACTIVAR))
                    .andExpect(status().isForbidden());
        }
        assertEquals("DISPONIBLE", productos.findById(libro.getId()).orElseThrow().getEstado());
    }

    @Test
    void moderacionRechazaOtroEstadoProductoInexistenteYVentaFinalizada() throws Exception {
        Producto libro = publicarLibro("Manual");
        Cookie cookie = login(admin.getCorreo());
        mvc.perform(patch(MODERACION, libro.getId()).cookie(cookie).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"estado\":\"VENDIDO\"}"))
                .andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.codigo").value("ESTADO_INVALIDO"));
        assertEquals("DISPONIBLE", productos.findById(libro.getId()).orElseThrow().getEstado());
        mvc.perform(patch(MODERACION, 99999L).cookie(cookie).contentType(MediaType.APPLICATION_JSON).content(INACTIVAR))
                .andExpect(status().isNotFound());
        libro.setEstado(Producto.ESTADO_VENDIDO);
        productos.save(libro);
        mvc.perform(patch(MODERACION, libro.getId()).cookie(cookie).contentType(MediaType.APPLICATION_JSON).content(INACTIVAR))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.codigo").value("PRODUCTO_YA_VENDIDO"));
        assertEquals("VENDIDO", productos.findById(libro.getId()).orElseThrow().getEstado());
    }

}
