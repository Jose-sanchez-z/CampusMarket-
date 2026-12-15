package com.campusmarket.demo.favorito;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "listas_favoritos")
public class ListaFavoritos {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "usuario_id", nullable = false)
    private Long usuarioId;
    @Column(nullable = false, length = 40)
    private String nombre;
    @Column(name = "es_predeterminada", nullable = false)
    private boolean predeterminada;
    @Column(name = "fecha_creacion", nullable = false)
    private Instant fechaCreacion = Instant.now();

    protected ListaFavoritos() {}

    ListaFavoritos(Long usuarioId, String nombre, boolean predeterminada) {
        this.usuarioId = usuarioId;
        this.nombre = nombre;
        this.predeterminada = predeterminada;
    }

    public Long getId() { return id; }
    public String getNombre() { return nombre; }
    public boolean isPredeterminada() { return predeterminada; }
    void renombrar(String nombre) { this.nombre = nombre; }
}
