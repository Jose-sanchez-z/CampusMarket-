package com.campusmarket.demo;

import com.campusmarket.demo.favorito.*;
import com.campusmarket.demo.producto.*;
import com.campusmarket.demo.sesion.Usuario;
import jakarta.servlet.http.Cookie;
import org.hibernate.resource.jdbc.spi.StatementInspector;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@TestPropertySource(properties = "spring.jpa.properties.hibernate.session_factory.statement_inspector=com.campusmarket.demo.FavoritoTest$Consultas")
class FavoritoTest extends SeguridadBase {
    public static class Consultas implements StatementInspector {
        static final AtomicInteger total = new AtomicInteger();
        public String inspect(String sentencia) {
            total.incrementAndGet();
            return sentencia;
        }
    }

    @Autowired ListaFavoritosRepository listas;
    @Autowired FavoritoRepository favoritos;
    @Autowired JdbcTemplate sql;
    private Usuario comprador, vendedor;
    private Cookie sesion;
    private Producto libro;
    private static final String LISTAS = "/favoritos/listas";
    private static final String GUARDAR = "/favoritos/productos";
    private static final String IDS = "/favoritos/ids";

    @BeforeEach void preparar() throws Exception {
        comprador = estudiante("lector");
        vendedor = estudiante("autor");
        libro = producto(vendedor, "Libro");
        sesion = login(comprador);
    }

    @AfterEach void limpiar() {
        favoritos.deleteAll();
        listas.deleteAll();
    }

    private ResultActions nombre(MockHttpServletRequestBuilder peticion, String nombre) throws Exception {
        return mvc.perform(peticion.cookie(sesion).contentType("application/json")
                .content("{\"nombre\":\"" + nombre + "\"}"));
    }

    private ResultActions guardar(Long id, Long lista, Cookie cookie) throws Exception {
        return mvc.perform(post(GUARDAR).cookie(cookie).contentType("application/json")
                .content("{\"productoId\":" + id + ",\"listaId\":" + lista + "}"));
    }

    private Long predeterminada() {
        return listas.findByUsuarioIdAndPredeterminadaTrue(comprador.getId()).orElseThrow().getId();
    }

    @Test void administracionYCupos() throws Exception {
        assertEquals(0, listas.count());
        nombre(post(LISTAS), "  Regalos  ").andExpect(status().isCreated()).andExpect(jsonPath("$.nombre").value("Regalos"));
        nombre(post(LISTAS), "REGALOS").andExpect(status().isConflict()).andExpect(jsonPath("$.codigo").value("LISTA_DUPLICADA"));
        for (String n : List.of("  ", "a".repeat(41))) nombre(post(LISTAS), n).andExpect(status().is(422));
        var id = listas.findByUsuarioIdAndNombreIgnoreCase(comprador.getId(), "Regalos").orElseThrow().getId();
        nombre(patch(LISTAS + "/" + id), "Libros").andExpect(jsonPath("$.nombre").value("Libros"));
        nombre(patch(LISTAS + "/" + predeterminada()), "Otros").andExpect(status().is(422))
                .andExpect(jsonPath("$.codigo").value("LISTA_PREDETERMINADA"));
        mvc.perform(delete(LISTAS + "/" + predeterminada()).cookie(sesion)).andExpect(status().is(422));
        guardar(libro.getId(), id, sesion).andExpect(status().isCreated());
        mvc.perform(get(LISTAS + "?productoId=" + libro.getId()).cookie(sesion))
                .andExpect(jsonPath("$[0].predeterminada").value(true)).andExpect(jsonPath("$[0].contieneProducto").value(false))
                .andExpect(jsonPath("$[1].contieneProducto").value(true)).andExpect(jsonPath("$[1].cantidad").value(1));
        mvc.perform(delete(LISTAS + "/" + id).cookie(sesion)).andExpect(status().isNoContent());
        assertEquals(0, favoritos.count());
        for (int i = 1; i <= 9; i++) nombre(post(LISTAS), "Lista " + i).andExpect(status().isCreated());
        nombre(post(LISTAS), "Extra").andExpect(status().is(422)).andExpect(jsonPath("$.codigo").value("LIMITE_LISTAS"));
    }

    @Test void altaIdempotenteYLimite() throws Exception {
        guardar(-1L, null, sesion).andExpect(status().isNotFound());
        guardar(libro.getId(), null, login(vendedor)).andExpect(status().is(422))
                .andExpect(jsonPath("$.codigo").value("FAVORITO_PROPIO"));
        guardar(libro.getId(), null, sesion).andExpect(status().isCreated()).andExpect(jsonPath("$.yaEstaba").value(false));
        Long id = predeterminada();
        for (int i = 1; i < 100; i++) favoritos.save(new Favorito(id, producto(vendedor, "Libro " + i).getId()));
        guardar(libro.getId(), id, sesion).andExpect(status().isOk()).andExpect(jsonPath("$.yaEstaba").value(true));
        guardar(producto(vendedor, "Otro").getId(), id, sesion).andExpect(status().is(422))
                .andExpect(jsonPath("$.codigo").value("LIMITE_FAVORITOS"));
        for (int i = 0; i < 2; i++)
            mvc.perform(delete(LISTAS + "/" + id + "/productos/" + libro.getId()).cookie(sesion)).andExpect(status().isNoContent());
        assertEquals(99, favoritos.count());
        libro.setEstado("INACTIVO");
        productos.save(libro);
        guardar(libro.getId(), null, sesion).andExpect(status().isNotFound());
    }

    @Test void sesionObligatoria() throws Exception {
        for (var peticion : List.of(get(LISTAS), post(LISTAS), patch(LISTAS+"/1"), delete(LISTAS+"/1"),
                get(LISTAS+"/1/productos"), post(GUARDAR), delete(LISTAS+"/1/productos/1"), get(IDS)))
            mvc.perform(peticion).andExpect(status().isUnauthorized());
    }

    @Test void privadasInclusoAnteAdmin() throws Exception {
        guardar(libro.getId(), null, sesion).andExpect(status().isCreated());
        nombre(post(LISTAS), "Oculta").andExpect(status().isCreated());
        Long id = listas.findByUsuarioIdAndNombreIgnoreCase(comprador.getId(), "Oculta").orElseThrow().getId();
        guardar(libro.getId(), id, sesion).andExpect(status().isCreated());
        mvc.perform(get(IDS).cookie(sesion)).andExpect(jsonPath("$.productoIds", hasSize(1)))
                .andExpect(jsonPath("$.productoIds[0]").value(libro.getId()));
        for (Cookie otra : List.of(login(estudiante("otra")), login(admin()))) {
            mvc.perform(get(IDS).cookie(otra)).andExpect(jsonPath("$.productoIds", hasSize(0)));
            for (Long lista : List.of(id, -1L)) {
                String ruta = LISTAS + "/" + lista;
                for (var accion : List.of(get(ruta+"/productos"), delete(ruta), delete(ruta+"/productos/"+libro.getId()),
                        patch(ruta).contentType("application/json").content("{\"nombre\":\"Otro\"}"))) {
                    mvc.perform(accion.cookie(otra)).andExpect(status().isNotFound())
                            .andExpect(jsonPath("$.mensaje").value("Lista no encontrada"));
                }
                guardar(libro.getId(), lista, otra).andExpect(status().isNotFound())
                        .andExpect(jsonPath("$.mensaje").value("Lista no encontrada"));
            }
        }
    }

    @Test void paginacionPorLotesYPrivacidadAlRetirar() throws Exception {
        descuentos.save(new Descuento(libro.getId(), (short)20));
        guardar(libro.getId(), null, sesion).andExpect(status().isCreated());
        String ruta = LISTAS + "/" + predeterminada() + "/productos";
        mvc.perform(get(ruta).cookie(sesion)).andExpect(jsonPath("$.contenido[0].precio").value(24000))
                .andExpect(jsonPath("$.contenido[0].precioBase").value(30000));
        for (int i = 1; i <= 5; i++)
            guardar(producto(vendedor, "Libro " + i).getId(), null, sesion).andExpect(status().isCreated());
        Consultas.total.set(0);
        mvc.perform(get(ruta+"?tamano=1").cookie(sesion)).andExpect(jsonPath("$.contenido[0].titulo").value("Libro 5"));
        int consultas = Consultas.total.getAndSet(0);
        mvc.perform(get(ruta+"?tamano=4").cookie(sesion)).andExpect(jsonPath("$.contenido", hasSize(4)));
        assertTrue(consultas > 0);
        assertEquals(consultas, Consultas.total.get());
        mvc.perform(get(ruta+"?tamano=4&pagina=1").cookie(sesion)).andExpect(jsonPath("$.contenido[1].titulo").value("Libro"));
        for (String cambio : List.of("estado='VENDIDO', cantidad=0", "estado='INACTIVO', cantidad=1",
                "moderado=true, motivo_moderacion='Privado'", "moderado=false, caducado=true")) {
            sql.update("update productos set " + cambio + " where id=?", libro.getId());
            mvc.perform(get(ruta).cookie(sesion)).andExpect(jsonPath("$.contenido[5].disponible").value(false))
                    .andExpect(jsonPath("$.contenido[5].precio").doesNotExist())
                    .andExpect(jsonPath("$.contenido[5].descripcion").doesNotExist())
                    .andExpect(content().string(not(containsString("moderado"))))
                    .andExpect(content().string(not(containsString("estado"))))
                    .andExpect(content().string(not(containsString("motivo"))));
        }
    }

    private List<Integer> simultaneas(Callable<Integer> accion) throws Exception {
        var hilos = Executors.newFixedThreadPool(2);
        var barrera = new CyclicBarrier(2);
        Callable<Integer> tarea = () -> { barrera.await(5, TimeUnit.SECONDS); return accion.call(); };
        try {
            var a = hilos.submit(tarea);
            var b = hilos.submit(tarea);
            return List.of(a.get(10, TimeUnit.SECONDS), b.get(10, TimeUnit.SECONDS));
        } finally {
            hilos.shutdownNow();
        }
    }

    @Test void primerUsoYAltasConcurrentes() throws Exception {
        assertEquals(List.of(200, 200), simultaneas(() ->
                mvc.perform(get(LISTAS).cookie(sesion)).andReturn().getResponse().getStatus()));
        assertEquals(1, listas.count());
        var estados = simultaneas(() -> guardar(libro.getId(), null, sesion).andReturn().getResponse().getStatus());
        assertEquals(List.of(200, 201), estados.stream().sorted().toList());
        assertEquals(1, favoritos.count());
    }
}
