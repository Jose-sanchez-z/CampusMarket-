package com.campusmarket.demo.venta;

import jakarta.persistence.*;
import java.time.Instant;

/** Entidad alineada con la tabla "intereses" de la migración V5 (S3-T13). */
@Entity
@Table(name = "intereses")
public class Interes {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "producto_id", nullable = false)
    private Long productoId;

    @Column(name = "comprador_id", nullable = false)
    private Long compradorId;

    @Column(name = "fecha_creacion", nullable = false)
    private Instant fechaCreacion = Instant.now();

    protected Interes() {}

    public Interes(Long productoId, Long compradorId) {
        this.productoId = productoId;
        this.compradorId = compradorId;
        this.fechaCreacion = Instant.now();
    }

    public Long getId() { return id; }
    public Long getProductoId() { return productoId; }
    public Long getCompradorId() { return compradorId; }
    public Instant getFechaCreacion() { return fechaCreacion; }
}