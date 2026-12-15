package com.campusmarket.demo;

import com.campusmarket.demo.producto.Producto;
import com.campusmarket.demo.reporte.ReporteRepository;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;

import static org.junit.jupiter.api.Assertions.*;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ReporteTest extends SeguridadBase {
    @Autowired ReporteRepository reportes;
    @Autowired JdbcTemplate sql;
    private Cookie autor, propietario;
    private Producto p;

    @BeforeEach void preparar() throws Exception {
        var vendedor = estudiante("vendedor");
        p = producto(vendedor, "Libro");
        propietario = login(vendedor);
        autor = login(estudiante("reportante"));
    }

    @AfterEach void limpiar() { reportes.deleteAll(); }

    ResultActions crear(Long id, Cookie sesion, String motivo, String texto) throws Exception {
        return mvc.perform(post("/productos/{id}/reportes", id).cookie(sesion).contentType("application/json")
                .content("{\"motivo\":\"" + motivo + "\",\"descripcion\":\"" + texto + "\"}"));
    }

    @Test void validaYProtege() throws Exception {
        mvc.perform(post("/productos/1/reportes")).andExpect(status().isUnauthorized());
        mvc.perform(get("/admin/reportes").cookie(autor)).andExpect(status().isForbidden());
        crear(p.getId(), propietario, "SPAM", "").andExpect(status().is(422))
                .andExpect(jsonPath("$.codigo").value("REPORTE_PROPIO"));
        crear(p.getId(), autor, "OTRO", "   ").andExpect(status().is(422));
        crear(p.getId(), autor, "SPAM", "x".repeat(501)).andExpect(status().is(422));
        crear(p.getId(), autor, "MAL", "").andExpect(status().is(422));
        crear(-1L, autor, "SPAM", "").andExpect(status().isNotFound());
        p.setEstado("INACTIVO");
        productos.save(p);
        crear(p.getId(), autor, "SPAM", "").andExpect(status().isNotFound());
    }

    @Test void privacidadYModeracion() throws Exception {
        var a = admin();
        var admin = login(a);
        crear(p.getId(), autor, "OTRO", "  <b>detalle privado</b>  ").andExpect(status().isCreated())
                .andExpect(jsonPath("$.estado").value("PENDIENTE")).andExpect(jsonPath("$", aMapWithSize(2)));
        crear(p.getId(), autor, "SPAM", "").andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("REPORTE_DUPLICADO"));
        crear(p.getId(), login(estudiante("otro")), "FRAUDE", "").andExpect(status().isCreated());
        for (String ruta : new String[]{"/productos", "/productos/mios", "/productos/" + p.getId()})
            mvc.perform(get(ruta).cookie(propietario)).andExpect(status().isOk())
                    .andExpect(content().string(not(containsString("report"))))
                    .andExpect(content().string(not(containsString("privado"))));
        mvc.perform(get("/admin/reportes?tamano=1&pagina=1").cookie(admin))
                .andExpect(jsonPath("$.contenido[0].descripcion").value("<b>detalle privado</b>"))
                .andExpect(jsonPath("$.contenido[0].reportesPendientesDelProducto").value(2))
                .andExpect(jsonPath("$.totalElementos").value(2));
        for (String estado : new String[]{"INACTIVO", "DISPONIBLE"})
            mvc.perform(patch("/admin/productos/{id}/estado", p.getId()).cookie(admin)
                    .contentType("application/json").content("{\"estado\":\"" + estado + "\"}")).andExpect(status().isOk());
        mvc.perform(get("/admin/reportes/resumen").cookie(admin)).andExpect(jsonPath("$.pendientes").value(0));
        assertEquals(2, sql.queryForObject("select count(*) from reportes where estado='ATENDIDO' and atendido_por=? and fecha_atencion is not null and nota_admin='Publicación desactivada por moderación'", Integer.class, a.getId()));
    }

    @Test void cierreUnicoYAdminPropietario() throws Exception {
        var dueno = admin();
        var admin = login(admin());
        for (String estado : new String[]{"ATENDIDO","DESCARTADO"}) {
            crear(producto(dueno, estado).getId(), autor, "SPAM", "").andExpect(status().isCreated());
            var id = sql.queryForObject("select id from reportes where estado='PENDIENTE'", Long.class);
            mvc.perform(get("/admin/reportes/resumen").cookie(login(dueno))).andExpect(jsonPath("$.pendientes").value(0));
            var solicitud = patch("/admin/reportes/" + id).cookie(admin).contentType("application/json")
                    .content("{\"estado\":\"" + estado + "\",\"nota\":\"Listo\"}");
            mvc.perform(solicitud).andExpect(status().isOk()).andExpect(jsonPath("$.estado").value(estado));
            mvc.perform(solicitud).andExpect(status().isConflict());
        }
    }

    @Test void cupoMovil() throws Exception {
        var v = estudiante("varios");
        for (int i = 0; i < 10; i++)
            crear(producto(v, "Libro " + i).getId(), autor, "SPAM", "").andExpect(status().isCreated());
        crear(p.getId(), autor, "SPAM", "").andExpect(status().is(422)).andExpect(jsonPath("$.codigo").value("LIMITE_REPORTES"));
        sql.update("update reportes set fecha_creacion=?", java.time.Instant.now().minusSeconds(86401));
        crear(p.getId(), autor, "SPAM", "").andExpect(status().isCreated());
    }
}
