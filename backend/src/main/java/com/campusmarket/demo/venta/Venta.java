package com.campusmarket.demo.venta;

import jakarta.persistence.*;

import java.time.Instant;

/** Venta de un producto. Tabla `ventas` (V5, S3-T13). Una venta por producto y comprador. */
@Entity
@Table(name = "ventas",
        uniqueConstraints = @UniqueConstraint(name = "uq_ventas_producto_comprador", columnNames = {"producto_id", "comprador_id"}))
public class Venta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "producto_id", nullable = false, updatable = false)
    private Long productoId;

    @Column(name = "comprador_id", nullable = false, updatable = false)
    private Long compradorId;

    @Column(name = "vendedor_id", nullable = false, updatable = false)
    private Long vendedorId;

    @Column(nullable = false, updatable = false)
    private Instant fecha = Instant.now();

    @Column(nullable = false, updatable = false)
    private int cantidad;

    public int getCantidad() { return cantidad; }

    protected Venta() {}

    public Venta(Long productoId, Long compradorId, Long vendedorId) {
        this(productoId, compradorId, vendedorId, 1);
    }

    public Venta(Long productoId, Long compradorId, Long vendedorId, int cantidad) {
        this.cantidad = cantidad;
        this.productoId = productoId;
        this.compradorId = compradorId;
        this.vendedorId = vendedorId;
    }

    public Long getId() { return id; }
    public Long getProductoId() { return productoId; }
    public Long getCompradorId() { return compradorId; }
    public Long getVendedorId() { return vendedorId; }
    public Instant getFecha() { return fecha; }
}
