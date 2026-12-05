package com.campusmarket.demo.venta;

import org.springframework.data.jpa.repository.JpaRepository;

public interface InteresRepository extends JpaRepository<Interes, Long> {
    boolean existsByProductoIdAndCompradorId(Long productoId, Long compradorId);
}