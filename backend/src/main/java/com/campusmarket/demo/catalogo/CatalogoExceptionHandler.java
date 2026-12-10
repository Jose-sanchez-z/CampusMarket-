package com.campusmarket.demo.catalogo;

import com.campusmarket.demo.categoria.CategoriaController;
import com.campusmarket.demo.producto.ModeracionProductoController;
import com.campusmarket.demo.producto.ProductoController;
import com.campusmarket.demo.venta.VentaCalificacionController;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import java.util.Map;

@RestControllerAdvice(assignableTypes = {CategoriaController.class, ProductoController.class, ModeracionProductoController.class, VentaCalificacionController.class})
public class CatalogoExceptionHandler {

    @ExceptionHandler(CatalogoException.class)
    public ResponseEntity<Map<String, String>> catalogo(CatalogoException e) {
        return ResponseEntity.status(e.getStatus())
                .body(Map.of("codigo", e.getCodigo(), "mensaje", e.getMessage()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, String>> validacion(MethodArgumentNotValidException e) {
        String mensaje = e.getBindingResult().getFieldErrors().stream()
                .findFirst()
                .map(err -> err.getDefaultMessage() != null ? err.getDefaultMessage() : "Datos invÃ¡lidos")
                .orElse("Datos invÃ¡lidos");
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Map.of("codigo", "VALIDACION_INVALIDA", "mensaje", mensaje));
    }

    @ExceptionHandler(MissingServletRequestPartException.class)
    public ResponseEntity<Map<String, String>> parteFaltante(MissingServletRequestPartException e) {
        String mensaje = "archivo".equals(e.getRequestPartName())
                ? "La imagen principal es obligatoria"
                : "Falta la parte requerida: " + e.getRequestPartName();
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Map.of("codigo", "PARTE_FALTANTE", "mensaje", mensaje));
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<Map<String, String>> tipoNoSoportado(HttpMediaTypeNotSupportedException e) {
        return ResponseEntity.status(HttpStatus.UNSUPPORTED_MEDIA_TYPE)
                .body(Map.of("codigo", "MEDIA_TYPE_NO_SOPORTADO", "mensaje", "Usa multipart/form-data para publicar un producto con imagen"));
    }

    @ExceptionHandler({IllegalArgumentException.class, HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<Map<String, String>> badRequest(Exception e) {
        String mensaje = (e instanceof IllegalArgumentException && e.getMessage() != null)
                ? e.getMessage()
                : "Solicitud con formato invÃ¡lido";
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Map.of("codigo", "SOLICITUD_INVALIDA", "mensaje", mensaje));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<Map<String, String>> archivoMuyGrande(MaxUploadSizeExceededException e) {
        return ResponseEntity.status(HttpStatus.valueOf(413))
                .body(Map.of("codigo", "ARCHIVO_MUY_GRANDE", "mensaje", "La imagen supera el tamaÃ±o mÃ¡ximo permitido (5 MB)"));
    }
}