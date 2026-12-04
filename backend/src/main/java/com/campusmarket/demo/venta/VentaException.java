package com.campusmarket.demo.venta;

import com.campusmarket.demo.catalogo.CatalogoException;
import org.springframework.http.HttpStatus;

/** Errores de la venta con el código de negocio del contrato (S3-T07). Respuesta: { codigo, mensaje }. */
public class VentaException extends CatalogoException {

    private VentaException(HttpStatus status, String codigo, String mensaje) {
        super(status, codigo, mensaje);
    }

    /** 409: el producto ya está VENDIDO, o la restricción única de ventas(producto_id) detectó una venta doble. */
    public static VentaException productoYaVendido() {
        return new VentaException(HttpStatus.CONFLICT, "PRODUCTO_YA_VENDIDO", "El producto ya fue vendido");
    }

    /** 409: el producto está INACTIVO. */
    public static VentaException productoNoDisponible() {
        return new VentaException(HttpStatus.CONFLICT, "PRODUCTO_NO_DISPONIBLE", "El producto no está disponible para la venta");
    }

    /** 422: compradorId ausente o igual al vendedor. */
    public static VentaException compradorInvalido(String mensaje) {
        return new VentaException(HttpStatus.UNPROCESSABLE_CONTENT, "COMPRADOR_INVALIDO", mensaje);
    }

    /** 422: el comprador no registró interés en este producto. */
    public static VentaException compradorSinInteres() {
        return new VentaException(HttpStatus.UNPROCESSABLE_CONTENT, "COMPRADOR_SIN_INTERES",
                "El comprador no ha mostrado interés en este producto");
    }
}
