package com.campusmarket.demo;

import com.campusmarket.demo.venta.*;
import org.junit.jupiter.api.Test;
import org.hibernate.resource.jdbc.spi.StatementInspector;
import org.springframework.test.context.TestPropertySource;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.hamcrest.Matchers.*;

@TestPropertySource(properties = "spring.jpa.properties.hibernate.session_factory.statement_inspector=com.campusmarket.demo.ReputacionTest$Contador")
class ReputacionTest extends SeguridadBase {
    public static class Contador implements StatementInspector {
        static int consultas;
        public String inspect(String sql) {
            if (sql.contains("avg(") && sql.contains("calificaciones")) consultas++;
            return sql;
        }
    }

    @Test void soloSesionYVentasSinCalificar() throws Exception {
        var vendedor = estudiante("v");
        var sesion = login(vendedor);
        String ruta = "/usuarios/yo/reputacion";
        mvc.perform(get(ruta)).andExpect(status().isUnauthorized());
        mvc.perform(get(ruta).cookie(sesion)).andExpect(status().isOk())
                .andExpect(jsonPath("$.promedio").value(nullValue())).andExpect(jsonPath("$.ventas").value(0));
        ventas.save(new Venta(producto(vendedor, "Libro").getId(), estudiante("c").getId(), vendedor.getId(), 5));
        mvc.perform(get(ruta).cookie(sesion)).andExpect(jsonPath("$.ventas").value(1))
                .andExpect(jsonPath("$.calificaciones").value(0)).andExpect(jsonPath("$.promedio").value(nullValue()));
    }

    @Test void consultaUnLoteSinIdentidadesNiComentarios() throws Exception {
        var a = estudiante("v");
        var b = estudiante("otro");
        var comprador = estudiante("privado");
        producto(b, "Sin ventas");
        for (int n : new int[]{4, 5, 5, 0}) {
            var v = ventas.save(new Venta(producto(a, "Libro").getId(), comprador.getId(), a.getId()));
            if (n > 0) calificaciones.save(new Calificacion(v.getId(), (short)n, "Confidencial"));
        }
        Contador.consultas = 0;
        mvc.perform(get("/productos")).andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido[0].vendedorReputacion.promedio").value(4.7))
                .andExpect(jsonPath("$.contenido[4].vendedorReputacion.ventas").value(0))
                .andExpect(content().string(not(containsString("Confidencial"))))
                .andExpect(content().string(not(containsString("privado"))));
        assertEquals(1, Contador.consultas);
        mvc.perform(get("/productos/" + producto(a, "Otro").getId()))
                .andExpect(jsonPath("$.vendedorReputacion", aMapWithSize(3)))
                .andExpect(jsonPath("$.vendedorReputacion.ventas").value(4))
                .andExpect(jsonPath("$.vendedorReputacion.calificaciones").value(3))
                .andExpect(jsonPath("$.vendedorReputacion.promedio").value(4.7));
    }
}
