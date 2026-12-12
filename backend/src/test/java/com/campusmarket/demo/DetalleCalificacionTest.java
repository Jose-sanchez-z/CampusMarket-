package com.campusmarket.demo;

import com.campusmarket.demo.categoria.Categoria;
import com.campusmarket.demo.categoria.CategoriaRepository;
import com.campusmarket.demo.perfil.Contacto;
import com.campusmarket.demo.perfil.ContactoRepository;
import com.campusmarket.demo.producto.Producto;
import com.campusmarket.demo.producto.ProductoRepository;
import com.campusmarket.demo.sesion.SesionRepository;
import com.campusmarket.demo.sesion.Usuario;
import com.campusmarket.demo.sesion.UsuarioRepository;
import com.campusmarket.demo.venta.CalificacionRepository;
import com.campusmarket.demo.interes.Interes;
import com.campusmarket.demo.interes.InteresRepository;
import com.campusmarket.demo.venta.Venta;
import com.campusmarket.demo.venta.VentaRepository;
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
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DetalleCalificacionTest {

    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired SesionRepository sesiones;
    @Autowired CategoriaRepository categorias;
    @Autowired ProductoRepository productos;
    @Autowired ContactoRepository contactos;
    @Autowired InteresRepository intereses;
    @Autowired VentaRepository ventas;
    @Autowired CalificacionRepository calificaciones;
    @Autowired PasswordEncoder encoder;

    private Usuario vendedor;
    private Usuario comprador;
    private Usuario tercero;
    private Categoria cat;

    @BeforeEach
    void preparar() {
        calificaciones.deleteAll();
        ventas.deleteAll();
        intereses.deleteAll();
        contactos.deleteAll();
        productos.deleteAll();
        categorias.deleteAll();
        sesiones.deleteAll();
        usuarios.deleteAll();

        vendedor = crearUsuario("vend@uni.edu", "Camila Vendedora");
        comprador = crearUsuario("comp@uni.edu", "Mateo Comprador");
        tercero = crearUsuario("otro@uni.edu", "Sara Tercera");
        cat = categorias.save(new Categoria("Tecnología"));

        contactos.save(new Contacto(vendedor.getId(), "WHATSAPP", "3001112233", true));
        contactos.save(new Contacto(vendedor.getId(), "TELEGRAM", "@camila_priv", false));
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
    @Test
    void dosCalificacionesSimultaneasDanUnaCreacionYUnConflicto() throws Exception {
        Producto producto = new Producto(vendedor.getId(), cat.getId(), "Libro", "Nuevo", BigDecimal.TEN);
        producto.setEstado(Producto.ESTADO_VENDIDO);
        productos.save(producto);
        Venta venta = ventas.save(new Venta(producto.getId(), comprador.getId(), vendedor.getId()));
        Cookie cookie = login(comprador.getCorreo());
        var inicio = new CyclicBarrier(2);
        Callable<Integer> calificar = () -> {
            inicio.await(10, TimeUnit.SECONDS);
            var respuesta = mvc.perform(post("/ventas/{id}/calificacion", venta.getId()).cookie(cookie)
                    .contentType(MediaType.APPLICATION_JSON).content("{\"estrellas\":5}"));
            int estado = respuesta.andReturn().getResponse().getStatus();
            if (estado == 409) respuesta.andExpect(jsonPath("$.codigo").value("CALIFICACION_DUPLICADA"));
            return estado;
        };
        var ejecutor = Executors.newFixedThreadPool(2);
        try {
            var primera = ejecutor.submit(calificar);
            var segunda = ejecutor.submit(calificar);
            var estados = List.of(primera.get(20, TimeUnit.SECONDS), segunda.get(20, TimeUnit.SECONDS));
            assertEquals(List.of(201, 409), estados.stream().sorted().toList());
            assertEquals(1, calificaciones.count());
        } finally {
            ejecutor.shutdownNow();
        }
    }

    @Test
    void detalleOcultaContactosSinSesionYExponeSoloPublicosConSesion() throws Exception {
        Producto p = productos.save(new Producto(
                vendedor.getId(), cat.getId(), "Audífonos Sony", "Cancelación de ruido", new BigDecimal("250000.00")));
        intereses.save(new Interes(p.getId(), comprador.getId()));

        // Sin sesión: contactosPublicos vacío y flags en false
        mvc.perform(get("/productos/" + p.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contactosPublicos.length()").value(0))
                .andExpect(jsonPath("$.esPropietario").value(false))
                .andExpect(jsonPath("$.yaMostreInteres").value(false));

        // Con sesión del comprador: solo aparece WHATSAPP público, nunca TELEGRAM privado, y yaMostreInteres=true
        Cookie cookieComp = login(comprador.getCorreo());
        mvc.perform(get("/productos/" + p.getId()).cookie(cookieComp))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contactosPublicos.length()").value(1))
                .andExpect(jsonPath("$.contactosPublicos[0].tipo").value("WHATSAPP"))
                .andExpect(jsonPath("$.contactosPublicos[0].valor").value("3001112233"))
                .andExpect(jsonPath("$.esPropietario").value(false))
                .andExpect(jsonPath("$.yaMostreInteres").value(true));

        // Con sesión del dueño: esPropietario=true
        Cookie cookieDueno = login(vendedor.getCorreo());
        mvc.perform(get("/productos/" + p.getId()).cookie(cookieDueno))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.esPropietario").value(true));
    }

    @Test
    void visibilidadSegunEstadoDisponibleVendidoEInactivo() throws Exception {
        Producto inactivo = new Producto(vendedor.getId(), cat.getId(), "Oculto", "Desc", new BigDecimal("10000.00"));
        inactivo.setEstado(Producto.ESTADO_INACTIVO);
        inactivo = productos.save(inactivo);

        Producto vendido = new Producto(vendedor.getId(), cat.getId(), "Vendido", "Desc", new BigDecimal("20000.00"));
        vendido.setEstado(Producto.ESTADO_VENDIDO);
        vendido = productos.save(vendido);

        // INACTIVO devuelve 404 a público y terceros, pero 200 al dueño
        mvc.perform(get("/productos/" + inactivo.getId())).andExpect(status().isNotFound());
        mvc.perform(get("/productos/" + inactivo.getId()).cookie(login(tercero.getCorreo()))).andExpect(status().isNotFound());
        mvc.perform(get("/productos/" + inactivo.getId()).cookie(login(vendedor.getCorreo()))).andExpect(status().isOk());

        // VENDIDO es visible para todos
        mvc.perform(get("/productos/" + vendido.getId())).andExpect(status().isOk());
    }

    @Test
    void calificacionUnicaPorCompradorYValidaciones() throws Exception {
        Producto p = new Producto(vendedor.getId(), cat.getId(), "Teclado Mecánico", "Switches red", new BigDecimal("180000.00"));
        p.setEstado(Producto.ESTADO_VENDIDO);
        p = productos.save(p);
        Venta v = ventas.save(new Venta(p.getId(), comprador.getId(), vendedor.getId()));

        Cookie cookieComp = login(comprador.getCorreo());
        Cookie cookieVend = login(vendedor.getCorreo());
        Cookie cookieTercero = login(tercero.getCorreo());

        // Sin sesión -> 401
        mvc.perform(post("/ventas/" + v.getId() + "/calificacion")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"estrellas\":5}"))
                .andExpect(status().isUnauthorized());

        // Vendedor o tercero -> 403
        mvc.perform(post("/ventas/" + v.getId() + "/calificacion").cookie(cookieVend)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"estrellas\":5}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/ventas/" + v.getId() + "/calificacion").cookie(cookieTercero)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"estrellas\":5}"))
                .andExpect(status().isForbidden());

        // Venta inexistente -> 404
        mvc.perform(post("/ventas/999999/calificacion").cookie(cookieComp)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"estrellas\":5}"))
                .andExpect(status().isNotFound());

        // Estrellas fuera de 1..5 o comentario > 500 chars -> 422
        mvc.perform(post("/ventas/" + v.getId() + "/calificacion").cookie(cookieComp)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"estrellas\":6}"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("ESTRELLAS_INVALIDAS"));

        String largo = "a".repeat(501);
        mvc.perform(post("/ventas/" + v.getId() + "/calificacion").cookie(cookieComp)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"estrellas\":4,\"comentario\":\"" + largo + "\"}"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("COMENTARIO_MUY_LARGO"));

        // Calificación válida -> 201 Created
        mvc.perform(post("/ventas/" + v.getId() + "/calificacion").cookie(cookieComp)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"estrellas\":5,\"comentario\":\"Excelente vendedor, entrega puntual\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estrellas").value(5))
                .andExpect(jsonPath("$.comentario").value("Excelente vendedor, entrega puntual"));

        // Segunda calificación sobre la misma venta -> 409 CALIFICACION_DUPLICADA
        mvc.perform(post("/ventas/" + v.getId() + "/calificacion").cookie(cookieComp)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"estrellas\":4}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("CALIFICACION_DUPLICADA"));

        // El detalle del producto refleja miVenta.calificada = true para el comprador
        mvc.perform(get("/productos/" + p.getId()).cookie(cookieComp))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.miVenta.id").value(v.getId()))
                .andExpect(jsonPath("$.miVenta.calificada").value(true))
                .andExpect(jsonPath("$.miVenta.estrellas").value(5));
    }
}