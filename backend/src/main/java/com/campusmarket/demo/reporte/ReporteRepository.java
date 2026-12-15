package com.campusmarket.demo.reporte;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import java.time.Instant;
import java.util.Optional;

public interface ReporteRepository extends JpaRepository<Reporte, Long> {
    boolean existsByProductoIdAndReportanteId(Long productoId, Long reportanteId);
    long countByReportanteIdAndFechaCreacionAfter(Long reportanteId, Instant desde);

    // Un administrador que también vende no puede consultar los reportes de sus artículos.
    @Query("""
        select r.id as id, r.motivo as motivo, r.descripcion as descripcion, r.estado as estado,
               r.fechaCreacion as fechaCreacion, p.id as productoId, p.titulo as productoTitulo,
               p.estado as productoEstado, u.nombre as reportanteNombre, r.notaAdmin as notaAdmin,
               r.fechaAtencion as fechaAtencion,
               (select count(x) from Reporte x where x.productoId=p.id and x.estado='PENDIENTE')
                  as reportesPendientesDelProducto
        from Reporte r join Producto p on p.id=r.productoId join Usuario u on u.id=r.reportanteId
        where r.estado=?1 and p.vendedorId<>?2 order by r.fechaCreacion desc, r.id desc
        """)
    Page<Fila> listar(String estado, Long admin, Pageable pagina);

    interface Fila {
        Long getId();
        String getMotivo();
        String getDescripcion();
        String getEstado();
        Instant getFechaCreacion();
        Long getProductoId();
        String getProductoTitulo();
        String getProductoEstado();
        String getReportanteNombre();
        long getReportesPendientesDelProducto();
        String getNotaAdmin();
        Instant getFechaAtencion();
    }

    @Query("""
        select count(r) from Reporte r join Producto p on p.id=r.productoId
        where r.estado='PENDIENTE' and p.vendedorId<>?1
        """)
    long pendientes(Long admin);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        select r from Reporte r where r.id=?1
        and exists (select p.id from Producto p where p.id=r.productoId and p.vendedorId<>?2)
        """)
    Optional<Reporte> bloquear(Long id, Long admin);

    @Modifying
    @Query("""
        update Reporte r set r.estado='ATENDIDO', r.atendidoPor=?2, r.fechaAtencion=?3,
        r.notaAdmin='Publicación desactivada por moderación'
        where r.productoId=?1 and r.estado='PENDIENTE'
        """)
    int atenderPorModeracion(Long productoId, Long admin, Instant ahora);
}
