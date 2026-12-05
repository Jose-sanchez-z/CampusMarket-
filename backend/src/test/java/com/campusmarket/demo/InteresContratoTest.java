package com.campusmarket.demo;

import com.campusmarket.demo.categoria.Categoria;
import com.campusmarket.demo.categoria.CategoriaRepository;
import com.campusmarket.demo.interes.Interes;
import com.campusmarket.demo.interes.InteresRepository;
import com.campusmarket.demo.perfil.Contacto;
import com.campusmarket.demo.perfil.ContactoRepository;
import com.campusmarket.demo.producto.DescuentoRepository;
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
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** S3-T09 · HU-12: interés de compra y lista de interesados (CA-12-01, CA-12-02, CA-05-02). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class InteresContratoTest {

    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired SesionRepository sesiones;
    @Autowired CategoriaRepository categorias;
    @Autowired ProductoRepository productos;
    @Autowired DescuentoRepository descuentos;
    @Autowired ContactoRepository contactos;
    @Autowired InteresRepository intereses;
    @Autowired PasswordEncoder encoder;

    Usuario vendedor, luis, marta;
    Cookie cVendedor, cLuis, cMarta;
    Producto producto;

    @BeforeEach
    void datos() throws Exception {
        intereses.deleteAll();
        contactos.deleteAll();
        descuentos.deleteAll();
        productos.deleteAll();
        categorias.deleteAll();
        sesiones.deleteAll();
        usuarios.deleteAll();

        vendedor = usuario("vendedor@uni.edu", "Ana Vendedora");
        luis = usuario("luis@uni.edu", "Luis Comprador");
        marta = usuario("marta@uni.edu", "Marta Compradora");
        cVendedor = login("vendedor@uni.edu");
        cLuis = login("luis@uni.edu");
        cMarta = login("marta@uni.edu");

        Categoria cat = categorias.save(new Categoria("Libros"));
        producto = productos.save(new Producto(vendedor.getId(), cat.getId(), "Cálculo", "Buen estado", new BigDecimal("30000.00")));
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

    private Producto productoConEstado(String estado) {
        Producto p = new Producto(vendedor.getId(), producto.getCategoriaId(), "Otro", "Desc", new BigDecimal("1000.00"));
        p.setEstado(estado);
        return productos.save(p);
    }

    private String url(Long productoId) {
        return "/productos/" + productoId + "/intereses";
    }

    // ------------------------------------------------------------ sesión

    @Test
    void sinSesionDa401() throws Exception {
        mvc.perform(post(url(producto.getId()))).andExpect(status().isUnauthorized());
        mvc.perform(get(url(producto.getId()))).andExpect(status().isUnauthorized());
    }

    // ------------------------------------------------------------ POST: interés válido

    @Test // CA-12-01
    void interesValidoDa201ConIdProductoYFecha() throws Exception {
        mvc.perform(post(url(producto.getId())).cookie(cLuis))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.productoId").value(producto.getId()))
                .andExpect(jsonPath("$.fecha").isNotEmpty());

        assertEquals(1, intereses.count());
        assertTrue(intereses.existsByProductoIdAndCompradorId(producto.getId(), luis.getId()));
    }

    @Test
    void elCompradorSaleDeLaSesionNuncaDelCuerpo() throws Exception {
        mvc.perform(post(url(producto.getId())).cookie(cLuis).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"compradorId\":" + marta.getId() + "}"))
                .andExpect(status().isCreated());

        assertTrue(intereses.existsByProductoIdAndCompradorId(producto.getId(), luis.getId()));
        assertFalse(intereses.existsByProductoIdAndCompradorId(producto.getId(), marta.getId()));
    }

    // ------------------------------------------------------------ POST: reglas

    @Test // CA-12-01
    void interesRepetidoDa409InteresDuplicadoYSeGuardaUnaSolaVez() throws Exception {
        mvc.perform(post(url(producto.getId())).cookie(cLuis)).andExpect(status().isCreated());

        mvc.perform(post(url(producto.getId())).cookie(cLuis))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("INTERES_DUPLICADO"));

        assertEquals(1, intereses.count());
    }

    @Test // CA-12-02
    void elVendedorNoPuedeInteresarseEnSuProducto() throws Exception {
        mvc.perform(post(url(producto.getId())).cookie(cVendedor))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("VENDEDOR_NO_PUEDE_INTERESARSE"));

        assertEquals(0, intereses.count());
    }

    @Test
    void productoVendidoDa409ProductoNoDisponible() throws Exception {
        Producto vendido = productoConEstado(Producto.ESTADO_VENDIDO);

        mvc.perform(post(url(vendido.getId())).cookie(cLuis))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("PRODUCTO_NO_DISPONIBLE"));

        assertEquals(0, intereses.count());
    }

    @Test
    void productoInexistenteOInactivoDa404() throws Exception {
        Producto inactivo = productoConEstado(Producto.ESTADO_INACTIVO);

        mvc.perform(post(url(999999L)).cookie(cLuis)).andExpect(status().isNotFound());
        mvc.perform(post(url(inactivo.getId())).cookie(cLuis)).andExpect(status().isNotFound());

        assertEquals(0, intereses.count());
    }

    @Test
    void idNoNumericoDa400() throws Exception {
        mvc.perform(post("/productos/abc/intereses").cookie(cLuis)).andExpect(status().isBadRequest());
    }

    // ------------------------------------------------------------ POST: concurrencia

    @Test
    void variasSolicitudesSimultaneasTerminanConUnSoloInteres() throws Exception {
        int hilos = 4;
        ExecutorService pool = Executors.newFixedThreadPool(hilos);
        CountDownLatch listos = new CountDownLatch(hilos);
        CountDownLatch salida = new CountDownLatch(1);
        List<Future<Integer>> resultados = new ArrayList<>();
        try {
            for (int i = 0; i < hilos; i++) {
                resultados.add(pool.submit(() -> {
                    listos.countDown();
                    salida.await();   // todos disparan a la vez
                    return mvc.perform(post(url(producto.getId())).cookie(cLuis))
                            .andReturn().getResponse().getStatus();
                }));
            }
            listos.await();
            salida.countDown();

            int creados = 0, conflictos = 0;
            for (Future<Integer> f : resultados) {
                int estado = f.get(30, TimeUnit.SECONDS);
                if (estado == 201) creados++;
                else if (estado == 409) conflictos++;
                else fail("Estado inesperado: " + estado);
            }
            assertEquals(1, creados, "Exactamente una solicitud debe crear el interés");
            assertEquals(hilos - 1, conflictos);
        } finally {
            pool.shutdownNow();
        }
        assertEquals(1, intereses.count());
    }

    // ------------------------------------------------------------ GET: lista de interesados

    @Test
    void elDuenoVeLosInteresadosOrdenadosPorFechaAscendenteConTotal() throws Exception {
        intereses.save(new Interes(producto.getId(), luis.getId()));
        intereses.save(new Interes(producto.getId(), marta.getId()));

        mvc.perform(get(url(producto.getId())).cookie(cVendedor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(2))
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.items[0].interesId").isNumber())
                .andExpect(jsonPath("$.items[0].comprador.id").value(luis.getId()))
                .andExpect(jsonPath("$.items[0].comprador.nombre").value("Luis Comprador"))
                .andExpect(jsonPath("$.items[0].fecha").isNotEmpty())
                .andExpect(jsonPath("$.items[1].comprador.id").value(marta.getId()));
    }

    @Test // CA-05-02
    void laListaSoloIncluyeContactosPublicosNuncaPrivados() throws Exception {
        intereses.save(new Interes(producto.getId(), luis.getId()));
        contactos.save(new Contacto(luis.getId(), "WHATSAPP", "573001234567", true));
        contactos.save(new Contacto(luis.getId(), "CORREO", "secreto@uni.edu", false));

        mvc.perform(get(url(producto.getId())).cookie(cVendedor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].contactos.length()").value(1))
                .andExpect(jsonPath("$.items[0].contactos[0].tipo").value("WHATSAPP"))
                .andExpect(jsonPath("$.items[0].contactos[0].valor").value("573001234567"))
                .andExpect(content().string(not(containsString("secreto@uni.edu"))));
    }

    @Test
    void unCompradorSinContactosPublicosSaleConListaVacia() throws Exception {
        intereses.save(new Interes(producto.getId(), luis.getId()));
        contactos.save(new Contacto(luis.getId(), "CORREO", "secreto@uni.edu", false));

        mvc.perform(get(url(producto.getId())).cookie(cVendedor))
                .andExpect(jsonPath("$.items[0].contactos.length()").value(0));
    }

    @Test
    void unAjenoQueConsultaLaListaRecibe404() throws Exception {
        intereses.save(new Interes(producto.getId(), luis.getId()));

        // otro usuario cualquiera
        mvc.perform(get(url(producto.getId())).cookie(cMarta)).andExpect(status().isNotFound());
        // incluso el propio interesado: la lista es solo del dueño
        mvc.perform(get(url(producto.getId())).cookie(cLuis))
                .andExpect(status().isNotFound())
                .andExpect(content().string(not(containsString("Luis Comprador"))));
        // producto inexistente: mismo 404
        mvc.perform(get(url(999999L)).cookie(cVendedor)).andExpect(status().isNotFound());
    }

    @Test
    void conProductoVendidoElDuenoSigueViendoLaLista() throws Exception {
        intereses.save(new Interes(producto.getId(), luis.getId()));
        producto.setEstado(Producto.ESTADO_VENDIDO);
        productos.save(producto);

        mvc.perform(get(url(producto.getId())).cookie(cVendedor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1));
    }

    @Test
    void listaVaciaDa200ConTotalCero() throws Exception {
        mvc.perform(get(url(producto.getId())).cookie(cVendedor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(0))
                .andExpect(jsonPath("$.total").value(0));
    }
}
