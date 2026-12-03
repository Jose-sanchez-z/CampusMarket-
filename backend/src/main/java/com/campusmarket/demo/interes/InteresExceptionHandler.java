package com.campusmarket.demo.interes;

import com.campusmarket.demo.catalogo.CatalogoException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.Map;

/** Limitado al controlador de intereses. Formato de error: { "codigo": "...", "mensaje": "..." }. */
@RestControllerAdvice(assignableTypes = InteresController.class)
public class InteresExceptionHandler {

    @ExceptionHandler(CatalogoException.class)
    public ResponseEntity<Map<String, String>> catalogo(CatalogoException e) {
        return ResponseEntity.status(e.getStatus()).body(Map.of("codigo", e.getCodigo(), "mensaje", e.getMessage()));
    }

    // 400: el id de la URL no es un número
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<Map<String, String>> idInvalido(MethodArgumentTypeMismatchException e) {
        return ResponseEntity.badRequest().body(Map.of("codigo", "SOLICITUD_INVALIDA", "mensaje", "Identificador inválido"));
    }
}
