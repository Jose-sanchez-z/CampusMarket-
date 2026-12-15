package com.campusmarket.demo.reporte;

import com.campusmarket.demo.sesion.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiereSesion
public class ReporteController {
    private final ReporteService servicio;

    public ReporteController(ReporteService servicio) {
        this.servicio = servicio;
    }

    public record Solicitud(String motivo, String descripcion) {}

    @PostMapping("/productos/{id}/reportes")
    @ResponseStatus(HttpStatus.CREATED)
    public ReporteService.Resultado crear(@PathVariable Long id, @RequestBody Solicitud solicitud,
            @RequestAttribute(SesionInterceptor.ATTR_USUARIO) Usuario usuario) {
        return servicio.crear(id, usuario, solicitud.motivo(), solicitud.descripcion());
    }
}
