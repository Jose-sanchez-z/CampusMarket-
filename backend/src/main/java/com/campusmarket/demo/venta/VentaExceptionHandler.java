package com.campusmarket.demo.venta;

import com.campusmarket.demo.catalogo.CatalogoException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.Map;

/** Limitado al controlador de ventas. Formato de error: { "codigo": "...", "mensaje": "..." }. */
@RestControllerAdvice(assignableTypes = VentaController.class)
public class VentaExceptionHandler {

    @ExceptionHandler(CatalogoException.class)
    public ResponseEntity<Map<String, String>> catalogo(CatalogoException e) {
        return ResponseEntity.status(e.getStatus()).body(Map.of("codigo", e.getCodigo(), "mensaje", e.getMessage()));
    }

    // 400: cuerpo ausente, JSON inválido o compradorId que no es un número
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, String>> cuerpoInvalido(HttpMessageNotReadableException e) {
        return ResponseEntity.badRequest().body(Map.of("codigo", "SOLICITUD_INVALIDA", "mensaje", "Cuerpo de la petición inválido"));
    }

    // 400: el id de la URL no es un número
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<Map<String, String>> idInvalido(MethodArgumentTypeMismatchException e) {
        return ResponseEntity.badRequest().body(Map.of("codigo", "SOLICITUD_INVALIDA", "mensaje", "Identificador inválido"));
    }
}
