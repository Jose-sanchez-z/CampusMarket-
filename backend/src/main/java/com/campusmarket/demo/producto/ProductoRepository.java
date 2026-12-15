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
import java.time.Instant;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

public interface ProductoRepository extends JpaRepository<Producto, Long> {
    // El disparo perezoso también se invoca desde consultas de solo lectura.
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    @Modifying
    @Query(value = """
            UPDATE productos SET estado='INACTIVO', caducado=true
            WHERE estado='DISPONIBLE' AND fecha_renovacion < :limite
            """, nativeQuery = true)
    int expirar(@Param("limite") Instant limite);

    interface Aviso {
        Long getId();
        String getTitulo();
        Instant getRenovacion();
        String getNombre();
        String getCorreo();
    }

    @Query("""
            select p.id as id, p.titulo as titulo, p.fechaRenovacion as renovacion,
                   u.nombre as nombre, u.correo as correo
            from Producto p join Usuario u on u.id=p.vendedorId
            where p.estado='DISPONIBLE' and p.avisoCaducidadEn is null
            and p.fechaRenovacion < ?1 and p.fechaRenovacion >= ?2
            order by p.fechaRenovacion, p.id
            """)
    List<Aviso> avisosPendientes(Instant hasta, Instant desde, Pageable pagina);

    @Transactional
    @Modifying
    @Query("""
            update Producto p set p.avisoCaducidadEn=?3 where p.id=?1 and p.fechaRenovacion=?2
            and p.estado='DISPONIBLE' and p.avisoCaducidadEn is null
            """)
    int marcarAviso(Long id, Instant renovacion, Instant ahora);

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