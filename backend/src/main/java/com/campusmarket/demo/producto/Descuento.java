package com.campusmarket.demo.producto;

import jakarta.persistence.*;
import java.time.Instant;

/** Entidad alineada con la tabla "descuentos" de la migración V5 (S3-T11 / S3-T13). */
@Entity
@Table(name = "descuentos")
public class Descuento {

    @Id
    @Column(name = "producto_id")
    private Long productoId;

    @Column(nullable = false)
    private Short porcentaje;

    @Column(name = "fecha_creacion", nullable = false)
    private Instant fechaCreacion = Instant.now();

    @Column(name = "fecha_actualizacion", nullable = false)
    private Instant fechaActualizacion = Instant.now();

    protected Descuento() {}

    public Descuento(Long productoId, Short porcentaje) {
        this.productoId = productoId;
        this.porcentaje = porcentaje;
        Instant ahora = Instant.now();
        this.fechaCreacion = ahora;
        this.fechaActualizacion = ahora;
    }

    public Long getProductoId() { return productoId; }
    public Short getPorcentaje() { return porcentaje; }
    public void setPorcentaje(Short porcentaje) {
        this.porcentaje = porcentaje;
        this.fechaActualizacion = Instant.now();
    }
    public Instant getFechaCreacion() { return fechaCreacion; }
    public Instant getFechaActualizacion() { return fechaActualizacion; }
}