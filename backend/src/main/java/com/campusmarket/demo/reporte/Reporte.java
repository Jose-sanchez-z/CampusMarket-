package com.campusmarket.demo.reporte;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "reportes", uniqueConstraints = @UniqueConstraint(
        name = "uq_reportes_producto_reportante", columnNames = {"producto_id", "reportante_id"}))
public class Reporte {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "producto_id", nullable = false)
    private Long productoId;
    @Column(name = "reportante_id", nullable = false)
    private Long reportanteId;
    @Column(nullable = false, length = 25)
    private String motivo;
    @Column(length = 500)
    private String descripcion;
    @Column(nullable = false, length = 12)
    private String estado = "PENDIENTE";
    @Column(name = "nota_admin", length = 300)
    private String notaAdmin;
    @Column(name = "atendido_por")
    private Long atendidoPor;
    @Column(name = "fecha_atencion")
    private Instant fechaAtencion;
    @Column(name = "fecha_creacion", nullable = false)
    private Instant fechaCreacion = Instant.now();

    protected Reporte() {}

    Reporte(Long productoId, Long reportanteId, String motivo, String descripcion) {
        this.productoId = productoId;
        this.reportanteId = reportanteId;
        this.motivo = motivo;
        this.descripcion = descripcion;
    }

    public Long getId() { return id; }
    public String getEstado() { return estado; }

    void resolver(String estado, String nota, Long admin) {
        this.estado = estado;
        notaAdmin = nota;
        atendidoPor = admin;
        fechaAtencion = Instant.now();
    }
}
