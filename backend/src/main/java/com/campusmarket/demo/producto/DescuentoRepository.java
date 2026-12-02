package com.campusmarket.demo.producto;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Collection;
import java.util.List;

public interface DescuentoRepository extends JpaRepository<Descuento, Long> {
    List<Descuento> findByProductoIdIn(Collection<Long> productoIds);
}