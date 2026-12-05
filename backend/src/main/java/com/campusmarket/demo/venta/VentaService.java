package com.campusmarket.demo.venta;

import com.campusmarket.demo.catalogo.CatalogoException.RecursoNoEncontrado;
import com.campusmarket.demo.interes.InteresRepository;
import com.campusmarket.demo.producto.Producto;
import com.campusmarket.demo.producto.ProductoRepository;
import com.campusmarket.demo.sesion.Usuario;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/** HU-13: cerrar una venta de forma atómica. O se hace todo, o no se hace nada. */
@Service
public class VentaService {

    public record VentaCreada(Long ventaId, Long productoId, Long compradorId, Long vendedorId, Instant fecha) {}

    private final ProductoRepository productos;
    private final InteresRepository intereses;
    private final VentaRepository ventas;

    public VentaService(ProductoRepository productos, InteresRepository intereses, VentaRepository ventas) {
        this.productos = productos;
        this.intereses = intereses;
        this.ventas = ventas;
    }

    /**
     * Una sola transacción (CA-13-01). Cualquier excepción deshace la venta Y el cambio de estado.
     * Los demás interesados no se tocan.
     */
    @Transactional
    public VentaCreada vender(Long productoId, Usuario vendedor, Long compradorId) {
        // i. Bloquear la fila del producto (SELECT ... FOR UPDATE): otra venta del mismo producto espera aquí.
        Producto producto = productos.buscarParaActualizar(productoId)
                .orElseThrow(() -> new RecursoNoEncontrado("Producto no encontrado"));

        // ii. Solo el dueño. Un ajeno recibe 404 para no revelar el producto.
        if (vendedor == null || !producto.getVendedorId().equals(vendedor.getId())) {
            throw new RecursoNoEncontrado("Producto no encontrado");
        }

        // iii. Estado, ya con el bloqueo: lo que otra transacción cambió antes de soltarlo se ve aquí (CA-13-02).
        if (Producto.ESTADO_VENDIDO.equals(producto.getEstado())) {
            throw VentaException.productoYaVendido();
        }
        if (!Producto.ESTADO_DISPONIBLE.equals(producto.getEstado())) {
            throw VentaException.productoNoDisponible();
        }

        // iv. Comprador: obligatorio, distinto del vendedor y con interés registrado en este producto.
        if (compradorId == null) {
            throw VentaException.compradorInvalido("El comprador es obligatorio");
        }
        if (compradorId.equals(vendedor.getId())) {
            throw VentaException.compradorInvalido("El comprador no puede ser el vendedor");
        }
        if (!intereses.existsByProductoIdAndCompradorId(productoId, compradorId)) {
            throw VentaException.compradorSinInteres();
        }

        // v. Insertar la venta. Última defensa: la restricción única ventas(producto_id).
        Venta venta;
        try {
            venta = ventas.saveAndFlush(new Venta(productoId, compradorId, vendedor.getId()));
        } catch (DataIntegrityViolationException e) {
            throw VentaException.productoYaVendido();
        }

        // vi. Cambiar el producto a VENDIDO (misma transacción que la venta).
        producto.setEstado(Producto.ESTADO_VENDIDO);
        productos.save(producto);

        return new VentaCreada(venta.getId(), productoId, compradorId, vendedor.getId(), venta.getFecha());
    }
}
