package com.campusmarket.demo.venta;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.List;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

public interface VentaRepository extends JpaRepository<Venta, Long> {
    Optional<Venta> findByProductoIdAndCompradorId(Long productoId, Long compradorId);

    @Query("select v.compradorId from Venta v where v.productoId = ?1")
    java.util.Set<Long> compradoresDe(Long productoId);

    interface Compra {
        Long getProductoId();
        int getCantidad();
        String getTitulo();
        boolean getCalificada();
    }

    @Query("""
            select p.id as productoId, v.cantidad as cantidad, p.titulo as titulo, (c.id is not null) as calificada
            from Venta v join Producto p on p.id = v.productoId
            left join Calificacion c on c.ventaId = v.id
            where v.compradorId = ?1
            order by v.fecha desc, v.id desc
            """)
    List<Compra> listarCompras(Long compradorId);

    interface DetalleCompra {
        Long getId();
        Long getProductoId();
        int getCantidad();
        String getTituloProducto();
        BigDecimal getPrecioBase();
        Short getPorcentaje();
        String getArchivo();
        String getVendedorNombre();
        Instant getFechaVenta();
        Short getEstrellas();
    }

    @Query("""
            select v.id as id, p.id as productoId, v.cantidad as cantidad, p.titulo as tituloProducto,
                   p.precio as precioBase, d.porcentaje as porcentaje, i.nombreArchivo as archivo,
                   u.nombre as vendedorNombre, v.fecha as fechaVenta, c.estrellas as estrellas
            from Venta v join Producto p on p.id = v.productoId
            join Usuario u on u.id = v.vendedorId
            left join Descuento d on d.productoId = p.id
            left join Calificacion c on c.ventaId = v.id
            left join ImagenProducto i on i.id = (
                select min(f.id) from ImagenProducto f where f.productoId = p.id
            )
            where v.compradorId = ?1
            order by v.fecha desc, v.id desc
            """)
    List<DetalleCompra> historialComprador(Long compradorId);
}
