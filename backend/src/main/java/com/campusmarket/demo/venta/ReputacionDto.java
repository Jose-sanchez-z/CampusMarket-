package com.campusmarket.demo.venta;

/** Ventas cuenta operaciones, independientemente de las unidades de cada una. */
public record ReputacionDto(Double promedio, long calificaciones, long ventas) {
    public static final ReputacionDto NUEVO = new ReputacionDto(null, 0, 0);
}
