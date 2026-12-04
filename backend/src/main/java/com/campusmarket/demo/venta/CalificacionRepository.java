package com.campusmarket.demo.venta;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface CalificacionRepository extends JpaRepository<Calificacion, Long> {
    boolean existsByVentaId(Long ventaId);
    Optional<Calificacion> findByVentaId(Long ventaId);
}