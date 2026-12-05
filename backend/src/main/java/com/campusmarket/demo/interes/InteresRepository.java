package com.campusmarket.demo.interes;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface InteresRepository extends JpaRepository<Interes, Long> {

    boolean existsByProductoIdAndCompradorId(Long productoId, Long compradorId);

    /** Más antiguo primero; el id desempata si dos intereses tienen la misma fecha. */
    List<Interes> findByProductoIdOrderByFechaCreacionAscIdAsc(Long productoId);
}
