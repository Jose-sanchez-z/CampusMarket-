package com.campusmarket.demo;

import com.campusmarket.demo.categoria.Categoria;
import com.campusmarket.demo.categoria.CategoriaRepository;
import com.campusmarket.demo.interes.Interes;
import com.campusmarket.demo.interes.InteresRepository;
import com.campusmarket.demo.producto.DescuentoRepository;
import com.campusmarket.demo.producto.Producto;
import com.campusmarket.demo.producto.ProductoRepository;
import com.campusmarket.demo.sesion.SesionRepository;
import com.campusmarket.demo.sesion.Usuario;
import com.campusmarket.demo.sesion.UsuarioRepository;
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
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** S3-T10 · HU-13: venta atómica y autorización (CA-13-01, CA-13-02). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class VentaContratoTest {

    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired SesionRepository sesiones;
    @Autowired CategoriaRepository categorias;
    @Autowired ProductoRepository productos;
    @Autowired DescuentoRepository descuentos;
    @Autowired InteresRepository intereses;
    @Autowired VentaRepository ventas;
    @Autowired PasswordEncoder encoder;

    Usuario vendedor, luis, marta, sinInteres, ajeno;
    Cookie cVendedor, cAjeno;
    Producto producto;

    @BeforeEach
    void datos() throws Exception {
        ventas.deleteAll();
        intereses.deleteAll();
        descuentos.deleteAll();
        productos.deleteAll();
        categorias.deleteAll();
        sesiones.deleteAll();
        usuarios.deleteAll();

        vendedor = usuario("vendedor@uni.edu", "Ana Vendedora");
        luis = usuario("luis@uni.edu", "Luis Comprador");
        marta = usuario("marta@uni.edu", "Marta Compradora");
        sinInteres = usuario("sin@uni.edu", "Sin Interes");
        ajeno = usuario("ajeno@uni.edu", "Otro Vendedor");
        cVendedor = login("vendedor@uni.edu");
        cAjeno = login("ajeno@uni.edu");

        Categoria cat = categorias.save(new Categoria("Libros"));
        producto = productos.save(new Producto(vendedor.getId(), cat.getId(), "Cálculo", "Buen estado", new BigDecimal("30000.00")));
        intereses.save(new Interes(producto.getId(), luis.getId()));
        intereses.save(new Interes(producto.getId(), marta.getId()));
    }

    private Usuario usuario(String correo, String nombre) {
        Usuario u = new Usuario();
        u.setCorreo(correo);
        u.setNombre(nombre);
        u.setEstado("ACTIVA");
        u.setRol("ESTUDIANTE");
        u.setPasswordHash(encoder.encode("Clave123!"));
        return usuarios.save(u);
    }

    private Cookie login(String correo) throws Exception {
        return mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"correo\":\"" + correo + "\",\"password\":\"Clave123!\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getCookie("CM_SESION");
    }

    private ResultActions vender(Long productoId, Cookie cookie, String cuerpo) throws Exception {
        return mvc.perform(post("/productos/" + productoId + "/venta").cookie(cookie)
                .contentType(MediaType.APPLICATION_JSON).content(cuerpo));
    }

    private ResultActions venderA(Usuario comprador) throws Exception {
        return vender(producto.getId(), cVendedor, "{\"compradorId\":" + comprador.getId() + "}");
    }

    private String estadoDelProducto() {
        return productos.findById(producto.getId()).orElseThrow().getEstado();
    }

    // ------------------------------------------------------------ sesión

    @Test
    void sinSesionDa401() throws Exception {
        mvc.perform(post("/productos/" + producto.getId() + "/venta").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"compradorId\":" + luis.getId() + "}"))
                .andExpect(status().isUnauthorized());
        assertEquals(0, ventas.count());
    }

    // ------------------------------------------------------------ venta válida

    @Test // CA-13-01
    void ventaValidaCreaUnaFilaYMarcaElProductoVendido() throws Exception {
        venderA(luis)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.ventaId").isNumber())
                .andExpect(jsonPath("$.productoId").value(producto.getId()))
                .andExpect(jsonPath("$.compradorId").value(luis.getId()))
                .andExpect(jsonPath("$.vendedorId").value(vendedor.getId()))
                .andExpect(jsonPath("$.fecha").isNotEmpty());

        assertEquals(1, ventas.count());
        Venta venta = ventas.findAll().get(0);
        assertEquals(producto.getId(), venta.getProductoId());
        assertEquals(luis.getId(), venta.getCompradorId());
        assertEquals(vendedor.getId(), venta.getVendedorId());
        assertEquals(Producto.ESTADO_VENDIDO, estadoDelProducto());
    }

    @Test
    void losDemasInteresadosSeConservanSinCambios() throws Exception {
        venderA(luis).andExpect(status().isCreated());

        assertEquals(2, intereses.count());
        assertTrue(intereses.existsByProductoIdAndCompradorId(producto.getId(), luis.getId()));
        assertTrue(intereses.existsByProductoIdAndCompradorId(producto.getId(), marta.getId()));
    }

    @Test
    void elVendedorSaleDeLaSesionNoDelCuerpo() throws Exception {
        vender(producto.getId(), cVendedor,
                "{\"compradorId\":" + luis.getId() + ",\"vendedorId\":" + ajeno.getId() + "}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.vendedorId").value(vendedor.getId()));
    }

    // ------------------------------------------------------------ CA-13-02: no se vende dos veces

    @Test // CA-13-02
    void segundaVentaDelMismoProductoDa409YSigueHabiendoUnaSolaFila() throws Exception {
        venderA(luis).andExpect(status().isCreated());

        venderA(marta)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("PRODUCTO_YA_VENDIDO"));

        assertEquals(1, ventas.count());
        assertEquals(luis.getId(), ventas.findAll().get(0).getCompradorId());
    }

    // ------------------------------------------------------------ validaciones

    @Test
    void compradorSinInteresDa422YNoVendeNada() throws Exception {
        venderA(sinInteres)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value("COMPRADOR_SIN_INTERES"));

        assertEquals(0, ventas.count());
        assertEquals(Producto.ESTADO_DISPONIBLE, estadoDelProducto());
    }

    @Test
    void compradorIgualAlVendedorDa422() throws Exception {
        intereses.save(new Interes(producto.getId(), vendedor.getId()));   // aunque hubiera un interés, no vale

        venderA(vendedor)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value("COMPRADOR_INVALIDO"));

        assertEquals(0, ventas.count());
        assertEquals(Producto.ESTADO_DISPONIBLE, estadoDelProducto());
    }

    @Test
    void compradorAusenteDa422() throws Exception {
        for (String cuerpo : List.of("{}", "{\"compradorId\":null}")) {
            vender(producto.getId(), cVendedor, cuerpo)
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(jsonPath("$.codigo").value("COMPRADOR_INVALIDO"));
        }
        assertEquals(0, ventas.count());
    }

    @Test
    void cuerpoInvalidoOIdNoNumericoDa400() throws Exception {
        vender(producto.getId(), cVendedor, "{\"compradorId\":\"abc\"}").andExpect(status().isBadRequest());
        vender(producto.getId(), cVendedor, "no es json").andExpect(status().isBadRequest());
        mvc.perform(post("/productos/abc/venta").cookie(cVendedor).contentType(MediaType.APPLICATION_JSON)
                .content("{\"compradorId\":1}")).andExpect(status().isBadRequest());
    }

    @Test
    void productoInactivoDa409ProductoNoDisponible() throws Exception {
        producto.setEstado(Producto.ESTADO_INACTIVO);
        productos.save(producto);

        venderA(luis)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("PRODUCTO_NO_DISPONIBLE"));

        assertEquals(0, ventas.count());
        assertEquals(Producto.ESTADO_INACTIVO, estadoDelProducto());
    }

    @Test
    void unUsuarioAjenoAlProductoRecibe404YNoVendeNada() throws Exception {
        vender(producto.getId(), cAjeno, "{\"compradorId\":" + luis.getId() + "}")
                .andExpect(status().isNotFound());
        vender(999999L, cVendedor, "{\"compradorId\":" + luis.getId() + "}")
                .andExpect(status().isNotFound());

        assertEquals(0, ventas.count());
        assertEquals(Producto.ESTADO_DISPONIBLE, estadoDelProducto());
    }

    // ------------------------------------------------------------ concurrencia

    private ResultActions venderUnidades(Usuario comprador, int unidades) throws Exception {
        return vender(producto.getId(), cVendedor,
                "{\"compradorId\":" + comprador.getId() + ",\"cantidad\":" + unidades + "}");
    }

    @Test
    void ventasParcialesConHistorialYCalificacionIndependiente() throws Exception {
        producto.setCantidad(3);
        productos.save(producto);
        vender(producto.getId(), cVendedor, "{\"compradorId\":" + luis.getId() + ",\"cantidad\":1.9}")
                .andExpect(status().isBadRequest());
        venderUnidades(luis, 0).andExpect(status().isUnprocessableContent());
        venderUnidades(luis, 4).andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("CANTIDAD_INSUFICIENTE"));
        venderUnidades(luis, 2).andExpect(status().isCreated())
                .andExpect(jsonPath("$.cantidad").value(2)).andExpect(jsonPath("$.cantidadRestante").value(1));
        assertEquals(Producto.ESTADO_DISPONIBLE, estadoDelProducto());
        venderA(luis).andExpect(status().isConflict()).andExpect(jsonPath("$.codigo").value("COMPRADOR_YA_COMPRO"));
        Cookie comprador = login(luis.getCorreo());
        Long id = ventas.findAll().get(0).getId();
        mvc.perform(post("/ventas/" + id + "/calificacion").cookie(comprador)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"estrellas\":5,\"comentario\":\"Excelente\"}"))
                .andExpect(status().isCreated());
        mvc.perform(get("/ventas/mis-compras").cookie(comprador))
                .andExpect(jsonPath("$[0].cantidad").value(2)).andExpect(jsonPath("$[0].calificada").value(true));
        mvc.perform(get("/productos/compras").cookie(comprador)).andExpect(jsonPath("$[0].cantidad").value(2));
        venderA(marta).andExpect(status().isCreated()).andExpect(jsonPath("$.cantidadRestante").value(0));
        assertEquals(Producto.ESTADO_VENDIDO, estadoDelProducto());
        mvc.perform(get("/productos/" + producto.getId()).cookie(comprador))
                .andExpect(jsonPath("$.miVenta.id").value(id)).andExpect(jsonPath("$.miVenta.calificada").value(true));
        mvc.perform(get("/productos/" + producto.getId()).cookie(login(marta.getCorreo())))
                .andExpect(jsonPath("$.miVenta.cantidad").value(1)).andExpect(jsonPath("$.miVenta.calificada").value(false));
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.CsvSource({"1,1", "3,2"})
    void dosSolicitudesSimultaneasTerminanConUnaSolaVenta(int stock, int unidades) throws Exception {
        producto.setCantidad(stock);
        productos.save(producto);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch listos = new CountDownLatch(2);
        CountDownLatch salida = new CountDownLatch(1);
        List<Usuario> compradores = List.of(luis, marta);
        List<Future<Integer>> resultados = new ArrayList<>();
        try {
            for (Usuario comprador : compradores) {
                resultados.add(pool.submit(() -> {
                    listos.countDown();
                    salida.await();   // las dos disparan a la vez
                    return venderUnidades(comprador, unidades).andReturn().getResponse().getStatus();
                }));
            }
            listos.await();
            salida.countDown();

            int creadas = 0, conflictos = 0;
            for (Future<Integer> f : resultados) {
                int estado = f.get(30, TimeUnit.SECONDS);
                if (estado == 201) creadas++;
                else if (estado == 409) conflictos++;
                else fail("Estado inesperado: " + estado);
            }
            assertEquals(1, creadas, "Exactamente una solicitud debe vender");
            assertEquals(1, conflictos);
        } finally {
            pool.shutdownNow();
        }
        assertEquals(1, ventas.count());
        assertEquals(stock - unidades, productos.findById(producto.getId()).orElseThrow().getCantidad());
        assertEquals(stock == unidades ? Producto.ESTADO_VENDIDO : Producto.ESTADO_DISPONIBLE, estadoDelProducto());
    }
}
