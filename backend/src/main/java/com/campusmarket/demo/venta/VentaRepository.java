package com.campusmarket.demo.venta;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.List;
import java.util.Optional;

public interface VentaRepository extends JpaRepository<Venta, Long> {
    Optional<Venta> findByProductoId(Long productoId);

    interface Compra {
        Long getProductoId();
        String getTitulo();
        boolean getCalificada();
    }

    @Query("""
            select p.id as productoId, p.titulo as titulo, (c.id is not null) as calificada
            from Venta v join Producto p on p.id = v.productoId
            left join Calificacion c on c.ventaId = v.id
            where v.compradorId = ?1
            order by v.fecha desc, v.id desc
            """)
    List<Compra> listarCompras(Long compradorId);
}
