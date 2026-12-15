package com.campusmarket.demo;

import com.campusmarket.demo.auth.EmailService;
import com.campusmarket.demo.interes.Interes;
import com.campusmarket.demo.producto.*;
import com.campusmarket.demo.sesion.Usuario;
import com.campusmarket.demo.venta.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class CaducidadTest extends SeguridadBase {
    @Autowired CaducidadService vigencia;
    @Autowired ProductoService servicio;
    @Autowired VentaService servicioVenta;
    @Autowired JdbcTemplate sql;
    @MockitoBean EmailService correo;
    Usuario vendedor;
    Producto p;

    @BeforeEach void preparar() {
        vendedor = estudiante("v");
        p = producto(vendedor, "Libro");
    }

    void envejecer(Producto producto, int dias) {
        sql.update("update productos set fecha_renovacion=? where id=?",
                Instant.now().minus(dias, ChronoUnit.DAYS), producto.getId());
    }

    Producto actual() { return productos.findById(p.getId()).orElseThrow(); }

    @Test void soloDisponiblesYVisibilidad() throws Exception {
        var retirado = producto(vendedor, "Retirado");
        retirado.setEstado("INACTIVO");
        productos.save(retirado);
        var vendido = producto(vendedor, "Vendido");
        vendido.descontar(1);
        productos.save(vendido);
        envejecer(retirado, 80);
        envejecer(vendido, 90);
        assertEquals(0, vigencia.expirarVencidos());
        var sesion = login(vendedor);
        mvc.perform(get("/productos")).andExpect(jsonPath("$.contenido[0].fechaCaducidad").value(nullValue()));
        mvc.perform(get("/productos/" + p.getId())).andExpect(jsonPath("$.fechaCaducidad").value(nullValue()));
        mvc.perform(get("/productos/mios").cookie(sesion)).andExpect(jsonPath("$[0].fechaCaducidad").isNotEmpty());
        envejecer(p, 61);
        String ruta = "/admin/productos/caducidad/ejecutar";
        mvc.perform(post(ruta).cookie(sesion)).andExpect(status().isForbidden());
        mvc.perform(post(ruta).cookie(login(admin()))).andExpect(status().isOk())
                .andExpect(jsonPath("$.caducados").value(1)).andExpect(jsonPath("$.avisos").value(0));
        mvc.perform(get("/productos")).andExpect(jsonPath("$.totalElementos").value(0));
        mvc.perform(get("/productos/" + p.getId()).cookie(sesion)).andExpect(jsonPath("$.caducado").value(true))
                .andExpect(jsonPath("$.estado").value("INACTIVO")).andExpect(jsonPath("$.fechaCaducidad").isNotEmpty());
        assertEquals(1, actual().getCantidad());
        mvc.perform(post("/productos/" + vendido.getId() + "/renovar").cookie(sesion)).andExpect(status().is(422));
        mvc.perform(post("/productos/" + retirado.getId() + "/renovar").cookie(sesion)).andExpect(status().is(422));
    }

    @Test void renovacionVentaYModeracion() throws Exception {
        var sesion = login(vendedor);
        String ruta = "/productos/" + p.getId() + "/renovar";
        mvc.perform(post(ruta)).andExpect(status().isUnauthorized());
        mvc.perform(post(ruta).cookie(login(estudiante("otro")))).andExpect(status().isForbidden());
        mvc.perform(post(ruta).cookie(sesion)).andExpect(status().isOk()).andExpect(jsonPath("$.fechaCaducidad").isNotEmpty());
        envejecer(p, 70);
        vigencia.expirarVencidos();
        mvc.perform(post("/productos/" + p.getId() + "/venta").cookie(sesion).contentType("application/json")
                .content("{\"compradorId\":123}")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensaje").value(containsString("renueva")));
        mvc.perform(post(ruta).cookie(sesion)).andExpect(jsonPath("$.estado").value("DISPONIBLE"))
                .andExpect(jsonPath("$.caducado").value(false));
        envejecer(p, 70);
        vigencia.expirarVencidos();
        servicio.cambiarEstado(p.getId(), vendedor, "DISPONIBLE");
        assertFalse(actual().isCaducado());
        envejecer(p, 70);
        vigencia.expirarVencidos();
        Long admin = admin().getId();
        servicio.moderar(p.getId(), "INACTIVO", null, admin);
        assertFalse(actual().isCaducado());
        assertTrue(actual().isModerado());
        mvc.perform(post(ruta).cookie(sesion)).andExpect(status().is(422));
        servicio.moderar(p.getId(), "DISPONIBLE", null, admin);
        assertEquals(0, vigencia.expirarVencidos());
    }

    @Test void movimientosYReenvio() {
        envejecer(p, 54);
        assertEquals(1, vigencia.enviarAvisos());
        assertEquals(0, vigencia.enviarAvisos());
        servicio.renovar(p.getId(), vendedor);
        assertNull(actual().getAvisoCaducidadEn());
        envejecer(p, 54);
        assertEquals(1, vigencia.enviarAvisos());
        verify(correo, times(2)).avisarCaducidad(vendedor.getCorreo(), vendedor.getNombre(), "Libro", 6,
                "http://localhost:5173/panel-vendedor/" + p.getId());
        servicio.editar(p.getId(), vendedor, "Libro 2", p.getDescripcion(), categoria.getId(), p.getPrecio(), 2, null);
        assertNull(actual().getAvisoCaducidadEn());
        assertEquals(0, vigencia.enviarAvisos());
        envejecer(p, 61);
        servicio.aplicarDescuento(p.getId(), vendedor, 10);
        assertEquals(0, vigencia.expirarVencidos());
        envejecer(p, 61);
        servicio.eliminarDescuento(p.getId(), vendedor);
        assertEquals(0, vigencia.expirarVencidos());
    }

    @Test void falloAislado() {
        envejecer(p, 58);
        envejecer(producto(vendedor, "Otro"), 55);
        doThrow(new IllegalStateException()).doNothing().when(correo)
                .avisarCaducidad(anyString(), anyString(), eq("Libro"), anyLong(), anyString());
        assertEquals(1, vigencia.enviarAvisos());
        assertNull(actual().getAvisoCaducidadEn());
        assertEquals(1, vigencia.enviarAvisos());
        assertNotNull(actual().getAvisoCaducidadEn());
    }

    @Test void ventaYExpiracionConcurrentes() throws Exception {
        var comprador = estudiante("c");
        intereses.save(new Interes(p.getId(), comprador.getId()));
        envejecer(p, 65);
        var inicio = new CyclicBarrier(2);
        var pool = Executors.newFixedThreadPool(2);
        try {
            var expirar = pool.submit(() -> { inicio.await(); return vigencia.expirarVencidos(); });
            var vender = pool.submit(() -> {
                inicio.await();
                try {
                    servicioVenta.vender(p.getId(), vendedor, comprador.getId(), 1);
                    return true;
                } catch (VentaException e) {
                    assertEquals("PRODUCTO_NO_DISPONIBLE", e.getCodigo());
                    return false;
                }
            });
            boolean vendido = vender.get(10, TimeUnit.SECONDS);
            assertEquals(vendido ? 0 : 1, expirar.get(10, TimeUnit.SECONDS));
            assertEquals(vendido ? "VENDIDO" : "INACTIVO", actual().getEstado());
            assertEquals(!vendido, actual().isCaducado());
            assertEquals(vendido ? 1 : 0, ventas.count());
        } finally { pool.shutdownNow(); }
    }
}
