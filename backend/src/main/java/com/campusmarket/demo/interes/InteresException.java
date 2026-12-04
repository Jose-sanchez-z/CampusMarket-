package com.campusmarket.demo.interes;

import com.campusmarket.demo.catalogo.CatalogoException;
import org.springframework.http.HttpStatus;

/** Errores de interés con el código de negocio que pide el contrato (S3-T07). Respuesta: { codigo, mensaje }. */
public class InteresException extends CatalogoException {

    private InteresException(HttpStatus status, String codigo, String mensaje) {
        super(status, codigo, mensaje);
    }

    /** 403: el vendedor intenta mostrar interés en su propio producto (CA-12-02). */
    public static InteresException vendedorNoPuedeInteresarse() {
        return new InteresException(HttpStatus.FORBIDDEN, "VENDEDOR_NO_PUEDE_INTERESARSE",
                "No puedes mostrar interés en tu propio producto");
    }

    /** 409: el producto ya no está DISPONIBLE (por ejemplo, VENDIDO). */
    public static InteresException productoNoDisponible() {
        return new InteresException(HttpStatus.CONFLICT, "PRODUCTO_NO_DISPONIBLE",
                "El producto ya no está disponible");
    }

    /** 409: el comprador ya registró interés en este producto (CA-12-01). */
    public static InteresException interesDuplicado() {
        return new InteresException(HttpStatus.CONFLICT, "INTERES_DUPLICADO",
                "Ya registraste interés en este producto");
    }
}
