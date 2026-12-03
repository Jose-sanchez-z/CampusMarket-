package com.campusmarket.demo.interes;

import jakarta.persistence.*;

import java.time.Instant;

/** Interés de un comprador en un producto. Tabla `intereses` (V5, S3-T13). Único por producto y comprador. */
@Entity
@Table(name = "intereses",
        uniqueConstraints = @UniqueConstraint(name = "uq_intereses_producto_comprador",
                columnNames = {"producto_id", "comprador_id"}))
public class Interes {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "producto_id", nullable = false, updatable = false)
    private Long productoId;

    @Column(name = "comprador_id", nullable = false, updatable = false)
    private Long compradorId;

    @Column(name = "fecha_creacion", nullable = false, updatable = false)
    private Instant fechaCreacion = Instant.now();

    protected Interes() {}

    public Interes(Long productoId, Long compradorId) {
        this.productoId = productoId;
        this.compradorId = compradorId;
    }

    public Long getId() { return id; }
    public Long getProductoId() { return productoId; }
    public Long getCompradorId() { return compradorId; }
    public Instant getFechaCreacion() { return fechaCreacion; }
}
