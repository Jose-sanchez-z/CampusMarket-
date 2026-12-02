package com.campusmarket.demo;

import com.campusmarket.demo.categoria.Categoria;
import com.campusmarket.demo.categoria.CategoriaRepository;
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
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DescuentoCatalogoTest {

    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired SesionRepository sesiones;
    @Autowired CategoriaRepository categorias;
    @Autowired ProductoRepository productos;
    @Autowired DescuentoRepository descuentos;
    @Autowired PasswordEncoder encoder;

    private Usuario vendedor;
    private Usuario otroUsuario;
    private Categoria catLibros;
    private Categoria catTech;

    @BeforeEach
    void preparar() {
        descuentos.deleteAll();
        productos.deleteAll();
        categorias.deleteAll();
        sesiones.deleteAll();
        usuarios.deleteAll();

        vendedor = crearUsuario("vendedor@uni.edu", "Ana Vendedora");
        otroUsuario = crearUsuario("otro@uni.edu", "Luis Comprador");
        catLibros = categorias.save(new Categoria("Libros"));
        catTech = categorias.save(new Categoria("Tecnología"));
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
    void aplicaYRetiraDescuentoSinAlterarPrecioBase() throws Exception {
        Producto p = productos.save(new Producto(
                vendedor.getId(), catLibros.getId(), "Cálculo Stewart", "8va edición", new BigDecimal("100000.00")));
        Cookie cookieDueno = login(vendedor.getCorreo());
        Cookie cookieAjeno = login(otroUsuario.getCorreo());

        // Ajeno recibe 404
        mvc.perform(put("/productos/" + p.getId() + "/descuento")
                        .cookie(cookieAjeno).contentType(MediaType.APPLICATION_JSON).content("{\"porcentaje\":25}"))
                .andExpect(status().isNotFound());

        // Porcentajes fuera de 1..99 fallan con 422 PORCENTAJE_INVALIDO
        for (String invalido : new String[]{"0", "100", "110", "-10"}) {
            mvc.perform(put("/productos/" + p.getId() + "/descuento")
                            .cookie(cookieDueno).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"porcentaje\":" + invalido + "}"))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.codigo").value("PORCENTAJE_INVALIDO"));
        }

        // Aplicar 25% calcula precioFinal = 75000.00 sin tocar precio base en BD
        mvc.perform(put("/productos/" + p.getId() + "/descuento")
                        .cookie(cookieDueno).contentType(MediaType.APPLICATION_JSON).content("{\"porcentaje\":25}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.precio").value(100000.00))
                .andExpect(jsonPath("$.precioFinal").value(75000.00))
                .andExpect(jsonPath("$.descuentoPorcentaje").value(25));

        assertEquals(new BigDecimal("100000.00"), productos.findById(p.getId()).orElseThrow().getPrecio());

        // Retirar descuento devuelve 204 y repetir devuelve 404
        mvc.perform(delete("/productos/" + p.getId() + "/descuento").cookie(cookieDueno))
                .andExpect(status().isNoContent());

        mvc.perform(delete("/productos/" + p.getId() + "/descuento").cookie(cookieDueno))
                .andExpect(status().isNotFound());
    }

    @Test
    void rechazaDescuentoEnProductoVendidoCon409() throws Exception {
        Producto p = new Producto(vendedor.getId(), catLibros.getId(), "Libro Vendido", "Desc", new BigDecimal("50000.00"));
        p.setEstado(Producto.ESTADO_VENDIDO);
        p = productos.save(p);
        Cookie cookieDueno = login(vendedor.getCorreo());

        mvc.perform(put("/productos/" + p.getId() + "/descuento")
                        .cookie(cookieDueno).contentType(MediaType.APPLICATION_JSON).content("{\"porcentaje\":15}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("PRODUCTO_YA_VENDIDO"));
    }

    @Test
    void filtraPorTextoCategoriaRangoPrecioFinalYPagina() throws Exception {
        Producto p1 = productos.save(new Producto(vendedor.getId(), catLibros.getId(), "Álgebra Lineal", "Grossman", new BigDecimal("100000.00")));
        productos.save(new Producto(vendedor.getId(), catLibros.getId(), "Física Universitaria", "Sears", new BigDecimal("90000.00")));
        productos.save(new Producto(vendedor.getId(), catTech.getId(), "Mouse Gamer", "RGB", new BigDecimal("60000.00")));

        // Descuento 50% en p1 -> precioFinal = 50000.00
        Cookie cookieDueno = login(vendedor.getCorreo());
        mvc.perform(put("/productos/" + p1.getId() + "/descuento")
                        .cookie(cookieDueno).contentType(MediaType.APPLICATION_JSON).content("{\"porcentaje\":50}"))
                .andExpect(status().isOk());

        // Filtro por rango de precioFinal (45000..65000) debe traer p1 (50000) y Mouse (60000), excluyendo Física (90000)
        mvc.perform(get("/productos").param("precioMin", "45000").param("precioMax", "65000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(2));

        // Filtro combinado categoría Libros + búsqueda "álgebra"
        mvc.perform(get("/productos").param("categoria", catLibros.getId().toString()).param("busqueda", "álgebra"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(1))
                .andExpect(jsonPath("$.contenido[0].precioFinal").value(50000.00));

        // Paginación estable tamano=2 -> página 0 (2 ítems) y página 1 (1 ítem)
        mvc.perform(get("/productos").param("pagina", "0").param("tamano", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido.length()").value(2))
                .andExpect(jsonPath("$.totalPaginas").value(2))
                .andExpect(jsonPath("$.ultima").value(false));

        mvc.perform(get("/productos").param("pagina", "1").param("tamano", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido.length()").value(1))
                .andExpect(jsonPath("$.ultima").value(true));

        // Tamaño > 48 o precioMin > precioMax devuelve 422
        mvc.perform(get("/productos").param("tamano", "49"))
                .andExpect(status().isUnprocessableContent());
        mvc.perform(get("/productos").param("precioMin", "80000").param("precioMax", "20000"))
                .andExpect(status().isUnprocessableContent());
    }
}