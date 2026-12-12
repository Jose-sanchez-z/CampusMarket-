package com.campusmarket.demo;

import com.campusmarket.demo.auth.TokenRecuperacionRepository;
import com.campusmarket.demo.auth.TokenVerificacionRepository;
import com.campusmarket.demo.categoria.Categoria;
import com.campusmarket.demo.categoria.CategoriaRepository;
import com.campusmarket.demo.interes.InteresRepository;
import com.campusmarket.demo.perfil.ContactoRepository;
import com.campusmarket.demo.producto.DescuentoRepository;
import com.campusmarket.demo.producto.Producto;
import com.campusmarket.demo.producto.ProductoRepository;
import com.campusmarket.demo.sesion.SesionRepository;
import com.campusmarket.demo.sesion.Usuario;
import com.campusmarket.demo.sesion.UsuarioRepository;
import com.campusmarket.demo.venta.CalificacionRepository;
import com.campusmarket.demo.venta.VentaRepository;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.concurrent.atomic.AtomicInteger;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * S4-T09 · Base de las pruebas negativas de seguridad.
 * Cada prueba usa correos e IP propios: el limitador de intentos vive en memoria y se comparte entre pruebas.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
abstract class SeguridadBase {

    static final String CLAVE = "Clave123!";
    private static final AtomicInteger SEQ = new AtomicInteger(1);

    @Autowired protected MockMvc mvc;
    @Autowired protected UsuarioRepository usuarios;
    @Autowired protected SesionRepository sesiones;
    @Autowired protected CategoriaRepository categorias;
    @Autowired protected ProductoRepository productos;
    @Autowired protected DescuentoRepository descuentos;
    @Autowired protected ContactoRepository contactos;
    @Autowired protected InteresRepository intereses;
    @Autowired protected VentaRepository ventas;
    @Autowired protected CalificacionRepository calificaciones;
    @Autowired protected TokenVerificacionRepository tokensVerificacion;
    @Autowired protected TokenRecuperacionRepository tokensRecuperacion;
    @Autowired protected PasswordEncoder encoder;
    @MockitoBean protected JavaMailSender mailSender; // nunca se envían correos reales

    protected Categoria categoria;

    @BeforeEach
    void prepararBase() {
        limpiarTodo();
        categoria = categorias.save(new Categoria("Libros"));
    }

    /** No dejar datos: otras clases de prueba (p. ej. CategoriaProductoTest) comparten la misma base H2. */
    @AfterEach
    void dejarBaseLimpia() {
        limpiarTodo();
    }

    private void limpiarTodo() {
        calificaciones.deleteAll();
        ventas.deleteAll();
        intereses.deleteAll();
        contactos.deleteAll();
        descuentos.deleteAll();
        productos.deleteAll();
        categorias.deleteAll();
        tokensVerificacion.deleteAll();
        tokensRecuperacion.deleteAll();
        sesiones.deleteAll();
        usuarios.deleteAll();
    }

    protected static int siguiente() { return SEQ.getAndIncrement(); }

    /** IP única por llamada: evita contaminar el limitador entre pruebas. */
    protected static String ipNueva() { return "10.9." + (siguiente() % 250) + "." + (siguiente() % 250); }

    protected Usuario usuario(String correo, String rol, String estado) {
        Usuario u = new Usuario();
        u.setCorreo(correo);
        u.setNombre("Test " + correo);
        u.setEstado(estado);
        u.setRol(rol);
        u.setPasswordHash(encoder.encode(CLAVE));
        return usuarios.save(u);
    }

    protected Usuario estudiante(String prefijo) {
        return usuario(prefijo + siguiente() + "@uni.edu", "ESTUDIANTE", "ACTIVA");
    }

    protected Usuario admin() {
        return usuario("admin" + siguiente() + "@uni.edu", "ADMIN", "ACTIVA");
    }

    protected Cookie login(Usuario u) throws Exception {
        return mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .with(r -> { r.setRemoteAddr(ipNueva()); return r; })
                        .content("{\"correo\":\"" + u.getCorreo() + "\",\"password\":\"" + CLAVE + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getCookie("CM_SESION");
    }

    protected Producto producto(Usuario vendedor, String titulo) {
        return productos.save(new Producto(vendedor.getId(), categoria.getId(), titulo, "Descripción",
                new BigDecimal("30000.00")));
    }

    /** Una respuesta de rechazo válida para recursos ajenos: nunca un 2xx. 403 (prohíbe) o 404 (oculta). */
    protected static boolean esRechazoDeAjeno(int estado) { return estado == 403 || estado == 404; }
}
