package com.campusmarket.demo;

import com.campusmarket.demo.interes.Interes;
import com.campusmarket.demo.perfil.Contacto;
import com.campusmarket.demo.producto.Descuento;
import com.campusmarket.demo.producto.Producto;
import com.campusmarket.demo.sesion.Usuario;
import com.campusmarket.demo.venta.Venta;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * S4-T09 · Autorización horizontal (IDOR), vertical (ADMIN) y privacidad de contactos.
 * A = dueña del producto, B = otro estudiante (atacante), C = comprador.
 */
class SeguridadAutorizacionNegativoTest extends SeguridadBase {

    private static final String SECRETO = "SECRETO-PRIVADO-9137";

    Usuario a, b, c;
    Cookie cA, cB, cC;
    Producto productoDeA;

    @BeforeEach
    void escenario() throws Exception {
        a = estudiante("ana");
        b = estudiante("beto");
        c = estudiante("cami");
        cA = login(a);
        cB = login(b);
        cC = login(c);
        productoDeA = producto(a, "Cálculo de A");
    }

    private int estado(MvcResult r) { return r.getResponse().getStatus(); }

    // ================================================================ IDOR

    @Test
    void bNoPuedeEditarElProductoDeA() throws Exception {
        MvcResult r = mvc.perform(put("/productos/" + productoDeA.getId()).cookie(cB)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"titulo\":\"HACKEADO\",\"descripcion\":\"x\",\"categoriaId\":" + categoria.getId()
                        + ",\"precio\":1.00}")).andReturn();
        assertTrue(esRechazoDeAjeno(estado(r)), "estado " + estado(r));
        Producto p = productos.findById(productoDeA.getId()).orElseThrow();
        assertEquals("Cálculo de A", p.getTitulo());
    }

    @Test
    void bNoPuedeRetirarElProductoDeA() throws Exception {
        MvcResult r = mvc.perform(patch("/productos/" + productoDeA.getId() + "/estado").cookie(cB)
                .contentType(MediaType.APPLICATION_JSON).content("{\"estado\":\"INACTIVO\"}")).andReturn();
        assertTrue(esRechazoDeAjeno(estado(r)), "estado " + estado(r));
        assertEquals("DISPONIBLE", productos.findById(productoDeA.getId()).orElseThrow().getEstado());
    }

    @Test
    void bNoPuedeAplicarDescuentoAlProductoDeA() throws Exception {
        MvcResult r = mvc.perform(put("/productos/" + productoDeA.getId() + "/descuento").cookie(cB)
                .contentType(MediaType.APPLICATION_JSON).content("{\"porcentaje\":50}")).andReturn();
        assertTrue(esRechazoDeAjeno(estado(r)), "estado " + estado(r));
        assertTrue(descuentos.findAll().isEmpty());
    }

    @Test
    void bNoPuedeQuitarElDescuentoDelProductoDeA() throws Exception {
        descuentos.save(new Descuento(productoDeA.getId(), (short) 20));
        MvcResult r = mvc.perform(delete("/productos/" + productoDeA.getId() + "/descuento").cookie(cB)).andReturn();
        assertTrue(esRechazoDeAjeno(estado(r)), "estado " + estado(r));
        assertEquals(1, descuentos.count());
    }

    @Test
    void bNoPuedeVerLosInteresadosDelProductoDeA() throws Exception {
        intereses.save(new Interes(productoDeA.getId(), c.getId()));
        MvcResult r = mvc.perform(get("/productos/" + productoDeA.getId() + "/intereses").cookie(cB)).andReturn();
        assertTrue(esRechazoDeAjeno(estado(r)), "estado " + estado(r));
        assertFalse(r.getResponse().getContentAsString().contains(c.getNombre()),
                "La respuesta no debe filtrar al interesado");
    }

    @Test
    void bNoPuedeRegistrarLaVentaDelProductoDeA() throws Exception {
        MvcResult r = mvc.perform(post("/productos/" + productoDeA.getId() + "/venta").cookie(cB)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"compradorId\":" + b.getId() + "}")).andReturn();
        assertTrue(esRechazoDeAjeno(estado(r)), "estado " + estado(r));
        assertEquals(0, ventas.count());
        assertEquals("DISPONIBLE", productos.findById(productoDeA.getId()).orElseThrow().getEstado());
    }

    @Test
    void bNoPuedeCalificarLaVentaDeOtros() throws Exception {
        productoDeA.setEstado("VENDIDO");
        productos.save(productoDeA);
        Venta v = ventas.save(new Venta(productoDeA.getId(), c.getId(), a.getId()));

        MvcResult r = mvc.perform(post("/ventas/" + v.getId() + "/calificacion").cookie(cB)
                .contentType(MediaType.APPLICATION_JSON).content("{\"estrellas\":1,\"comentario\":\"mala\"}")).andReturn();
        assertTrue(esRechazoDeAjeno(estado(r)), "estado " + estado(r));
        assertEquals(0, calificaciones.count());

        // tampoco la vendedora puede auto-calificarse: solo el comprador califica
        MvcResult r2 = mvc.perform(post("/ventas/" + v.getId() + "/calificacion").cookie(cA)
                .contentType(MediaType.APPLICATION_JSON).content("{\"estrellas\":5}")).andReturn();
        assertTrue(esRechazoDeAjeno(estado(r2)), "estado " + estado(r2));
        assertEquals(0, calificaciones.count());
    }

    @Test
    void sinSesionNadiePuedeTocarElProductoDeA() throws Exception {
        String base = "/productos/" + productoDeA.getId();
        mvc.perform(put(base).contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isUnauthorized());
        mvc.perform(patch(base + "/estado").contentType(MediaType.APPLICATION_JSON).content("{\"estado\":\"INACTIVO\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(put(base + "/descuento")).andExpect(status().isUnauthorized());
        mvc.perform(delete(base + "/descuento")).andExpect(status().isUnauthorized());
        mvc.perform(get(base + "/intereses")).andExpect(status().isUnauthorized());
        mvc.perform(post(base + "/venta").contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isUnauthorized());
        mvc.perform(post("/ventas/1/calificacion").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void controlPositivo_laDuenaSiPuedeEditarSuProducto() throws Exception {
        mvc.perform(put("/productos/" + productoDeA.getId()).cookie(cA).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"titulo\":\"Nuevo título\",\"descripcion\":\"x\",\"categoriaId\":" + categoria.getId()
                                + ",\"precio\":10.00}"))
                .andExpect(status().isOk());
    }

    // ================================================================ Vertical (ADMIN)

    @Test
    void estudianteNoPuedeUsarLasRutasDeAdminCategorias() throws Exception {
        mvc.perform(get("/admin/categorias").cookie(cB)).andExpect(status().isForbidden());
        mvc.perform(post("/admin/categorias").cookie(cB).contentType(MediaType.APPLICATION_JSON)
                .content("{\"nombre\":\"Pirata\"}")).andExpect(status().isForbidden());
        mvc.perform(patch("/admin/categorias/" + categoria.getId()).cookie(cB).contentType(MediaType.APPLICATION_JSON)
                .content("{\"activa\":false}")).andExpect(status().isForbidden());
        assertEquals(1, categorias.count(), "No debía crearse ninguna categoría");
    }

    @Test
    void sinSesionLasRutasDeAdminDan401() throws Exception {
        mvc.perform(get("/admin/categorias")).andExpect(status().isUnauthorized());
        mvc.perform(post("/admin/categorias").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void controlPositivo_adminSiAccedeAlCatalogoAdmin() throws Exception {
        Cookie cAdmin = login(admin());
        mvc.perform(get("/admin/categorias").cookie(cAdmin)).andExpect(status().isOk());
    }

    @Test
    @Disabled("Pendiente S4-T11: el endpoint GET /admin/productos aún no está en Developers")
    void estudianteNoPuedeListarProductosDeModeracion() throws Exception {
        mvc.perform(get("/admin/productos").cookie(cB)).andExpect(status().isForbidden());
        mvc.perform(get("/admin/productos").cookie(cB).param("estado", "INACTIVO")).andExpect(status().isForbidden());
    }

    @Test
    @Disabled("Pendiente S4-T11: el endpoint PATCH /admin/productos/{id}/estado aún no está en Developers")
    void estudianteNoPuedeModerarProductosNiElPropioDuenio() throws Exception {
        String ruta = "/admin/productos/" + productoDeA.getId() + "/estado";
        String cuerpo = "{\"estado\":\"INACTIVO\",\"motivo\":\"x\"}";
        mvc.perform(patch(ruta).cookie(cB).contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isForbidden());
        mvc.perform(patch(ruta).cookie(cA).contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isForbidden());
        mvc.perform(patch(ruta).contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isUnauthorized());
        assertEquals("DISPONIBLE", productos.findById(productoDeA.getId()).orElseThrow().getEstado());
    }

    @Test
    @Disabled("Pendiente S4-T11: requiere moderación para desactivar el producto como ADMIN")
    void duenioNoPuedeReactivarProductoModerado() throws Exception {
        Cookie cAdmin = login(admin());
        mvc.perform(patch("/admin/productos/" + productoDeA.getId() + "/estado").cookie(cAdmin)
                .contentType(MediaType.APPLICATION_JSON).content("{\"estado\":\"INACTIVO\",\"motivo\":\"Contenido indebido\"}"))
                .andExpect(status().isOk());
        mvc.perform(patch("/productos/" + productoDeA.getId() + "/estado").cookie(cA)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"estado\":\"DISPONIBLE\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("PRODUCTO_MODERADO"));
    }

    // ================================================================ Privacidad de contactos

    @Test
    void contactoPrivadoNuncaApareceEnElDetalleDelProducto() throws Exception {
        contactos.save(new Contacto(a.getId(), "OTRO", SECRETO, false));
        contactos.save(new Contacto(a.getId(), "OTRO", "publico-visible", true));

        for (Cookie sesion : new Cookie[]{cA, cB, null}) {
            var req = get("/productos/" + productoDeA.getId());
            if (sesion != null) req = req.cookie(sesion);
            mvc.perform(req).andExpect(status().isOk())
                    .andExpect(content().string(not(containsString(SECRETO))));
        }
        // control: el público sí se muestra a quien tiene sesión
        mvc.perform(get("/productos/" + productoDeA.getId()).cookie(cB))
                .andExpect(content().string(containsString("publico-visible")));
    }

    @Test
    void contactoPrivadoDelInteresadoNuncaApareceEnLaListaDeInteresados() throws Exception {
        contactos.save(new Contacto(c.getId(), "OTRO", SECRETO, false));
        contactos.save(new Contacto(c.getId(), "OTRO", "cami-publico", true));
        intereses.save(new Interes(productoDeA.getId(), c.getId()));

        mvc.perform(get("/productos/" + productoDeA.getId() + "/intereses").cookie(cA))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("cami-publico")))
                .andExpect(content().string(not(containsString(SECRETO))));
    }

    @Test
    void contactoPrivadoNoSeFiltraEnElListadoNiPorTitulo() throws Exception {
        contactos.save(new Contacto(a.getId(), "OTRO", SECRETO, false));
        mvc.perform(get("/productos").cookie(cB)).andExpect(content().string(not(containsString(SECRETO))));
        mvc.perform(get("/productos/mios").cookie(cA)).andExpect(content().string(not(containsString(SECRETO))));
    }
}
