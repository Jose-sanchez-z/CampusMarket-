package com.campusmarket.demo.producto;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ProductoRepository extends JpaRepository<Producto, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Producto p where p.id = :id")
    Optional<Producto> buscarParaActualizar(@Param("id") Long id);

    @Query("""
            select p from Producto p
            where (:estado = '' or p.estado = :estado)
              and (locate(:termino, lower(p.titulo)) > 0 or locate(:termino, lower(p.descripcion)) > 0 or :termino = '')
            order by p.fechaCreacion desc, p.id desc
            """)
    Page<Producto> buscarParaModeracion(
            @Param("estado") String estado, @Param("termino") String termino,
            Pageable pagina);

    List<Producto> findByEstadoOrderByFechaCreacionDescIdDesc(String estado);
    List<Producto> findByVendedorIdOrderByFechaCreacionDescIdDesc(Long vendedorId);
}
