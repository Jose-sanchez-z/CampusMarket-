package com.campusmarket.demo.api;

import com.campusmarket.demo.auth.*;
import com.campusmarket.demo.catalogo.CatalogoException;
import com.campusmarket.demo.perfil.PerfilException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.*;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.LinkedHashMap;
import java.util.Map;

@RestControllerAdvice
public class ErroresApi extends ResponseEntityExceptionHandler {
    private static final Logger LOG = LoggerFactory.getLogger(ErroresApi.class);

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body, HttpHeaders headers,
            HttpStatusCode status, WebRequest request) {
        ErrorApi error;
        if (ex instanceof MethodArgumentNotValidException validacion) {
            Map<String, String> campos = new LinkedHashMap<>();
            validacion.getBindingResult().getFieldErrors().forEach(f ->
                    campos.putIfAbsent(f.getField(), f.getDefaultMessage() == null ? "Dato inválido" : f.getDefaultMessage()));
            error = new ErrorApi("VALIDACION_INVALIDA", "Datos inválidos", campos);
        } else if (ex instanceof MissingServletRequestPartException parte) {
            String mensaje = "archivo".equals(parte.getRequestPartName()) ? "La imagen principal es obligatoria"
                    : "Falta la parte requerida: " + parte.getRequestPartName();
            error = new ErrorApi("PARTE_FALTANTE", mensaje);
        } else {
            error = switch (status.value()) {
                case 400 -> new ErrorApi("SOLICITUD_INVALIDA", "Solicitud con formato inválido");
                case 404 -> new ErrorApi("RECURSO_NO_ENCONTRADO", "Recurso no encontrado");
                case 405 -> new ErrorApi("METODO_NO_PERMITIDO", "Método no permitido");
                case 413 -> new ErrorApi("ARCHIVO_MUY_GRANDE", "El archivo supera el tamaño permitido");
                case 415 -> new ErrorApi("MEDIA_TYPE_NO_SOPORTADO", "Tipo de contenido no admitido");
                default -> new ErrorApi("ERROR_HTTP_" + status.value(), "No se pudo procesar la solicitud");
            };
        }
        return super.handleExceptionInternal(ex, error, headers, status, request);
    }

    @ExceptionHandler(CatalogoException.class)
    ResponseEntity<ErrorApi> catalogo(CatalogoException e) {
        return ResponseEntity.status(e.getStatus()).body(new ErrorApi(e.getCodigo(), e.getMessage()));
    }

    @ExceptionHandler(PerfilException.class)
    ResponseEntity<ErrorApi> perfil(PerfilException e) {
        String codigo = e.getStatus().value() == 404 ? "CONTACTO_NO_ENCONTRADO" : "PERFIL_INVALIDO";
        return ResponseEntity.status(e.getStatus()).body(new ErrorApi(codigo, e.getMessage()));
    }

    @ExceptionHandler(RecuperacionException.class)
    ResponseEntity<ErrorApi> recuperacion(RecuperacionException e) {
        String codigo = switch (e.getStatus().value()) {
            case 400 -> "TOKEN_INVALIDO";
            case 429 -> "DEMASIADOS_INTENTOS";
            default -> "PASSWORD_INVALIDO";
        };
        return ResponseEntity.status(e.getStatus()).body(new ErrorApi(codigo, e.getMessage()));
    }

    @ExceptionHandler(CorreoDuplicadoException.class)
    ResponseEntity<ErrorApi> duplicado(CorreoDuplicadoException e) {
        return ResponseEntity.status(409).body(new ErrorApi("CORREO_DUPLICADO", e.getMessage()));
    }

    @ExceptionHandler(TokenInvalidoException.class)
    ResponseEntity<ErrorApi> token(TokenInvalidoException e) {
        return ResponseEntity.unprocessableContent().body(new ErrorApi("TOKEN_INVALIDO", e.getMessage()));
    }

    @ExceptionHandler(DemasiadosIntentosException.class)
    ResponseEntity<ErrorApi> intentos(DemasiadosIntentosException e) {
        return ResponseEntity.status(429).body(new ErrorApi("DEMASIADOS_INTENTOS", e.getMessage()));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<ErrorApi> datos(IllegalArgumentException e) {
        return ResponseEntity.badRequest().body(new ErrorApi("SOLICITUD_INVALIDA", e.getMessage()));
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ErrorApi> inesperado(Exception e) {
        LOG.error("Error inesperado al procesar la solicitud", e);
        return ResponseEntity.internalServerError().body(new ErrorApi("ERROR_INTERNO", "Error interno del servidor"));
    }
}
