package com.campusmarket.demo.venta;

import jakarta.persistence.*;
import java.time.Instant;

/** Entidad alineada con la tabla "calificaciones" de la migración V5 (S3-T13). */
@Entity
@Table(name = "calificaciones")
public class Calificacion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "venta_id", nullable = false, unique = true)
    private Long ventaId;

    @Column(nullable = false)
    private Short estrellas;

    @Column(length = 500)
    private String comentario;

    @Column(name = "fecha_creacion", nullable = false)
    private Instant fechaCreacion = Instant.now();

    protected Calificacion() {}

    public Calificacion(Long ventaId, Short estrellas, String comentario) {
        this.ventaId = ventaId;
        this.estrellas = estrellas;
        this.comentario = comentario;
        this.fechaCreacion = Instant.now();
    }

    public Long getId() { return id; }
    public Long getVentaId() { return ventaId; }
    public Short getEstrellas() { return estrellas; }
    public String getComentario() { return comentario; }
    public Instant getFechaCreacion() { return fechaCreacion; }
}