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
import com.campusmarket.demo.venta.VentaRepository;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

/**
 * S3-T10 · CA-13-01: reversión. Si algo falla DESPUÉS de insertar la venta, no queda ni la venta
 * ni el cambio de estado. Está en su propia clase porque espía el repositorio de productos.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class VentaReversionTest {

    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired SesionRepository sesiones;
    @Autowired CategoriaRepository categorias;
    @Autowired DescuentoRepository descuentos;
    @Autowired InteresRepository intereses;
    @Autowired VentaRepository ventas;
    @Autowired PasswordEncoder encoder;
    @MockitoSpyBean ProductoRepository productos;

    private Usuario usuario(String correo, String nombre) {
        Usuario u = new Usuario();
        u.setCorreo(correo);
        u.setNombre(nombre);
        u.setEstado("ACTIVA");
        u.setRol("ESTUDIANTE");
        u.setPasswordHash(encoder.encode("Clave123!"));
        return usuarios.save(u);
    }

    @Test
    void siFallaDespuesDeInsertarLaVentaElProductoSigueDisponibleYNoExisteLaVenta() throws Exception {
        ventas.deleteAll();
        intereses.deleteAll();
        descuentos.deleteAll();
        productos.deleteAll();
        categorias.deleteAll();
        sesiones.deleteAll();
        usuarios.deleteAll();

        Usuario vendedor = usuario("vendedor@uni.edu", "Ana Vendedora");
        Usuario comprador = usuario("luis@uni.edu", "Luis Comprador");
        Categoria cat = categorias.save(new Categoria("Libros"));
        Producto producto = productos.save(new Producto(vendedor.getId(), cat.getId(), "Cálculo", "Buen estado", new BigDecimal("30000.00")));
        intereses.save(new Interes(producto.getId(), comprador.getId()));
        Cookie cookie = mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"correo\":\"vendedor@uni.edu\",\"password\":\"Clave123!\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getCookie("CM_SESION");

        // El paso "cambiar el producto a VENDIDO" ocurre después de insertar la venta: aquí lo hacemos fallar.
        doThrow(new IllegalStateException("fallo simulado")).when(productos).save(any(Producto.class));

        mvc.perform(post("/productos/" + producto.getId() + "/venta").cookie(cookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"compradorId\":" + comprador.getId() + "}"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.codigo").value("ERROR_INTERNO"))
                .andExpect(jsonPath("$.mensaje").value("Error interno del servidor"));

        assertEquals(0, ventas.count(), "La venta insertada debe haberse revertido");
        assertEquals(Producto.ESTADO_DISPONIBLE, productos.findById(producto.getId()).orElseThrow().getEstado());
        assertEquals(1, productos.findById(producto.getId()).orElseThrow().getCantidad());
        assertEquals(1, intereses.count());
    }
}
