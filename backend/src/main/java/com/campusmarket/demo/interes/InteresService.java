package com.campusmarket.demo.interes;

import com.campusmarket.demo.catalogo.CatalogoException.RecursoNoEncontrado;
import com.campusmarket.demo.perfil.PerfilService;
import com.campusmarket.demo.perfil.PerfilService.ContactoPublico;
import com.campusmarket.demo.producto.Producto;
import com.campusmarket.demo.producto.ProductoRepository;
import com.campusmarket.demo.producto.ProductoService;
import com.campusmarket.demo.sesion.Usuario;
import com.campusmarket.demo.sesion.UsuarioRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import com.campusmarket.demo.venta.VentaRepository;

/** HU-12: registrar el interés de compra y dejar que el vendedor vea quiénes están interesados. */
@Service
public class InteresService {

    public record InteresCreado(Long id, Long productoId, Instant fecha) {}
    public record CompradorResumen(Long id, String nombre) {}
    public record ItemInteresado(Long interesId, CompradorResumen comprador, List<ContactoPublico> contactos, Instant fecha, boolean yaCompro) {}
    public record ListaInteresados(List<ItemInteresado> items, int total) {}

    private final InteresRepository intereses;
    private final ProductoRepository productos;
    private final ProductoService productoService;
    private final UsuarioRepository usuarios;
    private final PerfilService perfil;
    private final VentaRepository ventas;

    public InteresService(InteresRepository intereses, ProductoRepository productos, ProductoService productoService,
                          UsuarioRepository usuarios, PerfilService perfil, VentaRepository ventas) {
        this.ventas = ventas;
        this.intereses = intereses;
        this.productos = productos;
        this.productoService = productoService;
        this.usuarios = usuarios;
        this.perfil = perfil;
    }

    /**
     * El comprador es siempre el usuario de la sesión. Sin @Transactional a propósito: así cada llamada al
     * repositorio tiene su propia transacción y la violación de la restricción única se puede capturar aquí
     * sin dejar una transacción marcada para rollback.
     */
    public InteresCreado registrar(Long productoId, Usuario comprador) {
        Producto producto = productos.findById(productoId)
                .filter(p -> !Producto.ESTADO_INACTIVO.equals(p.getEstado()))
                .orElseThrow(() -> new RecursoNoEncontrado("Producto no encontrado"));

        if (productoService.esPropietario(productoId, comprador.getId())) {
            throw InteresException.vendedorNoPuedeInteresarse();
        }
        if (!Producto.ESTADO_DISPONIBLE.equals(producto.getEstado())) {
            throw InteresException.productoNoDisponible();
        }
        // Defensa 1: consulta previa (caso normal, un clic repetido).
        if (intereses.existsByProductoIdAndCompradorId(productoId, comprador.getId())) {
            throw InteresException.interesDuplicado();
        }
        // Defensa 2: dos clics simultáneos pueden pasar la consulta; la restricción única de la BD decide.
        try {
            Interes guardado = intereses.saveAndFlush(new Interes(productoId, comprador.getId()));
            return new InteresCreado(guardado.getId(), guardado.getProductoId(), guardado.getFechaCreacion());
        } catch (DataIntegrityViolationException e) {
            throw InteresException.interesDuplicado();
        }
    }

    /**
     * Solo el dueño. Cualquier otro (o un producto que no existe) recibe 404 para no revelar el producto.
     * Se devuelve igual si el producto ya no está DISPONIBLE: el vendedor puede consultarla.
     */
    @Transactional(readOnly = true)
    public ListaInteresados listar(Long productoId, Usuario usuario) {
        productos.findById(productoId)
                .filter(p -> usuario != null && p.getVendedorId().equals(usuario.getId()))
                .orElseThrow(() -> new RecursoNoEncontrado("Producto no encontrado"));

        List<Interes> lista = intereses.findByProductoIdOrderByFechaCreacionAscIdAsc(productoId);
        Map<Long, Usuario> compradores = usuarios.findAllById(lista.stream().map(Interes::getCompradorId).toList())
                .stream().collect(Collectors.toMap(Usuario::getId, Function.identity()));

        var compradoresPrevios = ventas.compradoresDe(productoId);
        List<ItemInteresado> items = lista.stream().map(i -> {
            Usuario c = compradores.get(i.getCompradorId());
            return new ItemInteresado(
                    i.getId(),
                    new CompradorResumen(i.getCompradorId(), c != null ? c.getNombre() : null),
                    perfil.contactosPublicos(i.getCompradorId()),   // solo es_publico = true (CA-05-02)
                    i.getFechaCreacion(), compradoresPrevios.contains(i.getCompradorId()));
        }).toList();
        return new ListaInteresados(items, items.size());
    }
}
