package com.campusmarket.demo.venta;

import jakarta.persistence.*;
import java.time.Instant;

/** Entidad alineada con la tabla "ventas" de la migración V5 (S3-T13). */
@Entity
@Table(name = "ventas")
public class Venta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "producto_id", nullable = false, unique = true)
    private Long productoId;

    @Column(name = "comprador_id", nullable = false)
    private Long compradorId;

    @Column(name = "vendedor_id", nullable = false)
    private Long vendedorId;

    @Column(nullable = false)
    private Instant fecha = Instant.now();

    protected Venta() {}

    public Venta(Long productoId, Long compradorId, Long vendedorId) {
        this.productoId = productoId;
        this.compradorId = compradorId;
        this.vendedorId = vendedorId;
        this.fecha = Instant.now();
    }

    public Long getId() { return id; }
    public Long getProductoId() { return productoId; }
    public Long getCompradorId() { return compradorId; }
    public Long getVendedorId() { return vendedorId; }
    public Instant getFecha() { return fecha; }
}