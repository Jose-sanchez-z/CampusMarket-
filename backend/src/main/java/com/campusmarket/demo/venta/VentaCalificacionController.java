package com.campusmarket.demo.venta;

import com.campusmarket.demo.sesion.RequiereSesion;
import com.campusmarket.demo.sesion.SesionInterceptor;
import com.campusmarket.demo.sesion.Usuario;
import com.campusmarket.demo.venta.CalificacionService.CalificacionResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/** Endpoint de calificación de venta por parte del comprador (S3-T12). */
@RestController
@RequestMapping("/ventas")
public class VentaCalificacionController {

    public record CalificacionRequest(Integer estrellas, String comentario) {}

    private final CalificacionService servicio;

    public VentaCalificacionController(CalificacionService servicio) {
        this.servicio = servicio;
    }

    @RequiereSesion
    @PostMapping("/{id}/calificacion")
    public ResponseEntity<CalificacionResponse> calificar(@PathVariable Long id,
                                                          @RequestBody(required = false) CalificacionRequest body,
                                                          HttpServletRequest req) {
        Usuario comprador = (Usuario) req.getAttribute(SesionInterceptor.ATTR_USUARIO);
        Integer estrellas = body != null ? body.estrellas() : null;
        String comentario = body != null ? body.comentario() : null;
        CalificacionResponse creada = servicio.calificar(id, comprador, estrellas, comentario);
        return ResponseEntity.status(HttpStatus.CREATED).body(creada);
    }
}