package com.campusmarket.demo.producto;

import jakarta.persistence.*;
import com.campusmarket.demo.venta.VentaException;
import java.math.BigDecimal;
import java.time.Instant;

/** Entidad alineada con la tabla "productos" de la migración V3 (S2-T13). */
@Entity
@Table(name = "productos")
public class Producto {

    public static final String ESTADO_DISPONIBLE = "DISPONIBLE";
    public static final String ESTADO_INACTIVO = "INACTIVO";
    public static final String ESTADO_VENDIDO = "VENDIDO";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "vendedor_id", nullable = false)
    private Long vendedorId;

    @Column(name = "categoria_id", nullable = false)
    private Long categoriaId;

    @Column(nullable = false, length = 150)
    private String titulo;

    @Column(nullable = false, columnDefinition = "text")
    private String descripcion;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal precio;

    @Column(nullable = false)
    private int cantidad = 1;

    @Column(length = 5)
    private String condicion;

    public String getCondicion() { return condicion; }
    public void setCondicion(String condicion) { this.condicion = condicion; }

    public int getCantidad() { return cantidad; }
    public void setCantidad(int cantidad) { this.cantidad = cantidad; }

    public void descontar(int unidades) {
        if (unidades < 1) throw VentaException.cantidadInvalida();
        if (unidades > cantidad) throw VentaException.cantidadInsuficiente();
        cantidad -= unidades;
        if (cantidad == 0) estado = ESTADO_VENDIDO;
    }

    @Column(nullable = false, length = 15)
    private String estado = ESTADO_DISPONIBLE;

    @Column(nullable = false)
    private boolean moderado;

    @Column(name = "motivo_moderacion", length = 300)
    private String motivoModeracion;

    @Column(name = "fecha_renovacion", nullable = false)
    private Instant fechaRenovacion = Instant.now();
    @Column(nullable = false)
    private boolean caducado;
    @Column(name = "aviso_caducidad_en")
    private Instant avisoCaducidadEn;

    public Instant getFechaRenovacion() { return fechaRenovacion; }
    public boolean isCaducado() { return caducado; }
    public Instant getAvisoCaducidadEn() { return avisoCaducidadEn; }

    public void registrarMovimiento() {
        fechaRenovacion = Instant.now();
        avisoCaducidadEn = null;
    }

    public void renovar() {
        estado = ESTADO_DISPONIBLE;
        caducado = false;
        registrarMovimiento();
    }

    public boolean isModerado() { return moderado; }

    public void moderar(boolean desactivar, String motivo) {
        moderado = desactivar;
        motivoModeracion = desactivar ? motivo : null;
        caducado = false;
        if (desactivar) estado = ESTADO_INACTIVO;
        else renovar();
    }

    @Column(name = "fecha_creacion", nullable = false)
    private Instant fechaCreacion = Instant.now();

    protected Producto() {}

    public Producto(Long vendedorId, Long categoriaId, String titulo, String descripcion, BigDecimal precio) {
        this.vendedorId = vendedorId;
        this.categoriaId = categoriaId;
        this.titulo = titulo;
        this.descripcion = descripcion;
        this.precio = precio;
        this.estado = ESTADO_DISPONIBLE;
    }

    public Long getId() { return id; }
    public Long getVendedorId() { return vendedorId; }
    public Long getCategoriaId() { return categoriaId; }
    public void setCategoriaId(Long categoriaId) { this.categoriaId = categoriaId; }
    public String getTitulo() { return titulo; }
    public void setTitulo(String titulo) { this.titulo = titulo; }
    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) { this.descripcion = descripcion; }
    public BigDecimal getPrecio() { return precio; }
    public void setPrecio(BigDecimal precio) { this.precio = precio; }
    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }
    public Instant getFechaCreacion() { return fechaCreacion; }
}
