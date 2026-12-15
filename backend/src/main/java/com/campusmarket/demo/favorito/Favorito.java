package com.campusmarket.demo.favorito;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "favoritos", uniqueConstraints = @UniqueConstraint(columnNames = {"lista_id", "producto_id"}))
public class Favorito {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "lista_id", nullable = false)
    private Long listaId;
    @Column(name = "producto_id", nullable = false)
    private Long productoId;
    @Column(name = "fecha_agregado", nullable = false)
    private Instant fechaAgregado = Instant.now();

    protected Favorito() {}

    public Favorito(Long listaId, Long productoId) {
        this.listaId = listaId;
        this.productoId = productoId;
    }

    public Long getProductoId() { return productoId; }
    public Instant getFechaAgregado() { return fechaAgregado; }
}
